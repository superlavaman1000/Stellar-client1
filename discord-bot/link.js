// Discord linking with Stellar Social. A player gets a one-time code in the Stellar Launcher and types
// /link code:<code> here; the bot tells the Social server "Discord user <id> claims code <code>". The server
// (running on this PC) checks the code, links the accounts for good and gives the reward once.
// Calls go to 127.0.0.1 with a shared secret the server keeps in server/data/link-secret.txt.
const fs = require('node:fs')
const os = require('node:os')
const path = require('node:path')

const env = process.env
const SECRET_FILE =
  env.STELLAR_LINK_SECRET_FILE ||
  path.join(os.homedir(), 'Stellar-client1', 'server', 'data', 'link-secret.txt')
const SOCIAL = (env.STELLAR_SOCIAL_HTTP || 'http://127.0.0.1:8787').replace(
  /\/+$/,
  '',
)
/** An optional role for linked members, used only if the server has one named this. Never created. */
const LINKED_ROLE = 'Linked'

const OFFLINE =
  "Stellar's servers are offline right now, so linking can't finish. Try again in a few minutes."

function readSecret(file = SECRET_FILE) {
  try {
    const s = fs.readFileSync(file, 'utf8').trim()
    return s.length >= 32 ? s : null
  } catch {
    return null
  }
}

/** POSTs to the Social server. Resolves {status, body}, or null when it can't be reached. */
async function call(route, data, deps = {}) {
  const secret = (deps.readSecret || readSecret)()
  if (!secret) return null
  const doFetch = deps.fetch || fetch
  try {
    const res = await doFetch(SOCIAL + route, {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
        authorization: 'Bearer ' + secret,
      },
      body: JSON.stringify(data),
      signal: AbortSignal.timeout(8000),
    })
    let body = {}
    try {
      body = await res.json()
    } catch {}
    return { status: res.status, body }
  } catch {
    return null
  }
}

const tries = new Map()
/** One /link every 5 seconds per member (the server keeps its own, stricter limits). */
function tooSoon(userId, now = Date.now()) {
  if (tries.get(userId) > now) return true
  tries.set(userId, now + 5000)
  if (tries.size > 5000) for (const [k, v] of tries) if (v < now) tries.delete(k)
  return false
}

/** The reply for the server's answer. */
function replyFor(result) {
  if (!result) return OFFLINE
  const b = result.body || {}
  if (b.ok)
    return (
      '✦ Linked to **' +
      b.name +
      '**! ' +
      (b.reward
        ? b.reward + ' Stardust and the Discord cape are yours. '
        : '') +
      'Find the cape in the Stellar Launcher under Cosmetics.'
    )
  if (result.status === 401 || result.status === 403 || result.status === 503)
    return "Linking isn't set up on Stellar's side yet. Try again later."
  if (typeof b.message === 'string' && b.message) return b.message.slice(0, 300)
  return 'Linking failed. Try again in a moment.'
}

/** /link code:<code> */
async function handle(ctx, i, deps = {}) {
  const raw = String(i.options.getString('code') || '').trim()
  if (!raw)
    return 'Type the code from the Stellar Launcher, like `/link code:ABC123`.'
  if (tooSoon(i.user.id, deps.now?.()))
    return 'Wait a few seconds before trying again.'
  const result = await call(
    '/discord/claim',
    { discordId: i.user.id, discordName: i.user.username, code: raw.slice(0, 16) },
    deps,
  )
  if (!result && !(deps.readSecret || readSecret)())
    console.warn(
      'Stellar link • no link secret at ' +
        SECRET_FILE +
        ' (start Stellar Social once to make it)',
    )
  else if (result && [401, 403, 503].includes(result.status))
    console.warn(
      'Stellar link • the Social server refused the call (' + result.status + ')',
    )
  if (result?.body?.ok) await giveRole(i).catch(() => {})
  return replyFor(result)
}

/** The "Linked" role, only if the server has one the bot may hand out. */
async function giveRole(i) {
  const role = i.guild?.roles?.cache?.find((r) => r.name === LINKED_ROLE)
  if (!role || !role.editable || role.managed) return
  if (!i.member.roles.cache.has(role.id))
    await i.member.roles.add(role, 'Linked their Minecraft account')
}

const isInvite = (url) =>
  /^https:\/\/(discord\.gg|discord\.com\/invite)\/[A-Za-z0-9-]{2,32}$/.test(
    url || '',
  )

/**
 * A permanent invite to the rules channel (or welcome): reuses one that already exists, else makes one.
 * Saved in the bot's state and handed to the Social server, which gives it to the launcher's "Join our
 * Discord" button. Returns the URL or null.
 */
async function permanentInvite(ctx) {
  const s = ctx.state
  const channel =
    ctx.guild.channels.cache.get(s.channels?.rules) ||
    ctx.guild.channels.cache.get(s.channels?.welcome)
  if (!channel) return null
  let found = null
  try {
    const invites = await channel.fetchInvites()
    const forever = [...invites.values()].filter(
      (v) => !v.maxAge && !v.maxUses && !v.temporary,
    )
    found =
      forever.find((v) => v.url === s.invite) ||
      forever.find((v) => v.inviterId === ctx.guild.members.me.id) ||
      forever[0] ||
      null
  } catch {}
  if (!found)
    found = await channel.createInvite({
      maxAge: 0,
      maxUses: 0,
      unique: false,
      reason: "Stellar Launcher's Join our Discord button",
    })
  const url = found?.url
  if (!isInvite(url)) return null
  if (s.invite !== url) {
    s.invite = url
    ctx.save()
  }
  return url
}

/**
 * Makes sure there's an invite (checked once per start) and tells the Social server. index.js calls it
 * again every few minutes (one small local request), so a server that was offline or restarted gets it too.
 */
async function shareInvite(ctx, deps = {}) {
  if (!ctx.inviteChecked) {
    ctx.inviteChecked = true
    try {
      ctx.inviteUrl = await permanentInvite(ctx)
    } catch (e) {
      // Usually a missing Create Invite permission on the rules channel.
      console.warn('Stellar invite • could not make one (' + (e.code || e.message) + ')')
      ctx.inviteUrl = ctx.state.invite && isInvite(ctx.state.invite) ? ctx.state.invite : null
    }
    if (ctx.inviteUrl) console.log('Stellar invite • ' + ctx.inviteUrl)
  }
  const url = ctx.inviteUrl
  if (!url) return null
  const result = await call('/discord/invite', { url }, deps)
  ctx.sharedInvite = result?.body?.ok ? url : null
  return url
}

module.exports = {
  handle,
  replyFor,
  shareInvite,
  permanentInvite,
  readSecret,
  call,
  tooSoon,
  isInvite,
  SECRET_FILE,
  SOCIAL,
}
