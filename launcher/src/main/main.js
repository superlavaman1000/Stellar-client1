// Electron entry point: creates the window and connects the UI to the launcher back end.
const { app, BrowserWindow, ipcMain, shell, Tray, Menu, nativeImage, clipboard, dialog } = require('electron');
const os = require('os');
const path = require('path');
const paths = require('./paths');
const settings = require('./settings');
const instances = require('./instances');
const versions = require('./versions');
const { launchInstance, adoptRunning, killInstance, activeIds } = require('./launch');
const modrinth = require('./modrinth');
const stellar = require('./stellar');
const stellarAddon = require('./stellar-addon');
const viafabricplus = require('./viafabricplus');
const optimizations = require('./optimizations');
const appearance = require('./appearance');
const backgrounds = require('./backgrounds');
const auth = require('./auth');
const diagnostics = require('./diagnostics');
const modcheck = require('./modcheck');
const social = require('./social');
const wardrobe = require('./wardrobe');
const updater = require('./updater');
const discord = require('./discord');
const pvpStyles = require('./pvpstyles');
const devmode = require('./devmode');
const importer = require('./import');
const profileSettings = require('./profile-settings');
const exporter = require('./export');
const { USER_AGENT } = require('./download');
const { friendly } = require('./friendly');
const gpuPreference = require('./gpu-preference');

// Show as Stellar Launcher to Windows (taskbar grouping, notifications), not as Electron.
app.setName('Stellar Launcher');
if (process.platform === 'win32') app.setAppUserModelId('net.stellarclient.launcher');

// The launcher can sit in the tray while a game runs. Opening it again then shows that one instead of starting a
// second launcher (which wouldn't know about the game). Running from source stays out of this.
const primary = devmode.devMode() || app.requestSingleInstanceLock();
if (!primary) app.quit();
app.on('second-instance', () => {
  showFromGame();
  if (win && !win.isDestroyed()) win.focus();
});

let win = null;
let tray = null;
// The launcher is really closing: windows may close and nothing asks any more.
let quitting = false;

/** While a game runs: what the "When the game starts" setting asks the launcher window to do. */
function hideForGame() {
  const mode = settings.get().afterLaunch;
  if (!win || win.isDestroyed() || mode === 'keep') return;
  if (mode === 'minimize') {
    win.minimize();
    return;
  }
  hideToTray();
}

/** Hides the window behind a tray icon with Show and Quit. */
function hideToTray() {
  if (!tray) {
    const icon = nativeImage.createFromPath(path.join(__dirname, '..', '..', 'assets', 'icon.png')).resize({ width: 16, height: 16 });
    tray = new Tray(icon);
    tray.setToolTip('Stellar Launcher');
    tray.setContextMenu(Menu.buildFromTemplate([
      { label: 'Show Stellar Launcher', click: showFromGame },
      { label: 'Quit', click: () => app.quit() },
    ]));
    tray.on('click', showFromGame);
  }
  win.hide();
}

let trayExplained = false;

/** Closing the window while a game runs: the launcher goes to the tray, for crash help and the game's output. */
function closeToTray() {
  hideToTray();
  if (trayExplained || process.platform !== 'win32') return;
  trayExplained = true;
  tray.displayBalloon({ title: 'Stellar Launcher is still here', content: 'It waits next to the clock while you play and comes back when your game closes.', iconType: 'info', noSound: true });
}

let asking = false;

/** Quit while a game runs: says what that means and lets the player decide. The game keeps running either way. */
async function askToQuit() {
  if (asking) return;
  asking = true;
  try {
    const options = {
      type: 'question',
      title: 'Stellar Launcher',
      message: 'Minecraft is still running',
      detail: "You can quit the launcher: your game keeps running. Until you open the launcher again you won't get crash help, and the game's output isn't shown here.",
      buttons: ['Quit the launcher', 'Cancel'],
      defaultId: 1,
      cancelId: 1,
      noLink: true,
    };
    const { response } = win && !win.isDestroyed() && win.isVisible() && !win.isMinimized() ? await dialog.showMessageBox(win, options) : await dialog.showMessageBox(options);
    // The game may have closed while the question was open: that brings the launcher back, and Quit still means quit.
    if (response === 0) quitNow();
  } finally {
    asking = false;
  }
}

