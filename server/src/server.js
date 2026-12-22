'use strict';
// Stellar Social: friends, parties, messages, presence, cosmetics sync and emotes over one WebSocket per client.
//
// Every message is JSON with a "t" (type) field. A client says hello, gets a challenge, joins it through
// Mojang's session server and sends auth. After that it can use everything below. In --dev mode the
// Mojang step is skipped and the name and uuid from hello are trusted (for local testing only).
const http = require('http');
const path = require('path');
const crypto = require('crypto');
const { WebSocketServer } = require('ws');
const { Store } = require('./store');
const auth = require('./auth');
const stardust = require('./stardust');
const link = require('./link');

/** A real Discord invite, the only kind the bot may report. */
const DISCORD_INVITE = /^https:\/\/(discord\.gg|discord\.com\/invite)\/[A-Za-z0-9-]{2,32}$/;

const LIMITS = {
  text: 256,
  friends: 500,
  partySize: 8,
  messagesPerSecond: 15,
  /** Largest Stellar Sync backup, in characters of JSON. */
  syncBytes: 256 * 1024,
  /** Largest Workshop item. */
  workshopBytes: 32 * 1024,
  workshopPerUser: 30,
  workshopName: 32,
  workshopDescription: 120,
  /** Emotes: the shortest time between two emotes from one player, in ms. */
  emoteIntervalMs: 1000,
  /** Emotes: the most nearby players one emote is shown to. */
  emoteRecipients: 32,
  /** Emotes: how long "this player is near me" lasts after a client last asked about them, in ms. */
  nearbyMs: 180000,
  /** Emotes: the most players one client is remembered as being near. */
  nearbyPlayers: 400,
};

/** What can be shared in the Workshop. */
const WORKSHOP_KINDS = ['hud', 'crosshair', 'theme', 'config'];

/** Plain text for names and descriptions: no control characters, trimmed, capped. */
function cleanText(value, max) {
  return String(value || '').replace(/[\u0000-\u001f\u007f]/g, '').trim().slice(0, max);
}

/**
 * Cosmetic ids clients may wear, by slot; anything else is dropped. Exclusive ones need an entitlement.
 * From catalog.json, which tools/catalog/sync.js writes from the mod's Cosmetic enum.
 */
const CATALOG = require('./catalog.json').items;
const COSMETICS = {};
/** Emotes aren't worn: they're played (the "emote" message) and shown to players nearby. */
const EMOTES = new Set(CATALOG.filter((item) => item.slot === 'emote').map((item) => item.id));
for (const item of CATALOG) if (item.slot !== 'emote') (COSMETICS[item.slot] = COSMETICS[item.slot] || []).push(item.id);
const EXCLUSIVE = new Set();

