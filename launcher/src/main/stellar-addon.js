// "Add Stellar": Stellar Client in your own instances and imported modpacks.
//
// The built-in Stellar Client profile (stellar.js) follows the mod: it moves to the Minecraft version the
// mod is built for and brings its own performance mods. Your own instances are yours, so here the rules
// are the other way round. With the switch on (it is, until the player turns
// it off), pressing Play puts the Stellar mod jar and what it cannot run without (Fabric Loader, Fabric API) into the instance and keeps them current. The instance's
// Minecraft version and every other mod stay exactly as they are. When the instance is on a Minecraft
// version Stellar isn't built for, the switch says which version it needs instead of installing anything.
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const modrinth = require('./modrinth');
const stellar = require('./stellar');
const stellarVersions = require('./stellar-versions');
const wardrobe = require('./wardrobe');
const { latestFabricLoader } = require('./versions');

const MOD_ID = 'stellar';
const MOD_FILE = stellar.MOD_FILE;
/** Fabric API's mod id, and the id its jar went by on old Minecraft versions. */
const FABRIC_API_IDS = ['fabric-api', 'fabric'];
const FABRIC_API_PROJECT = 'fabric-api';

/** A mod jar's fabric.mod.json ({ id, version, depends, ... }), or null when it has none. */
function modMeta(jar) {
  try {
    const entry = new AdmZip(jar).getEntry('fabric.mod.json');
    if (!entry) return null;
    const meta = JSON.parse(entry.getData().toString('utf8').replace(/^﻿/, ''));
    return meta && typeof meta === 'object' ? meta : null;
  } catch {
    return null;
  }
}

/** Every jar in a mods folder: [{ file, enabled, id, meta }]. A mod that is turned off ends in ".disabled". */
function scanMods(modsDir) {
  let files = [];
  try {
    files = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar') || f.endsWith('.jar.disabled'));
  } catch {
    return [];
  }
  return files.map((name) => {
    const meta = modMeta(path.join(modsDir, name));
    return { file: name.replace(/\.disabled$/, ''), enabled: !name.endsWith('.disabled'), id: meta?.id || null, meta };
  });
}

/** "0.16.14" from ">=0.16.14" (the oldest Fabric Loader a mod runs on), or null when it says nothing usable. */
function minLoaderVersion(dep) {
  const text = Array.isArray(dep) ? (dep.length === 1 ? dep[0] : null) : dep;
  const m = /^>=\s*(\d+(?:\.\d+){1,3})$/.exec(String(text || '').trim());
  return m ? m[1] : null;
}

/** Compares dotted version numbers ("0.16.9" < "0.16.14"); anything after the numbers is ignored. */
function compareVersions(a, b) {
  const nums = (v) => String(v).split(/[.+-]/).map((x) => parseInt(x, 10)).filter((n) => Number.isFinite(n));
  const x = nums(a);
  const y = nums(b);
  for (let i = 0; i < Math.max(x.length, y.length); i++) {
    const d = (x[i] || 0) - (y[i] || 0);
    if (d) return d < 0 ? -1 : 1;
  }
  return 0;
}

/**
 * The Minecraft version Stellar Client plays: the Stellar Client profile's (picked next to Launch), else the
 * version this launcher starts new profiles on. { mcVersion, dep }: dep is the "minecraft" dependency of the
 * Stellar mod this PC already has for that version (so "~26.3" also takes 26.3.1), or null when there is none.
 */
function supported() {
  const profile = instances.list().find((i) => i.stellar);
  const mcVersion = profile?.mcVersion || stellar.STELLAR_MC_VERSION;
  const jar = stellar.knownModJar(mcVersion);
  const dep = jar ? modMeta(jar)?.depends?.minecraft : null;
  return { mcVersion, dep: dep || null };
}

/** What decide() goes by for one instance: its own Minecraft version when Stellar has a jar for it, else supported(). */
function needsFor(instance) {
  const own = supported();
  if (versionFits(instance.mcVersion, own)) return own;
  if (stellarVersions.builtVersions().includes(instance.mcVersion)) return { mcVersion: instance.mcVersion, dep: null };
  return own;
}

/** Is this instance's Minecraft version one the Stellar mod runs on? */
function versionFits(mcVersion, needs) {
  if (needs.dep) {
    const fits = stellar.minecraftMatches(needs.dep, mcVersion);
    if (fits !== null) return fits;
  }
  return String(mcVersion) === String(needs.mcVersion);
}

