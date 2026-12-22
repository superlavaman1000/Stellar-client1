// Downloads the Java runtime each Minecraft version asks for, from Mojang's own runtime builds,
// so players never have to install Java themselves.
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const { cachedJson } = require('./download');
const { downloadSet } = require('./checked-files');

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

const runtimes = () => cachedJson(RUNTIMES_URL, path.join(paths.meta(), 'java-runtimes.json'), { background: true });

/** Makes sure the runtime `component` (e.g. "java-runtime-delta") is installed and returns its java path. */
async function ensureJava(component, onProgress) {
  const all = await runtimes();
  const entries = all[platformKey()]?.[component];
  if (!entries || entries.length === 0) {
    throw new Error(`Mojang has no ${component} Java runtime for ${platformKey()}. Set a Java path in Settings.`);
  }
  const entry = entries[0];
  const dir = path.join(paths.runtimes(), component);
  const manifest = await cachedJson(
    entry.manifest.url,
    path.join(paths.meta(), 'java', `${component}-${entry.manifest.sha1}.json`),
    { immutable: true }
  );

  const tasks = [];
  const folders = [];
  const executables = [];
  for (const [rel, file] of Object.entries(manifest.files)) {
    const dest = path.join(dir, rel);
    if (file.type === 'directory') {
      folders.push(dest);
    } else if (file.type === 'file') {
      const raw = file.downloads.raw;
      tasks.push({ url: raw.url, path: dest, sha1: raw.sha1, size: raw.size });
      if (file.executable) executables.push(dest);
    }
  }
  const unchanged = await downloadSet(`java-${component}`, entry.manifest.sha1, tasks, onProgress);
  for (const f of unchanged ? [] : folders) fs.mkdirSync(f, { recursive: true });
  if (!unchanged && process.platform !== 'win32') {
    for (const f of executables) fs.chmodSync(f, 0o755);
  }
  return javaExecutable(dir);
}

module.exports = { ensureJava, refreshList: runtimes };
