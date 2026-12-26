// Running the bot from more than one PC, one at a time.
//
// Two copies running at once would both answer every command and post every release twice, so the copy that
// is on holds a "lease": a message in a private channel (#stellar-bot-sync, only the bot and server admins can
// see it) that it edits every minute. A copy that starts while another one's lease is fresh stops at once and
// says where the bot is running. Once a copy has been off for 3 minutes (or closed normally), another can start.
//
// The same message carries the bot's memory (data/<server-id>.json: channels, roles, tickets, releases posted)
// as an attachment, so the next PC picks up exactly where the last one stopped. The newer of the local file and
// the one in Discord wins.
const os = require('node:os')
const crypto = require('node:crypto')
const { ChannelType, PermissionFlagsBits: P } = require('discord.js')

const CHANNEL = 'stellar-bot-sync'
const TOPIC = 'Used by the Stellar bot to run from more than one PC. Leave this channel and its message alone.'
const RENEW_MS = 60 * 1000
/** A lease not renewed for this long belongs to a copy that is gone (crashed, PC asleep or off). */
const STALE_MS = 3 * 60 * 1000
const MARK = /`lease:(\{.*?\})`/

const me = crypto.randomUUID()
/** This PC, without its name: an old lease from this same PC belongs to a copy that is gone (the Windows guard in
 * index.js lets only one copy run per PC), so it can be taken over at once. */
const host = crypto.createHash('sha256').update(os.hostname() + os.homedir()).digest('hex').slice(0, 12)
const label = () => (process.env.STELLAR_BOT_NAME || os.hostname() || 'a PC').slice(0, 40)

/** The lease written in a message, or null. */
function readLease(msg) {
  const m = MARK.exec(msg?.content || '')
  if (!m) return null
  try {
    return JSON.parse(m[1])
  } catch {
    return null
  }
}

/** Whether another copy is on: its lease is fresh (renewed in the last 3 minutes) and wasn't let go. */
function heldByOther(lease, editedAt, now = Date.now(), self = me, thisPc = host) {
  if (!lease || lease.id === self || lease.released || lease.host === thisPc) return false
  return now - editedAt < STALE_MS
}

/** The newer of two saved states (by savedAt); local wins a tie. */
function newer(local, remote) {
  if (!remote || typeof remote !== 'object') return local
  return (remote.savedAt || 0) > (local?.savedAt || 0) ? remote : local
}

function content(lease) {
  const when = lease.released ? 'off since' : 'running since'
  return (
    'Stellar bot • ' + (lease.released ? 'off' : 'on') + ' • ' + lease.label + ' (' + when + ' <t:' + Math.floor(lease.since / 1000) + ':R>)\n' +
    '`lease:' + JSON.stringify(lease) + '`'
  )
}

async function findChannel(guild) {
  await guild.channels.fetch()
  const ch = guild.channels.cache.find((c) => c.type === ChannelType.GuildText && c.name === CHANNEL)
  if (ch) return ch
  return guild.channels.create({
    name: CHANNEL,
    type: ChannelType.GuildText,
    topic: TOPIC,
    permissionOverwrites: [
      { id: guild.roles.everyone.id, deny: [P.ViewChannel] },
      {
        id: guild.members.me.id,
        allow: [P.ViewChannel, P.SendMessages, P.AttachFiles, P.ReadMessageHistory, P.ManageMessages],
      },
    ],
  })
}

async function findMessage(channel) {
  const msgs = await channel.messages.fetch({ limit: 20 })
  return [...msgs.values()].find((m) => m.author.id === channel.client.user.id && readLease(m)) || null
}

const editedAt = (msg) => msg.editedTimestamp || msg.createdTimestamp

/**
 * Takes the lease before the bot does anything. Resolves false when another copy is on (the caller stops).
 * Fills `state` from Discord when the copy there is newer than this PC's.
 */
async function start(ctx, { guild, state, writeLocal }) {
  const channel = await findChannel(guild)
  let msg = await findMessage(channel)
  const lease = readLease(msg)
  if (msg && heldByOther(lease, editedAt(msg))) {
    console.log(
      'Stellar is already running on ' + lease.label + '. Close it there first, or wait until it has been off for 3 minutes.',
    )
    return false
  }
  // The memory: Discord's copy if it is newer than this PC's.
  const att = msg?.attachments.find((a) => a.name === 'state.json')
  if (att) {
    try {
      const res = await fetch(att.url, { signal: AbortSignal.timeout(20000) })
      const remote = await res.json()
      if (newer(state, remote) === remote) {
        for (const k of Object.keys(state)) delete state[k]
        Object.assign(state, remote)
        writeLocal()
        console.log('Stellar • picked up the bot\'s memory from ' + (lease?.label || 'the last PC') + '.')
      }
    } catch (e) {
      console.warn('Stellar • could not read the saved memory from Discord (' + (e.code || e.message) + '); using this PC\'s.')
    }
  }
  const mine = { id: me, host, label: label(), since: Date.now() }
  const body = () => ({
    content: content(mine),
    files: [{ attachment: Buffer.from(JSON.stringify(state, null, 2)), name: 'state.json' }],
    attachments: [],
  })
  msg = msg ? await msg.edit(body()) : await channel.send(body())
  // Two PCs starting in the same moment: the later write wins, the other one stops here.
  await new Promise((r) => setTimeout(r, 3000))
  const check = await channel.messages.fetch(msg.id).catch(() => null)
  if (readLease(check)?.id !== me) {
    console.log('Stellar was started on another PC at the same moment. This copy stops.')
    return false
  }
  ctx.handoff = { channel, msgId: msg.id, mine, body, dirty: false }
  return true
}

/** Renews the lease every minute and sends the memory when it changed. Stops the bot if another PC took over. */
function keep(ctx, stop, report) {
  const run = async () => {
    const h = ctx.handoff
    const msg = await h.channel.messages.fetch(h.msgId).catch(() => null)
    const lease = readLease(msg)
    if (msg && lease && lease.id !== me) {
      console.log('Stellar was started on ' + lease.label + ', so this copy stops.')
      return stop()
    }
    const send = h.dirty ? h.body() : { content: content(h.mine) }
    h.dirty = false
    if (msg) await msg.edit(send)
    else h.msgId = (await h.channel.send(h.body())).id
  }
  setInterval(() => run().catch(report), RENEW_MS).unref()
}

/** On close: the latest memory goes to Discord and the lease is let go, so another PC can start right away. */
async function release(ctx) {
  const h = ctx.handoff
  if (!h) return
  ctx.handoff = null
  h.mine.released = true
  h.mine.since = Date.now()
  const msg = await h.channel.messages.fetch(h.msgId).catch(() => null)
  if (msg && readLease(msg)?.id === me) await msg.edit(h.body())
}

module.exports = { start, keep, release, readLease, heldByOther, newer, CHANNEL }
