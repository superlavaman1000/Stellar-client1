// Stellar Launcher UI: views, instance management and live game status.
const api = window.stellar;
const Fx = window.StellarFx;

const ICONS = {
  repair: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14.7 6.3a4 4 0 0 0-5.4 5.4L3 18l3 3 6.3-6.3a4 4 0 0 0 5.4-5.4l-2.5 2.5-2.4-.6-.6-2.4z"/></svg>',
  home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>',
  library: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="3" width="7" height="7" rx="2"/><rect x="14" y="3" width="7" height="7" rx="2"/><rect x="3" y="14" width="7" height="7" rx="2"/><rect x="14" y="14" width="7" height="7" rx="2"/></svg>',
  settings: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z"/></svg>',
  play: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M7 4.5v15a1 1 0 0 0 1.5.86l12.5-7.5a1 1 0 0 0 0-1.72L8.5 3.64A1 1 0 0 0 7 4.5z"/></svg>',
  swords: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14.5 17.5 3 6V3h3l11.5 11.5"/><path d="m13 19 6-6"/><path d="m16 16 4 4"/><path d="m19 21 2-2"/><path d="M9.5 6.5 13 3h3v3l-3.5 3.5"/><path d="m5 14 4 4"/><path d="m7 17-3 3"/><path d="m3 19 2 2"/></svg>',
  stop: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="5" y="5" width="14" height="14" rx="2.5"/></svg>',
  plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
  folder: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/></svg>',
  trash: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4h6v3"/></svg>',
  browse: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><path d="m20 20-3.5-3.5"/></svg>',
  download: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 4v11M7 10l5 5 5-5M5 20h14"/></svg>',
  check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>',
  x: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M6 6l12 12M18 6 6 18"/></svg>',
  friends: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="9" cy="8" r="3.5"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><path d="M16 4.5a3.5 3.5 0 0 1 0 7M18 14a6.5 6.5 0 0 1 3.5 6"/></svg>',
  back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6"/></svg>',
};

const state = {
  view: 'home',
  instanceId: null,
  instances: [],
  settings: null,
  running: new Set(),
  installing: new Set(),
  progress: {}, // id -> { stage, done, total }
  errors: {}, // id -> message
  logs: {}, // id -> [lines]
  auth: { configured: false, account: null },
  signingIn: false,
  signInError: null,
  mods: {}, // id -> [mods] for the open instance page
  updates: {}, // id -> [available updates] after "Check for updates"
  checking: new Set(), // instance ids checking or applying updates
  diagnoses: {}, // id -> Stellar Diagnostics result for the last crash
  social: { status: 'not_configured', friends: [], incoming: [], outgoing: [], party: null, partyInvites: [], dms: {}, partyChat: [] },
  socialSelected: null,
  update: { status: 'idle' }, // launcher auto-update
  version: '', // friend uuid with the message pane open
  accountMenu: false, // the top-right account dropdown is open
  defaultSkin: null, // Minecraft's Steve skin as a data URL, for offline players
  badges: null, // data/badges.json: ranks and special badges
  skinHeights: {}, // skin url -> 64, or 32 for old single-layer skins
  browse: { type: 'mod', query: '', target: null, results: null, total: 0, loading: false, busy: new Set(), done: new Set() },
};

const MAX_LOG_LINES = 2000;

// ---------- helpers ----------

function esc(value) {
  return String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
}

function cleanError(err) {
  return String(err?.message || err).replace(/^Error invoking remote method '[^']+': (Error: )?/, '');
}

const notices = []; // recent toasts, shown in the bell menu
let unread = 0;

function toast(message, kind = '', sound = null) {
  const el = document.createElement('div');
  el.className = `toast ${kind}`;
  const text = document.createElement('span');
  text.textContent = message;
  el.append(text);
  document.getElementById('toasts').append(el);
  Fx.play(sound || (kind === 'error' ? 'error' : 'notify'));
  setTimeout(() => {
    el.classList.add('leaving');
    setTimeout(() => el.remove(), 320);
  }, 5000);
  notices.unshift({ message, kind, at: Date.now() });
  notices.length = Math.min(notices.length, 30);
  unread++;
  renderBell();
}

function renderBell() {
  const dot = document.querySelector('.bell-dot');
  if (dot) dot.hidden = unread === 0;
  const menu = document.getElementById('bell-menu');
  if (!menu || menu.hidden) return;
  menu.innerHTML = `<div class="bell-head"><span>Notifications</span>${notices.length ? '<button class="btn btn-sm" data-action="bell-clear">Clear</button>' : ''}</div>${
    notices.length
      ? notices.map((n, i) => `<div class="bell-item ${n.kind}" style="animation-delay:${Math.min(i, 8) * 30}ms"><span>${esc(n.message)}</span><span class="when">${esc(timeAgo(n.at))}</span></div>`).join('')
      : '<div class="bell-empty">All quiet out here. ✦</div>'
  }`;
}

function toggleBell(force) {
  const menu = document.getElementById('bell-menu');
  const open = force ?? menu.hidden;
  menu.hidden = !open;
  document.getElementById('bell').setAttribute('aria-expanded', String(open));
  if (open) {
    unread = 0;
    renderBell();
  }
}

function tileStyle(name) {
  let hash = 0;
  for (const ch of name) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  const hue = 200 + (hash % 80); // between electric blue and cosmic purple
  return `background: linear-gradient(135deg, hsl(${hue} 85% 62%), hsl(${hue + 30} 80% 45%))`;
}

function initials(name) {
  const words = name.trim().split(/\s+/);
  return esc((words.length > 1 ? words[0][0] + words[1][0] : name.slice(0, 2)).toUpperCase());
}