/** Closes the launcher without asking. A game that is running stays. */
function quitNow() {
  quitting = true;
  app.quit();
}

/** Brings the window back when the game closes (or from the tray). */
function showFromGame() {
  if (tray) {
    tray.destroy();
    tray = null;
  }
  if (!win || win.isDestroyed()) return;
  if (win.isMinimized()) win.restore();
  win.show();
}

function send(channel, data) {
  if (win && !win.isDestroyed()) win.webContents.send(channel, data);
}

// Social connects while the window is still loading: a notification from then (the daily Stardust
// bonus, a friend request waiting at sign-in) would reach no listener, so it waits for the page.
let pageReady = false;
const earlyNotes = [];
function notify(note) {
  if (pageReady) send('social:notify', note);
  else if (earlyNotes.length < 20) earlyNotes.push(note);
}

/**
 * Every request from the window goes through here: network failures ("fetch failed", ENOTFOUND,
 * "HTTP 503 for https://…") reach the player as plain words, the technical detail only goes to the log.
 */
function handle(channel, fn) {
  ipcMain.handle(channel, async (...args) => {
    try {
      return await fn(...args);
    } catch (err) {
      throw friendly(err, channel);
    }
  });
}

/** Mod, modpack, pack and update installs running now: the auto-updater waits for them to finish. */
let tasks = 0;
const tracked = (fn) => async (...args) => {
  tasks++;
  try {
    return await fn(...args);
  } finally {
    tasks--;
  }
};

function createWindow() {
  // The theme's title bar from the first frame (Settings > Appearance), so nothing flashes dark or light.
  const look = appearance.windowLook(settings.get().appearance);
  win = new BrowserWindow({
    width: 1280,
    height: 780,
    minWidth: 960,
    minHeight: 600,
    backgroundColor: look.background,
    title: 'Stellar Launcher',
    icon: path.join(__dirname, '..', '..', 'assets', 'icon.png'),
    titleBarStyle: 'hidden',
    titleBarOverlay: look.overlay,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, '..', 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      // UI sounds (boot chime) play before the first click.
      autoplayPolicy: 'no-user-gesture-required',
    },
  });
  win.removeMenu();
  win.once('ready-to-show', () => win.show());
  win.on('close', (e) => {
    if (quitting || !activeIds().running.length) return;
    e.preventDefault();
    closeToTray();
  });
  // Windows is shutting down or signing out: nothing may stand in the way.
  win.on('query-session-end', () => (quitting = true));
  win.webContents.on('did-start-loading', () => (pageReady = false));
  win.webContents.on('did-finish-load', () => {
    // Interface size (zoom) belongs to the page, so it is set again whenever the page loads.
    appearance.applyToWindow(win, settings.get().appearance);
    pageReady = true;
    for (const note of earlyNotes.splice(0)) send('social:notify', note);
  });
  win.loadFile(path.join(__dirname, '..', 'renderer', 'index.html'));

  // Links open in the real browser, never inside the launcher.
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https:\/\//.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });
  win.webContents.on('will-navigate', (e) => e.preventDefault());
}

handle('settings:get', () => settings.get());
handle('settings:save', (_e, patch) => {
  const before = `${social.enabled()} ${social.url()}`;
  const card = settings.get().graphicsCard;
  const saved = settings.save(patch);
  if (`${social.enabled()} ${social.url()}` !== before) social.restart();
  discord.refresh();
  // Auto gives Windows its old choice back straight away; the others are set again when a game starts.
  if (saved.graphicsCard !== card) gpuPreference.changed(saved.graphicsCard).catch((err) => console.warn('[Stellar] Graphics card choice:', err?.message || err));
  if (patch && 'appearance' in patch) appearance.applyToWindow(win, saved.appearance);
  return saved;
});

