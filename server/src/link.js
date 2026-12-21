'use strict';
// Discord linking: a player asks for a short one-time code in the launcher, types `/link CODE` in the Stellar
// Discord, and the Discord bot tells this server "Discord user <id> claims code <code>" over an authenticated
// HTTP call. One Discord account links to one Minecraft account, for good, and the reward is given once.
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

/** No 0/O, 1/I/L: easy to read off a screen and type. */
const ALPHABET = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789';

const LINK = {
  codeLength: 6,
  /** How long a code works. */
  codeTtlMs: 10 * 60 * 1000,
  /** An unexpired code is handed out again while it has at least this long left. */
  reuseMinMs: 2 * 60 * 1000,
  /** Stardust for linking, once per Minecraft account and once per Discord account. */
  reward: 1000,
  /** The earned cape for linking (written to the account's awards). */
  award: 'DISCORD_LINKED',
  /** Code requests per account in one window. */
  codesPerWindow: 6,
  /** Failed /link attempts per Discord account in one window. */
  failsPerWindow: 8,
  windowMs: 10 * 60 * 1000,
  /** Failed attempts from everyone together per minute (stops anyone guessing codes from many accounts). */
  globalFailsPerMinute: 120,
};

const DISCORD_ID = /^\d{17,20}$/;

/** "k7p q2m" -> "K7PQ2M"; anything that can't be a code -> ''. */
function normalizeCode(value) {
  const code = String(value || '').toUpperCase().replace(/[\s-]/g, '');
  if (code.length !== LINK.codeLength) return '';
  for (const ch of code) if (!ALPHABET.includes(ch)) return '';
  return code;
}

function newCode() {
  let out = '';
  for (let i = 0; i < LINK.codeLength; i++) out += ALPHABET[crypto.randomInt(ALPHABET.length)];
  return out;
}

/** Keeps only the times inside the window; returns the list. */
function recent(list, at, windowMs) {
  while (list.length && at - list[0] >= windowMs) list.shift();
  return list;
}

/**
 * The shared secret the Discord bot sends with every call. Generated once and kept in a file next to the data
 * (server/data/link-secret.txt, never in git); the bot reads the same file.
 */
function loadSecret(file) {
  try {
    const existing = fs.readFileSync(file, 'utf8').trim();
    if (existing.length >= 32) return existing;
  } catch {}
  const secret = crypto.randomBytes(32).toString('hex');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, secret + '\n', { mode: 0o600 });
  return secret;
}

/** Constant-time check of the bot's "Authorization: Bearer <secret>" header. */
function authorized(header, secret) {
  if (!secret || typeof header !== 'string') return false;
  const m = header.match(/^Bearer\s+(\S+)$/);
  if (!m) return false;
  const a = crypto.createHash('sha256').update(m[1]).digest();
  const b = crypto.createHash('sha256').update(secret).digest();
  return crypto.timingSafeEqual(a, b);
}

/**
 * The linking rules over a Store. `now` is injectable for tests. Codes live in memory only: a server restart
 * just means asking for a new one.
 */
