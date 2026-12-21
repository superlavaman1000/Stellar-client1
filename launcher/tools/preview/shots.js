// Screenshots of the launcher window without starting the launcher.
//
// Loads the real window (src/renderer/index.html through the real src/preload.js) in a hidden Electron
// window and saves PNGs of its pages under different themes and layouts, so a change to the UI can be
// looked at. The back end is a stand-in: settings, instances and "Add Stellar" are the real modules, but
// they live in a throw-away folder under the system temp directory; accounts, friends, Modrinth, news
// and launching are canned data. Nothing here reads or writes %APPDATA%\Stellar Launcher, signs in,
// or goes online.
//
// Usage (from launcher/):
//   npx electron tools/preview/shots.js --out <folder> [--only name,name] [--list]
// Scenarios are listed in SCENARIOS below; each one becomes <folder>/<name>.png.
const { app, BrowserWindow, ipcMain } = require('electron');
const fs = require('fs');
const os = require('os');
const path = require('path');

const arg = (name) => {
  const i = process.argv.indexOf(`--${name}`);
  return i === -1 ? null : process.argv[i + 1] || '';
};
const OUT = path.resolve(arg('out') || path.join(os.tmpdir(), 'stellar-preview-shots'));
const ONLY = (arg('only') || '').split(',').map((s) => s.trim()).filter(Boolean);

// A data folder of its own, set before anything can ask for one.
const userData = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-preview-'));
app.setName('Stellar Launcher Preview');
app.setPath('userData', userData);
// Offscreen windows paint without a GPU; this keeps the pictures the same on every PC.
app.disableHardwareAcceleration();

const MAIN = path.join(__dirname, '..', '..', 'src', 'main');
const RENDERER = path.join(__dirname, '..', '..', 'src', 'renderer');
const settings = require(path.join(MAIN, 'settings.js'));
const instances = require(path.join(MAIN, 'instances.js'));
const stellarAddon = require(path.join(MAIN, 'stellar-addon.js'));
const appearance = require(path.join(MAIN, 'appearance.js'));
const backgrounds = require(path.join(MAIN, 'backgrounds.js'));
const AdmZip = require('adm-zip');

// ---------- canned data ----------

const HOUR = 3600 * 1000;
const ids = {};

function jar(file, meta) {
  const zip = new AdmZip();
  zip.addFile('fabric.mod.json', Buffer.from(JSON.stringify(meta)));
  fs.mkdirSync(path.dirname(file), { recursive: true });
  zip.writeZip(file);
}