// Settings > Appearance > Background > Your picture: pick a PNG or JPEG; a scaled copy is kept in the
// launcher folder (backgrounds.js). Returns the new settings, or null when the picker was cancelled.
handle('look:pickBackground', async () => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Pick a background picture',
    properties: ['openFile'],
    filters: [{ name: 'Pictures', extensions: ['png', 'jpg', 'jpeg'] }],
  });
  if (res.canceled || !res.filePaths[0]) return null;
  const name = backgrounds.importImage(res.filePaths[0]);
  return settings.save({ appearance: { backgroundImage: name, backgroundMode: 'image' } });
});
handle('look:background', () => backgrounds.dataUrl(settings.get().appearance.backgroundImage));
handle('look:clearBackground', () => {
  backgrounds.removeAll();
  return settings.save({ appearance: { backgroundImage: '', backgroundMode: 'scene' } });
});
handle('settings:system', () => ({
  totalMemMb: Math.floor(os.totalmem() / 1048576),
  // Settings hides the Discord status switch while no Discord application is set up.
  discordAvailable: discord.available(),
  devMode: devmode.devMode(),
}));
handle('settings:openRoot', () => shell.openPath(paths.root()));

handle('versions:list', () => versions.listVersions());
handle('versions:fabricGames', () => versions.getFabricGameVersions());

handle('instances:list', () => instances.list());
handle('instances:create', (_e, data) => instances.create(data));
// The window may rename an instance; everything else in instance.json belongs to the launcher.
handle('instances:update', (_e, id, patch) => instances.rename(id, patch?.name));
handle('instances:remove', (_e, id) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before deleting this instance');
  instances.remove(id);
});
handle('instances:openFolder', (_e, id) => shell.openPath(instances.dir(id)));

