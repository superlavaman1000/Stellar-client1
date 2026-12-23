// Modrinth: search mods and modpacks, and install them (with required dependencies) into instances.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const instances = require('./instances');
const paths = require('./paths');
const { fetchJson, downloadFile, downloadAll, mapLimit } = require('./download');
const { whenFree, isHeld } = require('./safe-json');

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

/** Lookups and jars at once: quick on a fast line, polite to Modrinth. */
const PARALLEL = 4;

/** A project's versions for a Minecraft version and loader, newest first. options: fetchJson's. */
async function compatibleVersions(projectId, mcVersion, loader, options) {
  const params = [];
  if (loader) params.push(`loaders=${q([loader])}`);
  if (mcVersion) params.push(`game_versions=${q([mcVersion])}`);
  return fetchJson(`${API}/project/${encodeURIComponent(projectId)}/version?${params.join('&')}`, options);
}

/** The version to install from a list (newest first): the newest release, else the newest beta, else whatever there is. */
function newestOf(versions) {
  const list = Array.isArray(versions) ? versions : [];
  return list.find((v) => v.version_type === 'release') || list.find((v) => v.version_type === 'beta') || list[0] || null;
}

function primaryFile(version) {
  return version.files.find((f) => f.primary) || version.files[0];
}

function safeFileName(name) {
  const base = path.basename(String(name));
  if (!base || base.startsWith('.') || /[\\/:*?"<>|]/.test(base)) throw new Error(`Unsafe file name: ${name}`);
  return base;
}

const stagingRoot = () => path.join(paths.root(), 'cache', 'mod-staging');

/** Runs fn(folder) with an empty folder for downloads that aren't checked yet, and clears it away after. */
async function withStaging(fn) {
  fs.mkdirSync(stagingRoot(), { recursive: true });
  // what a launcher that was closed half way, or a file that was held open, left behind
  for (const name of fs.readdirSync(stagingRoot())) {
    const old = path.join(stagingRoot(), name);
    try {
      if (Date.now() - fs.statSync(old).mtimeMs > 24 * 60 * 60 * 1000) fs.rmSync(old, { recursive: true, force: true });
    } catch {
      // still held: another time
    }
  }
  const dir = fs.mkdtempSync(path.join(stagingRoot(), 'mods-'));
  try {
    return await fn(dir);
  } finally {
    tryRemove(dir); // fn's result counts, not whether a virus scanner still looks at something in here
  }
}

/** Downloads a version's jar into a staging folder, checked against Modrinth's sha1. Returns { staged, filename }. */
async function stage(dir, version, options) {
  const file = primaryFile(version);
  const filename = safeFileName(file.filename);
  // its own folder: two mods could use the same file name
  const staged = path.join(fs.mkdtempSync(path.join(dir, 'jar-')), filename);
  await downloadFile({ url: file.url, path: staged, sha1: file.hashes?.sha1, size: file.size }, options);
  return { staged, filename };
}

/** Removes a file or folder nobody needs any more. One that is held open stays for a later clean-up. */
function tryRemove(file) {
  try {
    fs.rmSync(file, { recursive: true, force: true });
  } catch {
    // later
  }
}

/** Moves a file, or copies it when a virus scanner keeps holding the fresh download open. */
function moveFile(from, to) {
  try {
    whenFree(() => fs.renameSync(from, to));
  } catch {
    whenFree(() => fs.copyFileSync(from, to));
    tryRemove(from);
  }
}

/** What swapJars calls a jar on its way in or out. Not a .jar at the end: Fabric and the mods list don't see it. */
const HALF_WAY = /\.[0-9a-f]{12}\.stellar-(new|old)$/;

/** Removes what a held file or a crash left of earlier swaps. New ones only when old: one may be downloading now. */
function clearHalfWay(dir) {
  for (const name of fs.readdirSync(dir)) {
    const kind = HALF_WAY.exec(name)?.[1];
    const file = path.join(dir, name);
    try {
      if (kind === 'old' || (kind && Date.now() - fs.statSync(file).mtimeMs > 24 * 60 * 60 * 1000)) tryRemove(file);
    } catch {
      // gone meanwhile
    }
  }
}

/**
 * Swaps jars in a mods folder, all of them or none: [{ staged, target, gone }]. gone: the names that make way (a
 * file that has the target's name does too), copied into `backup` first when given. save(swapped) then writes the
 * profile's list. Any of these files can be held open by another program, so everything that can fail comes before
 * the first jar is removed for good, and a failure puts back what there was: folder and list always match.
 */
function swapJars(dir, steps, save, backup = null) {
  fs.mkdirSync(dir, { recursive: true });
  clearHalfWay(dir);
  const tag = crypto.randomBytes(6).toString('hex');
  const list = steps.map((s) => ({ ...s, to: path.join(dir, s.target), fresh: path.join(dir, `${s.target}.${tag}.stellar-new`), aside: [], placed: false }));
  try {
    if (backup) {
      for (const name of new Set(list.flatMap((s) => [...s.gone, s.target]))) {
        if (!fs.existsSync(path.join(dir, name))) continue;
        fs.mkdirSync(backup, { recursive: true });
        whenFree(() => fs.copyFileSync(path.join(dir, name), path.join(backup, name)));
      }
    }
    // Into the folder under another name, so a full disk shows now.
    for (const s of list) moveFile(s.staged, s.fresh);
    // Out of the way first: a held jar can't be renamed either, and then nothing has changed yet.
    for (const s of list) {
      for (const name of new Set([...s.gone, s.target])) {
        const file = path.join(dir, name);
        if (!fs.existsSync(file)) continue;
        const away = `${file}.${tag}.stellar-old`;
        whenFree(() => fs.renameSync(file, away));
        s.aside.push([file, away]);
      }
    }
    for (const s of list) {
      s.placed = true;
      moveFile(s.fresh, s.to);
    }
    save(list);
  } catch (err) {
    undoSwap(list, save);
    if (!isHeld(err)) throw err;
    const name = path.basename(err.path || '').replace(HALF_WAY, '').replace(/\.tmp$/, '') || 'A file';
    throw Object.assign(new Error(`${name} can't be replaced, probably because another program has it open. The mods stay as they were`, { cause: err }), { code: err.code });
  }
  for (const s of list) for (const [, away] of s.aside) tryRemove(away);
}

function undoSwap(list, save) {
  const stuck = [];
  for (const s of list) {
    if (!s.placed) continue;
    try {
      whenFree(() => fs.rmSync(s.to, { force: true }));
    } catch {
      stuck.push(s);
    }
  }
  for (const s of list) {
    tryRemove(s.fresh);
    for (const [file, away] of s.aside) {
      if (stuck.includes(s)) tryRemove(away);
      else {
        try {
          moveFile(away, file);
        } catch {
          // held the moment it was moved: it stays under its other name
        }
      }
    }
  }
  if (!stuck.length) return;
  try {
    save(stuck); // a new jar that can't be taken out again stays, and then the list has to say so
  } catch {
    // the list can't be written either
  }
}

/**
 * Puts downloaded, checked jars into the profile in one go: [{ staged, filename, entry, off }]. The jar each one
 * replaces goes only now (into `backup` when given). The profile's list is read here, not before the downloads,
 * so an install that finished meanwhile keeps its place in it. off: the mod stays turned off. When one of them
 * can't go in, none does (swapJars) and this throws.
 */
function place(instanceId, items, backup = null) {
  const mods = instances.get(instanceId).mods || {};
  const steps = items.map(({ staged, filename, entry, off = false }) => {
    const old = mods[entry.projectId]?.filename ? safeFileName(mods[entry.projectId].filename) : null;
    // The old jar goes, on or off, and so does a leftover twin of the new one.
    return { staged, entry, target: off ? `${filename}.disabled` : filename, gone: [...(old ? [old, `${old}.disabled`] : []), filename, `${filename}.disabled`] };
  });
  const save = (swapped) => {
    const now = { ...(instances.get(instanceId).mods || {}) };
    for (const { entry } of swapped) now[entry.projectId] = { ...entry, ...(now[entry.projectId]?.pinned ? { pinned: true } : {}) };
    instances.update(instanceId, { mods: now });
  };
  swapJars(modsDirOf(instanceId), steps, save, backup);
}

/** The mod in a jar, as its fabric.mod.json names it: { id, provides, ... }, or undefined. */
const modIn = (file) => require('./modcheck').readJar(fs.readFileSync(file)).mods.find((m) => !m.nested && m.id);
const modIdOf = (file) => modIn(file)?.id;

/** The mod ids of the jars the player put in the mods folder and has on, with the ids they stand in for. */
function handAdded(instanceId) {
  const ids = new Set();
  for (const m of listMods(instanceId)) {
    if (m.projectId || !m.enabled) continue;
    try {
      const mod = modIn(path.join(modsDirOf(instanceId), m.filename));
      if (mod) for (const id of [mod.id, ...mod.provides]) ids.add(id);
    } catch {
      // can't be read now
    }
  }
  return ids;
}

/** What instance.json keeps about a mod from Modrinth. */
const entryOf = (project, version, filename) => ({
  projectId: project.id,
  slug: project.slug,
  versionId: version.id,
  versionNumber: version.version_number,
  filename,
  title: project.title,
  icon: project.icon_url || null,
});

/**
 * Installs the newest compatible version of a mod into an instance (a release when there is one), plus any
 * required dependencies (not one the player has as a jar of their own). Everything is looked up and downloaded
 * first; only then does the profile change.
 * Returns the list of mods that were added. An error with noBuild: there is none for this Minecraft version.
 */
async function installMod(instanceId, projectId, onProgress = () => {}) {
  const instance = instances.get(instanceId);
  if (instance.loader !== 'fabric') throw new Error('Mods need a Fabric instance');
  const isInstalled = (id) => Boolean((instances.get(instanceId).mods || {})[id]);

  const chosen = new Map(); // project id -> { project, version }
  let wanted = [projectId];
  for (let root = true; wanted.length; root = false) {
    const found = await mapLimit(wanted, PARALLEL, async (ref) => {
      // `ref` may be a slug ("sodium") or an ID: the project says which ID to store.
      const [project, versions] = await Promise.all([
        fetchJson(`${API}/project/${encodeURIComponent(ref)}`),
        compatibleVersions(ref, instance.mcVersion, instance.loader),
      ]);
      const version = newestOf(versions);
      if (!version) throw Object.assign(new Error(`${project.title} has no version for Fabric ${instance.mcVersion}`), { noBuild: true });
      return { project, version };
    });
    const next = new Set();
    for (const { project, version } of found) {
      if (chosen.has(project.id) || (!root && isInstalled(project.id))) continue;
      chosen.set(project.id, { project, version });
      for (const dep of version.dependencies || []) {
        if (dep.dependency_type === 'required' && dep.project_id) next.add(dep.project_id);
      }
    }
    // a dependency already there stays as it is
    wanted = [...next].filter((id) => !chosen.has(id) && !isInstalled(id));
  }

  return withStaging(async (dir) => {
    const items = await mapLimit([...chosen.values()], PARALLEL, async ({ project, version }) => {
      onProgress(`Downloading ${primaryFile(version).filename}`);
      const { staged, filename } = await stage(dir, version);
      return { staged, filename, entry: entryOf(project, version, filename) };
    });
    if (instances.get(instanceId).mcVersion !== instance.mcVersion) throw new Error('This instance changed Minecraft version meanwhile. Try again.');
    // Another install may have brought the same dependency in the meantime, or the player put it there by hand.
    const own = items.length > 1 ? handAdded(instanceId) : new Set();
    const fresh = items.filter((item, i) => i === 0 || !(isInstalled(item.entry.projectId) || own.has(modIdOf(item.staged))));
    place(instanceId, fresh);
    return fresh.map((item) => item.entry);
  });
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
 * Asks Modrinth which of these jars (sha1s) have a newer build for the instance: { [sha1]: { now, next } }, now
 * and next being Modrinth versions. Only releases count, unless the mod has none for this Minecraft version.
 * A jar that is newer than the newest release (a beta) has no update: that would be a step back. One made for
 * another Minecraft version always does.
 */
async function newerBuilds(instance, hashes, options) {
  const ask = (what, more = {}, list = hashes) => fetchJson(`${API}/${what}`, { ...options, body: { hashes: list, algorithm: 'sha1', ...more } });
  const fits = { loaders: [instance.loader], game_versions: [instance.mcVersion] };
  const [now, releases] = await Promise.all([ask('version_files'), ask('version_files/update', { ...fits, version_types: ['release'] })]);
  const without = hashes.filter((h) => now[h] && !releases[h]);
  const others = without.length ? await ask('version_files/update', fits, without) : {};
  const out = {};
  for (const [hash, next] of Object.entries({ ...others, ...releases })) {
    const have = now[hash];
    if (!have || !next || next.id === have.id || !primaryFile(next) || primaryFile(next).hashes?.sha1 === hash) continue;
    const older = Date.parse(next.date_published) <= Date.parse(have.date_published);
    if (older && (have.game_versions || []).includes(instance.mcVersion)) continue;
    out[hash] = { now: have, next };
  }
  return out;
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
  const updates = [];
  for (const [hash, { next }] of Object.entries(await newerBuilds(instance, hashes))) {
    const file = primaryFile(next);
    const mod = byHash[hash];
    if (!mod) continue;
    updates.push({
      filename: mod.filename,
      title: mod.title,
      from: mod.versionNumber || mod.filename,
      to: next.version_number,
      versionId: next.id,
      url: file.url,
      sha1: file.hashes?.sha1,
      size: file.size,
      newFilename: safeFileName(file.filename),
    });
  }
  return updates;
}

/** Downloads the given updates, replacing the old jars once each new one is there and checked. A disabled mod stays disabled. */
async function applyUpdates(instanceId, updates, onProgress = () => {}) {
  const dir = modsDirOf(instanceId);
  let done = 0;
  for (const u of updates) {
    onProgress({ stage: `Updating ${u.title}`, done, total: updates.length });
    const oldBase = safeFileName(u.filename);
    const newBase = safeFileName(u.newFilename);
    await withStaging(async (staging) => {
      const staged = path.join(staging, newBase);
      await downloadFile({ url: u.url, path: staged, sha1: u.sha1, size: u.size });
      const off = !fs.existsSync(path.join(dir, oldBase)) && fs.existsSync(path.join(dir, `${oldBase}.disabled`));
      const entry = Object.values(instances.get(instanceId).mods || {}).find((m) => m.filename === oldBase);
      if (entry) {
        place(instanceId, [{ staged, filename: newBase, entry: { ...entry, filename: newBase, versionId: u.versionId, versionNumber: u.to }, off }]);
        return;
      }
      // a jar the player added: swapped the same way, but it stays theirs (not in the profile's list)
      const suffix = off ? '.disabled' : '';
      swapJars(dir, [{ staged, target: newBase + suffix, gone: [oldBase + suffix] }], () => {});
    });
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
  const tmp = `${dest}.${crypto.randomBytes(6).toString('hex')}.stellar-new`;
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
  const mods = { ...(instances.get(instanceId).mods || {}) };
  const pinned = Boolean(mods[spec.projectId]?.pinned);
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
    ...(pinned ? { pinned } : {}),
  };
  try {
    const gone = [old, filename, `${filename}.disabled`].filter(Boolean);
    swapJars(dir, [{ staged: tmp, target: filename, gone }], () => instances.update(instanceId, { mods }), backup);
  } finally {
    tryRemove(tmp);
  }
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
  const version = newestOf(versions);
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
  onProgress(`Downloading ${filename}`);
  await downloadFile({ url: file.url, path: path.join(dir, filename), sha1: file.hashes?.sha1, size: file.size });
  // Read after the download: another pack may have been added meanwhile.
  const packs = { ...(instances.get(instanceId).packs || {}) };
  if (packs[project.id]?.filename && packs[project.id].filename !== filename) {
    fs.rmSync(path.join(dir, safeFileName(packs[project.id].filename)), { force: true });
  }
  packs[project.id] = { projectId: project.id, kind, filename, title: project.title, icon: project.icon_url || null, versionNumber: version.version_number };
  instances.update(instanceId, { packs });
  return { title: project.title, kind, otherVersion, gameVersions: version.game_versions || [], addedMods: addedMods.map((m) => m.title) };
}

/** Creates a new instance from a Modrinth modpack (.mrpack). */
async function installModpack(projectId, onProgress = () => {}) {
  const project = await fetchJson(`${API}/project/${encodeURIComponent(projectId)}`);
  const versions = await compatibleVersions(projectId, null, 'fabric');
  if (!versions.length) throw new Error(`${project.title} has no Fabric version`);
  const version = newestOf(versions);

  onProgress({ stage: 'Downloading modpack', done: 0, total: 1 });
  const zip = await withStaging(async (dir) => new AdmZip(fs.readFileSync((await stage(dir, version)).staged)));
  const indexEntry = zip.getEntry('modrinth.index.json');
  if (!indexEntry) throw new Error('This modpack file is missing modrinth.index.json');
  const index = JSON.parse(indexEntry.getData().toString('utf8'));

  const mcVersion = index.dependencies?.minecraft;
  const loaderVersion = index.dependencies?.['fabric-loader'];
  if (!mcVersion || !loaderVersion) throw new Error('Only Fabric modpacks are supported for now');
  if (!paths.isVersionName(mcVersion) || !paths.isVersionName(loaderVersion)) throw new Error('This modpack is broken: the Minecraft or Fabric version it names can\'t be one');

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

module.exports = { search, installPack, installMod, installVersion, removeMod, listMods, setModEnabled, checkUpdates, applyUpdates, newerBuilds, withStaging, stage, place, installModpack, compatibleVersions, newestOf, safeFileName };