function tileHtml(inst, large = false) {
  const cls = `tile${large ? ' tile-lg' : ''}`;
  if (inst.stellar) return `<img class="${cls} tile-logo" src="logo.png" alt="">`;
  const icon = inst.modpack?.icon;
  if (icon && /^https:\/\//.test(icon)) return `<img class="${cls}" src="${esc(icon)}" alt="">`;
  return `<div class="${cls}" style="${tileStyle(inst.name)}">${initials(inst.name)}</div>`;
}

function formatCount(n) {
  if (n >= 1e6) return `${(n / 1e6).toFixed(1)}M`;
  if (n >= 1e3) return `${(n / 1e3).toFixed(0)}K`;
  return String(n);
}

function loaderLabel(inst) {
  return `${inst.loader === 'fabric' ? 'Fabric' : 'Vanilla'} · ${inst.mcVersion}`;
}

function timeAgo(ts) {
  if (!ts) return 'Never played';
  const mins = Math.round((Date.now() - ts) / 60000);
  if (mins < 1) return 'Played just now';
  if (mins < 60) return `Played ${mins}m ago`;
  const hours = Math.round(mins / 60);
  if (hours < 24) return `Played ${hours}h ago`;
  return `Played ${Math.round(hours / 24)}d ago`;
}

function statusOf(id) {
  if (state.installing.has(id)) return 'installing';
  if (state.running.has(id)) return 'running';
  return 'idle';
}

async function reloadInstances() {
  state.instances = await api.instances.list();
}

// ---------- navigation ----------

const NAV = [
  ['home', 'Home'],
  ['library', 'Library'],
  ['browse', 'Browse'],
  ['friends', 'Friends'],
  ['settings', 'Settings'],
];

function go(view, instanceId = null) {
  const changed = state.view !== view || state.instanceId !== instanceId;
  state.view = view;
  state.instanceId = instanceId;
  render();
  if (changed) Fx.enterView(document.getElementById('view'));
  document.getElementById('view').scrollTop = 0;
  if (view === 'instance') loadMods(instanceId);
  if (view === 'browse' && !state.browse.results) runSearch();
}

function renderUpdate() {
  const u = state.update;
  const el = document.getElementById('update');
  if (u.status === 'ready') {
    el.innerHTML = `<button class="update-pill ready" data-action="install-update">${ICONS.download}<span>Update ${esc(u.version)} ready<br><b>Restart to update</b></span></button>`;
  } else if (u.status === 'downloading') {
    el.innerHTML = `<div class="update-pill"><span>Downloading update ${esc(u.version || '')}</span><div class="bar"><div style="width:${u.percent || 0}%"></div></div></div>`;
  } else {
    el.innerHTML = '';
  }
}

function renderNav() {
  renderUpdate();
  const current = state.view === 'instance' ? 'library' : state.view;
  document.getElementById('nav').innerHTML = NAV.map(
    ([id, label]) =>
      `<button class="nav-item" data-nav="${id}" ${current === id ? 'aria-current="page"' : ''}>${ICONS[id]}<span>${label}</span>${id === 'friends' ? socialBadge() : ''}</button>`
  ).join('');
  renderAccountChip();
}

// ---------- account (top right) ----------

/** Who plays when you press Play: the active Microsoft account, or the offline name in developer mode. */
function player() {
  const a = state.auth.account;
  if (a) return { name: a.name, skin: a.skin, slim: a.slim, sub: 'Microsoft account' };
  return { name: state.settings?.username || 'Player', skin: null, slim: false, sub: state.auth.dev ? 'Offline · developer' : 'Offline mode' };
}

/** The skin texture to draw for someone: their own from Minecraft's skin server, else the default Steve. */
function skinUrl(who) {
  if (who.skin && /^https:\/\/textures\.minecraft\.net\//.test(who.skin)) return who.skin.replace(/[()'"\\]/g, '');
  return state.defaultSkin;
}

const CHEVRON = '<svg class="chev" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="m6 9 6 6 6-6"/></svg>';

function renderAccountChip() {
  const el = document.getElementById('account-chip');
  if (!el) return;
  const p = player();
  const accounts = state.auth.accounts || [];
  const active = state.auth.account;
  const rows = accounts
    .map((a) => {
      const on = active && a.id === active.id;
      return `<button class="menu-row" role="menuitem" ${on ? 'aria-current="true"' : `data-switch-account="${esc(a.id)}"`}>${avatar(a, 26)}<span class="grow">${esc(a.name)}</span>${on ? ICONS.check : ''}</button>`;
    })
    .join('');
  const offlineRow = active ? '' : `<div class="menu-row is-static">${avatar({ name: p.name }, 26)}<span class="grow">${esc(p.name)} <span class="faint">offline</span></span>${ICONS.check}</div>`;
  const menu = state.accountMenu
    ? `<div class="account-menu" role="menu">
        <div class="menu-head">Playing as</div>
        ${rankLine(p)}
        ${rows}${offlineRow}
        <div class="menu-sep"></div>
        ${state.auth.configured ? `<button class="menu-row" role="menuitem" data-action="add-account">${MS_LOGO}<span class="grow">Add Microsoft account</span></button>` : ''}
        ${accounts.length ? '<button class="menu-row" role="menuitem" data-action="account-menu"><span class="grow">Manage accounts</span></button>' : ''}
        ${active ? '' : '<button class="menu-row" role="menuitem" data-nav="settings"><span class="grow">Change offline name</span></button>'}
      </div>`
    : '';
  el.innerHTML = `
    <button class="account-chip" data-action="account-chip" aria-haspopup="menu" aria-expanded="${state.accountMenu}" aria-label="Account: ${esc(p.name)}">
      ${avatar({ name: p.name, skin: p.skin }, 26)}
      <span class="chip-text"><span class="account-name">${esc(p.name)}</span><span class="account-sub">${esc(p.sub)}</span></span>
      ${CHEVRON}
    </button>${menu}`;
}

/** "Developer · Founder, Developer" under Playing as, for players with a rank or badges. */
function rankLine(p) {
  const b = badgesOf({ id: state.auth.account?.id, name: p.name });
  if (b.rank === 'member' && !b.badges.length) return '';
  const extra = b.badges.length ? ` · ${b.badges.map((x) => esc(BADGE_NAMES[x])).join(', ')}` : '';
  return `<div class="menu-rank">${badgeIcons({ id: state.auth.account?.id, name: p.name })}<span style="color:${b.color}">${esc(b.rankLabel)}</span>${extra}</div>`;
}

function setAccountMenu(open) {
  if (state.accountMenu === open) return;
  state.accountMenu = open;
  renderAccountChip();
}

// ---------- badges ----------

// Same colours and order as the mod (Badges.java) and the icons in badges.png.
const RANKS = {
  owner: ['Owner', '#D12A2A'], co_owner: ['Co-Owner', '#FF5555'], administrator: ['Administrator', '#FF7B7B'],
  developer: ['Developer', '#55FFFF'], manager: ['Manager', '#FFAA00'], moderator: ['Moderator', '#5B8CFF'],
  helper: ['Helper', '#55FF55'], designer: ['Designer', '#FF77CC'], partner: ['Partner', '#FFD54A'],
  creator: ['Creator', '#E36BFF'], tester: ['Tester', '#FFFF55'], og: ['OG', '#55F2FF'],
  stellar_plus: ['Stellar+', '#B57BFF'], member: ['Member', '#A78BFA'],
};
const BADGE_ORDER = ['stellar', 'founder', 'developer', 'tester', 'creator', 'bug_hunter', 'contributor', 'champion', 'staff', 'og'];
const BADGE_NAMES = { founder: 'Founder', developer: 'Developer', tester: 'Tester', creator: 'Creator', bug_hunter: 'Bug Hunter',
  contributor: 'Contributor', champion: 'Tournament Champion', staff: 'Staff', og: 'OG' };

/** The player's rank and badges from data/badges.json (by UUID, then name); everyone on Stellar is at least a Member. */
function badgesOf(who) {
  const players = state.badges?.players || {};
  const keys = Object.keys(players);
  const norm = (s) => String(s || '').toLowerCase().replace(/-/g, '');
  const key = keys.find((k) => who.id && norm(k) === norm(who.id)) || keys.find((k) => k.toLowerCase() === String(who.name || '').toLowerCase());
  const entry = key ? players[key] : {};
  const rank = RANKS[entry.rank] ? entry.rank : 'member';
  const badges = (entry.badges || []).filter((b) => BADGE_NAMES[b]);
  return { rank, rankLabel: RANKS[rank][0], color: RANKS[rank][1], badges };
}

// The badge star as crisp pixels in the rank's colour (the icon in badges.png is white and tinted in game).
const STAR_PIXELS = ['...#...', '...#...', '..###..', '#######', '..###..', '...#...', '...#...'];
function starSvg(color) {
  let rects = '';
  STAR_PIXELS.forEach((row, y) => [...row].forEach((c, x) => { if (c === '#') rects += `<rect x="${x}" y="${y}" width="1" height="1"/>`; }));
  return `<svg class="badge-star" viewBox="0 0 7 7" shape-rendering="crispEdges" fill="${color}" aria-hidden="true">${rects}</svg>`;
}

/** Star plus special badge, to put before a name. */
function badgeIcons(who) {
  const b = badgesOf(who);
  const special = b.badges[0];
  const icon = special ? `<span class="badge-icon" style="--i:${BADGE_ORDER.indexOf(special)}" title="${esc(BADGE_NAMES[special])}"></span>` : '';
  return `<span class="badge-icons" title="${esc(b.rankLabel)}">${starSvg(b.color)}${icon}</span>`;
}

// ---------- home ----------

const NEWS = [
  { tag: 'Cosmetics', title: '21 new picture capes', text: 'Koi, Fuji, Abyss, Polar Sky, Holiday Kitten and more. Try them on in the Wardrobe in game.', art: 'news-capes.png' },
  { tag: 'Launcher', title: 'Resource packs and shaders', text: 'Browse finds packs and shaders that fit your instance. Iris installs itself.', icon: 'browse', action: 'news-shaders' },
  { tag: 'Client', title: 'Keybinds, rebuilt', text: 'Every key can be Hold or Toggle, mouse buttons work, and clashes are flagged.', icon: 'settings' },
  { tag: 'Practice', title: 'Combat Hub is built in', text: '31 kits, four arenas and a sparring bot. Press Practice to fight.', icon: 'swords', action: 'news-practice' },
];

/** Blocky hills for the home scene: a polygon stepping every 16 px, the same every time. */
function hills(seed, base, rough, color) {
  let h = seed;
  const rnd = () => ((h = (h * 9301 + 49297) % 233280) / 233280);
  let pts = '0,300';
  let y = base;
  for (let x = 0; x <= 640; x += 16) {
    y = Math.max(base - rough, Math.min(base + rough, y + Math.round((rnd() - 0.5) * 2) * 8));
    pts += ` ${x},${y} ${x + 16},${y}`;
  }
  return `<polygon points="${pts} 656,300" fill="${color}"/>`;
}

const SCENE = (() => {
  let h = 11;
  const rnd = () => ((h = (h * 9301 + 49297) % 233280) / 233280);
  let stars = '';
  for (let i = 0; i < 60; i++) {
    const s = rnd() < 0.15 ? 3 : 2;
    stars += `<rect x="${Math.round(rnd() * 640)}" y="${Math.round(rnd() * 170)}" width="${s}" height="${s}" fill="#fff" opacity="${(0.3 + rnd() * 0.6).toFixed(2)}"/>`;
  }
  return `<svg class="scene-art" viewBox="0 0 640 300" preserveAspectRatio="xMidYMax slice" shape-rendering="crispEdges" aria-hidden="true">
    <defs><linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0b0a22"/><stop offset="0.6" stop-color="#2a1660"/><stop offset="1" stop-color="#6d3bd8"/></linearGradient></defs>
    <rect width="640" height="300" fill="url(#sky)"/>
    ${stars}
    <g shape-rendering="geometricPrecision"><circle cx="520" cy="70" r="34" fill="#c4b5fd"/><circle cx="508" cy="60" r="34" fill="#2a1660" opacity="0.35"/><ellipse cx="520" cy="72" rx="58" ry="11" fill="none" stroke="#38bdf8" stroke-width="3" opacity="0.85" transform="rotate(-14 520 72)"/></g>
    ${hills(3, 190, 26, '#3a2585')}
    ${hills(7, 222, 18, '#24175c')}
    ${hills(5, 252, 8, '#160f3a')}
    <rect y="262" width="640" height="2" fill="#5b3fc4" opacity="0.7"/>
  </svg>`;
})();

function recentRow(inst) {
  const status = statusOf(inst.id);
  const action =
    status === 'running'
      ? `<button class="btn btn-sm btn-stop" data-kill="${esc(inst.id)}">${ICONS.stop} Stop</button>`
      : `<button class="btn btn-sm btn-primary" data-play="${esc(inst.id)}" ${status === 'installing' ? 'disabled' : ''}>${ICONS.play} ${status === 'installing' ? 'Installing…' : 'Play'}</button>`;
  return `
    <div class="recent-row panel" role="button" tabindex="0" data-open="${esc(inst.id)}">
      ${tileHtml(inst)}
      <div class="grow">
        <div class="card-name">${esc(inst.name)}</div>
        <div class="card-meta">${esc(loaderLabel(inst))} · ${esc(timeAgo(inst.lastPlayed))}</div>
      </div>
      ${action}
      <button class="icon-btn" data-open="${esc(inst.id)}" aria-label="Settings for ${esc(inst.name)}">${ICONS.settings}</button>
    </div>`;
}

function newsCard(n) {
  const art = n.art
    ? `<img class="news-art" src="${n.art}" alt="">`
    : `<div class="news-art news-icon">${ICONS[n.icon] || ''}</div>`;
  const attrs = n.action ? `role="button" tabindex="0" data-action="${n.action}"` : '';
  return `
    <div class="news-card panel ${n.action ? 'is-link' : ''}" ${attrs}>
      ${art}
      <div class="grow">
        <span class="news-tag">${esc(n.tag)}</span>
        <div class="news-title">${esc(n.title)}</div>
        <div class="news-text">${esc(n.text)}</div>
      </div>
    </div>`;
}

// ---------- sign-in gate ----------

const MS_LOGO =
  '<svg viewBox="0 0 21 21" aria-hidden="true"><rect x="1" y="1" width="9" height="9" fill="#f25022"/><rect x="11" y="1" width="9" height="9" fill="#7fba00"/><rect x="1" y="11" width="9" height="9" fill="#00a4ef"/><rect x="11" y="11" width="9" height="9" fill="#ffb900"/></svg>';

/** Developer mode only: the player chose to skip sign-in (remembered on this PC). */
function devOffline() {
  try {
    return localStorage.getItem('stellar.devOffline') === '1';
  } catch {
    return false;
  }
}

function setDevOffline(on) {
  try {
    if (on) localStorage.setItem('stellar.devOffline', '1');
    else localStorage.removeItem('stellar.devOffline');
  } catch {
    // storage unavailable: the choice lasts until the launcher closes
  }
  renderGate();
  render();
}

function renderGate() {
  const gate = document.getElementById('gate');
  const needed = state.auth.configured && !state.auth.account && !(state.auth.dev && devOffline());
  gate.hidden = !needed;
  document.querySelector('.shell').inert = needed;
  if (!needed) return;
  gate.innerHTML = `
    <div class="gate-card">
      <div class="gate-logo-3d"></div>
      <img src="wordmark.png" alt="Stellar" class="gate-wordmark">
      <div class="tagline">Light Years Ahead.</div>
      <p class="muted">Sign in with the Microsoft account you play Minecraft on.<br>You'll need one that owns Minecraft: Java Edition.</p>
      <button class="btn btn-ms btn-lg" data-action="sign-in" ${state.signingIn ? 'disabled' : ''}>
        ${MS_LOGO}<span>${state.signingIn ? 'Waiting for Microsoft…' : 'Sign in with Microsoft'}</span>
      </button>
      ${state.signInError ? `<div class="error-box">${esc(state.signInError)}</div>` : ''}
      ${state.auth.dev ? `<button class="btn btn-quiet" data-action="dev-offline">Continue offline (developer mode)</button>
      <div class="gate-hint">Only shows when the launcher runs from source. Installed launchers always need Microsoft.</div>` : ''}
    </div>`;
  gate.querySelector('.gate-logo-3d').append(heroLogo());
}

let sceneLogoEl = null;
function sceneLogo() {
  if (!sceneLogoEl) sceneLogoEl = Fx.voxelLogo(12, { ring: false });
  return sceneLogoEl;
}

// One shared 3D logo element, moved between screens so its animation never restarts on re-render.
let heroLogoEl = null;
function heroLogo() {
  if (!heroLogoEl) heroLogoEl = Fx.voxelLogo(34);
  return heroLogoEl;
}

async function signIn() {
  state.signingIn = true;
  state.signInError = null;
  renderGate();
  try {
    await api.auth.login();
    await refreshAuth();
  } catch (err) {
    const msg = cleanError(err);
    state.signInError = msg === 'Sign-in was cancelled' ? null : msg;
  } finally {
    state.signingIn = false;
  }
  render();
}

/** The player's face from their skin (with the hat layer), or their initial while it loads or without one. */
function avatar(account, size = 32) {
  const initial = esc((account.name || '?')[0].toUpperCase());
  const url = skinUrl(account);
  if (!url) {
    return `<div class="avatar" style="width:${size}px;height:${size}px">${initial}</div>`;
  }
  const k = size / 8; // one skin pixel
  return `<div class="avatar avatar-skin" aria-hidden="true" style="width:${size}px;height:${size}px;background-image:url('${url}'),url('${url}');background-size:${64 * k}px auto;background-position:-${40 * k}px -${8 * k}px,-${8 * k}px -${8 * k}px"></div>`;
}

function openAccountMenu() {
  const accounts = state.auth.accounts || [];
  const active = state.auth.account;
  openModal(`
    <h2>Accounts</h2>
    <p class="muted" style="margin:-6px 0 14px">Switch between your Minecraft accounts. The active one is used when you press Play.</p>
    <div class="account-list">
      ${accounts
        .map(
          (a) => `
        <div class="account-row ${active && a.id === active.id ? 'is-active' : ''}">
          ${avatar(a, 36)}
          <div class="grow"><div class="account-name">${esc(a.name)}</div>
            <div class="account-sub">${active && a.id === active.id ? 'Active' : 'Signed in'}</div></div>
          ${active && a.id === active.id ? '' : `<button class="btn btn-sm" data-switch-account="${esc(a.id)}">Switch</button>`}
          <button class="btn btn-sm btn-ghost" data-remove-account="${esc(a.id)}" aria-label="Sign out ${esc(a.name)}">Sign out</button>
        </div>`
        )
        .join('')}
    </div>
    ${state.signInError ? `<div class="error-box">${esc(state.signInError)}</div>` : ''}
    <div class="modal-actions">
      <button class="btn" data-action="close-modal">Close</button>
      <button class="btn btn-ms" data-action="add-account" ${state.signingIn ? 'disabled' : ''}>${MS_LOGO}<span>${state.signingIn ? 'Waiting for Microsoft…' : 'Add account'}</span></button>
    </div>`);
}

async function refreshAuth() {
  state.auth = await api.auth.status();
  checkSkinHeight();
}

async function addAccount() {
  state.signingIn = true;
  state.signInError = null;
  openAccountMenu();
  try {
    await api.auth.login();
  } catch (err) {
    const msg = cleanError(err);
    state.signInError = msg === 'Sign-in was cancelled' ? null : msg;
  } finally {
    state.signingIn = false;
  }
  await refreshAuth();
  render();
  openAccountMenu();
}

async function switchAccount(id) {
  state.auth = await api.auth.switch(id);
  render();
  openAccountMenu();
}

async function removeAccount(id) {
  await api.auth.logout(id);
  await refreshAuth();
  render();
  if (state.auth.account) openAccountMenu();
  else closeModal();
}

async function signOut() {
  await api.auth.logout();
  await refreshAuth();
  closeModal();
  render();
}

// ---------- views ----------

function instanceCard(inst) {
  const status = statusOf(inst.id);
  const badge =
    status === 'running'
      ? '<span class="badge running">Running</span>'
      : status === 'installing'
        ? '<span class="badge installing">Installing</span>'
        : `<span class="faint">${esc(timeAgo(inst.lastPlayed))}</span>`;
  const fab =
    status === 'running'
      ? `<button class="play-fab stop" data-kill="${esc(inst.id)}" aria-label="Stop ${esc(inst.name)}">${ICONS.stop}</button>`
      : `<button class="play-fab" data-play="${esc(inst.id)}" aria-label="Play ${esc(inst.name)}" ${status === 'installing' ? 'disabled' : ''}>${ICONS.play}</button>`;
  return `
    <div class="card panel" role="button" tabindex="0" data-open="${esc(inst.id)}">
      <div class="row">
        ${tileHtml(inst)}
        <div style="min-width:0">
          <div class="card-name">${esc(inst.name)}</div>
          <div class="card-meta">${esc(loaderLabel(inst))}</div>
        </div>
      </div>
      <div class="card-foot">${badge}${fab}</div>
    </div>`;
}

function viewHome() {
  const recent = state.instances.slice().sort((x, y) => (y.lastPlayed || 0) - (x.lastPlayed || 0)).slice(0, 5);
  const stellarInst = state.instances.find((i) => i.stellar);
  const status = stellarInst ? statusOf(stellarInst.id) : 'idle';
  const p = stellarInst && state.progress[stellarInst.id];
  let button;
  if (status === 'running') {
    button = `<button class="btn-play stop" data-kill="${esc(stellarInst.id)}">${ICONS.stop} STOP</button>`;
  } else if (status === 'installing') {
    const pct = p && p.total ? Math.round((p.done / p.total) * 100) : 0;
    button = `<button class="btn-play" disabled><span class="spinner"></span>${esc((p?.stage || 'Preparing').toUpperCase())}<span class="play-fill" style="width:${pct}%"></span></button>`;
  } else {
    button = `<button class="btn-play" data-action="play-stellar">${ICONS.play} PLAY</button>`;
  }
  const error = stellarInst && state.errors[stellarInst.id];
  const who = player();
  const url = skinUrl(who);
  const texH = state.skinHeights[url] || 64;
  const key = `${url ? url.slice(-48) : ''}|${who.slim}|${texH}`;
  return `
    <section class="home-hero panel">
      <div class="home-scene" title="Drag to spin">
        ${SCENE}
        <div class="scene-logo"></div>
        <div class="home-player">
          <div class="nametag">${badgeIcons({ id: state.auth.account?.id, name: who.name })}${esc(who.name)}</div>
          ${url ? `<div id="skin-slot" data-key="${esc(key)}">${SkinModel.html(url, { slim: who.slim, texH })}</div>` : '<img src="logo.png" alt="" class="home-logo">'}
          <div class="home-shadow"></div>
        </div>
      </div>
      <div class="home-side">
        <h1 class="sr-only">Stellar Client</h1>
        <img src="wordmark.png" alt="" class="home-wordmark">
        <div class="tagline">Light Years Ahead.</div>
        <div class="home-buttons">
          ${button}
          ${stellarInst && status === 'idle' ? `<button class="btn btn-lg" data-practice="${esc(stellarInst.id)}" title="Fight a practice bot in the Combat Hub">${ICONS.swords} Practice</button>` : ''}
        </div>
        <div class="faint home-meta">Minecraft 26.3 · Fabric · Sodium &amp; Lithium${stellarInst ? ` · <button class="link" data-open="${esc(stellarInst.id)}">Details</button>` : ''}</div>
        ${error ? `<div class="error-box">${esc(error)}</div>` : ''}
      </div>
    </section>
    <div class="home-cols">
      <section>
        <div class="section-head"><h2>Jump back in</h2>${state.instances.length > 5 ? '<button class="link" data-nav="library">See all</button>' : ''}</div>
        ${
          recent.length
            ? `<div class="recent-list">${recent.map(recentRow).join('')}</div>`
            : `<div class="panel empty"><div class="muted">No instances yet. Create one to start playing.</div>
               <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button></div>`
        }
      </section>
      <section>
        <div class="section-head"><h2>What's new</h2></div>
        <div class="news-list">${NEWS.map(newsCard).join('')}</div>
      </section>
    </div>`;
}

function viewLibrary() {
  return `
    <div class="page-head">
      <h1>Library</h1>
      <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button>
    </div>
    ${
      state.instances.length
        ? `<div class="grid">${state.instances.map(instanceCard).join('')}</div>`
        : `<div class="panel empty"><div class="muted">Your library is empty.</div>
           <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button></div>`
    }`;
}

function progressHtml(id) {
  const p = state.progress[id];
  if (!state.installing.has(id) || !p) return '';
  const pct = p.total ? Math.round((p.done / p.total) * 100) : 0;
  return `
    <div class="progress panel" id="progress">
      <div class="progress-row"><span>${esc(p.stage)}</span><span class="muted">${p.total > 1 ? `${p.done} / ${p.total}` : ''}</span></div>
      <div class="bar"><div style="width:${pct}%"></div></div>
    </div>`;
}

function logLineHtml(line) {
  let cls = '';
  if (line.startsWith('[Stellar]')) cls = 'sys';
  else if (/\b(ERROR|FATAL)\b|Exception/.test(line)) cls = 'err';
  else if (/\bWARN\b/.test(line)) cls = 'warn';
  return `<div class="${cls}">${esc(line)}</div>`;
}

function viewInstance() {
  const inst = state.instances.find((i) => i.id === state.instanceId);
  if (!inst) return viewLibrary();
  const status = statusOf(inst.id);
  const mainButton =
    status === 'running'
      ? `<button class="btn btn-lg btn-stop" data-kill="${esc(inst.id)}">${ICONS.stop} Stop</button>`
      : `<button class="btn btn-primary btn-lg" data-play="${esc(inst.id)}" ${status === 'installing' ? 'disabled' : ''}>${ICONS.play} ${status === 'installing' ? 'Installing…' : 'Play'}</button>`;
  const logs = state.logs[inst.id] || [];
  return `
    <button class="back" data-nav="library">${ICONS.back} Library</button>
    <section class="instance-head panel">
      ${tileHtml(inst, true)}
      <div class="grow">
        <h1>${esc(inst.name)}</h1>
        <div class="muted">${esc(loaderLabel(inst))}${inst.loaderVersion ? ` · Loader ${esc(inst.loaderVersion)}` : ''} · ${esc(timeAgo(inst.lastPlayed))}</div>
      </div>
      <div class="actions">
        ${mainButton}
        ${inst.stellar && status !== 'running' ? `<button class="btn btn-lg" data-practice="${esc(inst.id)}" title="Open Stellar Practice: fight a bot in your own arena world" ${status === 'installing' ? 'disabled' : ''}>${ICONS.swords} Practice</button>` : ''}
        <button class="btn btn-lg btn-icon" data-folder="${esc(inst.id)}" aria-label="Open folder" title="Open folder">${ICONS.folder}</button>
        ${status === 'idle' ? `<button class="btn btn-lg btn-icon" data-repair="${esc(inst.id)}" aria-label="Repair installation" title="Repair: check every game file and download damaged ones again">${ICONS.repair}</button>` : ''}
        <button class="btn btn-lg btn-icon btn-danger" data-delete="${esc(inst.id)}" aria-label="Delete instance" title="Delete instance">${ICONS.trash}</button>
      </div>
    </section>
    ${progressHtml(inst.id)}
    ${state.errors[inst.id] ? `<div class="error-box row"><div class="grow">${esc(state.errors[inst.id])}</div>${state.diagnoses[inst.id] ? `<button class="btn btn-sm" data-action="diagnose">Stellar Diagnostics</button>` : ''}</div>` : ''}
    ${inst.loader === 'fabric' ? modsSectionHtml(inst) : ''}
    <div class="section-head"><h2>Game output</h2></div>
    <div class="console panel" id="console">${
      logs.length ? logs.map(logLineHtml).join('') : '<div class="sys">Game output will appear here when you press Play.</div>'
    }</div>`;
}

function modsSectionHtml(inst) {
  const mods = state.mods[inst.id];
  let body;
  if (!mods) body = '<div class="skel-row"><span class="skel-icon shimmer"></span><span class="skel-lines"><span class="shimmer" style="width:40%"></span><span class="shimmer" style="width:70%"></span></span></div>'.repeat(3);
  else if (!mods.length) body = '<div class="muted pad">No mods yet.</div>';
  else
    body = mods
      .map((m) => {
        const isStellar = inst.stellar && m.filename === 'stellar-client.jar';
        let icon = '<div class="mod-icon mod-icon-blank"></div>';
        if (isStellar) icon = '<img class="mod-icon tile-logo" src="logo.png" alt="">';
        else if (m.icon && /^https:\/\//.test(m.icon)) icon = `<img class="mod-icon" src="${esc(m.icon)}" alt="">`;
        const update = (state.updates[inst.id] || []).find((u) => u.filename === m.filename);
        return `
        <div class="mod-row ${m.enabled === false ? 'is-off' : ''}">
          ${icon}
          <div class="grow">
            <div class="mod-title">${isStellar ? 'Stellar Client' : esc(m.title)}</div>
            <div class="faint">${isStellar ? 'HUD and PvP features · kept up to date by the launcher' : esc(m.versionNumber || m.filename)}${m.enabled === false ? ' · off' : ''}</div>
          </div>
          ${update ? `<button class="btn btn-sm btn-update" data-update-mod="${esc(m.filename)}" title="${esc(update.from)} → ${esc(update.to)}">Update to ${esc(update.to)}</button>` : ''}
          ${isStellar ? '' : `<button class="switch ${m.enabled === false ? '' : 'on'}" role="switch" aria-checked="${m.enabled !== false}" aria-label="${esc(m.title)} on or off" data-toggle-mod="${esc(m.filename)}"></button>`}
          ${
            m.projectId && !(inst.stellar && m.filename === 'stellar-client.jar')
              ? `<button class="btn btn-icon btn-ghost" data-remove-mod="${esc(m.projectId)}" aria-label="Remove ${esc(m.title)}" title="Remove">${ICONS.x}</button>`
              : ''
          }
        </div>`;
      })
      .join('');
  return `
    <div class="section-head">
      <h2>Mods ${mods ? `<span class="faint">${mods.length}</span>` : ''}</h2>
      <div class="row">
        ${(state.updates[inst.id] || []).length ? `<button class="btn btn-update" data-action="update-all" ${state.checking.has(inst.id) ? 'disabled' : ''}>Update all (${state.updates[inst.id].length})</button>` : ''}
        <button class="btn" data-action="check-updates" ${state.checking.has(inst.id) ? 'disabled' : ''}>${state.checking.has(inst.id) ? 'Checking…' : 'Check for updates'}</button>
        <button class="btn" data-action="add-mods">${ICONS.plus} Add mods</button>
      </div>
    </div>
    <div class="panel mod-list">${body}</div>`;
}

function viewBrowse() {
  const b = state.browse;
  const fabricInstances = state.instances.filter((i) => i.loader === 'fabric');
  // Mods and shaders need Fabric; resource packs work in any instance.
  const targets = b.type === 'resourcepack' ? state.instances : fabricInstances;
  const needsTarget = ['mod', 'resourcepack', 'shader'].includes(b.type);
  if (needsTarget && (!b.target || !targets.some((i) => i.id === b.target))) {
    b.target = targets[0]?.id || null;
  }
  const target = state.instances.find((i) => i.id === b.target);

  let results;
  if (b.loading && !b.results) results = '<div class="panel empty muted">Searching Modrinth…</div>';
  else if (b.error) results = `<div class="error-box">${esc(b.error)}</div>`;
  else if (needsTarget && !target)
    results = `<div class="panel empty"><div class="muted">${b.type === 'resourcepack' ? 'Resource packs need an instance' : b.type === 'shader' ? 'Shaders need a Fabric instance' : 'Mods need a Fabric instance'}. Create one first.</div>
      <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button></div>`;
  else if (b.results && !b.results.length) results = '<div class="panel empty muted">Nothing found. Try another search.</div>';
  else
    results = (b.results || [])
      .map((h) => {
        const installedHere = (b.type === 'mod' && target?.mods && target.mods[h.id]) || (needsTarget && b.type !== 'mod' && target?.packs && target.packs[h.id]);
        const busy = b.busy.has(h.id);
        const done = b.done.has(`${b.target}:${h.id}`) || installedHere;
        const label = b.type === 'modpack' ? 'Create instance' : 'Install';
        const action = done
          ? `<button class="btn" disabled>${ICONS.check} Installed</button>`
          : `<button class="btn btn-primary" data-install="${esc(h.id)}" ${busy ? 'disabled' : ''}>${busy ? 'Installing…' : `${ICONS.download} ${label}`}</button>`;
        return `
          <div class="result panel">
            ${h.icon && /^https:\/\//.test(h.icon) ? `<img class="result-icon" src="${esc(h.icon)}" alt="">` : '<div class="result-icon mod-icon-blank"></div>'}
            <div class="grow">
              <div class="result-title">${esc(h.title)} <span class="faint">by ${esc(h.author)}</span></div>
              <div class="result-desc">${esc(h.description)}</div>
              <div class="faint">${ICONS.download.replace('<svg', '<svg class="inline-icon"')} ${formatCount(h.downloads)} downloads</div>
            </div>
            ${action}
          </div>`;
      })
      .join('');

  const tabs = `
      <div class="seg" id="browse-type">
        <button type="button" data-type="stellar" aria-pressed="${b.type === 'stellar'}"><img src="logo.png" alt="" class="seg-logo">Stellar Mods</button>
        <button type="button" data-type="mod" aria-pressed="${b.type === 'mod'}">Mods</button>
        <button type="button" data-type="modpack" aria-pressed="${b.type === 'modpack'}">Modpacks</button>
        <button type="button" data-type="resourcepack" aria-pressed="${b.type === 'resourcepack'}">Resource packs</button>
        <button type="button" data-type="shader" aria-pressed="${b.type === 'shader'}">Shaders</button>
      </div>`;

  if (b.type === 'stellar') {
    return `
      <div class="page-head"><h1>Browse</h1></div>
      <div class="browse-bar">${tabs}</div>
      <section class="stellar-hub panel">
        <img src="logo.png" alt="" class="stellar-hub-logo">
        <div class="grow">
          <h2>Stellar Mods</h2>
          <p class="muted">Mods made by the Stellar community, built for Stellar Client. Creators will be able to upload their own mods here, and players install them with one click.</p>
        </div>
      </section>
      <div class="panel empty">
        <div class="muted">No Stellar Mods yet. Uploads open soon.</div>
        <button class="btn" disabled title="Coming soon">${ICONS.plus} Upload a mod</button>
      </div>`;
  }

  return `
    <div class="page-head"><h1>Browse</h1></div>
    <div class="browse-bar">
      ${tabs}
      <input type="text" id="browse-query" placeholder="Search Modrinth…" value="${esc(b.query)}" spellcheck="false">
      ${
        needsTarget && targets.length
          ? `<select id="browse-target" aria-label="Install into">${targets
              .map((i) => `<option value="${esc(i.id)}" ${i.id === b.target ? 'selected' : ''}>Into: ${esc(i.name)} (${esc(i.mcVersion)})</option>`)
              .join('')}</select>`
          : ''
      }
    </div>
    <div class="results">${results}</div>
    ${b.type === 'shader' ? '<div class="faint" style="margin-top:12px">Shaders run on Iris. Stellar installs it for you with the first shader pack.</div>' : ''}
    <div class="faint" style="margin-top:16px">Mods, modpacks, resource packs and shaders are provided by Modrinth.</div>`;
}

const BACKGROUNDS = [
  ['nebula', 'Nebula Drift', '<div class="art art-stars"></div><div class="art art-nebula"></div>'],
  ['warp', 'Warp Speed', '<div class="art art-warp-glow"></div><div class="art art-warp"></div>'],
  ['aurora', 'Aurora', '<div class="art art-stars"></div><div class="art art-aurora"></div>'],
  ['orbit', 'Orbit', '<div class="art art-stars"></div><div class="art art-orbit"></div>'],
];

function appearanceHtml() {
  const p = Fx.prefs();
  const opt = (key, title, hint) => `
    <div class="opt-row"><div class="grow"><div>${title}</div><div class="faint">${hint}</div></div>
    <button class="switch ${p[key] ? 'on' : ''}" role="switch" aria-checked="${p[key]}" aria-label="${title}" data-pref="${key}"></button></div>`;
  return `
    <div class="settings-panel panel">
      <div class="settings-title"><h2 style="margin:0">Appearance</h2><span class="kicker">LIVE</span></div>
      <div class="field">
        <label>Background</label>
        <div class="bg-grid">${BACKGROUNDS.map(([id, name, art]) => `<button class="bg-pick" data-bg="${id}" aria-pressed="${p.background === id}">${art}<span class="name">${name}</span></button>`).join('')}</div>
      </div>
      ${opt('animations', 'Animations', 'Sways, page transitions, shooting stars and the warp effect.')}
      ${opt('clickFx', 'Click effects', 'Ripples, sparks and shockwaves when you press buttons.')}
      ${opt('trail', 'Cursor stardust', 'A faint trail of stars follows your mouse.')}
      ${opt('bootSplash', 'Startup animation', 'The 3D logo flies in when the launcher opens.')}
    </div>
    <div class="settings-panel panel">
      <div class="settings-title"><h2 style="margin:0">Sound</h2><span class="kicker">SYNTH</span></div>
      ${opt('sound', 'Interface sounds', 'Short synth sounds for clicks, toggles, launches and notifications.')}
      <div class="opt-row"><div class="grow"><div>Volume</div></div>
        <input type="range" id="ui-volume" min="0" max="1" step="0.05" value="${p.volume}" style="max-width:260px" aria-label="Interface volume"></div>
      <div class="sound-grid">${Fx.SOUND_LIST.map(([key, name, when]) => `<button class="sound-btn" data-test-sound="${key}" data-sound="${key}"><span class="ic">${ICONS.play}</span><span class="grow"><span class="nm" style="display:block">${name}</span><span class="wh">${when}</span></span></button>`).join('')}</div>
    </div>`;
}

function viewSettings() {
  const s = state.settings;
  return `
    <div class="page-head"><h1>Settings</h1></div>
    <div class="settings-stack">
    ${appearanceHtml()}
    <div class="settings-panel panel">
      <div class="settings-title"><h2 style="margin:0">Game</h2></div>
      ${
        state.auth.configured && (state.auth.account || !state.auth.dev)
          ? ''
          : `<div class="field">
        <label for="username">Username</label>
        <input type="text" id="username" value="${esc(s.username)}" maxlength="16" spellcheck="false">
        <div class="hint">${state.auth.dev ? 'Developer mode: offline play without signing in. Works in singleplayer and on offline-mode servers.' : 'Offline test mode: works in singleplayer and on offline-mode servers.'}</div>
        ${state.auth.dev && state.auth.configured ? '<button class="btn" data-action="show-gate">Sign in with Microsoft instead</button>' : ''}
      </div>`
      }
      <div class="field">
        <label for="memory">Memory for Minecraft</label>
        <div class="row">
          <input type="range" id="memory" min="1024" max="${Math.max(2048, Math.floor(state.totalMemMb * 0.75 / 512) * 512)}" step="512" value="${s.memoryMb}">
          <span class="mem-value" id="memory-value">${(s.memoryMb / 1024).toFixed(1)} GB</span>
        </div>
        <div class="hint">Your computer has ${(state.totalMemMb / 1024).toFixed(1)} GB. 4 GB suits most modded play.</div>
      </div>
      <div class="field">
        <label for="gc">Java performance</label>
        <select id="gc">
          <option value="optimized" ${s.gcPreset === 'optimized' || !s.gcPreset ? 'selected' : ''}>Optimized: tuned G1 for fewer stutters (recommended)</option>
          <option value="lowlatency" ${s.gcPreset === 'lowlatency' ? 'selected' : ''}>Low latency: ZGC, smoothest frames, uses more memory</option>
          <option value="default" ${s.gcPreset === 'default' ? 'selected' : ''}>Java defaults</option>
        </select>
        <div class="hint">Garbage collection pauses are a common cause of stutters in fights.</div>
      </div>
      <div class="field">
        <label for="after-launch">When the game starts</label>
        <select id="after-launch">
          <option value="keep" ${!s.afterLaunch || s.afterLaunch === 'keep' ? 'selected' : ''}>Keep the launcher open</option>
          <option value="minimize" ${s.afterLaunch === 'minimize' ? 'selected' : ''}>Minimize the launcher</option>
          <option value="tray" ${s.afterLaunch === 'tray' ? 'selected' : ''}>Hide it in the system tray</option>
        </select>
        <div class="hint">It comes back when the game closes.</div>
      </div>
      <div class="field">
        <label for="jvm-args">Extra JVM arguments</label>
        <input type="text" id="jvm-args" value="${esc(s.jvmArgs || '')}" placeholder="Optional, e.g. -XX:+AlwaysPreTouch" spellcheck="false">
      </div>
      <div class="field">
        <label for="join-server">Join a server on launch</label>
        <input type="text" id="join-server" value="${esc(s.joinServer || '')}" placeholder="Optional, e.g. play.example.net" spellcheck="false">
        <div class="hint">Minecraft connects straight to this server when it starts.</div>
      </div>
      <div class="field">
        <label for="java">Custom Java path</label>
        <input type="text" id="java" value="${esc(s.javaPath)}" placeholder="Leave empty: Stellar downloads the right Java automatically" spellcheck="false">
      </div>
      <div class="field">
        <label for="social-url">Stellar Social server</label>
        <input type="text" id="social-url" value="${esc(s.socialUrl || '')}" placeholder="Leave empty to use the official Stellar servers" spellcheck="false">
        <div class="hint">For testing your own server, e.g. ws://127.0.0.1:8787.</div>
      </div>
      <div class="field">
        <label class="check"><input type="checkbox" id="snapshots" ${s.showSnapshots ? 'checked' : ''}> Show snapshot versions when creating instances</label>
      </div>
      <div class="field">
        <label>Stellar Launcher ${esc(state.version)}</label>
        <div class="row">
          <span class="muted grow">${esc(updateText())}</span>
          ${state.update.status === 'ready' ? '<button class="btn btn-primary btn-sm" data-action="install-update">Restart to update</button>' : state.update.status === 'dev' ? '' : '<button class="btn btn-sm" data-action="check-update">Check for updates</button>'}
        </div>
      </div>
      <div class="row" style="justify-content:space-between;margin-top:8px">
        <button class="btn" data-action="open-root">${ICONS.folder} Open launcher folder</button>
        <button class="btn btn-primary" data-action="save-settings">Save settings</button>
      </div>
    </div>
    </div>`;
}

// ---------- friends (Stellar Social) ----------

function socialBadge() {
  const n = state.social.incoming.length + state.social.partyInvites.length;
  if (n) return `<span class="nav-badge">${n}</span>`;
  const online = state.social.friends.filter((f) => f.online).length;
  return online ? `<span class="nav-count">${online}</span>` : '';
}

function personTile(name, online) {
  return `<div class="ptile" style="${tileStyle(name)}">${initials(name)}${online === undefined ? '' : `<i class="pdot ${online ? 'on' : ''}"></i>`}</div>`;
}

function chatHtml(lines, empty) {
  if (!lines.length) return `<div class="chat-empty faint">${esc(empty)}</div>`;
  return lines
    .map((l) => `<div class="chat-line ${l.mine ? 'mine' : ''}"><span class="chat-from">${esc(l.from)}</span><span class="chat-text">${esc(l.text)}</span></div>`)
    .join('');
}

function viewFriends() {
  const so = state.social;
  const head = `<div class="page-head"><h1>Friends</h1><span class="social-status ${so.status}">${esc(so.label || '')}</span></div>`;
  if (so.status !== 'online') {
    const detail = {
      not_configured: 'Friends, parties and messages turn on when the Stellar servers launch.',
      auth_failed: 'Social needs a Microsoft account. Sign in from the account menu.',
      connecting: 'Your friends list will appear in a moment.',
      offline: 'Check your connection. Stellar keeps trying in the background.',
    }[so.status] || '';
    return `${head}<div class="panel empty">${ICONS.friends.replace('<svg', '<svg class="empty-icon"')}<h2>${esc(so.label || '')}</h2><p class="muted">${esc(detail)}</p></div>`;
  }

  const requests = so.incoming
    .map((p) => `<div class="frow req">${personTile(p.name)}<div class="grow"><div class="fname">${esc(p.name)}</div><div class="faint">wants to be friends</div></div>
      <button class="btn btn-sm btn-primary" data-social="friend_accept" data-uuid="${esc(p.uuid)}">Accept</button>
      <button class="btn btn-sm btn-icon-sm" data-social="friend_decline" data-uuid="${esc(p.uuid)}" aria-label="Decline">${ICONS.x}</button></div>`)
    .join('');
  const pending = so.outgoing
    .map((p) => `<div class="frow dim">${personTile(p.name)}<div class="grow"><div class="fname">${esc(p.name)}</div><div class="faint">request sent</div></div>
      <button class="btn btn-sm" data-social="friend_cancel" data-uuid="${esc(p.uuid)}">Cancel</button></div>`)
    .join('');
  const friends = so.friends
    .map((f) => {
      const where = !f.online ? 'Offline' : f.status === 'busy' ? 'Do not disturb' : f.server ? `Playing on ${f.server}` : 'Online';
      return `<button class="frow friend ${state.socialSelected === f.uuid ? 'selected' : ''}" data-select-friend="${esc(f.uuid)}">${personTile(f.name, f.online)}
        <div class="grow"><div class="fname ${f.online ? '' : 'dim'}">${f.favorite ? '<span style="color:#FACC15">★</span> ' : ''}${esc(f.name)}</div><div class="faint ${f.server ? 'where' : ''}">${esc(where)}</div></div>
        ${so.dms[f.uuid]?.length ? `<span class="faint">${so.dms[f.uuid].length}</span>` : ''}</button>`;
    })
    .join('');
  const online = so.friends.filter((f) => f.online).length;

  const sel = so.friends.find((f) => f.uuid === state.socialSelected);
  const inParty = (uuid) => so.party?.members.some((m) => m.uuid === uuid);
  const leader = so.party && so.self && so.party.leader === so.self.uuid;
  const messages = sel
    ? `<div class="panel social-card msg-card">
        <div class="row" style="justify-content:space-between">
          <div class="row">${personTile(sel.name, sel.online)}<div><div class="fname">${esc(sel.name)}</div>
          <div class="faint">${esc(!sel.online ? 'Offline' : sel.status === 'busy' ? 'Do not disturb' + (sel.server ? ' · ' + sel.server : '') : sel.server ? 'Playing on ' + sel.server : 'Online')}</div></div></div>
          <div class="row">
            ${sel.online && !inParty(sel.uuid) && (!so.party || leader) ? `<button class="btn btn-sm" data-social="party_invite" data-uuid="${esc(sel.uuid)}">Invite to party</button>` : ''}
            <button class="btn btn-sm btn-ghost" data-remove-friend="${esc(sel.uuid)}">Remove</button>
          </div>
        </div>
        <div class="chat" id="dm-log">${chatHtml(so.dms[sel.uuid] || [], sel.online ? 'No messages yet. Say hi!' : sel.name + ' is offline.')}</div>
        <form class="row chat-form" data-form="dm"><input type="text" id="social-dm" maxlength="256" placeholder="${sel.online ? 'Message ' + esc(sel.name) + '…' : "Can't message offline friends"}" ${sel.online ? '' : 'disabled'} autocomplete="off"><button class="btn btn-primary" ${sel.online ? '' : 'disabled'}>Send</button></form>
      </div>`
    : `<div class="panel social-card msg-card empty-sm"><p class="muted">Pick a friend to message them or invite them to your party.</p></div>`;

  let party;
  if (so.party) {
    const members = so.party.members
      .map((m) => {
        const isLeader = m.uuid === so.party.leader;
        const me = so.self && m.uuid === so.self.uuid;
        return `<div class="frow">${personTile(m.name, m.online)}<div class="grow"><div class="fname">${isLeader ? '<span class="crown">♛</span> ' : ''}${esc(m.name)}${me ? ' <span class="faint">(you)</span>' : ''}</div>
          <div class="faint">${esc(m.server || 'Online')}</div></div>
          ${leader && !me ? `<button class="btn btn-sm" data-social="party_promote" data-uuid="${esc(m.uuid)}">Make leader</button><button class="btn btn-sm btn-ghost" data-social="party_kick" data-uuid="${esc(m.uuid)}">Kick</button>` : ''}</div>`;
      })
      .join('');
    const invited = so.party.invites.map((p) => `<div class="frow dim">${personTile(p.name)}<div class="grow"><div class="fname">${esc(p.name)}</div><div class="faint">invited</div></div></div>`).join('');
    party = `<div class="panel social-card">
        <div class="row" style="justify-content:space-between"><h2>Party <span class="faint">${so.party.members.length}/8</span></h2><button class="btn btn-sm btn-ghost" data-social="party_leave">Leave</button></div>
        ${members}${invited}
        <div class="chat chat-sm" id="party-log">${chatHtml(so.partyChat, 'Party chat shows here and in game.')}</div>
        <form class="row chat-form" data-form="party"><input type="text" id="social-party" maxlength="256" placeholder="Message your party…" autocomplete="off"><button class="btn btn-primary">Send</button></form>
      </div>`;
  } else {
    const invites = so.partyInvites
      .map((i) => `<div class="frow req">${personTile(i.from.name)}<div class="grow"><div class="fname">${esc(i.from.name)}'s party</div><div class="faint">${i.size} ${i.size === 1 ? 'player' : 'players'}</div></div>
        <button class="btn btn-sm btn-primary" data-social="party_accept" data-id="${esc(i.id)}">Join</button>
        <button class="btn btn-sm btn-icon-sm" data-social="party_decline" data-id="${esc(i.id)}" aria-label="Decline">${ICONS.x}</button></div>`)
      .join('');
    party = `<div class="panel social-card"><h2>Party</h2>${invites || '<p class="muted" style="margin:0">Not in a party. Pick an online friend and invite them, then queue together.</p>'}</div>`;
  }

  return `${head}
    <div class="social-grid">
      <div class="panel social-card">
        <form class="row" data-form="add-friend"><input type="text" id="social-add" maxlength="16" placeholder="Add a friend by Minecraft name" spellcheck="false" autocomplete="off"><button class="btn btn-primary">Add</button></form>
        ${requests ? `<div class="section-label">Requests</div>${requests}` : ''}
        ${pending}
        <div class="section-label">Friends <span class="faint">${online} of ${so.friends.length} online</span></div>
        ${friends || '<p class="muted">No friends yet. Add someone by their Minecraft name.</p>'}
      </div>
      <div class="social-side">${party}${messages}</div>
    </div>`;
}

function updateText() {
  const u = state.update;
  return {
    dev: 'Running from source: updates come from git.',
    checking: 'Checking for updates…',
    current: "You're on the latest version.",
    downloading: `Downloading ${u.version || 'update'} (${u.percent || 0}%)…`,
    ready: `Version ${u.version} is ready to install.`,
    error: `Couldn't check for updates: ${u.error || 'unknown error'}`,
  }[u.status] || 'Updates install automatically.';
}

function render() {
  renderNav();
  renderGate();
  const views = { home: viewHome, library: viewLibrary, instance: viewInstance, browse: viewBrowse, friends: viewFriends, settings: viewSettings };
  // Social updates re-render often; keep whatever is being typed.
  const kept = {};
  for (const id of ['social-add', 'social-dm', 'social-party']) {
    const el = document.getElementById(id);
    if (el) kept[id] = el.value;
  }
  const focused = document.activeElement?.id;
  const oldModel = document.getElementById('skin-slot');
  document.getElementById('view').innerHTML = (views[state.view] || viewHome)();
  // Keep the same 3D player across re-renders (progress updates) so it doesn't jump.
  const newModel = document.getElementById('skin-slot');
  if (oldModel && newModel && oldModel.dataset.key === newModel.dataset.key) newModel.replaceWith(oldModel);
  if (state.view === 'home') startSpin();
  for (const [id, value] of Object.entries(kept)) {
    const el = document.getElementById(id);
    if (el) el.value = value;
  }
  if (focused && kept[focused] !== undefined) document.getElementById(focused)?.focus();
  for (const id of ['dm-log', 'party-log']) {
    const el = document.getElementById(id);
    if (el) el.scrollTop = el.scrollHeight;
  }
  const consoleEl = document.getElementById('console');
  if (consoleEl) consoleEl.scrollTop = consoleEl.scrollHeight;
  if (state.view === 'settings') {
    const range = document.getElementById('memory');
    range.addEventListener('input', () => {
      document.getElementById('memory-value').textContent = `${(range.value / 1024).toFixed(1)} GB`;
    });
  }
  if (state.view === 'browse') bindBrowse();
  if (document.getElementById('gate').hidden) document.querySelector('.scene-logo')?.append(sceneLogo());
  for (const r of document.querySelectorAll('input[type="range"]')) fillRange(r);
}

function fillRange(r) {
  r.style.setProperty('--fill', `${((r.value - r.min) / (r.max - r.min)) * 100}%`);
}
document.addEventListener('input', (e) => {
  if (e.target.matches?.('input[type="range"]')) fillRange(e.target);
});

// ---------- browse ----------

let searchTimer = null;
let searchSeq = 0;

function bindBrowse() {
  const input = document.getElementById('browse-query');
  input?.addEventListener('input', () => {
    state.browse.query = input.value;
    clearTimeout(searchTimer);
    searchTimer = setTimeout(runSearch, 300);
  });
  document.getElementById('browse-type').addEventListener('click', (e) => {
    const btn = e.target.closest('button[data-type]');
    if (!btn || btn.dataset.type === state.browse.type) return;
    state.browse.type = btn.dataset.type;
    state.browse.results = null;
    render();
    runSearch();
  });
  document.getElementById('browse-target')?.addEventListener('change', (e) => {
    state.browse.target = e.target.value;
    state.browse.results = null;
    render();
    runSearch();
  });
}

async function runSearch() {
  const b = state.browse;
  const seq = ++searchSeq;
  if (b.type === 'stellar') {
    // Stellar Mods has no catalog yet; the upload system will feed this tab.
    b.results = [];
    if (state.view === 'browse') render();
    return;
  }
  const target = state.instances.find((i) => i.id === b.target);
  if (b.type !== 'modpack' && !target && !state.instances.some((i) => b.type === 'resourcepack' || i.loader === 'fabric')) {
    b.results = [];
    render();
    return;
  }
  b.loading = true;
  b.error = null;
  try {
    const res = await api.modrinth.search({
      query: b.query,
      type: b.type,
      mcVersion: b.type !== 'modpack' ? target?.mcVersion : undefined,
      loader: b.type === 'mod' ? 'fabric' : undefined,
      sort: b.query ? 'relevance' : 'downloads',
    });
    if (seq !== searchSeq) return;
    b.results = res.hits;
    b.total = res.total;
  } catch (err) {
    if (seq !== searchSeq) return;
    b.error = `Couldn't reach Modrinth: ${cleanError(err)}`;
  } finally {
    if (seq === searchSeq) b.loading = false;
  }
  if (state.view === 'browse') {
    const focused = document.activeElement?.id === 'browse-query';
    const caret = focused ? document.activeElement.selectionStart : null;
    render();
    document.getElementById('view').scrollTop = 0;
    if (focused) {
      const input = document.getElementById('browse-query');
      input.focus();
      input.setSelectionRange(caret, caret);
    }
  }
}

async function installFromBrowse(projectId) {
  const b = state.browse;
  b.busy.add(projectId);
  render();
  try {
    if (b.type === 'mod') {
      const added = await api.mods.install(b.target, projectId);
      b.done.add(`${b.target}:${projectId}`);
      const extra = added.length - 1;
      toast(`Installed ${added[0]?.title || 'mod'}${extra > 0 ? ` and ${extra} required mod${extra > 1 ? 's' : ''}` : ''}`);
    } else if (b.type === 'resourcepack' || b.type === 'shader') {
      const res = await api.mods.installPack(b.target, projectId, b.type);
      b.done.add(`${b.target}:${projectId}`);
      const where = b.type === 'shader' ? 'Options > Video Settings > Shader Packs' : 'Options > Resource Packs';
      const extra = res.addedMods.length ? ` (and ${res.addedMods.join(', ')})` : '';
      const older = res.otherVersion ? ' It was made for another Minecraft version, so it may look a little off.' : '';
      toast(`Installed ${res.title}${extra}. Turn it on in ${where}.${older}`);
    } else {
      toast('Downloading modpack. This can take a minute…');
      const inst = await api.modrinth.installModpack(projectId);
      b.done.add(`${b.target}:${projectId}`);
      toast(`Created instance ${inst.name}`);
    }
    await reloadInstances();
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    b.busy.delete(projectId);
    if (state.view === 'browse') render();
  }
}

async function loadMods(id) {
  const inst = state.instances.find((i) => i.id === id);
  if (!inst || inst.loader !== 'fabric') return;
  try {
    state.mods[id] = await api.mods.list(id);
  } catch {
    state.mods[id] = [];
  }
  if (state.view === 'instance' && state.instanceId === id) render();
}

// ---------- modals ----------

function closeModal() {
  document.getElementById('modal-root').innerHTML = '';
}

function openModal(html) {
  const root = document.getElementById('modal-root');
  Fx.play('open');
  root.innerHTML = `<div class="overlay" data-overlay><div class="modal panel" role="dialog" aria-modal="true">${html}</div></div>`;
  root.querySelector('input, select, button')?.focus();
}

async function openNewInstance() {
  openModal('<h2>New instance</h2><div class="muted">Loading Minecraft versions…</div>');
  let versions;
  let fabricGames;
  try {
    [versions, fabricGames] = await Promise.all([api.versions.list(), api.versions.fabricGames()]);
  } catch (err) {
    closeModal();
    toast(`Couldn't load versions: ${cleanError(err)}`, 'error');
    return;
  }
  const fabricSet = new Set(fabricGames);
  let loader = 'fabric';

  const options = () => {
    const showSnapshots = document.getElementById('ni-snapshots')?.checked ?? state.settings.showSnapshots;
    return versions
      .filter((v) => v.type === 'release' || (showSnapshots && v.type === 'snapshot'))
      .map((v) => `<option value="${esc(v.id)}">${esc(v.id)}${v.type === 'snapshot' ? ' (snapshot)' : ''}</option>`)
      .join('');
  };

  openModal(`
    <h2>New instance</h2>
    <div class="field">
      <label for="ni-name">Name</label>
      <input type="text" id="ni-name" maxlength="40" placeholder="My PvP setup" spellcheck="false">
    </div>
    <div class="field">
      <label for="ni-version">Minecraft version</label>
      <select id="ni-version">${options()}</select>
      <label class="check"><input type="checkbox" id="ni-snapshots" ${state.settings.showSnapshots ? 'checked' : ''}> Show snapshots</label>
    </div>
    <div class="field">
      <label>Mod loader</label>
      <div class="seg" id="ni-loader">
        <button type="button" data-loader="fabric">Fabric</button>
        <button type="button" data-loader="vanilla">Vanilla</button>
      </div>
      <div class="hint" id="ni-loader-hint"></div>
    </div>
    <div class="modal-actions">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn btn-primary" id="ni-create">Create</button>
    </div>`);

  const versionSel = document.getElementById('ni-version');
  const nameInput = document.getElementById('ni-name');
  nameInput.focus();

  const syncLoader = () => {
    const supported = fabricSet.has(versionSel.value);
    if (!supported && loader === 'fabric') loader = 'vanilla';
    for (const b of document.querySelectorAll('#ni-loader button')) {
      b.setAttribute('aria-pressed', String(b.dataset.loader === loader));
      b.disabled = b.dataset.loader === 'fabric' && !supported;
    }
    document.getElementById('ni-loader-hint').textContent = supported
      ? loader === 'fabric'
        ? 'Fabric lets this instance run mods, including Stellar Client.'
        : 'Plain Minecraft with no mods.'
      : `Fabric doesn't support ${versionSel.value}, so this will be vanilla.`;
  };
  syncLoader();

  versionSel.addEventListener('change', () => {
    if (fabricSet.has(versionSel.value)) loader = 'fabric';
    syncLoader();
  });
  document.getElementById('ni-snapshots').addEventListener('change', () => {
    const current = versionSel.value;
    versionSel.innerHTML = options();
    if ([...versionSel.options].some((o) => o.value === current)) versionSel.value = current;
    syncLoader();
  });
  document.getElementById('ni-loader').addEventListener('click', (e) => {
    const b = e.target.closest('button[data-loader]');
    if (!b || b.disabled) return;
    loader = b.dataset.loader;
    syncLoader();
  });

  const create = async () => {
    const name = nameInput.value.trim() || `${loader === 'fabric' ? 'Fabric' : 'Minecraft'} ${versionSel.value}`;
    try {
      const inst = await api.instances.create({ name, mcVersion: versionSel.value, loader });
      closeModal();
      await reloadInstances();
      go('instance', inst.id);
    } catch (err) {
      toast(cleanError(err), 'error');
    }
  };
  document.getElementById('ni-create').addEventListener('click', create);
  nameInput.addEventListener('keydown', (e) => e.key === 'Enter' && create());
}

function confirmDelete(id) {
  const inst = state.instances.find((i) => i.id === id);
  if (!inst) return;
  openModal(`
    <h2>Delete ${esc(inst.name)}?</h2>
    <p class="muted">This removes the instance folder, including its worlds, mods and settings. It can't be undone.</p>
    <div class="modal-actions">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn btn-danger" id="confirm-delete">${ICONS.trash} Delete</button>
    </div>`);
  document.getElementById('confirm-delete').addEventListener('click', async () => {
    try {
      await api.instances.remove(id);
      closeModal();
      delete state.logs[id];
      await reloadInstances();
      go('library');
    } catch (err) {
      toast(cleanError(err), 'error');
    }
  });
}

// ---------- actions ----------

async function play(id, options = {}) {
  const inst = state.instances.find((i) => i.id === id);
  if (!options.repair) Fx.launchShow(id, inst ? inst.name : 'Minecraft');
  delete state.errors[id];
  state.logs[id] = [];
  state.installing.add(id);
  state.progress[id] = { stage: 'Preparing', done: 0, total: 1 };
  render();
  try {
    await api.game.launch(id, options);
  } catch (err) {
    // the game:state "error" event shows the message on the instance page
    Fx.launchDone(id, false, cleanError(err));
    if (state.view !== 'instance' || state.instanceId !== id) toast(cleanError(err), 'error');
  }
}

async function saveSettings() {
  try {
    const patch = {
      memoryMb: Number(document.getElementById('memory').value),
      javaPath: document.getElementById('java').value,
      showSnapshots: document.getElementById('snapshots').checked,
      socialUrl: document.getElementById('social-url').value,
      gcPreset: document.getElementById('gc').value,
      afterLaunch: document.getElementById('after-launch').value,
      jvmArgs: document.getElementById('jvm-args').value,
      joinServer: document.getElementById('join-server').value,
    };
    const username = document.getElementById('username');
    if (username) patch.username = username.value;
    state.settings = await api.settings.save(patch);
    toast('Settings saved');
    render();
  } catch (err) {
    toast(cleanError(err), 'error');
  }
}

async function playStellar() {
  try {
    Fx.launchShow('pending', 'Stellar Client');
    const inst = await api.stellar.instance();
    await reloadInstances();
    play(inst.id);
  } catch (err) {
    Fx.launchDone('pending', false, cleanError(err));
    toast(cleanError(err), 'error');
  }
}

async function toggleMod(filename) {
  const id = state.instanceId;
  const mod = (state.mods[id] || []).find((m) => m.filename === filename);
  try {
    await api.mods.setEnabled(id, filename, mod ? mod.enabled === false : true);
    await loadMods(id);
  } catch (err) {
    toast(cleanError(err), 'error');
  }
}

async function checkUpdates() {
  const id = state.instanceId;
  state.checking.add(id);
  render();
  try {
    state.updates[id] = await api.mods.checkUpdates(id);
    toast(state.updates[id].length ? `${state.updates[id].length} update${state.updates[id].length > 1 ? 's' : ''} available` : 'Every mod is up to date');
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.checking.delete(id);
    render();
  }
}

async function applyUpdates(filename) {
  const id = state.instanceId;
  const all = state.updates[id] || [];
  const chosen = filename ? all.filter((u) => u.filename === filename) : all;
  if (!chosen.length) return;
  state.checking.add(id);
  render();
  try {
    const n = await api.mods.applyUpdates(id, chosen);
    state.updates[id] = all.filter((u) => !chosen.includes(u));
    toast(`Updated ${n} mod${n > 1 ? 's' : ''}`);
    await reloadInstances();
    await loadMods(id);
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.checking.delete(id);
    render();
  }
}

function openDiagnosis(id) {
  const d = state.diagnoses[id];
  if (!d) return;
  openModal(`
    <div class="diag-head"><span class="diag-icon">!</span><div><div class="faint">Stellar Diagnostics</div><h2>${esc(d.title)}</h2></div></div>
    <p>${esc(d.explanation)}</p>
    ${d.fix ? '<p class="faint">The recommended fix makes a backup in the instance\'s stellar-backups folder before changing anything.</p>' : '<p class="faint">There\'s no automatic fix for this one.</p>'}
    <div class="modal-actions">
      ${d.crashReport ? '<button class="btn" data-action="open-crash-report">Open crash report</button>' : ''}
      <button class="btn" data-action="close-modal">Close</button>
      ${d.fix ? `<button class="btn btn-primary" data-action="diag-fix" data-instance="${esc(id)}">${esc(d.fix.label)}</button>` : ''}
    </div>`);
}

async function applyDiagnosisFix(id) {
  const d = state.diagnoses[id];
  if (!d?.fix) return;
  closeModal();
  try {
    const message = await api.diagnostics.fix(id, d.fix.action);
    delete state.diagnoses[id];
    delete state.errors[id];
    toast(message);
    state.settings = await api.settings.get();
    await reloadInstances();
    if (state.view === 'instance' && state.instanceId === id) await loadMods(id);
    render();
  } catch (err) {
    toast(cleanError(err), 'error');
  }
}

async function removeMod(projectId) {
  const id = state.instanceId;
  try {
    await api.mods.remove(id, projectId);
    await reloadInstances();
    await loadMods(id);
  } catch (err) {
    toast(cleanError(err), 'error');
  }
}

document.addEventListener('click', (e) => {
  if (!e.target.closest('.bell-wrap')) {
    const menu = document.getElementById('bell-menu');
    if (menu && !menu.hidden) toggleBell(false);
  }
  // Clicking outside the account menu, or choosing something in it, closes it.
  if (state.accountMenu && (!e.target.closest('#account-chip') || e.target.closest('.account-menu'))) {
    queueMicrotask(() => setAccountMenu(false));
  }
  const t = e.target.closest('#bell,[data-pref],[data-bg],[data-test-sound],[data-nav],[data-open],[data-play],[data-practice],[data-repair],[data-kill],[data-folder],[data-delete],[data-install],[data-remove-mod],[data-action],[data-overlay],[data-switch-account],[data-remove-account],[data-toggle-mod],[data-update-mod],[data-social],[data-select-friend],[data-remove-friend]');
  if (!t) return;
  if (t.dataset.overlay !== undefined) {
    if (e.target === t) closeModal();
    return;
  }
  if (t.dataset.pref) {
    Fx.setPref(t.dataset.pref, !Fx.prefs()[t.dataset.pref]);
    t.classList.toggle('on', Fx.prefs()[t.dataset.pref]);
    t.setAttribute('aria-checked', String(Fx.prefs()[t.dataset.pref]));
    return;
  }
  if (t.dataset.bg) {
    Fx.setPref('background', t.dataset.bg);
    for (const b of document.querySelectorAll('[data-bg]')) b.setAttribute('aria-pressed', String(b === t));
    return;
  }
  if (t.dataset.testSound) {
    Fx.play(t.dataset.testSound, true);
    t.classList.remove('playing');
    void t.offsetWidth;
    t.classList.add('playing');
    return;
  }
  if (t.id === 'bell') {
    toggleBell();
    return;
  }
  if (t.dataset.action === 'bell-clear') {
    notices.length = 0;
    renderBell();
    return;
  }
  e.stopPropagation();
  if (t.dataset.nav) go(t.dataset.nav);
  else if (t.dataset.play) play(t.dataset.play);
  else if (t.dataset.practice) play(t.dataset.practice, { practice: true });
  else if (t.dataset.repair) play(t.dataset.repair, { repair: true });
  else if (t.dataset.kill) api.game.kill(t.dataset.kill);
  else if (t.dataset.folder) api.instances.openFolder(t.dataset.folder);
  else if (t.dataset.delete) confirmDelete(t.dataset.delete);
  else if (t.dataset.install) installFromBrowse(t.dataset.install);
  else if (t.dataset.removeMod) removeMod(t.dataset.removeMod);
  else if (t.dataset.toggleMod) toggleMod(t.dataset.toggleMod);
  else if (t.dataset.updateMod) applyUpdates(t.dataset.updateMod);
  else if (t.dataset.social) socialSend(t.dataset.social, t.dataset.uuid ? { uuid: t.dataset.uuid } : t.dataset.id ? { id: t.dataset.id } : {});
  else if (t.dataset.selectFriend) {
    state.socialSelected = state.socialSelected === t.dataset.selectFriend ? null : t.dataset.selectFriend;
    render();
    document.getElementById('social-dm')?.focus();
  } else if (t.dataset.removeFriend) confirmRemoveFriend(t.dataset.removeFriend);
  else if (t.dataset.action === 'check-updates') checkUpdates();
  else if (t.dataset.action === 'update-all') applyUpdates(null);
  else if (t.dataset.action === 'diagnose') openDiagnosis(state.instanceId);
  else if (t.dataset.action === 'diag-fix') applyDiagnosisFix(t.dataset.instance);
  else if (t.dataset.action === 'open-crash-report') {
    const d = state.diagnoses[state.instanceId];
    if (d?.crashReport) api.diagnostics.openReport(state.instanceId, d.crashReport);
  }
  else if (t.dataset.open) go('instance', t.dataset.open);
  else if (t.dataset.action === 'play-stellar') playStellar();
  else if (t.dataset.action === 'account-chip') setAccountMenu(!state.accountMenu);
  else if (t.dataset.action === 'news-shaders') {
    state.browse.type = 'shader';
    state.browse.results = null;
    go('browse');
  } else if (t.dataset.action === 'news-practice') {
    const s = state.instances.find((i) => i.stellar);
    if (s) play(s.id, { practice: true });
  }
  else if (t.dataset.action === 'sign-in') signIn();
  else if (t.dataset.action === 'dev-offline') setDevOffline(true);
  else if (t.dataset.action === 'show-gate') setDevOffline(false);
  else if (t.dataset.action === 'account-menu') {
    setAccountMenu(false);
    openAccountMenu();
  }
  else if (t.dataset.action === 'sign-out') signOut();
  else if (t.dataset.action === 'add-account') addAccount();
  else if (t.dataset.switchAccount) {
    setAccountMenu(false);
    switchAccount(t.dataset.switchAccount);
  }
  else if (t.dataset.removeAccount) removeAccount(t.dataset.removeAccount);
  else if (t.dataset.action === 'add-mods') {
    state.browse.type = 'mod';
    state.browse.target = state.instanceId;
    state.browse.results = null;
    go('browse');
  } else if (t.dataset.action === 'new') openNewInstance();
  else if (t.dataset.action === 'close-modal') closeModal();
  else if (t.dataset.action === 'install-update') api.updater.install();
  else if (t.dataset.action === 'check-update') api.updater.check();
  else if (t.dataset.action === 'remove-friend-yes') {
    socialSend('friend_remove', { uuid: t.dataset.uuid });
    closeModal();
  }
  else if (t.dataset.action === 'save-settings') saveSettings();
  else if (t.dataset.action === 'open-root') api.settings.openRoot();
});

document.addEventListener('input', (e) => {
  if (e.target.id === 'ui-volume') Fx.setPref('volume', Number(e.target.value));
});
document.addEventListener('change', (e) => {
  if (e.target.id === 'ui-volume') Fx.play('click');
});

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') {
    if (document.getElementById('modal-root').innerHTML) Fx.play('close');
    toggleBell(false);
  }
  if (e.key === 'Escape' && state.accountMenu) setAccountMenu(false);
  if (e.key === 'Escape') closeModal();
  if (e.key === 'Enter' && e.target.matches('.card[data-open]')) go('instance', e.target.dataset.open);
});

