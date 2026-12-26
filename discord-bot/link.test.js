const { test } = require('node:test')
const assert = require('node:assert/strict')
const { Collection } = require('discord.js')
const link = require('./link')
const { commands } = require('./commands')

const SECRET = 'x'.repeat(64)
let clock = 1e9
/** A /link interaction from a member, with roles the test can look at. */
function interaction(code, userId = '123456789012345678', guildRoles = []) {
  const roles = new Collection(guildRoles.map((r) => [r.id, r]))
  const mine = new Collection()
  return {
    user: { id: userId, username: 'alice' },
    options: { getString: (name) => (name === 'code' ? code : null) },
    guild: { roles: { cache: roles } },
    member: {
      roles: {
        cache: mine,
        add: async (role) => mine.set(role.id, role),
      },
    },
  }
}
/** A stand-in for the Social server: records calls and answers with `reply`. */
function server(reply) {
  const calls = []
  return {
    calls,
    deps: {
      readSecret: () => SECRET,
      now: () => (clock += 10000),
      fetch: async (url, opts) => {
        calls.push({ url, opts, body: JSON.parse(opts.body) })
        const r = typeof reply === 'function' ? reply() : reply
        if (r instanceof Error) throw r
        return { status: r.status, json: async () => r.body }
      },
    },
  }
}

test('/link is a registered command with a required code', () => {
  const json = commands.find((c) => c.name === 'link').toJSON()
  assert.equal(json.options[0].name, 'code')
  assert.equal(json.options[0].required, true)
})

test('/link sends the Discord id and code with the secret, and says it worked', async () => {
  const s = server({ status: 200, body: { ok: true, name: 'Alice', reward: 1000 } })
  const linked = { id: 'r1', name: 'Linked', editable: true, managed: false }
  const i = interaction('abc123', '111111111111111111', [linked])
  const reply = await link.handle({}, i, s.deps)
  assert.match(reply, /Linked to \*\*Alice\*\*/)
  assert.match(reply, /1000 Stardust/)
  assert.equal(s.calls.length, 1)
  assert.equal(s.calls[0].url, link.SOCIAL + '/discord/claim')
  assert.equal(s.calls[0].opts.headers.authorization, 'Bearer ' + SECRET)
  assert.deepEqual(s.calls[0].body, {
    discordId: '111111111111111111',
    discordName: 'alice',
    code: 'abc123',
  })
  // The optional Linked role is given when the server has one the bot can hand out.
  assert.ok(i.member.roles.cache.has('r1'))
})

test('no Linked role on the server: linking still works and nothing is created', async () => {
  const s = server({ status: 200, body: { ok: true, name: 'Alice', reward: 1000 } })
  const i = interaction('abc123', '222222222222222222')
  assert.match(await link.handle({}, i, s.deps), /Linked/)
  assert.equal(i.member.roles.cache.size, 0)
})

test('the reason a link failed is passed on', async () => {
  for (const [error, message] of [
    ['bad_code', "That code isn't right. Check it in the launcher and try again."],
    ['expired', 'That code expired. Get a new one in the launcher.'],
    ['discord_linked', 'This Discord account is already linked to Alice.'],
    ['account_linked', 'Alice is already linked to a Discord account.'],
    ['rate_limited', 'Too many tries. Wait a few minutes, then try again.'],
  ]) {
    const s = server({ status: 409, body: { ok: false, error, message } })
    const i = interaction('ZZZZZZ', '3' + String(clock).padStart(17, '0'))
    assert.equal(await link.handle({}, i, s.deps), message)
    assert.equal(i.member.roles.cache.size, 0)
  }
})

test('server offline, or the secret refused: a clear message', async () => {
  const off = server(new Error('ECONNREFUSED'))
  assert.match(await link.handle({}, interaction('abc123', '444444444444444444'), off.deps), /offline/)
  const refused = server({ status: 401, body: { ok: false, error: 'unauthorized' } })
  assert.match(await link.handle({}, interaction('abc123', '555555555555555555'), refused.deps), /isn't set up/)
  const noSecret = server({ status: 200, body: { ok: true } })
  noSecret.deps.readSecret = () => null
  assert.match(await link.handle({}, interaction('abc123', '666666666666666666'), noSecret.deps), /offline/)
  assert.equal(noSecret.calls.length, 0)
})

test('one try every few seconds per member', async () => {
  const s = server({ status: 409, body: { ok: false, message: 'nope' } })
  s.deps.now = () => 5e9
  assert.equal(await link.handle({}, interaction('abc123', '777777777777777777'), s.deps), 'nope')
  assert.match(await link.handle({}, interaction('abc123', '777777777777777777'), s.deps), /Wait/)
  assert.equal(s.calls.length, 1)
})

test('the invite: an existing permanent one is reused, else one is made, and the server is told', async () => {
  const made = []
  const existing = new Collection([
    ['a', { url: 'https://discord.gg/temp1', maxAge: 3600, maxUses: 0 }],
    ['b', { url: 'https://discord.gg/Forever1', maxAge: 0, maxUses: 0, inviterId: 'bot' }],
  ])
  const channel = {
    fetchInvites: async () => existing,
    createInvite: async (o) => {
      made.push(o)
      return { url: 'https://discord.gg/NewOne1' }
    },
  }
  let saves = 0
  const ctx = {
    state: { channels: { rules: 'c1' } },
    save: () => saves++,
    guild: { channels: { cache: new Collection([['c1', channel]]) }, members: { me: { id: 'bot' } } },
  }
  const s = server({ status: 200, body: { ok: true } })
  assert.equal(await link.shareInvite(ctx, s.deps), 'https://discord.gg/Forever1')
  assert.equal(ctx.state.invite, 'https://discord.gg/Forever1')
  assert.equal(saves, 1)
  assert.equal(made.length, 0)
  assert.equal(s.calls[0].url, link.SOCIAL + '/discord/invite')
  assert.deepEqual(s.calls[0].body, { url: 'https://discord.gg/Forever1' })

  // No permanent invite yet: one is made that never expires.
  existing.delete('b')
  const ctx2 = { ...ctx, state: { channels: { rules: 'c1' } }, inviteChecked: false }
  assert.equal(await link.permanentInvite(ctx2), 'https://discord.gg/NewOne1')
  assert.deepEqual(
    { maxAge: made[0].maxAge, maxUses: made[0].maxUses },
    { maxAge: 0, maxUses: 0 },
  )
})
