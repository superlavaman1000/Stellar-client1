// HTTP helpers: JSON with an offline cache, verified file downloads, and a parallel download pool.
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const crypto = require('crypto');
const events = require('events');

/** Who's asking, for Modrinth, GitHub and Mojang: StellarLauncher/<version> (github.com/superlavaman1000/Stellar-client1). */
const USER_AGENT = `StellarLauncher/${launcherVersion()} (github.com/superlavaman1000/Stellar-client1)`;

/** app.getVersion() in the app; package.json when this file runs outside Electron (tests, scripts). */
function launcherVersion() {
  try {
    const { app } = require('electron');
    // Running unpackaged through a wrapper, Electron reports its own version: package.json is right then.
    if (app && app.isPackaged) return app.getVersion();
  } catch {
    // not in Electron
  }
  return require('../../package.json').version;
}

async function exists(p) {
  try {
    await fsp.access(p);
    return true;
  } catch {
    return false;
  }
}

/** No answer, or no new data, for this long: the connection is dead. Never a limit on the whole download. */
const LOOKUP_STALL_MS = 10000;
const FILE_STALL_MS = 20000;

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** Asking again won't help: the server said no (404), this PC did (disk full, no access), or we stopped it. */
function isFinal(e, signal) {
  if (signal?.aborted) return true;
  if (e.status) return e.status >= 400 && e.status < 500 && e.status !== 408 && e.status !== 429;
  return typeof e.syscall === 'string' && typeof e.path === 'string';
}

/**
 * One request, retried as a whole: consume(res, alive) reads the answer and calls alive() whenever data came in,
 * so a stall at any point (connecting, headers, body) ends the try, and a connection that drops half way or a
 * wrong checksum gets another one. signal: stops it, with no more tries.
 */
async function request(url, { tries = 3, stallMs = LOOKUP_STALL_MS, signal, ...init }, consume) {
  let lastError;
  for (let i = 0; i < tries; i++) {
    if (signal?.aborted) throw signal.reason;
    const ctl = new AbortController();
    const stop = () => ctl.abort(signal.reason);
    signal?.addEventListener('abort', stop, { once: true });
    let timer;
    const alive = () => {
      clearTimeout(timer);
      timer = setTimeout(() => ctl.abort(new DOMException(`The connection timed out for ${url}`, 'TimeoutError')), stallMs);
    };
    alive();
    let wait = 500 * (i + 1);
    try {
      const res = await fetch(url, { ...init, headers: { 'User-Agent': USER_AGENT, ...init.headers }, signal: ctl.signal });
      if (!res.ok) {
        const err = new Error(`HTTP ${res.status} for ${url}`);
        err.status = res.status;
        // "Too many requests" says how long to wait; more than a few seconds is not worth holding a launch for.
        const after = Number(res.headers?.get?.('retry-after'));
        if (after > 0) wait = Math.min(after * 1000, 10000);
        throw err;
      }
      alive();
      return await consume(res, alive);
    } catch (e) {
      lastError = e;
      ctl.abort(); // let go of a half-read answer
      if (isFinal(e, signal)) break;
      clearTimeout(timer);
      if (i < tries - 1) await sleep(wait);
    } finally {
      clearTimeout(timer);
      signal?.removeEventListener('abort', stop);
    }
  }
  throw signal?.aborted ? signal.reason : lastError;
}

/** The body in pieces as they arrive. */
async function* chunksOf(res, alive) {
  if (!res.body) {
    yield Buffer.from(await res.arrayBuffer());
    return;
  }
  for await (const chunk of res.body) {
    alive();
    yield chunk;
  }
}

/** JSON from a URL. body: sent as a JSON POST. options: { body, headers, tries, stallMs, signal }. */
async function fetchJson(url, { body, headers, ...options } = {}) {
  const post = body === undefined ? {} : { method: 'POST', body: JSON.stringify(body) };
  return request(url, { ...options, ...post, headers: { ...(post.method ? { 'Content-Type': 'application/json' } : {}), ...headers } }, async (res, alive) => {
    const parts = [];
    for await (const chunk of chunksOf(res, alive)) parts.push(chunk);
    return JSON.parse(Buffer.concat(parts).toString('utf8'));
  });
}

const partName = (dest) => `${dest}.${process.pid}-${crypto.randomBytes(6).toString('hex')}.part`;

/** Moves a finished file into place. Windows refuses for a moment while a virus scanner looks at it. */
async function moveInto(from, to) {
  for (let i = 0; ; i++) {
    try {
      return await fsp.rename(from, to);
    } catch (e) {
      if (i >= 4 || !['EPERM', 'EACCES', 'EBUSY'].includes(e.code)) throw e;
      await sleep(60 * (i + 1));
    }
  }
}

/** Writes a whole file or nothing: a crash half way never leaves a broken one behind. */
async function writeWhole(file, data) {
  await fsp.mkdir(path.dirname(file), { recursive: true });
  const tmp = partName(file);
  try {
    await fsp.writeFile(tmp, data);
    await moveInto(tmp, file);
  } catch (e) {
    await fsp.rm(tmp, { force: true });
    throw e;
  }
}

/** A saved JSON file and its age, or null when it is missing, unreadable or not what it should be (valid says no). */
async function readSaved(file, valid = () => true) {
  try {
    const [text, stat] = await Promise.all([fsp.readFile(file, 'utf8'), fsp.stat(file)]);
    const data = JSON.parse(text);
    // A file saved just now can seem a moment newer than the clock. Newer by more means the clock was set back: its age is unknown.
    const age = Date.now() - stat.mtimeMs;
    return valid(data) ? { data, age: age < -1000 ? Infinity : Math.max(0, age) } : null;
  } catch {
    return null;
  }
}

