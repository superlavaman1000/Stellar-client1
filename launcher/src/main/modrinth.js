// Modrinth: search mods and modpacks, and install them (with required dependencies) into instances.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const { fetchJson, downloadFile, downloadAll, USER_AGENT } = require('./download');

const API = 'https://api.modrinth.com/v2';

const q = (value) => encodeURIComponent(JSON.stringify(value));

/**
 * Search Modrinth. type: "mod" | "modpack" | "resourcepack" | "shader". Mods, resource packs and shaders
 * are filtered to the instance's Minecraft version; shaders to ones that run on Iris.
 */
async function search({ query = '', type = 'mod', mcVersion, loader, offset = 0, sort = 'relevance' }) {
  const facets = [[`project_type:${type}`]];
  if (type === 'mod') {
    if (loader === 'fabric') facets.push(['categories:fabric']);
    if (mcVersion) facets.push([`versions:${mcVersion}`]);
  } else if (type === 'resourcepack') {
    if (mcVersion) facets.push([`versions:${mcVersion}`]);
  } else if (type === 'shader') {
    facets.push(['categories:iris']);
    if (mcVersion) facets.push([`versions:${mcVersion}`]);
  } else {
    facets.push(['categories:fabric']);
  }
  const url = `${API}/search?query=${encodeURIComponent(query)}&facets=${q(facets)}&limit=20&offset=${offset}&index=${encodeURIComponent(sort)}`;
  const res = await fetchJson(url);
  return {
    total: res.total_hits,
    hits: res.hits.map((h) => ({
      id: h.project_id,
      slug: h.slug,
      title: h.title,
      description: h.description,
      author: h.author,
      icon: h.icon_url || null,
      downloads: h.downloads,
      categories: h.display_categories || h.categories || [],
      versions: h.versions || [],
    })),
  };
}

async function compatibleVersions(projectId, mcVersion, loader) {
  const params = [];
  if (loader) params.push(`loaders=${q([loader])}`);
  if (mcVersion) params.push(`game_versions=${q([mcVersion])}`);
  return fetchJson(`${API}/project/${encodeURIComponent(projectId)}/version?${params.join('&')}`);
}

function primaryFile(version) {
  return version.files.find((f) => f.primary) || version.files[0];
}

