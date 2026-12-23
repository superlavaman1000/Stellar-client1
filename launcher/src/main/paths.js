// Where the launcher keeps its files: %APPDATA%\Stellar Launcher on Windows.
const { app } = require('electron');
const path = require('path');

const root = () => app.getPath('userData');
const versions = () => path.join(root(), 'versions');

/** Names Windows keeps for devices, with anything after the first dot. */
const RESERVED = /^(?:con|prn|aux|nul|com\d|lpt\d) *(?:\.|$)/i;

/**
 * Can this be the name of a Minecraft or Fabric Loader version ("26.3", "b1.7.3", "3D Shareware v1.34",
 * "fabric-loader-0.16.9-1.21.1")? Versions name files and folders, and a modpack or a copied profile can say
 * anything, so whatever could lead out of the folder is refused.
 */
function isVersionName(name) {
  return typeof name === 'string' && /^[A-Za-z0-9][A-Za-z0-9._+ -]{0,127}$/.test(name) && !name.includes('..') && !/[. ]$/.test(name) && !RESERVED.test(name);
}

/** The name as it is, for use in a path. Throws when it can't be one. */
function versionName(name) {
  if (!isVersionName(name)) throw new Error(`${JSON.stringify(name ?? null).slice(0, 60)} isn't a version`);
  return name;
}

const versionDir = (id) => path.join(versions(), versionName(id));

module.exports = {
  root,
  meta: () => path.join(root(), 'meta'),
  libraries: () => path.join(root(), 'libraries'),
  assets: () => path.join(root(), 'assets'),
  versions,
  isVersionName,
  versionName,
  versionDir,
  /** A version's own file: versions/<id>/<id>.<ext>. */
  versionFile: (id, ext) => path.join(versionDir(id), `${id}.${ext}`),
  runtimes: () => path.join(root(), 'runtimes'),
  instances: () => path.join(root(), 'instances'),
};