function seed() {
  const now = Date.now();
  const make = (key, name, mcVersion, loader, extra = {}) => {
    const inst = instances.create({ name, mcVersion, loader });
    instances.set(inst.id, { loaderVersion: loader === 'fabric' ? '0.20.1' : null, ...extra });
    ids[key] = inst.id;
    return inst.id;
  };
  make('stellar', 'Stellar Client', '26.3', 'fabric', { stellar: true, lastPlayed: now - 2 * HOUR, playMs: 41 * HOUR, launches: 96 });
  const pvp = make('pvp', 'Crystal PvP', '26.3', 'fabric', { lastPlayed: now - 26 * HOUR, playMs: 12.5 * HOUR, launches: 31 });
  // Its own settings (the Settings button on a profile), so the profile settings shots show some switched on.
  instances.saveSettings(pvp, { memoryMb: 6144, window: { fullscreen: false, width: 1920, height: 1080 }, env: '__GL_THREADED_OPTIMIZATIONS=0', hooks: { pre: '', wrapper: '', post: 'echo Thanks for playing' } });
  make('old', 'Old School 1.8', '1.8.9', 'vanilla', { lastPlayed: now - 9 * 24 * HOUR, playMs: 3 * HOUR, launches: 7 });
  make('pack', 'Skyblock Adventures', '1.21.4', 'fabric', { modpack: { projectId: 'demo', versionId: 'demo', title: 'Skyblock Adventures', icon: null }, lastPlayed: now - 3 * 24 * HOUR, playMs: 8 * HOUR, launches: 12 });
  make('vanilla', 'Survival World', '26.3', 'vanilla', { lastPlayed: now - 5 * HOUR, playMs: 20 * HOUR, launches: 40 });
  make('fresh', 'Build Server', '26.3', 'fabric', {});
  // Crystal PvP has mods of its own, so the mods list and "your other mods are left alone" can be seen.
  const mods = path.join(instances.dir(pvp), 'mods');
  jar(path.join(mods, 'sodium-0.7.0.jar'), { id: 'sodium', version: '0.7.0' });
  jar(path.join(mods, 'fabric-api-0.169.0+26.3.jar'), { id: 'fabric-api', version: '0.169.0+26.3' });
  jar(path.join(mods, 'my-hud-tweaks.jar'), { id: 'hudtweaks', version: '1.2' });
  instances.set(pvp, {
    mods: {
      AANobbMI: { projectId: 'AANobbMI', slug: 'sodium', filename: 'sodium-0.7.0.jar', title: 'Sodium', versionNumber: 'mc26.3-0.7.0', icon: null },
      P7dR8mSH: { projectId: 'P7dR8mSH', slug: 'fabric-api', filename: 'fabric-api-0.169.0+26.3.jar', title: 'Fabric API', versionNumber: '0.169.0+26.3', icon: null },
    },
  });
}

const person = (name, n) => ({ name, uuid: `0000000000004000800000000000000${n}` });
const social = {
  status: 'online',
  label: 'Online',
  url: '',
  self: person('Player', 0),
  friends: [
    { ...person('NovaStrike', 1), online: true, server: 'pvp.example.net', status: 'online', favorite: true },
    { ...person('Lumen', 2), online: true, server: '', status: 'online' },
    { ...person('Quasar_', 3), online: true, server: '', status: 'away' },
    { ...person('Orbitalis', 4), online: false },
    { ...person('TinyComet', 5), online: false },
  ],
  incoming: [person('Pulsar', 6)],
  outgoing: [],
  party: null,
  partyInvites: [],
  dms: {},
  partyChat: [],
  reply: null,
  wallet: { stardust: 12500, owned: [], earnedToday: 120, dailyCap: 600, perMinute: 2, streak: 3 },
  discord: { linked: null },
  discordCode: null,
};

const versions = ['26.3', '26.2', '26.1', '1.21.4', '1.20.1', '1.8.9'].map((id, i) => ({ id, type: 'release', releaseTime: new Date(Date.now() - i * 90 * 24 * HOUR).toISOString() }));

const hits = ['Sodium', 'Lithium', 'Iris Shaders', 'Mod Menu', 'Zoomify', 'Entity Culling', 'Fabric API', 'Cloth Config'].map((title, i) => ({
  id: `demo${i}`, slug: title.toLowerCase().replace(/\W+/g, '-'), title, author: 'someone', icon: null, downloads: 9_000_000 - i * 870_000,
  description: 'A made-up search result so the Browse page has cards to lay out in the preview.', categories: ['optimization', 'utility'], versions: ['26.3'],
}));

