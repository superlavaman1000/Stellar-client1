// Starts a downloaded launcher update's installer, and says whether Windows let it run.
// electron-updater's quitAndInstall closes the launcher straight after asking for the installer, so when
// Windows refuses to run it (Smart App Control blocks installers it doesn't know yet) the launcher just
// disappears and nothing reopens it. The updater only quits once this resolves.
const { spawn } = require('child_process');

/** The installer's arguments: a silent update that opens the new launcher when it's done (same as electron-updater). */
function installerArgs() {
  return ['--updated', '/S', '--force-run'];
}

/** Whether a failed start means Windows blocked the file (Smart App Control or another app control policy). */
function isBlocked(err) {
  const text = `${err?.code || ''} ${err?.errno || ''} ${err?.message || ''}`;
  // 4551: ERROR_SYSTEM_INTEGRITY_POLICY_VIOLATION; 1260: ERROR_ACCESS_DISABLED_BY_POLICY; libuv reports both as UNKNOWN
  return /UNKNOWN|EPERM|EACCES|4551|1260|policy/i.test(text);
}

/**
 * Starts the installer detached from the launcher. Resolves once Windows has started it, rejects with the
 * error when it couldn't be started (the launcher then stays open on its current version).
 */
function startInstaller(file, { spawnFn = spawn } = {}) {
  return new Promise((resolve, reject) => {
    let child;
    try {
      child = spawnFn(file, installerArgs(), { detached: true, stdio: 'ignore' });
    } catch (err) {
      reject(err);
      return;
    }
    child.once('error', reject);
    child.once('spawn', () => {
      child.unref();
      resolve();
    });
  });
}

module.exports = { startInstaller, installerArgs, isBlocked };
