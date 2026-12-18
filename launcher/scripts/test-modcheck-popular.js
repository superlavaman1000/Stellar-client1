// Sweep of the mod check against the most popular Fabric mods on Modrinth (by downloads).
//
//   alone     every mod's newest Fabric build, alone in a fresh instance: check, Fix all, check again. Must end
//             clean, with every dependency from a real Modrinth project and nothing turned off that didn't
//             have to be. Mods whose dependency Modrinth really doesn't have are "LIMIT", not "PASS".
//   parse     every fabric.mod.json (nested too) read by us and by Fabric Loader's own ModMetadataParser must
//             agree, and every depends/breaks predicate must answer like Fabric's VersionPredicate.
//   outdated  a 1.21.x jar of a top 26.3 mod in a 26.3 instance: the fix must be "Update to <newest 26.3 build>".
//   pack      the top ~60 26.3 mods together, no dependencies: Fix all must end clean (or only genuine
//             conflicts). Timed from a cold start, with the number of Modrinth requests.
//   gt        ground truth: every instance above, before and after the fixes, through Fabric Loader's real
//             ModDiscoverer + ModResolver (FabricCheck.java, no Minecraft started). Our "clean" must be Fabric's.
//
// Needs the internet. Jars are only read as zips, never run. Responses from api.modrinth.com are cached on disk
// for HTTP_TTL hours (default 12) so a re-run after a fix is quick; FRESH=1 ignores that cache.
//
// Run: node launcher/scripts/test-modcheck-popular.js
// Env: POPULAR_CACHE (cache folder), SCENARIOS=alone,parse,outdated,pack,gt, TOP263=200, TOPOTHER=100,
//      OUTDATED=50, PACK=60, CONCURRENCY=6, ONLY=<slug,slug> (alone/outdated only those), JDK, MC=26.3
const assert = require('assert');
const crypto = require('crypto');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');

const CACHE = process.env.POPULAR_CACHE || path.join(os.tmpdir(), 'stellar-modcheck-popular');
const HTTP = path.join(CACHE, 'http');
const JARS = path.join(CACHE, 'jars'); // downloaded mod jars: only ever opened as zips
const WORK = path.join(CACHE, 'work');
for (const d of [HTTP, JARS, WORK]) fs.mkdirSync(d, { recursive: true });

// Outside Electron: paths.js asks electron for the userData folder. A persistent one keeps the launcher's own
// jar cache (cache/modcheck) and Mojang/Fabric metadata between runs; the pack's cold run swaps in an empty one.
let userData = path.join(CACHE, 'userdata');
const electronId = require.resolve('electron');
require.cache[electronId] = { id: electronId, filename: electronId, loaded: true, exports: { app: { getPath: () => userData, isPackaged: false, getVersion: () => '0.0.0' } } };

const MC = process.env.MC || '26.3';
const OTHER_MCS = ['1.21.1', '1.21.11'];
const TOP263 = Number(process.env.TOP263 || 200);
const TOPOTHER = Number(process.env.TOPOTHER || 100);
const OUTDATED = Number(process.env.OUTDATED || 50);
const PACK = Number(process.env.PACK || 60);
const CONCURRENCY = Number(process.env.CONCURRENCY || 6);
const SCENARIOS = new Set((process.env.SCENARIOS || 'alone,parse,outdated,pack,gt').split(','));
const ONLY = process.env.ONLY ? new Set(process.env.ONLY.split(',')) : null;
const FRESH = Boolean(process.env.FRESH);
const TTL = Number(process.env.HTTP_TTL || 12) * 3600000;
const JDK = process.env.JDK || 'C:\\Users\\Rayner\\Tools\\jdk-25.0.4.1+1';

// ---------------------------------------------------------------------------------------------------------
// HTTP: count every api.modrinth.com request, and keep GET/POST answers on disk.

const stats = { api: 0, net: 0, cdn: 0, r429: 0, netMs: 0, cdnMs: 0 };
let httpCache = !FRESH;
const realFetch = global.fetch;
global.fetch = async (input, init = {}) => {
  const url = String(input?.url || input);
  if (!url.startsWith('https://api.modrinth.com/')) {
    if (!url.includes('cdn.modrinth.com')) return realFetch(input, init);
    stats.cdn++;
    const t = Date.now();
    const res = await realFetch(input, init);
    const body = Buffer.from(await res.arrayBuffer()); // timed to the last byte
    stats.cdnMs += Date.now() - t;
    return new Response(body, { status: res.status, headers: res.headers });
  }
  stats.api++;
  const method = init.method || 'GET';
  const key = crypto.createHash('sha1').update(`${method} ${url} ${init.body || ''}`).digest('hex');
  const file = path.join(HTTP, `${key}.json`);
  if (httpCache) {
    try {
      // (rate headers that don't spend the budget: a cached answer is no request to Modrinth)
      if (Date.now() - fs.statSync(file).mtimeMs < TTL) return new Response(fs.readFileSync(file), { status: 200, headers: { 'content-type': 'application/json', 'x-ratelimit-remaining': '300', 'x-ratelimit-reset': '60' } });
    } catch {
      // not cached
    }
  }
  stats.net++;
  const t = Date.now();
  const res = await realFetch(input, init);
  stats.netMs += Date.now() - t;
  if (res.status === 429) stats.r429++;
  if (!res.ok || !httpCache) return res;
  const body = await res.text();
  fs.writeFileSync(file, body);
  return new Response(body, { status: res.status, headers: res.headers });
};

const instances = require('../src/main/instances');
const modcheck = require('../src/main/modcheck');
const versionsMod = require('../src/main/versions');
const { downloadFile } = require('../src/main/download');
const { scan, modrinthFetch, knownSlug } = modcheck._internal;

const API = 'https://api.modrinth.com/v2';
const q = (v) => encodeURIComponent(JSON.stringify(v));
const api = async (p) => {
  try {
    return await (await modrinthFetch(API + p)).json();
  } catch (err) {
    if (err.status === 404) return null;
    throw err;
  }
};
const sha1 = (buf) => crypto.createHash('sha1').update(buf).digest('hex');
const norm = (s) => String(s || '').toLowerCase().replace(/[^a-z0-9]/g, '');
const byDate = (a, b) => String(b.date_published).localeCompare(String(a.date_published));
const primary = (v) => (v.files || []).find((f) => f.primary) || (v.files || [])[0];
const sec = (ms) => `${(ms / 1000).toFixed(1)}s`;

async function pool(items, n, fn) {
  let next = 0;
  const out = new Array(items.length);
  await Promise.all(
    Array.from({ length: Math.min(n, items.length) }, async () => {
      while (next < items.length) {
        const i = next++;
        out[i] = await fn(items[i], i);
      }
    })
  );
  return out;
}

const versionCache = new Map();
async function fabricVersions(projectId, mcs) {
  const key = `${projectId} ${mcs.join(',')}`;
  if (!versionCache.has(key)) versionCache.set(key, api(`/project/${encodeURIComponent(projectId)}/version?loaders=${q(['fabric'])}&game_versions=${q(mcs)}`).then((l) => (l || []).sort(byDate)));
  return versionCache.get(key);
}

/** A Modrinth version's primary jar in JARS (downloaded once). */
async function fetchJar(version) {
  const file = primary(version);
  const dest = path.join(JARS, `${file.hashes.sha1}.jar`);
  if (!fs.existsSync(dest)) await downloadFile({ url: file.url, path: dest, sha1: file.hashes.sha1, size: file.size });
  return { path: dest, file };
}

const jarMods = new Map();
function readJarFile(p) {
  if (!jarMods.has(p)) jarMods.set(p, modcheck.readJar(fs.readFileSync(p)).mods);
  return jarMods.get(p);
}

