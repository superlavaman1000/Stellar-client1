// Export profile: saves a profile as a .mrpack, the Modrinth modpack format, so it can be sent to friends and
// opened in Stellar Launcher (Import), the Modrinth App or Prism Launcher.
//
// Mods, resource packs and shader packs that are on Modrinth go in as download links (the file stays small and
// the receiver gets them from Modrinth); everything else goes in the pack itself under overrides/. Worlds are
// only included when picked. Never included: account and login files (import.isPrivate), turned-off mods, the
// Stellar Client jar the launcher keeps current itself, logs, and the profile's own launcher settings (Java
// path, launch commands, environment variables: they belong to this PC and could run commands on another one).
//
// A small stellar.json next to modrinth.index.json says "turn Stellar Client on" and carries the tile picture.
// Other launchers ignore it.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');
const crypto = require('crypto');
const instances = require('./instances');
const { isPrivate } = require('./import');

const API = 'https://api.modrinth.com/v2';

/** What can go in, in the order the window lists it. worlds: off unless picked. */
const PARTS = [
  { key: 'mods', label: 'Mods', folder: 'mods', on: true },
  { key: 'config', label: 'Mod settings (config)', folder: 'config', on: true },
  { key: 'resourcepacks', label: 'Resource packs', folder: 'resourcepacks', on: true },
  { key: 'shaderpacks', label: 'Shader packs', folder: 'shaderpacks', on: true },
  { key: 'options', label: 'Game options (options.txt)', file: 'options.txt', on: true },
  { key: 'servers', label: 'Server list', file: 'servers.dat', on: true },
  { key: 'saves', label: 'Worlds', folder: 'saves', on: false },
];

/** Only these hosts may be named as downloads in a .mrpack (Modrinth's rule). */
const DOWNLOAD_HOSTS = new Set(['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com']);

/** A .zip holds at most 4 GB without ZIP64; a bigger export is refused with a hint. */
const MAX_BYTES = 0xffffffff - 64 * 1024 * 1024;

const isDir = (p) => {
  try {
    return fs.lstatSync(p).isDirectory();
  } catch {
    return false;
  }
};

/** Every file of one part: [{ rel, abs, size }] with rel using "/" (relative to the profile folder). */
function partFiles(root, part, instance) {
  const out = [];
  const add = (rel) => {
    const abs = path.join(root, rel);
    let st;
    try {
      st = fs.lstatSync(abs);
    } catch {
      return;
    }
    if (st.isFile()) out.push({ rel: rel.split(path.sep).join('/'), abs, size: st.size });
  };
  if (part.file) {
    if (!isPrivate(part.file)) add(part.file);
    return out;
  }
  const walk = (rel) => {
    let entries;
    try {
      entries = fs.readdirSync(path.join(root, rel), { withFileTypes: true });
    } catch {
      return;
    }
    for (const e of entries) {
      const r = path.join(rel, e.name);
      if (isPrivate(r) || e.isSymbolicLink()) continue;
      if (e.isDirectory()) walk(r);
      else if (e.isFile()) add(r);
    }
  };
  if (part.key === 'mods') {
    // only the mods that are on, top level; the Stellar jar is the launcher's own (the receiver's launcher adds it)
    let names = [];
    try {
      names = fs.readdirSync(path.join(root, 'mods'));
    } catch {
      return out;
    }
    const managed = instance.stellar || instance.addStellar;
    for (const n of names) {
      if (!/\.jar$/i.test(n) || isPrivate(n)) continue;
      if (managed && n === 'stellar-client.jar') continue;
      add(path.join('mods', n));
    }
    return out;
  }
  walk(part.folder);
  return out;
}

/** What each part holds, for the export window: [{ key, label, on, count, bytes }]. */
function summary(id) {
  const instance = instances.get(id);
  const root = instances.dir(id);
  return PARTS.map((p) => {
    const files = partFiles(root, p, instance);
    return { key: p.key, label: p.label, on: p.on, count: files.length, bytes: files.reduce((a, f) => a + f.size, 0) };
  });
}

/** Which parts to take: the picked keys, or the defaults. */
function pickParts(keys) {
  if (!Array.isArray(keys)) return PARTS.filter((p) => p.on);
  const want = new Set(keys.map(String));
  return PARTS.filter((p) => want.has(p.key));
}

const sha = (algo, buf) => crypto.createHash(algo).update(buf).digest('hex');

/**
 * Asks Modrinth which of these files it has (by SHA-1): { sha1: { url, sha512, size } } for the ones it has,
 * from one of the allowed hosts. Any failure (offline) gives {} and everything goes in the pack itself.
 */