/**
 * Fetches JSON and keeps a copy at `file`.
 * immutable: use the saved copy if there is one (for files that never change, like a version's JSON).
 * maxAge: a saved copy younger than this (ms) is used without asking.
 * background: an older one is used too, and refreshed for next time without waiting.
 * valid(data): is the saved copy what it should be? One that isn't counts as none.
 * Otherwise the network is asked first, and the saved copy is what is left when it doesn't answer.
 */
async function cachedJson(url, file, { immutable = false, maxAge = 0, background = false, valid } = {}) {
  const saved = await readSaved(file, valid);
  if (saved && (immutable || saved.age < maxAge)) return saved.data;
  const refresh = async (options) => {
    const data = await fetchJson(url, options);
    // A full disk must not hide an answer we have.
    await writeWhole(file, JSON.stringify(data)).catch((e) => console.warn(`[Stellar] Couldn't save ${file}:`, e.message));
    return data;
  };
  if (saved && background) {
    refresh({ tries: 1 }).catch(() => {});
    return saved.data;
  }
  if (!saved) return refresh();
  // One try is enough with a copy to fall back on: a slow server shouldn't hold everything up.
  return refresh({ tries: 1, stallMs: 8000 }).catch(() => saved.data);
}

/** Repair mode: files that are already there get their checksums checked too. */
let verifying = 0;

/** Runs fn with checksum verification of existing files switched on. */
async function withVerification(fn) {
  verifying++;
  try {
    return await fn();
  } finally {
    verifying--;
  }
}

async function sha1Of(file) {
  return crypto.createHash('sha1').update(await fsp.readFile(file)).digest('hex');
}

/** Is the file already there with the right size (and, in repair mode, the right checksum)? */
async function isThere({ path: dest, sha1, size }) {
  try {
    const stat = await fsp.stat(dest);
    if (size != null && stat.size !== size) return false;
    return !verifying || !sha1 || (await sha1Of(dest)) === sha1.toLowerCase();
  } catch {
    return false; // missing
  }
}

// Files being downloaded now (full path -> promise): two installs that need the same library share it.
const inFlight = new Map();

/**
 * Downloads one file unless it is already there with the right size. Checks sha1 when given (else the size).
 * The file only gets its name once it is complete and checked. options: { signal, tries, stallMs }.
 * Returns whether anything was downloaded.
 */
async function downloadFile(task, options = {}) {
  const key = path.resolve(task.path);
  // Someone else is fetching it: wait, then look (if theirs failed, it's our turn).
  while (inFlight.has(key)) await inFlight.get(key).catch(() => {});
  const work = (async () => {
    if (await isThere(task)) return false;
    await fetchFile(task, options);
    return true;
  })();
  inFlight.set(key, work);
  try {
    return await work;
  } finally {
    inFlight.delete(key);
  }
}

async function fetchFile({ url, path: dest, sha1, size }, options) {
  await fsp.mkdir(path.dirname(dest), { recursive: true });
  const tmp = partName(dest);
  try {
    await request(url, { stallMs: FILE_STALL_MS, ...options }, async (res, alive) => {
      const hash = crypto.createHash('sha1');
      let got = 0;
      const out = await fsp.open(tmp, 'w');
      try {
        for await (const chunk of chunksOf(res, alive)) {
          hash.update(chunk);
          got += chunk.length;
          await out.writeFile(chunk);
        }
      } finally {
        await out.close();
      }
      if (sha1 && hash.digest('hex') !== sha1.toLowerCase()) throw new Error(`Checksum mismatch for ${url}`);
      if (!sha1 && size != null && got !== size) throw new Error(`Checksum mismatch for ${url} (${got} of ${size} bytes)`);
    });
    await moveInto(tmp, dest);
  } catch (e) {
    await fsp.rm(tmp, { force: true }).catch(() => {});
    throw e;
  }
}

/**
 * Runs fn over the items, at most `limit` at a time, and returns the results in order. After the first failure
 * nothing new starts, and it throws once the running ones have ended, so nothing carries on in the background.
 */
async function mapLimit(items, limit, fn, onFail = () => {}) {
  const results = new Array(items.length);
  let next = 0;
  let failed = null;
  async function worker() {
    while (next < items.length && !failed) {
      const i = next++;
      try {
        results[i] = await fn(items[i], i);
      } catch (error) {
        if (!failed) {
          failed = { error };
          onFail(error);
        }
      }
    }
  }
  await Promise.all(Array.from({ length: Math.min(limit, items.length) }, worker));
  if (failed) throw failed.error;
  return results;
}

/**
 * Downloads many files in parallel, reporting progress at most ~10 times a second. A task may have its own
 * onDone(), called when that file is there. One that can't be had stops the rest.
 */
async function downloadAll(tasks, onProgress = () => {}, concurrency = 16) {
  let done = 0;
  let lastReport = 0;
  const total = tasks.length;
  const report = (force) => {
    const now = Date.now();
    if (force || now - lastReport > 100) {
      lastReport = now;
      onProgress(done, total);
    }
  };
  report(true);
  const ctl = new AbortController();
  // Every running download listens for the stop.
  events.setMaxListeners(0, ctl.signal);
  await mapLimit(
    tasks,
    concurrency,
    async (task) => {
      await downloadFile(task, { signal: ctl.signal });
      done++;
      task.onDone?.();
      report(false);
    },
    () => ctl.abort(new Error('Stopped: another file of this install failed')),
  );
  report(true);
}

/** Is repair mode on? (existing files are checked, not trusted) */
const isVerifying = () => verifying > 0;

module.exports = { exists, fetchJson, cachedJson, readSaved, downloadFile, downloadAll, mapLimit, moveInto, withVerification, isVerifying, USER_AGENT };
