// Your own background picture (Settings > Appearance > Background > Your picture).
// The picture you pick is never used where it is: a copy, scaled down to at most 2560 px wide and saved
// as a JPEG, goes into <launcher folder>/backgrounds, and settings.json only remembers that copy's name.
// So moving or deleting the original changes nothing, and no path from your PC ends up in the settings.
const fs = require('fs');
const path = require('path');
const { nativeImage } = require('electron');
const paths = require('./paths');

const MAX_WIDTH = 2560;
const FILE = /^custom-\d{1,16}\.jpg$/;

const dir = () => path.join(paths.root(), 'backgrounds');

function removeAll(except = '') {
  let files = [];
  try {
    files = fs.readdirSync(dir());
  } catch {
    return;
  }
  for (const f of files) {
    if (FILE.test(f) && f !== except) fs.rmSync(path.join(dir(), f), { force: true });
  }
}

/** Copies a PNG or JPEG into the launcher folder as the background; returns the copy's file name. */
function importImage(source) {
  const image = nativeImage.createFromPath(String(source));
  if (image.isEmpty()) throw new Error("That picture couldn't be opened. Pick a PNG or JPEG image.");
  const { width } = image.getSize();
  const scaled = width > MAX_WIDTH ? image.resize({ width: MAX_WIDTH, quality: 'best' }) : image;
  fs.mkdirSync(dir(), { recursive: true });
  const name = `custom-${Date.now()}.jpg`;
  fs.writeFileSync(path.join(dir(), name), scaled.toJPEG(88));
  removeAll(name);
  return name;
}

/** The saved background as a data: URL for the window, or null when there is none (or it was deleted). */
function dataUrl(name) {
  if (!FILE.test(String(name || ''))) return null;
  try {
    return `data:image/jpeg;base64,${fs.readFileSync(path.join(dir(), name)).toString('base64')}`;
  } catch {
    return null;
  }
}

module.exports = { importImage, dataUrl, removeAll };