/**
 * The decision, with no side effects: can Stellar be added to this instance, and what should the switch
 * say? needs = needsFor(instance). Returns { state, ok, needs, switchesLoader, message }:
 *   builtin        the Stellar Client profile itself: Stellar is always part of it
 *   ready          a Fabric instance on a Minecraft version Stellar supports
 *   needs-fabric   a vanilla instance on a supported version: adding Stellar also switches it to Fabric
 *   wrong-version  any other Minecraft version: nothing is installed, the message names the one needed
 */
function decide(instance, needs) {
  const want = needs.mcVersion;
  if (instance.stellar) {
    return { state: 'builtin', ok: true, needs: want, switchesLoader: false, message: 'This is the Stellar Client profile: Stellar is always part of it.' };
  }
  if (!versionFits(instance.mcVersion, needs)) {
    return {
      state: 'wrong-version',
      ok: false,
      needs: want,
      switchesLoader: false,
      message: `Stellar Client needs Minecraft ${want} or another version it is made for. This instance is on Minecraft ${instance.mcVersion}, so Stellar can't be added to it. Create an instance on Minecraft ${want} to play with Stellar.`,
    };
  }
  if (instance.loader !== 'fabric') {
    return {
      state: 'needs-fabric',
      ok: true,
      needs: want,
      switchesLoader: true,
      message: 'Turn this on to play with Stellar here. It is a Fabric mod, so Play switches this instance from vanilla to Fabric; your worlds and settings stay as they are.',
    };
  }
  return {
    state: 'ready',
    ok: true,
    needs: want,
    switchesLoader: false,
    message: 'Turn this on to play with Stellar here: Play installs the Stellar Client mod and Fabric API and keeps them up to date. Your other mods are left alone.',
  };
}

const modsDirOf = (id) => path.join(instances.dir(id), 'mods');

/** What the instance page shows: the decision plus whether the switch is on and the mod is in place. */
function info(instanceId) {
  const instance = instances.get(instanceId);
  const verdict = decide(instance, needsFor(instance));
  const installed = fs.existsSync(path.join(modsDirOf(instanceId), MOD_FILE));
  // On unless the player turned it off: a version Stellar has a jar for gets it by itself (atLaunch).
  return { ...verdict, on: Boolean(instance.stellar || instance.addStellar || (verdict.ok && instance.addStellar !== false)), installed };
}

/**
 * Turns "Add Stellar" on or off. On: refused with the reason when the instance can't run Stellar; a
 * vanilla instance becomes a Fabric one. Nothing is downloaded here: the mod arrives on the next Play.
 * Off: the Stellar mod jar the launcher put there is removed; an instance that was vanilla before goes
 * back to vanilla when no other mod is left in it. Fabric API stays if anything else is installed.
 */
function setEnabled(instanceId, on) {
  let instance = instances.get(instanceId);
  if (instance.stellar) throw new Error('Stellar is always part of the Stellar Client profile');
  const modsDir = modsDirOf(instanceId);
  if (on) {
    const verdict = decide(instance, needsFor(instance));
    if (!verdict.ok) throw new Error(verdict.message);
    const fields = { addStellar: true };
    if (instance.loader !== 'fabric') Object.assign(fields, { loader: 'fabric', loaderVersion: null, addStellarWasVanilla: true });
    fs.mkdirSync(modsDir, { recursive: true });
    return instances.set(instanceId, fields);
  }

  const target = path.join(modsDir, MOD_FILE);
  fs.rmSync(target, { force: true });
  fs.rmSync(`${target}.disabled`, { force: true });
  const fields = { addStellar: false };
  if (instance.addStellarWasVanilla) {
    // Only what the launcher added for Stellar may be left: then the instance is vanilla again.
    const apiId = instance.addStellarFabricApi;
    const apiFile = apiId ? instance.mods?.[apiId]?.filename : null;
    const others = scanMods(modsDir).filter((m) => m.file !== apiFile);
    if (!others.length) {
      if (apiId && instance.mods?.[apiId]) modrinth.removeMod(instanceId, apiId);
      Object.assign(fields, { loader: 'vanilla', loaderVersion: null, addStellarWasVanilla: false, addStellarFabricApi: null });
    }
  }
  instance = instances.set(instanceId, fields);
  return instance;
}

