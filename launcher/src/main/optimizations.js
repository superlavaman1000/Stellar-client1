// The Optimizations tab of an instance: well-known performance mods from Modrinth as one-click switches.
//
// Only mods checked against Stellar are offered (CATALOG). Each one is looked up on Modrinth for the instance's
// Minecraft version and Fabric; a mod with no such build is shown greyed out with the reason. Mods that clash
// with Stellar's own hooks are never offered (NOT_OFFERED says why).
//
// The Stellar profile gets the "core" mods on every launch (stellar.js PERFORMANCE). Switching one of those off
// here is remembered in instance.json (optimizationsOff), so the launcher doesn't put it back on the next Play.
const fs = require('fs');
const path = require('path');
const instances = require('./instances');
const modrinth = require('./modrinth');
const { fetchJson } = require('./download');

const API = 'https://api.modrinth.com/v2';

/**
 * What the tab offers. slug/projectId: Modrinth; modIds: the fabric.mod.json ids, to find copies dropped into
 * the mods folder by hand; what: one line on what it speeds up; note: an extra line players should know;
 * caution: a known risk, shown in amber; needs: another catalog mod it requires (installed with it).
 * core: what the Stellar profile installs on every launch. recommended: part of "Recommended set".
 *
 * Checked with Stellar by loading every mod below together and applying all mixins up front (game test
 * STELLAR_GAMETEST_ONLY=optimizations with STELLAR_GAMETEST_MODS=<folder of their jars>, on 26.3 and 26.1):
 * none clashes with Stellar's hooks. The core five have shipped with the Stellar profile on every version.
 */
const CATALOG = [
  {
    slug: 'sodium', projectId: 'AANobbMI', modIds: ['sodium'], name: 'Sodium', core: true, recommended: true,
    what: 'Draws the world much faster. The biggest FPS boost there is.',
  },
  {
    slug: 'lithium', projectId: 'gvQqBUqZ', modIds: ['lithium'], name: 'Lithium', core: true, recommended: true,
    what: 'Faster game logic (mobs, physics, redstone), so practice worlds and singleplayer lag less.',
  },
  {
    slug: 'ferrite-core', projectId: 'uXXizFIs', modIds: ['ferritecore'], name: 'FerriteCore', core: true, recommended: true,
    what: 'Uses much less memory, so fewer stutters while Java cleans up.',
  },
  {
    slug: 'immediatelyfast', projectId: '5ZwdcRci', modIds: ['immediatelyfast'], name: 'ImmediatelyFast', core: true, recommended: true,
    what: 'Draws the HUD, text, signs and maps faster.',
  },
  {
    slug: 'entityculling', projectId: 'NNAgCjsB', modIds: ['entityculling'], name: 'Entity Culling', core: true, recommended: true,
    what: 'Skips players, mobs and chests hidden behind walls.',
  },
  {
    slug: 'moreculling', projectId: '51shyZVL', modIds: ['moreculling'], name: 'More Culling', recommended: true,
    what: 'Skips hidden faces of leaves, item frames and other blocks you can’t see.',
    note: 'The Stellar profile adds it once (stable builds only). Turn it off here and it stays off.',
  },
  {
    slug: 'dynamic-fps', projectId: 'LQ3K71Q1', modIds: ['dynamic_fps'], name: 'Dynamic FPS',
    what: 'Lowers FPS and sound while the game is minimized or in the background.',
    note: 'Stellar’s Background FPS Limit does the same. Keep one of the two on.',
  },
  {
    slug: 'sodium-extra', projectId: 'PtjYWJkn', modIds: ['sodium-extra'], name: 'Sodium Extra', needs: 'sodium',
    what: 'More video settings: turn off animations, particles, sky and fog effects for extra FPS.',
  },
  {
    slug: 'fast-ip-ping', projectId: '9mtu0sUO', modIds: ['fastipping'], name: 'Fast IP Ping',
    what: 'The server list shows pings sooner (skips a slow name lookup on Windows).',
  },
  {
    slug: 'scalablelux', projectId: 'Ps1zyz6x', modIds: ['scalablelux'], name: 'ScalableLux',
    what: 'Faster lighting when chunks load and blocks change.',
    caution: 'Early (alpha) builds. Turn it off if lighting looks wrong.',
  },
];

