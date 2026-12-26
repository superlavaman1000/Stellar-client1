const { alerts, topics, forms } = require('./layout')
const {
  ActionRowBuilder,
  ButtonBuilder,
  ButtonStyle: B,
  StringSelectMenuBuilder,
} = require('discord.js')
const color = 0x9775fa
const card = (title, description) => ({
  color,
  title,
  description,
  footer: { text: '✦  Stellar Client   •   Light Years Ahead.' },
})
const button = (id, label, style = B.Secondary) =>
  new ButtonBuilder().setCustomId(id).setLabel(label).setStyle(style)
const row = (...buttons) => new ActionRowBuilder().addComponents(...buttons)
const menu = () =>
  row(
    new StringSelectMenuBuilder()
      .setCustomId('ticket')
      .setPlaceholder('Select a support category')
      .addOptions(
        forms.map(([emoji, label, description], i) => ({
          emoji,
          label,
          description,
          value: String(i),
        })),
      ),
  )
const ticketBody = [
  '**Creating a Ticket**',
  'Choose a category below and complete the form. The Stellar team will reply in your private ticket.',
  '',
  '⚠️ **Ticket Rules**',
  '• Choose your reason within **3 hours** of opening.\n• Reply within **24 hours** of a staff response or your ticket will close.',
  '• Keep one ticket open at a time. Choose the right category and complete every required field.',
  '• Avoid repeated staff mentions. Spam or misuse may lead to a ticket restriction.',
  '• Never share passwords, sign-in codes or payment details.',
  '• Support, moderators and administrators can review and export ticket history, including closed tickets.',
  '',
  '📩 **Direct Message Notifications**',
  'To receive private ticket updates from Stellar Client:',
  '1. Find **Stellar Client** in your server list.',
  '2. Right-click the server icon.',
  '3. Open **Privacy Settings**.',
  '4. Enable **Direct Messages**.',
].join('\n')
const controls = (t) =>
  t.closed
    ? [
        row(
          button('reopen', 'Reopen', B.Success),
          button('export', 'Transcript'),
        ),
      ]
    : [
        row(
          button('claim', t.agent ? 'Release' : 'Claim', B.Primary),
          button('close', 'Close ticket', B.Danger),
        ),
      ]
const faq = [
  [
    /offline|microsoft|sign.in|account|login/i,
    'The project README describes offline mode. Check the latest release notes for Microsoft sign-in availability. Never send a password, code or session token to support.',
  ],
  [
    /download|install|update|link/i,
    'Use the official downloads channel for builds. If no build is listed, ask staff before installing anything. Avoid links sent in DMs.',
  ],
  [
    /hud|coords|coordinates|keystrokes|cps|armor|potion|f1/i,
    'Press F1 to toggle the HUD. Stellar has FPS, CPS, coordinates, keystrokes, effect timers and armor durability panels.',
  ],
  [
    /fps|lag|performance|sodium|lithium/i,
    'The Stellar profile includes Sodium and Lithium. Compare performance on a clean profile, then add extra mods back one at a time.',
  ],
  [
    /java|fabric|version|loader/i,
    'The project README targets Minecraft 26.3, Fabric Loader 0.20.1 or newer, Fabric API and Java 25. Match your mods to the exact game version.',
  ],
  [
    /crash|launch|startup|modpack|mods/i,
    'Try a fresh Stellar profile without extra mods. Check the Minecraft version and Java runtime. If it still fails, open a private ticket with the error and steps to reproduce. Remove personal information first.',
  ],
]
function answer(q) {
  return (
    faq.find(([r]) => r.test(q))?.[1] ||
    'I could not match that to the Stellar guide. Try asking about Java, Fabric, crashes, FPS or HUD settings, or open a ticket.'
  )
}
function panels(ctx) {
  const link = (k) => '<#' + ctx.state.channels[k] + '>'
  const entries = {
    welcome: [
      'Welcome to Stellar Client',
      'A Minecraft PvP client with a customizable HUD and its own launcher.\n\n**1**  Read ' +
        link('rules') +
        ' and accept to unlock chat.\n**2**  Pick alerts in ' +
        link('roles') +
        '.\n**3**  Visit ' +
        link('downloads') +
        ' or introduce yourself in ' +
        link('general') +
        '.\n\nBoost the server to unlock a private lounge, voice room and previews.',
    ],
    rules: [
      'Community rules',
      '**01**  Treat people with respect. No harassment, hate or threats.\n**02**  Keep posts appropriate for all ages. No spam or unsolicited ads.\n**03**  No malware, scams, account trading or stolen builds.\n**04**  Protect personal information. Never post login codes or tokens.\n**05**  Follow Discord’s rules and each Minecraft server’s rules. Report problems privately.\n\nPress below to unlock the community.',
      [row(button('accept', 'I agree • Unlock chat', B.Success))],
    ],
    roles: [
      'Choose your alerts',
      'Select an alert to turn it on or off. Staff, creator and tester roles are assigned separately. Booster access follows your active server boost.',
      [row(...alerts.map((r, i) => button('alert:' + i, r, B.Primary)))],
    ],
    downloads: [
      'Official downloads',
      ctx.url
        ? '**[Download Stellar Client](' +
          ctx.url +
          ')**\n\nGet **Stellar-Launcher-Setup.exe** (Windows) from that page and run it. Windows may say "Windows protected your PC" because the installer isn\'t code-signed yet: press **More info**, then **Run anyway**.\n\nThe launcher installs Stellar Client for any Minecraft version from 1.21 to 26.4 and updates itself. New versions are posted in ' +
          link('changelog') +
          '.\n\nUse only builds published by the team.'
        : 'The team has not published a download link in this panel yet. Be careful with files sent in DMs.',
    ],
    faq: [
      'Stellar essentials',
      faq.map(([, v]) => '• ' + v).join('\n\n') + '\n\nUse **/ask** for help.',
    ],
    'ask-stellar': [
      'Ask Stellar',
      'Type **/ask** for a private answer. ' +
        (ctx.ai
          ? 'Your question goes to OpenAI. '
          : 'The local FAQ is active. ') +
        'Never include passwords, tokens or personal details. Staff can help in ' +
        link('open-ticket') +
        '.',
    ],
    'open-ticket': ['Support Tickets', ticketBody, [menu()]],
    suggestions: [
      'Make a suggestion',
      'Use **/suggest** to share an idea with voting reactions. Describe the problem and how your idea would help players.',
    ],
    'booster-lounge': [
      'Thank you for boosting ✦',
      'You have access to this lounge, ' +
        link('sneak-peeks') +
        ' and a private voice channel while your boost is active.',
    ],
    'staff-notices': [
      'Staff guide',
      'Use **/publish** for news and **/tickets** for the queue. Support and moderators handle tickets. Assign staff roles manually in Server Settings. Keep ticket contents private.',
    ],
  }
  return Object.fromEntries(
    Object.entries(entries).map(([k, [title, body, components = []]]) => [
      k,
      {
        embeds: [
          k === 'open-ticket'
            ? { color: 0x6495ff, title, description: body }
            : card(title, body),
        ],
        components,
      },
    ]),
  )
}
module.exports = { card, button, row, controls, menu, panels, answer, faq }
