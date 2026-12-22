// "Import instance": brings an instance from another launcher (Prism Launcher, MultiMC, CurseForge, the Modrinth
// App, the Minecraft Launcher) or another Stellar Launcher into a new instance here.
//
// It only ever copies. The other launcher's folder is read, never moved, renamed or changed. What is copied: mods,
// config, saves (worlds), resource packs, shader packs, options.txt and servers.dat. Account and login files are
// never copied, wherever they sit (Essential's or the In-Game Account Switcher's account files, launcher_accounts,
// anything named like a token, credential, password or secret): see isPrivate.
//
// The Minecraft version and loader come from the other launcher's own instance file. Fabric instances stay Fabric.
// Forge, NeoForge and Quilt instances come in as vanilla without their mods and config (those mods can't run
// here); their worlds, packs and options still come along.
const fs = require('fs');
const os = require('os');
const path = require('path');
const AdmZip = require('adm-zip');
const instances = require('./instances');

const SOURCES = {
  prism: 'Prism Launcher',
  multimc: 'MultiMC',
  curseforge: 'CurseForge',
  modrinth: 'Modrinth App',
  vanilla: 'Minecraft Launcher',
  stellar: 'Stellar Launcher',
  mrpack: 'Modpack file',
  folder: 'Folder',
};

/** What comes along: folders, then single files. */
const FOLDERS = ['mods', 'config', 'saves', 'resourcepacks', 'shaderpacks'];
const FILES = ['options.txt', 'servers.dat'];
/** Folders that only Fabric (or a loader like it) can use: left out when the instance comes in as vanilla. */
const MOD_FOLDERS = new Set(['mods', 'config']);

/**
 * Account and login files, never copied: any file or folder whose name says account, credential, token, secret,
 * password or session, the In-Game Account Switcher's folders (_IAS_...), .env files, accounts.dat, the Minecraft
 * Launcher's account files, and key files.
 */
const PRIVATE = [
  /account/i,
  /credential/i,
  /token/i,
  /secret/i,
  /password/i,
  /passwd/i,
  /session/i,
  /^_?ias_/i,
  /^\.env/i,
  /^launcher_msa/i,
  /^msa_/i,
  /\.(pem|key|p12|pfx|jks|keystore)$/i,
];

/** Exact account file names, also left out inside worlds and packs (where names are the player's own words). */
const PRIVATE_EXACT = [/^\.env/i, /^accounts\.dat$/i, /^_?ias_/i, /^launcher_(accounts|msa)/i, /^msa_/i, /\.(pem|key|p12|pfx|jks|keystore)$/i];
/** Folders whose names are the player's (a world called "Secret Base"): only exact account file names count there. */
const OWN_NAMES = new Set(['saves', 'resourcepacks', 'shaderpacks']);

/** Is this path (relative to the game folder) an account or login file, or inside such a folder? */
function isPrivate(relPath) {
  const parts = String(relPath).split(/[\\/]+/).filter(Boolean);
  const rules = OWN_NAMES.has((parts[0] || '').toLowerCase()) ? PRIVATE_EXACT : PRIVATE;
  return parts.some((part) => rules.some((re) => re.test(part)));
}

// ---------- where other launchers keep instances ----------

/** The usual folders of other launchers on this PC. env: for tests (APPDATA, USERPROFILE, HOME). */
function places(env = process.env, platform = process.platform) {
  const home = env.USERPROFILE || env.HOME || os.homedir();
  const appData = env.APPDATA || (platform === 'darwin' ? path.join(home, 'Library', 'Application Support') : path.join(home, 'AppData', 'Roaming'));
  const list = [
    { kind: 'prism', dir: path.join(appData, 'PrismLauncher', 'instances') },
    { kind: 'curseforge', dir: path.join(home, 'curseforge', 'minecraft', 'Instances') },
    { kind: 'modrinth', dir: path.join(appData, 'ModrinthApp', 'profiles') },
    { kind: 'modrinth', dir: path.join(appData, 'com.modrinth.theseus', 'profiles') },
    { kind: 'vanilla', dir: path.join(appData, platform === 'darwin' ? 'minecraft' : '.minecraft') },
  ];
  if (platform === 'linux') {
    const data = env.XDG_DATA_HOME || path.join(home, '.local', 'share');
    list.push({ kind: 'prism', dir: path.join(data, 'PrismLauncher', 'instances') });
    list.push({ kind: 'modrinth', dir: path.join(data, 'ModrinthApp', 'profiles') });
    list.push({ kind: 'vanilla', dir: path.join(home, '.minecraft') });
  }
  return list;
}