function createServer(options = {}) {
  const dev = !!options.dev;
  const store = new Store(options.dataFile === undefined ? path.join(__dirname, '..', 'data', 'users.json') : options.dataFile);
  const verify = options.verify || auth.verify;
  const founders = new Set((options.founders || []).map((u) => u.toLowerCase()));
  /**
   * The testing period: while this is on, every account that signs in gets the Stellar Tester cape, for good.
   * Turn it off at public launch (STELLAR_TESTER_CAPE=off) and testers keep theirs.
   */
  const testerCape = options.testerCape !== false;

  /** uuid -> Set of authenticated sockets (the mod and the launcher can both be connected). */
  const sessions = new Map();
  /** uuid -> {server, client, status} from the most recent presence update. */
  const presence = new Map();
  /** party id -> {id, leader, members: [uuid], invites: Set<uuid>} */
  const parties = new Map();
  /** uuid -> party id */
  const partyOf = new Map();
  /**
   * uuid -> Map(uuid of a player their game has in its world -> when it last asked about them). A game asks
   * about the cosmetics of every player around it, so this is who can plausibly see whom: emotes only go to
   * players who have the sender near them.
   */
  const nearby = new Map();
  /** uuid -> {at, playing} for the emote rate limit: when they last started one, and whether it may still be playing. */
  const emoting = new Map();
  const now = options.now || Date.now;
  const emoteIntervalMs = options.emoteIntervalMs === undefined ? LIMITS.emoteIntervalMs : options.emoteIntervalMs;

  // Discord linking (link.js). The bot's calls carry a shared secret from server/data/link-secret.txt (made
  // here the first time); without a secret the bot endpoints stay shut.
  const linker = link.createLinker(store, { now, grant: stardust.grant });
  let linkSecret = options.linkSecret || null;
  if (!linkSecret && options.linkSecretFile !== null) {
    const file = options.linkSecretFile || (store.file ? path.join(path.dirname(store.file), 'link-secret.txt') : null);
    if (file) {
      try {
        linkSecret = link.loadSecret(file);
      } catch (e) {
        console.error('Could not set up the Discord link secret', e.message);
      }
    }
  }

  const json = (res, status, body) => {
    res.writeHead(status, { 'content-type': 'application/json', 'cache-control': 'no-store' });
    res.end(JSON.stringify(body));
  };

  /** The bot's call: authenticated, local (never through the public tunnel), with a small JSON body. */
  function botRequest(req, res, handle) {
    if (req.method !== 'POST') return json(res, 405, { ok: false, error: 'method' });
    // Cloudflare's tunnel adds these: the bot runs on this PC and calls 127.0.0.1, so anything tunneled is refused.
    if (req.headers['cf-connecting-ip'] || req.headers['cf-ray']) return json(res, 403, { ok: false, error: 'forbidden' });
    if (!linkSecret) return json(res, 503, { ok: false, error: 'not_configured' });
    if (!link.authorized(req.headers.authorization, linkSecret)) return json(res, 401, { ok: false, error: 'unauthorized' });
    let body = '';
    let tooBig = false;
    req.setEncoding('utf8');
    req.on('data', (chunk) => {
      if (tooBig) return;
      body += chunk;
      if (body.length > 4096) tooBig = true;
    });
    req.on('end', () => {
      if (tooBig) return json(res, 413, { ok: false, error: 'too_big' });
      let data;
      try {
        data = JSON.parse(body || '{}');
      } catch {
        return json(res, 400, { ok: false, error: 'bad_request' });
      }
      if (!data || typeof data !== 'object') return json(res, 400, { ok: false, error: 'bad_request' });
      try {
        handle(data);
      } catch (e) {
        console.error('Discord link request failed', e.message);
        json(res, 500, { ok: false, error: 'server' });
      }
    });
  }

  const httpServer = http.createServer((req, res) => {
    const route = (req.url || '').split('?')[0];
    if (route === '/health') {
      // online: people with Stellar open (the launcher or the game); playing: in the game right now.
      let playing = 0;
      for (const socks of sessions.values()) if ([...socks].some((s) => s.client === 'mod')) playing++;
      const body = { ok: true, online: sessions.size, playing, dev };
      if (store.discord.invite) body.discord = store.discord.invite;
      return json(res, 200, body);
    }
    if (route === '/discord/claim') {
      return botRequest(req, res, (data) => {
        const result = linker.claim({ discordId: data.discordId, discordName: data.discordName, code: data.code });
        if (result.error) return json(res, result.error === 'bad_request' ? 400 : result.error === 'rate_limited' ? 429 : 409, { ok: false, ...result });
        // Online now: the new wallet (Stardust and the cape) and the launcher's "Linked as" straight away.
        pushWallet(result.uuid);
        pushDiscord(result.uuid, result.reward);
        json(res, 200, { ok: true, name: result.name, reward: result.reward });
      });
    }
    if (route === '/discord/invite') {
      return botRequest(req, res, (data) => {
        const url = typeof data.url === 'string' ? data.url.trim() : '';
        if (!DISCORD_INVITE.test(url)) return json(res, 400, { ok: false, error: 'bad_invite' });
        if (store.discord.invite !== url) {
          store.discord.invite = url;
          store.save();
        }
        json(res, 200, { ok: true });
      });
    }
    res.writeHead(404);
    res.end();
  });
  const wss = new WebSocketServer({ server: httpServer, maxPayload: 320 * 1024 });

  // ---- helpers ----

  const send = (ws, msg) => {
    if (ws.readyState === ws.OPEN) ws.send(JSON.stringify(msg));
  };
  const sendTo = (uuid, msg) => {
    for (const ws of sessions.get(uuid) || []) send(ws, msg);
  };
  const isOnline = (uuid) => sessions.has(uuid);
  /** Online and not invisible: what friends get to see. */
  const appearsOnline = (uuid) => isOnline(uuid) && (presence.get(uuid) || {}).status !== 'invisible';
  const STATUSES = ['online', 'away', 'busy', 'invisible'];
  const nameOf = (uuid) => (store.get(uuid) || {}).name || 'Unknown';
  const brief = (uuid) => ({ uuid, name: nameOf(uuid) });

  /** A Workshop item without its data, as one player sees it. */
  function workshopView(item, viewer) {
    return {
      id: item.id,
      kind: item.kind,
      name: item.name,
      description: item.description,
      author: brief(item.author),
      mine: item.author === viewer,
      created: item.created,
      downloads: item.downloads,
      likes: item.likes.length,
      liked: item.likes.includes(viewer),
    };
  }

  function friendView(uuid) {
    const p = presence.get(uuid) || {};
    return {
      uuid,
      name: nameOf(uuid),
      online: appearsOnline(uuid),
      server: appearsOnline(uuid) ? p.server || null : null,
      status: appearsOnline(uuid) ? p.status || 'online' : 'offline',
    };
  }

  function partyView(id) {
    const party = parties.get(id);
    if (!party) return null;
    return {
      id: party.id,
      leader: party.leader,
      members: party.members.map((u) => ({ ...brief(u), online: isOnline(u), server: (presence.get(u) || {}).server || null })),
      invites: [...party.invites].map(brief),
    };
  }

  function pendingInvites(uuid) {
    const out = [];
    for (const party of parties.values()) {
      if (party.invites.has(uuid)) out.push({ id: party.id, from: brief(party.leader), size: party.members.length });
    }
    return out;
  }

  function stateFor(uuid) {
    const u = store.get(uuid);
    return {
      t: 'state',
      self: brief(uuid),
      friends: u.friends
        .map((f) => ({ ...friendView(f), favorite: (u.favorites || []).includes(f) }))
        .sort((a, b) => (b.favorite - a.favorite) || (b.online - a.online) || a.name.localeCompare(b.name)),
      blocked: (u.blocked || []).map(brief),
      incoming: u.incoming.map(brief),
      outgoing: u.outgoing.map(brief),
      party: partyOf.has(uuid) ? partyView(partyOf.get(uuid)) : null,
      partyInvites: pendingInvites(uuid),
    };
  }

  /** Sends a player their Stardust balance, owned items and prices. */
  const pushWallet = (uuid) => {
    const u = store.get(uuid);
    if (u && isOnline(uuid)) sendTo(uuid, stardust.view(u, founders.has(uuid)));
  };

  /** Tells the player's launcher whether their Discord is linked; `reward` is set right after linking. */
  const pushDiscord = (uuid, reward) => {
    const msg = { t: 'discord', linked: linker.status(uuid) };
    if (reward) msg.reward = reward;
    for (const ws of sessions.get(uuid) || []) if (ws.client === 'launcher') send(ws, msg);
  };

  const pushState = (uuid) => {
    if (isOnline(uuid) && store.get(uuid)) sendTo(uuid, stateFor(uuid));
  };
  const pushFriends = (uuid) => (store.get(uuid) || { friends: [] }).friends.forEach(pushState);
  const pushParty = (id) => {
    const party = parties.get(id);
    if (!party) return;
    party.members.forEach(pushState);
    party.invites.forEach(pushState);
  };

  const TRIM_COLORS = ['GOLD', 'SILVER', 'COPPER', 'RUBY', 'EMBER', 'EMERALD', 'AQUA', 'SAPPHIRE', 'AMETHYST', 'ROSE', 'ONYX', 'PEARL'];

  function cleanCosmetics(uuid, equipped) {
    const out = {};
    if (!equipped || typeof equipped !== 'object') return out;
    for (const [slot, ids] of Object.entries(COSMETICS)) {
      const id = equipped[slot];
      if (typeof id !== 'string' || !ids.includes(id)) continue;
      if (EXCLUSIVE.has(id) && !founders.has(uuid)) continue;
      // Shop items have to be bought (or free) before others see them, and earned ones earned.
      if ((id in stardust.PRICES || stardust.isEarned(id)) && !stardust.owns(store.get(uuid), id, founders.has(uuid))) continue;
      out[slot] = id;
    }
    // The colour of a cosmetic armor trim: a free choice from a fixed list, kept only with a trim.
    if (out.trim && TRIM_COLORS.includes(equipped.trim_color)) out.trim_color = equipped.trim_color;
    return out;
  }

  function leaveParty(uuid) {
    const id = partyOf.get(uuid);
    if (!id) return;
    const party = parties.get(id);
    partyOf.delete(uuid);
    if (!party) return;
    party.members = party.members.filter((m) => m !== uuid);
    pushState(uuid);
    if (party.members.length === 0) {
      const invited = [...party.invites];
      parties.delete(id);
      invited.forEach(pushState);
      return;
    }
    if (party.leader === uuid) party.leader = party.members[0];
    for (const m of party.members) sendTo(m, { t: 'notify', kind: 'party_left', who: brief(uuid) });
    pushParty(id);
  }

  // ---- message handlers (after auth) ----

  const handlers = {
    presence(uuid, msg, ws) {
      const server = typeof msg.server === 'string' ? msg.server.slice(0, 80) : null;
      const status = STATUSES.includes(msg.status) ? msg.status : 'online';
      // The game's presence wins over the launcher's, which only knows "online".
      if (ws.client === 'launcher' && [...(sessions.get(uuid) || [])].some((s) => s.client === 'mod')) return;
      const wasVisible = appearsOnline(uuid);
      presence.set(uuid, { server, status, client: ws.client });
      const visible = appearsOnline(uuid);
      if (wasVisible !== visible) {
        const kind = visible ? 'friend_online' : 'friend_offline';
        for (const f of store.get(uuid).friends) sendTo(f, { t: 'notify', kind, who: brief(uuid) });
      }
      pushFriends(uuid);
      if (partyOf.has(uuid)) pushParty(partyOf.get(uuid));
    },

    friend_add(uuid, msg) {
      const target = store.findByName(msg.name || '');
      if (!target) return { error: `${msg.name} hasn't used Stellar yet.` };
      if (target === uuid) return { error: "You can't add yourself." };
      const me = store.get(uuid);
      const them = store.get(target);
      if (me.friends.includes(target)) return { error: `${them.name} is already your friend.` };
      if ((me.blocked || []).includes(target)) return { error: `You blocked ${them.name}. Unblock them first.` };
      // Someone who blocked you never hears about it, and never gets the request.
      if ((them.blocked || []).includes(uuid)) return { ok: `Friend request sent to ${them.name}.` };
      if (me.friends.length >= LIMITS.friends) return { error: 'Your friends list is full.' };
      if (me.incoming.includes(target)) return handlers.friend_accept(uuid, { uuid: target });
      if (!me.outgoing.includes(target)) me.outgoing.push(target);
      if (!them.incoming.includes(uuid)) them.incoming.push(uuid);
      store.save();
      sendTo(target, { t: 'notify', kind: 'friend_request', who: brief(uuid) });
      pushState(uuid);
      pushState(target);
      return { ok: `Friend request sent to ${them.name}.` };
    },

    friend_accept(uuid, msg) {
      const me = store.get(uuid);
      const them = store.get(msg.uuid);
      if (!them || !me.incoming.includes(msg.uuid)) return { error: 'That request is gone.' };
      me.incoming = me.incoming.filter((u) => u !== msg.uuid);
      them.outgoing = them.outgoing.filter((u) => u !== uuid);
      if (!me.friends.includes(msg.uuid)) me.friends.push(msg.uuid);
      if (!them.friends.includes(uuid)) them.friends.push(uuid);
      store.save();
      sendTo(msg.uuid, { t: 'notify', kind: 'friend_accepted', who: brief(uuid) });
      pushState(uuid);
      pushState(msg.uuid);
      return { ok: `You and ${them.name} are now friends.` };
    },

    friend_decline(uuid, msg) {
      const me = store.get(uuid);
      const them = store.get(msg.uuid);
      me.incoming = me.incoming.filter((u) => u !== msg.uuid);
      if (them) them.outgoing = them.outgoing.filter((u) => u !== uuid);
      store.save();
      pushState(uuid);
      pushState(msg.uuid);
    },

    friend_cancel(uuid, msg) {
      const me = store.get(uuid);
      const them = store.get(msg.uuid);
      me.outgoing = me.outgoing.filter((u) => u !== msg.uuid);
      if (them) them.incoming = them.incoming.filter((u) => u !== uuid);
      store.save();
      pushState(uuid);
      pushState(msg.uuid);
    },

    friend_remove(uuid, msg) {
      const me = store.get(uuid);
      const them = store.get(msg.uuid);
      me.friends = me.friends.filter((u) => u !== msg.uuid);
      if (them) them.friends = them.friends.filter((u) => u !== uuid);
      store.save();
      pushState(uuid);
      pushState(msg.uuid);
    },

    friend_favorite(uuid, msg) {
      const me = store.get(uuid);
      if (!me.friends.includes(msg.uuid)) return { error: "That player isn't your friend." };
      me.favorites = (me.favorites || []).filter((u) => u !== msg.uuid);
      if (msg.on) me.favorites.push(msg.uuid);
      store.save();
      pushState(uuid);
    },

    block(uuid, msg) {
      const target = msg.uuid ? (store.get(msg.uuid) ? msg.uuid : null) : store.findByName(msg.name || '');
      if (!target) return { error: `${msg.name || 'That player'} hasn't used Stellar.` };
      if (target === uuid) return { error: "You can't block yourself." };
      const me = store.get(uuid);
      const them = store.get(target);
      me.blocked = (me.blocked || []).filter((u) => u !== target);
      if (me.blocked.length >= 500) me.blocked.shift();
      me.blocked.push(target);
      // Blocking ends the friendship and any requests, both ways.
      me.friends = me.friends.filter((u) => u !== target);
      me.favorites = (me.favorites || []).filter((u) => u !== target);
      me.incoming = me.incoming.filter((u) => u !== target);
      me.outgoing = me.outgoing.filter((u) => u !== target);
      them.friends = them.friends.filter((u) => u !== uuid);
      them.favorites = (them.favorites || []).filter((u) => u !== uuid);
      them.incoming = them.incoming.filter((u) => u !== uuid);
      them.outgoing = them.outgoing.filter((u) => u !== uuid);
      store.save();
      pushState(uuid);
      pushState(target);
      return { ok: `Blocked ${them.name}.` };
    },

    unblock(uuid, msg) {
      const me = store.get(uuid);
      const target = msg.uuid || store.findByName(msg.name || '');
      me.blocked = (me.blocked || []).filter((u) => u !== target);
      store.save();
      pushState(uuid);
      return { ok: `Unblocked ${nameOf(target)}.` };
    },

    report(uuid, msg) {
      const target = msg.uuid || store.findByName(msg.name || '');
      if (!target || !store.get(target)) return { error: "Couldn't find that player." };
      const reason = String(msg.reason || '').trim().slice(0, 300);
      if (!reason) return { error: 'Say what happened.' };
      const recent = store.reports.filter((r) => r.from === uuid && Date.now() - r.at < 3600_000).length;
      if (recent >= 10) return { error: "You've sent a lot of reports. Try again later." };
      store.reports.push({ from: uuid, about: target, name: nameOf(target), reason, at: Date.now() });
      if (store.reports.length > 5000) store.reports.shift();
      store.save();
      return { ok: `Thanks. Your report about ${nameOf(target)} was sent to the Stellar team.` };
    },

    dm(uuid, msg) {
      const text = String(msg.text || '').trim().slice(0, LIMITS.text);
      if (!text) return;
      const me = store.get(uuid);
      if (!me.friends.includes(msg.to)) return { error: 'You can only message friends.' };
      if (!appearsOnline(msg.to)) return { error: `${nameOf(msg.to)} is offline.` };
      const out = { t: 'dm', from: brief(uuid), to: msg.to, text, at: Date.now() };
      sendTo(msg.to, out);
      sendTo(uuid, out);
    },

    party_create(uuid) {
      if (partyOf.has(uuid)) return { error: "You're already in a party." };
      const id = crypto.randomBytes(6).toString('hex');
      parties.set(id, { id, leader: uuid, members: [uuid], invites: new Set() });
      partyOf.set(uuid, id);
      pushState(uuid);
    },

    party_invite(uuid, msg) {
      if (!partyOf.has(uuid)) handlers.party_create(uuid);
      const party = parties.get(partyOf.get(uuid));
      if (party.leader !== uuid) return { error: 'Only the party leader can invite.' };
      if (!store.get(uuid).friends.includes(msg.uuid)) return { error: 'You can only invite friends.' };
      if (party.members.includes(msg.uuid)) return { error: `${nameOf(msg.uuid)} is already in your party.` };
      if (party.members.length + party.invites.size >= LIMITS.partySize) return { error: 'Your party is full.' };
      party.invites.add(msg.uuid);
      sendTo(msg.uuid, { t: 'notify', kind: 'party_invite', who: brief(uuid), id: party.id });
      pushParty(party.id);
      return { ok: `Invited ${nameOf(msg.uuid)} to your party.` };
    },

    party_accept(uuid, msg) {
      const party = parties.get(msg.id);
      if (!party || !party.invites.has(uuid)) return { error: 'That invite expired.' };
      leaveParty(uuid);
      party.invites.delete(uuid);
      party.members.push(uuid);
      partyOf.set(uuid, party.id);
      for (const m of party.members) if (m !== uuid) sendTo(m, { t: 'notify', kind: 'party_joined', who: brief(uuid) });
      pushParty(party.id);
    },

    party_decline(uuid, msg) {
      const party = parties.get(msg.id);
      if (!party) return;
      party.invites.delete(uuid);
      pushParty(party.id);
      pushState(uuid);
    },

    party_leave(uuid) {
      leaveParty(uuid);
    },

    party_kick(uuid, msg) {
      const party = parties.get(partyOf.get(uuid));
      if (!party || party.leader !== uuid || msg.uuid === uuid) return;
      if (party.invites.delete(msg.uuid)) {
        pushParty(party.id);
        pushState(msg.uuid);
        return;
      }
      if (!party.members.includes(msg.uuid)) return;
      sendTo(msg.uuid, { t: 'notify', kind: 'party_kicked', who: brief(uuid) });
      leaveParty(msg.uuid);
    },

    party_promote(uuid, msg) {
      const party = parties.get(partyOf.get(uuid));
      if (!party || party.leader !== uuid || !party.members.includes(msg.uuid)) return;
      party.leader = msg.uuid;
      pushParty(party.id);
    },

    party_chat(uuid, msg) {
      const party = parties.get(partyOf.get(uuid));
      const text = String(msg.text || '').trim().slice(0, LIMITS.text);
      if (!party || !text) return;
      for (const m of party.members) sendTo(m, { t: 'party_chat', from: brief(uuid), text, at: Date.now() });
    },

    /** The leader asks the party to follow them to a server. */
    party_warp(uuid, msg) {
      const party = parties.get(partyOf.get(uuid));
      if (!party || party.leader !== uuid) return { error: 'Only the party leader can warp the party.' };
      const server = String(msg.server || '').slice(0, 80);
      if (!server) return { error: 'Join a server first.' };
      for (const m of party.members) if (m !== uuid) sendTo(m, { t: 'notify', kind: 'party_warp', who: brief(uuid), server });
      return { ok: 'Asked your party to join you.' };
    },

    /** Invites a friend to the server you're on. */
    server_invite(uuid, msg) {
      const me = store.get(uuid);
      if (!me.friends.includes(msg.to)) return { error: 'You can only invite friends.' };
      if (!appearsOnline(msg.to)) return { error: `${nameOf(msg.to)} is offline.` };
      const server = String(msg.server || '').trim().slice(0, 80);
      if (!server) return { error: 'Join a server first.' };
      sendTo(msg.to, { t: 'notify', kind: 'server_invite', who: brief(uuid), server });
      return { ok: `Invited ${nameOf(msg.to)} to ${server}.` };
    },

    /** Asks a friend if you can join them; they answer with a server invite. Works even when they hide their server. */
    join_request(uuid, msg) {
      const me = store.get(uuid);
      if (!me.friends.includes(msg.to)) return { error: 'You can only ask friends.' };
      if (!appearsOnline(msg.to)) return { error: `${nameOf(msg.to)} is offline.` };
      if ((presence.get(msg.to) || {}).status === 'busy') return { error: `${nameOf(msg.to)} doesn't want to be disturbed right now.` };
      sendTo(msg.to, { t: 'notify', kind: 'join_request', who: brief(uuid) });
      return { ok: `Asked ${nameOf(msg.to)} if you can join them.` };
    },

    /** Shares a waypoint with the whole party. */
    party_waypoint(uuid, msg) {
      const party = parties.get(partyOf.get(uuid));
      if (!party) return { error: "You're not in a party." };
      const num = (v) => (Number.isFinite(Number(v)) ? Math.max(-30000000, Math.min(30000000, Math.round(Number(v)))) : null);
      const x = num(msg.x), y = num(msg.y), z = num(msg.z);
      if (x === null || y === null || z === null) return { error: 'That waypoint has no position.' };
      const point = {
        name: String(msg.name || 'Waypoint').slice(0, 32),
        x, y, z,
        server: String(msg.server || '').slice(0, 80),
        dimension: String(msg.dimension || '').slice(0, 64),
      };
      for (const m of party.members) if (m !== uuid) sendTo(m, { t: 'notify', kind: 'party_waypoint', who: brief(uuid), point });
      return { ok: `Shared "${point.name}" with your party.` };
    },

    // ---- Stardust: the shop ----

    wallet_get(uuid) {
      pushWallet(uuid);
    },

    shop_buy(uuid, msg) {
      const id = String(msg.id || '');
      const result = stardust.buy(store.get(uuid), id, founders.has(uuid));
      if (result.error) return result;
      store.save();
      pushWallet(uuid);
      return { ok: `Bought it for ${result.price} Stardust.` };
    },

    // ---- Discord linking (link.js) ----

    /** A one-time code to type as /link in the Stellar Discord. */
    discord_code(uuid, msg, ws) {
      const result = linker.issue(uuid);
      if (result.error) return result;
      send(ws, { t: 'discord_code', code: result.code, expires: result.expires, ttlMs: result.ttlMs });
    },

    discord_get(uuid, msg, ws) {
      send(ws, { t: 'discord', linked: linker.status(uuid) });
    },

    cosmetics_set(uuid, msg) {
      const u = store.get(uuid);
      u.cosmetics = cleanCosmetics(uuid, msg.equipped);
      store.save();
    },

    // ---- Stellar Sync: one private backup of your settings per account ----

    sync_push(uuid, msg, ws) {
      if (!msg.data || typeof msg.data !== 'object' || Array.isArray(msg.data)) return { error: 'Nothing to sync.' };
      if (JSON.stringify(msg.data).length > LIMITS.syncBytes) return { error: 'Your settings are too big to sync.' };
      const u = store.get(uuid);
      u.sync = { data: msg.data, at: Date.now() };
      store.save();
      send(ws, { t: 'sync_saved', at: u.sync.at });
    },

    sync_pull(uuid, msg, ws) {
      const s = store.get(uuid).sync;
      send(ws, { t: 'sync_data', data: s ? s.data : null, at: s ? s.at : 0 });
    },

    // ---- Stellar Workshop: shared HUD layouts, crosshairs, themes and configs ----

    workshop_publish(uuid, msg, ws) {
      const kind = String(msg.kind || '');
      if (!WORKSHOP_KINDS.includes(kind)) return { error: 'Unknown Workshop type.' };
      const name = cleanText(msg.name, LIMITS.workshopName);
      if (!name) return { error: 'Give it a name.' };
      if (!msg.data || typeof msg.data !== 'object') return { error: 'Nothing to share.' };
      if (JSON.stringify(msg.data).length > LIMITS.workshopBytes) return { error: 'That is too big to share.' };
      const mine = Object.values(store.workshop).filter((i) => i.author === uuid);
      if (mine.length >= LIMITS.workshopPerUser) return { error: `You can share up to ${LIMITS.workshopPerUser} items. Delete one first.` };
      const item = {
        id: crypto.randomBytes(5).toString('hex'),
        kind,
        name,
        description: cleanText(msg.description, LIMITS.workshopDescription),
        author: uuid,
        created: Date.now(),
        downloads: 0,
        likes: [],
        data: msg.data,
      };
      store.workshop[item.id] = item;
      store.save();
      send(ws, { t: 'workshop_published', item: workshopView(item, uuid) });
    },

    workshop_list(uuid, msg, ws) {
      const kind = WORKSHOP_KINDS.includes(msg.kind) ? msg.kind : null;
      const query = cleanText(msg.query, 40).toLowerCase();
      let items = Object.values(store.workshop).filter((i) => !kind || i.kind === kind);
      if (query) {
        items = items.filter((i) => (i.name + ' ' + i.description + ' ' + nameOf(i.author)).toLowerCase().includes(query));
      }
      if (msg.mine) items = items.filter((i) => i.author === uuid);
      const score = (i) => i.likes.length * 3 + i.downloads;
      items.sort(msg.sort === 'new' ? (a, b) => b.created - a.created : (a, b) => score(b) - score(a) || b.created - a.created);
      send(ws, { t: 'workshop_list', kind, items: items.slice(0, 60).map((i) => workshopView(i, uuid)) });
    },

    workshop_get(uuid, msg, ws) {
      const item = store.item(msg.id);
      if (!item) return { error: 'That Workshop item is gone.' };
      if (item.author !== uuid) item.downloads++;
      store.save();
      send(ws, { t: 'workshop_item', item: { ...workshopView(item, uuid), data: item.data } });
    },

    workshop_like(uuid, msg, ws) {
      const item = store.item(msg.id);
      if (!item) return { error: 'That Workshop item is gone.' };
      const at = item.likes.indexOf(uuid);
      if (at >= 0) item.likes.splice(at, 1);
      else item.likes.push(uuid);
      store.save();
      send(ws, { t: 'workshop_updated', item: workshopView(item, uuid) });
    },

    workshop_delete(uuid, msg) {
      const item = store.item(msg.id);
      if (!item || item.author !== uuid) return { error: 'You can only delete your own items.' };
      delete store.workshop[item.id];
      store.save();
      return { ok: `Deleted ${item.name}.` };
    },

    cosmetics_get(uuid, msg, ws) {
      // Only players playing with Stellar right now count: someone on another client (even with the
      // launcher open) gets no badge and no cosmetics. `gone` lists the asked players who aren't, so a game
      // that saw them earlier can drop them (older games ignore it).
      const players = {};
      const gone = [];
      const asked = (Array.isArray(msg.uuids) ? msg.uuids : []).slice(0, 200);
      for (const id of asked) {
        const key = String(id).toLowerCase();
        const u = store.get(key);
        const inGame = [...(sessions.get(key) || [])].some((s) => s.client === 'mod');
        if (u && inGame) players[id] = u.cosmetics;
        else gone.push(id);
      }
      // The game asks about the players in its world: remember them as near this player (for emotes).
      if (ws.client === 'mod') {
        let near = nearby.get(uuid);
        if (!near) nearby.set(uuid, (near = new Map()));
        const at = now();
        for (const id of asked) {
          const other = String(id).toLowerCase();
          near.delete(other); // moves it to the end: the map stays in order of last asked
          near.set(other, at);
        }
        for (const [other, last] of near) {
          if (near.size <= LIMITS.nearbyPlayers && at - last <= LIMITS.nearbyMs) break;
          near.delete(other);
        }
      }
      send(ws, { t: 'cosmetics', players, gone });
    },

    /**
     * Plays an emote (or, with no id, stops the one playing) for the players around you. `to` lists the
     * players your game has near you; each one only gets it if their game has you near them too, they're on
     * the same server as far as we know, and they haven't blocked you. One emote a second at most, and only
     * emotes you own. Nothing is stored, and nothing goes to the Minecraft server.
     */
    emote(uuid, msg, ws) {
      if (ws.client !== 'mod') return;
      const id = msg.id === null || msg.id === undefined || msg.id === '' ? null : String(msg.id);
      const last = emoting.get(uuid);
      const at = now();
      if (id === null) {
        // One stop for each emote started; anything else is dropped.
        if (!last || !last.playing) return;
        last.playing = false;
      } else {
        if (!EMOTES.has(id) || !stardust.owns(store.get(uuid), id, founders.has(uuid))) return;
        if (last && at - last.at < emoteIntervalMs) return;
        emoting.set(uuid, { at, playing: true });
      }
      const mine = presence.get(uuid) || {};
      const targets = new Set();
      for (const raw of (Array.isArray(msg.to) ? msg.to : []).slice(0, LIMITS.emoteRecipients)) {
        const to = String(raw).toLowerCase();
        if (to === uuid || targets.has(to) || !isOnline(to)) continue;
        const seen = (nearby.get(to) || new Map()).get(uuid);
        if (seen === undefined || at - seen > LIMITS.nearbyMs) continue;
        const theirs = presence.get(to) || {};
        if (mine.server && theirs.server && mine.server.toLowerCase() !== theirs.server.toLowerCase()) continue;
        if (((store.get(to) || {}).blocked || []).includes(uuid)) continue;
        targets.add(to);
      }
      const out = { t: 'emote', from: uuid, id };
      // What the emote leaves to chance (rock, paper or scissors) is picked by the player's game and passed on
      // as it is, so everyone watching sees the same.
      if (id !== null && Number.isInteger(msg.seed) && msg.seed >= 0 && msg.seed < 65536) out.seed = msg.seed;
      for (const to of targets) for (const sock of sessions.get(to) || []) if (sock.client === 'mod') send(sock, out);
    },
  };

  // ---- connections ----

  wss.on('connection', (ws) => {
    ws.uuid = null;
    ws.client = 'mod';
    ws.serverId = null;
    ws.tokens = LIMITS.messagesPerSecond;
    ws.alive = true;
    ws.on('pong', () => (ws.alive = true));
    // A broken or oversized frame. Without a listener Node treats it as fatal and the whole server stops; the
    // connection closes by itself.
    ws.on('error', () => {});

    ws.on('message', (raw) => onMessage(raw).catch((e) => console.error('Message failed', e.message)));
    const onMessage = async (raw) => {
      // A small token bucket so one client can't flood everyone.
      if (ws.tokens <= 0) return;
      ws.tokens--;
      let msg;
      try {
        msg = JSON.parse(raw.toString());
      } catch {
        return send(ws, { t: 'error', message: 'Bad message.' });
      }
      if (!msg || typeof msg.t !== 'string') return;

      if (!ws.uuid) {
        if (msg.t === 'hello') {
          ws.claimedName = String(msg.name || '').slice(0, 16);
          ws.claimedUuid = auth.dashed(msg.uuid || '');
          ws.client = msg.client === 'launcher' ? 'launcher' : 'mod';
          ws.startStatus = STATUSES.includes(msg.status) ? msg.status : 'online';
          ws.serverId = auth.newServerId();
          // serverId is for clients from before 0.10; newer ones join with joinId(nonce, clientNonce).
          return send(ws, { t: 'challenge', serverId: ws.serverId, nonce: ws.serverId, dev });
        }
        if (msg.t === 'auth' && ws.serverId) {
          let who = null;
          try {
            who = dev ? (ws.claimedUuid && ws.claimedName ? { uuid: ws.claimedUuid, name: ws.claimedName } : null)
              : await verify(ws.claimedName, auth.validNonce(msg.clientNonce) ? auth.joinId(ws.serverId, msg.clientNonce) : ws.serverId);
          } catch (e) {
            console.error('Auth check failed', e.message);
          }
          if (!who) {
            send(ws, { t: 'error', message: 'Could not verify your Minecraft account.', fatal: true });
            return ws.close(4001, 'auth');
          }
          ws.uuid = who.uuid;
          const firstSession = !sessions.has(who.uuid);
          if (firstSession) sessions.set(who.uuid, new Set());
          sessions.get(who.uuid).add(ws);
          const account = store.touch(who.uuid, who.name);
          if (testerCape && stardust.award(account, 'STELLAR_TESTER')) store.save();
          // Invisible from the first moment: friends never see you come online.
          if (firstSession && ws.startStatus !== 'online') presence.set(who.uuid, { server: null, status: ws.startStatus, client: ws.client });
          send(ws, { t: 'welcome', self: brief(who.uuid) });
          pushState(who.uuid);
          // The daily login bonus, once a day, then the wallet.
          const daily = stardust.claimDaily(store.get(who.uuid));
          if (daily) {
            store.save();
            sendTo(who.uuid, { t: 'notify', kind: 'stardust_daily', amount: daily.amount, streak: daily.streak });
          }
          pushWallet(who.uuid);
          if (ws.client === 'launcher') send(ws, { t: 'discord', linked: linker.status(who.uuid) });
          if (firstSession) {
            if (appearsOnline(who.uuid)) for (const f of store.get(who.uuid).friends) sendTo(f, { t: 'notify', kind: 'friend_online', who: brief(who.uuid) });
            pushFriends(who.uuid);
          }
          return;
        }
        return send(ws, { t: 'error', message: 'Sign in first.' });
      }

      const handler = Object.hasOwn(handlers, msg.t) ? handlers[msg.t] : null;
      if (!handler) return;
      let result;
      try {
        result = handler(ws.uuid, msg, ws);
      } catch (e) {
        // One client's odd message must never take everyone else offline.
        console.error(`Message "${msg.t}" failed`, e.message);
        result = { error: "That didn't work. Try again." };
      }
      if (result && result.error) send(ws, { t: 'error', message: result.error, ref: msg.ref });
      else if (result && result.ok) send(ws, { t: 'ok', message: result.ok, ref: msg.ref });
    };

    ws.on('close', () => {
      const uuid = ws.uuid;
      if (!uuid || !sessions.has(uuid)) return;
      const set = sessions.get(uuid);
      set.delete(ws);
      if (set.size > 0) return;
      const wasVisible = appearsOnline(uuid);
      sessions.delete(uuid);
      presence.delete(uuid);
      nearby.delete(uuid);
      emoting.delete(uuid);
      leaveParty(uuid);
      const u = store.get(uuid);
      if (u) {
        u.lastSeen = Date.now();
        store.save();
        if (wasVisible) for (const f of u.friends) sendTo(f, { t: 'notify', kind: 'friend_offline', who: brief(uuid) });
        pushFriends(uuid);
      }
    });
  });

  // Stardust for playtime: every minute, each player with the game open (not just the launcher) earns some.
  const playtime = setInterval(() => {
    for (const [uuid, socks] of sessions) {
      if (![...socks].some((w) => w.client === 'mod')) continue;
      const u = store.get(uuid);
      if (u && stardust.earnMinute(u) > 0) pushWallet(uuid);
    }
    store.save();
  }, options.minuteMs || 60000);

  const refill = setInterval(() => {
    for (const ws of wss.clients) ws.tokens = LIMITS.messagesPerSecond;
  }, 1000);
  const heartbeat = setInterval(() => {
    for (const ws of wss.clients) {
      if (!ws.alive) {
        ws.terminate();
        continue;
      }
      ws.alive = false;
      ws.ping();
    }
  }, 30000);

  return {
    store,
    wss,
    listen(port = 8787, host) {
      return new Promise((resolve) => httpServer.listen(port, host, () => resolve(httpServer.address().port)));
    },
    close() {
      clearInterval(refill);
      clearInterval(playtime);
      clearInterval(heartbeat);
      for (const ws of wss.clients) ws.terminate();
      store.flush();
      return new Promise((resolve) => httpServer.close(() => resolve()));
    },
  };
}

module.exports = { createServer, COSMETICS, EMOTES, LIMITS };

if (require.main === module) {
  const args = process.argv.slice(2);
  const dev = args.includes('--dev') || process.env.STELLAR_SOCIAL_DEV === '1';
  const port = Number(process.env.PORT || 8787);
  const founders = (process.env.STELLAR_FOUNDERS || '').split(',').map((s) => s.trim()).filter(Boolean);
  // On unless it's switched off: STELLAR_TESTER_CAPE=off (or 0, false, no).
  const testerCape = !/^(0|off|false|no)$/i.test((process.env.STELLAR_TESTER_CAPE || '').trim());
  const server = createServer({ dev, founders, testerCape });
  server.listen(port).then((p) => {
    console.log(`Stellar Social listening on :${p}${dev ? ' (dev mode: Mojang sign-in check is OFF)' : ''}`);
  });
  const stop = () => server.close().then(() => process.exit(0));
  process.on('SIGINT', stop);
  process.on('SIGTERM', stop);
}
