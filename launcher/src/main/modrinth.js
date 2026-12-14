// Modrinth: search mods and modpacks, and install them (with required dependencies) into instances.
const fs = require('fs');
const path = require('path');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const { fetchJson, downloadFile, downloadAll } = require('./download');

const API = 'https://api.modrinth.com/v2';

const q = (value) => encodeURIComponent(JSON.stringify(value));

/** Search Modrinth. type: "mod" | "modpack". Mods are filtered to what fits the instance. */
async function search({ query = '', type = 'mod', mcVersion, loader, offset = 0, sort = 'relevance' }) {
  const facets = [[`project_type:${type}`]];
  if (type === 'mod') {
    if (loader === 'fabric') facets.push(['categories:fabric']);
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
    const filename = safeFileName(file.filename);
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

    for (const dep of version.dependencies || []) {
      if (dep.dependency_type === 'required' && dep.project_id) queue.push({ ref: dep.project_id, root: false });
    }
  }

  instances.update(instanceId, { mods: installed });
  return added;
}

function removeMod(instanceId, projectId) {
  const instance = instances.get(instanceId);
  const mods = { ...(instance.mods || {}) };
  const mod = mods[projectId];
  if (mod?.filename) fs.rmSync(path.join(instances.dir(instanceId), 'mods', safeFileName(mod.filename)), { force: true });
  delete mods[projectId];
  instances.update(instanceId, { mods });
}

/** Mods in the instance: ones installed from Modrinth plus any jars dropped into the mods folder. */
function listMods(instanceId) {
  const instance = instances.get(instanceId);
  const modsDir = path.join(instances.dir(instanceId), 'mods');
  const tracked = Object.values(instance.mods || {});
  const trackedFiles = new Set(tracked.map((m) => m.filename));
  let files = [];
  try {
    files = fs.readdirSync(modsDir).filter((f) => f.endsWith('.jar'));
  } catch {
    // no mods folder yet
  }
  const present = new Set(files);
  return [
    ...tracked.filter((m) => present.has(m.filename)),
    ...files.filter((f) => !trackedFiles.has(f)).map((f) => ({ projectId: null, filename: f, title: f.replace(/\.jar$/, '') })),
  ];
}

/** Creates a new instance from a Modrinth modpack (.mrpack). */
async function installModpack(projectId, onProgress = () => {}) {
  const project = await fetchJson(`${API}/project/${encodeURIComponent(projectId)}`);
  const versions = await compatibleVersions(projectId, null, 'fabric');
  if (!versions.length) throw new Error(`${project.title} has no Fabric version`);
  const version = versions[0];
  const file = primaryFile(version);

  onProgress({ stage: 'Downloading modpack', done: 0, total: 1 });
  const res = await fetch(file.url, { headers: { 'User-Agent': 'StellarLauncher/0.1.0' } });
  if (!res.ok) throw new Error(`HTTP ${res.status} downloading ${file.filename}`);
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

module.exports = { search, installMod, removeMod, listMods, installModpack, compatibleVersions };
