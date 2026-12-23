// The built-in "Stellar Client" profile: Fabric + Fabric API + the Stellar mod + performance mods.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const modrinth = require('./modrinth');
const paths = require('./paths');
const wardrobe = require('./wardrobe');
const devmode = require('./devmode');
const { latestFabricLoader } = require('./versions');
const stellarVersions = require('./stellar-versions');
const viafabricplus = require('./viafabricplus');
const optimizations = require('./optimizations');
const { fetchJson, downloadFile, mapLimit } = require('./download');
const { isNetworkError, isBusyError } = require('./friendly');
const { isHeld, whenFree } = require('./safe-json');

const RELEASES_API = 'https://api.github.com/repos/superlavaman1000/Stellar-client1/releases?per_page=10';
const MOD_ASSET = /^stellar-client-[\w.+-]+\.jar$/;

/**
 * The Minecraft version a new Stellar profile starts on. The player can move it to any version Stellar is
 * made for (stellar-versions.js) with the version picker next to Launch; each version uses its own Stellar jar.
 */
const STELLAR_MC_VERSION = stellarVersions.DEFAULT_VERSION;
const REQUIRED = ['fabric-api'];
// Performance mods: added when Modrinth has a build for this Minecraft version, skipped otherwise.
// Sodium (rendering), Lithium (game logic), FerriteCore (memory), EntityCulling (skips hidden
// entities), ImmediatelyFast (faster HUD and text drawing).
const PERFORMANCE = ['sodium', 'lithium', 'ferrite-core', 'entityculling', 'immediatelyfast'];
const MOD_FILE = 'stellar-client.jar';
/**
 * Extras: added once per Minecraft version when Modrinth has a Fabric build for it, skipped otherwise (Nuit has none
 * for 1.21.2, 1.21.3, 1.21.6, 1.21.7, 1.21.9 or 1.21.10; it is tried again on a later launch). A mod the player
 * removed or turned off stays that way: instance.autoExtras lists what the launcher added (with the mods it needed,
 * e.g. Cloth Config for Gamma Utils), so only those are taken out and added again for the new version on a switch.
 * Neither fights Stellar's Fullbright: Gamma Utils changes the brightness setting (its own keys), Fullbright adds
 * night-vision light on top, and Nuit only draws skies that resource packs bring.
 */
const EXTRAS = [
  { slug: 'nuit', projectId: 'YBz7DOs8', name: 'Nuit', license: 'MIT', why: 'Custom skies from resource packs' },
  { slug: 'gamma-utils', projectId: 'wdLuzzEP', name: 'Gamma Utils', license: 'LGPL-3.0-only', why: 'Brightness and night vision keys' },
];

/** The jars in a folder (no sources jars, no half-finished downloads), or [] when it doesn't exist. */
function jarsIn(dir) {
  try {
    return fs
      .readdirSync(dir)
      .filter((f) => f.endsWith('.jar') && !f.endsWith('-sources.jar'))
      .map((f) => path.join(dir, f));
  } catch {
    return [];
  }
}

/**
 * Is this Stellar jar for this Minecraft version? Its fabric.mod.json "minecraft" dependency decides; when that
 * can't be read, the file name does ("+mc26.4", or no "+mc" for a 26.3 jar from before there were families).
 */
function jarFits(jar, mcVersion) {
  const dep = jarDependency(jar);
  if (dep !== undefined) {
    const fits = minecraftMatches(dep, mcVersion);
    if (fits !== null) return fits;
  }
  const family = stellarVersions.familyOfJarName(path.basename(jar));
  return Boolean(family) && family === stellarVersions.familyOf(mcVersion);
}

/** The newest (last written) of these jars that is for this Minecraft version, or null. Never "just the newest jar". */
function pickJar(jars, mcVersion) {
  const fitting = jars.filter((jar) => jarFits(jar, mcVersion));
  const time = (f) => {
    try {
      return fs.statSync(f).mtimeMs;
    } catch {
      return 0;
    }
  };
  fitting.sort((a, b) => time(b) - time(a));
  return fitting[0] || null;
}