/** Well-known performance mods that are left out on purpose, and why. */
const NOT_OFFERED = [
  { name: 'BadOptimizations', why: 'Skips updates to the lightmap, FOV, toasts and hitbox drawing, which Stellar’s Fullbright, Zoom, Toasts and Hitboxes change, so those stop updating.' },
  { name: 'Exordium', why: 'Draws the HUD at a lower frame rate, which breaks Stellar’s animated HUD.' },
  { name: 'C2ME', why: 'Rewrites world generation, which Stellar Orbit’s practice worlds hook into. It only speeds up singleplayer.' },
  { name: 'Krypton', why: 'Rewrites Minecraft’s network code, which ViaFabricPlus and Stellar’s connection tools rely on. It mainly helps servers.' },
  { name: 'ModernFix', why: 'Changes how models and resource packs load, which Stellar\u2019s item, shield and cosmetic rendering hooks into; on Fabric it is only made for Minecraft 1.21.1, so it can\u2019t be checked on newer versions.' },
  { name: 'OptiFine / OptiFabric', why: 'Can’t run with Sodium or Stellar.' },
];

/** Mods (Modrinth slugs) that need Sodium: Sodium can't be switched off while one of these is on. */
const NEEDS_SODIUM = ['iris', 'sodium-extra', 'reeses-sodium-options', 'indium', 'sodium-shadowy-path-blocks', 'nvidium'];

const bySlug = (slug) => CATALOG.find((m) => m.slug === slug) || null;

// ---------------------------------------------------------------------------------------------------------
// Modrinth lookups, kept for a while: the tab is opened often and asks for the same thing.

const LOOKUP_TTL_MS = 10 * 60 * 1000;
const buildCache = new Map(); // `${slug}|${mc}` -> { at, version }
let projectCache = null; // { at, byId }

/** The newest Fabric build of a catalog mod for a Minecraft version, or null when there is none. */
async function newestBuild(entry, mcVersion, deps) {
  const key = `${entry.slug}|${mcVersion}`;
  const hit = buildCache.get(key);
  if (hit && Date.now() - hit.at < LOOKUP_TTL_MS) return hit.version;
  const list = await deps.compatibleVersions(entry.projectId, mcVersion, 'fabric');
  const version = Array.isArray(list) && list.length ? list[0] : null;
  buildCache.set(key, { at: Date.now(), version });
  return version;
}

/** Icons and titles of every catalog mod, in one request. */
async function projects(deps) {
  if (projectCache && Date.now() - projectCache.at < LOOKUP_TTL_MS) return projectCache.byId;
  const list = await deps.fetchProjects(CATALOG.map((m) => m.projectId));
  const byId = {};
  for (const p of Array.isArray(list) ? list : []) if (p && p.id) byId[p.id] = p;
  projectCache = { at: Date.now(), byId };
  return byId;
}

const defaultDeps = () => ({
  compatibleVersions: modrinth.compatibleVersions,
  fetchProjects: (ids) => fetchJson(`${API}/projects?ids=${encodeURIComponent(JSON.stringify(ids))}`),
  installMod: modrinth.installMod,
  removeMod: modrinth.removeMod,
  setModEnabled: modrinth.setModEnabled,
  listMods: modrinth.listMods,
  readModIds: readModIds,
});

/** The fabric.mod.json ids in a jar ([] when it can't be read). */
function readModIds(file) {
  try {
    const modcheck = require('./modcheck');
    return modcheck.readJar(fs.readFileSync(file)).mods.map((m) => m.id).filter(Boolean);
  } catch {
    return [];
  }
}

// ---------------------------------------------------------------------------------------------------------
// What is in the instance

/**
 * Where a catalog mod is in an instance: { tracked, filename, enabled, handAdded } or null. Installed through
 * the launcher (instance.json, by Modrinth id or slug), or a jar the player put in the mods folder (by its
 * fabric.mod.json id).
 */
