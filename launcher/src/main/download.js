// HTTP helpers: JSON with an offline cache, verified file downloads, and a parallel download pool.
const fs = require('fs');
const fsp = fs.promises;
const path = require('path');
const crypto = require('crypto');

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

async function fetchWithRetry(url, tries = 3) {
  let lastError;
  for (let i = 0; i < tries; i++) {
    try {
      const res = await fetch(url, { headers: { 'User-Agent': USER_AGENT } });
      if (!res.ok) {
        const err = new Error(`HTTP ${res.status} for ${url}`);
        err.status = res.status;
        throw err;
      }
      return res;
    } catch (e) {
      lastError = e;
      // A missing file (404) won't appear by asking again.
      if (e.status >= 400 && e.status < 500 && e.status !== 408 && e.status !== 429) break;
      await new Promise((r) => setTimeout(r, 500 * (i + 1)));
    }
  }
  throw lastError;
}

/** Makes the names of half-written files unique. */
let tmpCount = 0;

async function fetchJson(url) {
  const res = await fetchWithRetry(url);
  return res.json();
}

/**
 * Fetches JSON and keeps a copy at `file`.
 * immutable: use the saved copy if there is one (for files that never change, like a version's JSON).
 * background: use the saved copy right away and fetch a fresh one for next time, without waiting for it.
 * Otherwise always try the network first and fall back to the saved copy when offline.
 */
async function cachedJson(url, file, { immutable = false, background = false } = {}) {
  if (immutable && (await exists(file))) {
    return JSON.parse(await fsp.readFile(file, 'utf8'));
  }
  const refresh = async () => {
    const data = await fetchJson(url);
    await fsp.mkdir(path.dirname(file), { recursive: true });
    // Swapped in whole: a launch may be reading the saved copy right now.
    const tmp = `${file}.${process.pid}.${++tmpCount}.part`;
    await fsp.writeFile(tmp, JSON.stringify(data));
    await fsp.rename(tmp, file);
    return data;
  };
  if (background) {
    let saved;
    try {
      saved = JSON.parse(await fsp.readFile(file, 'utf8'));
    } catch {
      // none yet, or damaged: wait for the network below
    }
    if (saved) {
      refresh().catch(() => {}); // offline: the saved copy stays
      return saved;
    }
  }
  try {
    return await refresh();
  } catch (e) {
    if (await exists(file)) return JSON.parse(await fsp.readFile(file, 'utf8'));
    throw e;
  }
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

const isVerifying = () => verifying > 0;

/** Downloads one file unless it is already there with the right size. Checks sha1 when given. */
async function downloadFile({ url, path: dest, sha1, size }) {
  try {
    const stat = await fsp.stat(dest);
    if (size == null || stat.size === size) {
      if (!verifying || !sha1) return false;
      const got = crypto.createHash('sha1').update(await fsp.readFile(dest)).digest('hex');
      if (got === sha1.toLowerCase()) return false;
      // damaged: download it again
    }
  } catch {
    // missing: download it
  }
  const res = await fetchWithRetry(url);
  const buf = Buffer.from(await res.arrayBuffer());
  if (sha1) {
    const got = crypto.createHash('sha1').update(buf).digest('hex');
    if (got !== sha1.toLowerCase()) throw new Error(`Checksum mismatch for ${url}`);
  }
  await fsp.mkdir(path.dirname(dest), { recursive: true });
  const tmp = `${dest}.${process.pid}.part`;
  await fsp.writeFile(tmp, buf);
  await fsp.rename(tmp, dest);
  return true;
}

/** Downloads many files in parallel, reporting progress at most ~10 times a second. Resolves to how many weren't there yet. */
async function downloadAll(tasks, onProgress = () => {}, concurrency = 16) {
  let done = 0;
  let downloaded = 0;
  let next = 0;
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
  async function worker() {
    while (next < total) {
      const task = tasks[next++];
      if (await downloadFile(task)) downloaded++;
      done++;
      report(false);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, total) }, worker));
  report(true);
  return downloaded;
}

module.exports = { exists, fetchJson, cachedJson, downloadFile, downloadAll, withVerification, isVerifying, USER_AGENT };