/** Where "gradlew build" puts the mod's jars, one per Minecraft family (used when running the launcher from source). */
const buildLibsDir = () => path.resolve(__dirname, '..', '..', '..', 'build', 'libs');

/** The mod built from this repo for this Minecraft version, or null. */
function localBuildJar(mcVersion = STELLAR_MC_VERSION) {
  return pickJar(jarsIn(buildLibsDir()), mcVersion);
}

const cacheDir = () => path.join(paths.root(), 'stellar-mod');

/** The newest Stellar release already downloaded for this Minecraft version, or null. */
function newestCachedJar(mcVersion = STELLAR_MC_VERSION) {
  return pickJar(jarsIn(cacheDir()), mcVersion);
}

function sha256File(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
}

// GitHub's release list, kept for a few minutes: the version picker and the download ask for the same thing,
// and GitHub allows 60 requests an hour without signing in.
let releasesCache = null;
const RELEASES_TTL_MS = 5 * 60 * 1000;

async function fetchReleases(options = {}) {
  if (releasesCache && Date.now() - releasesCache.at < RELEASES_TTL_MS) return releasesCache.list;
  const list = await fetchJson(RELEASES_API, { headers: { accept: 'application/vnd.github+json' }, tries: 2, stallMs: 8000, ...options });
  releasesCache = { at: Date.now(), list: Array.isArray(list) ? list : [] };
  return releasesCache.list;
}

/**
 * The newest release that has a Stellar jar for this Minecraft version, and that jar: { release, asset }, or
 * null. Drafts and pre-releases are skipped. A release without a jar for this version (made before the version
 * was ported) is passed over for an older one that has it. Jar names say their family ("+mc26.4"); a name
 * without "+mc" is a 26.3 jar.
 */
function releaseAssetFor(releases, mcVersion) {
  const family = stellarVersions.familyOf(mcVersion);
  if (!family) return null;
  for (const release of releases || []) {
    if (!release || release.draft || release.prerelease) continue;
    const asset = (release.assets || []).find(
      (a) => MOD_ASSET.test(a.name) && !a.name.includes('sources') && stellarVersions.familyOfJarName(a.name) === family,
    );
    if (asset) return { release, asset };
  }
  return null;
}

/**
 * Downloads the newest released Stellar mod for this Minecraft version (once per release) and returns its path,
 * or null when no release has one yet. When GitHub lists a sha256 digest for the jar, the download must match
 * it; if it doesn't, the download is deleted and null is returned so the previous jar stays in use.
 */
async function latestReleaseJar(progress, mcVersion = STELLAR_MC_VERSION) {
  // With a jar already here one try is enough: Play shouldn't wait for a slow GitHub.
  const found = releaseAssetFor(await fetchReleases({ tries: newestCachedJar(mcVersion) ? 1 : 2 }), mcVersion);
  if (found) {
    const { release, asset } = found;
    const dest = path.join(cacheDir(), asset.name);
    const digest = (/^sha256:([0-9a-f]{64})$/i.exec(String(asset.digest || '')) || [])[1]?.toLowerCase() || null;
    const ready = fs.existsSync(dest) && fs.statSync(dest).size === asset.size && (!digest || sha256File(dest) === digest);
    if (!ready) {
      progress({ stage: `Downloading Stellar Client ${release.tag_name}`, done: 0, total: 1 });
      // its own name: another launch may be downloading the same one
      const tmp = `${dest}.${crypto.randomBytes(6).toString('hex')}.download`;
      await downloadFile({ url: asset.browser_download_url, path: tmp, size: asset.size });
      if (digest && sha256File(tmp) !== digest) {
        fs.rmSync(tmp, { force: true });
        console.warn(`[Stellar] ${asset.name} doesn't match the checksum GitHub lists for it; keeping the previous Stellar Client.`);
        return null;
      }
      fs.renameSync(tmp, dest);
    }
    return dest;
  }
  return null;
}

