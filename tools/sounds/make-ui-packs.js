// Synthesizes Stellar's extra interface sound packs (Soft, Clicky, Retro) from scratch: every sample is
// computed here from sine/square/noise generators, so the results are original work with no source recordings.
// Writes assets/stellar/sounds/ui/<pack>/<name>.ogg and adds the "ui.<pack>.<name>" events to sounds.json.
//
//   npm i --no-save wasm-media-encoders     (Ogg Vorbis encoder, MIT; only this tool needs it)
//   node tools/sounds/make-ui-packs.js
const { createOggEncoder } = require('wasm-media-encoders');
const fs = require('fs');
const path = require('path');

const RATE = 44100;
const assets = path.join(__dirname, '..', '..', 'src', 'main', 'resources', 'assets', 'stellar');

let seed = 7;
const rnd = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296) * 2 - 1;

const WAVES = {
  sine: p => Math.sin(2 * Math.PI * p),
  square: p => (p % 1 < 0.5 ? 1 : -1) * 0.6,
  pulse: p => (p % 1 < 0.25 ? 1 : -1) * 0.6,
  tri: p => 4 * Math.abs((p % 1) - 0.5) - 1,
  noise: () => rnd(),
};

/**
 * One voice: wave, start time t (s), length d (s), pitch f gliding to f1 (Hz), level v, decay rate k
 * (bigger = shorter), attack a (s), lp = one-pole low-pass cutoff (Hz) for noise.
 */
function render(voices) {
  const len = Math.ceil(Math.max(...voices.map(v => v.t + v.d)) * RATE) + 441;
  const out = new Float32Array(len);
  for (const v of voices) {
    const n = Math.floor(v.d * RATE);
    const start = Math.floor(v.t * RATE);
    const wave = WAVES[v.w];
    let phase = 0;
    let lp = 0;
    const a = v.lp ? 1 - Math.exp(-2 * Math.PI * v.lp / RATE) : 1;
    for (let i = 0; i < n; i++) {
      const x = i / n;
      const f = v.f + ((v.f1 === undefined ? v.f : v.f1) - v.f) * x;
      phase += f / RATE;
      const attack = Math.min(1, i / Math.max(1, (v.a || 0.002) * RATE));
      const env = attack * Math.exp(-(v.k === undefined ? 6 : v.k) * x) * Math.min(1, (n - i) / 220);
      let s = wave(phase);
      if (v.lp) s = lp += a * (s - lp);
      out[start + i] += s * env * v.v;
    }
  }
  return out;
}

const V = (w, t, d, f, v, extra) => Object.assign({ w, t, d, f, v }, extra || {});

