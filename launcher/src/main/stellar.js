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
const { downloadFile, USER_AGENT } = require('./download');
const { isNetworkError, isBusyError } = require('./friendly');

const RELEASES_API = 'https://api.github.com/repos/superlavaman1000/Stellar-client1/releases?per_page=10';
const MOD_ASSET = /^stellar-client-[\w.+-]+\.jar$/;

/** The Minecraft version a new Stellar profile starts on. Later it follows the mod's fabric.mod.json. */
const STELLAR_MC_VERSION = '26.3';
const REQUIRED = ['fabric-api'];
// Performance mods: added when Modrinth has a build for this Minecraft version, skipped otherwise.
// Sodium (rendering), Lithium (game logic), FerriteCore (memory), EntityCulling (skips hidden
// entities), ImmediatelyFast (faster HUD and text drawing).
const PERFORMANCE = ['sodium', 'lithium', 'ferrite-core', 'entityculling', 'immediatelyfast'];
const MOD_FILE = 'stellar-client.jar';

/** The mod built from this repo with "gradlew build" (used when running the launcher from source). */
function localBuildJar() {
  const libs = path.resolve(__dirname, '..', '..', '..', 'build', 'libs');
  try {
    const jars = fs
      .readdirSync(libs)
      .filter((f) => f.endsWith('.jar') && !f.endsWith('-sources.jar'))
      .map((f) => path.join(libs, f))
      .sort((a, b) => fs.statSync(b).mtimeMs - fs.statSync(a).mtimeMs);
    if (jars.length) return jars[0];
  } catch {
    // not built yet
  }
  return null;
}

const cacheDir = () => path.join(paths.root(), 'stellar-mod');

function newestCachedJar() {
  try {
    const jars = fs
      .readdirSync(cacheDir())
      .filter((f) => f.endsWith('.jar'))
      .map((f) => path.join(cacheDir(), f))
      .sort((a, b) => fs.statSync(b).mtimeMs - fs.statSync(a).mtimeMs);
    return jars[0] || null;
  } catch {
    return null;
  }
}

function sha256File(file) {
  return crypto.createHash('sha256').update(fs.readFileSync(file)).digest('hex');
}

/**
 * Downloads the newest released Stellar mod (once per version) and returns its path. Drafts and
 * pre-releases are skipped. When GitHub lists a sha256 digest for the jar, the download must match it;
 * if it doesn't, the download is deleted and null is returned so the previous jar stays in use.
 */