/** STELLAR_MOD_JAR (developer mode only) when it is set, exists and is for this Minecraft version. */
function overrideJar(mcVersion) {
  const override = devmode.devEnv('STELLAR_MOD_JAR');
  return override && fs.existsSync(override) && jarFits(override, mcVersion) ? override : null;
}

/**
 * The Stellar mod for a Minecraft version, and why there is none: { jar, offline }. Where it comes from:
 * STELLAR_MOD_JAR and a local build (developer mode only), then the newest GitHub release with a jar for that
 * version (kept up to date automatically), then the last one downloaded for it. GitHub's API allows 60
 * unauthenticated requests an hour; when it says no (or there's no internet) the jar we have is used and
 * offline is true. jar is null (and offline false) when no release has Stellar for that version yet.
 */
async function findModJarFor(progress, mcVersion = STELLAR_MC_VERSION) {
  const local = overrideJar(mcVersion) || (devmode.devMode() ? localBuildJar(mcVersion) : null);
  if (local) return { jar: local, offline: false };
  let offline = false;
  try {
    const released = await latestReleaseJar(progress, mcVersion);
    if (released) return { jar: released, offline: false };
  } catch (err) {
    offline = true;
    console.warn("[Stellar] Couldn't check GitHub for a newer Stellar Client, using the one already here:", err?.message || err);
  }
  return { jar: newestCachedJar(mcVersion), offline };
}

/** The Stellar mod jar for a Minecraft version (see findModJarFor), or null. */
async function findModJar(progress, mcVersion = STELLAR_MC_VERSION) {
  return (await findModJarFor(progress, mcVersion)).jar;
}

/**
 * The Stellar mod jar this PC already has for a Minecraft version, without asking GitHub: the developer
 * override or local build (developer mode only), else the last release downloaded. null before the first download.
 */
function knownModJar(mcVersion = STELLAR_MC_VERSION) {
  return overrideJar(mcVersion) || (devmode.devMode() ? localBuildJar(mcVersion) : null) || newestCachedJar(mcVersion);
}

/**
 * The one Minecraft version a fabric.mod.json "minecraft" dependency asks for: "26.3", "=26.3", "~26.3",
 * "26.3.x", ">=26.3 <26.4" (or a one-item list of those) all give "26.3". Anything wider gives null.
 */
function exactMinecraftVersion(dep) {
  if (Array.isArray(dep)) return dep.length === 1 ? exactMinecraftVersion(dep[0]) : null;
  if (typeof dep !== 'string') return null;
  const v = dep.trim();
  let m = /^[=~]?\s*(\d+\.\d+(?:\.\d+)?)(?:\.x)?$/.exec(v);
  if (m) return m[1];
  m = /^>=\s*(\d+)\.(\d+)(\.\d+)?\s+<\s*(\d+)\.(\d+)(?:\.0)?-?$/.exec(v);
  if (m && m[1] === m[4] && Number(m[5]) === Number(m[2]) + 1) return `${m[1]}.${m[2]}${m[3] || ''}`;
  return null;
}

function versionTuple(v) {
  const m = /^(\d+)\.(\d+)(?:\.(\d+))?$/.exec(String(v).trim());
  return m ? [Number(m[1]), Number(m[2]), Number(m[3] || 0)] : null;
}

function compareTuples(a, b) {
  for (let i = 0; i < 3; i++) if (a[i] !== b[i]) return a[i] < b[i] ? -1 : 1;
  return 0;
}

/**
 * Does a Minecraft version satisfy a fabric.mod.json "minecraft" dependency? Unlike exactMinecraftVersion
 * this follows the range: "~26.3" also takes 26.3.1. A list means any of its items. Returns null when the
 * dependency (or the version, e.g. a snapshot name) is written in a way this doesn't read.
 */
