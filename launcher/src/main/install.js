// Downloads everything a version needs: client jar, libraries, native libraries and assets.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const paths = require('./paths');
const { downloadFile, downloadAll, isVerifying, moveInto } = require('./download');
const { planJava } = require('./java');
const { osName, rulesAllow } = require('./rules');

const ASSET_HOST = 'https://resources.download.minecraft.net';
const DEFAULT_MAVEN = 'https://libraries.minecraft.net/';

/** "group:artifact:version[:classifier][@ext]" -> group/path/artifact/version/artifact-version[-classifier].ext */
function mavenPath(name) {
  const [coords, ext = 'jar'] = name.split('@');
  const [group, artifact, version, classifier] = coords.split(':');
  const file = `${artifact}-${version}${classifier ? `-${classifier}` : ''}.${ext}`;
  return [...group.split('.'), artifact, version, file].join('/');
}

function collectLibraries(version) {
  const libDir = paths.libraries();
  const tasks = [];
  const classpath = [];
  const natives = [];

  for (const lib of version.libraries || []) {
    if (!rulesAllow(lib.rules)) continue;
    const artifact = lib.downloads?.artifact;

    // Old versions (before 1.19) ship native code as separate "classifier" jars to unzip.
    if (lib.natives) {
      const key = lib.natives[osName()];
      if (key) {
        const classifier = key.replace('${arch}', process.arch === 'ia32' ? '32' : '64');
        const d = lib.downloads?.classifiers?.[classifier];
        if (d) {
          const dest = path.join(libDir, d.path);
          tasks.push({ url: d.url, path: dest, sha1: d.sha1, size: d.size });
          natives.push({ path: dest, sha1: d.sha1, exclude: lib.extract?.exclude || [] });
        }
      }
      if (!artifact) continue;
    }

    if (artifact) {
      const dest = path.join(libDir, artifact.path);
      if (artifact.url) tasks.push({ url: artifact.url, path: dest, sha1: artifact.sha1, size: artifact.size });
      classpath.push(dest);
    } else if (lib.name) {
      const rel = mavenPath(lib.name);
      const base = (lib.url || DEFAULT_MAVEN).replace(/\/?$/, '/');
      const dest = path.join(libDir, rel);
      tasks.push({ url: base + rel, path: dest, sha1: lib.sha1, size: lib.size });
      classpath.push(dest);
    }
  }
  return { tasks, classpath, natives };
}

const NATIVES_LIST = '.stellar-natives.json';

const sizeOf = (file) => {
  try {
    return fs.statSync(file).size;
  } catch {
    return -1;
  }
};

/**
 * Unpacks the native libraries into `<base>-<what they are>` and returns that folder. Every profile on the version
 * shares it, and another game may be running from it (Windows locks the DLLs it loaded), so nothing in it is ever
 * deleted: files that are already right are left alone, only missing or damaged ones are written.
 */
async function extractNatives(natives, base) {
  const id = crypto.createHash('sha1').update(JSON.stringify(natives.map((n) => [n.sha1 || path.basename(n.path), n.exclude]))).digest('hex');
  const dir = `${base}-${id.slice(0, 12)}`;
  const listFile = path.join(dir, NATIVES_LIST);
  if (!isVerifying()) {
    try {
      const list = JSON.parse(fs.readFileSync(listFile, 'utf8'));
      if (list.every(([name, size]) => sizeOf(path.join(dir, name)) === size)) return dir;
    } catch {
      // not unpacked (completely) yet
    }
  }
  fs.mkdirSync(dir, { recursive: true });
  const files = new Map(); // name -> bytes; a later jar's file wins, as before
  for (const { path: jar, exclude } of natives) {
    for (const entry of new AdmZip(jar).getEntries()) {
      if (entry.isDirectory) continue;
      if (exclude.some((prefix) => entry.entryName.startsWith(prefix))) continue;
      files.set(path.basename(entry.entryName), entry.getData());
    }
  }
  const isRight = (file, data) => sizeOf(file) === data.length && fs.readFileSync(file).equals(data);
  const put = async (name, data) => {
    const dest = path.join(dir, name);
    if (isRight(dest, data)) return;
    const tmp = `${dest}.${crypto.randomBytes(6).toString('hex')}.part`;
    fs.writeFileSync(tmp, data);
    try {
      await moveInto(tmp, dest);
    } catch (e) {
      fs.rmSync(tmp, { force: true });
      // another launch may have put it there (and loaded it) in the meantime
      if (!isRight(dest, data)) throw e;
    }
  };
  for (const [name, data] of files) await put(name, data);
  await put(NATIVES_LIST, Buffer.from(JSON.stringify([...files].map(([name, data]) => [name, data.length]))));
  return dir;
}