document.addEventListener('submit', (e) => {
  const form = e.target.closest('[data-form]');
  if (!form) return;
  e.preventDefault();
  const input = form.querySelector('input');
  const value = input.value.trim();
  if (!value) return;
  if (form.dataset.form === 'add-friend') socialSend('friend_add', { name: value });
  if (form.dataset.form === 'dm' && state.socialSelected) socialSend('dm', { to: state.socialSelected, text: value });
  if (form.dataset.form === 'party') socialSend('party_chat', { text: value });
  input.value = '';
});

async function socialSend(type, fields) {
  try {
    await api.social.send(type, fields);
  } catch (err) {
    toast(cleanError(err), 'error');
  }
}

function confirmRemoveFriend(uuid) {
  const f = state.social.friends.find((x) => x.uuid === uuid);
  if (!f) return;
  openModal(`
    <h2>Remove ${esc(f.name)}?</h2>
    <p class="muted">You'll stop seeing each other online. You can add them again later.</p>
    <div class="row" style="justify-content:flex-end;margin-top:18px">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn btn-danger" data-action="remove-friend-yes" data-uuid="${esc(uuid)}">Remove friend</button>
    </div>`);
}

api.updater.onStatus((u) => {
  const wasReady = state.update.status === 'ready';
  state.update = u;
  if (u.status === 'ready' && !wasReady) toast(`Stellar Launcher ${u.version} is ready. Restart to update.`);
  renderUpdate();
  if (state.view === 'settings') render();
});

