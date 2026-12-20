// Hosts Stellar Social from this PC: runs the server, opens a free Cloudflare tunnel to it and publishes the
// tunnel's address in the repo's data/social.json, where the mod and launcher look it up.
// Start it with "Start Stellar Social.cmd" (or `node host.js`); close the window to take Social offline.
const { spawn, execFileSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
const https = require('https');

const PORT = Number(process.env.PORT || 8787);
// The private source repo: data/social.json is pushed here and publish-public.yml copies it to the public repo.
const REPO = 'https://github.com/superlavaman1000/Stellar-client-source.git';
const HOME = path.join(process.env.LOCALAPPDATA || os.homedir(), 'StellarSocial');
const PUBLISH_DIR = path.join(HOME, 'publish');
const CLOUDFLARED_URL = 'https://github.com/cloudflare/cloudflared/releases/latest/download/cloudflared-windows-amd64.exe';

let stopping = false;
let publishedUrl = '';

function log(...args) {
  console.log(new Date().toLocaleTimeString(), '-', ...args);
}

// ---------- cloudflared ----------

function findCloudflared() {
  const candidates = [
    path.join(HOME, 'cloudflared.exe'),
    path.join(process.env.ProgramFiles || 'C:\\Program Files', 'cloudflared', 'cloudflared.exe'),
    path.join(process.env['ProgramFiles(x86)'] || 'C:\\Program Files (x86)', 'cloudflared', 'cloudflared.exe'),
  ];
  for (const c of candidates) if (fs.existsSync(c)) return c;
  try {
    const found = execFileSync('where', ['cloudflared'], { encoding: 'utf8' }).split(/\r?\n/)[0].trim();
    if (found) return found;
  } catch {}
  return null;
}

function download(url, dest, redirects = 5) {
  return new Promise((resolve, reject) => {
    https
      .get(url, { headers: { 'User-Agent': 'StellarSocialHost' } }, (res) => {
        if (res.statusCode >= 300 && res.statusCode < 400 && res.headers.location && redirects > 0) {
          res.resume();
          return resolve(download(res.headers.location, dest, redirects - 1));
        }
        if (res.statusCode !== 200) return reject(new Error(`HTTP ${res.statusCode}`));
        const tmp = dest + '.part';
        const out = fs.createWriteStream(tmp);
        res.pipe(out);
        out.on('finish', () => out.close(() => {
          fs.renameSync(tmp, dest);
          resolve(dest);
        }));
        out.on('error', reject);
      })
      .on('error', reject);
  });
}

async function cloudflared() {
  const found = findCloudflared();
  if (found) return found;
  if (process.platform !== 'win32') throw new Error('Install cloudflared first: https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/');
  fs.mkdirSync(HOME, { recursive: true });
  log("Downloading Cloudflare's tunnel program (cloudflared, about 60 MB, once)...");
  return download(CLOUDFLARED_URL, path.join(HOME, 'cloudflared.exe'));
}

// ---------- publishing the address ----------

function git(args, opts = {}) {
  return execFileSync('git', args, { cwd: PUBLISH_DIR, encoding: 'utf8', stdio: ['ignore', 'pipe', 'pipe'], ...opts });
}

/** Writes the address to data/social.json in a separate clone of the repo and pushes it. */
function publish(url) {
  if (!fs.existsSync(path.join(PUBLISH_DIR, '.git'))) {
    fs.mkdirSync(HOME, { recursive: true });
    execFileSync('git', ['clone', '--depth', '1', REPO, PUBLISH_DIR], { stdio: 'ignore' });
  }
  // Commit as the same person as the main repo (its name and email may be set only there).
  for (const key of ['user.name', 'user.email']) {
    try {
      const value = execFileSync('git', ['config', key], { cwd: path.join(__dirname, '..'), encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
      if (value) git(['config', key, value]);
    } catch {}
  }
  for (let attempt = 1; attempt <= 3; attempt++) {
    // This clone is only for publishing, so it simply follows GitHub.
    git(['fetch', '--depth', '1', 'origin', 'main']);
    git(['reset', '--hard', 'origin/main']);
    const file = path.join(PUBLISH_DIR, 'data', 'social.json');
    const body = JSON.stringify({ url, updated: new Date().toISOString() }, null, 2) + '\n';
    fs.writeFileSync(file, body);
    git(['add', 'data/social.json']);
    git(['commit', '-m', 'Stellar Social address', '--quiet']);
    try {
      git(['push', 'origin', 'HEAD:main', '--quiet']);
      publishedUrl = url;
      return true;
    } catch (e) {
      log(`Push failed (attempt ${attempt}): ${String(e.stderr || e.message).trim().split('\n')[0]}`);
    }
  }
  return false;
}

// ---------- the server and the tunnel ----------

/** UUIDs with the founder badge in data/badges.json: they may wear the Founder's Crown. */
function founders() {
  try {
    const players = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'data', 'badges.json'), 'utf8')).players || {};
    return Object.entries(players)
      .filter(([key, p]) => /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(key) && (p.badges || []).includes('founder'))
      .map(([key]) => key.toLowerCase())
      .join(',');
  } catch {
    return '';
  }
}

function startServer() {
  const child = spawn(process.execPath, [path.join(__dirname, 'src', 'server.js')], {
    cwd: __dirname,
    env: { ...process.env, PORT: String(PORT), STELLAR_FOUNDERS: process.env.STELLAR_FOUNDERS || founders() },
    stdio: ['ignore', 'inherit', 'inherit'],
  });
  child.on('exit', (code) => {
    if (stopping) return;
    log(`Social server stopped (code ${code}); restarting in 3 s.`);
    setTimeout(startServer, 3000);
  });
  return child;
}

let server;
let tunnel;

function startTunnel(exe) {
  const child = spawn(exe, ['tunnel', '--no-autoupdate', '--url', `http://localhost:${PORT}`], { stdio: ['ignore', 'pipe', 'pipe'] });
  tunnel = child;
  let announced = false;
  const watch = (chunk) => {
    const m = String(chunk).match(/https:\/\/[a-z0-9-]+\.trycloudflare\.com/);
    if (!m || announced) return;
    announced = true;
    const url = m[0].replace(/^https:/, 'wss:');
    log(`Tunnel open: ${url}`);
    if (url === publishedUrl) return;
    try {
      if (publish(url)) log('Published the address to GitHub (data/social.json). Players connect within a few minutes.');
      else log('Could not publish the address. Is git signed in to GitHub?');
    } catch (e) {
      log(`Could not publish the address: ${String(e.stderr || e.message).trim().split('\n')[0]}`);
    }
  };
  child.stdout.on('data', watch);
  child.stderr.on('data', watch);
  child.on('exit', (code) => {
    if (stopping) return;
    log(`Tunnel closed (code ${code}); reopening in 5 s.`);
    setTimeout(() => startTunnel(exe), 5000);
  });
}

function shutdown() {
  if (stopping) return;
  stopping = true;
  log('Stopping Stellar Social...');
  for (const c of [tunnel, server]) {
    try {
      c && c.kill();
    } catch {}
  }
  setTimeout(() => process.exit(0), 500);
}

async function main() {
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
  process.on('SIGHUP', shutdown);
  log('Starting Stellar Social (players are verified with Mojang, like a Minecraft server).');
  server = startServer();
  const exe = await cloudflared();
  startTunnel(exe);
}

main().catch((e) => {
  console.error(e);
  shutdown();
});