function minecraftMatches(dep, mcVersion) {
  if (Array.isArray(dep)) {
    const results = dep.map((d) => minecraftMatches(d, mcVersion));
    if (results.includes(true)) return true;
    return results.includes(null) ? null : false;
  }
  if (typeof dep !== 'string') return null;
  const have = versionTuple(mcVersion);
  const text = dep.trim();
  if (text === '*') return true;
  if (!have) return null;
  let m = /^~\s*(\d+\.\d+(?:\.\d+)?)$/.exec(text);
  if (m) {
    const want = versionTuple(m[1]);
    return have[0] === want[0] && have[1] === want[1] && have[2] >= want[2];
  }
  m = /^(\d+)\.(\d+)\.x$/i.exec(text);
  if (m) return have[0] === Number(m[1]) && have[1] === Number(m[2]);
  // One or more comparisons that must all hold: "26.3", "=26.3", ">=26.3 <26.4".
  const parts = text.split(/\s+/).filter(Boolean);
  // ">= 26.3" written with a space: glue the operator back onto its version.
  for (let i = parts.length - 2; i >= 0; i--) {
    if (/^(>=|<=|>|<|=)$/.test(parts[i])) parts.splice(i, 2, parts[i] + parts[i + 1]);
  }
  if (!parts.length) return null;
  for (const part of parts) {
    m = /^(>=|<=|>|<|=)?(\d+\.\d+(?:\.\d+)?)-?$/.exec(part);
    if (!m) return null;
    const c = compareTuples(have, versionTuple(m[2]));
    const ok = { '>=': c >= 0, '<=': c <= 0, '>': c > 0, '<': c < 0, '=': c === 0 }[m[1] || '='];
    if (!ok) return false;
  }
  return true;
}

// fabric.mod.json "minecraft" dependencies already read, by file, size and time (the picker asks often).
const depCache = new Map();

/** A jar's fabric.mod.json "minecraft" dependency; undefined when the jar has none or can't be read. */
function jarDependency(jar) {
  let stat;
  try {
    stat = fs.statSync(jar);
  } catch {
    return undefined;
  }
  const key = `${jar}|${stat.size}|${stat.mtimeMs}`;
  if (depCache.has(key)) return depCache.get(key);
  let dep;
  try {
    const entry = new AdmZip(jar).getEntry('fabric.mod.json');
    const json = entry ? JSON.parse(entry.getData().toString('utf8').replace(/^\uFEFF/, '')) : null;
    dep = json?.depends?.minecraft;
  } catch {
    dep = undefined;
  }
  depCache.set(key, dep);
  return dep;
}

// ViaFabricPlus (viafabricplus.js) is the launcher's too: it moves with the profile like the performance mods.
const isOurs = (mod) => REQUIRED.includes(mod.slug) || PERFORMANCE.includes(mod.slug) || mod.slug === 'viafabricplus';

function getOrCreate() {
  // all: a Stellar profile that can't be read for a moment must not get a second one next to it
  const existing = instances.list({ all: true }).find((i) => i.stellar);
  if (existing) return existing;
  const created = instances.create({ name: 'Stellar Client', mcVersion: STELLAR_MC_VERSION, loader: 'fabric' });
  return instances.update(created.id, { stellar: true });
}

/**
 * Moves the Stellar profile to another Minecraft version: a Fabric loader for that version, and the launcher's
 * own mods (Fabric API, the performance mods, ViaFabricPlus) are removed so they install fresh for it. Throws
 * before changing anything if Fabric has no loader for that version (or is unreachable).
 */
