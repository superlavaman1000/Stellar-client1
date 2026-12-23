// Launcher settings, saved as settings.json in the launcher folder.
const fs = require('fs');
const path = require('path');
const os = require('os');
const paths = require('./paths');
const appearance = require('./appearance');
const safeJson = require('./safe-json');
const { PRESETS } = require('./jvm-args');
const { CHOICES: GRAPHICS_CARDS } = require('./gpu-preference');

/** Memory for Minecraft that leaves the rest of the PC room to breathe: 4 GB, less on small machines. */
function defaultMemoryMb() {
  const totalGb = os.totalmem() / 1024 ** 3;
  if (totalGb <= 6) return 2048;
  if (totalGb <= 8) return 3072;
  return 4096;
}

const DEFAULTS = {
  username: 'Player',
  memoryMb: defaultMemoryMb(),
  javaPath: '',
  showSnapshots: false,
  socialUrl: '',
  gcPreset: 'optimized',
  /** Which graphics card Windows gives the game: 'auto' (Windows decides), 'high' or 'low' (gpu-preference.js). */
  graphicsCard: 'auto',
  jvmArgs: '',
  joinServer: '',
  afterLaunch: 'keep',
  /** Show "In the Stellar Launcher" / "Playing Stellar Client" on your Discord profile. */
  discordRpc: true,
  /** Stellar Social (friends, party, messages, the Store). Off: the launcher never connects or sends anything. */
  social: true,
  /** Theme, background, sidebar and the rest of Settings > Appearance (appearance.js cleans and fills it). */
  appearance: appearance.defaults(),
};

let cache = null;

/** A server address Minecraft can join: host name or IP, with an optional port. */
function isServerAddress(value) {
  return /^[A-Za-z0-9.-]+(:\d{1,5})?$/.test(String(value));
}

const file = () => path.join(paths.root(), 'settings.json');

/** Reads settings.json once. Throws when it is there but another program holds it: then nobody knows what it says. */
function load() {
  if (cache) return;
  let saved = {};
  try {
    saved = safeJson.read(file());
  } catch (err) {
    if (safeJson.isUnread(err)) throw new Error('settings.json is open in another program. Try again in a moment.', { cause: err });
    // missing, or damaged with its backup: the defaults
  }
  cache = { ...DEFAULTS, ...saved };
}

function get() {
  let now;
  try {
    load();
    now = cache;
  } catch {
    // Only for this moment, not remembered. What the player may have switched off for good stays off.
    now = { ...DEFAULTS, social: false, discordRpc: false };
  }
  return { ...now, appearance: appearance.sanitize(now.appearance) };
}

function save(patch) {
  load(); // never the defaults of a moment over the player's settings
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
  if ('discordRpc' in patch) next.discordRpc = Boolean(patch.discordRpc);
  if ('social' in patch) next.social = Boolean(patch.social);
  if ('gcPreset' in patch) next.gcPreset = PRESETS.includes(patch.gcPreset) ? patch.gcPreset : 'optimized';
  if ('graphicsCard' in patch) next.graphicsCard = GRAPHICS_CARDS.includes(patch.graphicsCard) ? patch.graphicsCard : 'auto';
  if ('afterLaunch' in patch) next.afterLaunch = ['keep', 'minimize', 'tray'].includes(patch.afterLaunch) ? patch.afterLaunch : 'keep';
  if ('jvmArgs' in patch) {
    const value = String(patch.jvmArgs).trim().replace(/\s+/g, ' ');
    const bad = value.split(' ').find((a) => a && !a.startsWith('-'));
    if (bad) throw new Error(`JVM arguments must each start with "-" ("${bad}" doesn't)`);
    if (value.length > 1000) throw new Error('JVM arguments are too long');
    next.jvmArgs = value;
  }
  if ('joinServer' in patch) {
    const value = String(patch.joinServer).trim();
    if (value && !isServerAddress(value)) throw new Error('Server address should look like play.example.net or 1.2.3.4:25565');
    next.joinServer = value;
  }
  if ('socialUrl' in patch) {
    const value = String(patch.socialUrl).trim();
    if (value && !/^wss?:\/\/[^\s]+$/.test(value)) throw new Error('The Social server address must start with ws:// or wss://');
    next.socialUrl = value;
  }
  // A change to the look: only the keys sent change, and the result is always a complete, valid appearance.
  if ('appearance' in patch) next.appearance = appearance.merge(next.appearance, patch.appearance);

  return write(next);
}

function write(next) {
  fs.mkdirSync(paths.root(), { recursive: true });
  safeJson.write(file(), next);
  cache = next;
  return { ...next };
}

/**
 * Remembers that a Microsoft account that owns Minecraft signed in on this PC (see devmode.js).
 * Not settable from the window: only a real sign-in calls this.
 */
function markVerified() {
  if (get().msaVerified === true) return;
  try {
    load();
    write({ ...get(), msaVerified: true });
  } catch {
    // read-only folder, or the file is held: try again on the next sign-in
  }
}

module.exports = { get, save, isServerAddress, markVerified };
