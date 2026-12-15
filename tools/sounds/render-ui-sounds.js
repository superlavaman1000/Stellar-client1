// Renders the launcher's synth UI sounds (launcher/src/renderer/fx.js, "Soft" pack) to .ogg files for the
// in-game mod, so the game and the launcher sound the same. Each file's peak level is matched to the file
// it replaces, so the in-game balance stays as it was.
//
//   npm i -g playwright   (or any project with Playwright and its Chromium)
//   node tools/sounds/render-ui-sounds.js
//
// Needs ffmpeg on PATH for the WAV -> Ogg Vorbis step.
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');

const root = path.join(__dirname, '..', '..');
const outDir = path.join(root, 'src', 'main', 'resources', 'assets', 'stellar', 'sounds', 'ui');
// in-game file -> launcher sound name, and the peak level (dBFS) the game expects for it
const MAP = {
  click: ['click', -15.8],
  hover: ['hover', -26.5],
  toggle_on: ['on', -17.5],
  toggle_off: ['off', -18.9],
  open: ['open', -22.4],
  close: ['close', -23.5],
  notify: ['notify', -20.6],
  friend: ['friend', -19.6],
  startup: ['startup', -17.3],
  whoosh: ['whoosh', -21.8],
};

let src = fs.readFileSync(path.join(root, 'launcher', 'src', 'renderer', 'fx.js'), 'utf8');
src = src
  .replace('ctx = new A();', 'ctx = window.__ctx || new A();')
  .replace("if (ctx.state === 'suspended') ctx.resume();", '');

function wav(samples, rate) {
  const buf = Buffer.alloc(44 + samples.length * 2);
  buf.write('RIFF', 0);
  buf.writeUInt32LE(36 + samples.length * 2, 4);
  buf.write('WAVEfmt ', 8);
  buf.writeUInt32LE(16, 16);
  buf.writeUInt16LE(1, 20);
  buf.writeUInt16LE(1, 22);
  buf.writeUInt32LE(rate, 24);
  buf.writeUInt32LE(rate * 2, 28);
  buf.writeUInt16LE(2, 32);
  buf.writeUInt16LE(16, 34);
  buf.write('data', 36);
  buf.writeUInt32LE(samples.length * 2, 40);
  samples.forEach((s, i) => buf.writeInt16LE(Math.max(-32768, Math.min(32767, Math.round(s * 32767))), 44 + i * 2));
  return buf;
}

(async () => {
  const browser = await chromium.launch();
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-sounds-'));
  fs.writeFileSync(path.join(tmp, 'blank.html'), '<html><body></body></html>');
  for (const [file, [name, peakDb]] of Object.entries(MAP)) {
    const page = await browser.newPage();
    await page.goto('file://' + path.join(tmp, 'blank.html'));
    await page.addScriptTag({ content: src });
    const mono = await page.evaluate(async (name) => {
      const rate = 44100;
      window.__ctx = new OfflineAudioContext(2, rate * 4, rate);
      StellarFx.setPref('soundPack', 'soft');
      StellarFx.setPref('volume', 1);
      StellarFx.play(name, true);
      const buf = await window.__ctx.startRendering();
      const l = buf.getChannelData(0);
      const r = buf.getChannelData(1);
      let last = 0;
      const out = new Array(l.length);
      for (let i = 0; i < l.length; i++) {
        out[i] = (l[i] + r[i]) / 2;
        if (Math.abs(out[i]) > 0.0005) last = i;
      }
      return out.slice(0, Math.min(l.length, last + 2205)); // keep a 50 ms tail
    }, name);
    await page.close();
    const peak = mono.reduce((m, s) => Math.max(m, Math.abs(s)), 0) || 1;
    const gain = Math.pow(10, peakDb / 20) / peak;
    // 10 ms fade-out so the cut never clicks
    const fade = 441;
    const samples = mono.map((s, i) => s * gain * Math.min(1, (mono.length - i) / fade));
    const wavPath = path.join(tmp, `${file}.wav`);
    fs.writeFileSync(wavPath, wav(samples, 44100));
    execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-i', wavPath, '-c:a', 'libvorbis', '-q:a', '5', path.join(outDir, `${file}.ogg`)]);
    console.log(`${file}.ogg  <- ${name}  ${(samples.length / 44100).toFixed(2)} s`);
  }
  await browser.close();
})();
