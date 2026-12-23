// The "Graphics card" setting: which card Windows gives the game on a PC with two (most laptops). It's the same
// per-app choice as Windows' own Settings > System > Display > Graphics, kept in the registry under the
// program's path. "Auto" never touches it, and choosing Auto again puts back what was there before.
const fs = require('fs');
const path = require('path');
const { execFile } = require('child_process');
const paths = require('./paths');
const safeJson = require('./safe-json');

const CHOICES = ['auto', 'high', 'low'];
const NUMBER = { low: '1', high: '2' };
const KEY = 'HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences';

const REG = path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'reg.exe');
const runReg = (args) => new Promise((resolve, reject) =>
  execFile(REG, args, { windowsHide: true, timeout: 5000 }, (err, stdout) => (err ? reject(err) : resolve(String(stdout))))
);

/** The registry, one value per program. A value also holds other settings, such as "SwapEffectUpgradeEnable=1;". */
const registry = {
  read: async (exe) => {
    try {
      return /\sREG_SZ[ \t]+(.*?)\s*$/m.exec(await runReg(['query', KEY, '/v', exe]))?.[1] ?? null;
    } catch {
      return null; // no such value
    }
  },
  write: (exe, value) => runReg(['add', KEY, '/v', exe, '/t', 'REG_SZ', '/d', value, '/f']),
  remove: (exe) => runReg(['delete', KEY, '/v', exe, '/f']),
};

const preferenceOf = (value) => /(?:^|;)\s*GpuPreference=(\d+)/i.exec(value || '')?.[1] ?? null;

/** The value with another GpuPreference (null: none), everything else in it kept. */
function withPreference(value, number) {
  const rest = String(value || '').split(';').map((s) => s.trim()).filter((s) => s && !/^GpuPreference=/i.test(s));
  if (number !== null) rest.push(`GpuPreference=${number}`);
  return rest.map((s) => `${s};`).join('');
}

// What this launcher changed: { "C:\...\javaw.exe": { before: "0" or null, set: "2" } }.
const recordFile = () => path.join(paths.root(), 'graphics-card.json');
function readRecord() {
  try {
    return safeJson.read(recordFile());
  } catch (err) {
    // held by another program: starting over would lose what Auto has to put back
    if (safeJson.isUnread(err)) throw err;
    return {};
  }
}
function writeRecord(record) {
  if (Object.keys(record).length) safeJson.write(recordFile(), record);
  else for (const end of ['', '.bak']) fs.rmSync(recordFile() + end, { force: true });
}

async function put(exe, choice, reg) {
  const record = readRecord();
  const mine = record[exe];
  if (choice === 'auto' && !mine) return;
  const value = await reg.read(exe);
  const now = preferenceOf(value);
  // Changed in Windows' settings since: that is the player's own choice, and what Auto goes back to.
  const before = mine && now === mine.set ? mine.before : now;
  if (choice === 'auto') {
    if (now === mine.set) {
      const next = withPreference(value, mine.before);
      if (next) await reg.write(exe, next);
      else await reg.remove(exe);
    }
    delete record[exe];
    writeRecord(record);
    return;
  }
  const set = NUMBER[choice];
  if (now === set) return;
  // Written down first, so it can be undone whatever happens next.
  record[exe] = { before, set };
  writeRecord(record);
  await reg.write(exe, withPreference(value, set));
}

// One change at a time: saving Settings while a game starts must not mix up the record.
let queue = Promise.resolve();
const inTurn = (fn) => {
  const next = queue.then(fn);
  queue = next.catch(() => {});
  return next;
};

/** Before a game starts: gives this Java the chosen card. Does nothing on Auto when nothing was ever changed. */
function apply(javaPath, choice, { reg = registry, platform = process.platform } = {}) {
  if (platform !== 'win32' || !CHOICES.includes(choice) || !path.win32.isAbsolute(String(javaPath || ''))) return Promise.resolve();
  const exe = path.win32.normalize(javaPath);
  return inTurn(() => put(exe, choice, reg));
}

/** After the setting changed: every Java this launcher changed before follows it, or gets its old choice back. */
function changed(choice, { reg = registry, platform = process.platform } = {}) {
  if (platform !== 'win32' || !CHOICES.includes(choice)) return Promise.resolve();
  return inTurn(async () => {
    for (const exe of Object.keys(readRecord())) await put(exe, choice, reg);
  });
}

module.exports = { CHOICES, apply, changed, registry };