/** Other launchers' folders, made up, for the Import window: a Prism Fabric pack, a CurseForge Forge pack, a Modrinth App profile. */
function fakeLaunchers() {
  const base = path.join(userData, 'fake-launchers');
  const appData = path.join(base, 'AppData');
  const home = path.join(base, 'home');
  const put = (file, text) => {
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, text);
  };
  const gameFiles = (dir, mods) => {
    for (let i = 0; i < mods; i++) put(path.join(dir, 'mods', `mod${i}.jar`), 'x');
    put(path.join(dir, 'saves', 'Survival', 'level.dat'), 'x');
    put(path.join(dir, 'saves', 'Creative', 'level.dat'), 'x');
    put(path.join(dir, 'resourcepacks', 'Pack.zip'), 'x');
    put(path.join(dir, 'options.txt'), 'x');
  };
  const prism = path.join(appData, 'PrismLauncher', 'instances', 'Crystal PvP 1.21.4');
  put(path.join(prism, 'instance.cfg'), 'name=Crystal PvP 1.21.4\n');
  put(path.join(prism, 'mmc-pack.json'), JSON.stringify({ components: [{ uid: 'net.minecraft', version: '1.21.4' }, { uid: 'net.fabricmc.fabric-loader', version: '0.16.10' }] }));
  gameFiles(path.join(prism, '.minecraft'), 14);
  const cf = path.join(home, 'curseforge', 'minecraft', 'Instances', 'All the Mods 9');
  put(path.join(cf, 'minecraftinstance.json'), JSON.stringify({ name: 'All the Mods 9', gameVersion: '1.20.1', baseModLoader: { name: 'forge-47.2.0', type: 1 } }));
  gameFiles(cf, 40);
  const mr = path.join(appData, 'ModrinthApp', 'profiles', 'Fabulously Optimized');
  gameFiles(mr, 9);
  return { APPDATA: appData, USERPROFILE: home };
}

