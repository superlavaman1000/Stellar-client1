// Which big sets of files (a version's assets, a Java runtime) were found complete, so Play doesn't look at every
// one of thousands of files each time. A folder's time changes whenever a file in it is added, removed or renamed,
// so a few hundred folders answer for all the files in them. The full check still runs when any folder changed,
// after a week, after a crash (forgetAll) and always for Repair (withVerification).
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const paths = require('./paths');
const { downloadAll, isVerifying } = require('./download');

const MAX_AGE_MS = 7 * 24 * 60 * 60 * 1000;

const folder = () => path.join(paths.meta(), 'checked');
const recordFile = (key) => path.join(folder(), `${key.replace(/[^\w.-]/g, '_')}.json`);

/** Folder -> its time, or null when one is missing. */
async function folderTimes(dirs) {
  const times = {};
  try {
    await Promise.all(dirs.map(async (dir) => {
      times[dir] = (await fsp.stat(dir)).mtimeMs;
    }));
  } catch {
    return null;
  }
  return times;
}

const same = (a, b) => {
  const keys = Object.keys(a);
  return keys.length === Object.keys(b).length && keys.every((k) => a[k] === b[k]);
};

/**
 * downloadAll(tasks), skipped when this exact set (key, and id: what the list of files itself is) was complete last
 * time and no folder of it changed since. Resolves to true when the check was skipped.
 */
async function downloadSet(key, id, tasks, onProgress = () => {}) {
  const dirs = [...new Set(tasks.map((t) => path.dirname(t.path)))];
  const before = await folderTimes(dirs);
  const file = recordFile(key);
  if (!isVerifying() && before) {
    try {
      const saved = JSON.parse(await fsp.readFile(file, 'utf8'));
      const age = Date.now() - saved.at;
      if (saved.id === id && age >= 0 && age < MAX_AGE_MS && same(saved.dirs, before)) {
        onProgress(tasks.length, tasks.length);
        return true;
      }
    } catch {
      // never checked, or the note is damaged: check everything
    }
  }
  const downloaded = await downloadAll(tasks, onProgress);
  // Nothing was missing: the times from before the check, so a file removed during it is noticed next time.
  const times = downloaded || !before ? await folderTimes(dirs) : before;
  if (times) {
    try {
      await fsp.mkdir(folder(), { recursive: true });
      await fsp.writeFile(file, JSON.stringify({ id, at: Date.now(), dirs: times }));
    } catch {
      // can't be noted: the next launch checks everything again
    }
  }
  return false;
}

/** The next launch checks every file again (after a crash: a damaged file could be why). */
function forgetAll() {
  fs.rmSync(folder(), { recursive: true, force: true });
}

module.exports = { downloadSet, forgetAll };
