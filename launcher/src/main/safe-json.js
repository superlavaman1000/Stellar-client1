// Settings and profiles on disk: a crash or power cut while saving must never cost the player their settings.
// A new version is written to a temporary file first and only then takes the real file's place. The version
// before it stays next to it as <file>.bak, and is read when the real file turns out to be damaged. A good file that
// another program holds open is not damaged: its backup is one save old, and saving that would lose the last change.
const fs = require('fs');

const pause = (ms) => Atomics.wait(new Int32Array(new SharedArrayBuffer(4)), 0, 0, ms);

/** Did Windows refuse because another program has the file open? */
const isHeld = (err) => ['EPERM', 'EACCES', 'EBUSY'].includes(err?.code);

/** Is the file there, but couldn't be read? (Neither missing nor damaged.) Then nobody knows what it says. */
const isUnread = (err) => Boolean(err?.code) && err.code !== 'ENOENT';

/** Runs a file operation. While an antivirus, indexer or backup has the file open it gets a few more tries. */
function whenFree(fn) {
  for (let tries = 0; ; tries++) {
    try {
      return fn();
    } catch (err) {
      if (tries >= 5 || !isHeld(err)) throw err;
      pause(20 * (tries + 1));
    }
  }
}

function parse(file) {
  const data = JSON.parse(whenFree(() => fs.readFileSync(file, 'utf8')));
  if (!data || typeof data !== 'object') throw new Error(`${file} is damaged`);
  return data;
}

/** The file's JSON, or its backup's when the file is damaged. Throws when it's missing, can't be read or both are damaged. */
function read(file) {
  try {
    return parse(file);
  } catch (err) {
    // Only what was read and makes no sense is damaged. A missing one was deleted to start fresh, so the backup
    // must not bring it back; for one that can't be read see above.
    if (err.code) throw err;
    try {
      return parse(`${file}.bak`);
    } catch (bak) {
      throw isUnread(bak) ? bak : err;
    }
  }
}

/** Makes the version there is the backup. Returns false when that failed, so it is the only good copy. */
function keepBackup(file) {
  try {
    parse(file); // a damaged file must not replace a good backup
  } catch (err) {
    return !isUnread(err); // nothing saved yet, or damaged: keep the backup there is
  }
  try {
    fs.copyFileSync(file, `${file}.bak`);
    return true;
  } catch {
    return false;
  }
}

/** Writes over a file without replacing it. */
function writeInto(file, text) {
  const fd = fs.openSync(file, 'r+');
  try {
    fs.writeFileSync(fd, text);
    fs.ftruncateSync(fd, Buffer.byteLength(text));
    fs.fsyncSync(fd);
  } finally {
    fs.closeSync(fd);
  }
}

function write(file, data) {
  const text = JSON.stringify(data, null, 2);
  const tmp = `${file}.tmp`;
  const fd = whenFree(() => fs.openSync(tmp, 'w'));
  try {
    fs.writeFileSync(fd, text);
    // On the disk before the rename: otherwise a power cut can leave a renamed but empty file.
    fs.fsyncSync(fd);
  } finally {
    fs.closeSync(fd);
  }
  const kept = keepBackup(file);
  try {
    whenFree(() => fs.renameSync(tmp, file));
  } catch (err) {
    try {
      // Many programs that don't let a file be replaced do let it be written to. Cut short, there is the backup.
      if (!kept || !isHeld(err)) throw err;
      writeInto(file, text);
    } catch {
      throw err;
    } finally {
      fs.rmSync(tmp, { force: true });
    }
  }
}

module.exports = { read, write, whenFree, isHeld, isUnread };
