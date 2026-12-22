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
 * Otherwise always try the network first and fall back to the saved copy when offline.
 */
async function cachedJson(url, file, { immutable = false } = {}) {
  const saved = async () => JSON.parse(await fsp.readFile(file, 'utf8'));
  if (immutable) {
    try {
      return await saved();
    } catch {
      // not there yet, or damaged (the PC went off while it was being saved): fetch it
    }
  }
  try {
    const data = await fetchJson(url);
    await fsp.mkdir(path.dirname(file), { recursive: true });
    const tmp = `${file}.${process.pid}.${++tmpCount}.part`;
    await fsp.writeFile(tmp, JSON.stringify(data));
    await fsp.rename(tmp, file);
    return data;
  } catch (e) {
    return saved().catch(() => {
      throw e;
    });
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

/** A file's bytes, checked. A download that stops half way or comes through damaged is tried again. */
async function fetchFile(url, sha1, tries = 3) {
  for (let i = 1; ; i++) {
    const res = await fetchWithRetry(url);
    try {
      const buf = Buffer.from(await res.arrayBuffer());
      if (sha1 && crypto.createHash('sha1').update(buf).digest('hex') !== sha1.toLowerCase()) throw new Error(`Checksum mismatch for ${url}`);
      return buf;
    } catch (err) {
      if (i >= tries) throw err;
      await new Promise((r) => setTimeout(r, 500 * i));
    }
  }
}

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
  const buf = await fetchFile(url, sha1);
  await fsp.mkdir(path.dirname(dest), { recursive: true });
  const tmp = `${dest}.${process.pid}.part`;
  await fsp.writeFile(tmp, buf);
  await fsp.rename(tmp, dest);
  return true;
}

/** Downloads many files in parallel, reporting progress at most ~10 times a second. */
async function downloadAll(tasks, onProgress = () => {}, concurrency = 16) {
  let done = 0;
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
      await downloadFile(task);
      done++;
      report(false);
    }
  }
  await Promise.all(Array.from({ length: Math.min(concurrency, total) }, worker));
  report(true);
}

module.exports = { exists, fetchJson, cachedJson, downloadFile, downloadAll, withVerification, USER_AGENT };