async function lookUp(hashes, fetchFn = fetch, userAgent) {
  if (!hashes.length) return {};
  try {
    const res = await fetchFn(`${API}/version_files`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'User-Agent': userAgent || 'stellar-launcher' },
      body: JSON.stringify({ hashes, algorithm: 'sha1' }),
      signal: AbortSignal.timeout(20000),
    });
    if (!res.ok) return {};
    const data = await res.json();
    const out = {};
    for (const [hash, version] of Object.entries(data || {})) {
      const file = (version?.files || []).find((f) => f?.hashes?.sha1 === hash);
      if (!file || typeof file.url !== 'string') continue;
      let host;
      try {
        const u = new URL(file.url);
        if (u.protocol !== 'https:') continue;
        host = u.hostname;
      } catch {
        continue;
      }
      if (!DOWNLOAD_HOSTS.has(host) || !file.hashes?.sha512) continue;
      out[hash] = { url: file.url, sha512: file.hashes.sha512, size: file.size };
    }
    return out;
  } catch {
    return {};
  }
}

// ---------- a small streaming .zip writer (one file in memory at a time) ----------

const CRC_TABLE = (() => {
  const t = new Int32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[n] = c;
  }
  return t;
})();

function crc32(buf) {
  if (typeof zlib.crc32 === 'function') return zlib.crc32(buf) >>> 0;
  let c = -1;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  return (c ^ -1) >>> 0;
}

/** Already-compressed files are stored as they are. */
const STORED = /\.(zip|jar|png|jpe?g|webp|gif|ogg|mp3|mca|mcr|gz|xz|7z|rar|mrpack)$/i;

function dosTime(d) {
  const time = (d.getHours() << 11) | (d.getMinutes() << 5) | Math.floor(d.getSeconds() / 2);
  const date = ((Math.max(1980, d.getFullYear()) - 1980) << 9) | ((d.getMonth() + 1) << 5) | d.getDate();
  return { time, date };
}

class ZipWriter {
  constructor(fd) {
    this.fd = fd;
    this.offset = 0;
    this.entries = [];
    this.stamp = dosTime(new Date());
  }

  async write(buf) {
    let at = 0;
    while (at < buf.length) {
      const { bytesWritten } = await this.fd.write(buf, at, buf.length - at);
      at += bytesWritten;
    }
    this.offset += buf.length;
    if (this.offset > MAX_BYTES) throw new Error('This export is bigger than 4 GB. Leave out Worlds (or some of them) and try again.');
  }

  async add(name, data) {
    const nameBuf = Buffer.from(name, 'utf8');
    const crc = crc32(data);
    const store = STORED.test(name) || data.length < 64;
    const body = store ? data : zlib.deflateRawSync(data, { level: 6 });
    const method = store || body.length >= data.length ? 0 : 8;
    const out = method === 0 ? data : body;
    const head = Buffer.alloc(30);
    head.writeUInt32LE(0x04034b50, 0);
    head.writeUInt16LE(20, 4);
    head.writeUInt16LE(0x0800, 6); // UTF-8 names
    head.writeUInt16LE(method, 8);
    head.writeUInt16LE(this.stamp.time, 10);
    head.writeUInt16LE(this.stamp.date, 12);
    head.writeUInt32LE(crc, 14);
    head.writeUInt32LE(out.length, 18);
    head.writeUInt32LE(data.length, 22);
    head.writeUInt16LE(nameBuf.length, 26);
    head.writeUInt16LE(0, 28);
    const offset = this.offset;
    await this.write(head);
    await this.write(nameBuf);
    await this.write(out);
    this.entries.push({ nameBuf, crc, method, csize: out.length, size: data.length, offset });
  }

  async finish() {
    if (this.entries.length > 0xfffe) throw new Error('This export has too many files. Leave out Worlds (or some of them) and try again.');
    const start = this.offset;
    for (const e of this.entries) {
      const c = Buffer.alloc(46);
      c.writeUInt32LE(0x02014b50, 0);
      c.writeUInt16LE(20, 4);
      c.writeUInt16LE(20, 6);
      c.writeUInt16LE(0x0800, 8);
      c.writeUInt16LE(e.method, 10);
      c.writeUInt16LE(this.stamp.time, 12);
      c.writeUInt16LE(this.stamp.date, 14);
      c.writeUInt32LE(e.crc, 16);
      c.writeUInt32LE(e.csize, 20);
      c.writeUInt32LE(e.size, 24);
      c.writeUInt16LE(e.nameBuf.length, 28);
      c.writeUInt32LE(e.offset, 42);
      await this.write(c);
      await this.write(e.nameBuf);
    }
    const end = Buffer.alloc(22);
    end.writeUInt32LE(0x06054b50, 0);
    end.writeUInt16LE(this.entries.length, 8);
    end.writeUInt16LE(this.entries.length, 10);
    end.writeUInt32LE(this.offset - start, 12);
    end.writeUInt32LE(start, 16);
    await this.write(end);
  }
}

