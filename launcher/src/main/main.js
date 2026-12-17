// Electron entry point: creates the window and connects the UI to the launcher back end.
const { app, BrowserWindow, ipcMain, shell, Tray, Menu, nativeImage, clipboard } = require('electron');
const os = require('os');
const path = require('path');
const paths = require('./paths');
const settings = require('./settings');
const instances = require('./instances');
const versions = require('./versions');
const { launchInstance, killInstance, activeIds } = require('./launch');
const modrinth = require('./modrinth');
const stellar = require('./stellar');
const auth = require('./auth');
const diagnostics = require('./diagnostics');
const social = require('./social');
const wardrobe = require('./wardrobe');
const updater = require('./updater');
const discord = require('./discord');
const pvpStyles = require('./pvpstyles');

// Show as Stellar Launcher to Windows (taskbar grouping, notifications), not as Electron.
app.setName('Stellar Launcher');
if (process.platform === 'win32') app.setAppUserModelId('net.stellarclient.launcher');

let win = null;
let tray = null;

/** While a game runs: what the "When the game starts" setting asks the launcher window to do. */
function hideForGame() {
  const mode = settings.get().afterLaunch;
  if (!win || win.isDestroyed() || mode === 'keep') return;
  if (mode === 'minimize') {
    win.minimize();
    return;
  }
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

function createWindow() {
  win = new BrowserWindow({
    width: 1280,
    height: 780,
    minWidth: 960,
    minHeight: 600,
    backgroundColor: '#0A0C0F',
    title: 'Stellar Launcher',
    icon: path.join(__dirname, '..', '..', 'assets', 'icon.png'),
    titleBarStyle: 'hidden',
    titleBarOverlay: { color: '#0B0D10', symbolColor: '#E6E8EB', height: 52 },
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
  win.webContents.on('did-start-loading', () => (pageReady = false));
  win.webContents.on('did-finish-load', () => {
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

ipcMain.handle('settings:get', () => settings.get());
ipcMain.handle('settings:save', (_e, patch) => {
  const before = social.url();
  const saved = settings.save(patch);
  if (social.url() !== before) social.restart();
  discord.refresh();
  return saved;
});
ipcMain.handle('settings:system', () => ({ totalMemMb: Math.floor(os.totalmem() / 1048576) }));
ipcMain.handle('settings:openRoot', () => shell.openPath(paths.root()));

ipcMain.handle('versions:list', () => versions.listVersions());
ipcMain.handle('versions:fabricGames', () => versions.getFabricGameVersions());

ipcMain.handle('instances:list', () => instances.list());
ipcMain.handle('instances:create', (_e, data) => instances.create(data));
ipcMain.handle('instances:update', (_e, id, patch) => instances.update(id, patch));
ipcMain.handle('instances:remove', (_e, id) => {
  const { running, installing } = activeIds();
  if (running.includes(id) || installing.includes(id)) throw new Error('Close the game before deleting this instance');
  instances.remove(id);
});
ipcMain.handle('instances:openFolder', (_e, id) => shell.openPath(instances.dir(id)));

ipcMain.handle('auth:status', () => auth.status());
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
ipcMain.handle('badges:get', () => repoData('badges.json'));
// Community links (data/links.json): only a real Discord invite gets through.
ipcMain.handle('links:get', async () => {
  const links = (await repoData('links.json')) || {};
  const discord = typeof links.discord === 'string' ? links.discord.trim() : '';
  return { discord: /^https:\/\/(discord\.gg|discord\.com\/invite)\/[A-Za-z0-9-]{2,32}$/.test(discord) ? discord : '' };
});

// The Home page's "What's new" cards (data/news.json). null: the launcher keeps its built-in list.
const NEWS_ACTIONS = new Set(['news-store', 'news-capes', 'news-shaders', 'news-practice']);
const NEWS_ICONS = new Set(['browse', 'swords', 'settings', 'shop', 'wardrobe', 'friends', 'download', 'sparkle']);
ipcMain.handle('news:get', async () => {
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
ipcMain.handle('pvp:styles', () => pvpStyles.get());

ipcMain.handle('skin:default', () => {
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
ipcMain.handle('auth:login', withSocialRestart(() => auth.login(win)));
ipcMain.handle('auth:logout', withSocialRestart((_e, id) => auth.logout(id)));
ipcMain.handle('auth:switch', withSocialRestart((_e, id) => auth.switchAccount(id)));

const SOCIAL_TYPES = new Set([
  'friend_add', 'friend_accept', 'friend_decline', 'friend_cancel', 'friend_remove', 'dm',
  'party_create', 'party_invite', 'party_accept', 'party_decline', 'party_leave', 'party_kick',
  'party_promote', 'party_chat',
  // the Stellar Store and Wardrobe
  'shop_buy', 'wallet_get', 'cosmetics_set',
]);
ipcMain.handle('updater:status', () => updater.status());
ipcMain.handle('updater:check', () => updater.check());
ipcMain.handle('updater:install', () => updater.install());
ipcMain.handle('app:version', () => require('../../package.json').version);

ipcMain.handle('social:get', () => social.snapshot());
ipcMain.handle('social:send', (_e, type, fields) => {
  if (!SOCIAL_TYPES.has(type)) throw new Error('Unknown Social request');
  return social.send(type, fields && typeof fields === 'object' ? fields : {});
});

ipcMain.handle('stellar:instance', () => stellar.getOrCreate());

// The Wardrobe: what you wear, in the game's file and on the Social server.
ipcMain.handle('wardrobe:get', () => wardrobe.get());
ipcMain.handle('wardrobe:set', (_e, equipped) => {
  const outfit = wardrobe.set(equipped);
  social.send('cosmetics_set', { equipped: outfit });
  return outfit;
});

ipcMain.handle('modrinth:search', (_e, opts) => modrinth.search(opts));
ipcMain.handle('mods:list', (_e, id) => modrinth.listMods(id));
ipcMain.handle('mods:install', (_e, id, projectId) => modrinth.installMod(id, projectId));
ipcMain.handle('packs:install', (_e, id, projectId, kind) => modrinth.installPack(id, projectId, kind));
ipcMain.handle('mods:remove', (_e, id, projectId) => modrinth.removeMod(id, projectId));
ipcMain.handle('mods:setEnabled', (_e, id, filename, enabled) => modrinth.setModEnabled(id, filename, enabled));
ipcMain.handle('mods:checkUpdates', (_e, id) => modrinth.checkUpdates(id));
ipcMain.handle('mods:applyUpdates', (_e, id, updates) =>
  modrinth.applyUpdates(id, updates, (p) => send('mods:progress', { id, ...p }))
);
ipcMain.handle('diagnostics:fix', (_e, id, action) => diagnostics.applyFix(id, action, { installMod: modrinth.installMod }));
ipcMain.handle('diagnostics:openReport', (_e, id, file) => {
  // Only open crash reports inside this instance.
  const root = require('path').resolve(instances.dir(id));
  const target = require('path').resolve(String(file));
  if (target.startsWith(root + require('path').sep)) return shell.openPath(target);
  return 'Not an instance file';
});
// "Get share link": uploads game output (already redacted by the window) to mclo.gs, copies the link and returns it.
ipcMain.handle('diagnostics:shareLog', async (_e, text) => {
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
ipcMain.handle('modpack:install', (_e, projectId) =>
  modrinth.installModpack(projectId, (p) => send('modpack:progress', { projectId, ...p }))
);

ipcMain.handle('game:launch', async (_e, id, options) => {
  // Join: a friend's server from the Friends list, launched straight into it.
  const join = typeof options?.join === 'string' ? options.join.trim() : '';
  if (join && !settings.isServerAddress(join)) throw new Error("That server address can't be joined from the launcher");
  await launchInstance(id, {
    onProgress: (p) => send('game:progress', { id, ...p }),
    onLog: (line) => {
      send('game:log', { id, line });
      discord.gameLog(id, line);
    },
    onState: (state, message, diagnosis, session) => {
      send('game:state', { id, state, message, diagnosis });
      if (state === 'running') {
        hideForGame();
        discord.gameStarted(id, session || {});
      } else if (state === 'stopped' || state === 'error') discord.gameStopped(id);
      if ((state === 'stopped' || state === 'error' || state === 'repaired') && activeIds().running.length === 0) showFromGame();
    },
  }, { practice: Boolean(options && options.practice), repair: Boolean(options && options.repair), join });
});
ipcMain.handle('game:kill', (_e, id) => killInstance(id));
ipcMain.handle('game:active', () => activeIds());

app.whenReady().then(() => {
  createWindow();
  social.start((snap) => {
    send('social:update', snap);
    discord.socialChanged(snap);
  }, notify);
  discord.start();
  updater.start((status) => send('updater:status', status), {
    isBusy: () => {
      const a = activeIds();
      return a.running.length > 0 || a.installing.length > 0;
    },
  });
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('before-quit', () => discord.stop());

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
