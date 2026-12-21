// What the Home page shows about the Stellar community: how many people have Stellar open right now and the
// Discord invite, both from the Social server's public /health (the same address Social connects to).

const INVITE = /^https:\/\/(discord\.gg|discord\.com\/invite)\/[A-Za-z0-9-]{2,32}$/;

/** wss://x.trycloudflare.com -> https://x.trycloudflare.com/health; '' for anything else. */
function healthUrl(socialUrl) {
  const m = String(socialUrl || '').trim().match(/^(wss?):\/\/([^/?#\s]+)/i);
  if (!m) return '';
  return `${m[1].toLowerCase() === 'wss' ? 'https' : 'http'}://${m[2]}/health`;
}

const isInvite = (url) => typeof url === 'string' && INVITE.test(url.trim());

/** Only the numbers and an invite: {online, playing, discord}. null when it isn't a health answer. */
function readHealth(json) {
  if (!json || typeof json !== 'object' || json.ok !== true) return null;
  const count = (v) => (Number.isInteger(v) && v >= 0 && v < 10_000_000 ? v : null);
  const online = count(json.online);
  if (online === null) return null;
  return { online, playing: count(json.playing), discord: isInvite(json.discord) ? json.discord.trim() : '' };
}

let last = null;
let lastAt = 0;

/**
 * The server's health, cached for 30 seconds. null while Social has no address or the server is offline:
 * the Home page then shows nothing rather than a stale or made-up number.
 */
async function health(socialUrl, fetchImpl = fetch, now = Date.now()) {
  const url = healthUrl(socialUrl);
  if (!url) return null;
  if (last && last.url === url && now - lastAt < 30000) return last.value;
  let value = null;
  try {
    const res = await fetchImpl(url, { headers: { 'Cache-Control': 'no-cache' }, signal: AbortSignal.timeout(6000) });
    if (res.ok) value = readHealth(await res.json());
  } catch {
    value = null;
  }
  last = { url, value };
  lastAt = now;
  return value;
}

module.exports = { healthUrl, readHealth, health, isInvite };