async function latestReleaseJar(progress) {
  const res = await fetch(RELEASES_API, {
    headers: { accept: 'application/vnd.github+json', 'user-agent': USER_AGENT },
    signal: AbortSignal.timeout(15000),
  });
  if (!res.ok) {
    const err = new Error(`GitHub said ${res.status}`);
    err.status = res.status;
    throw err;
  }
  for (const release of await res.json()) {
    if (release.draft || release.prerelease) continue;
    const asset = (release.assets || []).find((a) => MOD_ASSET.test(a.name) && !a.name.includes('sources'));
    if (!asset) continue;
    const dest = path.join(cacheDir(), asset.name);
    const digest = (/^sha256:([0-9a-f]{64})$/i.exec(String(asset.digest || '')) || [])[1]?.toLowerCase() || null;
    const ready = fs.existsSync(dest) && fs.statSync(dest).size === asset.size && (!digest || sha256File(dest) === digest);
    if (!ready) {
      progress({ stage: `Downloading Stellar Client ${release.tag_name}`, done: 0, total: 1 });
      const tmp = `${dest}.download`;
      fs.rmSync(tmp, { force: true });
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

/**
 * Where the Stellar mod comes from: STELLAR_MOD_JAR and a local build (developer mode only), then the
 * newest GitHub release (kept up to date automatically), then the last one downloaded. GitHub's API allows
 * 60 unauthenticated requests an hour; when it says no (or there's no internet) the jar we have is used.
 */
async function findModJar(progress) {
  const override = devmode.devEnv('STELLAR_MOD_JAR');
  if (override && fs.existsSync(override)) return override;
  const local = devmode.devMode() ? localBuildJar() : null;
  if (local) return local;
  try {
    const released = await latestReleaseJar(progress);
    if (released) return released;
  } catch (err) {
    console.warn("[Stellar] Couldn't check GitHub for a newer Stellar Client, using the one already here:", err?.message || err);
  }
  return newestCachedJar() || (devmode.devMode() ? localBuildJar() : null);
}

/**
 * The Stellar mod jar this PC already has, without asking GitHub: the developer override or local build
 * (developer mode only), else the last release downloaded. null before the first download.
 */
function knownModJar() {
  const override = devmode.devEnv('STELLAR_MOD_JAR');
  if (override && fs.existsSync(override)) return override;
  return (devmode.devMode() ? localBuildJar() : null) || newestCachedJar();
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

/** The Minecraft version a Stellar mod jar is built for (from its fabric.mod.json), or null. */
function jarMinecraftVersion(jar) {
  try {
    const entry = new AdmZip(jar).getEntry('fabric.mod.json');
    if (!entry) return null;
    const json = JSON.parse(entry.getData().toString('utf8'));
    return exactMinecraftVersion(json?.depends?.minecraft);
  } catch {
    return null;
  }
}

// ViaFabricPlus (viafabricplus.js) is the launcher's too: it moves with the profile like the performance mods.
const isOurs = (mod) => REQUIRED.includes(mod.slug) || PERFORMANCE.includes(mod.slug) || mod.slug === 'viafabricplus';

function getOrCreate() {
  const existing = instances.list().find((i) => i.stellar);
  if (existing) return existing;
  const created = instances.create({ name: 'Stellar Client', mcVersion: STELLAR_MC_VERSION, loader: 'fabric' });
  return instances.update(created.id, { stellar: true });
}

/**
 * Moves the Stellar profile to the Minecraft version the new mod is built for: a Fabric loader for that
 * version, and the launcher's own mods (Fabric API and the performance mods) are removed so they install
 * fresh for it. Throws before changing anything if Fabric has no loader for that version (or is unreachable).
 */
async function moveToVersion(instanceId, mcVersion, progress) {
  progress({ stage: `Moving Stellar Client to Minecraft ${mcVersion}`, done: 0, total: 1 });
  const loaderVersion = await latestFabricLoader(mcVersion);
  const before = instances.get(instanceId);
  for (const [id, mod] of Object.entries(before.mods || {})) {
    if (isOurs(mod)) modrinth.removeMod(instanceId, id);
  }
  return instances.setVersion(instanceId, mcVersion, loaderVersion, { stellarMovedFrom: before.mcVersion });
}

/**
 * After a move: every other Modrinth mod in the profile gets its build for the new Minecraft version.
 * Mods without one are turned off (renamed, nothing deleted). Mods that are off stay as they are.
 * No internet: stops and tries again on the next launch.
 */
async function moveOtherMods(instanceId, progress) {
  const instance = instances.get(instanceId);
  const enabled = new Set(modrinth.listMods(instanceId).filter((m) => m.enabled).map((m) => m.filename));
  const others = Object.entries(instance.mods || {}).filter(([, m]) => !isOurs(m) && enabled.has(m.filename));
  const turnedOff = [];
  for (const [id, mod] of others) {
    progress({ stage: `Updating ${mod.title || mod.slug}`, done: 0, total: 1 });
    try {
      await modrinth.installMod(instanceId, id);
    } catch (err) {
      if (isNetworkError(err) || isBusyError(err)) throw err;
      modrinth.setModEnabled(instanceId, mod.filename, false);
      turnedOff.push(mod.title || mod.slug || mod.filename);
    }
  }
  const now = instances.get(instanceId);
  instances.setVersion(instanceId, now.mcVersion, now.loaderVersion, { stellarMovedFrom: null });
  return turnedOff;
}

/**
 * Makes sure the Stellar profile has everything it needs. Runs before every Stellar launch.
 * Returns notes for the game log (e.g. that the profile moved to a new Minecraft version).
 */
async function prepare(instanceId, progress) {
  const notes = [];
  let instance = instances.get(instanceId);
  const target = path.join(instances.dir(instanceId), 'mods', MOD_FILE);

  // The mod first: it decides which Minecraft version the profile runs.
  let jar = await findModJar(progress);
  const wanted = jar ? jarMinecraftVersion(jar) : null;
  if (wanted && wanted !== instance.mcVersion) {
    try {
      const from = instance.mcVersion;
      instance = await moveToVersion(instanceId, wanted, progress);
      notes.push(`Stellar Client moved from Minecraft ${from} to ${wanted}.`);
    } catch (err) {
      // The new mod can't run here yet: keep the one the profile already has.
      console.warn(`[Stellar] Couldn't move Stellar Client to Minecraft ${wanted}:`, err?.message || err);
      if (fs.existsSync(target)) jar = null;
      else throw new Error(`Stellar Client needs Minecraft ${wanted}, which couldn't be set up. Check your internet connection and try again.`);
    }
  }
  if (!jar && !fs.existsSync(target)) {
    throw new Error("Couldn't download Stellar Client. Check your internet connection and try again.");
  }

  const installed = () => instances.get(instanceId).mods || {};
  const has = (slug) => Object.values(installed()).some((m) => m.slug === slug || m.projectId === slug);
  for (const slug of REQUIRED) {
    if (has(slug)) continue;
    progress({ stage: `Installing ${slug}`, done: 0, total: 1 });
    await modrinth.installMod(instanceId, slug);
  }
  for (const slug of PERFORMANCE) {
    if (has(slug)) continue;
    progress({ stage: `Installing ${slug}`, done: 0, total: 1 });
    try {
      await modrinth.installMod(instanceId, slug);
    } catch {
      // no build for this version yet; try again next launch
    }
  }
  if (instances.get(instanceId).stellarMovedFrom) {
    const off = await moveOtherMods(instanceId, progress);
    if (off.length) notes.push(`Turned off mods that have no version for Minecraft ${instance.mcVersion} yet: ${off.join(', ')}.`);
  }

  if (jar) {
    progress({ stage: 'Installing Stellar Client', done: 0, total: 1 });
    fs.copyFileSync(jar, target);
  }
  // cosmetics picked in the launcher since the last game
  try {
    wardrobe.seed(instanceId);
  } catch {
    // keep the game's own outfit
  }
  return notes;
}

module.exports = {
  getOrCreate,
  prepare,
  STELLAR_MC_VERSION,
  MOD_FILE,
  exactMinecraftVersion,
  minecraftMatches,
  findModJar,
  knownModJar,
};
