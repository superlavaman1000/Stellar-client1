// Asks Windows to run the game on the fast graphics card. A laptop with two (one built into the processor, one
// for games) can otherwise start Java on the slow one. This is the same per-app choice as Windows Settings >
// Display > Graphics: a value named after the program's path under UserGpuPreferences, for this user only.
//
// Each Java is asked for once and remembered in gpu-preference.json, so a choice the player makes in Windows
// afterwards is never overwritten; one that was already there is left alone too. Switching the setting off takes
// back only what the launcher wrote.
const fs = require('fs');
const path = require('path');
const { execFile } = require('child_process');
const paths = require('./paths');

const KEY = 'HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences';
const FAST = 'GpuPreference=2;';

/** Runs reg.exe; resolves to its output, or null when it fails (for a query: no such value). */
function reg(args) {
  return new Promise((resolve) => {
    execFile('reg.exe', args, { windowsHide: true, timeout: 3000 }, (err, stdout) => resolve(err ? null : String(stdout)));
  });
}

const file = () => path.join(paths.root(), 'gpu-preference.json');

/** { "<java path>": true when the launcher wrote the value, false when the player's own was there }. */
function load() {
  try {
    const saved = JSON.parse(fs.readFileSync(file(), 'utf8'));
    return saved && typeof saved === 'object' && !Array.isArray(saved) ? saved : {};
  } catch {
    return {};
  }
}

function save(done) {
  try {
    fs.mkdirSync(paths.root(), { recursive: true });
    fs.writeFileSync(file(), JSON.stringify(done, null, 2));
  } catch {
    // read-only folder: asked again next time
  }
}

/** The data of a value in `reg query` output, or null. */
function valueIn(output) {
  const m = /\sREG_SZ\s+(.*?)\s*$/m.exec(output || '');
  return m ? m[1] : null;
}

/**
 * Before the game starts with this Java. on: the "Use the fast graphics card" setting. Returns a line for the
 * game log when something changed, else null. Never throws: the game starts either way.
 * deps (for tests): { platform, reg(args) }.
 */
async function apply(javaPath, on, deps = {}) {
  const run = deps.reg || reg;
  // A bare "java" from the PATH can't be named to Windows.
  if ((deps.platform || process.platform) !== 'win32' || !path.win32.isAbsolute(String(javaPath || ''))) return null;
  const java = path.win32.normalize(javaPath);
  const done = load();
  if (!on) {
    if (!(java in done)) return null;
    let note = null;
    if (done[java] && valueIn(await run(['query', KEY, '/v', java])) === FAST) {
      if ((await run(['delete', KEY, '/v', java, '/f'])) === null) return null; // try again next launch
      note = 'Windows picks the graphics card for Minecraft again.';
    }
    delete done[java];
    save(done);
    return note;
  }
  if (java in done) return null;
  if (valueIn(await run(['query', KEY, '/v', java])) !== null) {
    done[java] = false;
    save(done);
    return null;
  }
  if ((await run(['add', KEY, '/v', java, '/t', 'REG_SZ', '/d', FAST, '/f'])) === null) return null;
  done[java] = true;
  save(done);
  return 'Asked Windows to run Minecraft on the fast graphics card (Settings > Use the fast graphics card).';
}

module.exports = { apply, valueIn, KEY, FAST };
