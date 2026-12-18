'use strict';
// Proves a player owns their Minecraft account, the same way Minecraft servers do:
// the client calls Mojang's session "join" with a server id we pick, then we ask Mojang "hasJoined".
const crypto = require('crypto');

function newServerId() {
  return crypto.randomBytes(16).toString('hex');
}

/**
 * The server id the client joins with: a hash of our nonce and the client's own nonce.
 * The client never joins with an id the server picked outright, so a hostile Social server
 * can't hand it a real Minecraft server's id and log in there as the player.
 */
function joinId(nonce, clientNonce) {
  return crypto.createHash('sha1').update(`stellar-social:${nonce}:${clientNonce}`).digest('hex');
}

/** A client nonce: exactly 32 lowercase hex characters. */
function validNonce(n) {
  return typeof n === 'string' && /^[0-9a-f]{32}$/.test(n);
}

/** Dashed UUID from Mojang's undashed form. */
function dashed(id) {
  const s = String(id).replace(/-/g, '').toLowerCase();
  if (!/^[0-9a-f]{32}$/.test(s)) return null;
  return `${s.slice(0, 8)}-${s.slice(8, 12)}-${s.slice(12, 16)}-${s.slice(16, 20)}-${s.slice(20)}`;
}

/** Returns {uuid, name} when Mojang confirms the join, otherwise null. */
async function verify(name, serverId, fetchImpl = fetch) {
  const url = `https://sessionserver.mojang.com/session/minecraft/hasJoined?username=${encodeURIComponent(name)}&serverId=${encodeURIComponent(serverId)}`;
  const res = await fetchImpl(url);
  if (res.status !== 200) return null;
  const body = await res.json();
  const uuid = dashed(body.id);
  return uuid ? { uuid, name: body.name } : null;
}

module.exports = { newServerId, joinId, validNonce, verify, dashed };