// A profile's own settings: the Settings button on a profile, like the Modrinth App's instance settings
// (profile-settings.js). Changes that touch the game's files wait until the game is closed.
const whenIdle = (id, what) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error(`Close the game before ${what}`);
};
handle('instances:saveSettings', (_e, id, patch) => instances.saveSettings(id, patch && typeof patch === 'object' ? patch : {}));
handle('instances:duplicate', (_e, id) => {
  whenIdle(id, 'copying this profile');
  return instances.duplicate(id);
});
// A picture for the profile's tile: cut square from the middle and kept small, inside instance.json.
handle('instances:pickIcon', async (_e, id) => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Pick a picture for this profile',
    properties: ['openFile'],
    filters: [{ name: 'Pictures', extensions: ['png', 'jpg', 'jpeg', 'webp'] }],
  });
  if (res.canceled || !res.filePaths[0]) return null;
  const img = nativeImage.createFromPath(res.filePaths[0]);
  if (img.isEmpty()) throw new Error("That picture couldn't be opened");
  const { width, height } = img.getSize();
  const side = Math.min(width, height);
  const square = img.crop({ x: Math.floor((width - side) / 2), y: Math.floor((height - side) / 2), width: side, height: side });
  return instances.setIcon(id, square.resize({ width: 128, height: 128, quality: 'best' }).toDataURL());
});
handle('instances:clearIcon', (_e, id) => instances.setIcon(id, null));
handle('instances:pickJava', async () => {
  const res = await dialog.showOpenDialog(win, {
    title: 'Pick the Java for this profile (java.exe or javaw.exe in a Java bin folder)',
    properties: ['openFile'],
    filters: process.platform === 'win32' ? [{ name: 'Java', extensions: ['exe'] }] : [],
  });
  return res.canceled ? null : res.filePaths[0] || null;
});
handle('instances:detectJava', () => profileSettings.detectJavas());
// Export profile (export.js): a .mrpack to send to friends. What it would hold, then the save dialog and the file.
handle('instances:exportInfo', (_e, id) => exporter.summary(id));
handle('instances:export', tracked(async (_e, id, parts) => {
  const instance = instances.get(id);
  const res = await dialog.showSaveDialog(win, {
    title: 'Export profile',
    defaultPath: path.join(app.getPath('downloads'), exporter.fileName(instance)),
    filters: [{ name: 'Modpack (.mrpack)', extensions: ['mrpack'] }],
  });
  if (res.canceled || !res.filePath) return null;
  let loaderVersion = null;
  if (instance.loader === 'fabric' && !instance.loaderVersion) loaderVersion = await versions.latestFabricLoader(instance.mcVersion);
  const out = await exporter.exportProfile(id, res.filePath, {
    parts: Array.isArray(parts) ? parts : undefined,
    loaderVersion,
    userAgent: USER_AGENT,
    onProgress: (p) => send('instances:exportProgress', { id, ...p }),
  });
  shell.showItemInFolder(out.file);
  return out;
}));
handle('instances:testJava', (_e, javaPath) => profileSettings.testJava(String(javaPath || '').trim().replace(/^"(.*)"$/, '$1')));
// Installation: another Minecraft version, Vanilla or Fabric, and the Fabric Loader (not the Stellar profile,
// which switches with the version picker next to Play).
handle('instances:setVersion', async (_e, id, mcVersion, loader, loaderVersion) => {
  whenIdle(id, 'changing the Minecraft version');
  if (instances.get(id).stellar) throw new Error('Switch Stellar Client with the Minecraft version picker next to Play');
  const mc = String(mcVersion || '').trim();
  if (!paths.isVersionName(mc)) throw new Error('Pick a Minecraft version');
  const fabric = loader === 'fabric';
  let lv = null;
  if (fabric) {
    lv = String(loaderVersion || '').trim();
    if (lv && !paths.isVersionName(lv)) throw new Error('Pick a Fabric Loader version');
    if (!lv) lv = await versions.latestFabricLoader(mc);
  }
  return instances.setVersion(id, mc, lv, { loader: fabric ? 'fabric' : 'vanilla' });
});
handle('versions:fabricLoaders', async (_e, mcVersion) =>
  (await versions.fabricLoaders(String(mcVersion || ''))).map((e) => ({ version: e.loader.version, stable: e.loader.stable }))
);

// Import instance (import.js): other launchers' instances, found in their usual folders or a folder/zip the
// player picks. Only copies; the other launcher's files are never changed.
handle('import:detect', () => {
  importer.forget();
  return importer.remember(importer.detect());
});
handle('import:pickFolder', async () => {
  const res = await dialog.showOpenDialog(win, { title: 'Pick an instance folder (or a launcher\'s instances folder)', properties: ['openDirectory'] });
  if (res.canceled || !res.filePaths[0]) return null;
  return importer.remember(importer.readFolder(res.filePaths[0]));
});
handle('import:pickZip', async () => {
  const res = await dialog.showOpenDialog(win, { title: 'Pick a profile file (.mrpack) or a zipped instance', properties: ['openFile'], filters: [{ name: 'Profile or modpack (.mrpack, .zip)', extensions: ['mrpack', 'zip'] }] });
  if (res.canceled || !res.filePaths[0]) return null;
  const { items, cleanup } = importer.openZip(res.filePaths[0]);
  return importer.remember(items, cleanup);
});
handle('import:run', tracked((_e, key, options) =>
  importer.importByKey(key, {
    name: typeof options?.name === 'string' ? options.name : undefined,
    mcVersion: typeof options?.mcVersion === 'string' ? options.mcVersion : undefined,
    onProgress: (p) => send('import:progress', { key, ...p }),
  })
));
handle('import:done', () => importer.forget());

