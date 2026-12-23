// The Optimizations tab of an instance: well-known performance mods from Modrinth as one-click switches.
//
// Only mods checked against Stellar are offered (CATALOG). Each one is looked up on Modrinth for the instance's
// Minecraft version and Fabric; a mod with no such build is shown greyed out with the reason. Mods that clash
// with Stellar's own hooks are never offered (NOT_OFFERED says why).
//
// The Stellar profile gets the "core" mods on every launch (stellar.js PERFORMANCE). Switching one of those off
// here is remembered in instance.json (optimizationsOff), so the launcher doesn't put it back on the next Play.
//
// Below them, "Looks and extras" (group: 'looks'): replay and animation mods, all off until switched on. They come
// from Modrinth when asked for, never with Stellar.
//
// autoUpdate() keeps the Stellar profile's performance mods on their newest release, at most once a day.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const instances = require('./instances');
const modrinth = require('./modrinth');
const { fetchJson, mapLimit } = require('./download');

const API = 'https://api.modrinth.com/v2';

/**
 * What the tab offers. slug/projectId: Modrinth; modIds: the fabric.mod.json ids, to find copies dropped into
 * the mods folder by hand; what: one line on what it speeds up; note: an extra line players should know;
 * caution: a known risk, shown in amber; needs: another catalog mod it requires (installed with it).
 * core: what the Stellar profile installs on every launch. recommended: part of "Recommended set" (left out for
 * Minecraft versions it only has a beta or alpha for). group: 'looks' for Looks and extras; license: its licence.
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
  // Looks and extras: run with Stellar's game tests on Minecraft 26.3. Nobody has made a recording with Flashback yet.
  {
    slug: 'flashback', projectId: '4das1Fjq', modIds: ['flashback'], name: 'Flashback', group: 'looks',
    license: 'All rights reserved',
    what: 'Records your games so you can replay them, fly the camera around and make videos.',
    caution: 'Starts fine with Stellar, but recording has not been tried together yet.',
  },
  {
    slug: 'not-enough-animations', projectId: 'MPCX6s5C', modIds: ['notenoughanimations'], name: 'Not Enough Animations', group: 'looks',
    license: 'tr7zw Protective License',
    what: 'Shows eating, drinking, holding maps and more on players in third person, not only in your own hands.',
  },
  {
    slug: '3dskinlayers', projectId: 'zV5r3pPn', modIds: ['skinlayers3d'], name: '3D Skin Layers', group: 'looks',
    license: 'tr7zw Protective License',
    what: 'Gives the outer layer of skins (hats, jackets, sleeves) real depth on players near you.',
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

/** The Fabric build of a catalog mod for a Minecraft version (a release when there is one), or null when there is none. */
async function newestBuild(entry, mcVersion, deps) {
  const key = `${entry.slug}|${mcVersion}`;
  const hit = buildCache.get(key);
  if (hit && Date.now() - hit.at < LOOKUP_TTL_MS) return hit.version;
  const list = await deps.compatibleVersions(entry.projectId, mcVersion, 'fabric');
  const version = modrinth.newestOf(list);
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
  newerBuilds: modrinth.newerBuilds,
  stage: modrinth.stage,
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
 *   available, reason, installed, enabled, handAdded, versionNumber, needs, needsName, group, license, channel,
 *   canPin, pinned }], notOffered }.
 * channel: 'beta' or 'alpha' when this Minecraft version has no release of the mod yet, else ''.
 * canPin: autoUpdate looks after this mod here; pinned: the player asked to keep the version it has.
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
  const builds = await mapLimit(CATALOG, 6, async (entry) => {
    try {
      return { version: await newestBuild(entry, mcVersion, deps) };
    } catch {
      offline = true;
      return { failed: true };
    }
  });
  forgetNoBuild(instanceId, CATALOG.filter((_, i) => builds[i].version).map((m) => m.slug));

  const list = CATALOG.map((entry, i) => {
    const found = findInstalled(entry, inst, mods, idsOf);
    const build = builds[i];
    const bundled = Boolean(inst.stellar && entry.core);
    let available = build.failed ? null : Boolean(build.version);
    let reason = '';
    if (available === false) reason = `No Fabric build for Minecraft ${mcVersion} yet`;
    else if (available === null) reason = 'Couldn’t reach Modrinth';
    const project = byId[entry.projectId];
    const type = build.version?.version_type;
    const channel = type === 'beta' || type === 'alpha' ? type : '';
    return {
      slug: entry.slug,
      name: entry.name,
      what: entry.what,
      note: entry.note || '',
      caution: entry.caution || '',
      icon: project && /^https:\/\//.test(String(project.icon_url || '')) ? project.icon_url : null,
      core: Boolean(entry.core),
      recommended: Boolean(entry.recommended) && !channel,
      channel,
      group: entry.group || 'performance',
      license: entry.license || '',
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
      canPin: Boolean(inst.stellar && !entry.group && found?.tracked),
      pinned: Boolean(found?.tracked?.pinned),
      needs: entry.needs || null,
      needsName: entry.needs ? bySlug(entry.needs)?.name || entry.needs : null,
    };
  });
  return { mcVersion, stellar: Boolean(inst.stellar), offline, mods: list, notOffered: NOT_OFFERED };
}