/**
 * Before a launch of an instance with "Add Stellar" on: puts the newest Stellar mod jar in its mods
 * folder with Fabric API, and a new enough Fabric Loader. Never changes the instance's Minecraft version
 * and never removes, replaces or turns off another mod.
 *
 * Returns { active, notes, notice }. active: the game will start with Stellar. notes go to the game log.
 * notice is shown to the player when Stellar could not be added (the game still starts, without it).
 * Throws only when starting would crash: Stellar is in the instance but something it needs can't be.
 *
 * deps (for tests): { findModJar(progress, mcVersion), installMod(instanceId, project), latestFabricLoader(mcVersion) }.
 */
async function prepare(instanceId, progress = () => {}, deps = {}) {
  const findModJar = deps.findModJar || stellar.findModJar;
  const installMod = deps.installMod || modrinth.installMod;
  const latestLoader = deps.latestFabricLoader || latestFabricLoader;
  const notes = [];
  let instance = instances.get(instanceId);
  if (!instance.addStellar || instance.stellar) return { active: false, notes, notice: null };

  const modsDir = modsDirOf(instanceId);
  const target = path.join(modsDir, MOD_FILE);
  const skip = (notice) => {
    // Our own jar must not stay behind for a game it can't run in.
    fs.rmSync(target, { force: true });
    return { active: false, notes, notice };
  };
  if (instance.loader !== 'fabric') {
    return skip(`Stellar Client wasn't added to ${instance.name}: it needs a Fabric instance. Turn Add Stellar off and on again to switch this one to Fabric.`);
  }
  fs.mkdirSync(modsDir, { recursive: true });

  let jar = null;
  try {
    jar = await findModJar(progress, instance.mcVersion);
  } catch (err) {
    console.warn('[Stellar] Add Stellar: no Stellar Client jar:', err?.message || err);
  }
  const mods = scanMods(modsDir);
  // A copy of Stellar the player put there themselves, under another file name: theirs to manage.
  const own = mods.find((m) => m.id === MOD_ID && m.file !== MOD_FILE && m.enabled);
  if (own) {
    notes.push(`${instance.name} already has its own Stellar Client (${own.file}), so the launcher didn't add a second one.`);
    fs.rmSync(target, { force: true });
    jar = null;
  }

  // The Minecraft version decides: the instance never moves, so a mod built for another version is left out.
  const placed = own ? null : mods.find((m) => m.file === MOD_FILE && m.enabled);
  const fits = (meta) => {
    const dep = meta?.depends?.minecraft;
    if (!dep) return true;
    return versionFits(instance.mcVersion, { dep, mcVersion: stellar.exactMinecraftVersion(dep) });
  };
  const wants = (meta) => stellar.exactMinecraftVersion(meta?.depends?.minecraft) || 'another Minecraft version';
  let jarMeta = jar ? modMeta(jar) : null;
  if (jar && !fits(jarMeta)) {
    const newest = wants(jarMeta);
    if (placed && fits(placed.meta)) {
      notes.push(`The newest Stellar Client is for Minecraft ${newest}. ${instance.name} stays on Minecraft ${instance.mcVersion} with the Stellar Client it already has.`);
      jar = null;
      jarMeta = null;
    } else {
      return skip(`Stellar Client wasn't added to ${instance.name}: it needs Minecraft ${newest} and this instance is on Minecraft ${instance.mcVersion}.`);
    }
  }
  if (!jar && placed && !fits(placed.meta)) {
    return skip(`Stellar Client was taken out of ${instance.name}: it needs Minecraft ${wants(placed.meta)} and this instance is on Minecraft ${instance.mcVersion}.`);
  }
  if (!jar && !placed && !own) {
    return skip(`Stellar Client couldn't be downloaded, so ${instance.name} starts without it this time. Check your internet connection.`);
  }

  // From here Stellar will be in the game, so everything it needs has to be there too.
  const meta = jarMeta || placed?.meta || own?.meta || {};
  const needLoader = minLoaderVersion(meta.depends?.fabricloader);
  if (needLoader && instance.loaderVersion && compareVersions(instance.loaderVersion, needLoader) < 0) {
    progress({ stage: 'Updating Fabric Loader for Stellar Client', done: 0, total: 1 });
    let newer;
    try {
      newer = await latestLoader(instance.mcVersion);
    } catch (err) {
      throw new Error(`Stellar Client needs Fabric Loader ${needLoader} or newer, and ${instance.name} has ${instance.loaderVersion}. The newer one couldn't be downloaded: check your internet connection, or turn Add Stellar off for this instance.`, { cause: err });
    }
    if (compareVersions(newer, needLoader) < 0) {
      throw new Error(`Stellar Client needs Fabric Loader ${needLoader} or newer, and Fabric's newest for Minecraft ${instance.mcVersion} is ${newer}. Turn Add Stellar off for this instance to play without it.`);
    }
    notes.push(`Fabric Loader updated from ${instance.loaderVersion} to ${newer}: Stellar Client needs ${needLoader} or newer.`);
    instance = instances.update(instanceId, { loaderVersion: newer });
  }

  if (meta.depends?.['fabric-api'] !== undefined || !meta.depends) {
    const isApi = (m) => FABRIC_API_IDS.includes(m.id);
    const apiJar = mods.find((m) => isApi(m) && m.enabled) || mods.find(isApi);
    const tracked = Object.values(instance.mods || {}).find((m) => m.slug === FABRIC_API_PROJECT);
    const trackedFile = tracked ? mods.find((m) => m.file === tracked.filename) : null;
    const present = apiJar || trackedFile;
    if (present && !present.enabled) {
      // Stellar can't start without it; turning it back on deletes nothing.
      modrinth.setModEnabled(instanceId, present.file, true);
      notes.push('Fabric API was turned back on: Stellar Client needs it.');
    } else if (!present) {
      progress({ stage: 'Installing Fabric API for Stellar Client', done: 0, total: 1 });
      try {
        const added = await installMod(instanceId, FABRIC_API_PROJECT);
        const api = (added || []).find((m) => m.slug === FABRIC_API_PROJECT) || (added || [])[0];
        if (api?.projectId) instances.set(instanceId, { addStellarFabricApi: api.projectId });
        notes.push('Installed Fabric API, which Stellar Client needs.');
      } catch (err) {
        throw new Error(`Stellar Client needs Fabric API, and it couldn't be installed into ${instance.name} (${err?.message || err}). Check your internet connection, or turn Add Stellar off for this instance.`, { cause: err });
      }
    }
  }

  if (jar) {
    progress({ stage: 'Installing Stellar Client', done: 0, total: 1 });
    fs.rmSync(`${target}.disabled`, { force: true });
    fs.copyFileSync(jar, target);
  }
  // cosmetics picked in the launcher since the last game
  try {
    wardrobe.seed(instanceId);
  } catch {
    // keep the game's own outfit
  }
  return { active: true, notes, notice: null };
}

