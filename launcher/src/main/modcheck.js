// Mod check: finds mods that won't load together before Minecraft starts (and after a crash), and works out
// fixes on Modrinth, always the newest version that works with this Minecraft version.
//
// The version rules copy Fabric Loader's own (SemanticVersionImpl, VersionParser, VersionPredicateParser and
// VersionComparisonOperator): SemVer with pre-release ordering and .x wildcards, and for versions that aren't
// SemVer, plain string comparison (and equality only for the inclusive operators).
//
// Fixes are planned on a copy of the mod set and checked again with the real fabric.mod.json of every jar
// the plan would add (downloaded into a cache), until nothing is wrong or nothing more can be done. So
// "Fix all" gives a set that loads, and each fix also brings what its new jars need.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const AdmZip = require('adm-zip');
const { fetchJson, downloadFile, USER_AGENT } = require('./download');
const { isNetworkError, isBusyError } = require('./friendly');

const API = 'https://api.modrinth.com/v2';

// ---------------------------------------------------------------------------------------------------------
// Versions and version predicates, exactly as Fabric Loader reads them.

const WILDCARD = -2147483648; // Integer.MIN_VALUE in SemanticVersionImpl.COMPONENT_WILDCARD
const INT_MAX = 2147483647;
const DOT_SEPARATED_ID = /^(?:|[-0-9A-Za-z]+(?:\.[-0-9A-Za-z]+)*)$/;
const UNSIGNED_INTEGER = /^(?:0|[1-9][0-9]*)$/;

class VersionError extends Error {}

class SemVer {
  constructor(components, prerelease, build) {
    if (!components.length || components[0] === WILDCARD) throw new VersionError(`Invalid components: ${components}`);
    this.semantic = true;
    this.components = components;
    this.prerelease = prerelease; // null, or a string ('' sorts before every other pre-release)
    this.build = build;
    let s = components.map((c) => (c === WILDCARD ? 'x' : String(c))).join('.');
    if (prerelease !== null) s += `-${prerelease}`;
    if (build !== null) s += `+${build}`;
    this.friendly = s;
  }

  component(pos) {
    if (pos >= this.components.length) return this.components[this.components.length - 1] === WILDCARD ? WILDCARD : 0;
    return this.components[pos];
  }

  hasWildcard() {
    return this.components.some((c) => c < 0);
  }
}

class StringVersion {
  constructor(text) {
    this.semantic = false;
    this.friendly = text;
  }
}

/** new SemanticVersionImpl(version, storeX): throws VersionError when the text isn't Fabric SemVer. */
function parseSemantic(input, storeX) {
  let version = String(input);
  let build = null;
  let prerelease = null;
  const plus = version.indexOf('+');
  if (plus >= 0) {
    build = version.slice(plus + 1);
    version = version.slice(0, plus);
  }
  const dash = version.indexOf('-');
  if (dash >= 0) {
    prerelease = version.slice(dash + 1);
    version = version.slice(0, dash);
  }
  if (prerelease !== null && !DOT_SEPARATED_ID.test(prerelease)) throw new VersionError(`Invalid prerelease string '${prerelease}'!`);
  if (version.endsWith('.')) throw new VersionError('Negative version number component found!');
  if (version.startsWith('.')) throw new VersionError('Missing version component!');
  const parts = version.split('.');
  const components = new Array(parts.length);
  let firstWildcard = -1;
  for (let i = 0; i < parts.length; i++) {
    const part = parts[i];
    if (storeX) {
      if (part === 'x' || part === 'X' || part === '*') {
        if (prerelease !== null) throw new VersionError('Pre-release versions are not allowed to use X-ranges!');
        components[i] = WILDCARD;
        if (firstWildcard < 0) firstWildcard = i;
        continue;
      } else if (i > 0 && components[i - 1] === WILDCARD) {
        throw new VersionError('Interjacent wildcard (1.x.2) are disallowed!');
      }
    }
    if (!part.trim()) throw new VersionError('Missing version number component!');
    if (!/^[0-9]+$/.test(part)) throw new VersionError(`Could not parse version number component '${part}'!`);
    const n = Number(part);
    if (n > INT_MAX) throw new VersionError(`Could not parse version number component '${part}'!`);
    components[i] = n;
  }
  if (storeX && components.length === 1 && components[0] === WILDCARD) throw new VersionError("Versions of form 'x' or 'X' not allowed!");
  // strip extra wildcards (1.x.x -> 1.x)
  const kept = firstWildcard > 0 && components.length > firstWildcard + 1 ? components.slice(0, firstWildcard + 1) : components;
  if (kept[0] === WILDCARD) {
    // Fabric builds these ("x.x") but can't use them in a predicate; nothing it would accept as a mod version
    return Object.assign(Object.create(SemVer.prototype), { semantic: true, components: kept, prerelease, build, friendly: kept.map(() => 'x').join('.') });
  }
  return new SemVer(kept, prerelease, build);
}

/** VersionParser.parse: SemVer when it can be, otherwise a plain string version. */
function parseVersion(text, storeX = false) {
  if (text == null || text === '') throw new VersionError('Version must be a non-empty string!');
  try {
    return parseSemantic(text, storeX);
  } catch (err) {
    if (err instanceof VersionError) return new StringVersion(String(text));
    throw err;
  }
}

const javaCompareStrings = (a, b) => (a < b ? -1 : a > b ? 1 : 0);

/** Version.compareTo: < 0, 0 or > 0. Build metadata never counts. */
function compareVersions(a, b) {
  if (typeof a === 'string') a = parseVersion(a);
  if (typeof b === 'string') b = parseVersion(b);
  if (!a.semantic || !b.semantic) return javaCompareStrings(a.friendly, b.friendly);
  const n = Math.max(a.components.length, b.components.length);
  for (let i = 0; i < n; i++) {
    const first = a.component(i);
    const second = b.component(i);
    if (first === WILDCARD || second === WILDCARD) continue;
    if (first !== second) return first < second ? -1 : 1;
  }
  const pa = a.prerelease;
  const pb = b.prerelease;
  if (pa === null && pb === null) return 0;
  if (pa !== null && pb !== null) {
    // java.util.StringTokenizer skips empty tokens
    const ta = pa.split('.').filter(Boolean);
    const tb = pb.split('.').filter(Boolean);
    let i = 0;
    for (; i < ta.length; i++) {
      if (i >= tb.length) return 1;
      const partA = ta[i];
      const partB = tb[i];
      if (UNSIGNED_INTEGER.test(partA)) {
        if (UNSIGNED_INTEGER.test(partB)) {
          if (partA.length !== partB.length) return partA.length < partB.length ? -1 : 1;
        } else {
          return -1;
        }
      } else if (UNSIGNED_INTEGER.test(partB)) {
        return 1;
      }
      const c = javaCompareStrings(partA, partB);
      if (c !== 0) return c;
    }
    return i < tb.length ? -1 : 0;
  }
  if (pa !== null) return b.hasWildcard() ? 0 : -1;
  return a.hasWildcard() ? 0 : 1;
}

const OPERATORS = ['>=', '<=', '>', '<', '=', '~', '^']; // longest first, like VersionComparisonOperator.values()
const MIN_INCLUSIVE = new Set(['>=', '=', '~', '^']);
const MAX_INCLUSIVE = new Set(['<=', '=']);
const ANY = Object.freeze({ any: true, terms: [] });

/** VersionPredicateParser.parse: space-separated terms that must all hold. Throws VersionError when invalid. */
function parsePredicate(text) {
  if (typeof text !== 'string') throw new VersionError('A version predicate must be a string');
  if (text === '' || text === '*') return ANY;
  const terms = [];
  for (let s of text.split(' ')) {
    s = s.replace(/^[\u0000- ]+|[\u0000- ]+$/g, ''); // String.trim()
    if (!s || s === '*') continue;
    let op = '=';
    for (const o of OPERATORS) {
      if (s.startsWith(o)) {
        op = o;
        s = s.slice(o.length);
        break;
      }
    }
    let version = parseVersion(s, true);
    if (version.semantic) {
      if (version.hasWildcard()) {
        if (op !== '=') throw new VersionError(`Invalid predicate: ${text}, version ranges with wildcards (.X) require using the equality operator or no operator at all!`);
        const count = version.components.length;
        const kept = version.components.slice(0, count - 1);
        const base = new SemVer(kept, '', version.build); // throws for "x.x", as Fabric does
        if (count <= 3) {
          op = count === 2 ? '^' : '~';
          version = base;
        } else {
          terms.push({ op: '>=', version: base });
          const next = kept.slice();
          next[next.length - 1]++;
          version = new SemVer(next, '', null);
          op = '<';
        }
      }
    } else if (!MIN_INCLUSIVE.has(op) && !MAX_INCLUSIVE.has(op)) {
      throw new VersionError(`Invalid predicate: ${text}, version ranges need to be semantic version compatible to use operators that exclude the bound!`);
    } else {
      op = '=';
    }
    terms.push({ op, version });
  }
  return terms.length ? { any: false, terms } : ANY;
}