/** Keeps a copy of a jar in JARS (by sha1) for the parse and ground-truth passes. */
function keepJar(file) {
  const buf = fs.readFileSync(file);
  const h = sha1(buf);
  const dest = path.join(JARS, `${h}.jar`);
  if (!fs.existsSync(dest)) fs.writeFileSync(dest, buf);
  return { sha1: h, path: dest };
}

// ---------------------------------------------------------------------------------------------------------
// The popular mods.

async function topMods(mc, n) {
  const hits = [];
  const facets = q([['project_type:mod'], ['categories:fabric'], [`versions:${mc}`]]);
  for (let offset = 0; offset < n; offset += 100) {
    const res = await api(`/search?facets=${facets}&index=downloads&limit=${Math.min(100, n - offset)}&offset=${offset}`);
    hits.push(...(res?.hits || []));
  }
  const mods = await pool(hits.slice(0, n), 8, async (hit, rank) => {
    const m = { mc, rank: rank + 1, projectId: hit.project_id, slug: hit.slug, title: hit.title, library: (hit.categories || []).includes('library') };
    const list = await fabricVersions(hit.project_id, [mc]);
    if (!list.length) return { ...m, skip: `no Fabric build for ${mc} on Modrinth (the project lists ${mc} for another loader)` };
    m.version = list[0];
    const { path: p, file } = await fetchJar(m.version);
    m.jar = p;
    m.file = file;
    m.mods = readJarFile(p);
    if (!m.mods.length) return { ...m, skip: 'jar has no fabric.mod.json (not a Fabric mod jar)' };
    return m;
  });
  return mods;
}

// ---------------------------------------------------------------------------------------------------------
// Instances.

const javaFor = new Map();
const loaderFor = new Map();
async function makeInstance(name, mc) {
  if (!loaderFor.has(mc)) loaderFor.set(mc, await versionsMod.latestFabricLoader(mc));
  const inst = instances.create({ name: name.slice(0, 40), mcVersion: mc, loader: 'fabric' });
  instances.update(inst.id, { loaderVersion: loaderFor.get(mc) });
  if (!javaFor.has(mc)) javaFor.set(mc, await modcheck.javaMajorFor(instances.get(inst.id)));
  return instances.get(inst.id);
}

const modsDir = (inst) => path.join(instances.dir(inst.id), 'mods');
function enabledJars(inst) {
  return fs
    .readdirSync(modsDir(inst))
    .filter((f) => f.endsWith('.jar'))
    .map((f) => ({ file: f, ...keepJar(path.join(modsDir(inst), f)) }));
}

/** The raw problems of an instance as it is on disk (what run() turns into items). */
function problemsOf(inst) {
  const instance = instances.get(inst.id);
  const { jars } = scan(inst.id, instance);
  const state = { jars, mc: modcheck.normalizeMinecraft(instance.mcVersion), mcLabel: instance.mcVersion, loader: instance.loaderVersion, java: javaFor.get(instance.mcVersion) };
  return { state, problems: modcheck.check(state) };
}

const hard = (r) => r.ok || r.items.every((i) => i.soft);

/** Runs the check, Fix all and a fresh check. */
async function checkAndFix(inst) {
  const java = javaFor.get(inst.mcVersion);
  const s0 = { ...stats };
  const t0 = Date.now();
  const r0 = await modcheck.run(inst.id, { javaMajor: java, onProgress: process.env.PROGRESS ? (stage) => console.log(`    [${inst.name}] ${stage}`) : undefined });
  const checkMs = Date.now() - t0;
  const before = problemsOf(inst);
  let after = r0;
  let fixMs = 0;
  if (!r0.ok && r0.plan.actions.length) {
    const t1 = Date.now();
    after = await modcheck.applyFixes(inst.id, 'all');
    fixMs = Date.now() - t1;
  }
  const final = r0.ok ? r0 : await modcheck.run(inst.id, { javaMajor: java });
  return { r0, before, after, final, finalProblems: problemsOf(inst).problems, checkMs, fixMs, api: stats.api - s0.api, net: stats.net - s0.net };
}

// ---------------------------------------------------------------------------------------------------------
// Independent look at Modrinth: is there really no build that provides a dependency?

function provides(mods, id) {
  const out = [];
  for (const m of mods) {
    if (m.environment === 'server') continue;
    if (m.id === id || m.provides.includes(id) || (id === 'fabric' && m.id === 'fabric-api')) out.push(m.version);
  }
  return out;
}

const providerMemo = new Map();
async function providerExists(depId, value, mc, ownerVersion) {
  const key = `${depId} ${JSON.stringify(value)} ${mc} ${ownerVersion?.id}`;
  if (!providerMemo.has(key)) providerMemo.set(key, providerExists0(depId, value, mc, ownerVersion));
  return providerMemo.get(key);
}

async function providerExists0(depId, value, mc, ownerVersion) {
  const candidates = new Map();
  const required = (ownerVersion?.dependencies || []).filter((d) => d.project_id && d.dependency_type !== 'incompatible').map((d) => d.project_id);
  if (required.length) for (const p of (await api(`/projects?ids=${q([...new Set(required)])}`)) || []) candidates.set(p.id, p);
  for (const ref of [depId, knownSlug(depId), depId.replace(/_/g, '-')].filter(Boolean)) {
    const p = await api(`/project/${encodeURIComponent(ref)}`);
    if (p) candidates.set(p.id, p);
  }
  const facets = q([['project_type:mod'], ['categories:fabric']]);
  for (const query of new Set([depId, depId.replace(/[_-]+/g, ' ')])) {
    const res = await api(`/search?query=${encodeURIComponent(query)}&facets=${facets}&limit=20`);
    for (const h of res?.hits || []) if (norm(h.slug) === norm(depId) || norm(h.title) === norm(depId)) candidates.set(h.project_id, { id: h.project_id, slug: h.slug, title: h.title });
  }
  if (!candidates.size) return { exists: false, reason: `no Modrinth project is "${depId}"` };
  const seen = [];
  const versions = []; // every version of depId the builds looked at provide (for pack conflicts)
  let found = null;
  for (const p of candidates.values()) {
    const list = await fabricVersions(p.id, [mc]);
    if (!list.length) {
      seen.push(`${p.title || p.slug}: no Fabric build for ${mc}`);
      continue;
    }
    let provided = false;
    for (const v of list.slice(0, 6)) {
      const { path: jp } = await fetchJar(v);
      const have = provides(readJarFile(jp), depId);
      if (!have.length) continue;
      provided = true;
      versions.push(...have);
      if (!found && have.some((h) => modcheck.depMatches(value, h))) found = { project: p.slug, version: v.version_number };
    }
    seen.push(provided ? `${p.title || p.slug} for ${mc} has no ${depId} ${modcheck.describeDep(value) || ''}`.trim() : `${p.title || p.slug} doesn't provide ${depId}`);
  }
  if (found) return { exists: true, ...found, versions };
  return { exists: false, reason: seen.join('; '), versions };
}

/**
 * Is a problem genuine (nothing on Modrinth can fix it)? Returns a reason, or null when a fix should exist.
 * `newest`: jars that are already the newest build for this Minecraft version (sha1 set).
 */
