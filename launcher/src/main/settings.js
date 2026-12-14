// Launcher settings, saved as settings.json in the launcher folder.
const fs = require('fs');
const path = require('path');
const paths = require('./paths');

const DEFAULTS = {
  username: 'Player',
  memoryMb: 4096,
  javaPath: '',
  showSnapshots: false,
  socialUrl: '',
  gcPreset: 'optimized',
};

let cache = null;

const file = () => path.join(paths.root(), 'settings.json');

function get() {
  if (!cache) {
    try {
      cache = { ...DEFAULTS, ...JSON.parse(fs.readFileSync(file(), 'utf8')) };
    } catch {
      cache = { ...DEFAULTS };
    }
  }
  return { ...cache };
}

function save(patch) {
  const next = { ...get() };
  if ('username' in patch) {
    const name = String(patch.username).trim();
    if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) {
      throw new Error('Username must be 3–16 characters: letters, numbers or _');
    }
    next.username = name;
  }
  if ('memoryMb' in patch) next.memoryMb = Math.max(1024, Math.min(65536, Math.round(Number(patch.memoryMb) || 4096)));
  if ('javaPath' in patch) next.javaPath = String(patch.javaPath).trim();
  if ('showSnapshots' in patch) next.showSnapshots = Boolean(patch.showSnapshots);
  if ('gcPreset' in patch) next.gcPreset = ['optimized', 'lowlatency', 'default'].includes(patch.gcPreset) ? patch.gcPreset : 'optimized';
  if ('socialUrl' in patch) {
    const value = String(patch.socialUrl).trim();
    if (value && !/^wss?:\/\/[^\s]+$/.test(value)) throw new Error('The Social server address must start with ws:// or wss://');
    next.socialUrl = value;
  }

  fs.mkdirSync(paths.root(), { recursive: true });
  fs.writeFileSync(file(), JSON.stringify(next, null, 2));
  cache = next;
  return { ...next };
}

module.exports = { get, save };
