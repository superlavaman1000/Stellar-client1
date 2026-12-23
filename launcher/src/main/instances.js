// Profiles ("instances"): each is its own folder with its own Minecraft version, loader, mods and saves.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const paths = require('./paths');
const safeJson = require('./safe-json');

function dir(id) {
  if (!/^[a-z0-9-]+$/.test(String(id))) throw new Error('Invalid instance id');
  return path.join(paths.instances(), id);
}

/** A version ends up in file paths, and these can come from a modpack or another launcher's files. */
function checkVersions({ mcVersion, loaderVersion }) {
  if (mcVersion !== undefined && !paths.isVersionName(mcVersion)) throw new Error('That isn\'t a Minecraft version');
  if (loaderVersion && !paths.isVersionName(loaderVersion)) throw new Error('That isn\'t a Fabric Loader version');
}

function write(instance) {
  fs.mkdirSync(dir(instance.id), { recursive: true });
  safeJson.write(path.join(dir(instance.id), 'instance.json'), instance);
}

function get(id) {
  return safeJson.read(path.join(dir(id), 'instance.json'));
}

/**
 * Every profile, the last played first. One whose file another program holds right now is left out; with
 * { all: true } that is an error instead, for whoever would act on a profile not being there.
 */
function list({ all = false } = {}) {
  fs.mkdirSync(paths.instances(), { recursive: true });
  const result = [];
  for (const entry of fs.readdirSync(paths.instances(), { withFileTypes: true })) {
    if (!entry.isDirectory()) continue;
    try {
      result.push(get(entry.name));
    } catch (err) {
      if (all && safeJson.isUnread(err)) throw err;
      // not an instance folder
    }
  }
  return result.sort((a, b) => (b.lastPlayed || b.created) - (a.lastPlayed || a.created));
}

function create({ name, mcVersion, loader }) {
  const cleanName = String(name || '').trim().slice(0, 40);
  if (!cleanName) throw new Error('Give the instance a name');
  if (!mcVersion) throw new Error('Pick a Minecraft version');
  checkVersions({ mcVersion: String(mcVersion) });
  const slug = cleanName.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'instance';
  const instance = {
    id: `${slug}-${crypto.randomBytes(3).toString('hex')}`,
    name: cleanName,
    mcVersion: String(mcVersion),
    loader: loader === 'fabric' ? 'fabric' : 'vanilla',
    loaderVersion: null,
    created: Date.now(),
    lastPlayed: null,
  };
  write(instance);
  fs.mkdirSync(path.join(dir(instance.id), 'mods'), { recursive: true });
  return instance;
}

const EDITABLE = ['name', 'lastPlayed', 'loaderVersion', 'mods', 'packs', 'modpack', 'stellar'];

function update(id, patch) {
  checkVersions({ loaderVersion: patch.loaderVersion });
  const instance = get(id);
  for (const key of EDITABLE) {
    if (key in patch) instance[key] = patch[key];
  }
  if (typeof instance.name === 'string') instance.name = instance.name.trim().slice(0, 40) || 'Instance';
  write(instance);
  return instance;
}

function remove(id) {
  fs.rmSync(dir(id), { recursive: true, force: true });
}

/**
 * Moves an instance to another Minecraft version and Fabric loader (the Stellar profile follows the
 * Minecraft version its mod is built for, see stellar.js). Not reachable from the window.
 */
function setVersion(id, mcVersion, loaderVersion, extra = {}) {
  checkVersions({ mcVersion: String(mcVersion), loaderVersion });
  const instance = get(id);
  Object.assign(instance, extra, { mcVersion: String(mcVersion), loaderVersion: loaderVersion || null });
  write(instance);
  return instance;
}

/**
 * Sets any fields of instance.json. For the launcher's own bookkeeping ("Add Stellar", play time):
 * not reachable from the window, which may only rename an instance (rename below).
 */
function set(id, fields) {
  checkVersions(fields);
  const instance = get(id);
  Object.assign(instance, fields);
  write(instance);
  return instance;
}

/** The one change the window may make to an instance directly. */
function rename(id, name) {
  const clean = String(name ?? '').trim();
  // An empty name keeps the one it had.
  return clean ? update(id, { name: clean }) : get(id);
}

/** After a game closes: one more launch and the time it ran, for the Home page's stats. */
function addPlayTime(id, ms) {
  const instance = get(id);
  instance.launches = (Number(instance.launches) || 0) + 1;
  instance.playMs = (Number(instance.playMs) || 0) + Math.max(0, Math.round(Number(ms) || 0));
  write(instance);
  return instance;
}

/** The profile's own settings (profile-settings.js): applies a change, returns the instance. */
function saveSettings(id, patch) {
  const instance = get(id);
  instance.settings = require('./profile-settings').apply(instance.settings, patch);
  write(instance);
  return instance;
}

/** A picture for the profile's tile (a small data: URL), or null for the usual tile. */
function setIcon(id, dataUrl) {
  if (dataUrl !== null && !/^data:image\/(png|jpeg|webp);base64,[A-Za-z0-9+/=]+$/.test(String(dataUrl))) throw new Error('That picture can\'t be used');
  if (dataUrl && dataUrl.length > 400000) throw new Error('That picture is too big');
  return set(id, { icon: dataUrl });
}

/**
 * A copy of a profile: its own folder with the same mods, worlds, packs and settings, named "<name> (copy)".
 * A copy of the Stellar Client profile is an ordinary profile with Add Stellar on (there is one Stellar profile).
 */
async function duplicate(id) {
  const source = get(id);
  const name = `${source.name} (copy)`.slice(0, 40);
  const slug = name.toLowerCase().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '') || 'instance';
  const copyId = `${slug}-${crypto.randomBytes(3).toString('hex')}`;
  await fs.promises.cp(dir(id), dir(copyId), {
    recursive: true,
    // logs and crash reports belong to the original, and so does instance.json with its backup: a copy of the
    // backup would turn the new profile into the original if it were ever needed
    filter: (src) => !/^((logs|crash-reports)([\\/]|$)|instance\.json(\.bak|\.tmp)?$)/.test(path.relative(dir(id), src)),
  });
  const copy = { ...source, id: copyId, name, created: Date.now(), lastPlayed: null, launches: 0, playMs: 0 };
  if (source.stellar) {
    copy.stellar = false;
    copy.addStellar = true;
  }
  write(copy);
  return copy;
}

module.exports = { dir, get, list, create, update, remove, setVersion, set, rename, addPlayTime, saveSettings, setIcon, duplicate };