handle('auth:status', () => auth.status());
// Minecraft's default Steve skin, read from a downloaded game jar, for players without a skin of their own.
// Small JSON files from the repo's data folder (badges, links): downloaded from GitHub,
// or read from the repo when offline or running from source.
const dataCache = {};
async function repoData(name) {
  if (dataCache[name]) return dataCache[name];
  try {
    const res = await fetch(`https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/data/${name}`, {
      signal: AbortSignal.timeout(6000),
    });
    if (res.ok) return (dataCache[name] = await res.json());
  } catch {
    // offline: try the local copy
  }
  try {
    return JSON.parse(require('fs').readFileSync(path.join(__dirname, '..', '..', '..', 'data', name), 'utf8'));
  } catch {
    return null;
  }
}
// Stellar ranks and badges (data/badges.json).
handle('badges:get', () => repoData('badges.json'));
// Community links (data/links.json): only a real Discord invite gets through. With none there, the invite the
// Discord bot made and handed to Stellar Social (its /health) is used.
handle('links:get', async () => {
  const community = require('./community');
  const links = (await repoData('links.json')) || {};
  const discord = typeof links.discord === 'string' ? links.discord.trim() : '';
  if (community.isInvite(discord)) return { discord };
  const live = social.enabled() ? await community.health(social.url()) : null;
  return { discord: live?.discord || '' };
});
// Home's "● 42 playing Stellar": the Social server's public count. null while it's offline or Social is off.
handle('community:get', async () => {
  if (!social.enabled()) return null;
  const live = await require('./community').health(social.url());
  return live && { online: live.online, playing: live.playing, discord: live.discord };
});