async function moveToVersion(instanceId, mcVersion, progress, loaderFor = latestFabricLoader) {
  progress({ stage: `Moving Stellar Client to Minecraft ${mcVersion}`, done: 0, total: 1 });
  const loaderVersion = await loaderFor(mcVersion);
  const before = instances.get(instanceId);
  const enabled = enabledFiles(instanceId);
  const added = new Set(autoExtras(before));
  for (const [id, mod] of Object.entries(before.mods || {})) {
    if (isOurs(mod)) modrinth.removeMod(instanceId, id);
    else if (added.has(mod.slug)) {
      // An extra the launcher added: out now, back for the new version (unless the player turned it off).
      modrinth.removeMod(instanceId, id);
      if (enabled.has(mod.filename)) added.delete(mod.slug);
    }
  }
  return instances.setVersion(instanceId, mcVersion, loaderVersion, { stellarMovedFrom: before.mcVersion, autoExtras: [...added] });
}

/** The file names of the profile's mods that are on. */
function enabledFiles(instanceId) {
  try {
    return new Set(modrinth.listMods(instanceId).filter((m) => m.enabled).map((m) => m.filename));
  } catch {
    return new Set();
  }
}

/** The slugs the launcher added as extras (and the mods they needed) on this Minecraft version. */
const autoExtras = (instance) => (Array.isArray(instance?.autoExtras) ? instance.autoExtras.filter((s) => typeof s === 'string') : []);

/**
 * Adds the extras this version has a build for. Never adds one twice: one the player removed or turned off is
 * already in autoExtras and stays out. No build (or no internet): skipped, tried again on a later launch.
 */
async function installExtras(instanceId, progress) {
  const instance = instances.get(instanceId);
  const mods = Object.values(instance.mods || {});
  const missing = EXTRAS.filter((extra) => !mods.some((m) => m.slug === extra.slug || m.projectId === extra.projectId) && !autoExtras(instance).includes(extra.slug));
  await installAll(instanceId, missing.map((extra) => ({ slug: extra.slug, ref: extra.projectId })), progress, (extra, added) => {
    const slugs = new Set([...autoExtras(instances.get(instanceId)), extra.slug, ...added.map((m) => m.slug).filter(Boolean)]);
    instances.set(instanceId, { autoExtras: [...slugs] });
  });
}

/** How long Play believes "Modrinth has no build of this mod for this version" before asking again. */
const NO_BUILD_MS = 6 * 60 * 60 * 1000;

/**
 * Installs several mods at once: [{ slug, ref }] (ref: the Modrinth id or slug). One without a build for this
 * version (or no internet) is skipped and tried again on a later launch. onAdded(mod, added) for each installed one.
 */
async function installAll(instanceId, wanted, progress, onAdded = () => {}) {
  const { mcVersion, noBuild = {} } = instances.get(instanceId);
  const isNew = (slug) => {
    const known = noBuild[slug];
    return !known || known.mcVersion !== mcVersion || !(Date.now() - known.at < NO_BUILD_MS);
  };
  const list = wanted.filter((m) => isNew(m.slug));
  if (!list.length) return;
  let done = 0;
  progress({ stage: 'Installing mods', done, total: list.length });
  await mapLimit(list, 3, async (mod) => {
    try {
      onAdded(mod, await modrinth.installMod(instanceId, mod.ref));
    } catch (err) {
      if (err?.noBuild) instances.set(instanceId, { noBuild: { ...instances.get(instanceId).noBuild, [mod.slug]: { mcVersion, at: Date.now() } } });
    }
    progress({ stage: 'Installing mods', done: ++done, total: list.length });
  });
}

/** The mod ids of the jars the player put in the mods folder: Map id -> is it on. */
function ownMods(instanceId) {
  const dir = path.join(instances.dir(instanceId), 'mods');
  const own = new Map();
  for (const m of modrinth.listMods(instanceId)) {
    if (m.projectId || m.filename === MOD_FILE) continue;
    const id = viafabricplus.jarModId(path.join(dir, m.enabled ? m.filename : `${m.filename}.disabled`));
    if (id) own.set(id, m.enabled || own.get(id) === true);
  }
  return own;
}

