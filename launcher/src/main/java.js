// Downloads the Java runtime each Minecraft version asks for, from Mojang's own runtime builds,
// so players never have to install Java themselves.
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const { cachedJson, downloadAll } = require('./download');

const RUNTIMES_URL =
  'https://launchermeta.mojang.com/v1/products/java-runtime/2ec0cc96c44e5a76b9c8b7c39df7210883d12871/all.json';

function platformKey() {
  if (process.platform === 'win32') {
    if (process.arch === 'arm64') return 'windows-arm64';
    return process.arch === 'ia32' ? 'windows-x86' : 'windows-x64';
  }
  if (process.platform === 'darwin') return process.arch === 'arm64' ? 'mac-os-arm64' : 'mac-os';
  return process.arch === 'ia32' ? 'linux-i386' : 'linux';
}

function javaExecutable(dir) {
  if (process.platform === 'win32') return path.join(dir, 'bin', 'javaw.exe');
  if (process.platform === 'darwin') return path.join(dir, 'jre.bundle', 'Contents', 'Home', 'bin', 'java');
  return path.join(dir, 'bin', 'java');
}

/** A saved runtime list younger than this is used as it is; an older one too, but refreshed for the next launch. */
const LIST_MAX_AGE_MS = 6 * 60 * 60 * 1000;

/** Mojang's entry for a runtime on this PC. The saved list answers when it has it, so a launch doesn't wait for it. */
async function runtimeEntry(component) {
  const file = path.join(paths.meta(), 'java-runtimes.json');
  const find = (all) => all?.[platformKey()]?.[component]?.[0];
  return find(await cachedJson(RUNTIMES_URL, file, { maxAge: LIST_MAX_AGE_MS, background: true })) || find(await cachedJson(RUNTIMES_URL, file));
}

/**
 * What the runtime `component` (e.g. "java-runtime-delta") needs: { tasks, finish }. tasks: its files for
 * downloadAll. finish(), once they are there, returns the java path.
 */
async function planJava(component) {
  const entry = await runtimeEntry(component);
  if (!entry) {
    throw new Error(`Mojang has no ${component} Java runtime for ${platformKey()}. Set a Java path in Settings.`);
  }
  const dir = path.join(paths.runtimes(), component);
  const manifest = await cachedJson(
    entry.manifest.url,
    path.join(paths.meta(), 'java', `${component}-${entry.manifest.sha1}.json`),
    { immutable: true }
  );

  const tasks = [];
  const executables = [];
  for (const [rel, file] of Object.entries(manifest.files)) {
    const dest = path.join(dir, rel);
    if (file.type === 'directory') {
      fs.mkdirSync(dest, { recursive: true });
    } else if (file.type === 'file') {
      const raw = file.downloads.raw;
      tasks.push({ url: raw.url, path: dest, sha1: raw.sha1, size: raw.size });
      if (file.executable) executables.push(dest);
    }
  }
  const finish = () => {
    if (process.platform !== 'win32') {
      for (const f of executables) fs.chmodSync(f, 0o755);
    }
    return javaExecutable(dir);
  };
  return { tasks, finish };
}

/** Makes sure the runtime `component` is installed and returns its java path. */
async function ensureJava(component, onProgress) {
  const { tasks, finish } = await planJava(component);
  await downloadAll(tasks, onProgress);
  return finish();
}

module.exports = { ensureJava, planJava };
