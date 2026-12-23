// ViaFabricPlus next to Stellar Client: lets Stellar (built for one Minecraft version) join servers on older
// versions. It is a separate mod (GPL-3.0, by the ViaVersion team). It is off unless the player switches it on
// for the instance ("Join servers on other versions"): some servers kick players who use it, and Stellar now runs
// on every version from 1.21 up, so most players simply pick the server's version. When on, the launcher
// downloads the build for the instance's Minecraft version from Modrinth and keeps it up to date; when off, the
// launcher's copy is turned off (renamed, not deleted). It is never bundled with Stellar. A copy the player put
// there themselves is left alone, never doubled.
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const modrinth = require('./modrinth');
const { newestOf } = modrinth;
const { whenFree } = require('./safe-json');

/** Modrinth project slug and id, and the mod id in its fabric.mod.json. */
const SLUG = 'viafabricplus';
const PROJECT_ID = 'rIC2XJV4';
const MOD_ID = 'viafabricplus';

/** The mod id in a jar's fabric.mod.json, or null. */
function jarModId(file) {
  try {
    const entry = new AdmZip(file).getEntry('fabric.mod.json');
    if (!entry) return null;
    const meta = JSON.parse(entry.getData().toString('utf8').replace(/^﻿/, ''));
    return typeof meta?.id === 'string' ? meta.id : null;
  } catch {
    return null;
  }
}

/** Every ViaFabricPlus jar in a mods folder: [{ file, enabled }] (file without ".disabled"). */
function jarsIn(modsDir) {
  let names = [];
  try {
    names = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar') || f.endsWith('.jar.disabled'));
  } catch {
    return [];
  }
  return names
    .filter((name) => jarModId(path.join(modsDir, name)) === MOD_ID)
    .map((name) => ({ file: name.replace(/\.disabled$/, ''), enabled: !name.endsWith('.disabled') }));
}

/** The ViaFabricPlus the launcher installed in this instance (from instance.json), or null. */
function trackedEntry(instance) {
  return Object.values(instance.mods || {}).find((m) => m.slug === SLUG || m.projectId === PROJECT_ID) || null;
}

/** Is "Join servers on other versions" switched on for this instance? Off unless the player turned it on. */
const wanted = (instance) => instance?.viaFabricPlus === true;

/**
 * The decision, with no side effects. jars: jarsIn(the mods folder); tracked: trackedEntry(instance);
 * newest: newestOf(Modrinth's versions for the instance's Minecraft version and Fabric), or undefined when
 * Modrinth wasn't asked (offline); on: wanted(instance). Returns { action, note }:
 *   own          the player's own copy is there (on or off): left alone, nothing added
 *   off          switched off for this instance: nothing installed, the launcher's copy turned off
 *   install      not there yet: download `newest`
 *   update       the launcher's copy is older than `newest` (or its file is gone): replace it
 *   current      the launcher's copy is the newest
 *   unavailable  no ViaFabricPlus for this Minecraft version yet (or Modrinth didn't answer)
 */
function plan({ jars, tracked, newest, on = true }) {
  const ours = tracked ? jars.find((j) => j.file === tracked.filename) : null;
  const own = jars.find((j) => j !== ours);
  if (own) return { action: 'own', note: `Using your own ViaFabricPlus (${own.file}); the launcher didn't add another.` };
  if (!on) return { action: 'off', note: null };
  if (!newest) return { action: ours ? 'current' : 'unavailable', note: null };
  if (!ours) return { action: tracked ? 'update' : 'install', note: null };
  return { action: tracked.versionId === newest.id ? 'current' : 'update', note: null };
}

/**
 * Before a game with Stellar starts: puts the right ViaFabricPlus in the instance (see plan()). Never stops the
 * game from starting: without internet, or with no build for this Minecraft version yet, it says so in the log
 * and the game starts with what it has. Returns notes for the game log.
 *
 * deps (for tests): { compatibleVersions(project, mcVersion, loader), installMod(instanceId, project) }.
 */