function register() {
  const handle = (channel, fn) => ipcMain.handle(channel, (_e, ...args) => fn(...args));
  handle('settings:get', () => settings.get());
  handle('settings:save', (patch) => {
    const saved = settings.save(patch);
    if (patch && 'appearance' in patch) appearance.applyToWindow(win, saved.appearance);
    return saved;
  });
  // STELLAR_PREVIEW_DEV=1: the window as a developer-mode launcher shows it (every cosmetic unlocked).
  handle('settings:system', () => ({ totalMemMb: 16384, discordAvailable: true, devMode: process.env.STELLAR_PREVIEW_DEV === '1' }));
  // PvP Styles item icons: from a client jar named by STELLAR_PREVIEW_CLIENT_JAR (copied into the temp
  // versions folder), else none, and the window keeps its drawn icons.
  handle('pvp:itemIcons', () => {
    const jar = process.env.STELLAR_PREVIEW_CLIENT_JAR;
    const versionsDir = path.join(userData, 'versions');
    if (jar && fs.existsSync(jar)) {
      fs.mkdirSync(path.join(versionsDir, '26.3'), { recursive: true });
      fs.copyFileSync(jar, path.join(versionsDir, '26.3', '26.3.jar'));
    }
    const { nativeImage } = require('electron');
    return require(path.join(MAIN, 'pvp-item-icons.js')).load({ versionsDir, cacheDir: path.join(userData, 'cache', 'pvp-icons'), nativeImage });
  });
  handle('look:pickBackground', () => null);
  handle('look:background', () => backgrounds.dataUrl(settings.get().appearance.backgroundImage));
  handle('look:clearBackground', () => {
    backgrounds.removeAll();
    return settings.save({ appearance: { backgroundImage: '', backgroundMode: 'scene' } });
  });
  handle('versions:list', () => versions);
  handle('versions:fabricGames', () => versions.map((v) => v.id).filter((id) => id !== '1.8.9'));
  handle('instances:list', () => instances.list());
  handle('instances:create', (data) => instances.create(data));
  handle('instances:update', (id, patch) => instances.rename(id, patch?.name));
  handle('instances:remove', (id) => instances.remove(id));
  handle('instances:saveSettings', (id, patch) => instances.saveSettings(id, patch || {}));
  handle('instances:duplicate', (id) => instances.duplicate(id));
  handle('instances:pickIcon', () => null);
  handle('instances:clearIcon', (id) => instances.setIcon(id, null));
  handle('instances:pickJava', () => null);
  handle('instances:testJava', () => 'Java 21.0.5 (64-bit)');
  handle('instances:exportInfo', () => [
    { key: 'mods', label: 'Mods', on: true, count: 30, bytes: 123e6 },
    { key: 'config', label: 'Mod settings (config)', on: true, count: 46, bytes: 360e3 },
    { key: 'resourcepacks', label: 'Resource packs', on: true, count: 11, bytes: 19e6 },
    { key: 'shaderpacks', label: 'Shader packs', on: true, count: 0, bytes: 0 },
    { key: 'options', label: 'Game options (options.txt)', on: true, count: 1, bytes: 8e3 },
    { key: 'servers', label: 'Server list', on: true, count: 1, bytes: 1e5 },
    { key: 'saves', label: 'Worlds', on: false, count: 2568, bytes: 1.45e9 },
  ]);
  handle('instances:detectJava', () => [{ path: 'C:\\Program Files\\Eclipse Adoptium\\jdk-25\\bin\\javaw.exe', version: 'Java 25.0.1 (64-bit)' }, { path: 'C:\\Users\\You\\AppData\\Roaming\\.minecraft\\runtime\\java-runtime-delta\\bin\\javaw.exe', version: 'Java 21.0.7 (64-bit)' }]);
  handle('instances:setVersion', (id) => instances.get(id));
  handle('versions:fabricLoaders', () => [{ version: '0.20.1', stable: true }, { version: '0.20.0', stable: true }, { version: '0.20.2-beta.1', stable: false }]);
  handle('auth:status', () => ({ configured: true, dev: false, offline: true, account: null, accounts: [] }));
  handle('badges:get', () => ({ players: {} }));
  handle('links:get', () => ({ discord: 'https://discord.gg/preview' }));
  handle('community:get', () => ({ online: 1287, playing: 912, discord: 'https://discord.gg/preview' }));
  handle('news:get', () => null);
  // The bundled catalogue, offline (the launcher's own copy, never GitHub).
  handle('pvp:styles', () => {
    const pvp = require(path.join(MAIN, 'pvpstyles.js'));
    const data = pvp.clean(JSON.parse(fs.readFileSync(path.join(MAIN, 'pvp-styles.json'), 'utf8')));
    const names = JSON.parse(fs.readFileSync(path.join(MAIN, 'stellar-modules.json'), 'utf8')).modules;
    return { ...data, source: 'bundled', modules: names };
  });
  handle('wardrobe:get', () => ({}));
  handle('wardrobe:set', (equipped) => equipped || {});
  handle('updater:status', () => ({ status: 'current' }));
  handle('app:version', () => require('../../package.json').version);
  handle('social:get', () => social);
  handle('social:send', () => true);
  handle('stellar:instance', () => instances.list().find((i) => i.stellar));
  handle('stellar:supported', () => stellarAddon.supported().mcVersion);
  // The version picker: canned, as if releases had jars for 26.3 and 26.4.
  handle('stellar:versions', () => {
    const v = require(path.join(MAIN, 'stellar-versions.js'));
    const ready = new Set(['26.3', '26.4']);
    return { current: '26.3', offline: false, versions: v.allVersions().map((version) => ({ version, family: v.familyOf(version), available: ready.has(v.familyOf(version)) })) };
  });
  handle('stellar:addon', (id) => stellarAddon.info(id));
  handle('stellar:setAddon', (id, on) => {
    stellarAddon.setEnabled(id, Boolean(on));
    return stellarAddon.info(id);
  });
  handle('modrinth:search', () => ({ total: hits.length, hits }));
  handle('mods:list', (id) => require(path.join(MAIN, 'modrinth.js')).listMods(id));
  handle('game:active', () => ({ running: [], installing: [] }));
  // The Optimizations tab: the real module, with Modrinth canned (on 1.21.4 two mods pretend to have no build, to show that).
  const optimizations = require(path.join(MAIN, 'optimizations.js'));
  const noBuild = { '1.21.4': ['sodium-extra', 'scalablelux'] };
  const cannedModrinth = {
    compatibleVersions: async (projectId, mc) => {
      const entry = optimizations.CATALOG.find((m) => m.projectId === projectId);
      return (noBuild[mc] || []).includes(entry?.slug) ? [] : [{ id: 'demo', version_number: '1.0', files: [] }];
    },
    fetchProjects: async () => [],
  };
  handle('optimizations:info', (id) => optimizations.info(id, cannedModrinth));
  // Import: the real module, looking at made-up launcher folders in the temp folder (never the real ones).
  const importer = require(path.join(MAIN, 'import.js'));
  handle('import:detect', () => {
    importer.forget();
    return importer.remember(importer.detect(fakeLaunchers(), 'win32'));
  });
  // Everything else (launching, installing, signing in) does nothing here.
  for (const channel of ['settings:openRoot', 'instances:openFolder', 'skin:default', 'auth:login', 'auth:logout', 'auth:switch', 'updater:check', 'updater:install', 'modpack:install', 'mods:install', 'packs:install', 'mods:remove', 'mods:setEnabled', 'mods:checkUpdates', 'mods:applyUpdates', 'optimizations:set', 'optimizations:recommended', 'import:pickFolder', 'import:pickZip', 'import:run', 'import:done', 'diagnostics:fix', 'diagnostics:openReport', 'diagnostics:shareLog', 'game:launch', 'game:kill']) {
    handle(channel, () => null);
  }
}