/** A mod Play didn't look for because it had no build a few hours ago (stellar.js noBuild), and now it has one. */
function forgetNoBuild(instanceId, slugs) {
  const known = instances.get(instanceId).noBuild || {};
  const left = Object.fromEntries(Object.entries(known).filter(([slug]) => !slugs.includes(slug)));
  if (Object.keys(left).length < Object.keys(known).length) instances.set(instanceId, { noBuild: left });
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

// ---------------------------------------------------------------------------------------------------------
// Keeping the Stellar profile's performance mods up to date

const UPDATE_EVERY_MS = 24 * 60 * 60 * 1000;
/** After a check that didn't finish (no internet, slow line), Play leaves it alone for this long. */
const RETRY_AFTER_MS = 60 * 60 * 1000;
/** Fabric API goes along: newer performance mods often need a newer one. */
const FABRIC_API = { slug: 'fabric-api', projectId: 'P7dR8mSH', modIds: ['fabric-api'], name: 'Fabric API' };

/**
 * The mods autoUpdate may touch: performance mods (and Fabric API) the launcher installed that are on. Not one the
 * player pinned, switched off or added by hand, and nothing from Looks and extras or the player's other mods.
 */
function updatable(instanceId) {
  const inst = instances.get(instanceId);
  const off = new Set(inst.optimizationsOff || []);
  const dir = path.join(instances.dir(instanceId), 'mods');
  const out = [];
  for (const entry of [FABRIC_API, ...CATALOG.filter((m) => !m.group)]) {
    const tracked = Object.values(inst.mods || {}).find((m) => m.projectId === entry.projectId);
    if (!tracked || tracked.pinned || off.has(entry.slug)) continue;
    try {
      const hash = crypto.createHash('sha1').update(fs.readFileSync(path.join(dir, tracked.filename))).digest('hex');
      out.push({ entry, tracked, hash });
    } catch {
      // turned off (renamed) or deleted by hand
    }
  }
  return out;
}

/**
 * Which of these new jars can go in so that Fabric still loads the profile: [{ tracked, mods }]. Mods name exact
 * versions of each other (Sodium Extra wants one Sodium, Sodium refuses older More Cullings), so the profile is
 * checked with the new jars in place, and an update that causes a problem that wasn't there waits.
 */
function thatFit(instanceId, updates) {
  const modcheck = require('./modcheck');
  const inst = instances.get(instanceId);
  const dir = path.join(instances.dir(instanceId), 'mods');
  const jars = fs.readdirSync(dir).filter((f) => f.endsWith('.jar')).map((f) => ({ key: f, mods: modcheck.readJar(fs.readFileSync(path.join(dir, f))).mods }));
  const problems = (list) => modcheck.check({ jars: list, mc: modcheck.normalizeMinecraft(inst.mcVersion), loader: inst.loaderVersion || null, java: null }).filter((p) => !p.soft);
  const before = new Set(problems(jars).map((p) => p.key));
  let fit = updates;
  while (fit.length) {
    const byFile = new Map(fit.map((u) => [u.tracked.filename, u]));
    const caused = problems(jars.map((j) => (byFile.has(j.key) ? { key: j.key, mods: byFile.get(j.key).mods } : j))).filter((p) => !before.has(p.key));
    if (!caused.length) break;
    const blamed = new Set(caused.flatMap((p) => [p.jarKey, p.have?.jarKey, p.other?.jarKey]).filter((key) => byFile.has(key)));
    // Not clear which one: none of them.
    fit = blamed.size ? fit.filter((u) => !blamed.has(u.tracked.filename)) : [];
  }
  return fit;
}

/**
 * Before a Stellar launch, at most once a day: moves the performance mods the launcher installed to their newest
 * release. Never holds up or stops a launch for long: without an answer from Modrinth in a few seconds, or when a
 * download fails, the game starts with what it has and Play tries again an hour later. Each new jar must match
 * Modrinth's checksum, be the mod it should be and load with the rest before its old jar goes. They were checked
 * together, so they go in together: when a jar is held open by another program, none does. The old jars of the
 * last update stay in stellar-backups/auto-update. Returns notes for the game log.
 *
 * overrides (for tests): { newerBuilds, stage }.
 */
async function autoUpdate(instanceId, progress = () => {}, overrides = {}) {
  const deps = { ...defaultDeps(), ...overrides };
  const notes = [];
  const inst = instances.get(instanceId);
  if (inst.loader !== 'fabric') return notes;
  const last = inst.modUpdates || {};
  const since = Date.now() - (Number(last.at) || 0);
  if (since >= 0 && since < (last.ok ? UPDATE_EVERY_MS : RETRY_AFTER_MS)) return notes;
  const done = (ok) => {
    try {
      instances.set(instanceId, { modUpdates: { at: Date.now(), ok } });
    } catch {
      // the profile's file is held open: the next Play looks again
    }
  };

  const mine = updatable(instanceId);
  if (!mine.length) return notes;
  try {
    const newer = await deps.newerBuilds(inst, mine.map((m) => m.hash), { tries: 1, stallMs: 5000, signal: AbortSignal.timeout(8000) });
    let failed = null;
    const updates = [];
    for (const m of mine) {
      const { now, next } = newer[m.hash] || {};
      // Another version than the launcher put there: the player swapped the jar, so it is theirs.
      if (!next || next.version_type !== 'release' || now.project_id !== m.entry.projectId || now.id !== m.tracked.versionId) continue;
      updates.push({ ...m, next });
    }
    if (updates.length) {
      const signal = AbortSignal.timeout(60000);
      await modrinth.withStaging(async (dir) => {
        let ready = 0;
        progress({ stage: 'Updating performance mods', done: 0, total: updates.length });
        const staged = (await mapLimit(updates, 4, async (u) => {
          try {
            const got = await deps.stage(dir, u.next, { tries: 2, stallMs: 10000, signal });
            progress({ stage: 'Updating performance mods', done: ++ready, total: updates.length });
            return { ...u, ...got, mods: require('./modcheck').readJar(fs.readFileSync(got.staged)).mods };
          } catch (err) {
            // The others still go in, so a slow line gets there one Play at a time.
            failed = err;
            return null;
          }
        })).filter(Boolean);
        const good = thatFit(instanceId, staged.filter((u) => u.mods.some((m) => !m.nested && u.entry.modIds.includes(m.id))));
        // The player may have changed something while it downloaded.
        const still = new Map(updatable(instanceId).map((m) => [m.entry.slug, m.hash]));
        const final = good.filter((u) => still.get(u.entry.slug) === u.hash);
        if (final.length) {
          const backup = path.join(instances.dir(instanceId), 'stellar-backups', 'auto-update');
          try {
            fs.rmSync(backup, { recursive: true, force: true });
          } catch {
            // something in it is open: the older jars stay next to the new ones
          }
          modrinth.place(instanceId, final.map((u) => ({
            staged: u.staged,
            filename: u.filename,
            entry: { ...u.tracked, filename: u.filename, versionId: u.next.id, versionNumber: u.next.version_number },
          })), backup);
          notes.push(`Updated ${final.map((u) => `${u.entry.name} to ${u.next.version_number}`).join(', ')}. The jars they replace are in stellar-backups/auto-update.`);
        }
        const waiting = staged.filter((u) => !final.includes(u));
        if (waiting.length) notes.push(`Not updated yet, because the new version doesn't work with this profile's other mods or Fabric Loader: ${waiting.map((u) => `${u.entry.name} ${u.next.version_number}`).join(', ')}.`);
      });
    }
    if (failed) throw failed;
    done(true);
  } catch (err) {
    notes.push(`Couldn't check or download every update of the performance mods (${err?.message || err}); starting with the ones this profile has.`);
    done(false);
  }
  return notes;
}

/** Keep this mod at the version it has (autoUpdate leaves it alone), or let it update again. */
function setPinned(instanceId, slug, pinned) {
  const entry = bySlug(slug);
  const mods = { ...(instances.get(instanceId).mods || {}) };
  const id = entry && Object.keys(mods).find((k) => mods[k].projectId === entry.projectId || mods[k].slug === entry.slug);
  if (!id) throw new Error('That mod isn\u2019t installed here');
  const { pinned: _, ...rest } = mods[id];
  mods[id] = pinned ? { ...rest, pinned: true } : rest;
  instances.update(instanceId, { mods });
}

function _resetCache() {
  buildCache.clear();
  projectCache = null;
}

module.exports = { CATALOG, NOT_OFFERED, NEEDS_SODIUM, info, set, applyRecommended, autoUpdate, setPinned, isOn, _resetCache };