function findInstalled(entry, inst, mods, idsOf) {
  const tracked = Object.values(inst.mods || {}).find((m) => m.projectId === entry.projectId || m.slug === entry.slug);
  if (tracked) {
    const listed = mods.find((m) => m.filename === tracked.filename);
    if (listed) return { tracked, filename: tracked.filename, enabled: listed.enabled !== false, handAdded: false };
  }
  for (const m of mods) {
    if (m.projectId) continue;
    if (m.filename === 'stellar-client.jar') continue;
    const ids = idsOf(m);
    if (ids.some((id) => entry.modIds.includes(id))) return { tracked: null, filename: m.filename, enabled: m.enabled !== false, handAdded: true };
  }
  return null;
}

function idsReader(instanceId, deps) {
  const dir = path.join(instances.dir(instanceId), 'mods');
  const cache = new Map();
  return (m) => {
    if (!cache.has(m.filename)) {
      const file = path.join(dir, m.enabled === false ? `${m.filename}.disabled` : m.filename);
      cache.set(m.filename, deps.readModIds(file));
    }
    return cache.get(m.filename);
  };
}

/**
 * Everything the tab shows for an instance:
 * { mcVersion, stellar, offline, mods: [{ slug, name, what, note, caution, icon, core, recommended, bundled,
 *   available, reason, installed, enabled, handAdded, versionNumber, needs, needsName }], notOffered }.
 * available: true (Modrinth has a Fabric build for this version), false (it doesn't: reason says so) or
 * null (Modrinth couldn't be reached; offline is true).
 */
async function info(instanceId, overrides = {}) {
  const deps = { ...defaultDeps(), ...overrides };
  const inst = instances.get(instanceId);
  if (inst.loader !== 'fabric') throw new Error('Optimization mods need a Fabric instance');
  const mcVersion = inst.mcVersion;
  const mods = deps.listMods(instanceId);
  const idsOf = idsReader(instanceId, deps);
  const off = new Set(inst.optimizationsOff || []);

  let offline = false;
  let byId = {};
  try {
    byId = await projects(deps);
  } catch {
    offline = true;
  }
  const builds = await Promise.all(
    CATALOG.map(async (entry) => {
      try {
        return { version: await newestBuild(entry, mcVersion, deps) };
      } catch {
        offline = true;
        return { failed: true };
      }
    }),
  );

  const list = CATALOG.map((entry, i) => {
    const found = findInstalled(entry, inst, mods, idsOf);
    const build = builds[i];
    const bundled = Boolean(inst.stellar && entry.core);
    let available = build.failed ? null : Boolean(build.version);
    let reason = '';
    if (available === false) reason = `No Fabric build for Minecraft ${mcVersion} yet`;
    else if (available === null) reason = 'Couldn’t reach Modrinth';
    const project = byId[entry.projectId];
    return {
      slug: entry.slug,
      name: entry.name,
      what: entry.what,
      note: entry.note || '',
      caution: entry.caution || '',
      icon: project && /^https:\/\//.test(String(project.icon_url || '')) ? project.icon_url : null,
      core: Boolean(entry.core),
      recommended: Boolean(entry.recommended),
      bundled,
      // A core mod the player switched off on the Stellar profile: the launcher leaves it out.
      turnedOff: bundled && off.has(entry.slug),
      available,
      reason,
      installed: Boolean(found),
      enabled: Boolean(found && found.enabled),
      handAdded: Boolean(found && found.handAdded),
      // The Stellar profile gets its core mods on the next Play even before they are in the folder.
      comesOnPlay: bundled && !found && !off.has(entry.slug) && available !== false,
      versionNumber: found?.tracked?.versionNumber || '',
      needs: entry.needs || null,
      needsName: entry.needs ? bySlug(entry.needs)?.name || entry.needs : null,
    };
  });
  return { mcVersion, stellar: Boolean(inst.stellar), offline, mods: list, notOffered: NOT_OFFERED };
}

/** Is this mod on (or coming on Play) in the instance? */
const isOn = (row) => row.enabled || row.comesOnPlay;

function setOff(instanceId, slug, isOff) {
  const inst = instances.get(instanceId);
  const off = new Set(inst.optimizationsOff || []);
  if (isOff) off.add(slug);
  else off.delete(slug);
  instances.set(instanceId, { optimizationsOff: [...off].sort() });
}

/** Slugs of the instance's enabled Modrinth mods (for "X needs Sodium"). */
function enabledSlugs(instanceId, deps) {
  const inst = instances.get(instanceId);
  const enabled = new Set(deps.listMods(instanceId).filter((m) => m.enabled !== false).map((m) => m.filename));
  return Object.values(inst.mods || {})
    .filter((m) => enabled.has(m.filename))
    .map((m) => m.slug)
    .filter(Boolean);
}