/**
 * Writes the profile to dest (.mrpack). parts: keys from PARTS (default: all but worlds). loaderVersion: the
 * Fabric Loader to name when the profile says "newest" (the caller looks it up). Returns
 * { file, bytes, linked, packed }: how many files are Modrinth links and how many are in the pack.
 */
async function exportProfile(id, dest, { parts, loaderVersion, fetchFn, userAgent, onProgress = () => {} } = {}) {
  const instance = instances.get(id);
  const root = instances.dir(id);
  const chosen = pickParts(parts);
  const files = chosen.flatMap((p) => (p.key === 'mods' && instance.loader !== 'fabric' ? [] : partFiles(root, p, instance)));
  const total = files.reduce((a, f) => a + f.size, 0);
  if (total > MAX_BYTES) throw new Error('This export is bigger than 4 GB. Leave out Worlds (or some of them) and try again.');

  // Mods and packs Modrinth has become links.
  onProgress({ stage: 'Checking Modrinth', done: 0, total: files.length });
  const linkable = files.filter((f) => /^(mods|resourcepacks|shaderpacks)\/[^/]+\.(jar|zip)$/i.test(f.rel));
  const hashOf = new Map();
  for (const f of linkable) {
    try {
      hashOf.set(f.rel, sha('sha1', await fs.promises.readFile(f.abs)));
    } catch {
      // unreadable: goes in the pack (and fails there with a clear error)
    }
  }
  const found = await lookUp([...new Set(hashOf.values())], fetchFn, userAgent);

  const index = {
    formatVersion: 1,
    game: 'minecraft',
    versionId: '1.0.0',
    name: instance.name,
    summary: 'A profile exported from Stellar Launcher',
    files: [],
    dependencies: { minecraft: instance.mcVersion },
  };
  if (instance.loader === 'fabric') {
    const lv = instance.loaderVersion || loaderVersion;
    if (!lv) throw new Error('Couldn\u2019t find which Fabric Loader to use. Check your internet connection and try again.');
    index.dependencies['fabric-loader'] = lv;
  }
  const packed = [];
  for (const f of files) {
    const hash = hashOf.get(f.rel);
    const link = hash && found[hash];
    if (link) {
      index.files.push({
        path: f.rel,
        hashes: { sha1: hash, sha512: link.sha512 },
        env: { client: 'required', server: 'unsupported' },
        downloads: [link.url],
        fileSize: f.size,
      });
    } else packed.push(f);
  }
  const stellar = {
    format: 1,
    addStellar: Boolean(instance.stellar || instance.addStellar),
    stellarOff: !instance.stellar && instance.addStellar === false, // turned off by the player, not just never played
    icon: typeof instance.icon === 'string' ? instance.icon : null,
  };

  const tmp = `${dest}.part`;
  const fd = await fs.promises.open(tmp, 'w');
  let ok = false;
  try {
    const zip = new ZipWriter(fd);
    await zip.add('modrinth.index.json', Buffer.from(JSON.stringify(index, null, 2)));
    await zip.add('stellar.json', Buffer.from(JSON.stringify(stellar, null, 2)));
    let done = 0;
    for (const f of packed) {
      await zip.add(`overrides/${f.rel}`, await fs.promises.readFile(f.abs));
      done++;
      if (done % 20 === 0 || done === packed.length) onProgress({ stage: 'Packing files', done, total: packed.length });
    }
    await zip.finish();
    ok = true;
  } finally {
    await fd.close();
    if (!ok) fs.rmSync(tmp, { force: true });
  }
  fs.renameSync(tmp, dest);
  return { file: dest, bytes: fs.statSync(dest).size, linked: index.files.length, packed: packed.length };
}

/** A file name for the save dialog: "My PvP.mrpack". */
function fileName(instance) {
  const base = String(instance?.name || 'Profile').replace(/[<>:"/\\|?*\u0000-\u001f]+/g, ' ').replace(/\s+/g, ' ').trim().replace(/[. ]+$/, '');
  return `${base || 'Profile'}.mrpack`;
}

module.exports = { PARTS, summary, exportProfile, fileName, _internal: { partFiles, lookUp, crc32, ZipWriter } };
