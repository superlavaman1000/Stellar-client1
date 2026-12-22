// Small JSON files the launcher can't lose (a profile's instance.json, settings.json). A power cut or a crash in
// the middle of writing used to leave an empty file: the profile, with its worlds, was gone from the Library.
// The new text is written next to the file and swapped in whole, and a second copy (<file>.bak) is kept.
const fs = require('fs');
const path = require('path');

/** Replaces a file in one step: a reader sees the old contents or the new ones, never half of them. */
function replaceFile(file, data) {
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const tmp = `${file}.${process.pid}.part`;
  try {
    const fd = fs.openSync(tmp, 'w');
    try {
      fs.writeFileSync(fd, data);
      fs.fsyncSync(fd); // on the disk before the swap, or a power cut can still leave an empty file
    } finally {
      fs.closeSync(fd);
    }
    fs.renameSync(tmp, file);
  } catch (err) {
    fs.rmSync(tmp, { force: true });
    // Windows: a virus scanner can hold the old file for a moment, which stops the swap but not a plain write.
    if (err.code !== 'EPERM' && err.code !== 'EBUSY' && err.code !== 'EACCES') throw err;
    fs.writeFileSync(file, data);
  }
}

function writeJson(file, value) {
  const text = JSON.stringify(value, null, 2);
  replaceFile(file, text);
  try {
    replaceFile(`${file}.bak`, text);
  } catch {
    // the file itself is saved
  }
}

/** The object in a JSON file, or in its .bak copy when the file is damaged. Throws when neither can be read, or when there is no file. */
function readJson(file) {
  let error;
  for (const f of [file, `${file}.bak`]) {
    try {
      const value = JSON.parse(fs.readFileSync(f, 'utf8'));
      if (value && typeof value === 'object') return value;
      error ||= new Error(`${path.basename(file)} is damaged`);
    } catch (err) {
      if (f === file && err.code === 'ENOENT') throw err; // deleted, e.g. to start over
      error ||= err;
    }
  }
  throw error;
}

module.exports = { replaceFile, writeJson, readJson };
