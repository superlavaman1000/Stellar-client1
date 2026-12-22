// What Play would otherwise wait for, done quietly a moment after the launcher opens: a sign-in that is about to run
// out is renewed, and the lists from Mojang and GitHub are fetched. Nothing here shows errors: Play does the same
// steps itself and says what is wrong.
const WAIT_MS = 4000;

/** jobs: functions that may return a promise, run one after another. busy(): a game is starting, so leave it alone. */
async function warmUp(jobs, { busy = () => false } = {}) {
  for (const job of jobs) {
    if (busy()) return;
    try {
      await job();
    } catch {
      // Play tries again and reports it
    }
  }
}

function start({ busy } = {}) {
  const auth = require('./auth');
  const java = require('./java');
  const stellar = require('./stellar');
  const jobs = [
    () => auth.isConfigured() && auth.hasAccount() && auth.getLaunchAccount(),
    () => stellar.warm(),
    () => java.refreshList(),
  ];
  setTimeout(() => warmUp(jobs, { busy }), WAIT_MS);
}

module.exports = { start, warmUp };