function createLinker(store, options = {}) {
  const now = options.now || Date.now;
  /** code -> {uuid, expires} */
  const codes = new Map();
  /** uuid -> its current code */
  const codeOf = new Map();
  /** uuid -> times it asked for a code */
  const requests = new Map();
  /** Discord id -> times of failed attempts */
  const fails = new Map();
  let globalFails = [];

  const links = () => store.discord.links;

  /** What the launcher shows: {id, name, at} once linked, else null. */
  function status(uuid) {
    const u = store.get(uuid);
    return u && u.discord ? { id: u.discord.id, name: u.discord.name, at: u.discord.at } : null;
  }

  function sweep(at) {
    for (const [code, entry] of codes) {
      if (entry.expires > at) continue;
      codes.delete(code);
      if (codeOf.get(entry.uuid) === code) codeOf.delete(entry.uuid);
    }
  }

  /** A code for this account: {code, expires, ttlMs} or {error}. */
  function issue(uuid) {
    const u = store.get(uuid);
    if (!u) return { error: 'Sign in first.' };
    if (u.discord) return { error: `Your account is already linked to Discord as ${u.discord.name}.` };
    const at = now();
    sweep(at);
    const current = codeOf.get(uuid);
    if (current && codes.get(current).expires - at >= LINK.reuseMinMs) {
      const { expires } = codes.get(current);
      return { code: current, expires, ttlMs: expires - at };
    }
    const asked = recent(requests.get(uuid) || [], at, LINK.windowMs);
    requests.set(uuid, asked);
    if (asked.length >= LINK.codesPerWindow) return { error: "You've asked for a lot of codes. Try again in a few minutes." };
    asked.push(at);
    if (current) codes.delete(current);
    let code;
    do code = newCode();
    while (codes.has(code));
    const expires = at + LINK.codeTtlMs;
    codes.set(code, { uuid, expires });
    codeOf.set(uuid, code);
    return { code, expires, ttlMs: LINK.codeTtlMs };
  }

  function fail(discordId, at, reason, message) {
    const list = recent(fails.get(discordId) || [], at, LINK.windowMs);
    list.push(at);
    fails.set(discordId, list);
    globalFails.push(at);
    if (fails.size > 5000) for (const [id, l] of fails) if (!recent(l, at, LINK.windowMs).length) fails.delete(id);
    return { error: reason, message };
  }

  /**
   * Discord user `discordId` (shown as `discordName`) claims `code`. Returns {ok, uuid, name, reward} or
   * {error: reason, message}. Reasons: bad_request, rate_limited, discord_linked, bad_code, expired,
   * account_linked.
   */
  function claim({ discordId, discordName, code: raw }) {
    const id = String(discordId || '');
    if (!DISCORD_ID.test(id)) return { error: 'bad_request', message: 'That Discord account id is not valid.' };
    const name = String(discordName || '').replace(/[\u0000-\u001f\u007f]/g, '').trim().slice(0, 40) || 'Discord user';
    const at = now();
    recent(globalFails, at, 60000);
    if (recent(fails.get(id) || [], at, LINK.windowMs).length >= LINK.failsPerWindow || globalFails.length >= LINK.globalFailsPerMinute) {
      return { error: 'rate_limited', message: 'Too many tries. Wait a few minutes, then try again.' };
    }
    if (links()[id]) {
      const linkedTo = (store.get(links()[id]) || {}).name || 'another account';
      return { error: 'discord_linked', message: `This Discord account is already linked to ${linkedTo}.` };
    }
    const code = normalizeCode(raw);
    const entry = code && codes.get(code);
    if (!entry) return fail(id, at, 'bad_code', "That code isn't right. Check it in the launcher and try again.");
    if (entry.expires <= at) {
      codes.delete(code);
      if (codeOf.get(entry.uuid) === code) codeOf.delete(entry.uuid);
      return fail(id, at, 'expired', 'That code expired. Get a new one in the launcher.');
    }
    const u = store.get(entry.uuid);
    if (!u) return fail(id, at, 'bad_code', "That code isn't right. Check it in the launcher and try again.");
    // The code is used up whatever happens next.
    codes.delete(code);
    codeOf.delete(entry.uuid);
    if (u.discord) return { error: 'account_linked', message: `${u.name} is already linked to a Discord account.` };

    links()[id] = entry.uuid;
    u.discord = { id, name, at };
    // The reward, once: an account links one time only (u.discord is never cleared), and so does a Discord id.
    if (!Array.isArray(u.awards)) u.awards = [];
    if (!u.awards.includes(LINK.award)) u.awards.push(LINK.award);
    const reward = options.grant ? LINK.reward : 0;
    if (reward) options.grant(u, reward);
    store.save();
    return { ok: true, uuid: entry.uuid, name: u.name, reward };
  }

  return { issue, claim, status };
}

module.exports = { LINK, ALPHABET, createLinker, normalizeCode, loadSecret, authorized };
