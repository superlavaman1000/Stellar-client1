// Where the launcher keeps its files: %APPDATA%\Stellar Launcher on Windows.
const { app } = require('electron');
const path = require('path');

const root = () => app.getPath('userData');

module.exports = {
  root,
  meta: () => path.join(root(), 'meta'),
  libraries: () => path.join(root(), 'libraries'),
  assets: () => path.join(root(), 'assets'),
  versions: () => path.join(root(), 'versions'),
  runtimes: () => path.join(root(), 'runtimes'),
  instances: () => path.join(root(), 'instances'),
};