/** VersionComparisonOperator.test(a, b). */
function operatorTest(op, a, b) {
  if (a.semantic && b.semantic) {
    const c = compareVersions(a, b);
    switch (op) {
      case '>=': return c >= 0;
      case '<=': return c <= 0;
      case '>': return c > 0;
      case '<': return c < 0;
      case '=': return c === 0;
      case '~': return c >= 0 && a.component(0) === b.component(0) && a.component(1) === b.component(1);
      case '^': return c >= 0 && a.component(0) === b.component(0);
      default: return false;
    }
  }
  if (MIN_INCLUSIVE.has(op) || MAX_INCLUSIVE.has(op)) return a.friendly === b.friendly;
  return false;
}

function predicateTest(predicate, version) {
  if (typeof predicate === 'string') predicate = parsePredicate(predicate);
  if (typeof version === 'string') version = parseVersion(version);
  return predicate.any || predicate.terms.every((t) => operatorTest(t.op, version, t.version));
}

/**
 * Does `version` meet a fabric.mod.json dependency value: one predicate string, or a list of them (any one
 * is enough)? Throws VersionError when the value can't be read.
 */
function depMatches(value, version) {
  const list = Array.isArray(value) ? value : [value];
  const v = typeof version === 'string' ? (version === '' ? new StringVersion('') : parseVersion(version)) : version;
  return list.some((p) => predicateTest(parsePredicate(p), v));
}

/** The Minecraft version as Fabric names it (McVersionLookup), or null when we can't be sure (old snapshots). */
function normalizeMinecraft(id) {
  const v = String(id || '').trim();
  if (/^\d+\.\d+(?:\.\d+)?$/.test(v)) return v;
  let m = /^(\d{2}\.\d+(?:\.\d+)?)-(snapshot|pre|rc)-(\d+)$/.exec(v);
  if (m) return `${m[1]}-${m[2] === 'snapshot' ? 'alpha' : m[2]}.${m[3]}`;
  m = /^(1\.\d+(?:\.\d+)?)-pre(\d+)$/.exec(v) || /^(1\.\d+(?:\.\d+)?) Pre-?[Rr]elease (\d+)$/.exec(v);
  if (m) return `${m[1]}-beta.${m[2]}`;
  m = /^(1\.\d+(?:\.\d+)?)-rc(\d+)$/.exec(v) || /^(1\.\d+(?:\.\d+)?) Release Candidate (\d+)$/.exec(v);
  if (m) return `${m[1]}-rc.${m[2]}`;
  return null;
}

// ---------------------------------------------------------------------------------------------------------
// Plain words for versions and predicates.

/** "0.9.4+mc26.3" -> "0.9.4", "26.3-" -> "26.3". */
function displayVersion(text) {
  const s = String(text ?? '');
  try {
    const v = parseSemantic(s, false);
    let out = v.components.join('.');
    if (v.prerelease) out += `-${v.prerelease}`;
    return out;
  } catch {
    return s;
  }
}

function describeTerm(t, wildcardish) {
  const v = displayVersion(t.version.friendly);
  const major = t.version.semantic ? t.version.component(0) : null;
  const minor = t.version.semantic ? t.version.component(1) : null;
  switch (t.op) {
    case '>=': return `${v} or newer`;
    case '>': return `newer than ${v}`;
    case '<=': return `${v} or older`;
    case '<': return `older than ${v}`;
    // "~1.21" is every 1.21.x; "~1.21.3" starts part way
    case '~': return wildcardish || t.version.components.length <= 2 ? `${major}.${minor}.x` : `${v} or a newer ${major}.${minor}.x`;
    case '^': return wildcardish || t.version.components.length <= 1 ? `${major}.x` : `${v} or a newer ${major}.x`;
    default: return v;
  }
}

/** A dependency value in words: ">=0.6" -> "0.6 or newer", "~1.21" -> "1.21 or a newer 1.21.x". '' for "any". */
function describeDep(value) {
  const list = Array.isArray(value) ? value : [value];
  const parts = [];
  for (const p of list) {
    let pred;
    try {
      pred = parsePredicate(p);
    } catch {
      parts.push(String(p));
      continue;
    }
    if (pred.any) return '';
    const terms = pred.terms;
    const wild = (t) => t.version.semantic && t.version.prerelease === '';
    if (terms.length === 2 && terms[0].op === '>=' && terms[1].op === '<') {
      parts.push(`${displayVersion(terms[0].version.friendly)} or newer, but older than ${displayVersion(terms[1].version.friendly)}`);
    } else {
      parts.push(terms.map((t) => describeTerm(t, wild(t))).join(' and '));
    }
  }
  return parts.join(' or ');
}

// ---------------------------------------------------------------------------------------------------------
// Reading mod jars.

/** JSON.parse that also takes the comments and trailing commas Fabric's lenient reader allows. */
function parseLenientJson(text) {
  const src = String(text).replace(/^﻿/, '');
  try {
    return JSON.parse(src);
  } catch {
    let out = '';
    for (let i = 0; i < src.length; i++) {
      const c = src[i];
      if (c === '"') {
        let j = i + 1;
        while (j < src.length && src[j] !== '"') j += src[j] === '\\' ? 2 : 1;
        out += src.slice(i, j + 1);
        i = j;
      } else if (c === '/' && src[i + 1] === '/') {
        while (i < src.length && src[i] !== '\n') i++;
        out += '\n';
      } else if (c === '/' && src[i + 1] === '*') {
        i = src.indexOf('*/', i + 2);
        if (i < 0) break;
        i++;
      } else {
        out += c;
      }
    }
    return JSON.parse(out.replace(/,(\s*[}\]])/g, '$1'));
  }
}

function depsOf(value) {
  const out = {};
  if (!value || typeof value !== 'object' || Array.isArray(value)) return out;
  for (const [id, v] of Object.entries(value)) {
    if (typeof v === 'string' || (Array.isArray(v) && v.every((x) => typeof x === 'string'))) out[id] = v;
  }
  return out;
}

function readZipMods(zip, nested, depth, out) {
  const entry = zip.getEntry('fabric.mod.json');
  if (!entry) return out;
  let json;
  try {
    json = parseLenientJson(entry.getData().toString('utf8'));
  } catch {
    return out;
  }
  if (!json || typeof json.id !== 'string') return out;
  const v1 = Number(json.schemaVersion || 0) >= 1;
  out.push({
    id: json.id,
    version: json.version == null ? '' : String(json.version),
    name: typeof json.name === 'string' && json.name.trim() ? json.name.trim() : json.id,
    provides: Array.isArray(json.provides) ? json.provides.filter((p) => typeof p === 'string') : [],
    depends: depsOf(v1 ? json.depends : json.requires),
    breaks: depsOf(json.breaks),
    environment: typeof json.environment === 'string' ? json.environment : '*',
    nested,
  });
  if (depth < 4 && Array.isArray(json.jars)) {
    for (const j of json.jars) {
      const inner = j && typeof j.file === 'string' ? zip.getEntry(j.file) : null;
      if (!inner) continue;
      try {
        readZipMods(new AdmZip(inner.getData()), true, depth + 1, out);
      } catch {
        // a broken nested jar: Fabric would skip it too
      }
    }
  }
  return out;
}

/** Every mod in a jar (its own fabric.mod.json first, then jars nested in it), plus its hashes. */
function readJar(buffer) {
  let mods = [];
  try {
    mods = readZipMods(new AdmZip(buffer), false, 0, []);
  } catch {
    // not a zip
  }
  return {
    mods,
    sha1: crypto.createHash('sha1').update(buffer).digest('hex'),
    sha512: crypto.createHash('sha512').update(buffer).digest('hex'),
  };
}

// ---------------------------------------------------------------------------------------------------------
// The check: which mods won't load together. Works on a plain description of a mod set, so the planner can
// run it on mod sets that don't exist yet.
//
// state: { jars: [{ key, mods }], mc: '26.3' | null, loader: '0.17.2' | null, java: 21 | null }

