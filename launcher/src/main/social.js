// Stellar Social in the launcher: friends, requests, party and messages, using the active account.
// The game connects on its own too; the server merges both into one presence.
const crypto = require('crypto');
const settings = require('./settings');
const auth = require('./auth');
const devmode = require('./devmode');

/**
 * Empty until the Stellar servers launch: the address comes from the repo's data/social.json. In developer
 * mode STELLAR_SOCIAL_URL or the Social server field in Settings point it at a test server.
 */
const DEFAULT_URL = '';

const LABELS = {
  not_configured: "Stellar Social isn't live yet",
  connecting: 'Connecting…',
  online: 'Online',
  offline: 'Friends are offline right now',
  auth_failed: 'Sign in with Microsoft to use Social',
  signed_out: 'Sign in to see your friends',
  disabled: 'Stellar Social is off',
  outdated: 'This Stellar Social server is out of date',
};

const FIRST_RETRY_MS = 3000;
const MAX_RETRY_MS = 5 * 60 * 1000;

let ws = null;
let generation = 0;
let retryTimer = null;
let retryDelay = FIRST_RETRY_MS;
/** The address published in the repo's data/social.json (the server's tunnel address changes when it restarts). */
const PUBLISHED = 'https://raw.githubusercontent.com/superlavaman1000/Stellar-client1/main/data/social.json';
let publishedUrl = '';
let failures = 0;
let onUpdate = () => {};
let onNotify = () => {};

const empty = () => ({
  status: 'not_configured',
  self: null,
  friends: [],
  incoming: [],
  outgoing: [],
  party: null,
  partyInvites: [],
  dms: {},
  partyChat: [],
  reply: null,
  /** Stardust balance, owned cosmetics and today's earnings, pushed by the server (null until then). */
  wallet: null,
  /** Link Discord: {linked: {id, name} | null} once the server said, else null (an older server, or not yet). */
  discord: null,
  /** The one-time code for /link in the Stellar Discord: {code, expiresAt} (this PC's clock), or null. */
  discordCode: null,
});
let snap = empty();

function url() {
  const own = devmode.devMode() ? settings.get().socialUrl : '';
  return (devmode.devEnv('STELLAR_SOCIAL_URL') || own || publishedUrl || DEFAULT_URL).trim();
}

/** The "Stellar Social" switch in Settings. Off: never connect, never send a name, UUID or presence. */
function enabled() {
  return settings.get().social !== false;
}

/** Looks up the published Social address; reconnects when it changed and we're not online. */
async function lookUpAddress() {
  if (!enabled()) return;
  try {
    const res = await fetch(PUBLISHED, { headers: { 'Cache-Control': 'no-cache' } });
    if (!res.ok) return;
    const json = await res.json();
    const next = typeof json.url === 'string' ? json.url.trim() : '';
    if (next && !/^wss?:\/\/\S+$/.test(next)) return;
    if (next === publishedUrl) return;
    publishedUrl = next;
    if (snap.status !== 'online' && enabled()) {
      retryDelay = FIRST_RETRY_MS;
      connect();
    }
  } catch {}
}

function snapshot() {
  return { ...snap, label: LABELS[snap.status], url: url() };
}

function emit() {
  onUpdate(snapshot());
}

function setStatus(status) {
  snap.status = status;
  emit();
}

/**
 * The account Social signs in as: the Microsoft account, or (developer offline play only) the offline name
 * from Settings. null when nobody is signed in: then Social doesn't connect at all.
 */
function identity() {
  const status = auth.status();
  if (status.account) return { name: status.account.name, uuid: status.account.id, msa: true };
  if (!auth.offlinePlay()) return null;
  const name = settings.get().username;
  const hash = crypto.createHash('md5').update(`OfflinePlayer:${name}`).digest();
  hash[6] = (hash[6] & 0x0f) | 0x30;
  hash[8] = (hash[8] & 0x3f) | 0x80;
  return { name, uuid: hash.toString('hex'), msa: false };
}

