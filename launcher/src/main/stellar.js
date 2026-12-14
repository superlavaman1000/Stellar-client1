// The built-in "Stellar Client" profile: Fabric + Fabric API + the Stellar mod + performance mods.
const fs = require('fs');
const path = require('path');
const instances = require('./instances');
const modrinth = require('./modrinth');

const STELLAR_MC_VERSION = '26.3';
const REQUIRED = ['fabric-api'];
// Performance mods: added when Modrinth has a build for this Minecraft version, skipped otherwise.
const PERFORMANCE = ['sodium', 'lithium'];
const MOD_FILE = 'stellar-client.jar';

/** Where to get the Stellar mod jar. For now: the mod built from this repo (gradlew build). */
function findModJar() {
  if (process.env.STELLAR_MOD_JAR && fs.existsSync(process.env.STELLAR_MOD_JAR)) return process.env.STELLAR_MOD_JAR;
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

  const jar = findModJar();
  if (!jar) {
    throw new Error('The Stellar mod jar was not found. Build it first: run "gradlew build" in the repo folder.');
  }
  progress({ stage: 'Installing Stellar Client', done: 0, total: 1 });
  fs.copyFileSync(jar, path.join(instances.dir(instanceId), 'mods', MOD_FILE));
}

module.exports = { getOrCreate, prepare, STELLAR_MC_VERSION };
