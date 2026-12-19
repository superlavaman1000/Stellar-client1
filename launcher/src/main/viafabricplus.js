// ViaFabricPlus next to Stellar Client: lets Stellar (built for one Minecraft version) join servers on older
// versions. It is a separate mod (GPL-3.0, by the ViaVersion team) that the launcher downloads from Modrinth into
// every instance that starts with Stellar, the build for that instance's Minecraft version, and keeps up to
// date. It is never bundled with Stellar. A copy the player put there themselves is left alone, never doubled.
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const modrinth = require('./modrinth');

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

/** The newest Modrinth version in a list: a release when there is one. */
function newestOf(versions) {
  const list = Array.isArray(versions) ? versions : [];
  return list.find((v) => v.version_type === 'release') || list[0] || null;
}

/**
 * The decision, with no side effects. jars: jarsIn(the mods folder); tracked: trackedEntry(instance);
 * newest: newestOf(Modrinth's versions for the instance's Minecraft version and Fabric), or undefined when
 * Modrinth wasn't asked (offline). Returns { action, note }:
 *   own          the player's own copy is there (on or off): left alone, nothing added
 *   off          the launcher's copy is turned off: the player's choice, left off
 *   install      not there yet: download `newest`
 *   update       the launcher's copy is older than `newest` (or its file is gone): replace it
 *   current      the launcher's copy is the newest
 *   unavailable  no ViaFabricPlus for this Minecraft version yet (or Modrinth didn't answer)
 */
function plan({ jars, tracked, newest }) {
  const ours = tracked ? jars.find((j) => j.file === tracked.filename) : null;
  const own = jars.find((j) => j !== ours);
  if (own) return { action: 'own', note: `Using your own ViaFabricPlus (${own.file}); the launcher didn't add another.` };
  if (ours && !ours.enabled) return { action: 'off', note: 'ViaFabricPlus is turned off in this instance, so Stellar joins servers on its own Minecraft version only.' };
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
  const jars = jarsIn(modsDir);
  // A tracked entry whose jar is gone and nothing else there: install again.
  const first = plan({ jars, tracked, newest: undefined });
  if (first.action === 'own' || first.action === 'off') {
    notes.push(first.note);
    return notes;
  }

  let newest;
  try {
    newest = newestOf(await compatibleVersions(PROJECT_ID, instance.mcVersion, 'fabric'));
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

module.exports = { ensure, plan, jarsIn, trackedEntry, newestOf, SLUG, PROJECT_ID, MOD_ID };
