// Automatic launcher updates from GitHub Releases (installed builds only).
// The update downloads in the background; the user restarts when they're ready.
const { app } = require('electron');

let state = { status: 'idle', version: null, percent: 0, error: null };
let notify = () => {};
let updater = null;

function set(patch) {
  state = { ...state, ...patch };
  notify(state);
}

function start(onChange) {
  notify = onChange;
  if (require('./devmode').devMode()) {
    set({ status: 'dev' });
    return;
  }
  ({ autoUpdater: updater } = require('electron-updater'));
  updater.autoDownload = true;
  updater.autoInstallOnAppQuit = true;
  updater.on('checking-for-update', () => set({ status: 'checking', error: null }));
  updater.on('update-available', (info) => set({ status: 'downloading', version: info.version, percent: 0 }));
  updater.on('update-not-available', () => set({ status: 'current' }));
  updater.on('download-progress', (p) => set({ status: 'downloading', percent: Math.round(p.percent) }));
  updater.on('update-downloaded', (info) => set({ status: 'ready', version: info.version, percent: 100 }));
  updater.on('error', (err) => set({ status: 'error', error: String(err?.message || err).split('\n')[0] }));
  check();
  setInterval(check, 4 * 60 * 60 * 1000);
}

function check() {
  if (!updater) return state;
  updater.checkForUpdates().catch(() => {});
  return state;
}

/** Restarts into the downloaded update. */
function install() {
  if (updater && state.status === 'ready') updater.quitAndInstall(false, true);
}

module.exports = { start, check, install, status: () => state };
