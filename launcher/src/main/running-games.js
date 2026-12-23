// Games keep running when the launcher closes. Which ones is kept in running.json, so that a launcher opened
// again while one is still running knows about it: no second start of the same profile, no deleting it, no update.
const path = require('path');
const os = require('os');
const { execFile } = require('child_process');
const paths = require('./paths');
const safeJson = require('./safe-json');

const file = () => path.join(paths.root(), 'running.json');

function read() {
  try {
    return safeJson.read(file());
  } catch (err) {
    // held by another program: "no games" would be wrong, and saving that would forget the others
    if (safeJson.isUnread(err)) throw err;
    return {};
  }
}

function change(fn) {
  try {
    const all = read();
    if (fn(all) !== false) safeJson.write(file(), all);
  } catch {
    // only a convenience: never in the way of a game
  }
}

const remember = (id, game) => change((all) => {
  all[id] = game;
});
const forget = (id) => change((all) => id in all && delete all[id]);

/** Is a process with this number there? */
function exists(pid) {
  try {
    process.kill(pid, 0);
    return true;
  } catch (err) {
    return err.code === 'EPERM';
  }
}

/** A program's name to compare: Windows starts "javaw" as javaw.exe, and lists it that way. */
const programName = (exe) => String(exe).toLowerCase().replace(/\.(?:exe|com)$/, '');

/** Windows gives numbers of ended processes to new ones, so the program's name has to match too. */
function isProgram(pid, exe) {
  if (!exists(pid)) return Promise.resolve(false);
  if (process.platform !== 'win32') return Promise.resolve(true);
  const tasklist = path.join(process.env.SystemRoot || 'C:\\Windows', 'System32', 'tasklist.exe');
  return new Promise((resolve) =>
    execFile(tasklist, ['/FI', `PID eq ${pid}`, '/FO', 'CSV', '/NH'], { windowsHide: true, timeout: 5000 }, (err, out) =>
      resolve(!err && programName(/^\s*"([^"]+)"/.exec(String(out))?.[1]) === programName(exe))
    )
  );
}

/** Games from an earlier launcher that are still running: [{ id, pid, startedAt }]. Forgets the others. */
async function leftOver() {
  const out = [];
  const booted = Date.now() - os.uptime() * 1000;
  for (const [id, game] of Object.entries(read())) {
    const ours = Number.isInteger(game?.pid) && game.startedAt > booted - 60000 && (await isProgram(game.pid, game.exe));
    if (ours) out.push({ id, pid: game.pid, startedAt: game.startedAt });
    else forget(id);
  }
  return out;
}

module.exports = { remember, forget, exists, leftOver };
