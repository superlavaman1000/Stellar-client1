// Downloads everything a version needs: client jar, libraries, native libraries and assets.
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const paths = require('./paths');
const { downloadFile, downloadAll } = require('./download');
const { downloadSet } = require('./checked-files');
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
          natives.push({ path: dest, exclude: lib.extract?.exclude || [] });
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

function extractNatives(natives, dir) {
  fs.rmSync(dir, { recursive: true, force: true });
  fs.mkdirSync(dir, { recursive: true });
  for (const { path: jar, exclude } of natives) {
    for (const entry of new AdmZip(jar).getEntries()) {
      if (entry.isDirectory) continue;
      if (exclude.some((prefix) => entry.entryName.startsWith(prefix))) continue;
      fs.writeFileSync(path.join(dir, path.basename(entry.entryName)), entry.getData());
    }
  }
}

async function installAssets(version, gameDir, onProgress) {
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
  await downloadSet(`assets-${info.id}`, info.sha1 || info.url, tasks, onProgress);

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
}

/**
 * Installs a resolved version. `progress(stage, done, total)` reports each stage.
 * Returns what the launch step needs: classpath, natives folder and asset locations.
 */
async function installVersion(version, gameDir, progress) {
  const clientInfo = version.downloads?.client;
  const clientJar = path.join(paths.versions(), version.jar, `${version.jar}.jar`);
  const libs = collectLibraries(version);
  const tasks = [...libs.tasks];
  if (clientInfo) tasks.push({ url: clientInfo.url, path: clientJar, sha1: clientInfo.sha1, size: clientInfo.size });

  await downloadAll(tasks, (done, total) => progress('Downloading game files', done, total));

  const nativesDir = path.join(paths.versions(), version.id, 'natives');
  if (libs.natives.length) {
    progress('Unpacking native libraries', 0, 1);
    extractNatives(libs.natives, nativesDir);
  } else {
    fs.mkdirSync(nativesDir, { recursive: true });
  }

  const assets = await installAssets(version, gameDir, (done, total) => progress('Downloading assets', done, total));

  return {
    classpath: [...new Set([...libs.classpath, clientJar])],
    nativesDir,
    ...assets,
  };
}

module.exports = { installVersion, mavenPath };
