const { test } = require('node:test')
const assert = require('node:assert/strict')
const { Collection, PermissionsBitField } = require('discord.js')
const { ensure, blank, syncBoost, get } = require('./server')
const {
  acl,
  channels,
  topics,
  forms,
  roles,
  inviteBits,
  sections,
} = require('./layout')
const { panels } = require('./guide')
const { commands, modal, route, ask } = require('./commands')
const t = require('./tickets')
function mock() {
  let n = 100
  const guild = {
    id: 'server',
    ownerId: 'owner',
    members: {
      me: { id: 'bot', permissions: { missing: () => [] } },
      fetch: async () => new Collection(),
    },
  }
  const manager = () => ({ cache: new Collection(), fetch: async () => {} })
  guild.roles = manager()
  guild.roles.create = async (data) => {
    const role = {
      ...data,
      editable: true,
      id: String(n++),
      permissions: new PermissionsBitField(data.permissions),
    }
    guild.roles.cache.set(role.id, role)
    return role
  }
  guild.channels = manager()
  guild.channels.create = async (data) => {
    const posts = new Collection()
    const ch = {
      ...data,
      id: String(n++),
      parentId: data.parent,
      children: manager(),
      permissionOverwrites: manager(),
      posts,
      edit: async (data) => Object.assign(ch, { last: data }),
      send: async (data) => {
        const msg = {
          ...data,
          id: String(n++),
          edit: async (data) => Object.assign(msg, data),
        }
        posts.set(msg.id, msg)
        return msg
      },
      messages: {
        fetch: async (id) => posts.get(id),
        edit: async (id, d) => posts.get(id).edit(d),
      },
    }
    guild.channels.cache.set(ch.id, ch)
    return ch
  }
  return { guild, state: blank(), save: () => {} }
}
function person(id, ...r) {
  return { user: { id }, member: { id, roles: { cache: new Set(r) } } }
}
test('owner only, repeat setup, exact names and panels', async () => {
  const c = mock()
  assert.match(await route(c, { ...person('x'), customId: 'build' }), /owner/)
  await ensure(c)
  await ensure(c)
  assert.equal(c.guild.channels.cache.size, channels.length + sections.length)
  assert.equal(c.guild.roles.cache.size, Object.keys(roles).length)
  assert.equal(get(c, 'general').name, '📝┃general')
  assert.ok(channels.every((x) => x.name.includes('┃')))
  assert.equal(get(c, 'open-ticket').posts.size, 1)
  for (const panel of Object.values(panels(c)))
    for (const item of panel.components) item.toJSON()
  for (const cmd of commands) cmd.toJSON()
})
test('private ACL, role restrictions and minimum bot permissions', async () => {
  const c = mock()
  await ensure(c)
  const perms = new PermissionsBitField(BigInt(inviteBits))
  assert.equal(perms.has('Administrator'), false)
  for (const mode of ['chat', 'tickets', 'info', 'team', 'boost', 'preview']) {
    const rows = acl(c, mode)
    for (const row of rows) assert.ok(perms.has([...row.allow, ...row.deny]))
    if (!['info'].includes(mode))
      assert.ok(
        rows.find((r) => r.id === c.guild.id).deny.includes('ViewChannel'),
      )
  }
  const open = acl(c, 'tickets', { user: 'x' })
  assert.ok(open.some((r) => r.id === 'x'))
  assert.ok(!open.some((r) => r.id === c.state.roles.Developer))
  assert.ok(
    !acl(c, 'tickets', { user: 'x', closed: true }).some((r) => r.id === 'x'),
  )
})
test('four distinct forms and reason menus', () => {
  forms.forEach(([, label, , questions], i) => {
    const data = modal({ values: [String(i)], showModal: (m) => m.toJSON() })
    assert.equal(data.title, label)
    assert.equal(data.components.length, questions.length)
    assert.equal(
      t.question({ topic: label, closed: false }).components[0].toJSON()
        .components[0].disabled,
      false,
    )
  })
})
test('open, duplicate protection, reason, claim, response, close and reopen', async () => {
  const c = mock()
  await ensure(c)
  const user = person('u')
  await route(c, {
    ...user,
    customId: 'new:0',
    fields: {
      getTextInputValue: (id) => (id === 'field0' ? 'Player' : 'Test'),
    },
  })
  const entry = t.active(c, 'u')
  assert.ok(entry)
  assert.match(await t.open(c, user, topics[0], []), /current ticket/)
  const channel = c.guild.channels.cache.get(entry.id)
  const info = { channelId: entry.id, channel }
  const staff = { ...info, ...person('s', c.state.roles.Support) }
  const reason = {
    ...info,
    ...user,
    values: ['Other'],
    message: channel.posts.get(entry.prompt),
  }
  await t.reason(c, reason)
  assert.equal(entry.reason, 'Other')
  assert.equal(await t.action(c, { ...user, ...info }, 'claim'), 'Staff only.')
  await t.action(c, staff, 'claim')
  assert.equal(entry.agent, 's')
  assert.equal(
    channel.posts.get(entry.post).embeds[1].fields[0].value,
    'Player',
  )
  t.onMessage(c, { ...staff, author: staff.user, createdTimestamp: 100 })
  assert.equal(entry.waiting, 100)
  t.onMessage(c, { ...user, ...info, author: user.user, createdTimestamp: 210 })
  assert.equal(entry.waiting, null)
  await t.action(c, staff, 'close')
  assert.equal(entry.closed, true)
  assert.ok(!channel.last.permissionOverwrites.some((r) => r.id === 'u'))
  await t.action(c, staff, 'reopen')
  assert.ok(!entry.closed)
  assert.ok(channel.last.permissionOverwrites.some((r) => r.id === 'u'))
})
test('3 hour reason deadline, 24 hour reply, no deadline for staff wait', () => {
  const h = 3600000
  assert.ok(t.expired({ created: 0 }, 3 * h))
  assert.ok(!t.expired({ created: 0 }, 3 * h - 1))
  assert.ok(!t.expired({ created: 0, reason: 'HUD' }, 88 * h))
  assert.ok(t.expired({ reason: 'Other', waiting: h }, 25 * h))
  assert.ok(!t.expired({ closed: true, created: 0 }, 72 * h))
})
test('booster sync adds and removes the role', async () => {
  const c = mock()
  await ensure(c)
  const m = person('a').member
  m.user = { bot: false }
  m.roles.add = (k) => m.roles.cache.add(k)
  m.roles.remove = (k) => m.roles.cache.delete(k)
  m.premiumSinceTimestamp = 23
  await syncBoost(c, m)
  assert.ok(m.roles.cache.has(c.state.roles.Booster))
  m.premiumSinceTimestamp = null
  await syncBoost(c, m)
  assert.equal(m.roles.cache.size, 0)
})
test('AI only receives question, budget falls back to local guide', async () => {
  const c = mock()
  c.limit = 1
  c.ai = {
    responses: {
      create: async (data) => {
        assert.equal(data.store, false)
        assert.equal(data.input, 'test')
        return { output_text: 'done' }
      },
    },
  }
  assert.match(await ask(c, 'test', 'one'), /done/)
  assert.match(await ask(c, 'java', 'two'), /Java 25/)
  assert.match(await ask(c, 'password: x', 'three'), /Remove secrets/)
})
