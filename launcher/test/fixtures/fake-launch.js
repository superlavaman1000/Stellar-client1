// A launcher back end whose game is a small Node program: everything around it (accounts, downloads, Java) is a
// stand-in, launch.js itself is the real one. The profile's wrapper command starts the program instead of Java.
const fs = require('fs');
const path = require('path');
const { sandbox } = require('../helpers');

/** Returns { box, id, instances, launchModule }. script: the game's code. settings: the profile's own settings. */
function fakeLaunch(script, { settings = {} } = {}) {
  const box = sandbox();
  const swap = (name, exports) => {
    const file = path.join(__dirname, '..', '..', 'src', 'main', `${name}.js`);
    require.cache[file] = { id: file, filename: file, loaded: true, exports };
  };
  swap('auth', { isConfigured: () => false, hasAccount: () => false, offlinePlay: () => true });
  swap('versions', {
    resolveVersion: async () => ({ id: 'test', mainClass: 'game.Main', libraries: [], arguments: { jvm: ['-cp', '${classpath}'], game: ['--username', '${auth_player_name}'] } }),
    latestFabricLoader: async () => '1',
  });
  swap('install', { installVersion: async () => ({ classpath: ['client.jar'], nativesDir: box.root, assetsRoot: box.root, gameAssets: box.root, assetIndexId: '1' }) });
  swap('java', { ensureJava: async () => path.join(box.root, 'javaw.exe') });
  const instances = box.load('instances');
  const launchModule = box.load('launch');
  const game = path.join(box.root, 'game.js');
  fs.writeFileSync(game, script);
  const { id } = instances.create({ name: 'Test', mcVersion: '1.8.9', loader: 'vanilla' });
  instances.saveSettings(id, { ...settings, hooks: { wrapper: `"${process.execPath}" "${game}"` } });
  return { box, id, instances, launchModule };
}

module.exports = { fakeLaunch };
