const { ChannelType: T, PermissionFlagsBits: P } = require('discord.js')
const { sections, channels, roles, acl, required } = require('./layout')
const { panels } = require('./guide')
function blank() {
  return {
    channels: {},
    roles: {},
    posts: {},
    tickets: {},
    next: 1,
    ready: false,
  }
}
function get(ctx, key) {
  return ctx.guild.channels.cache.get(ctx.state.channels[key])
}
async function ensure(ctx) {
  const { guild: g, state: s, save } = ctx
  const missing = g.members.me.permissions.missing(required)
  if (missing.length)
    throw Error('Missing bot permissions • ' + missing.join(', '))
  await g.roles.fetch()
  await g.channels.fetch()
  for (const [name, color] of Object.entries(roles)) {
    let role = g.roles.cache.get(s.roles[name])
    if (!role) {
      if (g.roles.cache.some((r) => r.name === name))
        throw Error(
          'Role name already taken • ' +
            name +
            '. Rename the existing role first.',
        )
      role = await g.roles.create({
        name,
        colors: { primaryColor: color },
        permissions: [],
        hoist: ['Moderator', 'Developer', 'Support', 'Booster'].includes(name),
      })
      s.roles[name] = role.id
      save()
    }
    if (!role.editable || role.permissions.bitfield !== 0n)
      throw Error(
        'Check role order and remove extra server permissions from ' + name,
      )
  }
  async function create(key, name, type, access, parent) {
    const existing = get(ctx, key)
    if (existing) {
      if (existing.type !== type)
        throw Error('Unexpected channel type for ' + name)
      return
    }
    if (
      g.channels.cache.some(
        (c) => c.name === name && (!parent || c.parentId === parent),
      )
    )
      throw Error('Channel name already taken • ' + name)
    const channel = await g.channels.create({
      name,
      type,
      parent,
      permissionOverwrites: acl(ctx, access),
      ...(type === T.GuildVoice
        ? { userLimit: key === 'Duos' ? 2 : key === 'Squads' ? 4 : 0 }
        : {}),
      ...(type === T.GuildText
        ? { rateLimitPerUser: key === 'media' ? 15 : 2 }
        : {}),
    })
    s.channels[key] = channel.id
    save()
  }
  for (const [key, name, access] of sections) {
    await create(ctxKey(key), name, T.GuildCategory, access)
    for (const c of channels.filter((c) => c.section === key))
      await create(c.id, c.name, c.type, c.access, s.channels[ctxKey(key)])
  }
  for (const [key, data] of Object.entries(panels(ctx))) {
    const ch = get(ctx, key)
    let msg
    if (s.posts[key])
      msg = await ch.messages.fetch(s.posts[key]).catch((e) => {
        if (e.code !== 10008) throw e
      })
    if (msg) await msg.edit(data)
    else {
      s.posts[key] = (await ch.send(data)).id
      save()
    }
  }
  s.ready = true
  save()
}
const ctxKey = (k) => 'category:' + k
async function syncBoost(ctx, m) {
  const id = ctx.state.roles.Booster
  if (!id || m.user.bot) return
  if (m.premiumSinceTimestamp && !m.roles.cache.has(id)) await m.roles.add(id)
  if (!m.premiumSinceTimestamp && m.roles.cache.has(id))
    await m.roles.remove(id)
}
async function log(ctx, key, text) {
  const ch = get(ctx, key)
  if (
    !ch ||
    !ch.permissionOverwrites.cache.get(ctx.guild.id)?.deny.has(P.ViewChannel)
  )
    return
  await ch.send(text).catch(() => console.warn('Could not send staff log'))
}
module.exports = { blank, ensure, get, syncBoost, log, ctxKey }