/**
 * At every launch. The switch on: prepare(). Turned off by the player (addStellar: false): nothing. Never touched:
 * Stellar goes in by itself on every Minecraft version it has a jar for (a vanilla instance becomes a Fabric one).
 * If that doesn't work out this time (offline, no jar), the instance is put back as it was and starts without
 * Stellar, and the next launch tries again: an instance that played yesterday must still play today.
 * Returns what prepare() returns; same deps.
 */
async function atLaunch(instanceId, progress = () => {}, deps = {}) {
  const before = instances.get(instanceId);
  if (before.addStellar) return prepare(instanceId, progress, deps);
  if (before.stellar || before.addStellar === false || !decide(before, needsFor(before)).ok) return { active: false, notes: [], notice: null };
  let result;
  try {
    const instance = setEnabled(instanceId, true);
    if (!instance.loaderVersion) {
      progress({ stage: 'Finding Fabric loader', done: 0, total: 1 });
      instances.update(instanceId, { loaderVersion: await (deps.latestFabricLoader || latestFabricLoader)(instance.mcVersion) });
    }
    result = await prepare(instanceId, progress, deps);
  } catch (err) {
    console.warn('[Stellar] Stellar was not added:', err?.message || err);
    result = { active: false, notes: [`Stellar Client wasn't added: ${err?.message || err}`], notice: `Stellar Client couldn't be added to ${before.name}, so it starts without it this time. Check your internet connection.` };
  }
  if (result.active) return result;
  fs.rmSync(path.join(modsDirOf(instanceId), MOD_FILE), { force: true });
  instances.set(instanceId, { addStellar: null, addStellarWasVanilla: false, loader: before.loader, loaderVersion: before.loaderVersion });
  return result;
}

module.exports = { atLaunch, supported, needsFor, decide, info, setEnabled, prepare, scanMods, modMeta, minLoaderVersion, compareVersions, versionFits, MOD_ID };
