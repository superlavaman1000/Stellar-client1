// The built-in "Stellar Client" profile: Fabric + Fabric API + the Stellar mod + performance mods.
const fs = require('fs');
const path = require('path');
const instances = require('./instances');
const modrinth = require('./modrinth');
const paths = require('./paths');
const wardrobe = require('./wardrobe');
const { downloadFile } = require('./download');

const RELEASES_API = 'https://api.github.com/repos/superlavaman1000/Stellar-client1/releases?per_page=10';
const MOD_ASSET = /^stellar-client-[\w.+-]+\.jar$/;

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

/** Downloads the newest released Stellar mod (once per version) and returns its path. */
async function latestReleaseJar(progress) {
  const res = await fetch(RELEASES_API, { headers: { accept: 'application/vnd.github+json', 'user-agent': 'stellar-launcher' } });
  if (!res.ok) throw new Error(`GitHub said ${res.status}`);
  for (const release of await res.json()) {
    if (release.draft) continue;
    const asset = (release.assets || []).find((a) => MOD_ASSET.test(a.name) && !a.name.includes('sources'));
    if (!asset) continue;
    const dest = path.join(cacheDir(), asset.name);
    if (!fs.existsSync(dest) || fs.statSync(dest).size !== asset.size) {
      progress({ stage: `Downloading Stellar Client ${release.tag_name}`, done: 0, total: 1 });
      await downloadFile({ url: asset.browser_download_url, path: dest, size: asset.size });
    }
    return dest;
  }
  return null;
}

/**
 * Where the Stellar mod comes from: STELLAR_MOD_JAR, then a local build when running from source,
 * then the newest GitHub release (kept up to date automatically), then the last one downloaded.
 */
async function findModJar(progress) {
  if (process.env.STELLAR_MOD_JAR && fs.existsSync(process.env.STELLAR_MOD_JAR)) return process.env.STELLAR_MOD_JAR;
  const local = require('./devmode').devMode() ? localBuildJar() : null;
  if (local) return local;
  try {
    const released = await latestReleaseJar(progress);
    if (released) return released;
  } catch {
    // offline or GitHub unavailable: fall back to what we have
  }
  return newestCachedJar() || localBuildJar();
}

function getOrCreate() {
  const existing = instances.list().find((i) => i.stellar);
  if (existing) return existing;
  const created = instances.create({ name: 'Stellar Client', mcVersion: STELLAR_MC_VERSION, loader: 'fabric' });
  return instances.update(created.id, { stellar: true });
}

/** Makes sure the Stellar profile has everything it needs. Runs before every Stellar launch. */
async function prepare(instanceId, progress) {
  const instance = instances.get(instanceId);
  const installed = instance.mods || {};
  const has = (slug) => Object.values(installed).some((m) => m.slug === slug || m.projectId === slug);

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

  const jar = await findModJar(progress);
  if (!jar) {
    throw new Error("Couldn't download Stellar Client. Check your internet connection and try again.");
  }
  progress({ stage: 'Installing Stellar Client', done: 0, total: 1 });
  fs.copyFileSync(jar, path.join(instances.dir(instanceId), 'mods', MOD_FILE));
  // cosmetics picked in the launcher since the last game
  try {
    wardrobe.seed(instanceId);
  } catch {
    // keep the game's own outfit
  }
}

module.exports = { getOrCreate, prepare, STELLAR_MC_VERSION };