async function genuine(p, state, mc, newest) {
  const jar = state.jars.find((j) => j.key === p.jarKey);
  const ownerVersion = jar?.mrVersion || null;
  switch (p.kind) {
    case 'missing':
    case 'wrong-version': {
      const r = await providerExists(p.dep.id, p.dep.value, mc, ownerVersion);
      if (!r.exists) return `${p.mod.id} needs ${p.dep.id} ${JSON.stringify(p.dep.value)}: ${r.reason}`;
      // In a pack: no build fits this mod and every other mod's needs on that id, or every fitting build
      // is broken by another mod (Nvidium wants Sodium 0.9.2-0.9.3, Sodium Extra 0.9.4+; ViaFabricPlus breaks ViaFabric)
      const others = [];
      const breakers = [];
      for (const j of state.jars) {
        if (j.key === p.jarKey || j.disabled) continue;
        for (const m of j.mods) {
          if (m.nested || m.invalid) continue;
          if (m.depends[p.dep.id] !== undefined) others.push({ id: m.id, value: m.depends[p.dep.id] });
          if (m.breaks[p.dep.id] !== undefined) breakers.push({ id: m.id, value: m.breaks[p.dep.id] });
        }
      }
      if (!others.length && !breakers.length) return null;
      const fits = (r.versions || []).filter((v) => {
        try {
          return modcheck.depMatches(p.dep.value, v) && others.every((o) => modcheck.depMatches(o.value, v)) && !breakers.some((b) => modcheck.depMatches(b.value, v));
        } catch {
          return false;
        }
      });
      if (fits.length) return null;
      return `${p.mod.id} needs ${p.dep.id} ${JSON.stringify(p.dep.value)}; no build of ${p.dep.id} on Modrinth also fits ${[...others.map((o) => `${o.id} (needs ${JSON.stringify(o.value)})`), ...breakers.map((b) => `${b.id} (breaks ${JSON.stringify(b.value)})`)].join(', ')}`;
    }
    case 'minecraft':
      return newest.has(jar?.sha1) ? `${p.mod.id}'s newest ${mc} build on Modrinth declares minecraft ${JSON.stringify(p.dep.value)}` : null;
    case 'loader': {
      const loaders = (await versionsMod.fabricLoaders(mc)).map((e) => e.loader.version);
      return loaders.some((v) => modcheck.depMatches(p.dep.value, v)) ? null : `${p.mod.id} needs Fabric Loader ${JSON.stringify(p.dep.value)}, which doesn't exist`;
    }
    case 'java':
      return `${p.mod.id} needs Java ${JSON.stringify(p.dep.value)}; ${mc} runs Java ${state.java}`;
    case 'breaks': {
      const other = state.jars.find((j) => j.key === p.other.jarKey);
      return newest.has(jar?.sha1) && newest.has(other?.sha1) ? `${p.mod.id} breaks ${p.dep.id} ${JSON.stringify(p.dep.value)} (both newest builds)` : null;
    }
    default:
      return null;
  }
}

// ---------------------------------------------------------------------------------------------------------
// Results.

const results = []; // { scenario, mc, name, status: PASS|LIMIT|FAIL|SKIP, detail }
const gtCases = []; // { name, mc, java, jars: [paths], ours: true|false }
function record(scenario, mc, name, status, detail = '') {
  results.push({ scenario, mc, name, status, detail });
  if (status !== 'PASS' || scenario === 'pack' || process.env.VERBOSE) console.log(`  ${status} [${scenario} ${mc}] ${name}${detail ? `: ${detail}` : ''}`);
}

const itemsText = (r) => r.items.map((i) => `${i.text}${i.fix ? ` => [${i.fix.label}]` : i.note ? ` (${i.note})` : ''}`).join(' | ');
const newestByMc = new Map(); // mc -> Set of sha1 of newest builds (the top mods and everything the fixes installed)

// ---------------------------------------------------------------------------------------------------------
// Scenario: alone.

