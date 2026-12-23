// Automatic launcher updates from GitHub Releases (installed builds only).
// An update downloads in the background, then installs silently and restarts the launcher by itself.
// It never interrupts a game: while Minecraft is running, an instance is installing, a mod, modpack or
// pack is being installed or a Microsoft sign-in is open, it waits and restarts as soon as that's finished.
// Nothing is downloaded while a game runs either: a download at full speed is lag on a server.
const { app } = require('electron');
const { isNetworkError, isBusyError } = require('./friendly');

/** What the About section says when a check fails. The updater's own message only goes to the log. */
function updateError(err) {
  console.warn('[Stellar] Update check failed:', String(err?.message || err).split('\n')[0]);
  if (isNetworkError(err)) return "Couldn't check for updates. Check your internet connection and try again.";
  if (isBusyError(err)) return 'The update server is busy, try again in a minute.';
  return "Couldn't check for updates right now. Try again later.";
}

// Every 10 minutes while the launcher is open (and when it opens, and when a game closes), so a new
// version reaches players soon after it's released.
const CHECK_EVERY_MS = 10 * 60 * 1000;
const BUSY_POLL_MS = 5000;
// Long enough for the "Updating…" pill to be read before the window closes.
const RESTART_DELAY_MS = 2500;

let state = { status: 'idle', version: null, percent: 0, error: null };
let notify = () => {};
let updater = null;
let isBusy = () => false;
let waitTimer = null;
let restarting = false;
// The version Windows wouldn't let install this session: tried again the next time the launcher opens.
let blockedVersion = null;
// Cancels the download that is running, or null.
let download = null;
let quit = () => app.quit();

function set(patch) {
  state = { ...state, ...patch };
  notify(state);
}

/**
 * @param onChange called with the status on every change
 * @param opts.isBusy returns true while a game is running, something is installing or a sign-in is open
 * @param opts.quit closes the launcher without asking anything, once the installer has started
 * @param opts.updater stands in for electron-updater (tests)
 */
function start(onChange, opts = {}) {
  notify = onChange;
  if (opts.isBusy) isBusy = opts.isBusy;
  if (opts.quit) quit = opts.quit;
  if (!opts.updater && require('./devmode').devMode()) {
    set({ status: 'dev' });
    return;
  }
  updater = opts.updater || require('electron-updater').autoUpdater;
  // Found updates are downloaded by fetchUpdate, which waits for a running game.
  updater.autoDownload = false;
  updater.autoInstallOnAppQuit = true;
  updater.on('checking-for-update', () => {
    if (!restarting && !['ready', 'waiting', 'blocked'].includes(state.status)) set({ status: 'checking', error: null });
  });
  updater.on('update-available', (info) => {
    if (info.version !== blockedVersion) fetchUpdate(info.version);
  });
  updater.on('update-not-available', () => {
    if (state.status !== 'blocked') set({ status: 'current' });
  });
  updater.on('download-progress', (p) => {
    // Progress that still arrives after a game stopped the download says nothing any more.
    if (state.status !== 'blocked' && download) set({ status: 'downloading', percent: Math.round(p.percent) });
  });
  updater.on('update-downloaded', (info) => {
    if (info.version === blockedVersion) {
      set({ status: 'blocked', version: info.version });
      return;
    }
    set({ status: 'ready', version: info.version, percent: 100 });
    restartWhenFree();
  });
  updater.on('error', (err) => {
    if (!restarting && state.status !== 'blocked') set({ status: 'error', error: updateError(err) });
  });
  check();
  setInterval(() => check(), CHECK_EVERY_MS).unref?.();
}

/** Downloads the update that was found, or remembers it for when the game closes (check() finds it again then). */
function fetchUpdate(version) {
  if (download) return;
  if (['ready', 'waiting'].includes(state.status) && state.version === version) return;
  if (busy()) {
    set({ status: 'held', version, percent: 0 });
    return;
  }
  const { CancellationToken } = require('electron-updater');
  const token = new CancellationToken();
  download = token;
  set({ status: 'downloading', version, percent: 0 });
  // A failure reaches the player through the 'error' event; being cancelled is no failure.
  Promise.resolve(updater.downloadUpdate(token))
    .catch(() => {})
    .finally(() => {
      if (download === token) download = null;
    });
}

/** A game has started: a download in progress stops, and starts again when the game closes. */
function gameStarted() {
  if (!download || state.status === 'ready') return;
  const token = download;
  download = null;
  token.cancel();
  set({ status: 'held', percent: 0 });
}

/** Installs the downloaded update and restarts, now or as soon as no game is running or installing. */
function restartWhenFree() {
  if (restarting || waitTimer) return;
  if (busy()) {
    set({ status: 'waiting' });
    waitTimer = setInterval(() => {
      if (busy()) return;
      clearInterval(waitTimer);
      waitTimer = null;
      restartNow();
    }, BUSY_POLL_MS);
    waitTimer.unref?.();
    return;
  }
  restartNow();
}

function busy() {
  try {
    return Boolean(isBusy());
  } catch {
    return false;
  }
}

function restartNow() {
  if (restarting || !updater) return;
  restarting = true;
  set({ status: 'restarting' });
  // Silent install (no installer window), then start the new launcher. The launcher only closes once
  // Windows has actually started the installer (see update-install.js).
  setTimeout(() => {
    // A game was started in these last seconds: after that one then.
    if (busy()) {
      restarting = false;
      restartWhenFree();
      return;
    }
    const file = updater.installerPath;
    if (!file) {
      restarting = false;
      set({ status: 'error', error: "Couldn't install the update. Try again later." });
      return;
    }
    // This launcher starts the installer itself, so electron-updater mustn't start it again on quit.
    updater.autoInstallOnAppQuit = false;
    require('./update-install')
      .startInstaller(file)
      .then(() => quit())
      .catch((err) => {
        restarting = false;
        blockedVersion = state.version;
        const blocked = require('./update-install').isBlocked(err);
        console.warn('[Stellar] Update installer did not start:', err?.code || '', String(err?.message || err).split('\n')[0]);
        // Stay open on this version. The next check (every 10 minutes, or the next time the launcher opens)
        // tries again: Windows often allows a new release once it has seen more people install it.
        set({ status: 'blocked', blocked, error: null });
      });
  }, RESTART_DELAY_MS);
}

/** Looks for an update, not while a game runs or something installs, unless asked to (the button in Settings). */
function check({ asked = false } = {}) {
  if (!updater || restarting || (busy() && !asked)) return state;
  updater.checkForUpdates().catch(() => {});
  return state;
}

/** "Restart now" from the update pill: install straight away unless a game is running. */
function install() {
  if (!updater || (state.status !== 'ready' && state.status !== 'waiting')) return;
  if (busy()) return;
  if (waitTimer) {
    clearInterval(waitTimer);
    waitTimer = null;
  }
  restartNow();
}

/** The launcher closes while a game keeps running: the update isn't installed next to it, but the next time. */
function skipInstallOnQuit() {
  if (updater) updater.autoInstallOnAppQuit = false;
}

module.exports = { start, check, install, gameStarted, skipInstallOnQuit, status: () => state };
