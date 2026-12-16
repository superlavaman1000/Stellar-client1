// Runs the launcher from source like "npm start", but as "Stellar Launcher.exe" with the Stellar icon,
// so Windows (Task Manager, the taskbar) shows Stellar instead of Electron. Usage: npm run app
// (add --prepare to only build the exe without starting it).
//
// Electron's own exe is copied once into .dev-app/, renamed, and given Stellar's name and icon with
// rcedit. It is copied again whenever the Electron version changes. STELLAR_DEV=1 keeps developer
// mode (local mod builds, no auto-update, play without signing in), because a renamed exe otherwise
// counts as an installed app.
const fs = require('fs');
const path = require('path');
const { spawn, execFileSync } = require('child_process');

const root = path.resolve(__dirname, '..');
const electronDist = path.join(root, 'node_modules', 'electron', 'dist');
const electronVersion = require(path.join(root, 'node_modules', 'electron', 'package.json')).version;
const appDir = path.join(root, '.dev-app');
const exe = path.join(appDir, 'Stellar Launcher.exe');
const stamp = path.join(appDir, '.electron-version');
const rcedit = path.join(root, 'node_modules', 'electron-winstaller', 'vendor', 'rcedit.exe');

function prepare() {
  const current = fs.existsSync(stamp) ? fs.readFileSync(stamp, 'utf8').trim() : '';
  if (current === electronVersion && fs.existsSync(exe)) return;
  console.log(`Preparing Stellar Launcher.exe (Electron ${electronVersion})...`);
  fs.rmSync(appDir, { recursive: true, force: true });
  fs.cpSync(electronDist, appDir, { recursive: true });
  fs.renameSync(path.join(appDir, 'electron.exe'), exe);
  if (fs.existsSync(rcedit)) {
    const version = require(path.join(root, 'package.json')).version;
    execFileSync(rcedit, [
      exe,
      '--set-version-string', 'FileDescription', 'Stellar Launcher',
      '--set-version-string', 'ProductName', 'Stellar Launcher',
      '--set-version-string', 'InternalName', 'Stellar Launcher',
      '--set-version-string', 'OriginalFilename', 'Stellar Launcher.exe',
      '--set-version-string', 'CompanyName', 'Stellar Client',
      '--set-file-version', version,
      '--set-product-version', version,
      '--set-icon', path.join(root, 'assets', 'icon.ico'),
    ]);
  } else {
    console.log('rcedit not found: the exe is renamed but keeps the Electron icon and description.');
  }
  fs.writeFileSync(stamp, electronVersion);
}

prepare();
if (process.argv.includes('--prepare')) process.exit(0);
const child = spawn(exe, [root], {
  cwd: root,
  detached: true,
  stdio: 'ignore',
  env: { ...process.env, STELLAR_DEV: '1', ELECTRON_RUN_AS_NODE: '' },
});
child.unref();
console.log('Stellar Launcher started.');