async function ensure(instanceId, progress = () => {}, deps = {}) {
  const compatibleVersions = deps.compatibleVersions || modrinth.compatibleVersions;
  const installMod = deps.installMod || modrinth.installMod;
  const notes = [];
  const instance = instances.get(instanceId);
  if (!instance || instance.loader !== 'fabric') return notes;
  const modsDir = path.join(instances.dir(instanceId), 'mods');
  let tracked = trackedEntry(instance);
  let jars = jarsIn(modsDir);
  const on = wanted(instance);
  const ours = tracked ? jars.find((j) => j.file === tracked.filename) : null;
  // Renames the launcher's copy. Held open by another program it stays as it is: no reason not to start.
  const turn = (to) => {
    try {
      whenFree(() => modrinth.setModEnabled(instanceId, tracked.filename, to));
      return true;
    } catch (err) {
      notes.push(`Couldn't turn ViaFabricPlus ${to ? 'on' : 'off'} this time (${err?.message || err}).`);
      return false;
    }
  };
  // A tracked entry whose jar is gone and nothing else there: install again.
  const first = plan({ jars, tracked, newest: undefined, on });
  if (first.action === 'own') {
    notes.push(first.note);
    return notes;
  }
  if (first.action === 'off') {
    if (ours && ours.enabled && turn(false)) {
      notes.push('Turned off ViaFabricPlus: Stellar joins servers on its own Minecraft version. Switch on "Join servers on other versions" in the launcher to use it again.');
    }
    return notes;
  }
  // Switched on: the launcher's copy, if it was off, comes back on.
  if (ours && !ours.enabled) {
    if (!turn(true)) return notes;
    jars = jarsIn(modsDir);
  }

  let newest;
  // With a copy already there one try is enough: Play shouldn't wait for a slow Modrinth.
  try {
    newest = newestOf(await compatibleVersions(PROJECT_ID, instance.mcVersion, 'fabric', { tries: ours ? 1 : 2 }));
  } catch (err) {
    notes.push(`Couldn't check Modrinth for ViaFabricPlus (${err?.message || err}); starting with what this instance has.`);
    return notes;
  }
  const step = plan({ jars, tracked, newest });
  if (step.action === 'unavailable') {
    notes.push(`ViaFabricPlus has no build for Minecraft ${instance.mcVersion} yet, so Stellar joins ${instance.mcVersion} servers only for now.`);
    return notes;
  }
  if (step.action === 'current') return notes;
  progress({ stage: step.action === 'install' ? 'Installing ViaFabricPlus (join older servers)' : 'Updating ViaFabricPlus', done: 0, total: 1 });
  try {
    const added = await installMod(instanceId, PROJECT_ID);
    const entry = (added || []).find((m) => m.slug === SLUG || m.projectId === PROJECT_ID);
    notes.push(`${step.action === 'install' ? 'Installed' : 'Updated'} ViaFabricPlus ${entry?.versionNumber || newest.version_number}: Stellar can join servers on older Minecraft versions.`);
  } catch (err) {
    notes.push(`Couldn't download ViaFabricPlus (${err?.message || err}); Stellar starts without it this time.`);
  }
  return notes;
}

/** For the switch: { on, own } (own: the file name of a copy the player put there themselves, or null). */
function info(instanceId) {
  const instance = instances.get(instanceId);
  if (!instance) return { on: false, own: null };
  const tracked = trackedEntry(instance);
  const own = jarsIn(path.join(instances.dir(instanceId), 'mods')).find((j) => !tracked || j.file !== tracked.filename);
  return { on: wanted(instance), own: own ? own.file : null };
}

/** The switch: remembers the choice (it stays through version switches) and turns the launcher's copy on or off now. */
function setWanted(instanceId, on) {
  const instance = instances.set(instanceId, { viaFabricPlus: Boolean(on) });
  const tracked = trackedEntry(instance);
  if (tracked) modrinth.setModEnabled(instanceId, tracked.filename, Boolean(on));
  return info(instanceId);
}

/** The launcher's copy turned on or off by hand in the mods list counts as the switch too. */
function followModSwitch(instanceId, filename, enabled) {
  const instance = instances.get(instanceId);
  const tracked = instance && trackedEntry(instance);
  if (tracked && tracked.filename === String(filename).replace(/\.disabled$/, '')) instances.set(instanceId, { viaFabricPlus: Boolean(enabled) });
}

module.exports = { ensure, plan, info, setWanted, followModSwitch, wanted, jarsIn, jarModId, trackedEntry, newestOf, SLUG, PROJECT_ID, MOD_ID };