const isDir = (p) => {
  try {
    return fs.lstatSync(p).isDirectory();
  } catch {
    return false;
  }
};
const isFile = (p) => {
  try {
    return fs.lstatSync(p).isFile();
  } catch {
    return false;
  }
};
const readJson = (p) => {
  try {
    return JSON.parse(fs.readFileSync(p, 'utf8').replace(/^\uFEFF/, ''));
  } catch {
    return null;
  }
};
const subdirs = (dir) => {
  try {
    return fs
      .readdirSync(dir, { withFileTypes: true })
      .filter((e) => e.isDirectory() && !e.name.startsWith('.') && !isPrivate(e.name))
      .map((e) => path.join(dir, e.name));
  } catch {
    return [];
  }
};

/** Reads key=value lines (Prism's and MultiMC's instance.cfg). */
function readIni(file) {
  const out = {};
  try {
    for (const line of fs.readFileSync(file, 'utf8').split(/\r?\n/)) {
      const m = /^\s*([^=#;[\]]+?)\s*=\s*(.*)$/.exec(line);
      if (m) out[m[1]] = m[2].trim();
    }
  } catch {
    // no file
  }
  return out;
}

/** "fabric", "forge", "neoforge", "quilt" or "vanilla", from any launcher's way of naming it. */
function normalizeLoader(value) {
  const v = String(value || '').toLowerCase();
  if (v.includes('neoforge') || v.includes('neoforged')) return 'neoforge';
  if (v.includes('quilt')) return 'quilt';
  if (v.includes('fabric')) return 'fabric';
  if (v.includes('forge')) return 'forge';
  return 'vanilla';
}

/** Only version ids that look like Minecraft's ("1.21.4", "26.3", "24w14a", "1.21-pre1"). */
function cleanVersion(v) {
  const s = String(v || '').trim();
  return /^[0-9][0-9a-z.\-_+ ]{0,31}$/i.test(s) ? s : null;
}

/** "Loading Minecraft 1.21.4 with Fabric Loader 0.16.10" in the last game log, when nothing else says it. */
function versionFromLog(gameDir) {
  const file = path.join(gameDir, 'logs', 'latest.log');
  let text = '';
  try {
    const fd = fs.openSync(file, 'r');
    const buf = Buffer.alloc(64 * 1024);
    const n = fs.readSync(fd, buf, 0, buf.length, 0);
    fs.closeSync(fd);
    text = buf.toString('utf8', 0, n);
  } catch {
    return null;
  }
  const fabric = /Loading Minecraft (\S+) with Fabric Loader (\S+)/.exec(text);
  if (fabric) return { mcVersion: cleanVersion(fabric[1]), loader: 'fabric', loaderVersion: cleanVersion(fabric[2]) };
  const quilt = /Loading Minecraft (\S+) with Quilt Loader (\S+)/.exec(text);
  if (quilt) return { mcVersion: cleanVersion(quilt[1]), loader: 'quilt', loaderVersion: null };
  return null;
}

/**
 * When no instance file says the loader: what the mod jars are made for (fabric.mod.json, quilt.mod.json,
 * META-INF/mods.toml, META-INF/neoforge.mods.toml), from the first few jars. null when there are none.
 */
function loaderFromMods(gameDir) {
  let jars;
  try {
    jars = fs.readdirSync(path.join(gameDir, 'mods')).filter((n) => /\.jar$/i.test(n)).slice(0, 12);
  } catch {
    return null;
  }
  const votes = {};
  for (const name of jars) {
    try {
      const zip = new AdmZip(path.join(gameDir, 'mods', name));
      const has = (e) => Boolean(zip.getEntry(e));
      const kind = has('fabric.mod.json') ? 'fabric' : has('quilt.mod.json') ? 'quilt' : has('META-INF/neoforge.mods.toml') ? 'neoforge' : has('META-INF/mods.toml') ? 'forge' : null;
      if (kind) votes[kind] = (votes[kind] || 0) + 1;
    } catch {
      // not a readable jar
    }
  }
  const best = Object.entries(votes).sort((a, b) => b[1] - a[1])[0];
  return best ? best[0] : null;
}

/** How much of each kind is there, for the list ("12 mods, 3 worlds"). */
function contents(gameDir) {
  const count = (name, filter) => {
    try {
      return fs.readdirSync(path.join(gameDir, name), { withFileTypes: true }).filter(filter).length;
    } catch {
      return 0;
    }
  };
  return {
    mods: count('mods', (e) => e.isFile() && /\.jar$/i.test(e.name)),
    saves: count('saves', (e) => e.isDirectory()),
    resourcepacks: count('resourcepacks', (e) => e.isDirectory() || /\.zip$/i.test(e.name)),
    shaderpacks: count('shaderpacks', (e) => e.isDirectory() || /\.zip$/i.test(e.name)),
    config: isDir(path.join(gameDir, 'config')),
    options: isFile(path.join(gameDir, 'options.txt')),
  };
}

/** A found instance: what the list shows and what importInstance needs. */
function found(kind, name, gameDir, { mcVersion = null, loader = null, loaderVersion = null, source = gameDir, mods = null } = {}) {
  if (!mcVersion) {
    const fromLog = versionFromLog(gameDir);
    if (fromLog) ({ mcVersion, loader, loaderVersion } = { ...fromLog, loaderVersion: loaderVersion || fromLog.loaderVersion });
  }
  const what = contents(gameDir);
  // No launcher file says the loader (null): the mod jars tell.
  if (!loader) loader = (what.mods && loaderFromMods(gameDir)) || 'vanilla';
  const warnings = [];
  const keepsMods = loader === 'fabric';
  if (!keepsMods && loader !== 'vanilla' && (what.mods || what.config)) {
    warnings.push(`${loaderName(loader)} mods can't run here, so it comes in as vanilla without its mods and config. Worlds, packs and options come along.`);
  }
  if (loader === 'vanilla' && what.mods) warnings.push('Its mods are left out: they aren\u2019t made for Fabric.');
  if (!mcVersion) warnings.push('Pick its Minecraft version: the other launcher doesn\u2019t say.');
  return {
    kind,
    from: SOURCES[kind] || kind,
    name: String(name || path.basename(gameDir)).trim().slice(0, 40) || 'Imported',
    source,
    gameDir,
    mcVersion: cleanVersion(mcVersion),
    loader,
    loaderVersion: loader === 'fabric' ? cleanVersion(loaderVersion) : null,
    contents: what,
    warnings,
    mods,
  };
}

function loaderName(loader) {
  return { forge: 'Forge', neoforge: 'NeoForge', quilt: 'Quilt', fabric: 'Fabric' }[loader] || 'Vanilla';
}

// ---------- each launcher's instance format ----------

/** Prism Launcher / MultiMC: instance.cfg (name) and mmc-pack.json (components); the game in .minecraft/ or minecraft/. */
function readMultiMc(dir, kind) {
  const pack = readJson(path.join(dir, 'mmc-pack.json'));
  const cfg = readIni(path.join(dir, 'instance.cfg'));
  if (!pack && !Object.keys(cfg).length) return null;
  const gameDir = ['.minecraft', 'minecraft'].map((d) => path.join(dir, d)).find(isDir) || path.join(dir, '.minecraft');
  const components = Array.isArray(pack?.components) ? pack.components : [];
  const version = (uid) => components.find((c) => c.uid === uid)?.version || null;
  let loader = 'vanilla';
  let loaderVersion = null;
  if (version('net.fabricmc.fabric-loader')) [loader, loaderVersion] = ['fabric', version('net.fabricmc.fabric-loader')];
  else if (version('org.quiltmc.quilt-loader')) loader = 'quilt';
  else if (version('net.neoforged')) loader = 'neoforge';
  else if (version('net.minecraftforge')) loader = 'forge';
  return found(kind, cfg.name || path.basename(dir), gameDir, { mcVersion: version('net.minecraft') || cfg.IntendedVersion, loader, loaderVersion, source: dir });
}

/** CurseForge: minecraftinstance.json; the instance folder is the game folder. */
function readCurseForge(dir) {
  const json = readJson(path.join(dir, 'minecraftinstance.json'));
  if (!json) return null;
  const base = json.baseModLoader || {};
  // baseModLoader.name: "fabric-0.16.10-1.21.4", "forge-47.2.0", "neoforge-21.1.80"; type 1 Forge, 4 Fabric, 5 Quilt, 6 NeoForge
  const byType = { 1: 'forge', 4: 'fabric', 5: 'quilt', 6: 'neoforge' }[base.type];
  const loader = base.name ? normalizeLoader(base.name) : byType || 'vanilla';
  let loaderVersion = null;
  if (loader === 'fabric') loaderVersion = /^fabric-([^-]+)/i.exec(base.name || '')?.[1] || base.forgeVersion || null;
  return found('curseforge', json.name || path.basename(dir), dir, { mcVersion: json.gameVersion || base.minecraftVersion, loader, loaderVersion });
}

/** Modrinth App: profile.json in older versions; newer ones keep it in a database, so the game log is asked. */
function readModrinth(dir) {
  const json = readJson(path.join(dir, 'profile.json'));
  const meta = json?.metadata || json || {};
  const loader = meta.loader ? normalizeLoader(meta.loader) : null;
  const loaderVersion = typeof meta.loader_version === 'string' ? meta.loader_version : meta.loader_version?.id || null;
  const looksLikeGame = json || isDir(path.join(dir, 'mods')) || isDir(path.join(dir, 'saves')) || isFile(path.join(dir, 'options.txt'));
  if (!looksLikeGame) return null;
  return found('modrinth', meta.name || path.basename(dir), dir, { mcVersion: meta.game_version || null, loader, loaderVersion });
}

/**
 * The Minecraft Launcher: each installation in launcher_profiles.json (only its name, version and game folder
 * are used). "fabric-loader-0.16.10-1.21.4" is Fabric; "1.21.4" is vanilla; the newest-release entries say no
 * version, so the player picks one.
 */
function readVanilla(dir) {
  const json = readJson(path.join(dir, 'launcher_profiles.json'));
  const out = [];
  const seen = new Set();
  for (const p of Object.values(json?.profiles || {})) {
    if (!p || typeof p !== 'object') continue;
    const gameDir = p.gameDir && path.isAbsolute(p.gameDir) ? p.gameDir : dir;
    const id = String(p.lastVersionId || '');
    if (!isDir(gameDir) || seen.has(`${gameDir}|${id}`)) continue;
    seen.add(`${gameDir}|${id}`);
    let mcVersion = null;
    let loader = 'vanilla';
    let loaderVersion = null;
    const fabric = /^fabric-loader-([^-]+)-(.+)$/.exec(id);
    const quilt = /^quilt-loader-([^-]+)-(.+)$/.exec(id);
    if (fabric) [loader, loaderVersion, mcVersion] = ['fabric', fabric[1], fabric[2]];
    else if (quilt) [loader, mcVersion] = ['quilt', quilt[2]];
    else if (/forge/i.test(id)) [loader, mcVersion] = [normalizeLoader(id), /^(\d+\.\d+(?:\.\d+)?)/.exec(id)?.[1] || null];
    else if (id && !/^latest-/.test(id)) mcVersion = id;
    const name = p.name || (p.type === 'latest-release' ? 'Latest release' : p.type === 'latest-snapshot' ? 'Latest snapshot' : id) || 'Minecraft';
    const item = found('vanilla', name, gameDir, { mcVersion, loader, loaderVersion, source: gameDir });
    // Installations sharing .minecraft all show the same mods folder: say which one it is.
    item.detail = gameDir === dir ? '.minecraft' : gameDir;
    out.push(item);
  }
  if (!out.length && (isDir(path.join(dir, 'saves')) || isDir(path.join(dir, 'mods')))) out.push(found('vanilla', 'Minecraft', dir));
  return out;
}

/** Another Stellar Launcher's instance folder: instance.json with its version and loader; the game is in the same folder. */
function readStellar(dir) {
  const json = readJson(path.join(dir, 'instance.json'));
  if (!json || !json.mcVersion) return null;
  const loader = json.loader === 'fabric' ? 'fabric' : 'vanilla';
  return found('stellar', json.name, dir, { mcVersion: json.mcVersion, loader, loaderVersion: json.loaderVersion, mods: json.mods && typeof json.mods === 'object' ? json.mods : null });
}

/** Whatever this folder is: an instance of any launcher above, or a plain game folder. Returns a list (the Minecraft Launcher can have several). */
function readFolder(dir, hint) {
  if (!isDir(dir)) return [];
  if (hint === 'vanilla' || isFile(path.join(dir, 'launcher_profiles.json'))) return readVanilla(dir);
  if (isFile(path.join(dir, 'mmc-pack.json')) || isFile(path.join(dir, 'instance.cfg'))) {
    const one = readMultiMc(dir, hint === 'multimc' ? 'multimc' : hint === 'prism' ? 'prism' : 'prism');
    return one ? [one] : [];
  }
  if (isFile(path.join(dir, 'minecraftinstance.json'))) return [readCurseForge(dir)].filter(Boolean);
  if (isFile(path.join(dir, 'instance.json'))) return [readStellar(dir)].filter(Boolean);
  if (hint === 'modrinth' || isFile(path.join(dir, 'profile.json'))) return [readModrinth(dir)].filter(Boolean);
  // A folder of instances (MultiMC's instances folder, picked by hand)
  const inside = subdirs(dir).flatMap((d) => (isFile(path.join(d, 'instance.cfg')) || isFile(path.join(d, 'mmc-pack.json')) ? readFolder(d, hint) : []));
  if (inside.length) return inside;
  // a plain game folder
  if (['mods', 'saves', 'resourcepacks'].some((d) => isDir(path.join(dir, d))) || isFile(path.join(dir, 'options.txt'))) {
    const nested = ['.minecraft', 'minecraft'].map((d) => path.join(dir, d)).find(isDir);
    return [found('folder', path.basename(dir), nested || dir)];
  }
  return [];
}

/** Every instance in the other launchers' usual folders. */
function detect(env = process.env, platform = process.platform) {
  const out = [];
  for (const place of places(env, platform)) {
    if (!isDir(place.dir)) continue;
    if (place.kind === 'vanilla') out.push(...readVanilla(place.dir));
    else for (const d of subdirs(place.dir)) out.push(...readFolder(d, place.kind));
  }
  const seen = new Set();
  return out.filter((x) => {
    const key = `${path.resolve(x.source)}|${x.name}|${x.mcVersion}`;
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

// ---------- copying ----------

/** Every file to copy (relative to the game folder), leaving out account files, links and what the loader can't use. */
function plan(gameDir, { withMods }) {
  const files = [];
  let skipped = 0;
  const walk = (rel) => {
    let entries;
    try {
      entries = fs.readdirSync(path.join(gameDir, rel), { withFileTypes: true });
    } catch {
      return;
    }
    for (const e of entries) {
      const r = path.join(rel, e.name);
      if (isPrivate(r)) {
        skipped++;
        continue;
      }
      if (e.isSymbolicLink()) continue;
      if (e.isDirectory()) walk(r);
      else if (e.isFile()) files.push(r);
    }
  };
  for (const folder of FOLDERS) {
    if (!withMods && MOD_FOLDERS.has(folder)) continue;
    if (isDir(path.join(gameDir, folder))) walk(folder);
  }
  for (const f of FILES) if (isFile(path.join(gameDir, f))) files.push(f);
  return { files, skipped };
}

/**
 * Makes a new instance from a found one (detect / readFolder), copying its files in. mcVersion: the player's
 * pick when the other launcher didn't say. Never changes the source. A failed copy removes the half-made instance.
 */
async function importInstance(item, { name, mcVersion, onProgress = () => {} } = {}) {
  if (!item || !item.gameDir || !isDir(item.gameDir)) throw new Error('That instance folder is gone');
  const version = cleanVersion(mcVersion) || item.mcVersion;
  if (!version) throw new Error('Pick a Minecraft version for this instance');
  const fabric = item.loader === 'fabric';
  const inst = instances.create({ name: name || item.name, mcVersion: version, loader: fabric ? 'fabric' : 'vanilla' });
  const dest = instances.dir(inst.id);
  try {
    const { files, skipped } = plan(item.gameDir, { withMods: fabric });
    const total = files.length;
    let done = 0;
    onProgress({ stage: 'Copying files', done, total });
    for (const rel of files) {
      const to = path.join(dest, rel);
      if (!path.resolve(to).startsWith(path.resolve(dest) + path.sep)) continue;
      await fs.promises.mkdir(path.dirname(to), { recursive: true });
      await fs.promises.copyFile(path.join(item.gameDir, rel), to, fs.constants.COPYFILE_EXCL);
      done++;
      if (done % 25 === 0 || done === total) onProgress({ stage: 'Copying files', done, total });
    }
    // A .mrpack's mods and packs that live on Modrinth: downloaded now, checked against their hashes.
    const downloads = (item.downloads || []).filter((d) => fabric || !/^(mods|config)\//.test(d.path));
    if (downloads.length) {
      const { downloadAll } = require('./download');
      const tasks = downloads.map((d) => ({ url: d.url, path: path.join(dest, ...d.path.split('/')), sha1: d.sha1, size: d.size }));
      onProgress({ stage: 'Downloading mods', done: 0, total: tasks.length });
      await downloadAll(tasks, (n, t) => onProgress({ stage: 'Downloading mods', done: n, total: t }), 8);
    }
    const fields = {
      loaderVersion: fabric ? item.loaderVersion || null : null,
      importedFrom: { kind: item.kind, from: item.from, at: Date.now() },
    };
    // From another Stellar Launcher: its Modrinth bookkeeping, for the mods that came along (updates keep working).
    if (fabric && item.mods) {
      const mods = {};
      for (const [id, m] of Object.entries(item.mods)) {
        if (m && typeof m.filename === 'string' && !isPrivate(m.filename) && fs.existsSync(path.join(dest, 'mods', path.basename(m.filename)))) mods[id] = m;
      }
      if (Object.keys(mods).length) fields.mods = mods;
    }
    // Downloaded from Modrinth: kept as Modrinth mods, so updates work (cdn.modrinth.com/data/<project>/versions/<version>/<file>).
    if (fabric && downloads.length) {
      const mods = { ...(fields.mods || {}) };
      for (const d of downloads) {
        const m = /^mods\/([^/]+\.jar)$/.exec(d.path);
        const u = /^https:\/\/cdn\.modrinth\.com\/data\/([A-Za-z0-9]+)\/versions\/([A-Za-z0-9]+)\//.exec(d.url);
        if (m && u) mods[u[1]] = { projectId: u[1], slug: null, versionId: u[2], versionNumber: null, filename: m[1], title: m[1].replace(/\.jar$/i, ''), icon: null };
      }
      if (Object.keys(mods).length) fields.mods = mods;
    }
    // A profile exported from Stellar Launcher: Stellar Client on again, and its tile picture.
    if (item.extras?.addStellar && fabric) fields.addStellar = true;
    else if (item.extras?.stellarOff) fields.addStellar = false;
    instances.set(inst.id, fields);
    if (item.extras?.icon) {
      try {
        instances.setIcon(inst.id, item.extras.icon);
      } catch {
        // a picture that can't be used: the usual tile
      }
    }
    return { instance: instances.get(inst.id), copied: done, skippedPrivate: skipped, warnings: item.warnings || [] };
  } catch (err) {
    try {
      instances.remove(inst.id);
    } catch {
      // leave it; the player can delete it
    }
    throw err;
  }
}

/** Only these hosts may be named as downloads in a .mrpack (Modrinth's rule). */
const MRPACK_HOSTS = new Set(['cdn.modrinth.com', 'github.com', 'raw.githubusercontent.com', 'gitlab.com']);

/**
 * An unpacked .mrpack: modrinth.index.json (version, loader, files to download) and overrides/ (plus
 * client-overrides/, which wins) as the game folder. Downloads must be https from Modrinth's allowed hosts, land
 * inside the profile and carry a SHA-1; stellar.json (from Export profile) may turn Stellar Client on. null when
 * this isn't one.
 */
function readMrpack(tmp) {
  const index = readJson(path.join(tmp, 'modrinth.index.json'));
  if (!index || typeof index !== 'object' || index.game !== 'minecraft') return null;
  const deps = index.dependencies || {};
  const game = path.join(tmp, 'overrides');
  fs.mkdirSync(game, { recursive: true });
  const client = path.join(tmp, 'client-overrides');
  if (isDir(client)) fs.cpSync(client, game, { recursive: true, force: true });
  let loader = 'vanilla';
  let loaderVersion = null;
  if (deps['fabric-loader']) [loader, loaderVersion] = ['fabric', String(deps['fabric-loader'])];
  else if (deps['quilt-loader']) loader = 'quilt';
  else if (deps.neoforge) loader = 'neoforge';
  else if (deps.forge) loader = 'forge';
  const downloads = [];
  for (const f of Array.isArray(index.files) ? index.files : []) {
    if (!f || f.env?.client === 'unsupported') continue;
    const rel = String(f.path || '').replace(/\\/g, '/');
    if (!rel || rel.startsWith('/') || rel.split('/').some((p) => p === '..' || p === '') || /^[a-z]:/i.test(rel) || isPrivate(rel)) continue;
    const url = (Array.isArray(f.downloads) ? f.downloads : []).find((u) => {
      try {
        const x = new URL(u);
        return x.protocol === 'https:' && MRPACK_HOSTS.has(x.hostname);
      } catch {
        return false;
      }
    });
    const sha1 = f.hashes?.sha1;
    if (!url || !/^[0-9a-f]{40}$/i.test(String(sha1 || ''))) continue;
    downloads.push({ path: rel, url, sha1: String(sha1).toLowerCase(), size: Number(f.fileSize) || undefined });
  }
  const item = found('mrpack', index.name || 'Modpack', game, { mcVersion: deps.minecraft || null, loader, loaderVersion });
  // what the downloads add to the counts shown in the list
  const count = (re) => downloads.filter((d) => re.test(d.path)).length;
  item.contents.mods += count(/^mods\/[^/]+\.jar$/i);
  item.contents.resourcepacks += count(/^resourcepacks\/[^/]+$/i);
  item.contents.shaderpacks += count(/^shaderpacks\/[^/]+$/i);
  if (item.loader === 'fabric') item.warnings = item.warnings.filter((w) => !/^Its mods are left out/.test(w));
  item.downloads = downloads;
  const extras = readJson(path.join(tmp, 'stellar.json'));
  if (extras && typeof extras === 'object') {
    item.extras = {
      addStellar: extras.addStellar === true,
      stellarOff: extras.stellarOff === true,
      icon: typeof extras.icon === 'string' && extras.icon.length <= 400000 ? extras.icon : null,
    };
    item.stellarProfile = true;
  }
  return item;
}

/**
 * A zip from another Stellar Launcher (or any zipped instance): unpacked to a temp folder, read, and imported
 * from there. Paths that would leave the folder are refused. Returns what readFolder found, plus cleanup().
 */
function openZip(file) {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'stellar-import-'));
  const cleanup = () => fs.rmSync(tmp, { recursive: true, force: true });
  try {
    const zip = new AdmZip(file);
    for (const entry of zip.getEntries()) {
      const name = entry.entryName.replace(/\\/g, '/');
      // account files never even reach the temp folder (the copy step leaves out the rest, see plan)
      if (name.split('/').some((part) => PRIVATE_EXACT.some((re) => re.test(part)))) continue;
      const to = path.resolve(tmp, name);
      if (!to.startsWith(path.resolve(tmp) + path.sep)) throw new Error('This zip has paths outside its own folder');
      if (entry.isDirectory) fs.mkdirSync(to, { recursive: true });
      else {
        fs.mkdirSync(path.dirname(to), { recursive: true });
        fs.writeFileSync(to, entry.getData());
      }
    }
    // A .mrpack (Modrinth's modpack format, also what Export profile saves)
    const pack = readMrpack(tmp);
    if (pack) return { items: [pack], cleanup };
    // the instance may be one folder down
    let root = tmp;
    const top = fs.readdirSync(tmp);
    if (top.length === 1 && isDir(path.join(tmp, top[0]))) root = path.join(tmp, top[0]);
    const items = readFolder(root);
    if (!items.length) throw new Error('No Minecraft instance found in this zip');
    return { items, cleanup };
  } catch (err) {
    cleanup();
    throw err;
  }
}

// ---------- what the window sees ----------
// The window gets the found instances without their folders' contents and names one back by its key; it never
// hands the main process a path to copy from. A picked zip's temp folder lives until the next look or import.

let found_ = new Map();
let zipCleanups = [];

function forget() {
  for (const c of zipCleanups) c();
  zipCleanups = [];
  found_ = new Map();
}

/** Keeps the items for importByKey and returns what the window shows. */
function remember(items, cleanup) {
  if (cleanup) zipCleanups.push(cleanup);
  return items.map((item) => {
    const key = `i${found_.size + 1}-${Math.random().toString(36).slice(2, 8)}`;
    found_.set(key, item);
    const { mods, downloads, extras, ...shown } = item;
    return { key, ...shown, downloads: downloads ? downloads.length : 0, addStellar: Boolean(extras?.addStellar) };
  });
}

async function importByKey(key, options) {
  const item = found_.get(String(key));
  if (!item) throw new Error('Look for instances again: this list is out of date');
  return importInstance(item, options);
}

module.exports = { remember, forget, importByKey, SOURCES, FOLDERS, FILES, places, detect, readFolder, importInstance, openZip, isPrivate, normalizeLoader, _internal: { plan, versionFromLog } };