/**
 * Switches one optimization mod on or off. On: turns a copy that is there back on, else installs the newest build
 * for the instance's version (and what it needs). Off: removes a copy the launcher installed; a jar the player
 * added by hand is only turned off (renamed), never deleted. Mods that need it go off with it.
 * Returns { changed: [names], also: [names turned off with it] }.
 */
async function set(instanceId, slug, on, overrides = {}) {
  const deps = { ...defaultDeps(), ...overrides };
  const entry = bySlug(slug);
  if (!entry) throw new Error('That mod isn’t one of the optimization mods');
  const inst = instances.get(instanceId);
  if (inst.loader !== 'fabric') throw new Error('Optimization mods need a Fabric instance');
  const idsOf = idsReader(instanceId, deps);
  const found = findInstalled(entry, inst, deps.listMods(instanceId), idsOf);
  const bundled = Boolean(inst.stellar && entry.core);
  const changed = [entry.name];
  const also = [];

  if (on) {
    if (entry.needs) {
      const need = bySlug(entry.needs);
      const needFound = findInstalled(need, instances.get(instanceId), deps.listMods(instanceId), idsOf);
      if (needFound && !needFound.enabled) deps.setModEnabled(instanceId, needFound.filename, true);
      if (inst.stellar && need.core) setOff(instanceId, need.slug, false);
    }
    if (found) {
      if (!found.enabled) deps.setModEnabled(instanceId, found.filename, true);
    } else {
      await deps.installMod(instanceId, entry.projectId);
    }
    if (bundled) setOff(instanceId, entry.slug, false);
    return { changed, also };
  }

  if (entry.slug === 'sodium') {
    const blockers = enabledSlugs(instanceId, deps).filter((s) => NEEDS_SODIUM.includes(s) && s !== 'sodium-extra');
    if (blockers.length) {
      const names = blockers.map((s) => (s === 'iris' ? 'Iris (shaders)' : bySlug(s)?.name || s));
      throw new Error(`${names.join(' and ')} need${names.length === 1 ? 's' : ''} Sodium. Turn ${names.length === 1 ? 'it' : 'them'} off first.`);
    }
  }
  // Catalog mods that need this one go off with it.
  for (const other of CATALOG.filter((m) => m.needs === entry.slug)) {
    const f = findInstalled(other, instances.get(instanceId), deps.listMods(instanceId), idsOf);
    if (f && f.enabled) {
      turnOff(instanceId, other, f, deps);
      also.push(other.name);
    }
  }
  if (found) turnOff(instanceId, entry, found, deps);
  if (bundled) setOff(instanceId, entry.slug, true);
  return { changed, also };
}

function turnOff(instanceId, entry, found, deps) {
  if (found.tracked) deps.removeMod(instanceId, found.tracked.projectId);
  else deps.setModEnabled(instanceId, found.filename, false);
}

/**
 * "Recommended set": switches on every recommended mod that has a build for this version and isn't on yet.
 * Returns { added: [names], skipped: [{ name, reason }] }.
 */
async function applyRecommended(instanceId, onProgress = () => {}, overrides = {}) {
  const deps = { ...defaultDeps(), ...overrides };
  const now = await info(instanceId, deps);
  const todo = now.mods.filter((m) => m.recommended && !isOn(m));
  const added = [];
  const skipped = [];
  let done = 0;
  for (const m of todo) {
    onProgress({ stage: `Installing ${m.name}`, done, total: todo.length, slug: m.slug });
    if (m.available === false) {
      skipped.push({ name: m.name, reason: m.reason });
    } else {
      try {
        await set(instanceId, m.slug, true, deps);
        added.push(m.name);
      } catch (err) {
        skipped.push({ name: m.name, reason: String(err?.message || err) });
      }
    }
    done++;
  }
  onProgress({ stage: 'Done', done, total: todo.length });
  return { added, skipped };
}

function _resetCache() {
  buildCache.clear();
  projectCache = null;
}

module.exports = { CATALOG, NOT_OFFERED, NEEDS_SODIUM, info, set, applyRecommended, isOn, _resetCache };