// Built into Fabric Loader: never a jar's job to provide these.
const LOADER_IDS = new Set(['fabricloader', 'fabric-loader']);
const BUILTIN = new Set(['minecraft', 'java', 'mixinextras', ...LOADER_IDS]);

function newestFirst(a, b) {
  return -compareVersions(a.version, b.version);
}

function safeParse(text) {
  return text === '' ? new StringVersion('') : parseVersion(text);
}

function indexMods(state) {
  const byId = new Map();
  const add = (id, entry) => {
    if (!byId.has(id)) byId.set(id, []);
    byId.get(id).push(entry);
  };
  for (const jar of state.jars) {
    for (const mod of jar.mods) {
      if (mod.environment === 'server' || BUILTIN.has(mod.id)) continue;
      const version = safeParse(mod.version);
      add(mod.id, { mod, jar, version, root: !mod.nested, provided: false });
      for (const p of mod.provides) if (!BUILTIN.has(p)) add(p, { mod, jar, version, root: !mod.nested, provided: true });
    }
  }
  // Fabric API's old id
  if (byId.has('fabric-api') && !byId.has('fabric')) byId.set('fabric', byId.get('fabric-api').map((e) => ({ ...e, provided: true })));
  return byId;
}

/** The candidates Fabric can pick from: a jar in the mods folder beats copies nested inside other jars. */
function pool(entries) {
  const roots = entries.filter((e) => e.root);
  return roots.length ? roots : entries;
}

function loadedMods(byId) {
  const loaded = [];
  for (const [id, entries] of byId) {
    const own = entries.filter((e) => !e.provided && e.mod.id === id);
    if (!own.length) continue;
    const roots = own.filter((e) => e.root);
    if (roots.length) loaded.push(...roots);
    else if (!entries.some((e) => e.root)) loaded.push(own.slice().sort(newestFirst)[0]);
  }
  return loaded;
}

/**
 * Problems that would stop Fabric loading this mod set. Each: { kind, key, jarKey, mod: { id, name, version },
 * dep?: { id, value }, have?, other? }. kinds: duplicate, missing, wrong-version, minecraft, loader, java, breaks.
 */
function check(state) {
  const problems = [];
  const byId = indexMods(state);
  const mcVersion = state.mc ? safeParse(state.mc) : null;
  const loaderVersion = state.loader ? safeParse(state.loader) : null;
  const javaVersion = state.java ? safeParse(String(state.java)) : null;
  const modInfo = (e) => ({ id: e.mod.id, name: e.mod.name, version: e.mod.version, nested: e.mod.nested });

  for (const [id, entries] of byId) {
    const roots = entries.filter((e) => e.root && !e.provided && e.mod.id === id);
    const jars = [...new Set(roots.map((e) => e.jar.key))];
    if (jars.length > 1) {
      const sorted = roots.slice().sort(newestFirst);
      problems.push({ kind: 'duplicate', key: `duplicate|${id}`, jarKey: sorted[0].jar.key, mod: modInfo(sorted[0]), jars: sorted.map((e) => ({ key: e.jar.key, version: e.mod.version })) });
    }
  }

  const seen = new Set();
  for (const entry of loadedMods(byId)) {
    const { mod, jar } = entry;
    const key = (kind, dep) => `${kind}|${jar.key}|${mod.id}|${dep}`;
    for (const [depId, value] of Object.entries(mod.depends)) {
      if (depId === mod.id || depId === 'mixinextras') continue;
      try {
        if (depId === 'minecraft') {
          if (mcVersion && !depMatches(value, mcVersion)) problems.push({ kind: 'minecraft', key: key('minecraft', depId), jarKey: jar.key, mod: modInfo(entry), dep: { id: depId, value }, have: state.mc });
        } else if (LOADER_IDS.has(depId)) {
          if (loaderVersion && !depMatches(value, loaderVersion)) problems.push({ kind: 'loader', key: key('loader', depId), jarKey: jar.key, mod: modInfo(entry), dep: { id: depId, value }, have: state.loader });
        } else if (depId === 'java') {
          if (javaVersion && !depMatches(value, javaVersion)) problems.push({ kind: 'java', key: key('java', depId), jarKey: jar.key, mod: modInfo(entry), dep: { id: depId, value }, have: String(state.java) });
        } else {
          const cands = byId.get(depId);
          if (!cands) {
            problems.push({ kind: 'missing', key: key('missing', depId), jarKey: jar.key, mod: modInfo(entry), dep: { id: depId, value } });
          } else {
            const p = pool(cands);
            if (!p.some((e) => depMatches(value, e.version))) {
              const have = p.slice().sort(newestFirst)[0];
              problems.push({ kind: 'wrong-version', key: key('wrong-version', depId), jarKey: jar.key, mod: modInfo(entry), dep: { id: depId, value }, have: { ...modInfo(have), jarKey: have.jar.key } });
            }
          }
        }
      } catch (err) {
        if (!(err instanceof VersionError)) throw err;
        // Fabric couldn't read this dependency either; nothing we can recommend for it
      }
    }
    for (const [otherId, value] of Object.entries(mod.breaks)) {
      const cands = (byId.get(otherId) || []).filter((e) => e.jar.key !== jar.key);
      if (!cands.length) continue;
      try {
        const p = pool(cands);
        const hit = p.some((e) => e.root) ? p.find((e) => depMatches(value, e.version)) : p.every((e) => depMatches(value, e.version)) && p[0];
        if (!hit) continue;
        const pair = [jar.key, hit.jar.key].sort().join('|');
        if (seen.has(pair)) continue;
        seen.add(pair);
        problems.push({ kind: 'breaks', key: `breaks|${jar.key}|${mod.id}|${otherId}`, jarKey: jar.key, mod: modInfo(entry), dep: { id: otherId, value }, other: { ...modInfo(hit), jarKey: hit.jar.key } });
      } catch (err) {
        if (!(err instanceof VersionError)) throw err;
      }
    }
  }
  // Jars Modrinth lists only for other Minecraft versions (see markOtherVersions): Fabric would load them,
  // but they tend to crash, and a build for this version exists.
  for (const jar of state.jars) {
    if (!jar.otherVersion) continue;
    const root = jar.mods.find((m) => !m.nested);
    if (!root) continue;
    problems.push({ kind: 'other-version', key: `other-version|${jar.key}`, jarKey: jar.key, mod: { id: root.id, name: root.name, version: root.version, nested: false }, soft: true });
  }
  return problems;
}

// ---------------------------------------------------------------------------------------------------------
// Modrinth: one context per check, so each answer is fetched once.

const MAX_DOWNLOADS = 60; // jars fetched to read their fabric.mod.json, per check

// Fabric mod ids whose Modrinth slug differs or that are often missing.
const KNOWN = {
  'fabric-api': 'fabric-api', fabric: 'fabric-api', 'fabric-api-base': 'fabric-api',
  'cloth-config': 'cloth-config', 'cloth-config2': 'cloth-config', 'cloth-basic-math': 'cloth-config',
  modmenu: 'modmenu', architectury: 'architectury-api',
  yet_another_config_lib_v3: 'yacl', yacl: 'yacl', yet_another_config_lib: 'yacl',
  owo: 'owo-lib', geckolib: 'geckolib',
  'fabric-language-kotlin': 'fabric-language-kotlin', fabric_language_kotlin: 'fabric-language-kotlin',
  collective: 'collective', balm: 'balm', forgeconfigapiport: 'forge-config-api-port', puzzleslib: 'puzzles-lib',
  sodium: 'sodium', iris: 'iris', indium: 'indium', creativecore: 'creativecore', lithium: 'lithium',
  ferritecore: 'ferrite-core', entityculling: 'entityculling', immediatelyfast: 'immediatelyfast',
  midnightlib: 'midnightlib', resourcefullib: 'resourceful-lib', resourcefulconfig: 'resourceful-config',
  libipn: 'libipn', bookshelf: 'bookshelf-lib', trinkets: 'trinkets', accessories: 'accessories',
  'placeholder-api': 'placeholder-api', 'fabric-permissions-api-v0': 'fabric-permissions-api',
  'sodium-extra': 'sodium-extra', 'reeses-sodium-options': 'reeses-sodium-options', moreculling: 'moreculling',
  playeranimator: 'playeranimator', 'player-animator': 'playeranimator', prism: 'prism-lib', 'prism-lib': 'prism-lib',
  terrablender: 'terrablender', 'konkrete': 'konkrete', fancymenu: 'fancymenu', 'melody': 'melody',
};

