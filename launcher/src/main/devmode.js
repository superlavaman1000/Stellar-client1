// Developer mode: running from source (npm start), from the renamed dev exe in .dev-app (npm run app),
// or with STELLAR_DEV=1. Uses local mod builds, skips auto-update and may play without signing in.
//
// The developer switch is narrower: on an installed launcher it only lets this PC play offline
// (no Microsoft sign-in), and everything else, auto-update included, works as normal. Turn it on by
// creating an empty file named "developer" in the launcher's data folder (%APPDATA%\Stellar Launcher)
// or by starting the launcher with STELLAR_DEVELOPER=1. Players never see it otherwise.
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
  return devMode() || developerSwitch();
}

module.exports = { devMode, developerSwitch, offlinePlay };
