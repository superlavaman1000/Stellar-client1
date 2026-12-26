const fs = require('node:fs')
// .env and data/ live here: this folder, or another one named by STELLAR_BOT_HOME (to keep a token and the
// bot's memory outside a git checkout).
process.chdir(process.env.STELLAR_BOT_HOME || __dirname)
if (fs.existsSync('.env')) process.loadEnvFile('.env')
const {
  Client,
  Events,
  GatewayIntentBits: I,
  MessageFlags,
  ActivityType,
} = require('discord.js')
const { blank, get, syncBoost } = require('./server')
const { route, commands, modal, syncAll } = require('./commands')
const { onMessage, sweep, lock } = require('./tickets')
const { inviteBits } = require('./layout')
const { card } = require('./guide')
const handoff = require('./handoff')
const env = process.env
const guildId = env.DISCORD_GUILD_ID?.trim()
if (!env.DISCORD_TOKEN || !/^\d{17,20}$/.test(guildId || '')) {
  console.error(
    'Set DISCORD_TOKEN and DISCORD_GUILD_ID in .env before starting.',
  )
  process.exit(1)
}
const client = new Client({
  intents: [I.Guilds, I.GuildMembers, I.GuildMessages, I.MessageContent],
  allowedMentions: { parse: [], repliedUser: false },
})
const file = 'data/' + guildId + '.json'
fs.mkdirSync('data', { recursive: true })
const state = fs.existsSync(file)
  ? JSON.parse(fs.readFileSync(file, 'utf8'))
  : blank()
function writeFile() {
  fs.writeFileSync(file + '.tmp', JSON.stringify(state, null, 2), {
    mode: 0o600,
  })
  fs.renameSync(file + '.tmp', file)
}
function save() {
  state.savedAt = Date.now()
  writeFile()
  // goes to Discord with the next lease renewal, for the next PC (handoff.js)
  if (ctx.handoff) ctx.handoff.dirty = true
}
const ctx = {
  state,
  save,
  limit: Math.max(0, parseInt(env.AI_DAILY_LIMIT || '60', 10) || 0),
  model: env.OPENAI_MODEL || 'gpt-4.1-mini',
  ai: env.OPENAI_API_KEY
    ? new (require('openai').OpenAI)({ timeout: 20000, maxRetries: 1 })
    : null,
  // The newest Stellar Launcher installer on GitHub, unless .env names another download page.
  url:
    env.STELLAR_DOWNLOAD_URL ||
    'https://github.com/superlavaman1000/Stellar-client1/releases/latest',
}
if (ctx.url && new URL(ctx.url).protocol !== 'https:')
  throw Error('Provide an HTTPS download URL')
const report = (e) =>
  console.error(
    'Stellar error •',
    e.name,
    e.code || e.status || 'check configuration',
  )
