// New Stellar Client releases on GitHub are posted to the changelog channel by themselves, with the
// "What's new" notes of the release and an Update Alerts ping. Checked every few minutes; a release is posted
// once (its tag is remembered in state.releases). The first check after this was added posts the releases of
// the last week too, so the channel starts with the recent updates; older ones are only remembered.
const {
  ActionRowBuilder,
  ButtonBuilder,
  ButtonStyle,
  PermissionFlagsBits: P,
} = require('discord.js')
const { get } = require('./server')
const { card } = require('./guide')

const REPO = 'superlavaman1000/Stellar-client1'
const EVERY_MS = 5 * 60 * 1000
const BACKFILL_MS = 7 * 24 * 60 * 60 * 1000
const KEEP = 100

/** The "What's new" part of a release's text, ready for an embed: no install steps, footer or compare link. */
function notes(body) {
  let text = String(body || '').replace(/\r\n/g, '\n')
  const start = text.search(/^##\s+What'?s new/im)
  if (start >= 0) text = text.slice(start).replace(/^##[^\n]*\n+/, '')
  text = text
    .split('\n')
    .filter((line) => !/^_Not an official/i.test(line) && !/^\*\*Full Changelog\*\*/i.test(line))
    .join('\n')
    .replace(/^#{1,6}\s+(.+)$/gm, '**$1**')
    .replace(/\n{3,}/g, '\n\n')
    .trim()
  if (text.length > 3800) text = text.slice(0, 3800).replace(/\s+\S*$/, '') + ' …'
  return text || 'A new version of Stellar Client is out.'
}

async function fetchReleases() {
  const res = await fetch(`https://api.github.com/repos/${REPO}/releases?per_page=15`, {
    headers: { Accept: 'application/vnd.github+json', 'User-Agent': 'stellar-community-bot' },
    signal: AbortSignal.timeout(20000),
  })
  if (!res.ok) throw Object.assign(Error('GitHub releases'), { status: res.status })
  return (await res.json()).filter((r) => !r.draft && !r.prerelease)
}

/** What to post: releases not posted yet, oldest first. First run: only the last week's; the rest are remembered. */
function plan(list, posted, now = Date.now()) {
  const first = !Array.isArray(posted)
  const seen = new Set(first ? [] : posted)
  const fresh = list.filter((r) => !seen.has(r.tag_name)).reverse()
  const send = []
  const skip = []
  for (const r of fresh) {
    if (first && now - Date.parse(r.published_at) > BACKFILL_MS) skip.push(r)
    else send.push(r)
  }
  return { send, skip }
}

let running = false
async function check(ctx) {
  const { state: s } = ctx
  const channel = get(ctx, 'changelog')
  if (!s.ready || !channel || running) return
  running = true
  try {
    const { send, skip } = plan(await fetchReleases(), s.releases)
    if (!Array.isArray(s.releases)) s.releases = []
    for (const r of skip) s.releases.push(r.tag_name)
    if (skip.length) ctx.save()
    const me = ctx.guild.members.me
    const role = s.roles['Update Alerts']
    for (const [n, r] of send.entries()) {
      // One ping per batch, on the newest release.
      const ping = n === send.length - 1 && role && channel.permissionsFor(me).has(P.MentionEveryone) ? role : null
      const version = String(r.tag_name).replace(/^v/, '')
      await channel.send({
        content: ping ? '<@&' + ping + '>' : undefined,
        allowedMentions: { parse: [], roles: ping ? [ping] : [] },
        embeds: [{ ...card('✦ Stellar Client ' + version, notes(r.body)), url: r.html_url, timestamp: r.published_at }],
        components: [
          new ActionRowBuilder().addComponents(
            new ButtonBuilder().setStyle(ButtonStyle.Link).setLabel('Download / release notes').setURL(r.html_url),
          ),
        ],
      })
      s.releases.push(r.tag_name)
      if (s.releases.length > KEEP) s.releases.splice(0, s.releases.length - KEEP)
      ctx.save()
      console.log('Posted Stellar Client ' + version + ' to the changelog.')
    }
  } finally {
    running = false
  }
}

/** The downloads panel again (its link and text), without running /setup. */
async function refreshDownloads(ctx) {
  const { state: s } = ctx
  const channel = get(ctx, 'downloads')
  if (!s.ready || !channel || !s.posts?.downloads) return
  const msg = await channel.messages.fetch(s.posts.downloads).catch(() => null)
  if (msg) await msg.edit(require('./guide').panels(ctx).downloads)
}

/** Once: Stellar Client is out, with the download link, in the announcements channel. */
async function announceLaunch(ctx) {
  const { state: s } = ctx
  const channel = get(ctx, 'announcements')
  if (!s.ready || !channel || s.launchAnnounced || !ctx.url) return
  const role = s.roles['Update Alerts']
  const ping = role && channel.permissionsFor(ctx.guild.members.me).has(P.MentionEveryone) ? role : null
  await channel.send({
    content: ping ? '<@&' + ping + '>' : undefined,
    allowedMentions: { parse: [], roles: ping ? [ping] : [] },
    embeds: [
      card(
        '✦ Stellar Client is out',
        'Download the **Stellar Launcher** and play Stellar Client on any Minecraft version from **1.21 to 26.4**: HUD and PvP features, cosmetics, Stellar Orbit practice and more.\n\n' +
          '**1.** Open the download page below and get **Stellar-Launcher-Setup.exe** (Windows).\n' +
          '**2.** Run it. If Windows says "Windows protected your PC", press **More info**, then **Run anyway** (the installer isn\'t code-signed yet).\n' +
          '**3.** Sign in and press **Launch**.\n\n' +
          'The launcher updates itself. New versions are posted in <#' + s.channels.changelog + '>.',
      ),
    ],
    components: [
      new ActionRowBuilder().addComponents(
        new ButtonBuilder().setStyle(ButtonStyle.Link).setLabel('Download Stellar Client').setURL(ctx.url),
      ),
    ],
  })
  s.launchAnnounced = true
  ctx.save()
  console.log('Announced Stellar Client with the download link.')
}

/** Checks now and then every few minutes. report: the bot's error logger. */
function watch(ctx, report) {
  refreshDownloads(ctx).catch(report)
  announceLaunch(ctx).catch(report)
  const run = () => check(ctx).catch(report)
  run()
  setInterval(run, EVERY_MS).unref()
}

module.exports = { watch, check, notes, plan }