function safeFileName(name) {
  const base = path.basename(String(name));
  if (!base || base.startsWith('.') || /[\\/:*?"<>|]/.test(base)) throw new Error(`Unsafe file name: ${name}`);
  return base;
}

/**
 * Installs the newest compatible version of a mod into an instance, plus any required dependencies.
 * Returns the list of mods that were added.
 */
async function installMod(instanceId, projectId, onProgress = () => {}) {
  const instance = instances.get(instanceId);
  if (instance.loader !== 'fabric') throw new Error('Mods need a Fabric instance');
  const modsDir = path.join(instances.dir(instanceId), 'mods');
  fs.mkdirSync(modsDir, { recursive: true });

  const installed = { ...(instance.mods || {}) };
  const added = [];
  // Everything is looked up before anything is downloaded: a mod whose dependency has no build for this
  // version must not end up in the folder without it (the game wouldn't start).
  const picked = [];
  const queue = [{ ref: projectId, root: true }];
  const visited = new Set();

  while (queue.length) {
    const { ref, root } = queue.shift();
    // Look the project up first: `ref` may be a slug ("sodium") or an ID, and IDs are what we store.
    const project = await fetchJson(`${API}/project/${encodeURIComponent(ref)}`);
    const id = project.id;
    if (visited.has(id)) continue;
    visited.add(id);
    if (installed[id] && !root) continue; // dependency already there

    const versions = await compatibleVersions(id, instance.mcVersion, instance.loader);
    if (!versions.length) {
      throw new Error(`${project.title} has no version for Fabric ${instance.mcVersion}`);
    }
    const version = versions[0];
    const file = primaryFile(version);
    picked.push({ id, project, version, file, filename: safeFileName(file.filename) });

    for (const dep of version.dependencies || []) {
      if (dep.dependency_type === 'required' && dep.project_id) queue.push({ ref: dep.project_id, root: false });
    }
  }

  // What a mod needs first, the mod itself last: a download that fails leaves no mod without what it needs.
  for (const { id, project, version, file, filename } of picked.reverse()) {
    onProgress(`Downloading ${filename}`);

    // Replace an older file of the same mod.
    if (installed[id]?.filename && installed[id].filename !== filename) {
      fs.rmSync(path.join(modsDir, installed[id].filename), { force: true });
    }
    await downloadFile({ url: file.url, path: path.join(modsDir, filename), sha1: file.hashes?.sha1, size: file.size });

    installed[id] = {
      projectId: id,
      slug: project.slug,
      versionId: version.id,
      versionNumber: version.version_number,
      filename,
      title: project.title,
      icon: project.icon_url || null,
    };
    added.push(installed[id]);
    instances.update(instanceId, { mods: installed });
  }
  return added.reverse();
}

function removeMod(instanceId, projectId) {
  const instance = instances.get(instanceId);
  const mods = { ...(instance.mods || {}) };
  const mod = mods[projectId];
  if (mod?.filename) {
    // The jar, or the same jar renamed while the mod is turned off.
    const jar = path.join(instances.dir(instanceId), 'mods', safeFileName(mod.filename));
    fs.rmSync(jar, { force: true });
    fs.rmSync(`${jar}.disabled`, { force: true });
  }
  delete mods[projectId];
  instances.update(instanceId, { mods });
}

const modsDirOf = (instanceId) => path.join(instances.dir(instanceId), 'mods');

/**
 * Mods in the instance: ones installed from Modrinth plus any jars dropped into the mods folder.
 * A disabled mod is the same jar renamed to "<name>.jar.disabled"; filename is always the ".jar" name.
 */
function listMods(instanceId) {
  const instance = instances.get(instanceId);
  let files = [];
  try {
    files = fs.readdirSync(modsDirOf(instanceId)).filter((f) => f.endsWith('.jar') || f.endsWith('.jar.disabled'));
  } catch {
    // no mods folder yet
  }
  const byBase = new Map(files.map((f) => [f.replace(/\.disabled$/, ''), f]));
  const tracked = Object.values(instance.mods || {});
  const trackedFiles = new Set(tracked.map((m) => m.filename));
  const list = [];
  for (const m of tracked) {
    if (byBase.has(m.filename)) list.push({ ...m, enabled: !byBase.get(m.filename).endsWith('.disabled') });
  }
  for (const [base, actual] of byBase) {
    if (!trackedFiles.has(base)) {
      list.push({ projectId: null, filename: base, title: base.replace(/\.jar$/, ''), enabled: !actual.endsWith('.disabled') });
    }
  }
  return list;
}

/** Turns a mod on or off by renaming its jar, so nothing is deleted. */
function setModEnabled(instanceId, filename, enabled) {
  const base = safeFileName(String(filename).replace(/\.disabled$/, ''));
  const on = path.join(modsDirOf(instanceId), base);
  const off = on + '.disabled';
  if (enabled && fs.existsSync(off)) fs.renameSync(off, on);
  if (!enabled && fs.existsSync(on)) fs.renameSync(on, off);
}

function sha1File(file) {
  return crypto.createHash('sha1').update(fs.readFileSync(file)).digest('hex');
}

/**
 * Asks Modrinth for newer versions of every jar in the mods folder (matched by file hash, so jars added
 * by hand are found too). Returns one entry per mod that has an update.
 */
async function checkUpdates(instanceId) {
  const instance = instances.get(instanceId);
  const dir = modsDirOf(instanceId);
  const byHash = {};
  for (const m of listMods(instanceId)) {
    if ((instance.stellar || instance.addStellar) && m.filename === 'stellar-client.jar') continue; // the launcher keeps this one current
    try {
      byHash[sha1File(path.join(dir, m.enabled ? m.filename : m.filename + '.disabled'))] = m;
    } catch {
      // unreadable jar: skip
    }
  }
  const hashes = Object.keys(byHash);
  if (!hashes.length) return [];
  const res = await fetch(`${API}/version_files/update`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', 'User-Agent': USER_AGENT },
    body: JSON.stringify({ hashes, algorithm: 'sha1', loaders: [instance.loader], game_versions: [instance.mcVersion] }),
  });
  if (!res.ok) {
    const err = new Error(`Modrinth update check failed (HTTP ${res.status})`);
    err.status = res.status;
    throw err;
  }
  const latest = await res.json();
  const updates = [];
  for (const [hash, version] of Object.entries(latest)) {
    const file = primaryFile(version);
    const mod = byHash[hash];
    if (!file || !mod || file.hashes?.sha1 === hash) continue;
    updates.push({
      filename: mod.filename,
      title: mod.title,
      from: mod.versionNumber || mod.filename,
      to: version.version_number,
      versionId: version.id,
      url: file.url,
      sha1: file.hashes?.sha1,
      size: file.size,
      newFilename: safeFileName(file.filename),
    });
  }
  return updates;
}

/** Downloads the given updates, replacing the old jars. A disabled mod stays disabled. */
async function applyUpdates(instanceId, updates, onProgress = () => {}) {
  const dir = modsDirOf(instanceId);
  let done = 0;
  for (const u of updates) {
    onProgress({ stage: `Updating ${u.title}`, done, total: updates.length });
    const oldBase = safeFileName(u.filename);
    const wasEnabled = fs.existsSync(path.join(dir, oldBase));
    const suffix = wasEnabled ? '' : '.disabled';
    await downloadFile({ url: u.url, path: path.join(dir, u.newFilename + suffix), sha1: u.sha1, size: u.size });
    if (u.newFilename !== oldBase) fs.rmSync(path.join(dir, oldBase + suffix), { force: true });

    const instance = instances.get(instanceId);
    const mods = { ...(instance.mods || {}) };
    const entry = Object.values(mods).find((m) => m.filename === oldBase);
    if (entry) {
      mods[entry.projectId] = { ...entry, filename: u.newFilename, versionId: u.versionId, versionNumber: u.to };
      instances.update(instanceId, { mods });
    }
    done++;
  }
  onProgress({ stage: 'Up to date', done, total: updates.length });
  return done;
}

/**
 * Puts one exact Modrinth version of a mod into an instance (the mod check, modcheck.js, picks which one).
 * spec: { projectId, slug, title, icon, versionId, versionNumber, url, sha1, size, filename, file?, cacheFile? }.
 * The jar must match Modrinth's sha1; a copy the mod check already downloaded (cacheFile) is used when it
 * does. The jar it replaces (spec.file, or one with the same name) moves into `backup`, never deleted.
 */
async function installVersion(instanceId, spec, backup) {
  const instance = instances.get(instanceId);
  if (instance.loader !== 'fabric') throw new Error('Mods need a Fabric instance');
  if (!/^https:\/\/cdn\.modrinth\.com\//.test(String(spec.url || ''))) throw new Error('That download is not from Modrinth');
  if (!/^[0-9a-f]{40}$/.test(String(spec.sha1 || ''))) throw new Error('That download has no checksum');
  const dir = modsDirOf(instanceId);
  fs.mkdirSync(dir, { recursive: true });
  const filename = safeFileName(spec.filename);
  const dest = path.join(dir, filename);
  const tmp = `${dest}.stellar-new`;
  fs.rmSync(tmp, { force: true });
  let ready = false;
  if (spec.cacheFile && fs.existsSync(spec.cacheFile)) {
    const buf = fs.readFileSync(spec.cacheFile);
    if (crypto.createHash('sha1').update(buf).digest('hex') === spec.sha1) {
      fs.writeFileSync(tmp, buf);
      ready = true;
    }
  }
  if (!ready) await downloadFile({ url: spec.url, path: tmp, sha1: spec.sha1, size: spec.size });

  const old = spec.file ? safeFileName(spec.file) : null;
  const moveAside = (name) => {
    const file = path.join(dir, name);
    if (!fs.existsSync(file)) return;
    fs.mkdirSync(backup, { recursive: true });
    fs.renameSync(file, path.join(backup, name));
  };
  for (const name of new Set([old, filename, `${filename}.disabled`].filter(Boolean))) moveAside(name);
  fs.renameSync(tmp, dest);

  const mods = { ...(instances.get(instanceId).mods || {}) };
  for (const [key, m] of Object.entries(mods)) {
    if (m.filename === old || m.filename === filename) delete mods[key];
  }
  mods[spec.projectId] = {
    projectId: spec.projectId,
    slug: spec.slug || null,
    versionId: spec.versionId,
    versionNumber: spec.versionNumber,
    filename,
    title: spec.title || filename,
    icon: spec.icon || null,
  };
  instances.update(instanceId, { mods });
  return mods[spec.projectId];
}

const PACKS = {
  resourcepack: { folder: 'resourcepacks', loaders: ['minecraft'], name: 'resource pack' },
  shader: { folder: 'shaderpacks', loaders: ['iris'], name: 'shader pack' },
};

/**
 * Installs a resource pack or shader pack into an instance. Shaders also install Iris (and through it
 * Sodium) if the instance doesn't have it yet. Packs made for another Minecraft version are used when
 * none lists this one, since packs usually keep working across versions.
 */
async function installPack(instanceId, projectId, kind, onProgress = () => {}) {
  const spec = PACKS[kind];
  if (!spec) throw new Error(`Unknown pack type: ${kind}`);
  const instance = instances.get(instanceId);
  if (kind === 'shader' && instance.loader !== 'fabric') throw new Error('Shaders need a Fabric instance');

  const project = await fetchJson(`${API}/project/${encodeURIComponent(projectId)}`);
  let versions = await compatibleVersions(project.id, instance.mcVersion, spec.loaders[0]);
  let otherVersion = false;
  if (!versions.length) {
    versions = await compatibleVersions(project.id, null, spec.loaders[0]);
    otherVersion = true;
  }
  if (!versions.length) throw new Error(`${project.title} has no ${spec.name} for this setup`);
  const version = versions[0];
  const file = primaryFile(version);
  const filename = safeFileName(file.filename);

  const addedMods = [];
  if (kind === 'shader') {
    const hasIris = Object.values(instance.mods || {}).some((m) => m.slug === 'iris');
    if (!hasIris) {
      onProgress('Installing Iris for shaders');
      try {
        addedMods.push(...(await installMod(instanceId, 'iris', onProgress)));
      } catch {
        throw new Error(`Shaders need Iris, and Iris has no version for Minecraft ${instance.mcVersion} yet`);
      }
    }
  }

  const dir = path.join(instances.dir(instanceId), spec.folder);
  fs.mkdirSync(dir, { recursive: true });
  const packs = { ...(instances.get(instanceId).packs || {}) };
  if (packs[project.id]?.filename && packs[project.id].filename !== filename) {
    fs.rmSync(path.join(dir, safeFileName(packs[project.id].filename)), { force: true });
  }
  onProgress(`Downloading ${filename}`);
  await downloadFile({ url: file.url, path: path.join(dir, filename), sha1: file.hashes?.sha1, size: file.size });
  packs[project.id] = { projectId: project.id, kind, filename, title: project.title, icon: project.icon_url || null, versionNumber: version.version_number };
  instances.update(instanceId, { packs });
  return { title: project.title, kind, otherVersion, gameVersions: version.game_versions || [], addedMods: addedMods.map((m) => m.title) };
}

/** Creates a new instance from a Modrinth modpack (.mrpack). */
async function installModpack(projectId, onProgress = () => {}) {
  const project = await fetchJson(`${API}/project/${encodeURIComponent(projectId)}`);
  const versions = await compatibleVersions(projectId, null, 'fabric');
  if (!versions.length) throw new Error(`${project.title} has no Fabric version`);
  const version = versions[0];
  const file = primaryFile(version);

  onProgress({ stage: 'Downloading modpack', done: 0, total: 1 });
  const res = await fetch(file.url, { headers: { 'User-Agent': USER_AGENT } });
  if (!res.ok) {
    const err = new Error(`HTTP ${res.status} downloading ${file.filename}`);
    err.status = res.status;
    throw err;
  }
  const zip = new AdmZip(Buffer.from(await res.arrayBuffer()));
  const indexEntry = zip.getEntry('modrinth.index.json');
  if (!indexEntry) throw new Error('This modpack file is missing modrinth.index.json');
  const index = JSON.parse(indexEntry.getData().toString('utf8'));

  const mcVersion = index.dependencies?.minecraft;
  const loaderVersion = index.dependencies?.['fabric-loader'];
  if (!mcVersion || !loaderVersion) throw new Error('Only Fabric modpacks are supported for now');

  const instance = instances.create({ name: project.title, mcVersion, loader: 'fabric' });
  instances.update(instance.id, { loaderVersion, modpack: { projectId, versionId: version.id, title: project.title, icon: project.icon_url || null } });
  const root = instances.dir(instance.id);

  try {
    const inside = (rel) => {
      const dest = path.resolve(root, rel);
      if (!dest.startsWith(path.resolve(root) + path.sep)) throw new Error(`Modpack path escapes the instance: ${rel}`);
      return dest;
    };

    const tasks = index.files
      .filter((f) => f.env?.client !== 'unsupported')
      .map((f) => ({ url: f.downloads[0], path: inside(f.path), sha1: f.hashes?.sha1, size: f.fileSize }));
    await downloadAll(tasks, (done, total) => onProgress({ stage: 'Downloading mods', done, total }), 8);

    onProgress({ stage: 'Copying configs', done: 0, total: 1 });
    for (const entry of zip.getEntries()) {
      if (entry.isDirectory) continue;
      const match = entry.entryName.match(/^(overrides|client-overrides)\/(.+)$/);
      if (!match) continue;
      const dest = inside(match[2]);
      fs.mkdirSync(path.dirname(dest), { recursive: true });
      fs.writeFileSync(dest, entry.getData());
    }
  } catch (err) {
    instances.remove(instance.id);
    throw err;
  }
  return instances.get(instance.id);
}

module.exports = { search, installPack, installMod, installVersion, removeMod, listMods, setModEnabled, checkUpdates, applyUpdates, installModpack, compatibleVersions, safeFileName };