api.social.onUpdate((snap) => {
  state.social = snap;
  if (state.socialSelected && !snap.friends.some((f) => f.uuid === state.socialSelected)) state.socialSelected = null;
  if (state.view === 'friends') render();
  else renderNav();
});

api.social.onNotify((n) => {
  const who = n.who?.name;
  const text = {
    friend_online: `${who} is now online`,
    friend_request: `${who} sent you a friend request`,
    friend_accepted: `${who} accepted your friend request`,
    party_invite: `${who} invited you to their party`,
    party_joined: `${who} joined your party`,
    party_kicked: `${who} removed you from the party`,
    party_warp: `${who} wants your party on ${n.server}`,
    dm: state.view === 'friends' && state.socialSelected === n.who?.uuid ? null : `${who}: ${n.text}`,
    ok: n.text,
    error: n.text,
  }[n.kind];
  const sound = { friend_online: 'friend', friend_accepted: 'friend', party_joined: 'friend', dm: 'notify' }[n.kind];
  if (text) toast(text, n.kind === 'error' ? 'error' : '', sound);
});

// ---------- live game events ----------

api.game.onProgress(({ id, stage, done, total }) => {
  state.progress[id] = { stage, done, total };
  Fx.launchProgress(id, stage, done, total);
  const fill = document.querySelector('.btn-play .play-fill');
  if (fill && total) fill.style.width = `${Math.round((done / total) * 100)}%`;
  const el = document.getElementById('progress');
  if (el && state.view === 'instance' && state.instanceId === id) {
    const pct = total ? Math.round((done / total) * 100) : 0;
    el.querySelector('.progress-row').innerHTML = `<span>${esc(stage)}</span><span class="muted">${total > 1 ? `${done} / ${total}` : ''}</span>`;
    el.querySelector('.bar > div').style.width = `${pct}%`;
  } else if (state.view === 'instance' && state.instanceId === id) {
    render();
  }
});