client.on(Events.Error, report)
/** True once this copy holds the lease (handoff.js); until then it answers nothing. */
let active = false
let initializing = false
async function initialize(guild) {
  if (guild.id !== guildId || initializing) return
  initializing = true
  try {
    ctx.guild = guild
    for (const cmd of commands) await guild.commands.create(cmd.toJSON())
    console.log(
      'Connected to ' +
        guild.name +
        '. Owner: run /setup in Discord. Support: ' +
        (ctx.ai ? 'OpenAI + FAQ' : 'local FAQ'),
    )
    if (state.ready) await syncAll(ctx)
  } finally {
    initializing = false
  }
}
let beginning = false
/** Takes the lease, then starts everything: commands, release posts, the invite and the ticket sweep. */
async function begin(guild) {
  if (active || beginning || guild.id !== guildId) return
  beginning = true
  try {
    if (!(await handoff.start(ctx, { guild, state, writeLocal: writeFile }))) return shutdown(0)
    active = true
    handoff.keep(ctx, () => shutdown(0), report)
    await initialize(guild).catch(report)
    // New Stellar releases go to the changelog channel by themselves (releases.js).
    require('./releases').watch(ctx, report)
    // A permanent invite for the launcher's "Join our Discord" button, handed to Stellar Social (link.js).
    const share = () => {
      if (state.ready && ctx.guild?.available)
        require('./link').shareInvite(ctx).catch(report)
    }
    share()
    setInterval(share, 10 * 60000).unref()
    setInterval(() => {
      if (state.ready && ctx.guild?.available)
        lock('sweep', () => sweep(ctx)).catch(report)
    }, 60000).unref()
  } finally {
    beginning = false
  }
}
client.once(Events.ClientReady, async () => {
  client.user.setActivity('Stellar Client • /ask', {
    type: ActivityType.Watching,
  })
  const guild = client.guilds.cache.get(guildId)
  if (!guild)
    console.log(
      'Invite the bot to your server:\nhttps://discord.com/oauth2/authorize?client_id=' +
        client.user.id +
        '&scope=bot%20applications.commands&permissions=' +
        inviteBits +
        '&guild_id=' +
        guildId +
        '&disable_guild_select=true',
    )
  else await begin(guild).catch(report)
})
client.on(Events.GuildCreate, (g) => begin(g).catch(report))
client.on(Events.InteractionCreate, async (i) => {
  if (!active || i.guildId !== guildId || !i.inCachedGuild() || !ctx.guild) return
  if (
    !i.isButton() &&
    !i.isChatInputCommand() &&
    !i.isStringSelectMenu() &&
    !i.isModalSubmit()
  )
    return
  try {
    if (i.isStringSelectMenu() && i.customId === 'ticket') return await modal(i)
    await i.deferReply({ flags: MessageFlags.Ephemeral })
    const result = await route(ctx, i)
    await i.editReply(typeof result === 'string' ? { content: result } : result)
  } catch (e) {
    report(e)
    const msg =
      i.user.id === i.guild.ownerId && e.constructor === Error
        ? e.message.slice(0, 400)
        : 'Unable to finish. Check bot permissions, role order and the console.'
    if (i.deferred) await i.editReply({ content: msg }).catch(() => {})
    else if (!i.replied)
      await i
        .reply({ flags: MessageFlags.Ephemeral, content: msg })
        .catch(() => {})
  }
})
client.on(Events.GuildMemberAdd, async (m) => {
  if (!active || !state.ready || m.guild.id !== guildId || m.user.bot) return
  try {
    await syncBoost(ctx, m)
    await get(ctx, 'welcome').send({
      embeds: [
        card(
          'Welcome to Stellar ✦',
          '<@' +
            m.id +
            '> • Start at <#' +
            state.channels.rules +
            '> to unlock chat.',
        ),
      ],
    })
  } catch (e) {
    report(e)
  }
})
client.on(Events.GuildMemberUpdate, (_, m) => {
  if (active && m.guild.id === guildId && state.ready) syncBoost(ctx, m).catch(report)
})
client.on(Events.MessageCreate, (m) => {
  if (active && m.guildId === guildId && state.ready)
    try {
      onMessage(ctx, m)
    } catch (e) {
      report(e)
    }
})
let stopping = false
/** Lets go of the lease (and sends the latest memory) so another PC can start right away, then exits. */
async function shutdown(code = 0) {
  if (stopping) return
  stopping = true
  active = false
  await Promise.race([
    handoff.release(ctx).catch(report),
    new Promise((r) => setTimeout(r, 8000)),
  ])
  client.destroy()
  process.exit(code)
}
for (const sig of ['SIGINT', 'SIGTERM', 'SIGHUP', 'SIGBREAK'])
  process.on(sig, () => shutdown(0))
async function connect() {
  try {
    await client.login(env.DISCORD_TOKEN)
  } catch (e) {
    report(e)
    client.destroy()
    process.exit(1)
  }
}
// Prevent a second Windows launcher from handling the same interactions.
if (process.platform === 'win32') {
  const guard = require('node:net').createServer(socket => socket.destroy())
  guard.on('error', e => {
    if (e.code === 'EADDRINUSE') console.log('Stellar is already running.')
    else report(e)
    process.exit(1)
  })
  guard.listen('\\\\.\\pipe\\stellar-discord-' + guildId, connect)
  guard.unref()
} else connect()