// name -> [peak dBFS, soft voices, clicky voices, retro voices]
const SOUNDS = {
  click: [-8,
    [V('sine', 0, 0.07, 660, 1, { f1: 520, k: 9 }), V('sine', 0, 0.05, 1320, 0.25, { k: 12 })],
    [V('noise', 0, 0.012, 0, 1, { k: 5, lp: 6000 }), V('sine', 0, 0.03, 2100, 0.5, { k: 10 }), V('sine', 0, 0.04, 300, 0.4, { k: 8 })],
    [V('square', 0, 0.05, 880, 1, { k: 3 }), V('square', 0.025, 0.04, 1320, 0.8, { k: 3 })]],
  hover: [-18,
    [V('sine', 0, 0.05, 900, 1, { k: 8, a: 0.01 })],
    [V('noise', 0, 0.008, 0, 1, { k: 4, lp: 8000 }), V('sine', 0, 0.02, 3000, 0.4, { k: 9 })],
    [V('pulse', 0, 0.03, 1760, 1, { k: 4 })]],
  toggle_on: [-9,
    [V('sine', 0, 0.06, 520, 1, { k: 7 }), V('sine', 0.05, 0.1, 780, 1, { k: 7 })],
    [V('noise', 0, 0.01, 0, 1, { k: 5, lp: 5000 }), V('sine', 0, 0.03, 1500, 0.6, { k: 9 }), V('sine', 0.035, 0.04, 2300, 0.7, { k: 9 })],
    [V('square', 0, 0.05, 660, 1, { k: 2 }), V('square', 0.05, 0.08, 990, 1, { k: 3 })]],
  toggle_off: [-9,
    [V('sine', 0, 0.06, 780, 1, { k: 7 }), V('sine', 0.05, 0.1, 520, 1, { k: 7 })],
    [V('noise', 0, 0.01, 0, 1, { k: 5, lp: 5000 }), V('sine', 0, 0.03, 2300, 0.6, { k: 9 }), V('sine', 0.035, 0.04, 1300, 0.7, { k: 9 })],
    [V('square', 0, 0.05, 990, 1, { k: 2 }), V('square', 0.05, 0.08, 660, 1, { k: 3 })]],
  menu_open: [-12,
    [V('sine', 0, 0.18, 330, 1, { f1: 660, k: 4, a: 0.03 }), V('noise', 0, 0.16, 0, 0.25, { k: 4, lp: 1800, a: 0.04 })],
    [V('noise', 0, 0.09, 0, 0.6, { k: 5, lp: 3500, a: 0.02 }), V('sine', 0.06, 0.04, 1800, 0.8, { k: 9 })],
    [V('square', 0, 0.04, 440, 1, { k: 1 }), V('square', 0.04, 0.04, 660, 1, { k: 1 }), V('square', 0.08, 0.07, 880, 1, { k: 3 })]],
  menu_close: [-12,
    [V('sine', 0, 0.16, 660, 1, { f1: 330, k: 5, a: 0.02 }), V('noise', 0, 0.14, 0, 0.2, { k: 5, lp: 1500, a: 0.02 })],
    [V('sine', 0, 0.04, 1800, 0.8, { k: 9 }), V('noise', 0.03, 0.08, 0, 0.6, { k: 6, lp: 2500 })],
    [V('square', 0, 0.04, 880, 1, { k: 1 }), V('square', 0.04, 0.04, 660, 1, { k: 1 }), V('square', 0.08, 0.07, 440, 1, { k: 3 })]],
  back: [-9,
    [V('sine', 0, 0.09, 440, 1, { f1: 330, k: 8 })],
    [V('noise', 0, 0.012, 0, 1, { k: 5, lp: 3000 }), V('sine', 0, 0.05, 220, 0.7, { k: 8 }), V('sine', 0, 0.03, 1400, 0.4, { k: 10 })],
    [V('square', 0, 0.05, 660, 1, { k: 2 }), V('square', 0.04, 0.06, 440, 1, { k: 3 })]],
  slider_tick: [-14,
    [V('sine', 0, 0.03, 1000, 1, { k: 9 })],
    [V('noise', 0, 0.006, 0, 1, { k: 4, lp: 7000 }), V('sine', 0, 0.015, 2600, 0.5, { k: 9 })],
    [V('pulse', 0, 0.02, 1320, 1, { k: 3 })]],
  tab: [-9,
    [V('sine', 0, 0.06, 740, 1, { k: 9 }), V('sine', 0.02, 0.07, 1110, 0.5, { k: 9 })],
    [V('noise', 0, 0.01, 0, 1, { k: 5, lp: 6500 }), V('sine', 0, 0.03, 1700, 0.6, { k: 9 }), V('sine', 0, 0.04, 420, 0.3, { k: 8 })],
    [V('square', 0, 0.04, 990, 1, { k: 2 }), V('square', 0.03, 0.05, 1480, 0.9, { k: 3 })]],
  type: [-14,
    [V('sine', 0, 0.03, 600, 1, { k: 10 }), V('noise', 0, 0.01, 0, 0.3, { k: 6, lp: 3000 })],
    [V('noise', 0, 0.01, 0, 1, { k: 5, lp: 5000 }), V('sine', 0, 0.02, 380, 0.5, { k: 9 })],
    [V('pulse', 0, 0.02, 880, 1, { k: 3 })]],
  notify: [-8,
    [V('sine', 0, 0.18, 880, 1, { k: 6 }), V('sine', 0.09, 0.3, 1174.7, 1, { k: 6 }), V('sine', 0.09, 0.3, 2349.3, 0.15, { k: 8 })],
    [V('sine', 0, 0.05, 1568, 1, { k: 8 }), V('noise', 0, 0.01, 0, 0.5, { k: 5, lp: 6000 }), V('sine', 0.08, 0.14, 2093, 1, { k: 7 })],
    [V('square', 0, 0.07, 784, 1, { k: 1 }), V('square', 0.07, 0.07, 1046.5, 1, { k: 1 }), V('square', 0.14, 0.16, 1568, 1, { k: 4 })]],
  friend: [-8,
    [V('sine', 0, 0.16, 659.3, 1, { k: 6 }), V('sine', 0.08, 0.16, 830.6, 1, { k: 6 }), V('sine', 0.16, 0.34, 987.8, 1, { k: 6 })],
    [V('sine', 0, 0.05, 1318.5, 1, { k: 8 }), V('sine', 0.07, 0.05, 1661.2, 1, { k: 8 }), V('sine', 0.14, 0.16, 1975.5, 1, { k: 7 }), V('noise', 0, 0.01, 0, 0.4, { k: 5, lp: 6000 })],
    [V('square', 0, 0.06, 523.3, 1, { k: 1 }), V('square', 0.06, 0.06, 659.3, 1, { k: 1 }), V('square', 0.12, 0.06, 784, 1, { k: 1 }), V('square', 0.18, 0.18, 1046.5, 1, { k: 4 })]],
  success: [-8,
    [V('sine', 0, 0.14, 523.3, 1, { k: 6 }), V('sine', 0.08, 0.14, 659.3, 1, { k: 6 }), V('sine', 0.16, 0.4, 784, 1, { k: 5 }), V('sine', 0.16, 0.4, 1568, 0.2, { k: 7 })],
    [V('sine', 0, 0.05, 1046.5, 1, { k: 8 }), V('sine', 0.07, 0.2, 1568, 1, { k: 6 }), V('noise', 0, 0.01, 0, 0.4, { k: 5, lp: 6000 })],
    [V('square', 0, 0.06, 523.3, 1, { k: 1 }), V('square', 0.06, 0.06, 784, 1, { k: 1 }), V('square', 0.12, 0.22, 1046.5, 1, { k: 4 }), V('tri', 0.12, 0.22, 523.3, 0.6, { k: 3 })]],
  error: [-8,
    [V('sine', 0, 0.16, 311.1, 1, { k: 5 }), V('sine', 0.12, 0.3, 233.1, 1, { k: 5 })],
    [V('sine', 0, 0.06, 240, 1, { k: 7 }), V('noise', 0, 0.02, 0, 0.6, { k: 5, lp: 2000 }), V('sine', 0.09, 0.1, 180, 1, { k: 7 }), V('noise', 0.09, 0.02, 0, 0.6, { k: 5, lp: 2000 })],
    [V('square', 0, 0.1, 196, 1, { k: 1 }), V('square', 0.12, 0.2, 147, 1, { k: 3 })]],
  transition: [-14,
    [V('noise', 0, 0.22, 0, 1, { k: 3, lp: 2200, a: 0.08 }), V('sine', 0, 0.22, 300, 0.3, { f1: 700, k: 3, a: 0.08 })],
    [V('noise', 0, 0.14, 0, 1, { k: 4, lp: 5000, a: 0.05 })],
    [V('noise', 0, 0.12, 0, 0.5, { k: 3, lp: 4000, a: 0.03 }), V('square', 0, 0.12, 220, 0.6, { f1: 880, k: 2 })]],
  launch: [-10,
    [V('sine', 0, 0.5, 220, 0.7, { f1: 440, k: 3, a: 0.1 }), V('sine', 0.25, 0.6, 659.3, 1, { k: 4, a: 0.02 }), V('sine', 0.25, 0.6, 987.8, 0.5, { k: 4, a: 0.02 }), V('noise', 0, 0.4, 0, 0.2, { k: 3, lp: 2000, a: 0.15 })],
    [V('noise', 0, 0.2, 0, 0.5, { k: 4, lp: 4000, a: 0.08 }), V('sine', 0.18, 0.06, 1318.5, 1, { k: 8 }), V('sine', 0.26, 0.3, 1975.5, 1, { k: 6 })],
    [V('square', 0, 0.07, 261.6, 1, { k: 1 }), V('square', 0.07, 0.07, 329.6, 1, { k: 1 }), V('square', 0.14, 0.07, 392, 1, { k: 1 }), V('square', 0.21, 0.07, 523.3, 1, { k: 1 }),
      V('square', 0.28, 0.35, 783.99, 1, { k: 4 }), V('tri', 0.28, 0.35, 261.6, 0.7, { k: 3 })]],
};
const PACKS = ['soft', 'clicky', 'retro'];
// event name in sounds.json -> file name
const EVENTS = { click: 'click', hover: 'hover', toggle_on: 'toggle_on', toggle_off: 'toggle_off', open: 'menu_open', close: 'menu_close',
  notify: 'notify', friend: 'friend', startup: 'launch', whoosh: 'transition', back: 'back', slider_tick: 'slider_tick', tab: 'tab',
  type: 'type', success: 'success', error: 'error', transition: 'transition', launch: 'launch' };