function knownSlug(id) {
  if (KNOWN[id]) return KNOWN[id];
  // Fabric API's modules: fabric-screen-api-v1, fabric-rendering-fluids-v1, ...
  if (/^fabric-[a-z0-9-]+-v\d+$/.test(id)) return 'fabric-api';
  return null;
}

const norm = (s) => String(s || '').toLowerCase().replace(/[^a-z0-9]/g, '');

class OfflineError extends Error {}

let pruned = false;
function cacheDir() {
  const dir = path.join(require('./paths').root(), 'cache', 'modcheck');
  if (!pruned) {
    pruned = true;
    try {
      const old = Date.now() - 14 * 86400000;
      for (const f of fs.readdirSync(dir)) {
        const file = path.join(dir, f);
        if (fs.statSync(file).mtimeMs < old) fs.rmSync(file, { force: true });
      }
    } catch {
      // no cache yet
    }
  }
  return dir;
}

function primaryFile(version) {
  return (version.files || []).find((f) => f.primary) || (version.files || [])[0] || null;
}

function newContext(mc, onProgress = () => {}) {
  const memo = new Map();
  const ctx = { mc, offline: false, downloads: 0, notes: new Map(), depTitles: new Map(), onProgress };
  const once = (key, fn) => {
    if (!memo.has(key)) {
      const p = fn();
      memo.set(key, p);
      p.catch(() => memo.delete(key));
    }
    return memo.get(key);
  };
  const guard = async (fn) => {
    try {
      return await fn();
    } catch (err) {
      if (isNetworkError(err) || isBusyError(err)) {
        ctx.offline = true;
        throw new OfflineError(err.message);
      }
      if (err.status === 404) return null;
      throw err;
    }
  };
  const q = (v) => encodeURIComponent(JSON.stringify(v));

  ctx.get = (p) => once(`GET ${p}`, () => guard(() => fetchJson(API + p)));
  ctx.project = (ref) => ctx.get(`/project/${encodeURIComponent(ref)}`);
  ctx.projects = async (ids) => {
    const want = [...new Set(ids)].filter(Boolean);
    if (!want.length) return [];
    const list = await ctx.get(`/projects?ids=${q(want.sort())}`);
    return list || [];
  };
  /** This project's Fabric versions for this Minecraft version, newest first. */
  ctx.versions = async (projectId) => {
    const list = await ctx.get(`/project/${encodeURIComponent(projectId)}/version?loaders=${q(['fabric'])}&game_versions=${q([mc])}`);
    return (list || []).slice().sort((a, b) => String(b.date_published).localeCompare(String(a.date_published)));
  };
  /** sha1 -> Modrinth version, for jars Modrinth knows. */
  ctx.identify = (hashes) =>
    once(`identify ${hashes.slice().sort().join(',')}`, () =>
      guard(async () => {
        if (!hashes.length) return {};
        const res = await fetch(`${API}/version_files`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', 'User-Agent': USER_AGENT },
          body: JSON.stringify({ hashes, algorithm: 'sha1' }),
          signal: AbortSignal.timeout(20000),
        });
        if (!res.ok) {
          const err = new Error(`HTTP ${res.status} for ${API}/version_files`);
          err.status = res.status;
          throw err;
        }
        return res.json();
      })
    );
  ctx.search = (query) => {
    const facets = [['project_type:mod'], ['categories:fabric'], [`versions:${mc}`]];
    return ctx.get(`/search?query=${encodeURIComponent(query)}&facets=${q(facets)}&limit=10`);
  };
  ctx.loaders = () => once('loaders', () => guard(() => require('./versions').fabricLoaders(mc)));
  /** The mods inside a Modrinth version's jar (downloaded once into the cache). */
  ctx.versionMeta = (version) => {
    const file = primaryFile(version);
    const sha1 = file?.hashes?.sha1;
    if (!file || !/^[0-9a-f]{40}$/.test(String(sha1))) return Promise.resolve(null);
    return once(`meta ${sha1}`, async () => {
      const dest = path.join(cacheDir(), `${sha1}.jar`);
      if (!fs.existsSync(dest)) {
        if (ctx.downloads >= MAX_DOWNLOADS) return null;
        ctx.downloads++;
        ctx.onProgress(`Checking ${version.name || file.filename}`);
        await guard(() => downloadFile({ url: file.url, path: dest, sha1, size: file.size }));
      } else {
        const now = new Date();
        try {
          fs.utimesSync(dest, now, now);
        } catch {
          // read-only: fine
        }
      }
      const { mods } = readJar(fs.readFileSync(dest));
      return { mods, cacheFile: dest, file };
    });
  };
  return ctx;
}

// ---------------------------------------------------------------------------------------------------------
// Planning fixes.
//
// A plan: { jars: Map<key, jar>, loader, actions: Map<key, action> }. A jar from the mods folder has
// key = its file name; a jar the plan adds has key "mr:<projectId>". Actions:
//   install { projectId, title, versionId, url, sha1, filename, ... }   update { file, ...same }
//   disable { file }   loader { version }

function clonePlan(plan) {
  return { jars: new Map(plan.jars), loader: plan.loader, actions: new Map(plan.actions), mc: plan.mc, java: plan.java };
}

function stateOf(plan) {
  return { jars: [...plan.jars.values()], mc: plan.mc, loader: plan.loader, java: plan.java };
}

/** The version of `id` a jar's mods give (own id, provided id or nested), or null. */
function providedVersion(mods, id) {
  let best = null;
  for (const m of mods) {
    if (m.environment === 'server') continue;
    if (m.id === id || m.provides.includes(id) || (id === 'fabric' && m.id === 'fabric-api')) {
      if (!m.nested) return m.version;
      if (best === null || compareVersions(safeParse(m.version), safeParse(best)) > 0) best = m.version;
    }
  }
  return best;
}

const rootMod = (jar) => jar.mods.find((m) => !m.nested) || jar.mods[0] || null;
const jarName = (jar) => (jar ? jar.title || rootMod(jar)?.name || jar.file || 'a mod' : 'a mod');
const jarVersion = (jar) => (jar ? displayVersion(rootMod(jar)?.version || jar.versionNumber || '') : '');

function plannedJar(project, version, meta, replaces) {
  const file = meta.file;
  return {
    key: `mr:${project.id}`,
    file: null,
    planned: true,
    replaces: replaces || null,
    projectId: project.id,
    slug: project.slug,
    title: project.title,
    icon: project.icon_url || null,
    mrVersion: version,
    mods: meta.mods,
    action: {
      projectId: project.id,
      slug: project.slug,
      title: project.title,
      icon: project.icon_url || null,
      versionId: version.id,
      versionNumber: version.version_number,
      modVersion: displayVersion(rootMod({ mods: meta.mods })?.version || version.version_number),
      url: file.url,
      sha1: file.hashes.sha1,
      size: file.size,
      filename: file.filename,
      cacheFile: meta.cacheFile,
    },
  };
}

/** Puts a Modrinth version into the plan, replacing `old` (a jar of the plan) when given. */
function putVersion(plan, project, version, meta, old) {
  let replaces = null;
  if (old) {
    plan.jars.delete(old.key);
    if (old.planned) {
      plan.actions.delete(old.key);
      replaces = old.replaces;
    } else {
      replaces = old.file;
    }
  }
  const existing = plan.jars.get(`mr:${project.id}`);
  if (existing && existing !== old) {
    plan.jars.delete(existing.key);
    replaces = replaces || existing.replaces;
  }
  const jar = plannedJar(project, version, meta, replaces);
  plan.jars.set(jar.key, jar);
  const downgrade = old && !old.planned && compareVersions(safeParse(rootMod(jar)?.version || ''), safeParse(rootMod(old)?.version || '')) < 0;
  plan.actions.set(jar.key, { type: replaces ? 'update' : 'install', file: replaces, downgrade: Boolean(downgrade), ...jar.action });
  return jar;
}

function disableJar(plan, jar) {
  plan.jars.delete(jar.key);
  if (jar.planned) {
    plan.actions.delete(jar.key);
    if (jar.replaces) plan.actions.set(`off:${jar.replaces}`, { type: 'disable', file: jar.replaces, title: jarName(jar) });
  } else {
    plan.actions.set(`off:${jar.file}`, { type: 'disable', file: jar.file, title: jarName(jar), library: jar.library, mtime: jar.mtime });
  }
}

