// Developer mode: running from source (npm start), from the renamed dev exe in .dev-app (npm run app),
// or with STELLAR_DEV=1. Uses local mod builds, skips auto-update and honours the test hooks
// (STELLAR_MOD_JAR, STELLAR_SOCIAL_URL, STELLAR_MSA_CLIENT_ID, STELLAR_DISCORD_CLIENT_ID).
//
// The developer switch is narrower: on an installed launcher it only lets this PC play offline
// (no Microsoft sign-in), and everything else, auto-update included, works as normal. Turn it on by
// creating an empty file named "developer" in the launcher's data folder (%APPDATA%\Stellar Launcher)
// or by starting the launcher with STELLAR_DEVELOPER=1. Players never see it otherwise.
//
// The switch alone is enough: no Microsoft sign-in is needed first (0.10.0 asked for an earlier sign-in,
// which locked out developers who only ever play offline).
const fs = require('fs');
const path = require('path');
const { app } = require('electron');

function devMode() {
  if (!app.isPackaged || process.env.STELLAR_DEV === '1') return true;
  return path.basename(path.dirname(process.execPath)) === '.dev-app';
}

function developerSwitch() {
  if (process.env.STELLAR_DEVELOPER === '1') return true;
  try {
    return fs.existsSync(path.join(app.getPath('userData'), 'developer'));
  } catch {
    return false;
  }
}

/** May this PC play without a Microsoft account (under the username from Settings)? */
function offlinePlay() {
  if (!app.isPackaged) return true;
  return devMode() || developerSwitch();
}

/** A test hook from the environment: only read in developer mode, ignored on players' installs. */
function devEnv(name) {
  return devMode() ? String(process.env[name] || '').trim() : '';
}

/**
 * JVM arguments for a Stellar game started by this launcher: -Dstellar.dev=true from a launcher in developer
 * mode, which makes the mod treat every cosmetic as owned in that game. Only local: Stellar Social decides
 * what other players see from its own records, never from anything the game claims.
 */
function gameArgs(withStellar, dev) {
  if (dev === undefined) {
    try {
      dev = devMode();
    } catch {
      dev = false; // no Electron
    }
  }
  return withStellar && dev === true ? ['-Dstellar.dev=true'] : [];
}

module.exports = { devMode, developerSwitch, offlinePlay, devEnv, gameArgs };