api.game.onLog(({ id, line }) => {
  const logs = (state.logs[id] ||= []);
  logs.push(line);
  if (logs.length > MAX_LOG_LINES) logs.splice(0, logs.length - MAX_LOG_LINES);
  const el = document.getElementById('console');
  if (el && state.view === 'instance' && state.instanceId === id) {
    const atBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 40;
    if (el.firstElementChild?.textContent.startsWith('Game output')) el.innerHTML = '';
    el.insertAdjacentHTML('beforeend', logLineHtml(line));
    while (el.childElementCount > MAX_LOG_LINES) el.firstElementChild.remove();
    if (atBottom) el.scrollTop = el.scrollHeight;
  }
});

api.game.onState(async ({ id, state: s, message, diagnosis }) => {
  if (s === 'running') Fx.launchDone(id, true);
  else if (s === 'error') Fx.launchDone(id, false, message);
  else if (s === 'stopped' || s === 'repaired') Fx.launchHide();
  if (s === 'installing') state.installing.add(id);
  else state.installing.delete(id);
  if (s === 'running') state.running.add(id);
  else if (s !== 'installing') state.running.delete(id);
  if (s === 'error') state.errors[id] = message;
  if (s === 'repaired') {
    delete state.progress[id];
    toast('Installation repaired');
  }
  if (s === 'installing') delete state.diagnoses[id];
  if (s === 'error' && diagnosis) {
    state.diagnoses[id] = diagnosis;
    setTimeout(() => openDiagnosis(id), 50);
  }
  if (s === 'running' || s === 'stopped' || s === 'error' || s === 'repaired') await reloadInstances();
  if (s === 'running' && state.view === 'instance' && state.instanceId === id) loadMods(id);
  // Browse re-renders would wipe what the user is typing; it doesn't show game state anyway.
  if (state.view !== 'browse') render();
});