/** Fabric API, the performance mods and the extras this profile doesn't have yet. */
async function installMissing(instanceId, progress) {
  const instance = instances.get(instanceId);
  const mods = Object.values(instance.mods || {});
  const missing = (slug) => !mods.some((m) => m.slug === slug || m.projectId === slug);
  const required = REQUIRED.filter(missing);
  // A performance mod the player switched off in the Optimizations tab (optimizations.js) stays out.
  const switchedOff = new Set(Array.isArray(instance.optimizationsOff) ? instance.optimizationsOff : []);
  const performance = PERFORMANCE.filter((slug) => missing(slug) && !switchedOff.has(slug));
  // A copy the player added by hand is never doubled; one they turned off themselves stays off.
  const own = required.length || performance.length ? ownMods(instanceId) : new Map();
  for (const slug of required) {
    if (own.get(slug)) continue;
    progress({ stage: `Installing ${slug}`, done: 0, total: 1 });
    await modrinth.installMod(instanceId, slug);
  }
  const idsOf = (slug) => optimizations.CATALOG.find((m) => m.slug === slug)?.modIds || [slug];
  await installAll(instanceId, performance.filter((slug) => !idsOf(slug).some((id) => own.has(id))).map((slug) => ({ slug, ref: slug })), progress);
  await installExtras(instanceId, progress);
}

/**
 * After a move: every other Modrinth mod in the profile gets its build for the new Minecraft version.
 * Mods without one are turned off (renamed, nothing deleted). Mods that are off stay as they are.
 * No internet: stops and tries again on the next launch, and so does a jar another program has open.
 */
async function moveOtherMods(instanceId, progress) {
  const instance = instances.get(instanceId);
  const enabled = new Set(modrinth.listMods(instanceId).filter((m) => m.enabled).map((m) => m.filename));
  const extras = new Set(autoExtras(instance));
  const others = Object.entries(instance.mods || {}).filter(([, m]) => !isOurs(m) && !extras.has(m.slug) && enabled.has(m.filename));
  const turnedOff = [];
  let held = false;
  let done = 0;
  if (others.length) progress({ stage: 'Updating your mods', done, total: others.length });
  await mapLimit(others, 3, async ([id, mod]) => {
    try {
      await modrinth.installMod(instanceId, id);
    } catch (err) {
      if (isNetworkError(err) || isBusyError(err)) throw err;
      try {
        if (isHeld(err)) throw err;
        modrinth.setModEnabled(instanceId, mod.filename, false);
        turnedOff.push(mod.title || mod.slug || mod.filename);
      } catch (e) {
        if (!isHeld(e)) throw e;
        held = true;
      }
    }
    progress({ stage: 'Updating your mods', done: ++done, total: others.length });
  });
  if (held) return turnedOff; // stellarMovedFrom stays, so the next launch comes back here
  const now = instances.get(instanceId);
  instances.setVersion(instanceId, now.mcVersion, now.loaderVersion, { stellarMovedFrom: null });
  return turnedOff;
}

/** Is the mod jar in the profile's mods folder for this Minecraft version? */
function placedFits(target, mcVersion) {
  return fs.existsSync(target) && jarFits(target, mcVersion);
}

function noJarMessage(mcVersion, offline) {
  return offline
    ? `Couldn't download Stellar Client for Minecraft ${mcVersion}. Check your internet connection and try again.`
    : `Stellar Client for Minecraft ${mcVersion} isn't out yet. Pick another version next to Launch.`;
}

/**
 * Makes sure the Stellar profile has everything it needs. Runs before every Stellar launch.
 * The profile's Minecraft version is the player's choice (setVersion); the Stellar jar always matches it.
 * Returns notes for the game log (e.g. that the profile moved to a new Minecraft version).
 */
