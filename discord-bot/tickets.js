const {
  ChannelType: T,
  StringSelectMenuBuilder,
  escapeMarkdown,
} = require('discord.js')
const { acl, ticketName, canSupport } = require('./layout')
const { card, controls, row } = require('./guide')
const { get, log, ctxKey } = require('./server')
const pending = new Set()
async function lock(key, fn) {
  if (pending.has(key))
    return 'Already processing that request. Try again shortly.'
  pending.add(key)
  try {
    return await fn()
  } finally {
    pending.delete(key)
  }
}
const reasons = [
  ['Launcher', 'Performance', 'HUD or mods', 'Account', 'Other'],
  ['Ban', 'Mute', 'Warning', 'Other'],
  ['Harassment', 'Cheating', 'Spam or scams', 'Other'],
  ['Missing purchase', 'Billing issue', 'Refund request', 'Other'],
]
const hour = 3600000
function question(t) {
  const menu = new StringSelectMenuBuilder()
    .setCustomId('reason')
    .setPlaceholder(t.reason || 'Choose your reason')
    .setDisabled(!!t.reason || !!t.closed)
  menu.addOptions(
    reasons[require('./layout').topics.indexOf(t.topic)].map((label) => ({
      label,
      value: label,
      default: t.reason === label,
    })),
  )
  return {
    embeds: [
      {
        title: '📝 Please select the reason for your ticket',
        color: 0x6495ff,
        description: t.reason
          ? 'Selected • ' + t.reason
          : t.closed
            ? 'Closed'
            : 'Choose within **3 hours** or the ticket will close.',
      },
    ],
    components: [row(menu)],
  }
}
function summary(t, fields = []) {
  const handling = t.closed
    ? 'Closed'
    : t.agent
      ? 'Claimed by <@' + t.agent + '>'
      : 'Requires **Anyone**'
  return {
    embeds: [
      {
        color: 0x6495ff,
        description:
          'Thank you for creating a support ticket.\nOur Stellar team will review your issue shortly.',
      },
      {
        color: 0x6495ff,
        fields: [...fields, { name: 'Handling', value: handling }],
        footer: { text: t.topic + ' • #' + t.number },
      },
    ],
    components: controls(t),
  }
}
async function notify(ctx, t, text) {
  try {
    const u = await ctx.guild.client.users.fetch(t.user)
    await u.send(
      '✦ Stellar Client • Ticket #' +
        t.number +
        '\n' +
        text +
        (t.closed
          ? ''
          : '\nhttps://discord.com/channels/' + ctx.guild.id + '/' + t.id),
    )
  } catch {}
}
async function reason(ctx, i) {
  return lock('ticket:' + i.channelId, async () => {
    const t = ctx.state.tickets[i.channelId]
    if (!t || t.closed || t.reason || t.user !== i.user.id)
      return 'Only the opener can choose a reason once.'
    const choice = i.values[0]
    if (!reasons[require('./layout').topics.indexOf(t.topic)].includes(choice))
      return 'Invalid reason.'
    t.reason = choice
    t.waiting = null
    ctx.save()
    await i.message.edit(question(t))
    return 'Reason saved. Staff can now review your ticket.'
  })
}
function active(ctx, user) {
  return Object.values(ctx.state.tickets).find(
    (t) => t.user === user && !t.closed && ctx.guild.channels.cache.has(t.id),
  )
}
async function open(ctx, i, topic, details) {
  return lock('user:' + i.user.id, async () => {
    const { state: s, guild: g, save } = ctx
    if (s.restricted?.[i.user.id])
      return 'Ticket access is restricted. Please contact a moderator.'
    const old = active(ctx, i.user.id)
    if (old) return 'Your current ticket is <#' + old.id + '>.'
    if (get(ctx, ctxKey('open')).children.cache.size >= 50)
      return 'The support queue is full. Please try again later.'
    const number = s.next++
    save()
    const t = {
      created: Date.now(),
      number,
      user: i.user.id,
      topic,
      closed: false,
      agent: null,
    }
    const ch = await g.channels.create({
      name: ticketName(number),
      type: T.GuildText,
      parent: s.channels[ctxKey('open')],
      permissionOverwrites: acl(ctx, 'tickets', t),
    })
    t.id = ch.id
    s.tickets[t.id] = t
    save()
    const msg = await ch.send({
      ...summary(
        t,
        details.map((f) => ({
          name: f.name,
          value: escapeMarkdown(f.value).slice(0, 1024),
        })),
      ),
      content: '<@' + t.user + '>',
      allowedMentions: { users: [t.user], parse: [] },
    })
    t.post = msg.id
    save()
    t.prompt = (await ch.send(question(t))).id
    save()
    void notify(
      ctx,
      t,
      'Your ticket is open. Please select a reason within 3 hours.',
    )
    await log(
      ctx,
      'ticket-logs',
      'Opened #' + number + ' • ' + topic + ' • <#' + ch.id + '>',
    )
    return 'Ticket opened • <#' + ch.id + '>'
  })
}
async function transcript(ch) {
  let before,
    lines = []
  for (;;) {
    const batch = await ch.messages.fetch({ limit: 100, before, cache: false })
    if (!batch.size) break
    for (const m of batch.values()) {
      lines.push(
        m.createdAt.toISOString() +
          ' | ' +
          m.author.id +
          ' | ' +
          m.author.username +
          '\n' +
          m.content +
          '\n' +
          m.embeds
            .map((e) =>
              [
                e.title,
                e.description,
                ...e.fields.map((f) => f.name + ' ' + f.value),
              ]
                .filter(Boolean)
                .join('\n'),
            )
            .join('\n') +
          '\n' +
          m.attachments.map((a) => '[Attachment: ' + a.name + ']').join('\n'),
      )
    }
    before = batch.last().id
    if (batch.size < 100) break
    if (lines.length >= 10000) {
      lines.push('[Only the latest 10,000 messages are included.]')
      break
    }
  }
  const attachment = Buffer.from(lines.reverse().join('\n'))
  if (attachment.length > 7800000)
    return 'Transcript too large to export. The channel history is still available.'
  return {
    content: 'Private staff transcript. Handle securely.',
    files: [{ attachment, name: ch.id + '.txt' }],
  }
}
async function archive(ctx) {
  const s = ctx.state
  const current = get(ctx, ctxKey('closed'))
  if (current && current.children.cache.size < 50) return current
  const n = (s.archiveIndex || 1) + 1
  const next = await ctx.guild.channels.create({
    name: '✦  CLOSED TICKETS ' + n,
    type: T.GuildCategory,
    permissionOverwrites: acl(ctx, 'tickets'),
  })
  s.archiveIndex = n
  s.channels[ctxKey('closed')] = next.id
  ctx.save()
  return next
}
async function action(ctx, i, op) {
  const t = ctx.state.tickets[i.channelId]
  if (!t) return 'Use this inside a ticket.'
  const staff = i.auto === true || canSupport(ctx, i.member)
  if (!staff && !(op === 'close' && i.user.id === t.user && !t.closed))
    return 'Staff only.'
  return lock('ticket:' + t.id, async () => {
    const ch = i.channel
    if (i.auto && !expired(t, Date.now())) return 'Ticket active.'
    if (op === 'export') return transcript(ch)
    if (op === 'claim') {
      if (t.closed) return 'Reopen this ticket first.'
      if (t.agent && t.agent !== i.user.id && i.user.id !== ctx.guild.ownerId)
        return 'Another staff member has claimed it.'
      t.agent = t.agent ? null : i.user.id
    } else if (op === 'close' || op === 'reopen') {
      const closed = op === 'close'
      if (t.closed === closed)
        return 'This ticket is already ' + (closed ? 'closed.' : 'open.')
      if (!closed && active(ctx, t.user))
        return 'This member already has an open ticket.'
      const parent = closed ? await archive(ctx) : get(ctx, ctxKey('open'))
      if (!parent || parent.children.cache.size >= 50)
        return 'The destination category is missing or full. Ask the owner to archive older channels.'
      if (!closed) await ctx.guild.members.fetch(t.user)
      const next = {
        ...t,
        closed,
        agent: null,
        waiting: null,
        created: Date.now(),
      }
      const overwrites = acl(ctx, 'tickets', next)
      await ch.edit({
        parent: parent.id,
        permissionOverwrites: overwrites,
        lockPermissions: false,
      })
      Object.assign(t, next)
    } else return 'Unknown action.'
    ctx.save()
    await log(
      ctx,
      'ticket-logs',
      'Ticket #' +
        t.number +
        ' • ' +
        (op === 'claim' && !t.agent ? 'release' : op) +
        ' by <@' +
        i.user.id +
        '> • <#' +
        t.id +
        '>',
    )
    const message = t.post
      ? await ch.messages.fetch(t.post).catch(() => null)
      : null
    if (message)
      await message.edit(
        summary(t, message.embeds[1]?.fields.slice(0, -1) || []),
      )
    else {
      t.post = (await ch.send(summary(t))).id
      ctx.save()
    }
    if (t.prompt && op !== 'claim')
      await ch.messages.edit(t.prompt, question(t)).catch(() => {})
    const text =
      op === 'claim'
        ? t.agent
          ? 'Ticket claimed by <@' + i.user.id + '>'
          : 'Ticket released.'
        : op === 'close'
          ? i.auto
            ? 'Ticket closed due to inactivity.'
            : 'Ticket closed.'
          : 'Ticket reopened.'
    if (op !== 'close')
      await ch.send({
        embeds: [{ color: 0x20ced8, title: 'Ticket', description: text }],
      })
    void notify(ctx, t, text)
    return 'Ticket updated.'
  })
}
function onMessage(ctx, m) {
  const t = ctx.state.tickets[m.channelId]
  if (!t || t.closed || !t.reason || m.author.bot || !m.member) return
  if (m.author.id === t.user) t.waiting = null
  else if (canSupport(ctx, m.member)) {
    if (!t.waiting)
      void notify(ctx, t, 'Staff replied. Please answer within 24 hours.')
    t.waiting = m.createdTimestamp
  } else return
  ctx.save()
}
function expired(t, now) {
  return (
    !t.closed &&
    (!t.reason
      ? now - t.created >= 3 * hour
      : !!t.waiting && now - t.waiting >= 24 * hour)
  )
}
async function sweep(ctx) {
  for (const t of Object.values(ctx.state.tickets)) {
    const channel = ctx.guild.channels.cache.get(t.id)
    if (!channel || !expired(t, Date.now())) continue
    if (t.reason) {
      const recent = await channel.messages.fetch({ limit: 100 })
      if (
        recent.some(
          (m) => m.author.id === t.user && m.createdTimestamp >= t.waiting,
        )
      ) {
        t.waiting = null
        ctx.save()
        continue
      }
      if (recent.size === 100 && recent.last().createdTimestamp > t.waiting)
        continue
    }
    const bot = ctx.guild.members.me
    if (expired(t, Date.now()))
      await action(
        ctx,
        { channelId: t.id, channel, member: bot, user: bot.user, auto: true },
        'close',
      )
  }
}
module.exports = {
  open,
  action,
  lock,
  active,
  reason,
  expired,
  sweep,
  onMessage,
  summary,
  question,
}
