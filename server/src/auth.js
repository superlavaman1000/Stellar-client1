'use strict';
// Proves a player owns their Minecraft account, the same way Minecraft servers do:
// the client calls Mojang's session "join" with a server id we pick, then we ask Mojang "hasJoined".
const crypto = require('crypto');

function newServerId() {
  return crypto.randomBytes(16).toString('hex');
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

module.exports = { newServerId, verify, dashed };