async function prepare(instanceId, progress) {
  const notes = [];
  let instance = instances.get(instanceId);
  const target = path.join(instances.dir(instanceId), 'mods', MOD_FILE);

  // A profile on a version Stellar isn't made for (from an older launcher): back to the default.
  if (!stellarVersions.familyOf(instance.mcVersion)) {
    const from = instance.mcVersion;
    try {
      instance = await moveToVersion(instanceId, STELLAR_MC_VERSION, progress);
      notes.push(`Stellar Client moved from Minecraft ${from} to ${STELLAR_MC_VERSION}.`);
    } catch (err) {
      throw new Error(`Stellar Client needs Minecraft ${STELLAR_MC_VERSION}, which couldn't be set up. Check your internet connection and try again.`);
    }
  }
  const mcVersion = instance.mcVersion;

  // The mod for this version and the mods next to it, at the same time. Both end before a problem is reported,
  // so nothing goes on in the background.
  const [found, others] = await Promise.allSettled([findModJarFor(progress, mcVersion), installMissing(instanceId, progress)]);
  if (found.status === 'rejected') throw found.reason;
  // A jar for another version never stays in the mods folder.
  const { jar, offline } = found.value;
  if (!jar) {
    if (!placedFits(target, mcVersion)) {
      fs.rmSync(target, { force: true });
      throw new Error(noJarMessage(mcVersion, offline));
    }
    notes.push(`Couldn't check for a newer Stellar Client for Minecraft ${mcVersion}; starting with the one this profile has.`);
  }

  if (others.status === 'rejected') throw others.reason;
  if (instances.get(instanceId).stellarMovedFrom) {
    const off = await moveOtherMods(instanceId, progress);
    if (off.length) notes.push(`Turned off mods that have no version for Minecraft ${mcVersion} yet: ${off.join(', ')}.`);
  }

  if (jar) {
    progress({ stage: 'Installing Stellar Client', done: 0, total: 1 });
    fs.mkdirSync(path.dirname(target), { recursive: true });
    try {
      whenFree(() => fs.copyFileSync(jar, target));
    } catch (err) {
      if (!isHeld(err) || !placedFits(target, mcVersion)) throw err;
      notes.push('Another program has the Stellar Client jar open, so it couldn\'t be renewed; starting with the one this profile has.');
    }
  }
  // Newer releases of the performance mods, once a day. Not when GitHub already didn't answer.
  if (!offline) notes.push(...(await optimizations.autoUpdate(instanceId, progress)));
  // cosmetics picked in the launcher since the last game
  try {
    wardrobe.seed(instanceId);
  } catch {
    // keep the game's own outfit
  }
  return notes;
}

/**
 * Mods the player put in the profile themselves (not from Modrinth through the launcher) whose fabric.mod.json
 * asks for another Minecraft version: their file names. They are left in place; the mod check before the next
 * launch (modcheck.js) offers to update or turn them off.
 */
function ownModsForOtherVersions(instanceId, mcVersion) {
  const modcheck = require('./modcheck');
  const instance = instances.get(instanceId);
  const tracked = new Set(Object.values(instance.mods || {}).map((m) => m.filename));
  const mc = modcheck.normalizeMinecraft(mcVersion);
  const out = [];
  for (const file of jarsIn(path.join(instances.dir(instanceId), 'mods'))) {
    const name = path.basename(file);
    if (name === MOD_FILE || tracked.has(name)) continue;
    try {
      const { mods } = modcheck.readJar(fs.readFileSync(file));
      const dep = mods[0]?.depends?.minecraft;
      if (dep !== undefined && mc && !modcheck.depMatches(dep, mc)) out.push(name);
    } catch {
      // not a mod we can read: the mod check looks at it before the game starts
    }
  }
  return out;
}

let switching = null; // the instance id being moved to another Minecraft version

/** Is the Stellar profile being moved to another Minecraft version right now? */
function isSwitching(instanceId) {
  return switching !== null && (!instanceId || switching === instanceId);
}