function dashed(id) {
  const s = String(id).replace(/-/g, '');
  return `${s.slice(0, 8)}-${s.slice(8, 12)}-${s.slice(12, 16)}-${s.slice(16, 20)}-${s.slice(20)}`;
}

function send(type, fields = {}) {
  if (!ws || ws.readyState !== 1 || snap.status !== 'online') return false;
  ws.send(JSON.stringify({ t: type, ...fields }));
  return true;
}

/** Tries again later, waiting twice as long each time (up to 5 minutes) so an outage stays quiet. */
function scheduleRetry() {
  clearTimeout(retryTimer);
  // Every few failures, check whether the server has a new address.
  if (++failures % 3 === 0) lookUpAddress();
  retryTimer = setTimeout(connect, retryDelay);
  retryDelay = Math.min(MAX_RETRY_MS, retryDelay * 2);
}

/** Drops the connection without the close handler scheduling a retry. */
function stop() {
  clearTimeout(retryTimer);
  generation++;
  if (ws) {
    try {
      ws.close();
    } catch {}
    ws = null;
  }
}

function connect() {
  stop();
  const gen = generation;
  const keep = { dms: snap.dms };
  // A retry after a failure stays "offline" while it tries, so the Friends pane doesn't flicker.
  const retrying = failures > 0 && snap.status === 'offline';
  snap = { ...empty(), ...keep };
  if (!enabled()) {
    snap.dms = {};
    return setStatus('disabled');
  }
  const target = url();
  if (!target) return setStatus('not_configured');
  const who = identity();
  if (!who) return setStatus('signed_out');
  setStatus(retrying ? 'offline' : 'connecting');

  let socket;
  try {
    socket = new WebSocket(target);
  } catch {
    setStatus('offline');
    return scheduleRetry();
  }
  ws = socket;
  socket.onopen = () => {
    if (gen !== generation) return;
    socket.send(JSON.stringify({ t: 'hello', name: who.name, uuid: dashed(who.uuid), client: 'launcher' }));
  };
  socket.onmessage = async (event) => {
    if (gen !== generation) return;
    let msg;
    try {
      msg = JSON.parse(String(event.data));
    } catch {
      return;
    }
    await handle(msg, socket, who, gen);
  };
  socket.onclose = (event) => {
    if (gen !== generation) return;
    ws = null;
    if (event.code === 4001) return setStatus('auth_failed');
    snap = { ...empty(), dms: snap.dms, status: 'offline' };
    emit();
    scheduleRetry();
  };
  socket.onerror = () => {};
}

/**
 * The server id we join with at Mojang: a hash of the server's nonce and our own. Never the server's own
 * value, so a Social server can't make us "join" a real Minecraft server and log in there as us.
 */
function joinServerId(nonce, clientNonce) {
  return crypto.createHash('sha1').update(`stellar-social:${nonce}:${clientNonce}`).digest('hex');
}

