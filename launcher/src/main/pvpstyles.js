// Browse > PvP Styles: the recommended mods and Stellar modules for each PvP style.
// The catalogue is the mod's assets/stellar/pvp/styles.json. The launcher ships a copy
// (pvp-styles.json, made by scripts/sync-pvp-styles.js) and also reads the newest one from GitHub,
// using whichever has the higher "revision", so new picks reach players without a launcher update.
// Everything is checked here before the window sees it: unknown tiers, types or legal states drop
// the entry, links must be https, and every text has a length cap.
const fs = require('fs');
const path = require('path');

const REMOTE = 'https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/src/main/resources/assets/stellar/pvp/styles.json';
const TIERS = new Set(['essential', 'recommended', 'optional']);
const TYPES = new Set(['mod', 'resourcepack']);
const LEGAL = new Set(['allowed', 'grey']);
const MAX_BYTES = 2 * 1024 * 1024;
const FRESH_MS = 10 * 60 * 1000;

const text = (v, max) => (typeof v === 'string' ? v.replace(/\s+/g, ' ').trim().slice(0, max) : '');
const list = (v, max) => (Array.isArray(v) ? v.slice(0, max) : []);
const isObj = (v) => v && typeof v === 'object' && !Array.isArray(v);
const httpsUrl = (v) => {
  const s = typeof v === 'string' ? v.trim() : '';
  if (s.length > 400 || !/^https:\/\/[^\s"'<>\\]+$/.test(s)) return '';
  try {
    return new URL(s).protocol === 'https:' ? s : '';
  } catch {
    return '';
  }
};
const MODULE_ID = /^[a-z0-9_]{1,48}$/;

function cleanMod(m) {
  if (!isObj(m)) return null;
  const mod = {
    id: typeof m.id === 'string' && /^[A-Za-z0-9]{8}$/.test(m.id) ? m.id : '',
    slug: typeof m.slug === 'string' && /^[A-Za-z0-9_.-]{1,64}$/.test(m.slug) ? m.slug : '',
    name: text(m.name, 80),
    type: m.type,
    tier: m.tier,
    legal: m.legal,
    what: text(m.what, 320),
    why: text(m.why, 320),
    note: text(m.note, 320),
    downloads: Number.isSafeInteger(m.downloads) && m.downloads >= 0 ? m.downloads : 0,
    icon: httpsUrl(m.icon),
    bundled: m.bundled === true,
    // Made for this style (true), or just as good in other styles (false). Older catalogues don't say: treat as made for it.
    specific: m.specific !== false,
  };
  if (!mod.id || !mod.slug || !mod.name || !TYPES.has(mod.type) || !TIERS.has(mod.tier) || !LEGAL.has(mod.legal)) return null;
  return mod;
}

function cleanStyle(s) {
  if (!isObj(s)) return null;
  const style = {
    id: typeof s.id === 'string' && /^[a-z0-9_-]{1,32}$/.test(s.id) ? s.id : '',
    name: text(s.name, 40),
    icon: typeof s.icon === 'string' && /^[a-z0-9-]{1,40}$/.test(s.icon) ? s.icon : '',
    blurb: text(s.blurb, 160),
    aliases: list(s.aliases, 20).map((a) => text(a, 40).toLowerCase()).filter(Boolean),
    stellar: [],
    tips: list(s.tips, 20).map((t) => text(t, 400)).filter(Boolean),
    mods: [],
    builtin: [],
  };
  if (!style.id || !style.name) return null;
  const seenModules = new Set();
  for (const x of list(s.stellar, 60)) {
    if (!isObj(x) || typeof x.id !== 'string' || !MODULE_ID.test(x.id) || !TIERS.has(x.tier) || seenModules.has(x.id)) continue;
    seenModules.add(x.id);
    style.stellar.push({ id: x.id, tier: x.tier, why: text(x.why, 320) });
  }
  const seenMods = new Set();
  for (const raw of list(s.mods, 200)) {
    const mod = cleanMod(raw);
    if (!mod || seenMods.has(mod.id)) continue;
    seenMods.add(mod.id);
    style.mods.push(mod);
  }
  for (const b of list(s.builtin, 120)) {
    if (!isObj(b)) continue;
    const name = text(b.name, 80);
    const modules = list(b.modules, 8).filter((id) => typeof id === 'string' && MODULE_ID.test(id));
    if (name && modules.length) style.builtin.push({ name, modules });
  }
  return style;
}

/** A checked copy of a styles.json, or null when it isn't one. */
function clean(raw) {
  if (!isObj(raw) || !Number.isSafeInteger(raw.revision) || raw.revision < 0) return null;
  const styles = [];
  const seen = new Set();
  for (const s of list(raw.styles, 40)) {
    const style = cleanStyle(s);
    if (!style || seen.has(style.id)) continue;
    seen.add(style.id);
    styles.push(style);
  }
  if (!styles.length) return null;
  return { revision: raw.revision, updated: text(raw.updated, 20), about: text(raw.about, 400), styles };
}

function readJson(name) {
  try {
    return JSON.parse(fs.readFileSync(path.join(__dirname, name), 'utf8'));
  } catch {
    return null;
  }
}

/** Stellar module id -> name, from the mod's sources (stellar-modules.json). */
function moduleNames() {
  const raw = readJson('stellar-modules.json');
  const out = {};
  if (!isObj(raw?.modules)) return out;
  for (const [id, name] of Object.entries(raw.modules)) {
    if (MODULE_ID.test(id) && typeof name === 'string') out[id] = text(name, 60);
  }
  return out;
}

async function fetchRemote() {
  try {
    const res = await fetch(REMOTE, { signal: AbortSignal.timeout(6000), headers: { 'user-agent': 'stellar-launcher' } });
    if (!res.ok) return null;
    const body = await res.text();
    if (body.length > MAX_BYTES) return null;
    return clean(JSON.parse(body));
  } catch {
    return null; // offline, GitHub down or not valid JSON: the bundled copy is used
  }
}

let cache = null;
let cachedAt = 0;
let pending = null;

/** The catalogue to show: the higher revision of GitHub's and the bundled copy. */
async function get() {
  if (cache && Date.now() - cachedAt < FRESH_MS) return cache;
  if (pending) return pending;
  pending = (async () => {
    const bundled = clean(readJson('pvp-styles.json'));
    const remote = await fetchRemote();
    const best = remote && (!bundled || remote.revision > bundled.revision) ? remote : bundled;
    if (!best) throw new Error("PvP Styles couldn't be loaded");
    cache = { ...best, source: best === remote ? 'github' : 'bundled', modules: moduleNames() };
    cachedAt = Date.now();
    return cache;
  })();
  try {
    return await pending;
  } finally {
    pending = null;
  }
}

module.exports = { get, clean };
