// Test helpers: every test gets its own throw-away launcher folder under the system temp directory, and
// a stand-in for Electron that points the launcher there. Nothing here can reach the real
// %APPDATA%\Stellar Launcher, and nothing touches the network.
const fs = require('fs');
const os = require('os');
const path = require('path');
const AdmZip = require('adm-zip');

const MAIN = path.join(__dirname, '..', 'src', 'main');

/**
 * A fresh launcher back end in a new temp folder. Returns { root, load(name), cleanup() }: load('instances')
 * gives src/main/instances.js bound to that folder. Modules are loaded anew for each sandbox, so nothing
 * cached (settings, instance lists) leaks from one test into the next.
 */
function sandbox() {
  const root = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-launcher-test-'));
  for (const key of Object.keys(require.cache)) {
    if (key.startsWith(MAIN + path.sep)) delete require.cache[key];
  }
  const electronPath = require.resolve('electron');
  require.cache[electronPath] = {
    id: electronPath,
    filename: electronPath,
    loaded: true,
    exports: {
      // isPackaged: an installed launcher, so developer-mode shortcuts (local mod builds) stay off.
      app: { getPath: () => root, isPackaged: true, getVersion: () => '0.0.0-test' },
    },
  };
  // The tests must behave the same on a developer's PC, whatever is set there.
  for (const name of ['STELLAR_DEV', 'STELLAR_DEVELOPER', 'STELLAR_MOD_JAR']) delete process.env[name];
  return {
    root,
    load: (name) => require(path.join(MAIN, `${name}.js`)),
    cleanup: () => fs.rmSync(root, { recursive: true, force: true }),
  };
}

/** Writes a mod jar: a zip holding a fabric.mod.json with these fields (and a filler class). */
function writeModJar(file, meta) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const zip = new AdmZip();
  if (meta) zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify(meta)));
  zip.addFile('filler.txt', Buffer.from(`filler ${JSON.stringify(meta || {})}`));
  zip.writeZip(file);
  return file;
}

/** A Stellar Client jar as the launcher would download it. */
function stellarJar(file, { minecraft = '~26.3', loader = '>=0.20.1', version = '0.10.2' } = {}) {
  return writeModJar(file, {
    schemaVersion: 1,
    id: 'stellar',
    version,
    depends: { fabricloader: loader, minecraft, java: '>=25', 'fabric-api': '*' },
  });
}

/** Every file under a folder with its bytes as hex, to prove something was left exactly as it was. */
function snapshot(dir) {
  const out = {};
  const walk = (d) => {
    for (const entry of fs.readdirSync(d, { withFileTypes: true })) {
      const full = path.join(d, entry.name);
      if (entry.isDirectory()) walk(full);
      else out[path.relative(dir, full).replace(/\\/g, '/')] = fs.readFileSync(full).toString('hex');
    }
  };
  if (fs.existsSync(dir)) walk(dir);
  return out;
}

module.exports = { sandbox, writeModJar, stellarJar, snapshot };