async function alone(m) {
  const inst = await makeInstance(`a ${m.mc} ${m.slug}`, m.mc);
  try {
    fs.copyFileSync(m.jar, path.join(modsDir(inst), m.file.filename));
    const run = await checkAndFix(inst);
    const { r0, final, before } = run;
    const java = javaFor.get(m.mc);
    gtCases.push({ name: `alone-before ${m.mc} ${m.slug}`, mc: m.mc, java, jars: [m.jar], ours: hard(r0) });
    const finalJars = enabledJars(inst);
    gtCases.push({ name: `alone-after ${m.mc} ${m.slug}`, mc: m.mc, java, jars: finalJars.map((j) => j.path), ours: hard(final) });
    m.timing = run;
    if (run.checkMs + run.fixMs > 20000 || process.env.VERBOSE) console.log(`  ${run.checkMs + run.fixMs > 20000 ? 'slow' : 'time'}: ${m.mc} ${m.slug} check ${sec(run.checkMs)} (${r0.requests ?? 0} Modrinth requests, ${r0.downloads ?? 0} jars downloaded), Fix all ${sec(run.fixMs)}`);
    const actions = r0.plan.actions;
    const disables = actions.filter((a) => a.type === 'disable');
    const installs = actions.filter((a) => a.type === 'install' || a.type === 'update');
    for (const a of installs) {
      assert.ok(a.projectId && a.versionId && /^https:\/\/cdn\.modrinth\.com\//.test(a.url), `install from a real Modrinth project (${a.title})`);
      newestByMc.get(m.mc)?.add(a.sha1);
    }
    m.installed = installs.map((a) => a.slug);
    // Modrinth's own list of required dependencies for this version: are they in the final set?
    const finalProjects = new Set(installs.map((a) => a.projectId).concat(m.projectId));
    m.mrRequiredMissing = (m.version.dependencies || []).filter((d) => d.dependency_type === 'required' && d.project_id && !finalProjects.has(d.project_id)).map((d) => d.project_id);

    const finalOk = hard(final) && final.ok;
    // the mod is already its newest build: no update of it, no downgrades, and every library the newest
    // build unless that one can't work here
    const wrong = [];
    for (const a of actions) {
      if (a.downgrade) wrong.push(`downgrades ${a.title} to ${a.versionNumber}`);
      if (a.type === 'update' && a.file === m.file.filename) wrong.push(`replaces the mod itself with ${a.versionNumber}`);
    }
    if (finalOk) wrong.push(...(await notNewest(installs, m.mc, problemsOf(inst).state)));
    if (wrong.length) {
      record('alone', m.mc, m.slug, 'FAIL', `${wrong.join('; ')} || before: ${itemsText(r0)}`);
      return;
    }
    if (finalOk && !disables.length) {
      record('alone', m.mc, m.slug, 'PASS', VERBOSE_DETAIL(m, run));
      return;
    }
    // Something stayed broken or got turned off: only fine when Modrinth really can't fix it.
    const reasons = [];
    const unexplained = [];
    const problems = finalOk ? before.problems.filter((p) => disables.some((d) => d.file === p.jarKey)) : run.finalProblems;
    for (const p of problems) {
      const why = await genuine(p, finalOk ? before.state : problemsOf(inst).state, m.mc, newestByMc.get(m.mc));
      if (why) reasons.push(why);
      else unexplained.push(`${p.kind} ${p.mod.id}${p.dep ? `>${p.dep.id} ${JSON.stringify(p.dep.value)}` : ''}`);
    }
    if (!problems.length && disables.length) unexplained.push(`turned off ${disables.map((d) => d.file).join(', ')} with no problem behind it`);
    if (unexplained.length || !reasons.length) {
      record('alone', m.mc, m.slug, 'FAIL', `${unexplained.join('; ') || 'not clean'} || before: ${itemsText(r0)} || after: ${itemsText(final)}`);
    } else {
      m.limit = reasons.join('; ');
      record('alone', m.mc, m.slug, 'LIMIT', `${m.limit}${disables.length ? ` (turned off ${disables.map((d) => d.title).join(', ')})` : ''}`);
    }
  } catch (err) {
    record('alone', m.mc, m.slug, 'FAIL', `threw: ${err.stack || err}`);
  } finally {
    instances.remove(inst.id);
  }
}

/** Installs that aren't the newest build for this Minecraft version although the newest would work too. */
async function notNewest(installs, mc, finalState) {
  const out = [];
  for (const a of installs) {
    const newest = (await fabricVersions(a.projectId, [mc]))[0];
    if (!newest || newest.id === a.versionId) continue;
    const { path: p } = await fetchJar(newest);
    const jars = finalState.jars.map((j) => (j.sha1 === a.sha1 || j.projectId === a.projectId ? { ...j, mods: readJarFile(p), sha1: primary(newest).hashes.sha1 } : j));
    if (!modcheck.check({ ...finalState, jars }).some((x) => !x.soft)) out.push(`installs ${a.title} ${a.versionNumber}, but the newest (${newest.version_number}) works too`);
  }
  return out;
}

function VERBOSE_DETAIL(m, run) {
  if (!process.env.VERBOSE) return '';
  return `${run.r0.ok ? 'clean' : `installs ${m.installed.join(', ')}`} (${sec(run.checkMs + run.fixMs)}, ${run.api} api)`;
}

// ---------------------------------------------------------------------------------------------------------
// Scenario: outdated (a 1.21.x jar in a 26.3 instance).

const OLD_MCS = ['1.21.11', '1.21.10', '1.21.9', '1.21.8', '1.21.7', '1.21.6', '1.21.5', '1.21.4', '1.21.3', '1.21.2', '1.21.1', '1.21'];

async function outdatedCases(top) {
  const out = [];
  for (const m of top) {
    if (out.length >= OUTDATED) break;
    if (m.skip) continue;
    const list = await fabricVersions(m.projectId, OLD_MCS);
    const old = list.find((v) => !v.game_versions.includes(MC) && primary(v)?.hashes.sha1 !== m.file.hashes.sha1);
    if (old) out.push({ m, old });
  }
  return out;
}

async function outdated({ m, old }) {
  const inst = await makeInstance(`o ${m.slug}`, MC);
  try {
    const { path: oldJar, file } = await fetchJar(old);
    fs.copyFileSync(oldJar, path.join(modsDir(inst), file.filename));
    const run = await checkAndFix(inst);
    const { r0, final } = run;
    gtCases.push({ name: `outdated-after ${m.slug}`, mc: MC, java: javaFor.get(MC), jars: enabledJars(inst).map((j) => j.path), ours: hard(final) });
    const rootVersion = (m.mods.find((x) => !x.nested) || m.mods[0]).version;
    const want = `Update ${m.title} to ${modcheck.displayVersion(rootVersion)}`;
    const item = r0.items.find((i) => i.fix && i.fix.label === want);
    const action = r0.plan.actions.find((a) => a.type === 'update' && a.projectId === m.projectId);
    const problems = [];
    if (!item) problems.push(`no "${want}" fix; got ${itemsText(r0) || 'clean'}`);
    if (!action) problems.push('the plan does not update it');
    else if (action.versionId !== m.version.id) problems.push(`plan updates to ${action.versionNumber}, newest ${MC} build is ${m.version.version_number}`);
    if (!hard(final) && !m.limit) problems.push(`not clean after Fix all: ${itemsText(final)}`);
    if (problems.length) record('outdated', MC, `${m.slug} ${old.version_number}`, 'FAIL', problems.join('; '));
    else record('outdated', MC, `${m.slug} ${old.version_number}`, hard(final) ? 'PASS' : 'LIMIT', hard(final) ? '' : `clean as far as Modrinth allows: ${m.limit}`);
  } catch (err) {
    record('outdated', MC, m.slug, 'FAIL', `threw: ${err.stack || err}`);
  } finally {
    instances.remove(inst.id);
  }
}

// ---------------------------------------------------------------------------------------------------------
// Scenario: the big pack.

async function pack(mc, limits, label, members, cold = true) {
  const keep = userData;
  // cold: an empty launcher folder (no jar cache) and no HTTP cache
  if (cold) {
    userData = fs.mkdtempSync(path.join(WORK, 'cold-'));
    httpCache = false;
  }
  const timing = {};
  try {
    const inst = await makeInstance(label, mc);
    for (const m of members) fs.copyFileSync(m.jar, path.join(modsDir(inst), m.file.filename));
    const s00 = { ...stats };
    const run = await checkAndFix(inst);
    timing.check = run.checkMs;
    timing.fix = run.fixMs;
    timing.api = run.api;
    timing.net = run.net;
    timing.netMs = stats.netMs - s00.netMs;
    timing.cdn = stats.cdn - s00.cdn;
    timing.cdnMs = stats.cdnMs - s00.cdnMs;
    const s0 = { ...stats };
    const t = Date.now();
    const again = await modcheck.run(inst.id, { javaMajor: javaFor.get(mc) });
    timing.recheck = Date.now() - t;
    timing.recheckApi = stats.api - s0.api;
    const java = javaFor.get(mc);
    gtCases.push({ name: `${label} before`, mc: mc, java, jars: members.map((m) => m.jar), ours: hard(run.r0) });
    gtCases.push({ name: `${label} after`, mc: mc, java, jars: enabledJars(inst).map((j) => j.path), ours: hard(again) });
    const actions = run.r0.plan.actions;
    const disables = actions.filter((a) => a.type === 'disable');
    const counts = ['install', 'update', 'disable', 'loader'].map((k) => `${actions.filter((a) => a.type === k).length} ${k}`).join(', ');
    console.log(`  ${label}: ${members.length} mods, ${run.r0.items.length} problem item(s) before; plan: ${counts}`);
    for (const i of run.r0.items) if (process.env.VERBOSE) console.log(`    - ${i.text}${i.fix ? ` => [${i.fix.label}]` : ''}`);
    if (process.env.VERBOSE) console.log(`    plan: ${actions.map((a) => `${a.type} ${a.title} ${a.modVersion || ''}`).join(' | ')}`);
    if (process.env.VERBOSE && !again.ok) for (const i of again.items) console.log(`    after: ${i.soft ? '(soft) ' : ''}${i.text}${i.fix ? ` => [${i.fix.label}]` : ''}`);
    // every turn-off needs a reason: a genuine conflict, or a mod that can't work alone either
    const unexplained = [];
    for (const d of disables) {
      const m = members.find((x) => x.file.filename === d.file);
      if (m && limits.get(mc)?.has(m.slug)) continue;
      const ps = run.before.problems.filter((p) => p.jarKey === d.file || p.other?.jarKey === d.file);
      const why = [];
      for (const p of ps) why.push(await genuine(p, run.before.state, mc, newestByMc.get(mc)));
      if (!why.some(Boolean)) unexplained.push(`turned off ${d.title}: ${ps.map((p) => `${p.kind} ${p.mod.id}>${p.dep?.id || p.other?.id || ''}`).join(', ') || 'no problem'}`);
    }
    const remaining = [];
    for (const p of problemsOf(inst).problems) {
      const why = await genuine(p, problemsOf(inst).state, mc, newestByMc.get(mc));
      if (!why) remaining.push(`${p.kind} ${p.mod.id}${p.dep ? `>${p.dep.id}` : ''}`);
    }
    const detail = `check ${sec(timing.check)} (${timing.api} Modrinth requests, ${timing.net} over the network taking ${sec(timing.netMs)}; ${timing.cdn} jars downloaded taking ${sec(timing.cdnMs)}), Fix all ${sec(timing.fix)}, re-check ${sec(timing.recheck)} (${timing.recheckApi} requests); ${counts}${disables.length ? ` [off: ${disables.map((d) => d.title).join(', ')}]` : ''}`;
    if (unexplained.length || remaining.length) record('pack', mc, `${label}: ${members.length} mods`, 'FAIL', `${[...unexplained, ...remaining].join('; ')} || ${detail}`);
    else record('pack', mc, `${label}: ${members.length} mods`, hard(again) ? 'PASS' : 'LIMIT', detail);
    instances.remove(inst.id);
  } catch (err) {
    record('pack', mc, `${label}: ${members.length} mods`, 'FAIL', `threw: ${err.stack || err}`);
  } finally {
    if (cold) fs.rmSync(userData, { recursive: true, force: true });
    userData = keep;
    httpCache = !FRESH;
  }
  return timing;
}

// ---------------------------------------------------------------------------------------------------------
// Fabric Loader itself (FabricCheck.java).

function fabricClasspath() {
  const lib = path.join(process.env.APPDATA || '', 'Stellar Launcher', 'libraries');
  const loaderDir = path.join(lib, 'net', 'fabricmc', 'fabric-loader');
  const versions = fs.existsSync(loaderDir) ? fs.readdirSync(loaderDir).sort((a, b) => modcheck.compareVersions(b, a)) : [];
  if (!versions.length) return null;
  const loader = path.join(loaderDir, versions[0], `fabric-loader-${versions[0]}.jar`);
  const asm = [];
  const walk = (d) => {
    for (const e of fs.readdirSync(d, { withFileTypes: true })) {
      if (e.isDirectory()) walk(path.join(d, e.name));
      else if (e.name.endsWith('.jar')) asm.push(path.join(d, e.name));
    }
  };
  const asmDir = path.join(lib, 'org', 'ow2', 'asm');
  if (fs.existsSync(asmDir)) walk(asmDir);
  return { loader, version: versions[0], cp: [loader, ...asm].join(path.delimiter) };
}

function java(mode, ...args) {
  const fc = fabricClasspath();
  const exe = path.join(JDK, 'bin', process.platform === 'win32' ? 'java.exe' : 'java');
  if (!fc || !fs.existsSync(exe)) return null;
  // cwd: Fabric's logger writes fabricloader.log into the working folder
  const res = spawnSync(exe, ['-cp', fc.cp, path.join(__dirname, 'FabricCheck.java'), mode, ...args], { cwd: WORK, encoding: 'utf8', maxBuffer: 1 << 30 });
  if (res.status !== 0) throw new Error(`FabricCheck ${mode} failed: ${res.stderr.slice(0, 2000)}`);
  return res.stdout;
}

// ---------------------------------------------------------------------------------------------------------
// Scenario: parse health.

/** fabric.mod.json files that test the lenient reader: what Fabric reads, we must read the same. */
function fixtureJars() {
  const AdmZip = require('adm-zip');
  const dir = path.join(WORK, 'fixtures');
  fs.mkdirSync(dir, { recursive: true });
  const make = (name, text, nested = []) => {
    const zip = new AdmZip();
    zip.addFile('fabric.mod.json', Buffer.isBuffer(text) ? text : Buffer.from(text));
    for (const n of nested) zip.addFile(`META-INF/jars/${n.name}`, n.buffer);
    const p = path.join(dir, `${name}.jar`);
    zip.writeZip(p);
    return p;
  };
  // A zip that holds one name twice (adm-zip can't write one): stored entries, in order.
  const dupZip = (files) => {
    const zlib = require('zlib');
    const locals = [];
    const central = [];
    let offset = 0;
    for (const [name, body] of files) {
      const data = Buffer.from(body);
      const n = Buffer.from(name);
      const crc = zlib.crc32(data);
      const l = Buffer.alloc(30);
      l.writeUInt32LE(0x04034b50, 0); l.writeUInt16LE(10, 4); l.writeUInt32LE(crc, 14); l.writeUInt32LE(data.length, 18); l.writeUInt32LE(data.length, 22); l.writeUInt16LE(n.length, 26);
      const c = Buffer.alloc(46);
      c.writeUInt32LE(0x02014b50, 0); c.writeUInt16LE(20, 4); c.writeUInt16LE(10, 6); c.writeUInt32LE(crc, 16); c.writeUInt32LE(data.length, 20); c.writeUInt32LE(data.length, 24); c.writeUInt16LE(n.length, 28); c.writeUInt32LE(offset, 42);
      locals.push(l, n, data);
      central.push(c, n);
      offset += 30 + n.length + data.length;
    }
    const dir = Buffer.concat(central);
    const end = Buffer.alloc(22);
    end.writeUInt32LE(0x06054b50, 0); end.writeUInt16LE(files.length, 8); end.writeUInt16LE(files.length, 10); end.writeUInt32LE(dir.length, 12); end.writeUInt32LE(offset, 16);
    return Buffer.concat([...locals, dir, end]);
  };
  const dupInner = dupZip([
    ['fabric.mod.json', '{"schemaVersion":1,"id":"fx-dup-first","version":"1.0.0","depends":{"fx-needs-first":"*"}}'],
    ['fabric.mod.json', '{"schemaVersion":1,"id":"fx-dup-second","version":"2.0.0"}'],
  ]);
  const dupTop = (name, files) => {
    const p = path.join(dir, `${name}.jar`);
    fs.writeFileSync(p, dupZip(files));
    return p;
  };
  const inner = new (require('adm-zip'))();
  inner.addFile('fabric.mod.json', Buffer.from('{"schemaVersion":1,"id":"inner-lib","version":"2.0.0",}'));
  return [
    make('bom', Buffer.concat([Buffer.from([0xef, 0xbb, 0xbf]), Buffer.from('{"schemaVersion":1,"id":"fx-bom","version":"1.0.0","depends":{"fabricloader":">=0.15"}}')])),
    make('comments', '{\n// line comment\n"schemaVersion": 1, /* block */ "id": "fx-comments", "version": "1.0.0",\n"name": "a // b /* c */", "depends": {"minecraft": "~26.3" /* trailing */}\n}'),
    make('trailing', '{"schemaVersion":1,"id":"fx-trailing","version":"1.0.0","depends":{"fabric-api":"*",},"provides":["fx-alias",],}'),
    make('control', '{"schemaVersion":1,"id":"fx-control","version":"1.0.0","description":"tab\there\nnewline","depends":{"java":">=21"}}'),
    make('control-cr', '{"schemaVersion":1,"id":"fx-control-cr","version":"1.0.0","name":"a\r\nb\u0001c"}'),
    make('schema0', '{"id":"fx-schema0","version":"1.0.0","requires":{"fabric":"*"},"conflicts":{"other":"*"}}'),
    make('schema0-depends', '{"schemaVersion":0,"id":"fx-schema0b","version":"1.0.0","depends":{"fabric":"*"}}'),
    make('array-deps', '{"schemaVersion":1,"id":"fx-array","version":"1.0.0","depends":{"minecraft":[">=1.21 <1.22","~26.3"]},"breaks":{"optifabric":"*"}}'),
    make('weird-version', '{"schemaVersion":1,"id":"fx-weird","version":"mc26.3-1.0.0-fabric","depends":{"cloth-config":">=15.0.127"}}'),
    make('env', '{"schemaVersion":1,"id":"fx-env","version":"1.0.0","environment":"client","depends":{"fabric-api":"*"}}'),
    make('nested-trailing', '{"schemaVersion":1,"id":"fx-nested","version":"1.0.0","jars":[{"file":"META-INF/jars/inner.jar"}]}', [{ name: 'inner.jar', buffer: inner.toBuffer() }]),
    make('single-quotes', "{'schemaVersion':1,'id':'fx-single','version':'1.0.0'}"),
    make('unquoted', '{schemaVersion:1,id:"fx-unquoted",version:"1.0.0"}'),
    make('number-version', '{"schemaVersion":1,"id":"fx-number","version":1.5}'),
    make('hash-comment', '{"schemaVersion":1,"id":"fx-hash","version":"1.0.0" # hash comment\n}'),
    make('nul-in-string', Buffer.from('{"schemaVersion":1,"id":"fx-nul","version":"1.0.0","description":"a\u0000b"}')),
    make('escaped-slash', '{"schemaVersion":1,"id":"fx-escapes","version":"1.0.0","name":"a\\/b \\"q\\" \\\\","depends":{"fabricloader":">=0.16.0"}}'),
    make('dup-keys', '{"schemaVersion":1,"id":"fx-dup","version":"1.0.0","depends":{"a":"1"},"depends":{"b":"2"}}'),
    make('dup-id', '{"schemaVersion":1,"id":"fx-dup-a","version":"1.0.0","id":"fx-dup-b"}'),
    make('bad-id-upper', '{"schemaVersion":1,"id":"FX_Upper","version":"1.0.0"}'),
    make('bad-id-dots', '{"schemaVersion":1,"id":"fx.dots","version":"1.0.0"}'),
    make('bad-id-long', `{"schemaVersion":1,"id":"fx-${'x'.repeat(70)}","version":"1.0.0"}`),
    make('schema2', '{"schemaVersion":2,"id":"fx-schema2","version":"1.0.0"}'),
    make('dep-number', '{"schemaVersion":1,"id":"fx-depnum","version":"1.0.0","depends":{"a":1}}'),
    make('dep-object', '{"schemaVersion":1,"id":"fx-depobj","version":"1.0.0","depends":{"a":{"v":"1"}}}'),
    make('env-invalid', '{"schemaVersion":1,"id":"fx-env-bad","version":"1.0.0","environment":"both"}'),
    make('env-array', '{"schemaVersion":1,"id":"fx-env-arr","version":"1.0.0","environment":["client"]}'),
    make('missing-version', '{"schemaVersion":1,"id":"fx-nover"}'),
    make('empty-version', '{"schemaVersion":1,"id":"fx-emptyver","version":""}'),
    make('missing-id', '{"schemaVersion":1,"version":"1.0.0"}'),
    make('jar-missing', '{"schemaVersion":1,"id":"fx-jarmissing","version":"1.0.0","jars":[{"file":"META-INF/jars/nothere.jar"}]}'),
    make('provides-number', '{"schemaVersion":1,"id":"fx-provnum","version":"1.0.0","provides":[1]}'),
    make('bad-predicate', '{"schemaVersion":1,"id":"fx-badpred","version":"1.0.0","depends":{"a":">=1.x"}}'),
    make('bad-escape', '{"schemaVersion":1,"id":"fx-badesc","version":"1.0.0","name":"a\\qb"}'),
    make('top-array', '[{"schemaVersion":1,"id":"fx-toparr","version":"1.0.0"}]'),
    make('trailing-garbage', '{"schemaVersion":1,"id":"fx-garbage","version":"1.0.0"} xyz'),
    make('utf16-escape', '{"schemaVersion":1,"id":"fx-utf","version":"1.0.0","name":"\\u00e9\\ud83d\\ude00"}'),
    make('schema-string', '{"schemaVersion":"1","id":"fx-schemastr","version":"1.0.0"}'),
    make('schema0-string-dep', '{"id":"fx-s0","version":"1.0.0","requires":{"fabric":["*"]},"recommends":{"x":"*"}}'),
    make('id-one-char', '{"schemaVersion":1,"id":"a","version":"1.0.0"}'),
    make('id-64', `{"schemaVersion":1,"id":"a${'b'.repeat(63)}","version":"1.0.0"}`),
    make('id-underscore-digit', '{"schemaVersion":1,"id":"a_1-b","version":"1.0.0"}'),
    make('provides-bad-id', '{"schemaVersion":1,"id":"fx-provbad","version":"1.0.0","provides":["Bad.Id"]}'),
    make('env-upper', '{"schemaVersion":1,"id":"fx-envup","version":"1.0.0","environment":"CLIENT"}'),
    make('schema0-side', '{"id":"fx-side","version":"1.0.0","side":"client"}'),
    make('schema1-float', '{"schemaVersion":1.0,"id":"fx-float","version":"1.0.0"}'),
    make('number-exp', '{"schemaVersion":1,"id":"fx-exp","version":"1.0.0","custom":{"n":1e5,"m":-0.5}}'),
    make('literal-bad', '{"schemaVersion":1,"id":"fx-lit","version":"1.0.0","custom":{"n":True}}'),
    make('nested-v0', '{"id":"fx-v0jars","version":"1.0.0","jars":[{"file":"META-INF/jars/inner.jar"}]}', [{ name: 'inner.jar', buffer: inner.toBuffer() }]),
    make('nested-dup-entries', '{"schemaVersion":1,"id":"fx-dupouter","version":"1.0.0","jars":[{"file":"META-INF/jars/dup.jar"}]}', [{ name: 'dup.jar', buffer: dupInner }]),
    dupTop('top-dup-entries', [
      ['fabric.mod.json', '{"schemaVersion":1,"id":"fx-topdup-first","version":"1.0.0"}'],
      ['fabric.mod.json', '{"schemaVersion":1,"id":"fx-topdup-last","version":"1.0.0","depends":{"fx-needs-last":"*"}}'],
    ]),
    make('provides-other', '{"schemaVersion":1,"id":"fx-prov-a","version":"1.0.0","provides":["fx-prov-b"]}'),
    make('provided-target', '{"schemaVersion":1,"id":"fx-prov-b","version":"2.0.0"}'),
    make('needs-provided', '{"schemaVersion":1,"id":"fx-prov-user","version":"1.0.0","depends":{"fx-prov-b":">=1.0.0"}}'),
    make('id-provides-same', '{"schemaVersion":1,"id":"fx-same","version":"1.0.0","provides":["fx-same"]}'),
  ];
}

function walkMods(jarPath) {
  // our reader, flattened in the same order as FabricCheck: own json, then nested depth-first
  return readJarFile(jarPath).map((m) => ({ id: m.id, version: m.version, provides: m.provides, depends: m.depends, breaks: m.breaks, environment: m.environment, nested: m.nested, invalid: m.invalid }));
}

function parseHealth() {
  const fixtures = fixtureJars();
  // provides against a real id, both in the mods folder; and a mod that needs the provided id
  const fx = (n) => fixtures.find((f) => path.basename(f) === `${n}.jar`);
  for (const set of [['provides-other', 'provided-target'], ['provides-other', 'needs-provided'], ['provides-other', 'provided-target', 'needs-provided']]) {
    const jars = set.map(fx);
    const state = { jars: jars.map((j) => ({ key: path.basename(j), file: path.basename(j), mods: readJarFile(j) })), mc: MC, mcLabel: MC, loader: '0.20.1', java: 25 };
    gtCases.push({ name: `fixture set ${set.join(' + ')}`, mc: MC, java: 25, jars, ours: !modcheck.check(state).some((p) => !p.soft) });
  }
  const jars = [...new Set([...fs.readdirSync(JARS).filter((f) => f.endsWith('.jar')).map((f) => path.join(JARS, f)), ...fixtures])];
  const listFile = path.join(WORK, 'meta-list.txt');
  fs.writeFileSync(listFile, jars.join('\n'));
  const t = Date.now();
  const outText = java('meta', listFile);
  if (outText === null) {
    record('parse', '-', 'Fabric cross-check', 'SKIP', 'no JDK or fabric-loader jar');
    return null;
  }
  const fabric = new Map();
  for (const line of outText.split(/\r?\n/)) {
    if (!line.startsWith('{"jar":')) continue; // Fabric's own log lines go to stdout too
    const o = JSON.parse(line);
    if (!fabric.has(o.jar)) fabric.set(o.jar, []);
    fabric.get(o.jar).push(o);
  }
  let jarCount = 0;
  let modCount = 0;
  const envMap = { UNIVERSAL: '*', CLIENT: 'client', SERVER: 'server' };
  const arr = (v) => (Array.isArray(v) ? v : [v]);
  for (const jar of jars) {
    jarCount++;
    let ours;
    let oursBad;
    try {
      ours = walkMods(jar);
      oursBad = ours.filter((m) => m.invalid);
      ours = ours.filter((m) => !m.invalid);
    } catch (err) {
      record('parse', '-', path.basename(jar), 'FAIL', `our reader threw: ${err.message}`);
      continue;
    }
    const theirs = fabric.get(jar.replace(/\//g, path.sep)) || fabric.get(jar) || [];
    const errors = theirs.filter((o) => o.error);
    const good = theirs.filter((o) => !o.error);
    const name = path.basename(jar);
    const problems = [];
    // Fabric refuses a json: a real launch stops with an error, so we must flag the same ones
    if (errors.length !== oursBad.length) {
      problems.push(`Fabric can't read ${errors.length} [${errors.map((e) => `${e.chain.join('>') || 'fabric.mod.json'}: ${e.error.replace(/Error reading fabric.mod.json file for mod at .*? <- /, '').slice(0, 160)}`).join('; ')}], we flag ${oursBad.length} [${oursBad.map((m) => m.invalid).join('; ')}]`);
    }
    if (good.length !== ours.length) {
      problems.push(`we read ${ours.length} mod(s) [${ours.map((m) => m.id).join(',')}], Fabric ${good.length} [${good.map((m) => m.id).join(',')}]`);
    } else {
      good.forEach((f, i) => {
        const o = ours[i];
        modCount++;
        const diffs = [];
        if (o.id !== f.id) diffs.push(`id ${o.id} vs ${f.id}`);
        let ourVersion;
        try {
          ourVersion = modcheck.parseVersion(o.version);
        } catch {
          ourVersion = { friendly: '<invalid>', semantic: false };
        }
        if (ourVersion.friendly !== f.version || ourVersion.semantic !== f.semantic) diffs.push(`version ${JSON.stringify(o.version)} -> ${ourVersion.friendly}/${ourVersion.semantic} vs ${f.version}/${f.semantic}`);
        if (o.environment !== envMap[f.env]) diffs.push(`environment ${o.environment} vs ${f.env}`);
        if (JSON.stringify([...o.provides].sort()) !== JSON.stringify([...f.provides].sort())) diffs.push(`provides ${o.provides} vs ${f.provides}`);
        for (const [kind, mine, fab] of [['depends', o.depends, f.depends], ['breaks', o.breaks, f.breaks]]) {
          const a = Object.fromEntries(Object.entries(mine).map(([k, v]) => [k, arr(v)]));
          const keys = new Set([...Object.keys(a), ...Object.keys(fab)]);
          for (const k of keys) if (JSON.stringify(a[k]) !== JSON.stringify(fab[k])) diffs.push(`${kind}.${k} ${JSON.stringify(a[k])} vs ${JSON.stringify(fab[k])}`);
        }
        if (diffs.length) problems.push(`${f.id}${f.chain.length ? ` (in ${f.chain.join('>')})` : ''}: ${diffs.join(', ')}`);
      });
    }
    const fixture = fixtures.includes(jar);
    if (fixture) {
      // and Fabric's resolver must agree on whether it starts (an unreadable json, even nested, stops it)
      const state = { jars: [{ key: name, file: name, mods: readJarFile(jar) }], mc: MC, loader: fabricClasspath()?.version || null, java: 25 };
      gtCases.push({ name: `fixture ${name}`, mc: MC, java: 25, jars: [jar], ours: !modcheck.check(state).some((p) => !p.soft) });
    }
    if (problems.length) record('parse', '-', fixture ? `fixture ${name}` : name, 'FAIL', problems.join(' | '));
    else record('parse', '-', fixture ? `fixture ${name}` : name, 'PASS', errors.length ? `both refuse: ${oursBad.map((m) => m.invalid).join('; ')}` : '');
  }
  console.log(`  parse: ${jarCount} jars, ${modCount} fabric.mod.json files compared with Fabric's ModMetadataParser (${sec(Date.now() - t)})`);
  return fabric;
}

function predicateHealth(fabric) {
  // every predicate Fabric read, against every version string we have for that mod id (and a sample of others)
  const versionsById = new Map();
  const allVersions = new Set();
  const addV = (id, v) => {
    if (v === '' || v == null) return;
    if (!versionsById.has(id)) versionsById.set(id, new Set());
    versionsById.get(id).add(v);
    allVersions.add(v);
  };
  for (const p of jarMods.keys()) for (const m of jarMods.get(p)) {
    addV(m.id, m.version);
    for (const pr of m.provides) addV(pr, m.version);
  }
  const loaders = JSON.parse(fs.readFileSync(path.join(userData, 'meta', `fabric-loader-${MC}.json`), 'utf8')).map((e) => e.loader.version);
  for (const v of loaders) addV('fabricloader', v);
  for (const v of [MC, ...OTHER_MCS, '26.4', '26.2', '26.1', '1.21', '1.20.1', '26.3.1', '26.3-rc.1', '1.21.11-rc.1']) addV('minecraft', v);
  for (const v of ['17', '21', '25', '26']) addV('java', v);
  const preds = new Map(); // predicate -> set of ids
  for (const list of fabric.values()) for (const o of list) {
    if (o.error) continue;
    for (const deps of [o.depends, o.breaks]) for (const [id, ps] of Object.entries(deps)) for (const p of ps) {
      if (!preds.has(p)) preds.set(p, new Set());
      preds.get(p).add(id === 'fabric-loader' ? 'fabricloader' : id === 'fabric' ? 'fabric-api' : id);
    }
  }
  const sample = [...allVersions].sort().filter((_, i) => i % Math.max(1, Math.floor(allVersions.size / 60)) === 0);
  const lines = [];
  const seen = new Set();
  for (const [p, ids] of preds) {
    const vs = new Set(sample);
    for (const id of ids) for (const v of versionsById.get(id) || []) vs.add(v);
    for (const v of vs) {
      const line = `P\t${p}\t${v}`;
      if (!/[\t\n\r]/.test(p + v) && !seen.has(line)) {
        seen.add(line);
        lines.push(line);
      }
    }
  }
  // ordering: every pair of versions of the same mod id
  for (const vs of versionsById.values()) {
    const list = [...vs].filter((v) => !/[\t\n\r]/.test(v)).slice(0, 40);
    for (let i = 0; i < list.length; i++) for (let j = i + 1; j < list.length; j++) lines.push(`C\t${list[i]}\t${list[j]}`);
  }
  const file = path.join(WORK, 'pairs.txt');
  fs.writeFileSync(file, lines.join('\n'));
  const t = Date.now();
  const answers = java('pred', file).split(/\r?\n/);
  let mismatches = 0;
  const shown = [];
  lines.forEach((line, i) => {
    const [kind, a, b] = line.split('\t');
    let mine;
    if (kind === 'P') {
      let pred;
      try {
        pred = modcheck.parsePredicate(a);
      } catch {
        pred = null;
      }
      if (!pred) mine = 'E';
      else {
        let v;
        try {
          v = modcheck.parseVersion(b);
        } catch {
          v = null;
        }
        mine = v ? (modcheck.predicateTest(pred, v) ? '1' : '0') : 'V';
      }
    } else {
      const s = modcheck.compareVersions(a, b);
      mine = String(s < 0 ? -1 : s > 0 ? 1 : 0);
    }
    if (mine !== answers[i]) {
      mismatches++;
      if (shown.length < 30) shown.push(`${line.replace(/\t/g, ' | ')} -> ours ${mine}, Fabric ${answers[i]}`);
    }
  });
  const pCount = lines.filter((l) => l[0] === 'P').length;
  const detail = `${preds.size} distinct predicates, ${pCount} predicate tests + ${lines.length - pCount} version comparisons against Fabric's VersionPredicate/Version (${sec(Date.now() - t)})`;
  console.log(`  predicates: ${detail}`);
  if (mismatches) record('parse', '-', 'predicates', 'FAIL', `${mismatches} differ: ${shown.join(' ; ')}`);
  else record('parse', '-', 'predicates', 'PASS', detail);
}

// ---------------------------------------------------------------------------------------------------------
// Ground truth.

function groundTruth() {
  const fc = fabricClasspath();
  const file = path.join(WORK, 'cases.txt');
  const lines = [];
  gtCases.forEach((c, i) => {
    lines.push(`CASE\t${i}\t${c.mc}\t${c.java || 25}`, ...c.jars, 'END');
  });
  fs.writeFileSync(file, lines.join('\n'));
  const t = Date.now();
  const out = java('resolve', file, fc?.loader || '');
  if (out === null) {
    record('gt', '-', 'Fabric resolver', 'SKIP', 'no JDK or fabric-loader jar');
    return;
  }
  const verdicts = new Map();
  for (const line of out.split(/\r?\n/)) {
    const m = /^RESULT\t(\d+)\t(OK|FAIL)\t(.*)$/.exec(line);
    if (m) verdicts.set(Number(m[1]), { ok: m[2] === 'OK', text: m[3] });
  }
  let agree = 0;
  let afterOk = 0;
  let afterTotal = 0;
  gtCases.forEach((c, i) => {
    const v = verdicts.get(i);
    if (!v) return record('gt', c.mc, c.name, 'FAIL', 'no answer from Fabric');
    const after = /(-| )after/.test(c.name);
    if (after) {
      afterTotal++;
      if (v.ok) afterOk++;
    }
    if (v.ok === c.ours) {
      agree++;
      record('gt', c.mc, c.name, 'PASS', process.env.VERBOSE ? (v.ok ? `Fabric loads ${v.text.split(' ').length} mods` : 'Fabric refuses it too') : '');
    } else {
      record('gt', c.mc, c.name, 'FAIL', `we say ${c.ours ? 'clean' : 'broken'}, Fabric ${v.ok ? 'loads it' : `refuses: ${v.text.replace(/\\n/g, ' ').slice(0, 600)}`}`);
    }
  });
  console.log(`  ground truth: Fabric Loader ${fc.version} resolver on ${gtCases.length} mod sets, agrees with us on ${agree}; ${afterOk}/${afterTotal} fixed sets load (${sec(Date.now() - t)})`);
}

// ---------------------------------------------------------------------------------------------------------

(async () => {
  const started = Date.now();
  console.log(`cache: ${CACHE}\nMinecraft ${MC} (top ${TOP263}) + ${OTHER_MCS.join(', ')} (top ${TOPOTHER}); scenarios: ${[...SCENARIOS].join(', ')}`);
  const lists = new Map();
  const tl = Date.now();
  for (const [mc, n] of [[MC, TOP263], ...OTHER_MCS.map((m) => [m, TOPOTHER])]) {
    if (!SCENARIOS.has('alone') && !SCENARIOS.has('pack') && mc !== MC) continue;
    const list = await topMods(mc, n);
    lists.set(mc, list);
    newestByMc.set(mc, new Set(list.filter((m) => !m.skip).map((m) => m.file.hashes.sha1)));
    for (const m of list) if (m.skip) record('alone', mc, m.slug, 'SKIP', m.skip);
  }
  console.log(`popular lists ready (${sec(Date.now() - tl)}, ${stats.api} api requests, ${stats.net} over the network)`);

  const limits = new Map(); // mc -> Map(slug -> why)
  if (SCENARIOS.has('alone')) {
    for (const [mc, list] of lists) {
      const t = Date.now();
      const todo = list.filter((m) => !m.skip && (!ONLY || ONLY.has(m.slug)));
      const s0 = { ...stats };
      await pool(todo, CONCURRENCY, alone);
      limits.set(mc, new Map(todo.filter((m) => m.limit).map((m) => [m.slug, m.limit])));
      const times = todo.filter((m) => m.timing).map((m) => m.timing.checkMs + m.timing.fixMs).sort((a, b) => a - b);
      const mrOnly = todo.filter((m) => m.mrRequiredMissing?.length);
      if (mrOnly.length) {
        const titles = new Map((await api(`/projects?ids=${q([...new Set(mrOnly.flatMap((m) => m.mrRequiredMissing))])}`) || []).map((p) => [p.id, p.slug]));
        console.log(`  note ${mc}: ${mrOnly.length} mod(s) list a required dependency on Modrinth that their fabric.mod.json doesn't need, so Fabric loads them without it and nothing is installed: ${mrOnly.map((m) => `${m.slug} (${m.mrRequiredMissing.map((id) => titles.get(id) || id).join(', ')})`).join('; ')}`);
      }
      console.log(`alone ${mc}: ${todo.length} mods in ${sec(Date.now() - t)} (${stats.api - s0.api} api requests, ${stats.net - s0.net} network, ${stats.r429} 429s so far); per mod check+fix median ${sec(times[times.length >> 1] || 0)}, max ${sec(times[times.length - 1] || 0)}`);
    }
  }
  if (SCENARIOS.has('outdated')) {
    const t = Date.now();
    const cases = await outdatedCases(lists.get(MC).filter((m) => !ONLY || ONLY.has(m.slug)));
    await pool(cases, CONCURRENCY, outdated);
    console.log(`outdated: ${cases.length} mods in ${sec(Date.now() - t)}`);
  }
  if (SCENARIOS.has('pack')) {
    const usable = (mc) => (lists.get(mc) || []).filter((m) => !m.skip);
    if (!process.env.PACK_MC) await pack(MC, limits, 'top pack', usable(MC).slice(0, PACK));
    // harder: the top mods that aren't libraries, so nearly every dependency has to come from the fixes
    if (!process.env.PACK_MC) await pack(MC, limits, 'no-library pack', usable(MC).filter((m) => !m.library).slice(0, PACK));
    for (const mc of OTHER_MCS) if (usable(mc).length && (!process.env.PACK_MC || process.env.PACK_MC === mc)) await pack(mc, limits, `no-library pack ${mc}`, usable(mc).filter((m) => !m.library).slice(0, PACK));
    // everything at once (PACK_ALL=1): every top mod in one instance, conflicts and all
    if (process.env.PACK_ALL) await pack(MC, limits, 'everything pack', usable(MC), false);
  }
  let fabric = null;
  if (SCENARIOS.has('parse')) {
    fabric = parseHealth();
    if (fabric) predicateHealth(fabric);
  }
  if (SCENARIOS.has('gt') && gtCases.length) groundTruth();

  // summary
  console.log('\n==== summary ====');
  const keys = [...new Set(results.map((r) => `${r.scenario} ${r.mc}`))];
  for (const k of keys) {
    const rs = results.filter((r) => `${r.scenario} ${r.mc}` === k);
    const c = (s) => rs.filter((r) => r.status === s).length;
    console.log(`${k.padEnd(16)} PASS ${c('PASS')}  LIMIT ${c('LIMIT')}  FAIL ${c('FAIL')}  SKIP ${c('SKIP')}`);
  }
  const limitsList = results.filter((r) => r.status === 'LIMIT');
  if (limitsList.length) {
    console.log('\nexpected limits:');
    for (const r of limitsList) console.log(`  [${r.scenario} ${r.mc}] ${r.name}: ${r.detail}`);
  }
  const fails = results.filter((r) => r.status === 'FAIL');
  if (fails.length) {
    console.log('\nfailures:');
    for (const r of fails) console.log(`  [${r.scenario} ${r.mc}] ${r.name}: ${r.detail}`);
  }
  console.log(`\nModrinth: ${stats.api} api requests (${stats.net} over the network, ${stats.api - stats.net} from the test's disk cache), ${stats.r429} answered 429, ${stats.cdn} jar downloads. Total ${sec(Date.now() - started)}.`);
  fs.writeFileSync(path.join(CACHE, 'last-results.json'), JSON.stringify(results, null, 1));
  console.log(`modcheck popular sweep: ${results.filter((r) => r.status === 'PASS').length} passed, ${limitsList.length} expected limits, ${fails.length} failed, ${results.filter((r) => r.status === 'SKIP').length} skipped`);
  process.exit(fails.length ? 1 : 0);
})().catch((err) => {
  console.error(err);
  process.exit(1);
});