async function handle(msg, socket, who, gen) {
  switch (msg.t) {
    case 'challenge': {
      if (msg.dev) {
        // A developer server that doesn't check accounts.
        socket.send(JSON.stringify({ t: 'auth' }));
        return;
      }
      // Prove we own the account through Mojang, like joining a Minecraft server.
      if (!who.msa) {
        stop();
        return setStatus('auth_failed');
      }
      const nonce = typeof msg.nonce === 'string' ? msg.nonce : '';
      if (!/^[0-9a-f]{32}$/.test(nonce)) {
        // A server from before 0.10 only sends its own serverId, which we must never join with.
        console.warn('[Stellar] Social server sent no valid nonce; not signing in.');
        stop();
        return setStatus('outdated');
      }
      const clientNonce = crypto.randomBytes(16).toString('hex');
      try {
        const account = await auth.getLaunchAccount();
        const res = await fetch('https://sessionserver.mojang.com/session/minecraft/join', {
          method: 'POST',
          headers: { 'content-type': 'application/json' },
          body: JSON.stringify({ accessToken: account.mcToken, selectedProfile: account.id, serverId: joinServerId(nonce, clientNonce) }),
          signal: AbortSignal.timeout(15000),
        });
        if (res.status !== 204 && res.status !== 200) throw new Error(`Mojang said ${res.status}`);
      } catch (err) {
        // Mojang or the network let us down: the close handler retries later.
        console.warn('[Stellar] Social sign-in through Mojang failed:', err?.message || err);
        if (gen === generation) socket.close();
        return;
      }
      if (gen !== generation) return;
      socket.send(JSON.stringify({ t: 'auth', clientNonce }));
      return;
    }
    case 'welcome':
      retryDelay = FIRST_RETRY_MS;
      failures = 0;
      snap.self = msg.self;
      snap.status = 'online';
      socket.send(JSON.stringify({ t: 'presence', status: 'online' }));
      break;
    case 'state':
      Object.assign(snap, {
        self: msg.self,
        friends: msg.friends,
        incoming: msg.incoming,
        outgoing: msg.outgoing,
        party: msg.party,
        partyInvites: msg.partyInvites,
      });
      if (!msg.party) snap.partyChat = [];
      break;
    case 'dm': {
      const mine = snap.self && msg.from.uuid === snap.self.uuid;
      const other = mine ? msg.to : msg.from.uuid;
      const log = (snap.dms[other] ||= []);
      log.push({ from: msg.from.name, text: msg.text, at: msg.at, mine });
      if (log.length > 100) log.shift();
      if (!mine) onNotify({ kind: 'dm', who: msg.from, text: msg.text });
      break;
    }
    case 'party_chat':
      snap.partyChat.push({ from: msg.from.name, text: msg.text, at: msg.at, mine: snap.self && msg.from.uuid === snap.self.uuid });
      if (snap.partyChat.length > 100) snap.partyChat.shift();
      break;
    case 'notify':
      onNotify(msg);
      break;
    case 'wallet':
      snap.wallet = {
        stardust: msg.stardust,
        owned: msg.owned || [],
        // earned cosmetics this account has: id -> {note}, e.g. FIRST_100: {note: '#7 of 100'}
        earned: msg.earned || {},
        earnedToday: msg.earnedToday,
        dailyCap: msg.dailyCap,
        perMinute: msg.perMinute,
        streak: msg.streak,
      };
      break;
    case 'discord': {
      const l = msg.linked && typeof msg.linked === 'object' ? msg.linked : null;
      snap.discord = { linked: l ? { id: String(l.id || ''), name: String(l.name || '').slice(0, 40) } : null };
      if (snap.discord.linked) snap.discordCode = null;
      if (snap.discord.linked && msg.reward) onNotify({ kind: 'discord_linked', name: snap.discord.linked.name, amount: msg.reward });
      break;
    }
    case 'discord_code': {
      // The server's clock may differ from ours: count down from how long it said the code lasts.
      const ttl = Number(msg.ttlMs);
      if (typeof msg.code !== 'string' || !/^[A-Z0-9]{4,12}$/.test(msg.code) || !(ttl > 0)) return;
      snap.discordCode = { code: msg.code, expiresAt: Date.now() + Math.min(ttl, 3600000) };
      break;
    }
    case 'ok':
    case 'error':
      snap.reply = { message: msg.message, error: msg.t === 'error', at: Date.now() };
      onNotify({ kind: msg.t, text: msg.message });
      break;
    default:
      return;
  }
  emit();
}

module.exports = {
  /** Starts Social and reports every change to the window. */
  start(update, notify) {
    onUpdate = update;
    onNotify = notify;
    connect();
    lookUpAddress();
  },
  enabled,
  /** Reconnects, e.g. after switching accounts or changing the server address. */
  restart() {
    retryDelay = FIRST_RETRY_MS;
    failures = 0;
    snap.dms = {};
    connect();
    if (enabled() && !publishedUrl) lookUpAddress();
  },
  snapshot,
  send,
  url,
};