/**
 * Moves the Stellar profile to another Minecraft version Stellar is made for. First the Stellar jar for that
 * version (nothing changes when there is none); then Fabric Loader for it, the jar swapped in its mods folder,
 * Fabric API, the performance mods, ViaFabricPlus and the player's Modrinth mods for that version. Worlds are
 * not touched. Returns { instance, from, notes, warnings }: warnings name the player's own mods that ask for
 * another Minecraft version. If the download of the rest fails (no internet), the next Play finishes it.
 *
 * deps (for tests): { findModJarFor, latestFabricLoader, prepare, ensureViaFabricPlus }.
 */
async function setVersion(instanceId, mcVersion, progress = () => {}, deps = {}) {
  const version = String(mcVersion || '').trim();
  if (!stellarVersions.familyOf(version)) throw new Error(`Stellar Client isn't made for Minecraft ${version || '(none)'}`);
  if (switching) throw new Error('Stellar Client is already switching Minecraft version');
  let instance = instances.get(instanceId);
  if (!instance?.stellar) throw new Error('Only the Stellar Client profile can be switched here');
  const from = instance.mcVersion;
  const target = path.join(instances.dir(instanceId), 'mods', MOD_FILE);
  if (from === version && placedFits(target, version)) return { instance, from, notes: [], warnings: [] };
  switching = instanceId;
  try {
    const find = deps.findModJarFor || findModJarFor;
    const { jar, offline } = await find(progress, version);
    if (!jar) throw new Error(noJarMessage(version, offline));
    if (from !== version) instance = await moveToVersion(instanceId, version, progress, deps.latestFabricLoader);
    // The old version's jar goes now, so a failed download below never leaves it for the new version.
    progress({ stage: 'Installing Stellar Client', done: 0, total: 1 });
    fs.mkdirSync(path.dirname(target), { recursive: true });
    fs.rmSync(`${target}.disabled`, { force: true });
    fs.copyFileSync(jar, target);
    const warnings = ownModsForOtherVersions(instanceId, version);
    const notes = [];
    try {
      notes.push(...(await (deps.prepare || prepare)(instanceId, progress)));
      const ensure = deps.ensureViaFabricPlus || require('./viafabricplus').ensure;
      notes.push(...(await ensure(instanceId, progress)));
    } catch (err) {
      notes.push(`The rest downloads when you press Launch (${err?.message || err}).`);
    }
    return { instance: instances.get(instanceId), from, notes, warnings };
  } finally {
    switching = null;
  }
}

/**
 * Every Minecraft version Stellar is offered for, for the picker: { current, versions: [{ version, family,
 * available }], offline }. available: a Stellar jar for it is on this PC or in a GitHub release, so picking it
 * works; the others are "coming soon". Only asks GitHub when its last answer is a few minutes old.
 */
async function versionsInfo(deps = {}) {
  const instance = getOrCreate();
  let releases = [];
  let offline = false;
  try {
    releases = await (deps.fetchReleases || fetchReleases)();
  } catch {
    offline = true;
  }
  const versions = stellarVersions.allVersions().map((version) => ({
    version,
    family: stellarVersions.familyOf(version),
    available: Boolean(knownModJar(version) || releaseAssetFor(releases, version)),
  }));
  return { current: instance.mcVersion, versions, offline };
}

module.exports = {
  getOrCreate,
  prepare,
  setVersion,
  isSwitching,
  versionsInfo,
  STELLAR_MC_VERSION,
  MOD_FILE,
  PERFORMANCE,
  EXTRAS,
  exactMinecraftVersion,
  minecraftMatches,
  findModJar,
  findModJarFor,
  knownModJar,
  // for tests
  _internal: { installExtras, moveToVersion, jarFits, pickJar, releaseAssetFor, localBuildJar, newestCachedJar, ownModsForOtherVersions },
};