const WEIGHT = { missing: 1, 'wrong-version': 2, 'other-version': 2, duplicate: 3, minecraft: 3, loader: 3, java: 3, breaks: 3 };

function score(plan) {
  let s = 0;
  for (const p of check(stateOf(plan))) s += WEIGHT[p.kind] || 3;
  for (const a of plan.actions.values()) {
    if (a.type === 'disable') s += 4 + (a.library ? 2 : 0);
    if (a.downgrade) s += 0.5;
    s += 0.01;
  }
  return s;
}

/** The project a jar comes from, if Modrinth knows it. */
const projectOf = (jar) => jar?.projectId || null;

function presentIds(plan) {
  const ids = new Set();
  for (const jar of plan.jars.values()) {
    for (const m of jar.mods) {
      ids.add(m.id);
      for (const p of m.provides) ids.add(p);
    }
  }
  return ids;
}

/** Is a Modrinth project already in the plan (by project, or by a mod id that is its slug)? */
async function projectPresent(ctx, plan, projectId) {
  for (const jar of plan.jars.values()) if (jar.projectId === projectId) return true;
  const project = await ctx.project(projectId);
  if (!project) return true; // gone from Modrinth: nothing to install
  const ids = presentIds(plan);
  if (ids.has(project.slug)) return true;
  for (const id of ids) if (knownSlug(id) === project.slug || norm(id) === norm(project.slug)) return true;
  return false;
}

/**
 * The newest version of a project for this Minecraft version whose jar provides `id` at a version meeting
 * `value` (any version when value is null). Skips by version number once that proves reliable for the
 * project, so only a few jars get downloaded. Returns { version, meta, modVersion } or null.
 */
async function pickVersion(ctx, projectId, id, value, { limit = 8, exclude = null } = {}) {
  const versions = await ctx.versions(projectId);
  let trusted = null;
  let tried = 0;
  let providesIt = false;
  for (const version of versions) {
    if (exclude && version.id === exclude) continue;
    if (trusted && value) {
      const guess = guessVersion(version.version_number);
      try {
        if (guess && !depMatches(value, guess)) continue;
      } catch {
        // can't tell: look inside
      }
    }
    if (tried++ >= limit) break;
    const meta = await ctx.versionMeta(version);
    if (!meta) continue;
    const have = providedVersion(meta.mods, id);
    if (have === null) continue;
    providesIt = true;
    if (trusted === null) {
      const guess = guessVersion(version.version_number);
      trusted = Boolean(guess) && compareVersions(safeParse(guess), safeParse(have)) === 0;
    }
    try {
      if (!value || depMatches(value, have)) return { version, meta, modVersion: have };
    } catch {
      return null;
    }
  }
  return providesIt ? { none: true } : null;
}

/** "mc26.3-0.9.4-fabric" -> "0.9.4", "0.169.4+26.3" -> "0.169.4+26.3". */
function guessVersion(number) {
  const s = String(number || '')
    .replace(/^(?:mc)?\d+\.\d+(?:\.\d+)?-(?=\d)/i, '')
    .replace(/[-+](?:fabric|quilt|forge|neoforge)$/i, '');
  return s || null;
}

/** Which Modrinth projects could provide mod id `depId`, best guess first. */
async function candidateProjects(ctx, plan, owner, depId) {
  const out = [];
  const push = (id) => id && !out.includes(id) && out.push(id);
  // 1. What the mod that needs it lists on Modrinth.
  const ownerVersion = owner?.mrVersion;
  if (ownerVersion) {
    const required = (ownerVersion.dependencies || []).filter((d) => d.dependency_type === 'required' && d.project_id).map((d) => d.project_id);
    const projects = await ctx.projects(required);
    const missing = [];
    for (const p of projects) {
      if (norm(p.slug) === norm(depId) || norm(p.title) === norm(depId) || knownSlug(depId) === p.slug) push(p.id);
      if (!(await projectPresent(ctx, plan, p.id))) missing.push(p.id);
    }
    if (missing.length === 1) push(missing[0]);
  }
  // 2. Well-known ids.
  const known = knownSlug(depId);
  if (known) {
    const p = await ctx.project(known);
    if (p) push(p.id);
  }
  // 3. Search Modrinth for a project with that slug or name.
  if (out.length === 0 || !known) {
    for (const query of [...new Set([depId, depId.replace(/[_-]+/g, ' ')])]) {
      const res = await ctx.search(query);
      for (const h of res?.hits || []) {
        if (norm(h.slug) === norm(depId) || norm(h.title) === norm(depId)) push(h.project_id);
      }
    }
  }
  return out;
}

/**
 * Options for installing (or updating to) the project that provides `depId`. `replace`: a jar of the plan
 * the new one takes the place of (a standalone copy of that mod Modrinth doesn't know).
 */
async function provideOptions(ctx, plan, problem, replace = null) {
  const owner = plan.jars.get(problem.jarKey);
  const depId = problem.dep.id;
  const value = problem.dep.value;
  for (const projectId of await candidateProjects(ctx, plan, owner, depId)) {
    const pick = await pickVersion(ctx, projectId, depId, value);
    if (!pick) continue; // doesn't provide it
    const project = await ctx.project(projectId);
    if (!project) continue;
    if (!ctx.depTitles.has(problem.key)) ctx.depTitles.set(problem.key, project.title);
    if (pick.none) {
      const want = describeDep(value);
      ctx.notes.set(problem.key, `${project.title} has no version for Minecraft ${ctx.mc}${want ? ` that is ${want}` : ''}.`);
      return [];
    }
    const current = [...plan.jars.values()].find((j) => j.projectId === projectId) || replace;
    const label = current ? `Update ${project.title} to ${displayVersion(pick.modVersion)}` : `Install ${project.title} ${displayVersion(pick.modVersion)}`;
    return [{ label, verb: current ? 'update' : 'install', apply: (p) => (putVersion(p, project, pick.version, pick.meta, current ? p.jars.get(current.key) : null), true) }];
  }
  return [];
}

/** "Update <jar> to its newest version(s)" for this Minecraft version (up to three to compare). */
async function updateJarOptions(ctx, plan, jar, wantId = null, value = null) {
  if (!jar || jar.protected) return [];
  const projectId = projectOf(jar);
  if (!projectId) return [];
  const project = await ctx.project(projectId);
  if (!project) return [];
  const currentVersionId = jar.mrVersion?.id || jar.versionId || null;
  const opts = [];
  if (wantId) {
    // a newer jar that provides wantId at the wanted version
    const pick = await pickVersion(ctx, projectId, wantId, value, { exclude: currentVersionId });
    if (pick && !pick.none) {
      const rootId = rootMod(jar)?.id || wantId;
      const v = providedVersion(pick.meta.mods, rootId) || pick.modVersion;
      const newer = compareVersions(safeParse(v), safeParse(rootMod(jar)?.version || '')) >= 0;
      opts.push({ label: `${newer ? 'Update' : 'Change'} ${project.title} to ${displayVersion(v)}`, verb: 'update', apply: (p) => (putVersion(p, project, pick.version, pick.meta, p.jars.get(jar.key)), true) });
    }
    return opts;
  }
  const versions = (await ctx.versions(projectId)).filter((v) => v.id !== currentVersionId).slice(0, 3);
  for (const version of versions) {
    const meta = await ctx.versionMeta(version);
    if (!meta || !meta.mods.length) continue;
    const v = rootMod({ mods: meta.mods }).version;
    opts.push({ label: `Update ${project.title} to ${displayVersion(v)}`, verb: 'update', apply: (p) => (putVersion(p, project, version, meta, p.jars.get(jar.key)), true) });
  }
  if (!opts.length && !(await ctx.versions(projectId)).length) {
    ctx.noBuild = ctx.noBuild || new Set();
    ctx.noBuild.add(jar.key);
  }
  return opts;
}

function disableOption(jar) {
  if (!jar || jar.protected) return [];
  return [{ label: `Turn off ${jarName(jar)}`, verb: 'disable', apply: (p) => (p.jars.has(jar.key) ? (disableJar(p, jar), true) : false) }];
}

async function loaderOptions(ctx, plan, problem) {
  const list = (await ctx.loaders()) || [];
  const fits = (e) => {
    try {
      return depMatches(problem.dep.value, e.loader.version);
    } catch {
      return false;
    }
  };
  const pick = list.find((e) => e.loader.stable && fits(e)) || list.find(fits);
  if (!pick || pick.loader.version === plan.loader) return [];
  const version = pick.loader.version;
  return [{ label: `Update Fabric Loader to ${version}`, verb: 'loader', apply: (p) => {
    p.loader = version;
    p.actions.set('loader', { type: 'loader', version, from: plan.loader });
    return true;
  } }];
}

