// Developer mode: running from source (npm start), from the renamed dev exe in .dev-app (npm run app),
// or with STELLAR_DEV=1. Uses local mod builds, skips auto-update and honours the test hooks
// (STELLAR_MOD_JAR, STELLAR_SOCIAL_URL, STELLAR_MSA_CLIENT_ID, STELLAR_DISCORD_CLIENT_ID).
//
// The developer switch is narrower: on an installed launcher it only lets this PC play offline
// (no Microsoft sign-in), and everything else, auto-update included, works as normal. Turn it on by
// creating an empty file named "developer" in the launcher's data folder (%APPDATA%\Stellar Launcher)
// or by starting the launcher with STELLAR_DEVELOPER=1. Players never see it otherwise.
//
// On an installed (packaged) launcher, offline play through the switch, STELLAR_DEV=1 or .dev-app only
// works on a PC where a Microsoft account that owns Minecraft has signed in before (settings.msaVerified).
// Running from source (npm start) can always play offline.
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

/** Has a Microsoft account that owns Minecraft ever signed in on this PC? */
function verifiedBefore() {
  try {
    if (require('./settings').get().msaVerified === true) return true;
    // Signed in before this flag existed: an account is still stored.
    return require('./auth').hasAccount();
  } catch {
    return false;
  }
}

/** May this PC play without a Microsoft account (under the username from Settings)? */
function offlinePlay() {
  if (!app.isPackaged) return true;
  return (devMode() || developerSwitch()) && verifiedBefore();
}

/** A test hook from the environment: only read in developer mode, ignored on players' installs. */
function devEnv(name) {
  return devMode() ? String(process.env[name] || '').trim() : '';
}

module.exports = { devMode, developerSwitch, offlinePlay, devEnv };