(async () => {
  const enc = await createOggEncoder();
  const soundsPath = path.join(assets, 'sounds.json');
  const sounds = JSON.parse(fs.readFileSync(soundsPath, 'utf8'));
  PACKS.forEach((pack, pi) => {
    const dir = path.join(assets, 'sounds', 'ui', pack);
    fs.mkdirSync(dir, { recursive: true });
    for (const [name, def] of Object.entries(SOUNDS)) {
      seed = 7 + pi * 131 + name.length;
      const pcm = render(def[1 + pi]);
      // soft pack: gentle low-pass so nothing is sharp
      if (pack === 'soft') { let lp = 0; for (let i = 0; i < pcm.length; i++) pcm[i] = lp += 0.35 * (pcm[i] - lp); }
      const peak = pcm.reduce((m, s) => Math.max(m, Math.abs(s)), 0) || 1;
      const gain = Math.pow(10, def[0] / 20) / peak;
      for (let i = 0; i < pcm.length; i++) pcm[i] *= gain;
      enc.configure({ sampleRate: RATE, channels: 1, vbrQuality: 4 });
      const ogg = Buffer.concat([Buffer.from(enc.encode([pcm])), Buffer.from(enc.finalize())]);
      fs.writeFileSync(path.join(dir, name + '.ogg'), ogg);
    }
    for (const [event, file] of Object.entries(EVENTS)) {
      sounds[`ui.${pack}.${event}`] = { sounds: [{ name: `stellar:ui/${pack}/${file}`, stream: false, preload: false }] };
    }
    console.log(pack, 'done');
  });
  fs.writeFileSync(soundsPath, JSON.stringify(sounds, null, 2) + '\n');
})();