// ---------- scenarios ----------
// look: Settings > Appearance values laid over the defaults. prefs: the older switches kept by the window
// (fx.js). run: JavaScript in the page after it has started, e.g. go('library'). size: [width, height].

const SCENARIOS = [
  { name: 'default-home' },
  { name: 'default-home-versions', run: "document.querySelector('.version-pick').click()" },
  { name: 'default-home-versions-switch', run: "pickStellarVersion('26.4')" },
  { name: 'default-library', run: "go('library')" },
  { name: 'default-instance-custom', run: () => `go('instance', ${JSON.stringify(ids.pvp)})` },
  { name: 'default-instance-oldversion', run: () => `go('instance', ${JSON.stringify(ids.pack)})` },
  { name: 'default-instance-vanilla', run: () => `go('instance', ${JSON.stringify(ids.vanilla)})` },
  { name: 'default-instance-stellar', run: () => `go('instance', ${JSON.stringify(ids.stellar)})` },
  { name: 'default-instance-optimizations', run: () => `state.modTab[${JSON.stringify(ids.pvp)}] = 'opt'; go('instance', ${JSON.stringify(ids.pvp)})` },
  { name: 'default-instance-stellar-optimizations', run: () => `state.modTab[${JSON.stringify(ids.stellar)}] = 'opt'; go('instance', ${JSON.stringify(ids.stellar)}); setTimeout(() => document.getElementById('view').scrollTo({ top: 260, behavior: 'instant' }), 500)`, wait: 1400 },
  { name: 'default-instance-optimizations-old', run: () => `state.modTab[${JSON.stringify(ids.pack)}] = 'opt'; go('instance', ${JSON.stringify(ids.pack)}); setTimeout(() => { document.querySelector('.opt-not')?.setAttribute('open', ''); document.getElementById('view').scrollTo({ top: 9999, behavior: 'instant' }); }, 500)`, wait: 1400 },
  { name: 'default-profile-general', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'general')`, wait: 1200 },
  { name: 'default-profile-install', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'install')`, wait: 1600 },
  { name: 'default-profile-window', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'window')`, wait: 1200 },
  { name: 'default-profile-java', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'java')`, wait: 1200 },
  { name: 'default-profile-hooks', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'hooks')`, wait: 1200 },
  { name: 'default-profile-install-edit', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'install'); setTimeout(() => document.querySelector('[data-ps-action=edit]')?.click(), 400)`, wait: 1800 },
  { name: 'default-profile-java-detect', run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'java'); setTimeout(() => document.querySelector('[data-ps-action=java-detect]')?.click(), 400)`, wait: 1600 },
  { name: 'default-profile-window-default', run: () => `go('instance', ${JSON.stringify(ids.stellar)}); openProfileSettings(${JSON.stringify(ids.stellar)}, 'window')`, wait: 1200 },
  { name: 'default-profile-stellar-install', run: () => `go('instance', ${JSON.stringify(ids.stellar)}); openProfileSettings(${JSON.stringify(ids.stellar)}, 'install')`, wait: 1600 },
  { name: 'daylight-profile-java', look: { theme: 'daylight' }, run: () => `go('instance', ${JSON.stringify(ids.pvp)}); openProfileSettings(${JSON.stringify(ids.pvp)}, 'java')`, wait: 1200 },
  { name: 'default-browse', run: "state.browse.type = 'mod'; go('browse')" },
  { name: 'default-browse-pvp', run: "state.browse.type = 'pvp'; go('browse')" },
  { name: 'default-browse-optimizations', run: () => `state.browse.type = 'opt'; state.browse.target = ${JSON.stringify(ids.pvp)}; go('browse')`, wait: 1400 },
  { name: 'daylight-browse-optimizations', look: { theme: 'daylight' }, run: "state.browse.type = 'opt'; go('browse')", wait: 1400 },
  { name: 'default-browse-pvp-style', run: "state.browse.type = 'pvp'; state.browse.pvp.style = 'nethpot'; go('browse')" },
  { name: 'default-wardrobe', run: "go('wardrobe')" },
  { name: 'default-shop', run: "go('shop')" },
  // every store and Cosmetics tab, so each item's picture can be checked
  ...['cape', 'hat', 'back', 'pet', 'aura', 'shield', 'trim', 'emote'].map((t) => ({ name: `shop-tab-${t}`, run: `shop.tab = '${t}'; go('shop')` })),
  ...['cape', 'hat', 'back', 'pet', 'aura', 'shield', 'trim'].map((t) => ({ name: `wardrobe-tab-${t}`, run: `wardrobe.slot = '${t}'; go('wardrobe')` })),
  { name: 'default-friends', run: "go('friends')" },
  { name: 'default-settings', run: "go('settings')" },
  { name: 'default-settings-layout', run: "go('settings'); document.getElementById('look-layout')?.scrollIntoView({ block: 'start', behavior: 'instant' })" },
  { name: 'default-settings-search', run: "go('settings'); const s = document.getElementById('settings-search'); s.value = 'sidebar'; s.dispatchEvent(new Event('input', { bubbles: true }))" },
  { name: 'default-new-instance', run: "go('library'); openNewInstance()" },
  { name: 'default-import', run: "go('library'); openImport()", wait: 1400 },
  { name: 'daylight-import', look: { theme: 'daylight' }, run: "go('library'); openImport()", wait: 1400 },

  { name: 'midnight-home', look: { theme: 'midnight' } },
  { name: 'midnight-library', look: { theme: 'midnight' }, run: "go('library')" },
  { name: 'daylight-home', look: { theme: 'daylight' } },
  { name: 'daylight-library', look: { theme: 'daylight' }, run: "go('library')" },
  { name: 'daylight-instance', look: { theme: 'daylight' }, run: () => `go('instance', ${JSON.stringify(ids.pvp)})` },
  { name: 'daylight-instance-optimizations', look: { theme: 'daylight' }, run: () => `state.modTab[${JSON.stringify(ids.pvp)}] = 'opt'; go('instance', ${JSON.stringify(ids.pvp)})` },
  { name: 'daylight-browse', look: { theme: 'daylight' }, run: "state.browse.type = 'mod'; go('browse')" },
  { name: 'daylight-wardrobe', look: { theme: 'daylight' }, run: "go('wardrobe')" },
  { name: 'daylight-shop', look: { theme: 'daylight' }, run: "go('shop')" },
  { name: 'daylight-friends', look: { theme: 'daylight' }, run: "go('friends')" },
  { name: 'daylight-settings', look: { theme: 'daylight' }, run: "go('settings')" },
  { name: 'daylight-modal', look: { theme: 'daylight' }, run: "go('library'); openNewInstance()" },
  { name: 'contrast-home', look: { theme: 'contrast' } },
  { name: 'contrast-library', look: { theme: 'contrast' }, run: "go('library')" },
  { name: 'contrast-settings', look: { theme: 'contrast' }, run: "go('settings')" },
  { name: 'ember-home', look: { theme: 'ember' } },
  { name: 'ember-settings', look: { theme: 'ember' }, run: "go('settings')" },
  { name: 'aurora-home', look: { theme: 'aurora' } },
  { name: 'aurora-library', look: { theme: 'aurora' }, run: "go('library')" },
  ...['midnight-red', 'arctic-blue', 'phantom-purple', 'emerald', 'monochrome'].flatMap((theme) => [
    { name: `${theme}-home`, look: { theme } },
    { name: `${theme}-settings`, look: { theme }, run: "go('settings')" },
  ]),

  { name: 'accent-custom', look: { accent: '#22c55e' } },
  { name: 'accent-settings', look: { accent: '#ec4899', roundness: 14 }, run: "go('settings')" },
  { name: 'bg-nebula-still', look: { backgroundMode: 'still' }, prefs: { background: 'nebula' } },
  { name: 'bg-solid', look: { backgroundMode: 'solid' }, run: "go('library')" },
  { name: 'bg-image', look: { panelOpacity: 60, backgroundDim: 45, backgroundBlur: 6 }, image: true, run: "go('library')" },
  { name: 'bg-image-sharp', look: { panelOpacity: 100, backgroundDim: 20 }, image: true },
  { name: 'round-0', look: { roundness: 0 }, run: "go('library')" },
  { name: 'round-18', look: { roundness: 18 }, run: "go('library')" },
  { name: 'zoom-80', look: { zoom: 80 } },
  { name: 'zoom-120', look: { zoom: 120 } },
  { name: 'zoom-130-settings', look: { zoom: 130 }, run: "go('settings')", size: [960, 600] },

  { name: 'sidebar-expanded', look: { sidebar: 'expanded' } },
  { name: 'sidebar-expanded-daylight', look: { sidebar: 'expanded', theme: 'daylight' }, run: "go('library')" },
  { name: 'sidebar-icons', look: { sidebar: 'icons' } },
  { name: 'sidebar-reordered', look: { sidebar: 'expanded', navOrder: ['library', 'home', 'friends', 'browse', 'wardrobe', 'shop'], navHidden: ['shop', 'wardrobe'], startPage: 'library' } },
  { name: 'home-all-sections', look: { home: { quickPlay: true, news: true, friends: true, stats: true } }, run: "document.getElementById('view').scrollTo({ top: 330, behavior: 'instant' })" },
  { name: 'home-bare', look: { home: { quickPlay: false, news: false, friends: false, stats: false } } },
  { name: 'home-stats-daylight', look: { theme: 'daylight', home: { quickPlay: true, news: false, friends: true, stats: true } }, run: "document.getElementById('view').scrollTo({ top: 330, behavior: 'instant' })" },
  { name: 'library-list', look: { libraryView: 'list' }, run: "go('library')" },
  { name: 'library-list-daylight', look: { libraryView: 'list', theme: 'daylight', sidebar: 'icons' }, run: "go('library')" },
  { name: 'small-window', size: [960, 600], look: { sidebar: 'expanded' }, run: "go('settings')" },
  { name: 'home-discord', run: "refreshCommunity(); document.getElementById('view').scrollTo({ top: 250, behavior: 'instant' })" },
  { name: 'home-discord-code', run: "refreshCommunity(); state.social.discordCode = { code: 'K7PQ2M', expiresAt: Date.now() + 581000 }; openDiscordLink()" },
  { name: 'home-discord-linked-daylight', look: { theme: 'daylight' }, run: "state.social.discord = { linked: { id: '1', name: 'novastrike' } }; refreshCommunity(); render(); document.getElementById('view').scrollTo({ top: 250, behavior: 'instant' })" },
];

// ---------- running them ----------

let win = null;
const sleep = (ms) => new Promise((resolve) => setTimeout(resolve, ms));

async function shoot(s) {
  const [width, height] = s.size || [1280, 780];
  win.setContentSize(width, height);
  const look = { ...(s.look || {}) };
  if (s.image) {
    look.backgroundImage = backgrounds.importImage(path.join(RENDERER, 'img', 'end', 'end_pillars.jpg'));
    look.backgroundMode = 'image';
  }
  settings.save({ appearance: { ...appearance.defaults(), ...look } });
  const prefs = { v: 3, bootSplash: false, animations: false, sound: false, ...(s.prefs || {}) };
  // The window's own switches, and no leftover look from the scenario before.
  await win.webContents.executeJavaScript(`localStorage.clear(); localStorage.setItem('stellar.ui', ${JSON.stringify(JSON.stringify(prefs))}); true`);
  win.webContents.reload();
  for (let i = 0; i < 100; i++) {
    await sleep(100);
    const ready = await win.webContents.executeJavaScript("typeof state !== 'undefined' && !!state.settings && !document.getElementById('boot') && state.instances.length > 0").catch(() => false);
    if (ready) break;
  }
  // As main.js does when the page has loaded: interface size and the title bar colours.
  appearance.applyToWindow(win, settings.get().appearance);
  const run = typeof s.run === 'function' ? s.run() : s.run;
  if (run) await win.webContents.executeJavaScript(`(() => { ${run} })(); true`).catch((err) => console.error(`  ${s.name}: ${err.message}`));
  await sleep(s.wait || 900);
  const image = await win.webContents.capturePage();
  fs.writeFileSync(path.join(OUT, `${s.name}.png`), image.toPNG());
  console.log(`  ${s.name}.png`);
}

app.whenReady().then(async () => {
  if (process.argv.includes('--list')) {
    console.log(SCENARIOS.map((s) => s.name).join('\n'));
    app.exit(0);
    return;
  }
  fs.mkdirSync(OUT, { recursive: true });
  seed();
  register();
  win = new BrowserWindow({
    width: 1280,
    height: 780,
    show: false,
    useContentSize: true,
    webPreferences: {
      preload: path.join(__dirname, '..', '..', 'src', 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      offscreen: true,
    },
  });
  const problems = [];
  win.webContents.on('console-message', (event) => {
    const level = event.level;
    if (level === 'error' || level === 'warning') problems.push(`[${level}] ${event.message}`);
  });
  win.webContents.setWindowOpenHandler(() => ({ action: 'deny' }));
  await win.loadFile(path.join(RENDERER, 'index.html'));
  const list = ONLY.length ? SCENARIOS.filter((s) => ONLY.some((o) => s.name === o || (o.endsWith('*') && s.name.startsWith(o.slice(0, -1))))) : SCENARIOS;
  console.log(`Saving ${list.length} screenshots to ${OUT}`);
  let failed = 0;
  for (const s of list) {
    try {
      await shoot(s);
    } catch (err) {
      failed++;
      console.error(`  ${s.name}: ${err.stack || err}`);
    }
  }
  const unique = [...new Set(problems)];
  if (unique.length) console.log(`Console problems (${unique.length}):\n${unique.slice(0, 40).join('\n')}`);
  win.destroy();
  app.exit(failed ? 1 : 0);
});

// The throw-away data folder goes once Electron has let go of it (best effort: it is in the temp folder anyway).
process.on('exit', () => {
  try {
    fs.rmSync(userData, { recursive: true, force: true, maxRetries: 3 });
  } catch {
    // still in use: Windows clears the temp folder in its own time
  }
});