api.modrinth.onModpackProgress(({ stage, done, total }) => {
  if (state.view !== 'browse') return;
  const pct = total > 1 ? ` ${Math.round((done / total) * 100)}%` : '';
  for (const btn of document.querySelectorAll('[data-install][disabled]')) btn.textContent = `${stage}${pct}`;
});

// ---------- home player model ----------

const spin = { base: -24, angle: -24, drag: null, raf: 0 };
const calm = matchMedia('(prefers-reduced-motion: reduce)');

function spinFrame(ts) {
  const el = document.querySelector('#skin-slot .skin-model');
  if (!el) {
    spin.raf = 0;
    return;
  }
  if (!spin.drag) spin.angle = spin.base + (calm.matches ? 0 : Math.sin(ts / 2600) * 22);
  el.style.setProperty('--ry', `${spin.angle}deg`);
  spin.raf = requestAnimationFrame(spinFrame);
}

function startSpin() {
  if (!spin.raf) spin.raf = requestAnimationFrame(spinFrame);
}

// Drag the player to turn them around.
document.addEventListener('pointerdown', (e) => {
  if (!e.target.closest('.home-scene') || e.button !== 0) return;
  spin.drag = { x: e.clientX, from: spin.angle };
});
window.addEventListener('pointermove', (e) => {
  if (spin.drag) spin.angle = spin.drag.from + (e.clientX - spin.drag.x) * 0.7;
});
window.addEventListener('pointerup', () => {
  if (!spin.drag) return;
  spin.drag = null;
  spin.base = spin.angle - (calm.matches ? 0 : Math.sin(performance.now() / 2600) * 22);
});

