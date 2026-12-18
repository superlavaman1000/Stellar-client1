// Profiles ("instances"): each is its own folder with its own Minecraft version, loader, mods and saves.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const paths = require('./paths');

function dir(id) {
  if (!/^[a-z0-9-]+$/.test(String(id))) throw new Error('Invalid instance id');
  return path.join(paths.instances(), id);
}

function write(instance) {
  fs.mkdirSync(dir(instance.id), { recursive: true });
  fs.writeFileSync(path.join(dir(instance.id), 'instance.json'), JSON.stringify(instance, null, 2));
}

function get(id) {
  return JSON.parse(fs.readFileSync(path.join(dir(id), 'instance.json'), 'utf8'));
}

function list() {
  fs.mkdirSync(paths.instances(), { recursive: true });
  const result = [];
  for (const entry of fs.readdirSync(paths.instances(), { withFileTypes: true })) {
    if (!entry.isDirectory()) continue;
    try {
      result.push(get(entry.name));
    } catch {
      // not an instance folder
    }
  }
  return result.sort((a, b) => (b.lastPlayed || b.created) - (a.lastPlayed || a.created));
}

function create({ name, mcVersion, loader }) {
  const cleanName = String(name || '').trim().slice(0, 40);
  if (!cleanName) throw new Error('Give the instance a name');
  if (!mcVersion) throw new Error('Pick a Minecraft version');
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
  const instance = get(id);
  Object.assign(instance, extra, { mcVersion: String(mcVersion), loaderVersion: loaderVersion || null });
  write(instance);
  return instance;
}

module.exports = { dir, get, list, create, update, remove, setVersion };