/**
 * What the assets need: { tasks, finish }. finish(), once they are there, lays them out for very old versions
 * and returns where they are.
 */
async function planAssets(version, gameDir) {
  const assetsDir = paths.assets();
  const info = version.assetIndex;
  const indexPath = path.join(assetsDir, 'indexes', `${info.id}.json`);
  await downloadFile({ url: info.url, path: indexPath, sha1: info.sha1, size: info.size });
  const index = JSON.parse(fs.readFileSync(indexPath, 'utf8'));

  const tasks = [];
  const seen = new Set();
  for (const { hash, size } of Object.values(index.objects)) {
    if (seen.has(hash)) continue;
    seen.add(hash);
    const sub = hash.slice(0, 2);
    tasks.push({ url: `${ASSET_HOST}/${sub}/${hash}`, path: path.join(assetsDir, 'objects', sub, hash), sha1: hash, size });
  }

  const finish = () => {
    // Very old versions read assets from plain files instead of the hashed store.
    let gameAssets = assetsDir;
    if (index.virtual || index.map_to_resources) {
      const target = index.map_to_resources ? path.join(gameDir, 'resources') : path.join(assetsDir, 'virtual', info.id);
      for (const [name, { hash }] of Object.entries(index.objects)) {
        const dest = path.join(target, name);
        if (fs.existsSync(dest)) continue;
        fs.mkdirSync(path.dirname(dest), { recursive: true });
        fs.copyFileSync(path.join(assetsDir, 'objects', hash.slice(0, 2), hash), dest);
      }
      gameAssets = target;
    }
    return { assetsRoot: assetsDir, gameAssets, assetIndexId: info.id };
  };
  return { tasks, finish };
}

/** Downloads at once: thousands of tiny asset files, where the round trips count, not the bandwidth. */
const PARALLEL = 32;

/**
 * Installs a resolved version. Java, the libraries and the assets download together, through one pool.
 * `progress(stage, done, total)` reports the first of those that isn't finished, with its own true count (the
 * later ones are part way by the time it is their turn).
 * options.java: the Java runtime to install along with it (a name like "java-runtime-delta"), if any.
 * Returns what the launch step needs: javaPath (null without options.java), classpath, natives folder and
 * asset locations.
 */
async function installVersion(version, gameDir, progress, { java = null } = {}) {
  const clientInfo = version.downloads?.client;
  const clientJar = paths.versionFile(version.jar, 'jar');
  const libs = collectLibraries(version);
  const gameTasks = [...libs.tasks];
  // The biggest file goes first, so it isn't the one everything waits for at the end.
  if (clientInfo) gameTasks.unshift({ url: clientInfo.url, path: clientJar, sha1: clientInfo.sha1, size: clientInfo.size });

  const [javaPlan, assetsPlan] = await Promise.all([java ? planJava(java) : null, planAssets(version, gameDir)]);
  const groups = [
    { stage: 'Downloading Java', tasks: javaPlan?.tasks || [] },
    { stage: 'Downloading game files', tasks: gameTasks },
    { stage: 'Downloading assets', tasks: assetsPlan.tasks },
  ].map((g) => ({ ...g, done: 0 }));
  const tasks = groups.flatMap((g) => g.tasks.map((t) => ({ ...t, onDone: () => g.done++ })));
  await downloadAll(tasks, () => {
    const g = groups.find((x) => x.done < x.tasks.length) || groups.at(-1);
    progress(g.stage, g.done, g.tasks.length);
  }, PARALLEL);

  let nativesDir = path.join(paths.versionDir(version.id), 'natives');
  if (libs.natives.length) {
    progress('Unpacking native libraries', 0, 1);
    nativesDir = await extractNatives(libs.natives, nativesDir);
  } else {
    fs.mkdirSync(nativesDir, { recursive: true });
  }

  return {
    javaPath: javaPlan ? javaPlan.finish() : null,
    classpath: [...new Set([...libs.classpath, clientJar])],
    nativesDir,
    ...assetsPlan.finish(),
  };
}

module.exports = { installVersion, mavenPath, _internal: { extractNatives } };
