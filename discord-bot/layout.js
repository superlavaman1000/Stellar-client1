const {
  ChannelType: T,
  PermissionFlagsBits: P,
  PermissionsBitField,
} = require('discord.js')
const roles = {
  Moderator: 0xf26d83,
  Developer: 0x62d6fc,
  Support: 0x38d6ad,
  Booster: 0xea84d4,
  Creator: 0xffb95e,
  Tester: 0xad8bff,
  Member: 0x9485fb,
  'Update Alerts': 0x8d9fe8,
  'Event Alerts': 0x77ccb6,
  'Beta Alerts': 0xb698ec,
}
const alerts = Object.keys(roles).slice(-3)
const sections = [
  [
    'start',
    '✦  START HERE',
    'info',
    ['👋┃welcome', '📜┃rules', '🎭┃roles', '📢┃announcements'],
  ],
  [
    'client',
    '✦  STELLAR CLIENT',
    'news',
    ['📥┃downloads', '📋┃changelog', '📡┃status', '📚┃faq', '🧪┃beta-news'],
  ],
  [
    'community',
    '✦  COMMUNITY',
    'chat',
    [
      '📝┃general',
      '⛏️┃minecraft',
      '⚔️┃pvp',
      '📸┃media',
      '🎨┃hud-setups',
      '🔎┃looking-for-group',
      '💡┃suggestions',
      '🤖┃ask-stellar',
    ],
  ],
  ['events', '✦  EVENTS', 'news', ['📅┃events', '🎁┃giveaways']],
  ['help', '✦  SUPPORT', 'chat', ['💬┃community-help', '🎫┃open-ticket']],
  [
    'boost',
    '✦  BOOSTERS',
    'boost',
    ['💎┃booster-lounge', '🌌┃sneak-peeks', '🔊┃Booster VC'],
  ],
  [
    'voice',
    '✦  VOICE',
    'chat',
    ['🔊┃Lobby', '🔊┃Duos', '🔊┃Squads', '🔊┃Chill'],
  ],
  [
    'team',
    '✦  STAFF',
    'team',
    [
      '🛡️┃staff-chat',
      '📌┃staff-notices',
      '📂┃ticket-logs',
      '🔧┃mod-logs',
      '🧩┃dev-chat',
      '🔊┃Staff VC',
    ],
  ],
  ['open', '✦  ACTIVE TICKETS', 'tickets', []],
  ['closed', '✦  CLOSED TICKETS', 'tickets', []],
]
const channels = sections.flatMap(([section, , access, names]) =>
  names.map((name) => {
    const id = name.split('┃')[1]
    return {
      id,
      name,
      section,
      access:
        id === 'open-ticket'
          ? 'info'
          : id === 'sneak-peeks'
            ? 'preview'
            : access,
      type: name.startsWith('🔊') ? T.GuildVoice : T.GuildText,
    }
  }),
)
const perms = [
  'ViewChannel',
  'SendMessages',
  'ReadMessageHistory',
  'EmbedLinks',
  'AttachFiles',
  'ManageChannels',
  'ManageRoles',
  'ManageMessages',
  'Connect',
  'Speak',
  'AddReactions',
  'CreatePublicThreads',
  'CreatePrivateThreads',
  'SendMessagesInThreads',
  'UseApplicationCommands',
]
const required = perms.map((k) => P[k])
const inviteBits = new PermissionsBitField(required).bitfield.toString()
const view = ['ViewChannel', 'ReadMessageHistory']
const write = ['SendMessages', 'AttachFiles', 'EmbedLinks']
const quiet = [
  'SendMessages',
  'CreatePublicThreads',
  'CreatePrivateThreads',
  'SendMessagesInThreads',
  'AddReactions',
]
const access = (id, allow = [], deny = []) => ({ id, allow, deny })
function acl(ctx, mode, ticket = null) {
  const { guild: g, state: s } = ctx
  const team = ['Moderator', 'Support', 'Developer'].map((k) => s.roles[k])
  const bot = access(g.members.me.id, [
    ...view,
    ...write,
    'ManageChannels',
    'ManageMessages',
    'AddReactions',
  ])
  const rows = [bot]
  const staff = mode === 'team' ? team : team.slice(0, 2)
  if (mode === 'tickets') {
    rows.push(access(g.id, [], ['ViewChannel', ...quiet]))
    for (const id of staff)
      rows.push(access(id, ticket?.closed ? view : [...view, ...write]))
    if (ticket && !ticket.closed)
      rows.push(access(ticket.user, [...view, ...write]))
    return rows
  }
  const pub = mode === 'info' || mode === 'news'
  rows.push(access(g.id, pub ? view : [], pub ? quiet : ['ViewChannel']))
  if (mode === 'chat')
    rows.push(
      access(s.roles.Member, [
        ...view,
        ...write,
        'Speak',
        'Connect',
        'UseApplicationCommands',
        'AddReactions',
      ]),
    )
  if (['boost', 'preview'].includes(mode))
    rows.push(
      access(
        s.roles.Booster,
        mode === 'boost' ? [...view, ...write, 'Speak', 'Connect'] : view,
        mode === 'preview' ? quiet : [],
      ),
    )
  for (const id of team)
    rows.push(
      access(id, [
        ...view,
        ...write,
        'Speak',
        'Connect',
        'AddReactions',
        ...(id === s.roles.Moderator ? ['ManageMessages'] : []),
      ]),
    )
  return rows
}
function canSupport(ctx, member) {
  return (
    member.id === ctx.guild.ownerId ||
    ['Support', 'Moderator'].some((r) =>
      member.roles.cache.has(ctx.state.roles[r]),
    )
  )
}
function canPublish(ctx, member) {
  return (
    member.id === ctx.guild.ownerId ||
    ['Developer', 'Moderator'].some((r) =>
      member.roles.cache.has(ctx.state.roles[r]),
    )
  )
}
const forms = [
  [
    '🛠️',
    'General Support',
    'Launcher, mods, performance or general questions.',
    [
      'Your IGN?',
      'Video showing the problem (optional)',
      'What issue are you facing?',
    ],
  ],
  [
    '⛔',
    'Punishment Appeals',
    'Request a review of a moderation decision.',
    [
      'Your Discord or Minecraft username',
      'What happened and when?',
      'Why should we reconsider?',
    ],
  ],
  [
    '⚠️',
    'Player Report',
    'Report a rule violation privately.',
    [
      'Your IGN?',
      'Player name or Discord ID',
      'Video or evidence link (optional)',
      'What happened? Add evidence after opening.',
    ],
  ],
  [
    '💳',
    'Payment Support',
    'Get help with a purchase or payment issue.',
    [
      'Your IGN?',
      'Product and purchase date',
      'Issue • no card or banking details',
    ],
  ],
]
const topics = forms.map((f) => f[1])
const ticketName = (n) => '🎫┃ticket-' + String(n).padStart(4, '0')
module.exports = {
  forms,
  sections,
  channels,
  roles,
  alerts,
  acl,
  canSupport,
  canPublish,
  required,
  inviteBits,
  topics,
  ticketName,
}