/** Old 64 x 32 skins have no second layer; the model needs to know. */
function checkSkinHeight() {
  const url = skinUrl(player());
  if (!url || state.skinHeights[url]) return;
  const img = new Image();
  img.onload = () => {
    state.skinHeights[url] = img.naturalHeight === 32 ? 32 : 64;
    if (img.naturalHeight === 32 && state.view === 'home') render();
  };
  img.src = url;
}

// ---------- start ----------

let bootDone;
Fx.bootSplash(new Promise((resolve) => (bootDone = resolve)));

(async () => {
  const [settings, system, active, auth, social] = await Promise.all([
    api.settings.get(),
    api.settings.system(),
    api.game.active(),
    api.auth.status(),
    api.social.get(),
  ]);
  state.update = await api.updater.status();
  state.version = await api.version();
  state.social = social;
  state.settings = settings;
  state.auth = auth;
  state.defaultSkin = await api.auth.defaultSkin().catch(() => null);
  api.auth.badges().then((b) => {
    state.badges = b;
    render();
  }).catch(() => {});
  checkSkinHeight();
  state.totalMemMb = system.totalMemMb;
  active.running.forEach((id) => state.running.add(id));
  active.installing.forEach((id) => state.installing.add(id));
  await reloadInstances();
  render();
  bootDone();
})();