async function optionsFor(ctx, plan, p) {
  const owner = plan.jars.get(p.jarKey);
  switch (p.kind) {
    case 'duplicate': {
      const jars = p.jars.map((j) => plan.jars.get(j.key)).filter(Boolean);
      // keep the newest version; same version: keep the one added last
      jars.sort((a, b) => compareVersions(safeParse(rootMod(b).version), safeParse(rootMod(a).version)) || (b.mtime || 0) - (a.mtime || 0));
      const off = jars.slice(1).filter((j) => !j.protected);
      if (!off.length) return [];
      return [{ label: `Turn off the older copy (${off.map((j) => j.file || jarName(j)).join(', ')})`, verb: 'disable', apply: (pl) => (off.forEach((j) => pl.jars.has(j.key) && disableJar(pl, j)), true) }];
    }
    case 'missing':
      return [...(await provideOptions(ctx, plan, p)), ...(await updateJarOptions(ctx, plan, owner)), ...disableOption(owner)];
    case 'wrong-version': {
      const provider = plan.jars.get(p.have.jarKey);
      const opts = [...(await updateJarOptions(ctx, plan, provider, p.dep.id, p.dep.value))];
      // Its own jar, unknown to Modrinth: replace it. Bundled inside another mod: a jar of its own wins.
      const standalone = provider && !p.have.nested && rootMod(provider)?.id === p.have.id;
      if (!projectOf(provider) || p.have.nested) opts.push(...(await provideOptions(ctx, plan, p, standalone && !provider.protected ? provider : null)));
      opts.push(...(await updateJarOptions(ctx, plan, owner)), ...disableOption(owner));
      return opts;
    }
    case 'minecraft':
      return [...(await updateJarOptions(ctx, plan, owner)), ...disableOption(owner)];
    case 'other-version':
      return updateJarOptions(ctx, plan, owner);
    case 'loader':
      return [...(await loaderOptions(ctx, plan, p)), ...(await updateJarOptions(ctx, plan, owner)), ...disableOption(owner)];
    case 'breaks': {
      const other = plan.jars.get(p.other.jarKey);
      // turn off the one nothing else needs, and of those the one added last
      const offs = [owner, other].filter(Boolean).sort((a, b) => (a.library ? 1 : 0) - (b.library ? 1 : 0) || (b.mtime || 0) - (a.mtime || 0));
      return [...(await updateJarOptions(ctx, plan, owner)), ...(await updateJarOptions(ctx, plan, other)), ...offs.flatMap(disableOption)];
    }
    default:
      return [];
  }
}

/** After an option adds jars: install what they need (Modrinth's required dependencies and missing mod ids). */
async function closeDeps(ctx, plan, before) {
  for (let round = 0; round < 4; round++) {
    const added = [...plan.jars.values()].filter((j) => j.planned && before.jars.get(j.key) !== j);
    let changed = false;
    for (const jar of added) {
      for (const dep of jar.mrVersion?.dependencies || []) {
        if (dep.dependency_type !== 'required' || !dep.project_id) continue;
        if (await projectPresent(ctx, plan, dep.project_id)) continue;
        const project = await ctx.project(dep.project_id);
        const version = project && (await ctx.versions(project.id))[0];
        const meta = version && (await ctx.versionMeta(version));
        if (!meta) continue;
        putVersion(plan, project, version, meta, null);
        changed = true;
      }
    }
    const addedKeys = new Set(added.map((j) => j.key));
    for (const p of check(stateOf(plan))) {
      if (p.kind !== 'missing' || !addedKeys.has(p.jarKey)) continue;
      const [opt] = await provideOptions(ctx, plan, p);
      if (opt && opt.apply(plan)) changed = true;
    }
    if (!changed) return;
  }
}

async function bestOption(ctx, plan, problem) {
  let best = null;
  for (const option of await optionsFor(ctx, plan, problem)) {
    const trial = clonePlan(plan);
    if (!(await option.apply(trial))) continue;
    await closeDeps(ctx, trial, plan);
    const after = check(stateOf(trial));
    if (after.some((p) => p.key === problem.key)) continue; // didn't fix it
    const s = score(trial);
    if (!best || s < best.score - 1e-9) best = { option, plan: trial, score: s };
  }
  return best;
}

const ORDER = { duplicate: 0, loader: 1, minecraft: 2, 'other-version': 3, breaks: 4, 'wrong-version': 5, missing: 6, java: 7 };

function changedActions(before, after) {
  const out = [];
  for (const [key, a] of after.actions) {
    const b = before.actions.get(key);
    if (!b || b.versionId !== a.versionId || b.type !== a.type || b.version !== a.version) out.push(a);
  }
  return out;
}

/**
 * Plans fixes for a mod set. Returns { fixes: Map<problemKey, { label, verb, actions }>, plan, remaining }.
 * The plan is checked again after every fix, with the real metadata of every jar it adds.
 */
async function planFixes(ctx, base, initial) {
  let plan = clonePlan(base);
  const fixes = new Map();
  const unfixable = new Set();
  const initialKeys = new Set(initial.map((p) => p.key));
  for (let round = 0; round < 8; round++) {
    unfixable.clear(); // what changed last round may make a fix possible now
    const problems = check(stateOf(plan))
      .filter((p) => p.kind !== 'java' && !unfixable.has(p.key))
      .sort((a, b) => ORDER[a.kind] - ORDER[b.kind]);
    if (!problems.length) break;
    let changed = false;
    for (const p of problems) {
      const now = check(stateOf(plan));
      if (!now.some((q) => q.key === p.key)) continue;
      ctx.onProgress(`Finding a fix for ${jarName(plan.jars.get(p.jarKey))}`);
      const best = await bestOption(ctx, plan, p);
      if (!best) {
        unfixable.add(p.key);
        continue;
      }
      const fix = { label: best.option.label, verb: best.option.verb, actions: changedActions(plan, best.plan) };
      const left = new Set(check(stateOf(best.plan)).map((q) => q.key));
      for (const key of [p.key, ...now.map((q) => q.key)]) {
        if (initialKeys.has(key) && !fixes.has(key) && !left.has(key)) fixes.set(key, fix);
      }
      plan = best.plan;
      changed = true;
    }
    if (!changed) break;
  }
  return { fixes, plan, remaining: check(stateOf(plan)) };
}

// ---------------------------------------------------------------------------------------------------------
// Sentences for the player.

function depName(state, problem, ctx) {
  const titled = ctx?.depTitles.get(problem.key);
  if (titled) return titled;
  if (problem.have) {
    const jar = state.jars.find((j) => j.key === problem.have.jarKey);
    return problem.have.nested && jar ? jarName(jar) : problem.have.name;
  }
  const known = knownSlug(problem.dep.id);
  if (known === 'fabric-api') return 'Fabric API';
  return problem.dep.id;
}

/** One plain sentence about a problem. */
function sentence(state, problem, ctx) {
  const jar = state.jars.find((j) => j.key === problem.jarKey);
  const who = jarName(jar);
  const want = problem.dep ? describeDep(problem.dep.value) : '';
  switch (problem.kind) {
    case 'missing': {
      return `${who} needs ${depName(state, problem, ctx)}${want ? ` ${want}` : ''}, which isn't installed.`;
    }
    case 'wrong-version': {
      const name = depName(state, problem, ctx);
      if (problem.have.nested) {
        const provider = state.jars.find((j) => j.key === problem.have.jarKey);
        return `${who} needs a different ${name}: it wants ${problem.dep.id} ${want}, and your ${name} ${jarVersion(provider)} has ${displayVersion(problem.have.version)}.`;
      }
      return `${who} needs ${name} ${want}. You have ${displayVersion(problem.have.version)}.`;
    }
    case 'minecraft':
      return `${who} ${jarVersion(jar)} is made for Minecraft ${want}. This instance runs ${problem.have}.`;
    case 'loader':
      return `${who} needs Fabric Loader ${want}. You have ${displayVersion(problem.have)}.`;
    case 'java':
      return `${who} needs Java ${want}. Minecraft ${state.mcLabel || state.mc} runs on Java ${problem.have}.`;
    case 'breaks': {
      const other = state.jars.find((j) => j.key === problem.other.jarKey);
      return `${who} doesn't work with ${jarName(other)} ${jarVersion(other)}.`;
    }
    case 'other-version':
      return `${who} ${jarVersion(jar)} is made for Minecraft ${gameVersionsText(jar?.otherVersion?.gameVersions)}, not ${state.mcLabel || state.mc}.`;
    case 'duplicate':
      return `${problem.mod.name} is installed twice (${problem.jars.map((j) => state.jars.find((x) => x.key === j.key)?.file || j.key).join(' and ')}).`;
    default:
      return 'Something is wrong with the mods.';
  }
}