// The Home page's "What's new" cards (data/news.json). null: the launcher keeps its built-in list.
const NEWS_ACTIONS = new Set(['news-store', 'news-capes', 'news-shaders', 'news-practice']);
const NEWS_ICONS = new Set(['browse', 'swords', 'settings', 'shop', 'wardrobe', 'friends', 'download', 'sparkle']);
handle('news:get', async () => {
  const data = await repoData('news.json');
  const list = Array.isArray(data) ? data : Array.isArray(data?.items) ? data.items : null;
  if (!list) return null;
  const text = (v, max) => (typeof v === 'string' ? v.trim().slice(0, max) : '');
  const items = [];
  for (const n of list.slice(0, 8)) {
    if (!n || typeof n !== 'object') continue;
    const item = { tag: text(n.tag, 24), title: text(n.title, 80), text: text(n.text, 240) };
    if (!item.title) continue;
    // Pictures: one bundled with the launcher (a plain relative path) or any https image.
    const art = text(n.art, 300);
    if (/^(?!.*\.\.)[\w-]+(\/[\w-]+)*\.(png|jpe?g|webp|gif)$/i.test(art) || /^https:\/\/[^\s"'<>]+$/.test(art)) item.art = art;
    if (NEWS_ICONS.has(n.icon)) item.icon = n.icon;
    // Clicking: a launcher page, or a web page opened in the browser.
    if (NEWS_ACTIONS.has(n.action)) item.action = n.action;
    else if (/^https:\/\/[^\s"'<>]+$/.test(text(n.url, 300))) item.url = text(n.url, 300);
    if (item.action || item.url) item.cta = text(n.cta, 32);
    items.push(item);
  }
  return items.length ? items : null;
});

// Browse > PvP Styles (pvpstyles.js): GitHub's styles.json or the bundled copy, whichever is newer, checked.
handle('pvp:styles', () => pvpStyles.get());
// Their icons as the real items, read from the player's installed client jar (pvp-item-icons.js); {} until one is installed.
handle('pvp:itemIcons', () =>
  require('./pvp-item-icons').load({ versionsDir: paths.versions(), cacheDir: path.join(paths.root(), 'cache', 'pvp-icons'), nativeImage })
);

// The skin and cape of a Minecraft name, from Mojang's public profile lookup: for the offline name in developer
// mode, which has no signed-in account to read them from. null when the name has no Java account.
const skinLookups = new Map();
handle('skin:lookup', (_e, name) => {
  if (typeof name !== 'string' || !/^\w{3,16}$/.test(name)) return null;
  const key = name.toLowerCase();
  if (!skinLookups.has(key)) {
    const lookup = (async () => {
      const get = async (url) => {
        const res = await fetch(url, { signal: AbortSignal.timeout(6000) });
        return res.ok ? res.json() : null;
      };
      const id = (await get(`https://api.mojang.com/users/profiles/minecraft/${name}`))?.id;
      if (!/^[0-9a-f]{32}$/i.test(id || '')) return null;
      const profile = await get(`https://sessionserver.mojang.com/session/minecraft/profile/${id}`);
      const raw = (profile?.properties || []).find((p) => p.name === 'textures')?.value;
      if (!raw) return null;
      const textures = JSON.parse(Buffer.from(raw, 'base64').toString('utf8')).textures || {};
      const secure = (url) => (typeof url === 'string' && /^https?:\/\/textures\.minecraft\.net\//.test(url) ? url.replace(/^http:/, 'https:') : null);
      return { skin: secure(textures.SKIN?.url), slim: textures.SKIN?.metadata?.model === 'slim', cape: secure(textures.CAPE?.url) };
    })().catch(() => {
      skinLookups.delete(key); // offline or Mojang busy: try again next time
      return null;
    });
    skinLookups.set(key, lookup);
  }
  return skinLookups.get(key);
});

handle('skin:default', () => {
  const fs = require('fs');
  const AdmZip = require('adm-zip');
  let dirs = [];
  try {
    dirs = fs.readdirSync(paths.versions());
  } catch {
    return null;
  }
  for (const id of dirs.sort().reverse()) {
    const jar = path.join(paths.versions(), id, `${id}.jar`);
    if (!fs.existsSync(jar)) continue;
    try {
      const entry = new AdmZip(jar).getEntry('assets/minecraft/textures/entity/player/wide/steve.png');
      if (entry) return `data:image/png;base64,${entry.getData().toString('base64')}`;
    } catch {
      // unreadable jar: try the next version
    }
  }
  return null;
});
// Social signs in as the active account, so it reconnects whenever that changes.
const withSocialRestart = (fn) => async (...args) => {
  const result = await fn(...args);
  social.restart();
  return result;
};
handle('auth:login', withSocialRestart(() => auth.login(win)));
handle('auth:logout', withSocialRestart((_e, id) => auth.logout(id)));
handle('auth:switch', withSocialRestart((_e, id) => auth.switchAccount(id)));

const SOCIAL_TYPES = new Set([
  'friend_add', 'friend_accept', 'friend_decline', 'friend_cancel', 'friend_remove', 'dm',
  'party_create', 'party_invite', 'party_accept', 'party_decline', 'party_leave', 'party_kick',
  'party_promote', 'party_chat',
  // the Stellar Store and Wardrobe
  'shop_buy', 'wallet_get', 'cosmetics_set',
  // Link Discord: a one-time code for /link in the Stellar Discord, and whether it's linked
  'discord_code', 'discord_get',
]);
handle('updater:status', () => updater.status());
handle('updater:check', () => updater.check({ asked: true }));
handle('updater:install', () => updater.install());
handle('app:version', () => require('../../package.json').version);

handle('social:get', () => social.snapshot());
handle('social:send', (_e, type, fields) => {
  if (!SOCIAL_TYPES.has(type)) throw new Error('Unknown Social request');
  return social.send(type, fields && typeof fields === 'object' ? fields : {});
});

handle('stellar:instance', () => stellar.getOrCreate());
// The Minecraft version picker next to Launch: every version Stellar is made for, and switching between them.
handle('stellar:versions', () => stellar.versionsInfo());
handle('stellar:setVersion', (_e, version) => {
  const id = stellar.getOrCreate().id;
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before switching Minecraft version');
  return stellar.setVersion(id, String(version || ''), (p) => send('game:progress', { id, ...p }));
});
// "Add Stellar" for your own instances and modpacks (stellar-addon.js).
handle('stellar:supported', () => stellarAddon.supported().mcVersion);
handle('stellar:addon', (_e, id) => stellarAddon.info(id));
handle('stellar:setAddon', (_e, id, on) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before changing this');
  stellarAddon.setEnabled(id, Boolean(on));
  return stellarAddon.info(id);
});
// "Join servers on other versions": ViaFabricPlus, off unless switched on (viafabricplus.js).
handle('stellar:via', (_e, id) => viafabricplus.info(id));
handle('stellar:setVia', (_e, id, on) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before changing this');
  return viafabricplus.setWanted(id, Boolean(on));
});

// The Wardrobe: what you wear, in the game's file and on the Social server.
handle('wardrobe:get', () => wardrobe.get());
handle('wardrobe:set', (_e, equipped) => {
  const outfit = wardrobe.set(equipped);
  // A custom sky is only on your own screen, so it isn't shared.
  const { sky, ...shared } = outfit;
  social.send('cosmetics_set', { equipped: shared });
  return outfit;
});

handle('modrinth:search', (_e, opts) => modrinth.search(opts));
handle('mods:list', (_e, id) => modrinth.listMods(id));
handle('mods:install', tracked((_e, id, projectId) => modrinth.installMod(id, projectId)));
handle('packs:install', tracked((_e, id, projectId, kind) => modrinth.installPack(id, projectId, kind)));
handle('mods:remove', (_e, id, projectId) => modrinth.removeMod(id, projectId));
handle('mods:setEnabled', (_e, id, filename, enabled) => {
  modrinth.setModEnabled(id, filename, enabled);
  viafabricplus.followModSwitch(id, filename, enabled);
});
// The Optimizations tab: performance mods for the instance's Minecraft version (optimizations.js).
handle('optimizations:info', (_e, id) => optimizations.info(id));
const notWhilePlaying = (id) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before changing mods');
};
handle('optimizations:set', tracked((_e, id, slug, on) => {
  notWhilePlaying(id);
  return optimizations.set(id, String(slug || ''), Boolean(on));
}));
// "Keep version": the daily update of the performance mods leaves this one alone.
handle('optimizations:pin', (_e, id, slug, pinned) => optimizations.setPinned(id, String(slug || ''), Boolean(pinned)));
handle('optimizations:recommended', tracked((_e, id) => {
  notWhilePlaying(id);
  return optimizations.applyRecommended(id, (p) => send('optimizations:progress', { id, ...p }));
}));
handle('mods:checkUpdates', (_e, id) => modrinth.checkUpdates(id));
handle('mods:applyUpdates', tracked((_e, id, updates) =>
  modrinth.applyUpdates(id, updates, (p) => send('mods:progress', { id, ...p }))
));
handle('diagnostics:fix', tracked((_e, id, action) => diagnostics.applyFix(id, action, { installMod: modrinth.installMod })));
handle('diagnostics:openReport', (_e, id, file) => {
  // Only open crash reports inside this instance.
  const root = require('path').resolve(instances.dir(id));
  const target = require('path').resolve(String(file));
  if (target.startsWith(root + require('path').sep)) return shell.openPath(target);
  return 'Not an instance file';
});
// "Get share link": uploads game output (already redacted by the window) to mclo.gs, copies the link and returns it.
handle('diagnostics:shareLog', async (_e, text) => {
  const content = String(text || '');
  if (!content.trim()) throw new Error('There is no game output to share yet');
  if (content.length > 10 * 1024 * 1024) throw new Error('The log is too big to upload');
  let res;
  try {
    res = await fetch('https://api.mclo.gs/1/log', {
      method: 'POST',
      headers: { 'content-type': 'application/x-www-form-urlencoded' },
      body: new URLSearchParams({ content }).toString(),
      signal: AbortSignal.timeout(20000),
    });
  } catch {
    throw new Error("Couldn't reach mclo.gs. Check your internet connection and try again.");
  }
  const json = await res.json().catch(() => null);
  if (!res.ok || !json?.success || !/^https:\/\/mclo\.gs\/\w+$/.test(json.url || '')) {
    throw new Error(`mclo.gs couldn't take the log${json?.error ? `: ${json.error}` : ` (${res.status})`}`);
  }
  clipboard.writeText(json.url);
  return json.url;
});
// The mod check (modcheck.js): mods that won't load together, and fixes from Modrinth. Fixes are taken from
// the main process's own last check (the window only says which one), and count as busy for the auto-updater.
handle('modcheck:run', (_e, id) => modcheck.run(id));
handle('modcheck:fix', tracked((_e, id, which) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before changing its mods');
  return modcheck.applyFixes(id, String(which || ''), (p) => send('modcheck:progress', { id, ...p }));
}));
handle('modpack:install', tracked((_e, projectId) =>
  modrinth.installModpack(projectId, (p) => send('modpack:progress', { projectId, ...p }))
));

/** What the window, Discord and the updater hear about a game, whether it was launched now or found running. */
const gameEvents = (id) => ({
  onProgress: (p) => send('game:progress', { id, ...p }),
  onLog: (line) => {
    send('game:log', { id, line });
    discord.gameLog(id, line);
  },
  onState: (state, message, diagnosis, session) => {
    send('game:state', { id, state, message, diagnosis });
    if (state === 'running') {
      // A game that was already running when the launcher opened: the player just asked for the window.
      if (!session?.adopted) hideForGame();
      updater.gameStarted();
      discord.gameStarted(id, session || {});
    } else if (state === 'stopped' || state === 'error') {
      discord.gameStopped(id);
      // A good moment to update: look for a new launcher as soon as the game closes.
      updater.check();
    }
    if ((state === 'stopped' || state === 'error' || state === 'repaired') && activeIds().running.length === 0) showFromGame();
  },
});

handle('game:launch', async (_e, id, options) => {
  // Join: a friend's server from the Friends list, launched straight into it.
  const join = typeof options?.join === 'string' ? options.join.trim() : '';
  if (join && !settings.isServerAddress(join)) throw new Error("That server address can't be joined from the launcher");
  // { blocked, modcheck } when the mod check stopped the launch (the window shows "Can't start yet")
  return launchInstance(id, gameEvents(id), {
    practice: Boolean(options && options.practice),
    repair: Boolean(options && options.repair),
    skipModCheck: Boolean(options && options.skipModCheck),
    join,
  });
});
handle('game:kill', (_e, id) => killInstance(id));
handle('game:active', () => activeIds());

app.whenReady().then(() => {
  if (!primary) return;
  createWindow();
  const adopted = adoptRunning(gameEvents);
  social.start((snap) => {
    send('social:update', snap);
    discord.socialChanged(snap);
  }, notify);
  discord.start();
  // After the look for running games: an update must not start next to one.
  adopted.finally(() => updater.start((status) => send('updater:status', status), {
    isBusy: () => {
      const a = activeIds();
      return a.running.length > 0 || a.installing.length > 0 || tasks > 0 || auth.signInOpen();
    },
    quit: quitNow,
  }));
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('before-quit', (e) => {
  if (!quitting && activeIds().running.length) {
    e.preventDefault();
    askToQuit();
    return;
  }
  quitting = true;
  if (activeIds().running.length) updater.skipInstallOnQuit();
  discord.stop();
  importer.forget(); // a picked zip's temp folder
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
