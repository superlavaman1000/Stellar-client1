// Developer mode: running from source (npm start), from the renamed dev exe in .dev-app (npm run app),
// or with STELLAR_DEV=1. Uses local mod builds, skips auto-update and may play without signing in.
const path = require('path');
const { app } = require('electron');

function devMode() {
  if (!app.isPackaged || process.env.STELLAR_DEV === '1') return true;
  return path.basename(path.dirname(process.execPath)) === '.dev-app';
}

module.exports = { devMode };