function gameVersionsText(list) {
  const v = (list || []).filter(Boolean);
  if (!v.length) return 'another Minecraft version';
  return v.length === 1 ? v[0] : `${v[0]} to ${v[v.length - 1]}`;
}

/** What Modrinth lists a jar's version for, when that leaves out this instance's Minecraft version. */
function otherGameVersions(jar, mcLabel) {
  const listed = jar?.otherVersion?.gameVersions || jar?.mrVersion?.game_versions;
  return Array.isArray(listed) && listed.length && !listed.includes(mcLabel) ? listed : null;
}

/**
 * The list the dialog shows: problems that share a fix become one item. Each item:
 * { id, kind, text, note, soft, fix: { label, button, verb, also, actions } | null }.
 */
function buildItems(state, problems, planned, ctx) {
  const items = [];
  const byGroup = new Map();
  for (const p of problems) {
    const fix = planned?.fixes.get(p.key) || null;
    const group = fix ? `fix|${fix.label}` : `p|${p.key}`;
    const jar = state.jars.find((j) => j.key === p.jarKey);
    let item = byGroup.get(group);
    if (!item) {
      item = { id: crypto.createHash('sha1').update(group).digest('hex').slice(0, 12), kind: p.kind, sentences: [], fix: null, note: null, madeFor: new Set(), soft: true };
      if (fix) {
        const extra = fix.actions.filter((a) => a.type === 'install' && !fix.label.includes(a.title));
        item.fix = {
          label: fix.label,
          verb: fix.verb,
          button: fix.verb === 'install' ? 'Install' : fix.verb === 'disable' ? 'Turn off' : fix.verb === 'loader' ? 'Update loader' : `Update to ${fix.label.replace(/^.* to /, '')}`,
          also: extra.map((a) => `${a.title} ${a.modVersion}`),
          actions: fix.actions,
        };
      } else if (p.kind === 'java') {
        item.note = 'Stellar picks the Java each Minecraft version needs; this mod wants a newer one, so it needs an update or has to be turned off.';
      } else if (planned && !planned.remaining.some((q) => q.key === p.key)) {
        item.note = 'Fix all takes care of this one.';
      } else if (ctx?.notes.has(p.key)) {
        item.note = ctx.notes.get(p.key);
      } else if (ctx?.noBuild?.has(p.jarKey)) {
        item.note = `${jarName(jar)} has no version for Minecraft ${state.mcLabel} yet.`;
      } else if (jar?.protected) {
        item.note = 'Stellar Client updates itself; this goes away with its next update.';
      }
      byGroup.set(group, item);
      items.push(item);
    }
    if (p.kind !== 'other-version') item.soft = false;
    // A jar Modrinth lists for other Minecraft versions only: that says it best.
    const touchesJar = fix && jar && fix.actions.some((a) => a.type !== 'install' && (a.file === jar.file || (a.projectId && a.projectId === jar.projectId)));
    const other = (p.kind === 'other-version' || p.kind === 'minecraft' || touchesJar) && otherGameVersions(jar, state.mcLabel);
    let text;
    if (other) {
      if (item.madeFor.has(p.jarKey)) continue;
      item.madeFor.add(p.jarKey);
      text = `${jarName(jar)} ${jarVersion(jar)} is made for Minecraft ${gameVersionsText(other)}, not ${state.mcLabel}.`;
    } else {
      text = sentence(state, p, ctx);
    }
    if (!item.sentences.includes(text)) item.sentences.push(text);
  }
  return items.map((i) => ({ id: i.id, kind: i.kind, text: i.sentences.join(' '), note: i.note, soft: i.soft, fix: i.fix }));
}

// ---------------------------------------------------------------------------------------------------------
// Instances: scanning the mods folder, the launch check and applying fixes.

const lastResults = new Map(); // instance id -> last result with problems (what the fix buttons apply)

function cacheFile(instanceId) {
  return path.join(require('./paths').meta(), 'modcheck', `${instanceId}.json`);
}

function loadCache(instanceId) {
  try {
    return JSON.parse(fs.readFileSync(cacheFile(instanceId), 'utf8'));
  } catch {
    return { jars: {} };
  }
}

function saveCache(instanceId, cache) {
  try {
    fs.mkdirSync(path.dirname(cacheFile(instanceId)), { recursive: true });
    fs.writeFileSync(cacheFile(instanceId), JSON.stringify(cache));
  } catch {
    // only a speed-up
  }
}

/** The enabled jars in an instance's mods folder, read (or taken from the cache when unchanged). */
function scan(instanceId, instance) {
  const instances = require('./instances');
  const dir = path.join(instances.dir(instanceId), 'mods');
  let names = [];
  try {
    names = fs.readdirSync(dir).filter((f) => f.endsWith('.jar'));
  } catch {
    // no mods folder
  }
  const cache = loadCache(instanceId);
  const tracked = Object.values(instance.mods || {});
  const jars = [];
  const fresh = {};
  for (const name of names.sort()) {
    const file = path.join(dir, name);
    let stat;
    try {
      stat = fs.statSync(file);
    } catch {
      continue;
    }
    if (!stat.isFile()) continue;
    let entry = cache.jars?.[name];
    if (!entry || entry.size !== stat.size || entry.mtime !== stat.mtimeMs) {
      try {
        const read = readJar(fs.readFileSync(file));
        entry = { size: stat.size, mtime: stat.mtimeMs, sha1: read.sha1, sha512: read.sha512, mods: read.mods };
      } catch {
        continue;
      }
    }
    fresh[name] = entry;
    const t = tracked.find((m) => m.filename === name);
    jars.push({
      key: name,
      file: name,
      mods: entry.mods,
      sha1: entry.sha1,
      sha512: entry.sha512,
      size: entry.size,
      mtime: entry.mtime,
      projectId: t?.projectId || null,
      versionId: t?.versionId || null,
      title: t?.title || null,
      protected: Boolean(instance.stellar && name === 'stellar-client.jar'),
    });
  }
  cache.jars = fresh;
  return { jars, cache };
}

/** The Java major the launcher will run this instance with (null when a custom Java is set or unknown). */
async function javaMajorFor(instance) {
  try {
    if (require('./settings').get().javaPath) return null;
    const version = await require('./versions').resolveVersion(instance);
    return version.javaVersion?.majorVersion || null;
  } catch {
    return null;
  }
}

function fingerprintOf(instance, jars, java) {
  const h = crypto.createHash('sha1');
  h.update(JSON.stringify([instance.mcVersion, instance.loaderVersion, java, jars.map((j) => [j.file, j.size, j.mtime])]));
  return h.digest('hex');
}

function markLibraries(jars) {
  const needed = new Set();
  for (const jar of jars) for (const m of jar.mods) for (const id of Object.keys(m.depends)) needed.add(id);
  for (const jar of jars) jar.library = jar.mods.some((m) => !m.nested && (needed.has(m.id) || m.provides.some((p) => needed.has(p))));
}

/** Fills in which Modrinth project and version each jar is (by sha1). */
async function identifyJars(ctx, jars) {
  const byHash = new Map(jars.filter((j) => j.sha1).map((j) => [j.sha1, j]));
  const found = await ctx.identify([...byHash.keys()]);
  const ids = new Set();
  for (const [hash, version] of Object.entries(found || {})) {
    const jar = byHash.get(hash);
    if (!jar || !version) continue;
    jar.projectId = version.project_id;
    jar.mrVersion = version;
    ids.add(version.project_id);
  }
  for (const p of await ctx.projects([...ids])) {
    for (const jar of jars) if (jar.projectId === p.id) Object.assign(jar, { title: jar.title || p.title, slug: p.slug, icon: p.icon_url || null });
  }
}

/**
 * Marks jars Modrinth lists only for other Minecraft versions, when Modrinth has a build for this one.
 * Fabric loads many of them (their fabric.mod.json allows any newer Minecraft) and then they crash, so they
 * get an update offered. One request per new jar, remembered by its hash. Offline it's skipped (returns
 * false). Not for modpacks: the pack's author picked those files.
 */
async function markOtherVersions(ctx, instance, jars, cache) {
  const known = cache.mr || {};
  cache.mr = {};
  if (instance.modpack) return true;
  for (const jar of jars) if (jar.sha1 && jar.sha1 in known) cache.mr[jar.sha1] = known[jar.sha1];
  let complete = true;
  try {
    const unknown = jars.filter((j) => j.sha1 && !j.protected && !(j.sha1 in cache.mr)).map((j) => j.sha1);
    if (unknown.length) {
      const found = (await ctx.identify(unknown)) || {};
      for (const h of unknown) {
        const v = found[h];
        cache.mr[h] = v ? { p: v.project_id, v: v.id, g: v.game_versions || [] } : 0;
      }
    }
    for (const jar of jars) {
      const m = cache.mr[jar.sha1];
      if (!m || jar.protected || m.g.includes(instance.mcVersion)) continue;
      const versions = await ctx.versions(m.p);
      if (versions.length && versions[0].id !== m.v) jar.otherVersion = { gameVersions: m.g };
    }
  } catch (err) {
    if (!(err instanceof OfflineError)) console.warn('[Stellar] Mod check could not ask Modrinth about the jars:', err?.message || err);
    complete = false;
  }
  ctx.offline = false;
  return complete;
}

/**
 * Checks an instance's mods and, when something is wrong, plans fixes from Modrinth.
 * options: { javaMajor (undefined: work it out), onProgress(stage), useCache }
 * Returns { ok, instanceId, mcVersion, items, plan: { actions, remaining }, offline, error, fingerprint }.
 */
async function run(instanceId, options = {}) {
  const instances = require('./instances');
  const instance = instances.get(instanceId);
  const progress = options.onProgress || (() => {});
  const base = { ok: true, instanceId, name: instance.name, mcVersion: instance.mcVersion, items: [], plan: { actions: [], remaining: [] }, offline: false, error: null };
  if (instance.loader !== 'fabric') return base;
  const java = options.javaMajor === undefined ? await javaMajorFor(instance) : options.javaMajor;
  const { jars, cache } = scan(instanceId, instance);
  const fingerprint = fingerprintOf(instance, jars, java);
  base.fingerprint = fingerprint;
  base.java = java;
  if (options.useCache && (cache.clean === fingerprint || cache.accepted === fingerprint)) {
    saveCache(instanceId, cache);
    return base;
  }
  const remembered = lastResults.get(instanceId);
  if (options.useCache && remembered && remembered.fingerprint === fingerprint && !remembered.offline && !remembered.error && Date.now() - remembered.at < 10 * 60000) return remembered;
  markLibraries(jars);
  const ctx = newContext(instance.mcVersion, progress);
  const asked = await markOtherVersions(ctx, instance, jars, cache);
  const state = { jars, mc: normalizeMinecraft(instance.mcVersion), mcLabel: instance.mcVersion, loader: instance.loaderVersion || null, java };
  const problems = check(state);
  if (!problems.length) {
    // offline: the Modrinth part wasn't done, so look again next launch
    cache.clean = asked ? fingerprint : null;
    saveCache(instanceId, cache);
    lastResults.delete(instanceId);
    return base;
  }
  cache.clean = null;
  saveCache(instanceId, cache);

  progress('Finding fixes on Modrinth');
  let planned = null;
  let error = null;
  try {
    await identifyJars(ctx, jars);
    planned = await planFixes(ctx, { jars: new Map(jars.map((j) => [j.key, j])), loader: state.loader, actions: new Map(), mc: state.mc, java }, problems);
  } catch (err) {
    if (!(err instanceof OfflineError)) {
      error = err?.message || String(err);
      console.warn('[Stellar] Mod check could not plan fixes:', err);
    }
    planned = null;
  }
  const items = buildItems(state, problems, planned, ctx);
  const result = {
    ...base,
    ok: false,
    soft: items.every((i) => i.soft),
    items,
    plan: planned
      ? {
          actions: [...planned.plan.actions.values()],
          remaining: buildItems({ ...state, jars: [...planned.plan.jars.values()] }, planned.remaining, null, ctx).map((i) => i.text),
        }
      : { actions: [], remaining: [] },
    offline: ctx.offline,
    error,
    at: Date.now(),
  };
  lastResults.set(instanceId, result);
  return result;
}

/**
 * "Launch anyway": when the only problems are mods made for other Minecraft versions (which Fabric would
 * load), don't ask again until the mods change.
 */
function accept(instanceId) {
  const result = lastResults.get(instanceId);
  if (!result || !result.soft || !result.fingerprint) return false;
  const cache = loadCache(instanceId);
  cache.accepted = result.fingerprint;
  saveCache(instanceId, cache);
  return true;
}

/** Before a launch: null when the mods are fine (or unchanged since the last clean check), else the result. */
async function precheck(instanceId, options = {}) {
  const result = await run(instanceId, { ...options, useCache: true });
  return result.ok ? null : result;
}

function backupDir(instanceId) {
  const stamp = new Date().toISOString().replace(/[:.]/g, '-');
  return path.join(require('./instances').dir(instanceId), 'stellar-backups', stamp, 'mods');
}

/**
 * Applies fixes from the last check: which = 'all' (the whole plan) or an item id. Old jars move to
 * stellar-backups (updates) or get ".disabled" (turned off); nothing is deleted. Returns the new check.
 */
async function applyFixes(instanceId, which, onProgress = () => {}) {
  const instances = require('./instances');
  const modrinth = require('./modrinth');
  let result = lastResults.get(instanceId);
  if (!result) result = await run(instanceId);
  if (result.ok) return result;
  // The mods folder changed since the check: check again instead of applying an old plan.
  const instance = instances.get(instanceId);
  const now = scan(instanceId, instance);
  if (fingerprintOf(instance, now.jars, result.java) !== result.fingerprint) {
    return { ...(await run(instanceId, { onProgress: (stage) => onProgress({ stage, done: 0, total: 1 }) })), stale: true };
  }
  const actions = which === 'all' ? result.plan.actions : result.items.find((i) => i.id === which)?.fix?.actions || [];
  if (!actions.length) throw new Error('There is nothing to fix there');

  const order = { loader: 0, disable: 1, update: 2, install: 3 };
  const list = actions.slice().sort((a, b) => order[a.type] - order[b.type]);
  const backup = backupDir(instanceId);
  const dir = path.join(instances.dir(instanceId), 'mods');
  let done = 0;
  for (const a of list) {
    const total = list.length;
    if (a.type === 'loader') {
      onProgress({ stage: `Updating Fabric Loader to ${a.version}`, done, total });
      instances.update(instanceId, { loaderVersion: a.version });
    } else if (a.type === 'disable') {
      onProgress({ stage: `Turning off ${a.title}`, done, total });
      modrinth.setModEnabled(instanceId, a.file, false);
    } else {
      onProgress({ stage: `${a.type === 'update' ? 'Updating' : 'Installing'} ${a.title} ${a.modVersion}`, done, total });
      if (a.file && !fs.existsSync(path.join(dir, path.basename(a.file)))) {
        // the old jar is gone already: install alongside
        await modrinth.installVersion(instanceId, { ...a, file: null }, backup);
      } else {
        await modrinth.installVersion(instanceId, a, backup);
      }
    }
    done++;
  }
  onProgress({ stage: 'Checking your mods again', done, total: list.length });
  lastResults.delete(instanceId);
  return run(instanceId, { onProgress: (stage) => onProgress({ stage, done, total: list.length }) });
}

/** Fabric's resolver output in a log: "Incompatible mods found!", "which is missing", ... */
const RESOLVER_TEXT = /Incompatible mods? (?:set )?found|Mod resolution (?:encountered an incompatible mod set|failed)|requires (?:any |version [^\n]+? of |)[^\n]*?, which is missing|but only the wrong version is present|is incompatible with|requires version [^\n]+ of/i;

function resolverFailed(text) {
  return RESOLVER_TEXT.test(String(text || ''));
}

module.exports = {
  // version rules (Fabric Loader's)
  parseVersion,
  parsePredicate,
  compareVersions,
  predicateTest,
  depMatches,
  normalizeMinecraft,
  describeDep,
  displayVersion,
  VersionError,
  // the check
  readJar,
  check,
  sentence,
  // instances
  run,
  precheck,
  applyFixes,
  accept,
  javaMajorFor,
  resolverFailed,
  // for tests
  _internal: { newContext, planFixes, buildItems, scan, knownSlug, guessVersion, lastResults },
};
