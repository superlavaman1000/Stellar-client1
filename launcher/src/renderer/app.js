// Stellar Launcher UI: views, instance management and live game status.
const api = window.stellar;
const Fx = window.StellarFx;
const Shell = window.StellarShell;

// Phosphor icons (icons.js). The "-on" variants are the filled ones the current page uses in the nav.
const I = window.StellarIcons;
const ICONS = {
  repair: I.repair, home: I.home, library: I.library, settings: I.settings, browse: I.browse, friends: I.friends,
  play: I.play, swords: I.swords, stop: I.stop, plus: I.plus, folder: I.folder, trash: I.trash,
  download: I.download, check: I.check, x: I.x, back: I.back, shop: I.shop, wardrobe: I.wardrobe,
};

const state = {
  view: 'home',
  // The Microsoft sign-in card: shown when someone presses Play without an account, never on startup.
  gateOpen: false,
  // What to launch once that sign-in succeeds: { stellar: true, options }, or { id, options } for an instance.
  pendingPlay: null,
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
  addon: {}, // id -> "Add Stellar" for that instance: { on, ok, needs, message, installed, switchesLoader }
  viaBusy: null, // instance id whose "Join servers on other versions" switch is being changed
  addonBusy: null, // instance id whose Add Stellar switch is being changed
  stellarVersion: '', // the Minecraft version Stellar Client is built for
  stellarVersions: null, // the version picker next to Launch: { current, versions: [{ version, family, available }], offline }
  switchingTo: null, // the Minecraft version Stellar Client is being switched to
  updates: {}, // id -> [available updates] after "Check for updates"
  checking: new Set(), // instance ids checking or applying updates
  modTab: {}, // instance id -> 'mods' or 'opt' (the Optimizations tab)
  opt: {}, // instance id -> the Optimizations tab's data (main/optimizations.js info), or { error }
  optBusy: new Set(), // "<instance id>:<slug>" being switched, or "<instance id>:recommended"
  optProgress: {}, // instance id -> "Installing Sodium (1/5)" while the Recommended set installs
  diagnoses: {}, // id -> Stellar Diagnostics result for the last crash
  /** From the main process at start: Discord app configured? developer mode? */
  system: {},
  social: { status: 'not_configured', friends: [], incoming: [], outgoing: [], party: null, partyInvites: [], dms: {}, partyChat: [] },
  socialSelected: null,
  update: { status: 'idle' }, // launcher auto-update
  version: '', // friend uuid with the message pane open
  accountMenu: false, // the top-right account dropdown is open
  defaultSkin: null, // Minecraft's Steve skin as a data URL, for offline players
  badges: null, // data/badges.json: ranks and special badges
  news: null, // data/news.json: the Home page's "What's new" cards (null: the built-in list)
  skinHeights: {}, // skin url -> 64, or 32 for old single-layer skins
  browse: {
    type: 'mod', query: '', target: null, results: null, total: 0, loading: false, busy: new Set(), done: new Set(),
    // Browse > PvP Styles: the catalogue (main process, pvpstyles.js), the open style and the style search
    pvp: { data: null, loading: false, error: null, style: null, query: '', enter: false, bulk: false },
  },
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

let bellSeenAt = 0; // notices newer than this were unread when the bell last opened
let bellShown = 0; // unread count the bell badge last showed
const liveToasts = new Map(); // message -> its toast on screen, so repeats stack up as "x2" instead of piling up

/** What a toast is about: Social notifications get a face, a title and somewhere to go when clicked. */
function toastMeta(message, kind, sound) {
  const n = window.StellarSocial.takeNotify(message);
  const who = n?.who;
  const social = {
    friend_online: ['online', 'is now online', 'friend', 'chat'],
    friend_request: ['request', 'sent you a friend request', 'request', 'friends'],
    friend_accepted: ['online', 'accepted your friend request', 'friend', 'chat'],
    party_invite: ['party', 'invited you to their party', 'request', 'friends'],
    party_joined: ['party', 'joined your party', 'friend', 'friends'],
    party_kicked: ['party', 'removed you from the party', null, 'friends'],
    party_warp: ['party', `wants your party on ${n?.server || 'a server'}`, null, 'friends'],
    party_left: ['party', 'left your party', null, 'friends'],
    server_invite: ['party', `invited you to play on ${n?.server || 'their server'}`, 'request', 'chat'],
    join_request: ['request', 'wants to join you', 'request', 'chat'],
    dm: ['message', n?.text, 'message', 'chat'],
  }[n?.kind];
  if (social && who) {
    const [icon, body, snd, go] = social;
    return { icon, who, title: who.name, body: body || message, sound: snd || sound || 'notify', action: go === 'chat' ? `chat:${who.uuid}` : go };
  }
  return { icon: kind === 'error' ? 'error' : 'star', who: null, title: '', body: message, sound: sound || (kind === 'error' ? 'error' : 'notify'), action: null };
}

function toastIcon(meta, kind) {
  const S = window.StellarSocial;
  if (meta.who) return `<div class="toast-face">${personTile(meta.who.name)}<i class="toast-chip">${S.ICON[meta.icon] || ''}</i></div>`;
  return `<div class="toast-icon ${kind}">${kind === 'error' ? S.ICON.error : S.ICON.online}</div>`;
}

function toast(message, kind = '', sound = null) {
  const S = window.StellarSocial;
  const meta = toastMeta(message, kind, sound);
  const same = liveToasts.get(message);
  const live = same?.el.isConnected && !same.el.classList.contains('leaving') ? same : null;
  const recent = notices[0]?.message === message && Date.now() - notices[0].at < 3000 ? notices[0] : null;
  if (live || recent) {
    // A repeat while the first is still up (or just went): count it there and in the bell, no new popup or sound.
    const n = recent || notices.find((x) => x.message === message);
    if (n) {
      n.count = (n.count || 1) + 1;
      n.at = Date.now();
    }
    live?.again();
    renderBell();
    return;
  }
  notices.unshift({ message, kind, at: Date.now(), icon: meta.icon, title: meta.title, body: meta.body, who: meta.who?.name || '' });
  notices.length = Math.min(notices.length, 30);
  unread++;
  renderBell();
  // Do not disturb: it still lands in the bell, but nothing pops up or plays (errors you caused still show).
  if (Fx.prefs().dnd && kind !== 'error') return;

  const host = document.getElementById('toasts');
  S.ping(meta.sound, kind === 'error' ? 'error' : 'notify');
  S.replay(document.getElementById('bell'), 'ring');

  const life = kind === 'error' ? 7000 : meta.who ? 6000 : 4500;
  const el = document.createElement('div');
  el.className = `toast sx ${kind} t-${meta.icon}${meta.action ? ' is-action' : ''}`;
  el.style.setProperty('--life', `${life}ms`);
  el.innerHTML = `${toastIcon(meta, kind)}
    <div class="toast-copy">${meta.title ? `<b>${esc(meta.title)}</b>` : ''}<span>${esc(meta.body)}</span></div>
    <span class="toast-count" hidden></span>
    <button class="toast-x" aria-label="Dismiss" data-sound="close">${ICONS.x}</button>
    <i class="toast-bar"></i>`;

  let left = life;
  let started = 0;
  let timer = 0;
  let count = 1;
  const run = () => {
    clearTimeout(timer);
    started = performance.now();
    timer = setTimeout(() => dismiss(), left);
  };
  const pause = () => {
    clearTimeout(timer);
    left = Math.max(800, left - (performance.now() - started));
  };
  const dismiss = (fling = false) => {
    if (el.classList.contains('leaving')) return;
    clearTimeout(timer);
    if (liveToasts.get(message)?.el === el) liveToasts.delete(message);
    el.classList.add('leaving');
    if (fling) el.classList.add('flung');
    if (!Fx.motionOn()) return el.remove();
    // Slide out, then fold the gap so the rest of the stack glides down.
    setTimeout(() => {
      const h = el.offsetHeight;
      el.animate([{ height: `${h}px`, marginTop: '0px' }, { height: '0px', marginTop: '-8px', paddingTop: '0px', paddingBottom: '0px' }], { duration: 200, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' }).onfinish = () => el.remove();
    }, 220);
  };
  const again = () => {
    count++;
    const c = el.querySelector('.toast-count');
    c.hidden = false;
    c.textContent = `x${count}`;
    S.replay(c, 'bump');
    left = life;
    const bar = el.querySelector('.toast-bar');
    bar.style.animation = 'none';
    void bar.offsetWidth;
    bar.style.animation = '';
    if (!el.matches(':hover')) run();
  };
  liveToasts.set(message, { el, again });

  el.addEventListener('pointerenter', pause);
  el.addEventListener('pointerleave', () => {
    if (!el.classList.contains('leaving')) run();
  });
  el.querySelector('.toast-x').addEventListener('click', (e) => {
    e.stopPropagation();
    dismiss();
  });
  // Swipe right to throw it away; a plain click goes where it's about.
  let drag = null;
  el.addEventListener('pointerdown', (e) => {
    if (e.button !== 0 || e.target.closest('.toast-x')) return;
    drag = { x: e.clientX, dx: 0 };
    el.setPointerCapture(e.pointerId);
  });
  el.addEventListener('pointermove', (e) => {
    if (!drag) return;
    drag.dx = Math.max(0, e.clientX - drag.x);
    if (drag.dx > 4) el.classList.add('dragging');
    el.style.transform = drag.dx > 4 ? `translateX(${drag.dx}px)` : '';
    el.style.opacity = drag.dx > 4 ? String(Math.max(0.2, 1 - drag.dx / 220)) : '';
  });
  el.addEventListener('pointerup', () => {
    if (!drag) return;
    const { dx } = drag;
    drag = null;
    el.classList.remove('dragging');
    if (dx > 70) {
      Fx.play('close');
      return dismiss(true);
    }
    el.style.transform = '';
    el.style.opacity = '';
    if (dx > 4 || !meta.action) return;
    if (meta.action.startsWith('chat:')) state.socialSelected = meta.action.slice(5);
    dismiss();
    go('friends');
    document.getElementById('social-dm')?.focus();
  });

  host.append(el);
  // Four at a time: the oldest makes room.
  const showing = [...host.querySelectorAll('.toast:not(.leaving)')];
  if (showing.length > 4) showing[0].dispatchEvent(new CustomEvent('toast-dismiss'));
  el.addEventListener('toast-dismiss', () => dismiss());
  run();
}

function renderBell() {
  const S = window.StellarSocial;
  const dot = document.querySelector('.bell-dot');
  if (dot) {
    dot.hidden = unread === 0;
    dot.textContent = unread > 9 ? '9+' : String(unread || '');
    dot.classList.add('bell-count');
    if (unread > bellShown) S.replay(dot, 'bump');
    bellShown = unread;
  }
  const menu = document.getElementById('bell-menu');
  if (!menu || menu.hidden) return;
  const dnd = !!Fx.prefs().dnd;
  const fresh = notices.filter((n) => n.at > bellSeenAt);
  const item = (n, i) => {
    const face = n.who ? personTile(n.who) : `<div class="bell-glyph ${n.kind}">${n.kind === 'error' ? S.ICON.error : S.ICON.online}</div>`;
    const isNew = Date.now() - n.at < 700 ? ' is-new' : '';
    return `<div class="bell-item t-${n.icon} ${n.kind}${n.at > bellSeenAt ? ' unread' : ''}${isNew}" style="--i:${Math.min(i, 8)}">
      <div class="bell-face">${face}${n.who && S.ICON[n.icon] ? `<i class="toast-chip">${S.ICON[n.icon]}</i>` : ''}</div>
      <div class="bell-copy">${n.title ? `<b>${esc(n.title)}</b> ` : ''}<span>${esc(n.title ? n.body : n.message)}</span>${n.count > 1 ? ` <span class="toast-count">x${n.count}</span>` : ''}</div>
      <span class="when">${esc(timeAgo(n.at).replace(/^Played /, ''))}</span></div>`;
  };
  const older = notices.slice(fresh.length);
  menu.innerHTML = `<div class="bell-head"><span>Notifications</span>
      <span class="bell-tools"><span class="bell-dnd-label">Do not disturb</span><button class="switch switch-sm ${dnd ? 'on' : ''}" role="switch" aria-checked="${dnd}" aria-label="Do not disturb" title="Keep notifications in here without popups or sounds" data-pref="dnd"></button>
      ${notices.length ? '<button class="btn btn-sm" data-action="bell-clear">Clear</button>' : ''}</span></div>${
    notices.length
      ? `${fresh.length ? `<div class="bell-label">New</div>${fresh.map(item).join('')}` : ''}${older.length ? `<div class="bell-label">Earlier</div>${older.map((n, i) => item(n, i + fresh.length)).join('')}` : ''}`
      : `<div class="bell-empty"><div class="pane-orbit" aria-hidden="true"><i></i></div><p>All quiet out here.</p></div>`
  }`;
}

function toggleBell(force) {
  const menu = document.getElementById('bell-menu');
  const closing = menu.classList.contains('bell-leave');
  const open = force ?? (menu.hidden || closing);
  const wasOpen = !menu.hidden && !closing;
  document.getElementById('bell').setAttribute('aria-expanded', String(open));
  if (open) {
    clearTimeout(menu.__closing);
    menu.classList.remove('bell-leave');
    menu.hidden = false;
    if (!wasOpen) window.StellarSocial.replay(menu, 'bell-enter');
    unread = 0;
    renderBell();
    // Highlight what was new this time; next time it counts as seen.
    bellSeenAt = Date.now();
  } else if (!menu.hidden) {
    if (!Fx.motionOn()) {
      menu.hidden = true;
      return;
    }
    menu.classList.add('bell-leave');
    clearTimeout(menu.__closing);
    menu.__closing = setTimeout(() => {
      menu.hidden = true;
      menu.classList.remove('bell-leave');
    }, 150);
  }
}

/** A stable hue for a name, between electric blue and cosmic purple. Stellar's own instance is brand purple. */
function tileHue(name) {
  let hash = 0;
  for (const ch of String(name || '')) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  return 200 + (hash % 80);
}

function tileStyle(name) {
  const hue = tileHue(name);
  return `background: linear-gradient(135deg, hsl(${hue} 85% 62%), hsl(${hue + 30} 80% 45%))`;
}

function initials(name) {
  const words = String(name || '?').trim().split(/\s+/).filter(Boolean);
  const text = words.length > 1 ? words[0][0] + words[1][0] : (words[0] || '?').slice(0, 2);
  return esc(text.toUpperCase());
}

function tileHtml(inst, large = false) {
  const cls = `tile${large ? ' tile-lg' : ''}`;
  // A picture picked in the profile's Settings (a small data: URL kept in instance.json).
  if (inst.icon && /^data:image\/(png|jpeg|webp);base64,/.test(inst.icon)) return `<img class="${cls}" src="${esc(inst.icon)}" alt="" decoding="async">`;
  if (inst.stellar) return `<img class="${cls} tile-logo" src="logo.png" alt="">`;
  const icon = inst.modpack?.icon;
  if (icon && /^https:\/\//.test(icon)) return `<img class="${cls}" src="${esc(icon)}" alt="" decoding="async">`;
  return `<div class="${cls}" style="${tileStyle(inst.name)}">${initials(inst.name)}</div>`;
}

function formatCount(n) {
  n = Number(n) || 0;
  const short = (v, unit) => `${v >= 100 ? Math.round(v) : v.toFixed(1).replace(/\.0$/, '')}${unit}`;
  if (n >= 1e9) return short(n / 1e9, 'B');
  if (n >= 1e6) return short(n / 1e6, 'M');
  if (n >= 1e3) return short(n / 1e3, 'K');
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

// The sidebar's pages, their order and which are shown come from Settings > Appearance (parts/look.js).
const Look = window.StellarLook;

function go(view, instanceId = null) {
  const changed = state.view !== view || state.instanceId !== instanceId;
  const from = state.view;
  state.view = view;
  state.instanceId = instanceId;
  render();
  if (changed) Shell.enterView(document.getElementById('view'), from, view);
  // A new page starts at the top straight away (the page scrolls smoothly otherwise, which would
  // show the new page scrolled down to where the last one was, gliding up).
  document.getElementById('view').scrollTo({ top: 0, behavior: 'instant' });
  if (view === 'instance') {
    loadMods(instanceId);
    loadAddon(instanceId);
    if (state.modTab[instanceId] === 'opt') loadOptimizations(instanceId);
  }
  if (view === 'browse' && !state.browse.results) runSearch();
}

// Settings > Appearance: a change redraws the page it affects; what was saved is the settings from now on.
Look.onChange(() => render());
Look.onSaved((saved) => (state.settings = saved));
Look.onError((err) => toast(cleanError(err), 'error'));

// The title-bar update pill. Rebuilt only when its state changes, so its entrance doesn't replay on every render.
function renderUpdate() {
  const u = state.update;
  const el = document.getElementById('update');
  const key = ['ready', 'waiting', 'restarting', 'downloading'].includes(u.status) ? `${u.status}:${u.version || ''}` : '';
  if (el.dataset.key === key) {
    if (u.status === 'downloading') {
      const bar = el.querySelector('.bar > div');
      if (bar) bar.style.width = `${u.percent || 0}%`;
    }
    return;
  }
  el.dataset.key = key;
  if (u.status === 'restarting' || u.status === 'ready') {
    el.innerHTML = `<div class="update-pill ready pill-in" role="status">${ICONS.download}<span>Updating to ${esc(u.version)}<br><b>Restarting…</b></span></div>`;
  } else if (u.status === 'waiting') {
    el.innerHTML = `<div class="update-pill ready pill-in" role="status">${ICONS.download}<span>Update ${esc(u.version)} ready<br><b>Restarts after your game</b></span></div>`;
  } else if (u.status === 'downloading') {
    el.innerHTML = `<div class="update-pill pill-in" role="progressbar" aria-label="Downloading update"><span>Downloading update ${esc(u.version || '')}</span><div class="bar"><div style="width:${u.percent || 0}%"></div></div></div>`;
  } else {
    el.innerHTML = '';
  }
}

function navButton(id, label, current) {
  // Icons only (Settings > Appearance > Sidebar style): the name shows when you point at it.
  const tip = Look.get().sidebar === 'icons' ? ` title="${label}"` : '';
  return `<button class="nav-item" data-nav="${id}" ${current === id ? 'aria-current="page"' : ''} aria-label="${label}"${tip}>${current === id ? I[`${id}-on`] || ICONS[id] : ICONS[id]}<span class="nav-label">${label}</span>${id === 'friends' ? socialBadge() : ''}</button>`;
}

function renderNav() {
  renderUpdate();
  const current = state.view === 'instance' ? 'library' : state.view;
  // Your order, without the pages you hid (Settings > Appearance > Sidebar pages).
  const pages = Look.navPages();
  Shell.setOrder(pages.map(([id]) => id));
  document.getElementById('nav').innerHTML = pages.map(([id, label]) => navButton(id, label, current)).join('');
  document.getElementById('nav-foot').innerHTML = navButton('settings', 'Settings', current);
  // One highlight for the whole rail: it glides (and stretches a little) from the last page's button
  // to this one, down to Settings too. A dot on Settings means unsaved settings.
  Shell.placeNav(current, Shell.settingsDirty());
  renderAccountChip();
  renderSocialPane();
}

// ---------- account (top right) ----------

/** Who plays when you press Play: the active Microsoft account, or the offline name in developer mode. */
function player() {
  const a = state.auth.account;
  if (a) return { name: a.name, skin: a.skin, slim: a.slim, cape: a.cape, sub: 'Microsoft account' };
  const name = state.settings?.username || 'Player';
  // An offline name that belongs to a Java account wears that account's skin (looked up once, see offlineLook).
  const look = offlineLook(name) || {};
  return { name, skin: look.skin || null, slim: Boolean(look.slim), cape: look.cape || null, sub: canPlayOffline() ? 'Offline · developer' : 'Not signed in' };
}

/** The skin of an offline name from Mojang, or null; asks once per name and redraws when the answer comes. */
const offlineLooks = {};
function offlineLook(name) {
  const key = String(name).toLowerCase();
  if (!(key in offlineLooks)) {
    offlineLooks[key] = null;
    api.auth.lookupSkin(name).then((look) => {
      if (!look?.skin) return;
      offlineLooks[key] = look;
      checkSkinHeight();
      render();
    }).catch(() => {});
  }
  return offlineLooks[key];
}

/** The skin texture to draw for someone: their own from Minecraft's skin server, else the default Steve. */
function skinUrl(who) {
  // Mojang gives http:// addresses; the texture server serves the same file over https, which the page allows.
  if (who.skin && /^https?:\/\/textures\.minecraft\.net\//.test(who.skin)) return who.skin.replace(/^http:/, 'https:').replace(/[()'"\\]/g, '');
  return state.defaultSkin;
}

const CHEVRON = I.chevron.replace('class="ph"', 'class="ph chev"');

function renderAccountChip() {
  const el = document.getElementById('account-chip');
  if (!el) return;
  const S = window.StellarSocial;
  const p = player();
  const accounts = state.auth.accounts || [];
  const active = state.auth.account;
  // Switching accounts flips the face on the chip.
  if (S.changed('account', p.name)) S.mark('swap');
  const swap = S.moment('swap', 700, 'swapping');
  const so = state.social;
  const presence = so.status === 'online' ? 'online' : so.status === 'connecting' ? 'connecting' : 'offline';
  const presenceText = { online: 'Online on Stellar', connecting: 'Connecting to Stellar…', offline: so.status === 'not_configured' ? 'Social not live yet' : so.status === 'disabled' ? 'Social is off' : 'Social offline' }[presence];
  let i = 0;
  const row = (html) => html.replace('class="menu-row', `style="--i:${i++}" class="menu-row`);
  const rows = accounts
    .map((a) => {
      const on = active && a.id === active.id;
      return row(`<button class="menu-row acct-row${on ? ' is-on' : ''}" role="menuitem" ${on ? 'aria-current="true"' : `data-switch-account="${esc(a.id)}" title="Switch to ${esc(a.name)}"`}>${avatar(a, 26)}<span class="grow">${esc(a.name)}</span>${on ? `<span class="acct-active">${ICONS.check}</span>` : `<span class="acct-swap">${S.ICON.swap}</span>`}</button>`);
    })
    .join('');
  // Offline play (developer mode, or no Microsoft sign-in set up) goes by the name from Settings;
  // everyone else has no account to show until they sign in, and no offline name to change.
  const offlineName = !active && (canPlayOffline() || !state.auth.configured);
  const offlineRow = offlineName ? row(`<div class="menu-row is-static acct-row is-on">${avatar({ name: p.name, skin: p.skin }, 26)}<span class="grow">${esc(p.name)} <span class="faint">offline</span></span><span class="acct-active">${ICONS.check}</span></div>`) : '';
  const open = state.accountMenu;
  const enter = S.moment('acct-open', 600, 'menu-enter');
  const menu = open
    ? `<div class="account-menu${enter.cls}" role="menu" style="${enter.style}">
        <div class="acct-card">
          <div class="acct-face is-${presence}">${avatar({ name: p.name, skin: p.skin }, 40)}<i class="chip-dot"></i></div>
          <div class="grow"><div class="acct-name">${badgeIcons({ id: active?.id, name: p.name })}${esc(p.name)}</div>
            ${rankLine(p)}
            <div class="acct-sub"><i class="acct-led is-${presence}"></i>${esc(presenceText)}</div></div>
        </div>
        <div class="menu-head">${accounts.length > 1 ? 'Switch account' : 'Account'}</div>
        ${rows}${offlineRow}
        <div class="menu-sep"></div>
        ${state.auth.configured ? row(`<button class="menu-row" role="menuitem" data-action="add-account"><span class="acct-ico">${MS_LOGO}</span><span class="grow">Add Microsoft account</span></button>`) : ''}
        ${accounts.length ? row(`<button class="menu-row" role="menuitem" data-action="account-menu"><span class="acct-ico">${S.ICON.user}</span><span class="grow">Manage accounts</span></button>`) : ''}
        ${offlineName ? row(`<button class="menu-row" role="menuitem" data-action="offline-name"><span class="acct-ico">${S.ICON.pen}</span><span class="grow">Change offline name</span></button>`) : ''}
      </div>`
    : '';
  S.setHtml(el, `
    <button class="account-chip${swap.cls}" style="${swap.style}" data-action="account-chip" aria-haspopup="menu" aria-expanded="${open}" aria-label="Account: ${esc(p.name)}" data-sound="${open ? 'close' : 'open'}">
      <span class="chip-face is-${presence}">${avatar({ name: p.name, skin: p.skin }, 26)}<i class="chip-dot"></i></span>
      <span class="chip-text"><span class="account-name">${esc(p.name)}</span><span class="account-sub">${esc(p.sub)}</span></span>
      ${CHEVRON}
    </button>${menu}`);
}

/** "Developer · Founder, Developer" under Playing as, for players with a rank or badges. */
function rankLine(p) {
  const b = badgesOf({ id: state.auth.account?.id, name: p.name });
  if (b.rank === 'member' && !b.badges.length) return '';
  const extra = b.badges.length ? ` · ${b.badges.map((x) => esc(BADGE_NAMES[x])).join(', ')}` : '';
  // The star itself sits next to the name in the account card above.
  return `<div class="menu-rank"><span style="color:${b.color}">${esc(b.rankLabel)}</span>${extra}</div>`;
}

function setAccountMenu(open) {
  if (state.accountMenu === open) return;
  state.accountMenu = open;
  const menu = document.querySelector('#account-chip .account-menu');
  if (open) window.StellarSocial.mark('acct-open');
  else if (menu && Fx.motionOn()) {
    // Fold away first, then drop it from the page.
    menu.classList.add('menu-leave');
    document.querySelector('#account-chip .account-chip')?.setAttribute('aria-expanded', 'false');
    setTimeout(() => {
      if (!state.accountMenu) renderAccountChip();
    }, 140);
    return;
  }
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

/** Built-in "What's new" cards, shown until (or unless) data/news.json arrives from GitHub. */
const BUNDLED_NEWS = [
  { tag: 'Store', title: 'The Winter Festival is here', text: `${SHOP_ITEMS.length} cosmetics in the new Stellar Store: 3D hats, wings, pets and auras, plus ${SHOP_ITEMS.filter((it) => it.festive).length} holiday items.`, art: 'shop/pictures/winter_aurora.png', action: 'news-store', cta: 'Open the Store' },
  { tag: 'Cosmetics', title: '21 new picture capes', text: 'Koi, Fuji, Abyss, Polar Sky, Holiday Kitten and more. Try them on in Cosmetics, here or in game.', art: 'news-capes.png', action: 'news-capes', cta: 'Try them on' },
  { tag: 'Launcher', title: 'Resource packs and shaders', text: 'Browse finds packs and shaders that fit your instance. Iris installs itself.', icon: 'browse', action: 'news-shaders', cta: 'Browse shaders' },
  { tag: 'Practice', title: 'Stellar Orbit is the new Combat Hub', text: '32 editable kits, four arenas, a sparring bot that wears your skin, an ice boat circuit and a parkour climb. Press Practice.', art: 'img/practice/orbit-hub.jpg', action: 'news-practice', cta: 'Open Stellar Orbit' },
];

function recentCard(inst, i = 0) {
  const status = statusOf(inst.id);
  const action =
    status === 'running'
      ? `<button class="play-fab stop" data-kill="${esc(inst.id)}" aria-label="Stop ${esc(inst.name)}">${ICONS.stop}</button>`
      : `<button class="play-fab" data-play="${esc(inst.id)}" aria-label="Play ${esc(inst.name)}" ${status === 'installing' ? 'disabled' : ''}>${ICONS.play}</button>`;
  const cls = `recent-card${i === 0 && inst.lastPlayed ? ' is-latest' : ''}${status === 'running' ? ' is-live' : status === 'installing' ? ' is-busy' : ''}`;
  return `
    <div class="${cls}" role="button" tabindex="0" data-open="${esc(inst.id)}" style="--i:${i}">
      <div class="recent-art" style="${artStyle(inst)}">${tileHtml(inst)}</div>
      <div class="recent-body">
        <div class="card-name">${esc(inst.name)}</div>
        <div class="card-meta">${status === 'running' ? '<span class="live-dot"></span>Running' : status === 'installing' ? 'Installing…' : esc(timeAgo(inst.lastPlayed))}</div>
      </div>
      ${action}
    </div>`;
}

/** A soft colour wash behind an instance tile, picked from its name so it stays the same. */
function artStyle(inst) {
  if (inst.stellar) return 'background: radial-gradient(120% 140% at 0% 0%, rgba(139,92,246,0.55), transparent 60%), radial-gradient(120% 140% at 100% 100%, rgba(34,211,238,0.35), transparent 60%), #12101f';
  let hash = 0;
  for (const ch of inst.name) hash = (hash * 31 + ch.charCodeAt(0)) >>> 0;
  const hue = 190 + (hash % 110);
  return `background: radial-gradient(120% 140% at 0% 0%, hsl(${hue} 70% 45% / 0.5), transparent 60%), radial-gradient(120% 140% at 100% 100%, hsl(${hue + 40} 70% 50% / 0.3), transparent 60%), #11111b`;
}

const NEWS_ART = {
  browse: 'radial-gradient(80% 120% at 85% 10%, rgba(34,211,238,0.55), transparent 60%), radial-gradient(90% 120% at 10% 100%, rgba(59,130,246,0.45), transparent 60%), #0d1222',
  settings: 'radial-gradient(80% 120% at 85% 10%, rgba(167,139,250,0.55), transparent 60%), radial-gradient(90% 120% at 10% 100%, rgba(99,102,241,0.4), transparent 60%), #120f22',
  swords: 'radial-gradient(80% 120% at 85% 10%, rgba(244,114,182,0.45), transparent 60%), radial-gradient(90% 120% at 10% 100%, rgba(139,92,246,0.45), transparent 60%), #160e20',
};

function newsCard(n, i) {
  const art = n.art
    ? `<img src="${esc(n.art)}" alt="">`
    : `<div class="news-glyph">${ICONS[n.icon] || ''}</div>`;
  const attrs = n.action
    ? `role="button" tabindex="0" data-action="${esc(n.action)}"`
    : n.url
      ? `role="link" tabindex="0" data-action="news-link" data-url="${esc(n.url)}"`
      : '';
  return `
    <article class="news-card ${n.action || n.url ? 'is-link' : ''}" ${attrs} style="--i:${i}">
      <div class="news-art" style="${n.art ? '' : `background:${NEWS_ART[n.icon] || NEWS_ART.settings}`}">${art}<span class="news-tag">${esc(n.tag)}</span></div>
      <div class="news-body">
        <div class="news-title">${esc(n.title)}</div>
        <div class="news-text">${esc(n.text)}</div>
        ${n.cta ? `<span class="news-go">${esc(n.cta)}${ICONS.back}</span>` : ''}
      </div>
    </article>`;
}

// ---------- sign-in gate ----------

const MS_LOGO =
  '<svg viewBox="0 0 21 21" aria-hidden="true"><rect x="1" y="1" width="9" height="9" fill="#f25022"/><rect x="11" y="1" width="9" height="9" fill="#7fba00"/><rect x="1" y="11" width="9" height="9" fill="#00a4ef"/><rect x="11" y="11" width="9" height="9" fill="#ffb900"/></svg>';

/**
 * May this PC play without a Microsoft account? Running from source, developer mode or the developer
 * switch (main/devmode.js offlinePlay).
 */
function canPlayOffline() {
  return Boolean(state.auth.offline);
}

/** Pressing Play needs a Microsoft account first (players without the developer switch). */
function needsSignIn() {
  return Boolean(state.auth.configured && !state.auth.account && !canPlayOffline());
}

/** Shows the sign-in card; what to launch afterwards is remembered in state.pendingPlay. */
function openGate() {
  state.gateOpen = true;
  state.signInError = null;
  setAccountMenu(false);
  renderGate();
}

function closeGate() {
  if (!state.gateOpen) return;
  state.gateOpen = false;
  state.pendingPlay = null;
  renderGate();
  render();
}

/** After a successful sign-in: close the card and start whatever Play was pressed for. */
function resumePendingPlay() {
  const pending = state.pendingPlay;
  state.pendingPlay = null;
  state.gateOpen = false;
  renderGate();
  render();
  if (pending?.stellar) playStellar(pending.options);
  else if (pending) play(pending.id, pending.options);
}

const LOCK_ICON = I.lock;

function renderGate() {
  const gate = document.getElementById('gate');
  const needed = state.gateOpen && state.auth.configured && !state.auth.account;
  document.querySelector('.shell').inert = needed;
  const show = Shell.gateState(gate, needed, {
    success: Boolean(state.auth.account),
    onHidden: () => document.querySelector('.hero-logo-slot')?.append(heroLogo()),
  });
  if (!show) return;
  // Rebuilt only when what it shows changes; every other render leaves it (and its motion) alone.
  const key = JSON.stringify([state.signingIn, state.signInError, canPlayOffline()]);
  if (gate.dataset.key === key) return;
  const newError = state.signInError && gate.dataset.err !== state.signInError;
  gate.dataset.key = key;
  gate.dataset.err = state.signInError || '';
  gate.innerHTML = `
    <div class="gate-sky" aria-hidden="true"><i class="gate-orbit o1"><b></b></i><i class="gate-orbit o2"><b></b></i></div>
    <div class="gate-card${state.signingIn ? ' busy' : ''}${newError ? ' shake' : ''}" role="dialog" aria-modal="true" aria-labelledby="gate-title">
      <div class="gate-logo-3d"></div>
      <img src="wordmark.png" alt="Stellar" class="gate-wordmark">
      <div class="tagline" id="gate-title">Light Years Ahead.</div>
      <p class="muted">Sign in with the Microsoft account you play Minecraft on.<br>You'll need one that owns Minecraft: Java Edition.</p>
      <ol class="gate-steps" aria-label="How signing in works">
        <li class="${state.signingIn ? 'now' : ''}"><b>1</b>Sign in on Microsoft's page</li>
        <li><b>2</b>We check you own Java Edition</li>
        <li><b>3</b>Play</li>
      </ol>
      <button class="btn btn-ms btn-lg gate-go" data-action="sign-in" ${state.signingIn ? 'disabled aria-busy="true"' : ''}>
        ${state.signingIn ? '<span class="gate-spin" aria-hidden="true"></span>' : MS_LOGO}<span>${state.signingIn ? 'Waiting for Microsoft…' : state.signInError ? 'Try again' : 'Sign in with Microsoft'}</span>
      </button>
      ${state.signInError ? `<div class="error-box" role="alert">${esc(state.signInError)}</div>` : ''}
      <div class="gate-trust">${LOCK_ICON}<span>Stellar never sees your password.</span></div>
      ${canPlayOffline() ? `<button class="btn btn-quiet" data-action="dev-offline">Play offline instead (developer)</button>` : ''}
      <button class="btn btn-quiet" data-action="gate-close">Not now</button>
    </div>`;
  gate.querySelector('.gate-logo-3d').append(heroLogo());
  if (newError) Fx.play('error');
  if (!state.signingIn) gate.querySelector('.gate-go')?.focus({ preventScroll: true });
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
  if (state.auth.account && state.gateOpen) {
    resumePendingPlay();
    return;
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
          (a, i) => `
        <div class="account-row ${active && a.id === active.id ? 'is-active' : ''}" style="--i:${i}">
          ${avatar(a, 36)}
          <div class="grow"><div class="account-name">${badgeIcons(a)}${esc(a.name)}</div>
            <div class="account-sub">${active && a.id === active.id ? '<span class="acct-pill">Playing</span>' : 'Signed in'}</div></div>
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
  try {
    state.auth = await api.auth.switch(id);
  } catch (err) {
    // e.g. the account was signed out meanwhile: show the list as it is now
    toast(cleanError(err), 'error');
    await refreshAuth();
  }
  render();
  openAccountMenu();
}

async function removeAccount(id) {
  try {
    await api.auth.logout(id);
  } catch (err) {
    toast(cleanError(err), 'error');
  }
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
  const Br = window.StellarBrowse;
  const status = statusOf(inst.id);
  const p = state.progress[inst.id];
  const badge =
    status === 'running'
      ? '<span class="badge running lib-live">Running</span>'
      : status === 'installing'
        ? `<span class="badge installing">${esc(p?.stage || 'Installing')}</span>`
        : `<span class="faint lib-when">${esc(timeAgo(inst.lastPlayed))}</span>`;
  const fab =
    status === 'running'
      ? `<button class="play-fab stop" data-kill="${esc(inst.id)}" aria-label="Stop ${esc(inst.name)}">${ICONS.stop}</button>`
      : `<button class="play-fab" data-play="${esc(inst.id)}" aria-label="Play ${esc(inst.name)}" ${status === 'installing' ? 'disabled' : ''}>${ICONS.play}</button>`;
  const hue = inst.stellar ? 262 : tileHue(inst.name);
  const hidden = Br && !Br.libMatches(inst.name) ? ' is-filtered' : '';
  return `
    <div class="card panel lib-card is-${status}${inst.stellar ? ' is-stellar' : ''}${hidden}" role="button" tabindex="0" data-open="${esc(inst.id)}"
      data-name="${esc(String(inst.name).toLowerCase())}" data-played="${Number(inst.lastPlayed || inst.created || 0)}" data-ver="${esc(inst.mcVersion)}" style="--hue:${hue}">
      <div class="lib-art" aria-hidden="true"><i class="lib-orbit"></i></div>
      <div class="row lib-id">
        <div class="lib-tile">${tileHtml(inst)}</div>
        <div class="lib-text">
          <div class="card-name">${esc(inst.name)}</div>
          <div class="card-meta">${esc(loaderLabel(inst))}${inst.modpack ? ' · Modpack' : ''}${inst.addStellar ? ' · Stellar' : ''}</div>
        </div>
      </div>
      <div class="card-foot">${badge}${fab}</div>
      ${status === 'installing' ? '<div class="lib-bar" aria-hidden="true"></div>' : ''}
    </div>`;
}

// ---------- launch target (the instance the big Launch button starts) ----------

// Launch always starts Stellar Client, on every PC: other instances are started from Library or
// Jump back in, never from this button.
try {
  localStorage.removeItem('stellar.launchTarget'); // launchers before 0.10.1 remembered another pick here
} catch {
  // storage unavailable
}

function launchTarget() {
  return state.instances.find((i) => i.stellar) || null;
}

/** The Minecraft version Stellar Client runs on: its profile's, else what the launcher knows the mod needs. */
function stellarVersion() {
  return state.instances.find((i) => i.stellar)?.mcVersion || state.stellarVersion || '26.3';
}

/**
 * With "Join servers on other versions" on, Stellar joins servers from 1.21 up to its own version through
 * ViaFabricPlus, which the launcher installs next to it (viafabricplus.js). Off by default. The short line for
 * that, and its tooltip.
 */
const viaOn = (inst) => Boolean(inst && inst.viaFabricPlus === true);
function joinsText(mcVersion) {
  return `Joins 1.21\u2013${mcVersion} servers`;
}
function joinsTip(mcVersion) {
  return `Stellar runs on Minecraft ${mcVersion} and joins servers on any version from 1.21 to ${mcVersion}, with every Stellar feature, through ViaFabricPlus ("Join servers on other versions" on this instance\u2019s page). In game, Auto finds each server\u2019s version; pick one under Edit on the server list or Server Version in the Stellar menu.`;
}

/**
 * What Launch starts: always Stellar Client. The button opens the Minecraft version picker: every version
 * Stellar is made for, each with its own Stellar jar; versions without one yet show as "Coming soon".
 */
function launchPicker(target) {
  const meta = target ? loaderLabel(target) : `Fabric · ${stellarVersion()}`;
  const busy = Boolean(target && statusOf(target.id) !== 'idle') || Boolean(state.switchingTo);
  const open = Boolean(state.pickerOpen) && !busy;
  return `<div class="picker-wrap">
      <button class="version-pick" data-action="picker" aria-haspopup="listbox" aria-expanded="${open}" aria-label="Stellar Client, Minecraft ${esc(stellarVersion())}. Choose the Minecraft version" title="Choose the Minecraft version"${busy ? ' disabled' : ''}>
        <span class="vp-text"><span class="vp-name">Stellar Client</span><span class="vp-meta">${esc(meta)}</span></span>${CHEVRON}
      </button>
      ${open ? versionMenu() : ''}
    </div>`;
}

/** The version picker's list: 26.x first, then 1.21.x, newest first; the one in use is ticked. */
function versionMenu() {
  const info = state.stellarVersions;
  const head = '<div class="menu-head">Minecraft version</div>';
  if (!info) return `<div class="picker-menu" role="listbox" aria-label="Minecraft version">${head}<div class="menu-row is-static"><span class="spinner"></span><span class="menu-sub">Loading versions…</span></div></div>`;
  const current = stellarVersion();
  const row = (v) => {
    const on = v.version === current;
    const soon = !v.available && !on;
    const sub = on ? 'In use' : soon ? 'Coming soon' : 'Ready to switch';
    return `<button class="menu-row${soon ? ' is-soon' : ''}" role="option" aria-checked="${on}" data-stellar-version="${esc(v.version)}"${soon ? ' disabled aria-disabled="true"' : ''}>
        <span class="grow"><span class="menu-title">Minecraft ${esc(v.version)}</span><span class="menu-sub">${sub}</span></span>${on ? ICONS.check : ''}
      </button>`;
  };
  const groups = [
    ['26.x', info.versions.filter((v) => !v.version.startsWith('1.'))],
    ['1.21.x', info.versions.filter((v) => v.version.startsWith('1.'))],
  ];
  return `<div class="picker-menu" role="listbox" aria-label="Minecraft version">
      ${groups.map(([name, list], i) => `${i ? '<div class="menu-sep"></div>' : ''}<div class="menu-head">Minecraft ${name}</div>${list.map(row).join('')}`).join('')}
      <div class="menu-sep"></div>
      <div class="picker-note">${info.offline ? 'Offline: only versions already downloaded can be picked. ' : ''}A world opened in a newer Minecraft version can't be opened in an older one again.</div>
    </div>`;
}

/** Loads the picker's list (from this PC and GitHub's releases) and shows it. */
async function loadStellarVersions() {
  try {
    state.stellarVersions = await api.stellar.versions();
  } catch (err) {
    state.pickerOpen = false;
    toast(`Couldn't load the Minecraft versions: ${cleanError(err)}`, 'error');
  }
  if (state.view === 'home') {
    render();
    document.querySelector('.picker-menu [aria-checked="true"]')?.scrollIntoView({ block: 'center' });
  }
}

/** Picking a version: asks first (worlds don't go back to older versions), then switches the profile. */
function pickStellarVersion(version) {
  state.pickerOpen = false;
  const current = stellarVersion();
  if (!version || version === current) {
    render();
    return;
  }
  const older = version.localeCompare(current, undefined, { numeric: true }) < 0;
  openModal(`<h2>Play Stellar Client on Minecraft ${esc(version)}?</h2>
    <p class="muted">The launcher installs Stellar Client, Fabric and your mods for Minecraft ${esc(version)}. Your worlds stay where they are.</p>
    <p class="muted">${older ? `A world you have opened in Minecraft ${esc(current)} can't be opened in ${esc(version)}: Minecraft only moves worlds forward. Keep a backup if you want to play one in both.` : `A world you open in Minecraft ${esc(version)} can't be opened in an older version afterwards. Keep a backup if you want to go back.`}</p>
    <div class="modal-actions">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn btn-primary" id="sv-switch" data-autofocus>Switch to ${esc(version)}</button>
    </div>`);
  document.getElementById('sv-switch').addEventListener('click', () => {
    closeModal();
    switchStellarVersion(version);
  });
}

async function switchStellarVersion(version) {
  const inst = state.instances.find((i) => i.stellar) || (await api.stellar.instance());
  if (state.switchingTo || statusOf(inst.id) !== 'idle') return;
  state.switchingTo = version;
  state.progress[inst.id] = { stage: `Switching to Minecraft ${version}`, done: 0, total: 1 };
  state.installing.add(inst.id);
  render();
  try {
    const result = await api.stellar.setVersion(version);
    await reloadInstances();
    toast(`Stellar Client now plays Minecraft ${version}.`);
    if (result?.warnings?.length) {
      toast(`These mods you added are for another Minecraft version: ${result.warnings.join(', ')}. The mod check offers fixes when you press Launch.`, 'error');
    }
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.switchingTo = null;
    state.installing.delete(inst.id);
    delete state.progress[inst.id];
    state.stellarVersions = null;
    render();
  }
}

function viewHome() {
  const recent = state.instances.slice().sort((x, y) => (y.lastPlayed || 0) - (x.lastPlayed || 0)).slice(0, 4);
  const target = launchTarget();
  const status = target ? statusOf(target.id) : 'idle';
  const p = target && state.progress[target.id];
  const error = target && state.errors[target.id];
  let button;
  if (status === 'running') {
    button = `<button class="btn-play stop" data-kill="${esc(target.id)}" aria-label="Stop ${esc(target.name)}">${ICONS.stop}<span>Stop</span></button>`;
  } else if (status === 'installing') {
    const stage = p?.stage || 'Preparing';
    const pct = StellarHome.percent(target.id, p);
    button = `<button class="btn-play busy" disabled data-progress="${esc(target.id)}" aria-label="${esc(stage)}, ${pct}%">
        <span class="play-orbit" aria-hidden="true"></span>
        <span class="play-text"><span class="play-kicker">${state.switchingTo ? 'Switching' : 'Launching'}</span><span class="play-stage">${esc(stage)}</span></span>
        <span class="play-pct">${pct}%</span>
        <span class="play-fill" style="transform:scaleX(${pct / 100})"></span>
      </button>`;
  } else {
    button = `<button class="btn-play" data-hover-sound="charge" ${target && !target.stellar ? `data-play="${esc(target.id)}"` : 'data-action="play-stellar"'}>${ICONS.play}<span>${error ? 'Try again' : 'Launch'}</span></button>`;
  }
  const playState = status === 'running' ? 'live' : status === 'installing' ? 'busy' : error ? 'error' : 'idle';
  const who = player();
  const friendsOnline = state.social.friends.filter((f) => f.online).length;
  const url = skinUrl(who);
  const texH = state.skinHeights[url] || 64;
  const key = `${url ? url.slice(-48) : ''}|${who.slim}|${texH}`;
  const ready = status === 'running' ? ['live', 'In game'] : status === 'installing' ? ['busy', 'Getting things ready'] : error ? ['bad', 'Last launch failed'] : ['ok', 'Ready to launch'];
  const memory = state.settings ? `${(state.settings.memoryMb / 1024).toFixed(state.settings.memoryMb % 1024 ? 1 : 0)} GB memory` : '';
  const sections = Look.get().home;
  // The Minecraft version shown is the one that will start: the picked instance's, else Stellar Client's.
  const heroVersion = target ? target.mcVersion : stellarVersion();
  queueMicrotask(StellarHome.mount);
  return `
    <section class="hero">
      ${StellarHome.heroBackdrop()}
      <div class="hero-copy">
        <h1 class="sr-only">Stellar Client</h1>
        <div class="hero-kicker"><span class="hero-greet">${esc(StellarHome.greeting(who.name))}</span><i></i>Minecraft ${esc(heroVersion)}${viaOn(target || state.instances.find((i) => i.stellar)) && (!target || target.stellar || target.addStellar) ? `<i></i><span class="hero-joins" title="${esc(joinsTip(heroVersion))}">${esc(joinsText(heroVersion))}</span>` : ''}</div>
        <img src="wordmark.png" alt="" class="hero-wordmark">
        <p class="hero-tagline">Light Years Ahead.</p>
        <div class="hero-actions">
          <div class="play-wrap" data-state="${playState}">
            <span class="play-halo" aria-hidden="true"></span>
            ${button}
          </div>
          ${launchPicker(target)}
          ${target && target.stellar && status === 'idle' ? `<button class="btn btn-square" data-practice="${esc(target.id)}" title="Practice: Stellar Orbit, the Combat Hub" aria-label="Practice">${ICONS.swords}</button>` : ''}
          ${target ? '' : `<button class="btn btn-square" data-action="practice-stellar" title="Practice: Stellar Orbit, the Combat Hub" aria-label="Practice">${ICONS.swords}</button>`}
        </div>
        <div class="hero-status"><span class="state-dot ${ready[0]}"></span>${ready[1]}${memory ? `<i></i>${esc(memory)}` : ''}${friendsOnline ? `<i></i><button class="link" data-nav="friends">${friendsOnline} ${friendsOnline === 1 ? 'friend' : 'friends'} online</button>` : ''}${playersOnline()}${target ? `<i></i><button class="link" data-open="${esc(target.id)}">Instance details</button>` : ''}</div>
        ${error ? `<div class="error-box">${esc(error)}</div>` : ''}
      </div>
      <div class="hero-stage" title="Drag to spin">
        <div class="stage-ring" aria-hidden="true"></div>
        <div class="home-player">
          <div class="nametag">${badgeIcons({ id: state.auth.account?.id, name: who.name })}${esc(who.name)}</div>
          ${url ? `<div id="skin-slot" class="p3d-slot" data-key="${esc(key)}" data-w="340" data-h="400" data-frame="full"></div>` : '<div class="hero-logo-slot"></div>'}
          <div class="home-shadow"></div>
        </div>
      </div>
    </section>
    ${state.links?.discord || (state.social.status === 'online' && state.social.discord) ? discordBanner() : ''}
    ${sections.quickPlay ? `<section class="home-section">
      <div class="section-head"><h2>Jump back in</h2>${state.instances.length ? '<button class="link" data-nav="library">View library</button>' : ''}</div>
      ${
        recent.length
          ? `<div class="recent-grid">${recent.map(recentCard).join('')}</div>`
          : `<div class="empty"><div class="muted">No instances yet. Create one to start playing.</div>
             <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button></div>`
      }
    </section>` : ''}
    ${sections.friends ? homeFriends() : ''}
    ${sections.stats ? homeStats() : ''}
    ${sections.news ? `<section class="home-section">
      <div class="section-head"><h2>What's new</h2></div>
      <div class="news-grid">${(state.news || BUNDLED_NEWS).map(newsCard).join('')}</div>
    </section>` : ''}`;
}

/** Home > Friends online (Settings > Appearance > Home page): who is on, and where. */
function homeFriends() {
  const S = window.StellarSocial;
  const so = state.social;
  const online = so.status === 'online' ? sortFriends(so.friends).filter((f) => f.online) : [];
  let body;
  if (so.status !== 'online') body = `<div class="home-quiet muted">${so.status === 'disabled' ? 'Stellar Social is off. Turn it on in Settings to see your friends here.' : 'Your friends show here when Stellar Social is connected.'}</div>`;
  else if (!online.length) body = `<div class="home-quiet muted">${so.friends.length ? 'Nobody is online right now.' : 'No friends yet. Add someone on the Friends page.'}</div>`;
  else
    body = `<div class="home-friends">${online
      .slice(0, 8)
      .map((f) => {
        const p = presenceOf(f, true);
        const server = joinableServer(f);
        return `<div class="home-friend panel"><button class="home-friend-main" data-pane-friend="${esc(f.uuid)}" title="Message ${esc(f.name)}">${personTile(f.name, p.cls)}<span class="grow"><span class="pf-name">${friendBadge(f)}${esc(f.name)}</span><span class="pf-where ${p.cls === 'ingame' ? 'playing' : ''}">${p.cls === 'ingame' ? S.ICON.game : ''}${esc(p.text)}</span></span></button>${
          server ? `<button class="btn btn-sm btn-primary" data-join-friend="${esc(f.uuid)}" data-sound="on" title="Join ${esc(f.name)} on ${esc(server)}">Join</button>` : ''
        }</div>`;
      })
      .join('')}</div>`;
  return `<section class="home-section">
      <div class="section-head"><h2>Friends online${online.length ? ` <span class="faint">${online.length}</span>` : ''}</h2><button class="link" data-nav="friends">All friends</button></div>
      ${body}
    </section>`;
}

/** "41h 12m" from milliseconds. */
function playTimeText(ms) {
  const mins = Math.floor((Number(ms) || 0) / 60000);
  if (mins < 60) return `${mins}m`;
  return `${Math.floor(mins / 60)}h ${String(mins % 60).padStart(2, '0')}m`;
}

/** Home > Your stats: counted by the launcher from now on (time played starts with this version). */
function homeStats() {
  const list = state.instances;
  const playMs = list.reduce((n, i) => n + (Number(i.playMs) || 0), 0);
  const launches = list.reduce((n, i) => n + (Number(i.launches) || 0), 0);
  const mods = list.reduce((n, i) => n + Object.keys(i.mods || {}).length, 0);
  const top = list.slice().sort((a, b) => (Number(b.playMs) || 0) - (Number(a.playMs) || 0))[0];
  const tile = (value, label, note = '') => `<div class="stat-tile panel"><div class="stat-value">${esc(value)}</div><div class="stat-label">${esc(label)}</div>${note ? `<div class="stat-note faint">${esc(note)}</div>` : ''}</div>`;
  return `<section class="home-section">
      <div class="section-head"><h2>Your stats</h2></div>
      <div class="stat-grid">
        ${tile(playTimeText(playMs), 'Time played', launches ? `${launches} ${launches === 1 ? 'launch' : 'launches'}` : 'Counts from your next game')}
        ${tile(top && top.playMs ? top.name : 'Nothing yet', 'Most played', top && top.playMs ? playTimeText(top.playMs) : '')}
        ${tile(String(list.length), list.length === 1 ? 'Instance' : 'Instances', mods ? `${mods} ${mods === 1 ? 'mod' : 'mods'} from Modrinth` : '')}
      </div>
    </section>`;
}

/** Stardust for linking Discord (the server gives it; this is only the label). */
const DISCORD_LINK_REWARD = 1000;

/**
 * The Discord banner on Home: "Join Discord" once there's an invite (data/links.json, or the one the bot
 * handed to Stellar Social), "Link Discord" for the reward while signed in to Social, and "Linked as" after.
 */
function discordBanner() {
  const icon = document.getElementById('discord-btn')?.querySelector('svg')?.outerHTML || '';
  const invite = state.links?.discord || '';
  const so = state.social;
  const linked = so.discord?.linked || null;
  const canLink = so.status === 'online' && !!so.discord && !linked;
  const title = linked ? `Linked as ${linked.name}` : 'Join the Stellar Discord';
  const copy = linked
    ? 'Your Discord is linked to Stellar. Updates first, giveaways, beta builds and people to play with.'
    : canLink
      ? `Updates first, giveaways, beta builds and support. Link your account for ${DISCORD_LINK_REWARD.toLocaleString()} Stardust and the Discord cape.`
      : 'Updates first, giveaways, beta builds, support and people to play with.';
  return `
    <section class="home-section">
      <div class="discord-banner${linked ? ' is-linked' : ''}">
        <span class="discord-logo">${icon}</span>
        <span class="discord-copy">
          <strong>${linked ? `${ICONS.check || ''}` : ''}${esc(title)}</strong>
          <span>${esc(copy)}</span>
        </span>
        <span class="discord-actions">
          ${canLink ? `<button class="btn discord-link" data-action="discord-link" data-sound="open">Link Discord <span class="discord-reward">+${DISCORD_LINK_REWARD.toLocaleString()} ✦</span></button>` : ''}
          ${invite ? `<a class="btn discord-join" href="${esc(invite)}" target="_blank" rel="noopener">${linked ? 'Open Discord' : 'Join Discord'}</a>` : ''}
        </span>
      </div>
    </section>`;
}

// ---------- Link Discord ----------

/** The Link Discord dialog's contents for the current code (or the result). */
function discordLinkBody() {
  const so = state.social;
  const linked = so.discord?.linked;
  const invite = state.links?.discord || '';
  if (linked) {
    return `
      <h2>Discord linked</h2>
      <p class="muted">Linked as <strong>${esc(linked.name)}</strong>. ${DISCORD_LINK_REWARD.toLocaleString()} Stardust and the Discord cape are yours: find the cape in Cosmetics.</p>
      <div class="modal-actions"><button class="btn btn-primary" data-action="close-modal" data-autofocus>Done</button></div>`;
  }
  if (so.status !== 'online') {
    return `
      <h2>Link your Discord</h2>
      <p class="muted">Stellar Social isn't connected right now. Try again in a moment.</p>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
  }
  const c = so.discordCode;
  if (!c) {
    return `
      <h2>Link your Discord</h2>
      <p class="muted">Getting your code…</p>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Cancel</button></div>`;
  }
  const left = c.expiresAt - Date.now();
  if (left <= 0) {
    return `
      <h2>Link your Discord</h2>
      <p class="muted">That code expired. Get a new one and use it within 10 minutes.</p>
      <div class="modal-actions">
        <button class="btn" data-action="close-modal">Close</button>
        <button class="btn btn-primary" data-action="discord-link-new" data-autofocus>Get a new code</button>
      </div>`;
  }
  return `
    <h2>Link your Discord</h2>
    <p class="muted">Get ${DISCORD_LINK_REWARD.toLocaleString()} Stardust and the Discord cape, once per account.</p>
    <ol class="dl-steps">
      <li>${invite ? `<a href="${esc(invite)}" target="_blank" rel="noopener">Join the Stellar Discord</a>` : 'Join the Stellar Discord'}.</li>
      <li>Type this in any channel there:</li>
    </ol>
    <div class="dl-code-row">
      <code class="dl-code" id="dl-command">/link code:${esc(c.code)}</code>
      <button class="btn btn-sm" data-action="discord-copy" data-copy="/link code:${esc(c.code)}" data-autofocus>Copy</button>
    </div>
    <div class="hint" id="dl-timer">${esc(discordCodeLeft(left))}</div>
    <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
}

/** "Expires in 9:41" */
function discordCodeLeft(ms) {
  const s = Math.max(0, Math.ceil(ms / 1000));
  return `Expires in ${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}. This window updates by itself once you're linked.`;
}

let discordLinkTimer = null;
let discordLinkShown = '';

/** Redraws the open Link Discord dialog when what it shows changed; the countdown ticks in place. */
function refreshDiscordLink() {
  const body = document.getElementById('dl-body');
  if (!body) {
    clearInterval(discordLinkTimer);
    discordLinkTimer = null;
    return;
  }
  const so = state.social;
  const c = so.discordCode;
  const key = `${so.status}|${so.discord?.linked?.name || ''}|${c ? c.code : ''}|${c && c.expiresAt <= Date.now() ? 'x' : ''}`;
  if (key !== discordLinkShown) {
    discordLinkShown = key;
    body.innerHTML = discordLinkBody();
    body.querySelector('[data-autofocus]')?.focus();
  } else if (c) {
    const timer = document.getElementById('dl-timer');
    if (timer) timer.textContent = discordCodeLeft(c.expiresAt - Date.now());
  }
}

/** Link Discord: asks the server for a one-time code and shows it with what to type in the Discord. */
async function openDiscordLink(fresh = false) {
  const c = state.social.discordCode;
  // A code that is still good is shown again; the server also hands out the same one.
  if (fresh || !c || c.expiresAt - Date.now() < 60000) {
    if (!(await socialSend('discord_code', {}))) return;
  }
  if (!document.getElementById('dl-body')) {
    discordLinkShown = '';
    openModal('<div id="dl-body" class="dl-body"></div>');
  }
  refreshDiscordLink();
  clearInterval(discordLinkTimer);
  discordLinkTimer = setInterval(refreshDiscordLink, 1000);
}

async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text);
    toast('Copied. Paste it in the Stellar Discord.');
  } catch {
    toast("Couldn't copy it. Type it in the Discord instead.", 'error');
  }
}

// ---------- players online ----------

/** "● 42 playing Stellar" in the Home hero, from the Social server. Nothing while it's offline. */
function playersOnline() {
  const c = state.community;
  if (!c || !Number.isInteger(c.online) || c.online < 1) return '';
  return `<i></i><span class="players-online" id="players-online" title="${esc(playersOnlineTip(c))}"><span class="po-dot" aria-hidden="true"></span>${esc(playersOnlineText(c))}</span>`;
}
const playersOnlineText = (c) => `${c.online.toLocaleString()} playing Stellar`;
const playersOnlineTip = (c) =>
  Number.isInteger(c.playing) ? `${c.playing.toLocaleString()} in game right now, ${(c.online - c.playing).toLocaleString()} in the launcher` : 'People with Stellar open right now';

/** Asks the Social server how many are on (every minute); updates the Home hero in place. */
async function refreshCommunity() {
  let c = null;
  try {
    c = await api.stellar.community();
  } catch {
    c = null;
  }
  const before = state.community ? playersOnline() : '';
  state.community = c;
  // The invite the Discord bot handed to Social, when data/links.json has none.
  if (c?.discord && !state.links?.discord) {
    state.links = { ...(state.links || {}), discord: c.discord };
    showDiscordButton();
    if (state.view === 'home') return render();
  }
  if (state.view !== 'home') return;
  const now = c ? playersOnline() : '';
  if (now === before) return;
  const el = document.getElementById('players-online');
  if (el && c && now) {
    el.title = playersOnlineTip(c);
    el.lastChild.textContent = playersOnlineText(c);
  } else render();
}

/** The Discord button in the title bar, once there's an invite. */
function showDiscordButton() {
  const btn = document.getElementById('discord-btn');
  if (btn && state.links?.discord) {
    btn.href = state.links.discord;
    btn.hidden = false;
  }
}

// Three rows: the Library's list view (drawn here; the icon set has no plain "rows").
const ROWS_ICON = '<svg viewBox="0 0 256 256" fill="currentColor" aria-hidden="true" class="ph"><rect x="36" y="52" width="184" height="18" rx="9"/><rect x="36" y="119" width="184" height="18" rx="9"/><rect x="36" y="186" width="184" height="18" rx="9"/></svg>';

const LIB_SORTS = [
  ['recent', 'Recent'],
  ['name', 'Name'],
  ['version', 'Version'],
];

function viewLibrary() {
  const Br = window.StellarBrowse;
  const list = Br ? Br.sortInstances(state.instances) : state.instances;
  const sort = Br ? Br.libSort() : 'recent';
  const n = state.instances.length;
  const view = Look.get().libraryView;
  const tools =
    n > 1
      ? `<div class="lib-tools">
          ${
            n >= 5
              ? `<label class="br-search lib-search">${ICONS.browse}<input type="text" id="lib-filter" placeholder="Filter instances" value="${esc(Br ? Br.libFilter() : '')}" spellcheck="false" autocomplete="off" aria-label="Filter instances"></label>`
              : '<span class="grow"></span>'
          }
          <div class="seg seg-sm br-seg" data-seg="lib-sort" role="group" aria-label="Sort instances">
            <span class="br-seg-ind" aria-hidden="true"></span>
            ${LIB_SORTS.map(([id, label]) => `<button type="button" data-lib-sort="${id}" aria-pressed="${sort === id}">${label}</button>`).join('')}
          </div>
          <div class="seg seg-sm lib-view" role="group" aria-label="Show instances as">
            ${[['grid', 'Grid', I.library], ['list', 'List', ROWS_ICON]].map(([id, label, icon]) => `<button type="button" data-look="libraryView" data-value="${id}" aria-pressed="${view === id}" aria-label="${label}" title="${label}">${icon || label}</button>`).join('')}
          </div>
        </div>`
      : '';
  return `
    <div class="page-head">
      <h1>Library ${n ? `<span class="lib-count">${n}</span>` : ''}</h1>
      <div class="row">
        <button class="btn" data-action="import" title="Copy an instance from Prism, MultiMC, CurseForge, the Modrinth App, the Minecraft Launcher or another Stellar Launcher">${ICONS.download} Import</button>
        <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button>
      </div>
    </div>
    ${tools}
    ${
      n
        ? `<div class="grid lib-grid" id="lib-grid">${list.map((inst) => instanceCard(inst)).join('')}
            <button class="lib-new" data-action="new" data-sound="open">
              <span class="lib-new-plus">${ICONS.plus}</span>
              <span class="lib-new-title">New instance</span>
              <span class="faint">Any version, Fabric or vanilla</span>
            </button>
          </div>
          <div class="lib-none muted" id="lib-none" hidden>No instances match that filter.</div>`
        : `<div class="panel empty lib-empty">
            <div class="lib-empty-art" aria-hidden="true"><i></i><i></i><i></i></div>
            <h2>Your library is empty</h2>
            <p class="muted">An instance is its own Minecraft install with its own version, mods and worlds.</p>
            <div class="row lib-empty-actions">
              <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button>
              <button class="btn" data-action="import">${ICONS.download} Import from another launcher</button>
            </div>
          </div>`
    }`;
}

function progressHtml(id) {
  const p = state.progress[id];
  if (!state.installing.has(id) || !p) return '';
  const pct = p.total ? Math.round((p.done / p.total) * 100) : 0;
  return `
    <div class="progress panel inst-progress" id="progress">
      <div class="progress-row"><span>${esc(p.stage)}</span><span class="muted">${p.total > 1 ? `${p.done} / ${p.total}` : ''}</span></div>
      <div class="bar"><div style="width:${pct}%"></div></div>
    </div>`;
}

function logLineHtml(line) {
  const Br = window.StellarBrowse;
  let cls = '';
  if (line.startsWith('[Stellar]')) cls = 'sys';
  else if (/\b(ERROR|FATAL)\b|Exception/.test(line)) cls = 'err';
  else if (/\bWARN\b/.test(line)) cls = 'warn';
  if (!Br) return `<div class="${cls}">${esc(line)}</div>`;
  const q = Br.logQuery();
  const hide = q && !line.toLowerCase().includes(q.toLowerCase());
  return `<div class="${cls}${hide ? ' is-hidden' : ''}">${Br.lineInner(line, q)}</div>`;
}

const COPY_ICON = I.copy;

function viewInstance() {
  const Br = window.StellarBrowse;
  const inst = state.instances.find((i) => i.id === state.instanceId);
  if (!inst) return viewLibrary();
  const status = statusOf(inst.id);
  const mainButton =
    status === 'running'
      ? `<button class="btn btn-lg btn-stop" data-kill="${esc(inst.id)}">${ICONS.stop} Stop</button>`
      : `<button class="btn btn-primary btn-lg" data-play="${esc(inst.id)}" ${status === 'installing' ? 'disabled' : ''}>${ICONS.play} ${status === 'installing' ? 'Installing…' : 'Play'}</button>`;
  const logs = state.logs[inst.id] || [];
  const mods = state.mods[inst.id];
  const level = Br ? Br.logLevel() : 'all';
  let warns = 0;
  let errs = 0;
  for (const line of logs) {
    if (line.startsWith('[Stellar]')) continue;
    if (/\b(ERROR|FATAL)\b|Exception/.test(line)) errs++;
    else if (/\bWARN\b/.test(line)) warns++;
  }
  const chips = [
    `<span class="inst-chip">${inst.loader === 'fabric' ? 'Fabric' : 'Vanilla'}</span>`,
    `<span class="inst-chip">Minecraft ${esc(inst.mcVersion)}</span>`,
    viaOn(inst) && (inst.stellar || (inst.addStellar && state.addon[inst.id]?.installed)) ? `<span class="inst-chip" title="${esc(joinsTip(inst.mcVersion))}">${esc(joinsText(inst.mcVersion))}</span>` : '',
    inst.loaderVersion ? `<span class="inst-chip">Loader ${esc(inst.loaderVersion)}</span>` : '',
    mods && mods.length ? `<span class="inst-chip">${mods.length} mod${mods.length > 1 ? 's' : ''}</span>` : '',
    status === 'running' ? '<span class="inst-chip is-live">In game</span>' : `<span class="inst-chip is-quiet">${esc(timeAgo(inst.lastPlayed))}</span>`,
  ].join('');
  const levelSeg = [
    ['all', 'All', ''],
    ['warn', 'Warnings', warns],
    ['err', 'Errors', errs],
  ]
    .map(([id, label, count]) => `<button type="button" data-log-level="${id}" aria-pressed="${level === id}">${label}${id === 'all' ? '' : `<b class="log-n log-n-${id}" data-log-n="${id}" ${count ? '' : 'hidden'}>${count}</b>`}</button>`)
    .join('');
  return `
    <button class="back" data-nav="library">${ICONS.back} Library</button>
    <section class="instance-head panel inst-hero is-${status}" data-inst="${esc(inst.id)}" style="--hue:${inst.stellar ? 262 : tileHue(inst.name)}">
      <div class="inst-glow" aria-hidden="true"></div>
      <div class="inst-tile">${tileHtml(inst, true)}</div>
      <div class="grow inst-title">
        <h1>${esc(inst.name)}</h1>
        <div class="inst-chips">${chips}</div>
      </div>
      <div class="actions">
        ${mainButton}
        ${(inst.stellar || (inst.addStellar && state.addon[inst.id]?.installed)) && status !== 'running' ? `<button class="btn btn-lg" data-practice="${esc(inst.id)}" title="Open Stellar Orbit: 32 kits, four arenas, a sparring bot and two timed courses" ${status === 'installing' ? 'disabled' : ''}>${ICONS.swords} Practice</button>` : ''}
        <button class="btn btn-lg btn-icon" data-ps-open="${esc(inst.id)}" aria-label="Profile settings" title="Settings: name, icon, version, window, Java, memory and launch hooks">${ICONS.settings}</button>
        <button class="btn btn-lg btn-icon" data-folder="${esc(inst.id)}" aria-label="Open folder" title="Open folder">${ICONS.folder}</button>
        ${status === 'idle' ? `<button class="btn btn-lg btn-icon" data-repair="${esc(inst.id)}" aria-label="Repair installation" title="Repair: check every game file and download damaged ones again">${ICONS.repair}</button>` : ''}
        <button class="btn btn-lg btn-icon btn-danger" data-delete="${esc(inst.id)}" aria-label="Delete instance" title="Delete instance">${ICONS.trash}</button>
      </div>
    </section>
    ${progressHtml(inst.id)}
    ${state.errors[inst.id] ? `<div class="error-box row"><div class="grow">${esc(state.errors[inst.id])}</div>${state.diagnoses[inst.id] ? `<button class="btn btn-sm" data-action="diagnose">Stellar Diagnostics</button>` : ''}</div>` : ''}
    ${addonHtml(inst)}
    ${viaHtml(inst)}
    ${inst.loader === 'fabric' ? modsSectionHtml(inst) : ''}
    <div class="section-head log-head">
      <h2>Game output ${status === 'running' ? '<span class="log-live">Live</span>' : ''}</h2>
      <div class="row log-tools">
        <div class="seg seg-sm br-seg" data-seg="log-level" role="group" aria-label="Show lines">
          <span class="br-seg-ind" aria-hidden="true"></span>${levelSeg}
        </div>
        <label class="br-search log-search">${ICONS.browse}<input type="text" id="log-query" placeholder="Find in output" value="${esc(Br ? Br.logQuery() : '')}" spellcheck="false" autocomplete="off" aria-label="Find in output"></label>
        <button class="btn btn-sm btn-icon-sm log-copy" data-log-copy data-sound="copy" title="Copy the lines shown (sign-in tokens and your user folder are hidden)" aria-label="Copy output">${COPY_ICON}${ICONS.check}</button>
        <button class="btn btn-sm" data-action="share-log" title="Upload the game output to mclo.gs and copy a link to it, for asking for help">Get share link</button>
      </div>
    </div>
    <div class="log-wrap">
      <div class="console panel lv-${esc(level)}" id="console">${
        logs.length ? logs.map(logLineHtml).join('') : '<div class="sys log-empty">Game output will appear here when you press Play.</div>'
      }</div>
      <button class="log-jump" data-log-jump hidden>${ICONS.back.replace('class="ph"', 'class="ph log-jump-ic"')}<span>Jump to latest</span></button>
    </div>`;
}

/**
 * "Add Stellar" on your own instances and modpacks (main/stellar-addon.js decides and installs).
 * On a Minecraft version Stellar isn't built for, the switch is off and says which version it needs.
 */
function addonHtml(inst) {
  if (inst.stellar) return '';
  const a = state.addon[inst.id];
  if (!a) return '';
  const status = statusOf(inst.id);
  const busy = status !== 'idle' || state.addonBusy === inst.id;
  const text = !a.ok
    ? a.message
    : a.on
      ? `${a.installed ? 'Stellar Client is in this instance and is' : 'Stellar Client installs when you press Play and is then'} kept up to date by the launcher, with Fabric API. Your other mods are left alone.`
      : a.message;
  const chip = !a.ok ? `<span class="inst-chip addon-needs">Needs Minecraft ${esc(a.needs)}</span>` : a.on ? `<span class="inst-chip is-live">${a.installed ? 'On' : 'Installs on Play'}</span>` : '';
  const why = !a.ok ? `Stellar Client needs Minecraft ${a.needs}` : busy ? 'Close the game to change this' : '';
  return `
    <section class="panel addon-row${a.on ? ' is-on' : ''}${a.ok ? '' : ' is-blocked'}" aria-label="Stellar Client">
      <img class="addon-logo" src="logo.png" alt="">
      <div class="grow"><div class="opt-title">Add Stellar ${chip}</div><div class="opt-hint">${esc(text)}</div></div>
      <button class="switch ${a.on ? 'on' : ''}" role="switch" aria-checked="${a.on}" aria-label="Add Stellar Client to ${esc(inst.name)}" data-addon="${esc(inst.id)}" ${why ? `title="${esc(why)}"` : ''} ${a.ok && !busy ? '' : 'disabled'}></button>
    </section>`;
}

/** "Join servers on other versions": ViaFabricPlus for a Stellar instance, off unless switched on. */
function viaHtml(inst) {
  if (inst.loader !== 'fabric' || !(inst.stellar || (inst.addStellar && state.addon[inst.id]?.installed))) return '';
  const on = viaOn(inst);
  const busy = statusOf(inst.id) !== 'idle' || state.viaBusy === inst.id;
  const text = on
    ? `Joins servers on any version from 1.21 to ${inst.mcVersion} with ViaFabricPlus, kept up to date by the launcher. Some servers don\u2019t allow it: switch this off for those, or pick the server\u2019s version next to Launch.`
    : `Stellar joins servers on Minecraft ${inst.mcVersion}, and servers that let newer players in. For a server on another version, pick that version next to Launch, or switch this on to use ViaFabricPlus (some servers don\u2019t allow it).`;
  return `
    <section class="panel addon-row${on ? ' is-on' : ''}" aria-label="Join servers on other versions">
      <div class="grow"><div class="opt-title">Join servers on other versions ${on ? '<span class="inst-chip is-live">ViaFabricPlus on</span>' : ''}</div><div class="opt-hint">${esc(text)}</div></div>
      <button class="switch ${on ? 'on' : ''}" role="switch" aria-checked="${on}" aria-label="Join servers on other versions with ViaFabricPlus" data-via="${esc(inst.id)}" ${busy ? 'title="Close the game to change this" disabled' : ''}></button>
    </section>`;
}

async function toggleVia(id) {
  const inst = state.instances.find((i) => i.id === id);
  if (!inst || state.viaBusy) return;
  const next = !viaOn(inst);
  state.viaBusy = id;
  try {
    await api.stellar.setVia(id, next);
    Fx.play(next ? 'on' : 'off');
    await reloadInstances();
    toast(next ? 'ViaFabricPlus installs when you press Play. Stellar can then join servers on other versions.' : 'ViaFabricPlus is off. Stellar joins servers on its own Minecraft version.');
    await loadMods(id);
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.viaBusy = null;
    if (state.view === 'instance' && state.instanceId === id) render();
  }
}

async function loadAddon(id) {
  try {
    state.addon[id] = await api.stellar.addon(id);
  } catch {
    delete state.addon[id];
  }
  if (state.view === 'instance' && state.instanceId === id) render();
}

async function toggleAddon(id) {
  const a = state.addon[id];
  if (!a || state.addonBusy) return;
  state.addonBusy = id;
  try {
    state.addon[id] = await api.stellar.setAddon(id, !a.on);
    Fx.play(a.on ? 'off' : 'on');
    await reloadInstances();
    const inst = state.instances.find((i) => i.id === id);
    if (!a.on) toast(`Stellar Client will be added to ${inst ? inst.name : 'this instance'} the next time you press Play${a.switchesLoader ? '. The instance now uses Fabric' : ''}.`);
    else toast(`Stellar Client was removed from ${inst ? inst.name : 'this instance'}.`);
    await loadMods(id);
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.addonBusy = null;
    if (state.view === 'instance' && state.instanceId === id) render();
  }
}

/** The Mods / Optimizations switch at the top of an instance's mods section. */
function modTabsHtml(inst, mods) {
  const tab = state.modTab[inst.id] || 'mods';
  return `
      <div class="seg seg-sm br-seg mod-tabs" data-seg="mod-tab" role="group" aria-label="Mods or optimizations">
        <span class="br-seg-ind" aria-hidden="true"></span>
        <button type="button" data-mod-tab="mods" aria-pressed="${tab === 'mods'}">Mods${mods ? ` <span class="faint">${mods.length}</span>` : ''}</button>
        <button type="button" data-mod-tab="opt" aria-pressed="${tab === 'opt'}">${I['pvp-lightning']}Optimizations</button>
      </div>`;
}

function modsSectionHtml(inst) {
  if (state.modTab[inst.id] === 'opt') return optimizationsHtml(inst);
  const Br = window.StellarBrowse;
  const mods = state.mods[inst.id];
  const enter = Br ? Br.modsEnter(inst.id, mods) : false;
  let body;
  if (!mods) body = '<div class="skel-row"><span class="skel-icon shimmer"></span><span class="skel-lines"><span class="shimmer" style="width:40%"></span><span class="shimmer" style="width:70%"></span></span></div>'.repeat(3);
  else if (!mods.length)
    body = `<div class="mod-empty"><span class="mod-empty-ic">${ICONS.browse}</span><div class="grow"><div class="mod-title">No mods yet</div><div class="faint">Find mods on Modrinth and they install straight into this instance.</div></div><button class="btn btn-sm btn-primary" data-action="add-mods">${ICONS.plus} Add mods</button></div>`;
  else
    body = mods
      .map((m, i) => {
        const isStellar = (inst.stellar || inst.addStellar) && m.filename === 'stellar-client.jar';
        let icon = `<div class="mod-icon mod-icon-blank">${initials(m.title || m.filename)}</div>`;
        if (isStellar) icon = '<img class="mod-icon tile-logo" src="logo.png" alt="">';
        else if (m.icon && /^https:\/\//.test(m.icon)) icon = `<img class="mod-icon" src="${esc(m.icon)}" alt="">`;
        const update = (state.updates[inst.id] || []).find((u) => u.filename === m.filename);
        return `
        <div class="mod-row ${m.enabled === false ? 'is-off' : ''}${isStellar ? ' is-stellar' : ''}${enter ? ' mod-in' : ''}" style="--i:${Math.min(i, 14)}" data-mod-name="${esc(String(isStellar ? 'Stellar Client' : m.title || m.filename).toLowerCase())}">
          ${icon}
          <div class="grow">
            <div class="mod-title">${isStellar ? 'Stellar Client' : esc(m.title)}</div>
            <div class="faint">${isStellar ? 'HUD and PvP features · kept up to date by the launcher' : esc(m.versionNumber || m.filename)}${m.enabled === false ? ' · off' : ''}</div>
          </div>
          ${update ? `<button class="btn btn-sm btn-update" data-update-mod="${esc(m.filename)}" title="${esc(update.from)} → ${esc(update.to)}">Update to ${esc(update.to)}</button>` : ''}
          ${isStellar ? '' : `<button class="switch ${m.enabled === false ? '' : 'on'}" role="switch" aria-checked="${m.enabled !== false}" aria-label="${esc(m.title)} on or off" data-toggle-mod="${esc(m.filename)}"></button>`}
          ${
            m.projectId && !isStellar
              ? `<button class="btn btn-icon btn-ghost" data-remove-mod="${esc(m.projectId)}" aria-label="Remove ${esc(m.title)}" title="Remove">${ICONS.x}</button>`
              : '<span class="mod-noremove" aria-hidden="true"></span>'
          }
        </div>`;
      })
      .join('');
  const checking = state.checking.has(inst.id);
  return `
    <div class="section-head">
      <h2 class="mod-tabs-head">${modTabsHtml(inst, mods)}</h2>
      <div class="row">
        ${mods && mods.length > 8 ? `<label class="br-search mod-search">${ICONS.browse}<input type="text" id="mod-filter" placeholder="Filter mods" value="${esc(Br ? Br.modFilter() : '')}" spellcheck="false" autocomplete="off" aria-label="Filter mods"></label>` : ''}
        ${(state.updates[inst.id] || []).length ? `<button class="btn btn-update" data-action="update-all" ${checking ? 'disabled' : ''}>Update all (${state.updates[inst.id].length})</button>` : ''}
        <button class="btn${checking ? ' is-checking' : ''}" data-action="check-updates" ${checking ? 'disabled' : ''}>${checking ? '<span class="br-spin" aria-hidden="true"></span>Checking…' : 'Check for updates'}</button>
        <button class="btn" data-action="add-mods">${ICONS.plus} Add mods</button>
      </div>
    </div>
    <div class="panel mod-list">${body}<div class="mod-none muted" hidden>No mods match that filter.</div></div>`;
}

// ---------- the Optimizations tab (main/optimizations.js) ----------

/** One optimization mod: icon, name, what it speeds up, a note or caution, and its switch. */
function optRowHtml(inst, m, i, locked) {
  const busy = state.optBusy.has(`${inst.id}:${m.slug}`) || state.optBusy.has(`${inst.id}:recommended`);
  const on = m.enabled || m.comesOnPlay;
  const unavailable = m.available === false && !m.installed;
  const icon = m.icon
    ? `<img class="mod-icon" src="${esc(m.icon)}" alt="" loading="lazy">`
    : `<div class="mod-icon mod-icon-blank" style="${tileStyle(m.name)}">${initials(m.name)}</div>`;
  const chips = [
    m.bundled ? '<span class="opt-chip is-stellar" title="The Stellar profile installs this on every Play unless you switch it off here">Comes with Stellar</span>' : '',
    m.recommended && !m.bundled ? `<span class="opt-chip is-rec">${I.sparkle}Recommended</span>` : '',
    m.needsName ? `<span class="opt-chip">Needs ${esc(m.needsName)}</span>` : '',
    m.channel ? `<span class="opt-chip" title="There is no finished release for this Minecraft version yet">${m.channel === 'beta' ? 'Beta' : 'Alpha'} build</span>` : '',
    m.handAdded ? '<span class="opt-chip" title="This jar was put in the mods folder by hand. Switching it off renames it; it is never deleted.">Added by hand</span>' : '',
  ].join('');
  let status = '';
  if (unavailable) status = `<span class="opt-why">${esc(m.reason)}</span>`;
  else if (m.comesOnPlay) status = '<span class="opt-why is-on">Installs when you press Play</span>';
  else if (m.installed && !m.enabled) status = '<span class="opt-why">Off</span>';
  else if (m.installed && m.versionNumber) status = `<span class="opt-why">${esc(m.versionNumber)}</span>`;
  else if (m.available === null && !m.installed) status = `<span class="opt-why">${esc(m.reason)}</span>`;
  const why = locked ? 'Close the game to change mods' : unavailable ? m.reason : '';
  const disabled = locked || busy || unavailable || (m.available === null && !m.installed);
  return `
        <div class="mod-row opt-row${on ? ' is-on' : ''}${unavailable ? ' is-unavailable' : ''}${busy ? ' is-busy' : ''} mod-in" style="--i:${Math.min(i, 14)}" data-opt-row="${esc(m.slug)}">
          ${icon}
          <div class="grow">
            <div class="mod-title opt-name">${esc(m.name)}${chips}</div>
            <div class="opt-what">${esc(m.what)}</div>
            ${m.note ? `<div class="opt-note">${esc(m.note)}</div>` : ''}
            ${m.license ? `<div class="opt-note">Licence: ${esc(m.license)}</div>` : ''}
            ${m.caution ? `<div class="opt-caution">${I.warning}${esc(m.caution)}</div>` : ''}
          </div>
          ${status}
          ${m.canPin && api.optimizations.pin ? `<button class="btn btn-sm btn-ghost opt-pin" aria-pressed="${m.pinned}" data-opt-pin="${esc(m.slug)}" title="${m.pinned ? 'Stays at this version. Click to let the launcher update it again' : 'The launcher updates this mod by itself. Click to keep the version it has'}" ${locked || busy ? 'disabled' : ''}>${m.pinned ? 'Version kept' : 'Keep version'}</button>` : ''}
          ${busy ? '<span class="br-spin opt-spin" aria-hidden="true"></span>' : ''}
          <button class="switch ${on ? 'on' : ''}" role="switch" aria-checked="${on}" aria-label="${esc(m.name)} on or off" data-opt="${esc(m.slug)}" ${why ? `title="${esc(why)}"` : ''} ${disabled ? 'disabled' : ''}></button>
        </div>`;
}

/** The Optimizations tab: performance mods for this instance's version as switches, and "Recommended set". */
function optimizationsHtml(inst) {
  const mods = state.mods[inst.id];
  const p = optPartsHtml(inst);
  return `
    <div class="section-head">
      <h2 class="mod-tabs-head">${modTabsHtml(inst, mods)}</h2>
      <div class="row">${p.rec}</div>
    </div>
    ${p.intro}
    ${p.list}
    ${p.notOffered}
    ${p.looks}`;
}

/** The pieces of the optimizations list for one instance: the Recommended set button, intro, rows, "Not offered", Looks and extras. */
function optPartsHtml(inst) {
  const data = state.opt[inst.id];
  const locked = statusOf(inst.id) !== 'idle';
  const recBusy = state.optBusy.has(`${inst.id}:recommended`);
  let body;
  let looks = '';
  let missing = 0;
  if (!data) {
    body = '<div class="skel-row"><span class="skel-icon shimmer"></span><span class="skel-lines"><span class="shimmer" style="width:40%"></span><span class="shimmer" style="width:70%"></span></span></div>'.repeat(4);
  } else if (data.error) {
    body = `<div class="mod-empty"><span class="mod-empty-ic">${ICONS.x}</span><div class="grow"><div class="mod-title">Couldn't load optimizations</div><div class="faint">${esc(data.error)}</div></div><button class="btn btn-sm" data-action="opt-retry">Try again</button></div>`;
  } else {
    missing = data.mods.filter((m) => m.recommended && !m.enabled && !m.comesOnPlay && m.available !== false).length;
    // Mods with no build for this version go last, greyed out.
    const rows = (group) => {
      const mods = data.mods.filter((m) => m.group === group);
      const offered = mods.filter((m) => m.available !== false || m.installed);
      const without = mods.filter((m) => m.available === false && !m.installed);
      return [...offered, ...without].map((m, i) => optRowHtml(inst, m, i, locked)).join('');
    };
    body = rows('performance');
    looks = rows('looks');
  }
  const intro = data && !data.error
    ? `Performance mods for Minecraft ${esc(inst.mcVersion)} on Fabric, checked to work with Stellar.${inst.stellar ? ' The Stellar profile already comes with the first five, and Play moves the ones it has to newer releases once a day.' : ''}${data.offline ? ' <b class="opt-offline">Modrinth couldn\u2019t be reached, so only what is installed can change.</b>' : ''}`
    : '';
  const recLabel = recBusy
    ? `<span class="br-spin" aria-hidden="true"></span>${esc(state.optProgress[inst.id] || 'Installing…')}`
    : `${missing ? I.sparkle : ICONS.check}Recommended set`;
  const recTitle = missing ? 'Switch on every recommended mod that has a build for this version' : 'Every recommended mod is on';
  const notOffered = data && !data.error && data.notOffered?.length
    ? `<details class="opt-not">
        <summary>Not offered (${data.notOffered.length})</summary>
        <ul>${data.notOffered.map((n) => `<li><b>${esc(n.name)}</b> ${esc(n.why)}</li>`).join('')}</ul>
      </details>`
    : '';
  return {
    rec: `<button class="btn${missing ? ' btn-primary' : ''}" data-action="opt-recommended" title="${esc(recTitle)}" ${!data || data.error || locked || recBusy || !missing ? 'disabled' : ''}>${recLabel}</button>`,
    intro: intro ? `<p class="faint opt-intro">${intro}</p>` : '',
    list: `<div class="panel mod-list opt-list">${body}</div>`,
    notOffered,
    looks: looks
      ? `<h3 class="opt-group">Looks and extras</h3>
        <p class="faint opt-intro">Replays and animations by other modders, installed from Modrinth when you switch one on. They don't make the game faster.</p>
        <div class="panel mod-list opt-list">${looks}</div>`
      : '',
  };
}

/** The instance the optimization switches act on: Browse > Optimizations' "Into" pick, else the open instance. */
function optInstanceId() {
  return state.view === 'browse' && state.browse.type === 'opt' ? state.browse.target : state.instanceId;
}

/** Is this instance's optimizations list on screen (its own page, or Browse > Optimizations)? */
function optShowing(id) {
  return (state.view === 'instance' && state.instanceId === id) || (state.view === 'browse' && state.browse.type === 'opt' && state.browse.target === id);
}

const optLoading = new Set(); // instance ids whose list is being fetched
async function loadOptimizations(id) {
  if (optLoading.has(id)) return;
  optLoading.add(id);
  try {
    state.opt[id] = await api.optimizations.info(id);
  } catch (err) {
    state.opt[id] = { error: cleanError(err) };
  } finally {
    optLoading.delete(id);
  }
  if (optShowing(id)) render();
}

async function toggleOptimization(id, slug) {
  const m = state.opt[id]?.mods?.find((x) => x.slug === slug);
  const key = `${id}:${slug}`;
  if (!m || state.optBusy.has(key)) return;
  const next = !(m.enabled || m.comesOnPlay);
  state.optBusy.add(key);
  render();
  try {
    const res = await api.optimizations.set(id, slug, next);
    Fx.play(next ? 'on' : 'off');
    if (res?.also?.length) toast(`${res.also.join(' and ')} ${res.also.length === 1 ? 'was' : 'were'} turned off too: ${res.also.length === 1 ? 'it needs' : 'they need'} ${m.name}.`);
    else if (!next && m.bundled) toast(`${m.name} is off. The launcher won't add it back until you switch it on here.`);
    await reloadInstances();
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.optBusy.delete(key);
  }
  await Promise.all([loadMods(id), loadOptimizations(id)]);
}

/** "Keep version": the launcher's daily update leaves this mod alone (main/optimizations.js autoUpdate). */
async function toggleOptimizationPin(id, slug) {
  const m = state.opt[id]?.mods?.find((x) => x.slug === slug);
  if (!m) return;
  try {
    await api.optimizations.pin(id, slug, !m.pinned);
    toast(m.pinned ? `${m.name} updates by itself again.` : `${m.name} stays at ${m.versionNumber || 'this version'}.`);
  } catch (err) {
    toast(cleanError(err), 'error');
  }
  await loadOptimizations(id);
}

async function applyRecommendedOptimizations(id) {
  const key = `${id}:recommended`;
  if (state.optBusy.has(key)) return;
  state.optBusy.add(key);
  render();
  try {
    const res = await api.optimizations.recommended(id);
    Fx.play('on');
    const added = res.added.length ? `Added ${res.added.join(', ')}.` : 'Nothing to add.';
    const skipped = res.skipped.length ? ` Skipped ${res.skipped.map((x) => `${x.name} (${x.reason})`).join(', ')}.` : '';
    toast(added + skipped);
    await reloadInstances();
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    state.optBusy.delete(key);
    delete state.optProgress[id];
  }
  await Promise.all([loadMods(id), loadOptimizations(id)]);
}

api.optimizations.onProgress(({ id, stage, done, total }) => {
  state.optProgress[id] = total && done < total ? `${stage} (${done + 1}/${total})` : stage;
  const btn = document.querySelector('[data-action="opt-recommended"]');
  if (btn && optShowing(id)) btn.innerHTML = `<span class="br-spin" aria-hidden="true"></span>${esc(state.optProgress[id])}`;
});

const BROWSE_SORTS = [
  ['relevance', 'Relevance'],
  ['downloads', 'Downloads'],
  ['follows', 'Followers'],
  ['newest', 'Newest'],
  ['updated', 'Updated'],
];
const BROWSE_TYPE_WORD = { mod: 'mods', modpack: 'modpacks', resourcepack: 'resource packs', shader: 'shaders' };
// Modrinth lists loaders among a project's categories; they say nothing a player browses by.
const BROWSE_LOADER_TAGS = new Set(['fabric', 'forge', 'neoforge', 'quilt', 'iris', 'optifine', 'canvas', 'vanilla', 'minecraft', 'liteloader', 'modloader', 'rift', 'babric', 'bta-babric', 'legacy-fabric', 'ornithe', 'nilloader', 'java-agent', 'bukkit', 'spigot', 'paper', 'purpur', 'folia', 'sponge', 'velocity', 'bungeecord', 'waterfall', 'datapack']);

function browseTagLabel(tag) {
  const t = String(tag).replace(/-/g, ' ');
  return t.charAt(0).toUpperCase() + t.slice(1);
}

/** What Browse installs into, worked out once per render. Mods and shaders need Fabric; resource packs work anywhere. */
function browseContext() {
  const b = state.browse;
  const fabricInstances = state.instances.filter((i) => i.loader === 'fabric');
  const targets = b.type === 'resourcepack' ? state.instances : fabricInstances;
  const needsTarget = ['mod', 'resourcepack', 'shader', 'pvp', 'opt'].includes(b.type);
  if (needsTarget && (!b.target || !targets.some((i) => i.id === b.target))) {
    // PvP Styles start on the Stellar instance, where most players will want these mods.
    b.target = (['pvp', 'opt'].includes(b.type) && targets.find((i) => i.stellar)?.id) || targets[0]?.id || null;
  }
  const target = state.instances.find((i) => i.id === b.target);
  return { b, targets, needsTarget, target };
}

/** kind: what pid is (mod, resourcepack, shader, modpack); PvP Styles cards mix mods and resource packs. */
function browseInstalled(pid, ctx, kind = ctx.b.type) {
  const { b, needsTarget, target } = ctx;
  // The Stellar instance gets the launcher's performance mods on every launch, so they count as there.
  if (b.type === 'pvp' && target?.stellar && pvpBundledIds().has(pid)) return true;
  const installedHere = (kind === 'mod' && target?.mods && target.mods[pid]) || (needsTarget && kind !== 'mod' && target?.packs && target.packs[pid]);
  return !!(b.done.has(`${b.target}:${pid}`) || installedHere);
}

/** Install button: idle, installing (a fill that creeps forward, or real modpack progress), installed. */
function installButtonHtml(pid, ctx = browseContext(), kind = ctx.b.type) {
  const Br = window.StellarBrowse;
  const { b } = ctx;
  const kindAttr = b.type === 'pvp' ? ` data-install-kind="${esc(kind)}"` : '';
  if (browseInstalled(pid, ctx, kind)) {
    const fresh = Br && Br.isFresh(pid) ? ' is-fresh' : '';
    return `<button class="btn br-install is-done${fresh}" disabled>${ICONS.check}<span>${b.type === 'modpack' ? 'Created' : 'Installed'}</span></button>`;
  }
  if (b.busy.has(pid)) {
    const pp = b.type === 'modpack' ? b.packProgress : null;
    const real = pp && pp.pct != null;
    const fill = real ? `width:${pp.pct}%` : `animation-delay:-${Br ? Br.installElapsed(pid) : 0}ms`;
    const label = pp ? `${pp.stage}${real ? ` ${pp.pct}%` : ''}` : 'Installing';
    return `<button class="btn br-install is-busy${real ? ' is-real' : ''}" disabled aria-busy="true" data-install="${esc(pid)}"${kindAttr}><span class="br-fill" style="${fill}"></span><span class="br-spin" aria-hidden="true"></span><span class="br-label">${esc(label)}</span></button>`;
  }
  const label = b.type === 'modpack' ? 'Create instance' : 'Install';
  return `<button class="btn btn-primary br-install" data-install="${esc(pid)}"${kindAttr}>${ICONS.download}<span class="br-label">${label}</span></button>`;
}

function browseCardHtml(h, i, from, ctx) {
  const { b } = ctx;
  const icon =
    h.icon && /^https:\/\//.test(h.icon)
      ? `<img class="br-icon" src="${esc(h.icon)}" alt="" loading="lazy">`
      : `<div class="br-icon br-icon-blank" style="${tileStyle(h.title)}">${initials(h.title)}</div>`;
  const tags = (h.categories || []).filter((t) => !BROWSE_LOADER_TAGS.has(t));
  const rest = tags.slice(2);
  const url = h.slug ? `https://modrinth.com/${b.type}/${encodeURIComponent(h.slug)}` : '';
  const title = url
    ? `<a class="br-title" href="${esc(url)}" target="_blank" rel="noopener" title="Open on Modrinth">${esc(h.title)}</a>`
    : `<div class="br-title">${esc(h.title)}</div>`;
  const animate = i >= from;
  return `
    <article class="br-card${animate ? ' br-in' : ''}${browseInstalled(h.id, ctx) ? ' is-installed' : ''}" data-pid="${esc(h.id)}"${animate ? ` style="--i:${Math.min(i - from, 11)}"` : ''}>
      <div class="br-card-top">
        <div class="br-icon-wrap">${icon}</div>
        <div class="br-head">
          ${title}
          <div class="br-author">by ${esc(h.author)}</div>
        </div>
      </div>
      <p class="br-desc">${esc(h.description)}</p>
      <div class="br-foot">
        <span class="br-stat" title="${esc(Number(h.downloads || 0).toLocaleString())} downloads">${ICONS.download}${formatCount(h.downloads)}</span>
        ${tags
          .slice(0, 2)
          .map((t) => `<span class="br-tag">${esc(browseTagLabel(t))}</span>`)
          .join('')}${rest.length ? `<span class="br-tag br-tag-more" title="${esc(rest.map(browseTagLabel).join(', '))}">+${rest.length}</span>` : ''}
        <span class="grow"></span>
        ${installButtonHtml(h.id, ctx)}
      </div>
    </article>`;
}

function browseSkeletonHtml(count) {
  return Array.from(
    { length: count },
    (_, i) => `
    <div class="br-card br-skel" style="--i:${i}" aria-hidden="true">
      <div class="br-card-top"><span class="br-icon shimmer"></span><span class="skel-lines"><span class="shimmer" style="width:58%"></span><span class="shimmer" style="width:32%"></span></span></div>
      <span class="br-skel-line shimmer"></span><span class="br-skel-line shimmer" style="width:72%"></span>
      <div class="br-foot"><span class="br-skel-chip shimmer"></span><span class="br-skel-chip shimmer"></span><span class="grow"></span><span class="br-skel-btn shimmer"></span></div>
    </div>`
  ).join('');
}

function browseResultsHtml(ctx) {
  const Br = window.StellarBrowse;
  const { b, needsTarget, target } = ctx;
  if (b.error)
    return `<div class="br-span br-state">
        <div class="br-state-art is-bad" aria-hidden="true">${ICONS.x}</div>
        <h2>Modrinth didn't answer</h2>
        <p class="muted">${esc(b.error)}</p>
        <button class="btn" data-br-retry>Try again</button>
      </div>`;
  if (needsTarget && !target)
    return `<div class="br-span br-state">
        <div class="br-state-art" aria-hidden="true">${ICONS.library}</div>
        <h2>${b.type === 'resourcepack' ? 'Resource packs need an instance' : b.type === 'shader' ? 'Shaders need a Fabric instance' : 'Mods need a Fabric instance'}</h2>
        <p class="muted">Create one first, then come back to fill it up.</p>
        <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button>
      </div>`;
  if (!b.results) return browseSkeletonHtml(8);
  if (!b.results.length)
    return `<div class="br-span br-state">
        <div class="br-state-art" aria-hidden="true">${ICONS.browse}</div>
        <h2>Nothing out here</h2>
        <p class="muted">${b.query ? `No ${BROWSE_TYPE_WORD[b.type] || 'results'} match “${esc(b.query)}”${target ? ` for Minecraft ${esc(target.mcVersion)}` : ''}.` : 'Nothing is available for this version yet.'}</p>
        ${b.query ? '<button class="btn" data-br-clear>Clear search</button>' : ''}
      </div>`;
  const from = Br ? Br.enterFrom(b.results) : Infinity;
  return b.results.map((h, i) => browseCardHtml(h, i, from, ctx)).join('') + (b.appending ? browseSkeletonHtml(4) : '');
}

function browseMetaHtml(ctx) {
  const { b, needsTarget, target } = ctx;
  if (b.error || (needsTarget && !target)) return '';
  const count = b.results
    ? `<span class="br-count"><b>${b.total.toLocaleString()}</b> ${b.total === 1 ? 'result' : 'results'}${needsTarget && target ? ` <span class="faint">for ${esc(target.mcVersion)}</span>` : ''}</span>`
    : '<span class="br-count br-count-wait">Searching Modrinth…</span>';
  const sort = b.sort || (b.query ? 'relevance' : 'downloads');
  return `${count}
    <div class="seg seg-sm br-seg" data-seg="br-sort" role="group" aria-label="Sort by">
      <span class="br-seg-ind" aria-hidden="true"></span>
      ${BROWSE_SORTS.map(([id, label]) => `<button type="button" data-br-sort="${id}" aria-pressed="${sort === id}">${label}</button>`).join('')}
    </div>`;
}

function browseMoreHtml(ctx) {
  const { b } = ctx;
  if (!b.results || !b.results.length || b.error) return '';
  if (b.results.length >= b.total) return b.results.length > 8 ? '<div class="br-end"><span>✦</span> That\'s everything</div>' : '';
  return `<button class="btn br-more-btn" data-br-more ${b.appending ? 'disabled' : ''}>${b.appending ? '<span class="br-spin" aria-hidden="true"></span>Loading more…' : 'Load more'}</button>`;
}

function viewBrowse() {
  const ctx = browseContext();
  const { b, targets, needsTarget } = ctx;

  const tabs = `
      <div class="seg br-seg br-tabs" id="browse-type" data-seg="br-type" role="group" aria-label="What to browse">
        <span class="br-seg-ind" aria-hidden="true"></span>
        <button type="button" data-type="pvp" aria-pressed="${b.type === 'pvp'}">${ICONS.swords}PvP Styles</button>
        <button type="button" data-type="mod" aria-pressed="${b.type === 'mod'}">Mods</button>
        <button type="button" data-type="modpack" aria-pressed="${b.type === 'modpack'}">Modpacks</button>
        <button type="button" data-type="resourcepack" aria-pressed="${b.type === 'resourcepack'}">Resource packs</button>
        <button type="button" data-type="shader" aria-pressed="${b.type === 'shader'}">Shaders</button>
        <button type="button" data-type="opt" aria-pressed="${b.type === 'opt'}">${I['pvp-lightning']}Optimizations</button>
      </div>`;

  if (b.type === 'pvp') return viewPvpStyles(ctx, tabs);
  if (b.type === 'opt') return viewBrowseOptimizations(ctx, tabs);

  const searching = b.loading && !b.appending;
  return `
    <div class="br-page${b.query ? ' has-query' : ''}">
      <div class="page-head"><h1>Browse</h1></div>
      <div class="br-sticky">
        <div class="browse-bar">${tabs}</div>
        <div class="br-tools">
          <label class="br-search br-main-search${searching ? ' is-busy' : ''}" id="br-search">
            ${ICONS.browse}
            <input type="text" id="browse-query" placeholder="Search ${BROWSE_TYPE_WORD[b.type] || 'Modrinth'}…" value="${esc(b.query)}" spellcheck="false" autocomplete="off" aria-label="Search ${BROWSE_TYPE_WORD[b.type] || 'Modrinth'}">
            <span class="br-spin" aria-hidden="true"></span>
            <button type="button" class="br-clear" data-br-clear data-sound="close" aria-label="Clear search" title="Clear (Esc)">${ICONS.x}</button>
          </label>
          ${
            needsTarget && targets.length
              ? `<select id="browse-target" class="br-target" aria-label="Install into">${targets
                  .map((i) => `<option value="${esc(i.id)}" ${i.id === b.target ? 'selected' : ''}>Into: ${esc(i.name)} (${esc(i.mcVersion)})</option>`)
                  .join('')}</select>`
              : ''
          }
        </div>
        <div class="br-line${searching ? ' is-on' : ''}" id="br-line" aria-hidden="true"></div>
      </div>
      <div class="br-meta" id="br-meta">${browseMetaHtml(ctx)}</div>
      <div class="br-grid${searching && b.results ? ' is-loading' : ''}" id="br-results" data-type="${esc(b.type)}" aria-busy="${searching}">${browseResultsHtml(ctx)}</div>
      <div class="br-more" id="br-more">${browseMoreHtml(ctx)}</div>
      ${b.type === 'shader' ? '<div class="faint br-note">Shaders run on Iris. Stellar installs it for you with the first shader pack.</div>' : ''}
      <div class="faint br-note">Mods, modpacks, resource packs and shaders are provided by Modrinth.</div>
    </div>`;
}

/**
 * Browse > Optimizations: the same vetted performance mods as an instance's Optimizations tab (main/optimizations.js,
 * with its compatibility rules), for the Fabric instance picked in "Into".
 */
function viewBrowseOptimizations(ctx, tabs) {
  const { targets, target } = ctx;
  const head = (tools) => `
      <div class="page-head"><h1>Browse</h1></div>
      <div class="br-sticky">
        <div class="browse-bar">${tabs}</div>
        ${tools}
      </div>`;
  if (!target)
    return `
    <div class="br-page opt-page">${head('')}
      <div class="br-state">
        <div class="br-state-art" aria-hidden="true">${ICONS.library}</div>
        <h2>Optimizations need a Fabric instance</h2>
        <p class="muted">Create one first, then come back to speed it up.</p>
        <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button>
      </div>
    </div>`;
  if (!state.opt[target.id]) loadOptimizations(target.id);
  const p = optPartsHtml(target);
  const select = `<select id="browse-target" class="br-target" aria-label="Install into">${targets
    .map((i) => `<option value="${esc(i.id)}" ${i.id === target.id ? 'selected' : ''}>Into: ${esc(i.name)} (${esc(i.mcVersion)})</option>`)
    .join('')}</select>`;
  return `
    <div class="br-page opt-page">${head(`<div class="br-tools"><span class="grow"></span>${p.rec}${select}</div>`)}
      ${p.intro}
      ${p.list}
      ${p.notOffered}
      ${p.looks}
      <div class="faint br-note">These mods come from Modrinth. A mod that hasn't been checked with Stellar says so.</div>
    </div>`;
}

/**
 * Updates the Browse results in place (no full re-render), so the search box keeps focus and
 * nothing above the results moves. Returns false when the page isn't showing this tab.
 */
function refreshBrowse(mode = 'all') {
  const grid = document.getElementById('br-results');
  if (state.view !== 'browse' || !grid || grid.dataset.type !== state.browse.type) return false;
  const ctx = browseContext();
  const { b } = ctx;
  const searching = b.loading && !b.appending;
  document.getElementById('br-search')?.classList.toggle('is-busy', searching);
  document.getElementById('br-line')?.classList.toggle('is-on', searching);
  document.querySelector('.br-page')?.classList.toggle('has-query', !!b.query);
  grid.setAttribute('aria-busy', String(searching));
  if (mode === 'busy') {
    grid.classList.toggle('is-loading', searching && !!b.results);
    if (b.appending) {
      grid.insertAdjacentHTML('beforeend', browseSkeletonHtml(4));
      document.getElementById('br-more').innerHTML = browseMoreHtml(ctx);
    }
    return true;
  }
  if (mode === 'append' && b.results) {
    const Br = window.StellarBrowse;
    const from = Br ? Br.enterFrom(b.results) : Infinity;
    const start = grid.querySelectorAll('.br-card[data-pid]').length;
    for (const s of grid.querySelectorAll('.br-skel')) s.remove();
    grid.insertAdjacentHTML('beforeend', b.results.slice(start).map((h, i) => browseCardHtml(h, start + i, from, ctx)).join(''));
  } else {
    grid.innerHTML = browseResultsHtml(ctx);
  }
  grid.classList.toggle('is-loading', searching && !!b.results);
  document.getElementById('br-meta').innerHTML = browseMetaHtml(ctx);
  document.getElementById('br-more').innerHTML = browseMoreHtml(ctx);
  window.StellarBrowse?.syncSegs(document.getElementById('br-meta'));
  return true;
}

/** Swaps one card's install button for its current state, leaving the rest of the page alone. */
function patchInstall(pid) {
  const card = document.querySelector(`.br-card[data-pid="${CSS.escape(pid)}"]`);
  const btn = card?.querySelector('.br-install');
  if (!btn) return null;
  const ctx = browseContext();
  const kind = card.dataset.kind || ctx.b.type;
  btn.outerHTML = installButtonHtml(pid, ctx, kind);
  card.classList.toggle('is-installed', browseInstalled(pid, ctx, kind));
  return card;
}

// ---------- Browse > PvP Styles ----------
// The catalogue is assets/stellar/pvp/styles.json (checked by the main process, pvpstyles.js). Installs go
// through installFromBrowse like every other Browse card, into the instance picked at the top.

const PVP_TIERS = { essential: 'Essential', recommended: 'Recommended', optional: 'Optional' };
const PVP_TIER_ORDER = { essential: 0, recommended: 1, optional: 2 };

async function loadPvpStyles(force = false) {
  const p = state.browse.pvp;
  if (p.loading || (p.data && !force)) return;
  p.loading = true;
  p.error = null;
  try {
    p.data = await api.stellar.pvpStyles();
    // The real item pictures from the player's own game, when it is installed (else the drawn icons).
    if (!p.items) p.items = await api.stellar.pvpItemIcons().catch(() => ({}));
    if (p.style && !p.data.styles.some((s) => s.id === p.style)) p.style = null;
  } catch (err) {
    p.error = cleanError(err);
  } finally {
    p.loading = false;
  }
  if (state.view === 'browse' && state.browse.type === 'pvp') render();
}

let pvpBundledCache = { data: null, ids: new Set() };
/** Modrinth ids of the mods the launcher already puts in the Stellar instance (stellar.js PERFORMANCE). */
function pvpBundledIds() {
  const data = state.browse.pvp.data;
  if (pvpBundledCache.data !== data) {
    const ids = new Set();
    for (const s of data?.styles || []) for (const m of s.mods) if (m.bundled) ids.add(m.id);
    pvpBundledCache = { data, ids };
  }
  return pvpBundledCache.ids;
}

function pvpModuleName(id) {
  const name = state.browse.pvp.data?.modules?.[id];
  return name || String(id).split('_').map((w) => w.charAt(0).toUpperCase() + w.slice(1)).join(' ');
}

/** Catalogue text with Stellar module ids ("pvp_engine") swapped for their names, escaped. */
function pvpText(value) {
  const names = state.browse.pvp.data?.modules || {};
  return esc(String(value || '').replace(/\b[a-z][a-z0-9]*(?:_[a-z0-9]+)+\b/g, (w) => names[w] || w));
}

// Styles with their own pixel-art icon (img/pvp/<id>.png, drawn by tools/pvp-icons/make-pvp-icons.js).
const PVP_ART = new Set(['crystal', 'sword', 'axe', 'mace', 'spear', 'pot', 'nethpot', 'uhc', 'smp', 'cart', 'hypixel', 'general']);
function pvpIcon(style) {
  const item = state.browse.pvp.items?.[style.id];
  if (typeof item === 'string' && item.startsWith('data:image/png;base64,')) return `<img class="pvp-art pvp-item" src="${item}" alt="" draggable="false">`;
  if (PVP_ART.has(style.id)) return `<img class="pvp-art" src="img/pvp/${style.id}.png" alt="" draggable="false">`;
  return I[`pvp-${style.icon}`] || ICONS.swords;
}

const pvpTerms = (s) => [s.id, s.name.toLowerCase(), ...s.aliases].join('\n');
function pvpMatches(style, q) {
  const query = q.trim().toLowerCase();
  return !query || pvpTerms(style).includes(query);
}

/** What "Install all essentials" would install: essential and recommended mods that are allowed everywhere and not there yet. */
function pvpBulkList(style, ctx) {
  return style.mods.filter(
    (m) => m.tier !== 'optional' && m.legal === 'allowed' && !browseInstalled(m.id, ctx, m.type) && !ctx.b.busy.has(m.id)
  );
}

function pvpBulkHtml(style, ctx) {
  const { b, target } = ctx;
  const wanted = style.mods.filter((m) => m.tier !== 'optional' && m.legal === 'allowed');
  if (!wanted.length || !target) {
    return `<div class="pvp-bulk" id="pvp-bulk"><span class="faint">${wanted.length ? 'Pick a Fabric instance to install into' : 'No must-have mods for this style: Stellar covers it'}</span></div>`;
  }
  const todo = pvpBulkList(style, ctx);
  let btn;
  if (b.pvp.bulk) btn = `<button class="btn" disabled><span class="br-spin" aria-hidden="true"></span>Installing essentials…</button>`;
  else if (!todo.length) btn = `<button class="btn br-install is-done" disabled>${ICONS.check}<span>Essentials installed</span></button>`;
  else btn = `<button class="btn btn-primary" data-pvp-bulk>${ICONS.download}<span>Install all essentials (${todo.length})</span></button>`;
  return `<div class="pvp-bulk" id="pvp-bulk">${btn}<span class="faint">Essential and recommended mods allowed everywhere</span></div>`;
}

/** Re-draws the bulk button after an install starts or ends, leaving the rest of the page alone. */
function patchPvpBulk() {
  const el = document.getElementById('pvp-bulk');
  const p = state.browse.pvp;
  const style = p.data?.styles.find((s) => s.id === p.style);
  if (el && style) el.outerHTML = pvpBulkHtml(style, browseContext());
}

function pvpModCardHtml(m, i, ctx, animate) {
  const { target } = ctx;
  const url = `https://modrinth.com/${m.type}/${encodeURIComponent(m.slug)}`;
  const icon = m.icon
    ? `<img class="br-icon" src="${esc(m.icon)}" alt="" loading="lazy">`
    : `<div class="br-icon br-icon-blank" style="${tileStyle(m.name)}">${initials(m.name)}</div>`;
  const installed = browseInstalled(m.id, ctx, m.type);
  return `
    <article class="br-card pvp-mod${animate ? ' br-in' : ''}${installed ? ' is-installed' : ''}" data-pid="${esc(m.id)}" data-kind="${esc(m.type)}"${animate ? ` style="--i:${Math.min(i, 11)}"` : ''}>
      <div class="br-card-top">
        <div class="br-icon-wrap">${icon}</div>
        <div class="br-head">
          <a class="br-title" href="${esc(url)}" target="_blank" rel="noopener" title="Open on Modrinth">${esc(m.name)}</a>
          <div class="pvp-badges">
            <span class="pvp-tier is-${esc(m.tier)}">${PVP_TIERS[m.tier]}</span>
            ${m.type === 'resourcepack' ? '<span class="pvp-badge">Resource pack</span>' : ''}
            ${m.bundled ? `<span class="pvp-badge is-bundled" title="The launcher installs this in the Stellar instance for you">${ICONS.check}Included with Stellar</span>` : ''}
            ${m.legal === 'grey' ? `<span class="pvp-badge is-grey">${I.warning}Check server rules</span>` : ''}
          </div>
        </div>
      </div>
      ${m.legal === 'grey' && m.note ? `<p class="pvp-rules">${esc(m.note)}</p>` : ''}
      <p class="pvp-what">${esc(m.what)}</p>
      ${m.why ? `<p class="pvp-why"><b>Why:</b> ${pvpText(m.why)}</p>` : ''}
      <div class="br-foot">
        <span class="br-stat" title="${esc(Number(m.downloads || 0).toLocaleString())} downloads">${ICONS.download}${formatCount(m.downloads)}</span>
        <a class="pvp-link" href="${esc(url)}" target="_blank" rel="noopener">${I.external}Open on Modrinth</a>
        <span class="grow"></span>
        ${target ? installButtonHtml(m.id, ctx, m.type) : ''}
      </div>
    </article>`;
}

function pvpStyleCardsHtml(styles, q) {
  return styles
    .map(
      (s) => `
      <button type="button" class="pvp-style${pvpMatches(s, q) ? '' : ' is-filtered'}" data-pvp-style="${esc(s.id)}">
        <span class="pvp-style-ic" aria-hidden="true">${pvpIcon(s)}</span>
        <span class="pvp-style-text">
          <span class="pvp-style-name">${esc(s.name)}</span>
          <span class="pvp-style-blurb">${esc(s.blurb)}</span>
          <span class="pvp-style-meta">${s.mods.length} mod${s.mods.length === 1 ? '' : 's'} · ${s.stellar.length} Stellar module${s.stellar.length === 1 ? '' : 's'}</span>
        </span>
      </button>`
    )
    .join('');
}

function pvpChipsHtml(styles, current, q) {
  return `<button type="button" class="pvp-chip pvp-chip-all" data-pvp-all>${ICONS.back}All styles</button>${styles
    .map(
      (s) =>
        `<button type="button" class="pvp-chip${pvpMatches(s, q) ? '' : ' is-filtered'}" data-pvp-style="${esc(s.id)}" aria-pressed="${s.id === current}" title="${esc(s.blurb)}">${pvpIcon(s)}${esc(s.name)}</button>`
    )
    .join('')}`;
}

function pvpStyleHtml(style, ctx) {
  const { b, target, targets } = ctx;
  const enter = b.pvp.enter && Fx.motionOn();
  b.pvp.enter = false;
  // Made for exactly this style first, then the mods every style uses; essential to optional within each.
  const byTier = (x, y) => PVP_TIER_ORDER[x.tier] - PVP_TIER_ORDER[y.tier];
  const made = style.mods.filter((m) => m.specific).sort(byTier);
  const shared = style.mods.filter((m) => !m.specific).sort(byTier);
  const grid = (list, from) => `<div class="br-grid pvp-mods">${list.map((m, i) => pvpModCardHtml(m, from + i, ctx, enter)).join('')}</div>`;
  const modules = [...style.stellar].sort((x, y) => PVP_TIER_ORDER[x.tier] - PVP_TIER_ORDER[y.tier]);
  const noTarget = !target
    ? `<div class="br-state pvp-need">
        <div class="br-state-art" aria-hidden="true">${ICONS.library}</div>
        <h2>Mods need a Fabric instance</h2>
        <p class="muted">${targets.length ? '' : 'Create one (or press Play on Home to set up Stellar Client), then come back to install these.'}</p>
        <button class="btn btn-primary" data-action="new">${ICONS.plus} New instance</button>
      </div>`
    : '';
  return `
    <div class="pvp-detail${enter ? ' pvp-in' : ''}">
      <section class="panel pvp-hero">
        <span class="pvp-hero-ic" aria-hidden="true">${pvpIcon(style)}</span>
        <div class="grow">
          <h2>${esc(style.name)}</h2>
          <p class="muted">${esc(style.blurb)}</p>
        </div>
        ${pvpBulkHtml(style, ctx)}
      </section>

      <div class="section-head pvp-head"><h2>${made.length || !shared.length ? `Made for ${esc(style.name)}` : `Mods for ${esc(style.name)}`}${made.length ? ` <span class="pvp-count">${made.length}</span>` : ''}</h2>${target ? `<span class="faint">Installs into ${esc(target.name)} (${esc(target.mcVersion)})</span>` : ''}</div>
      ${noTarget}
      ${
        made.length
          ? grid(made, 0)
          : shared.length
            ? ''
            : '<div class="panel empty empty-sm"><div class="muted">No extra mods needed: Stellar already does what this style needs.</div></div>'
      }
      ${
        shared.length
          ? `${made.length ? `<div class="section-head pvp-head pvp-head-shared"><h2>Also good for ${esc(style.name)} <span class="pvp-count">${shared.length}</span></h2><span class="faint">Not made for ${esc(style.name)}, but its players run them too</span></div>` : ''}${grid(shared, made.length)}`
          : ''
      }

      <div class="pvp-cols">
        <section class="panel pvp-ingame">
          <h3>Turn on in game</h3>
          <p class="faint">In game, open the Stellar menu &gt; <b>PvP Styles</b> and pick ${esc(style.name)} to turn these on in one click.</p>
          <ul class="pvp-modules">
            ${modules
              .map(
                (x) => `<li><div class="pvp-module-head"><b>${esc(pvpModuleName(x.id))}</b><span class="pvp-tier is-${esc(x.tier)}">${PVP_TIERS[x.tier]}</span></div>${x.why ? `<div class="muted">${pvpText(x.why)}</div>` : ''}</li>`
              )
              .join('')}
          </ul>
        </section>
        <div class="pvp-side">
          ${
            style.builtin.length
              ? `<section class="panel pvp-builtin">
                  <h3>Already built into Stellar</h3>
                  <p class="faint">No need to install these: a Stellar module does the same job.</p>
                  <div class="pvp-bi-list">${style.builtin
                    .map((x) => `<span class="pvp-bi"><span class="pvp-bi-mod">${esc(x.name)}</span><span class="pvp-bi-arrow" aria-label="is built in as">→</span><span class="pvp-bi-to">${x.modules.map((id) => esc(pvpModuleName(id))).join(', ')}</span></span>`)
                    .join('')}</div>
                </section>`
              : ''
          }
          ${
            style.tips.length
              ? `<section class="panel pvp-tips">
                  <h3>Tips</h3>
                  <ul>${style.tips.map((t) => `<li>${pvpText(t)}</li>`).join('')}</ul>
                </section>`
              : ''
          }
        </div>
      </div>
    </div>`;
}

function viewPvpStyles(ctx, tabs) {
  const { b, targets } = ctx;
  const p = b.pvp;
  const styles = p.data?.styles || [];
  const style = styles.find((s) => s.id === p.style) || null;
  let body;
  if (p.error && !p.data) {
    body = `<div class="br-state">
        <div class="br-state-art is-bad" aria-hidden="true">${ICONS.x}</div>
        <h2>PvP Styles didn't load</h2>
        <p class="muted">${esc(p.error)}</p>
        <button class="btn" data-pvp-retry>Try again</button>
      </div>`;
  } else if (!p.data) {
    body = `<div class="pvp-styles" aria-hidden="true">${Array.from({ length: 12 }, (_, i) => `<div class="pvp-style pvp-skel" style="--i:${i}"><span class="pvp-style-ic shimmer"></span><span class="skel-lines"><span class="shimmer" style="width:46%"></span><span class="shimmer" style="width:82%"></span></span></div>`).join('')}</div>`;
  } else if (!style) {
    body = `
      <p class="muted pvp-intro">Pick how you play to see the mods top players use for it, which Stellar modules to turn on, and what Stellar already does for you.</p>
      <div class="pvp-styles" id="pvp-styles">${pvpStyleCardsHtml(styles, p.query)}</div>
      <div class="pvp-none faint" id="pvp-none"${styles.some((s) => pvpMatches(s, p.query)) ? ' hidden' : ''}>No style matches “<span id="pvp-none-q">${esc(p.query)}</span>”. Try crystal, boxing or bedwars.</div>`;
  } else {
    body = `
      <div class="pvp-chips" id="pvp-styles" role="group" aria-label="PvP styles">${pvpChipsHtml(styles, style.id, p.query)}</div>
      ${pvpStyleHtml(style, ctx)}`;
  }
  return `
    <div class="br-page pvp-page${p.query ? ' has-query' : ''}">
      <div class="page-head"><h1>Browse</h1></div>
      <div class="br-sticky">
        <div class="browse-bar">${tabs}</div>
        <div class="br-tools">
          <label class="br-search br-main-search" id="pvp-search">
            ${ICONS.browse}
            <input type="text" id="pvp-query" placeholder="Find your style: crystal, boxing, bedwars…" value="${esc(p.query)}" spellcheck="false" autocomplete="off" aria-label="Find a PvP style">
            <button type="button" class="br-clear" data-pvp-clear data-sound="close" aria-label="Clear search" title="Clear (Esc)">${ICONS.x}</button>
          </label>
          ${
            targets.length
              ? `<select id="browse-target" class="br-target" aria-label="Install into">${targets
                  .map((i) => `<option value="${esc(i.id)}" ${i.id === b.target ? 'selected' : ''}>Into: ${esc(i.name)} (${esc(i.mcVersion)})</option>`)
                  .join('')}</select>`
              : ''
          }
        </div>
      </div>
      ${body}
      <div class="faint br-note">Mods and resource packs come from Modrinth. Grey mods act before the server confirms or are banned on some servers: check the rules first.</div>
    </div>`;
}

/** Shows only the styles whose name or nicknames match ("boxing" finds Sword, "bedwars" Hypixel & Duels). */
function filterPvpStyles(q) {
  const p = state.browse.pvp;
  p.query = q;
  document.querySelector('.pvp-page')?.classList.toggle('has-query', !!q);
  let shown = 0;
  for (const el of document.querySelectorAll('#pvp-styles [data-pvp-style]')) {
    const style = p.data?.styles.find((s) => s.id === el.dataset.pvpStyle);
    const hit = !!style && pvpMatches(style, q);
    el.classList.toggle('is-filtered', !hit);
    if (hit) shown++;
  }
  const none = document.getElementById('pvp-none');
  if (none) {
    none.hidden = shown > 0;
    const qEl = document.getElementById('pvp-none-q');
    if (qEl) qEl.textContent = q;
  }
}

function openPvpStyle(id) {
  const p = state.browse.pvp;
  if (p.style === id) return;
  p.style = id;
  p.enter = true;
  render();
  document.getElementById('view').scrollTo({ top: 0, behavior: 'instant' });
}

/** One confirm listing what will be installed; grey mods are never part of it. */
function confirmPvpBulk() {
  const p = state.browse.pvp;
  const style = p.data?.styles.find((s) => s.id === p.style);
  const ctx = browseContext();
  if (!style || !ctx.target || p.bulk) return;
  const list = pvpBulkList(style, ctx);
  if (!list.length) return;
  const grey = style.mods.filter((m) => m.tier !== 'optional' && m.legal === 'grey');
  openModal(`
    <div class="modal-head"><span class="modal-ico pvp-ico" aria-hidden="true">${pvpIcon(style)}</span><div><div class="faint">${esc(style.name)} essentials</div><h2>Install ${list.length} ${list.length === 1 ? 'mod' : 'mods'}?</h2></div></div>
    <p class="muted">Into <b>${esc(ctx.target.name)}</b> (${esc(ctx.target.mcVersion)}), with anything they need to run.</p>
    <ul class="pvp-confirm">${list
      .map(
        (m) => `<li>${m.icon ? `<img class="mod-icon" src="${esc(m.icon)}" alt="">` : `<span class="mod-icon mod-icon-blank">${initials(m.name)}</span>`}<span class="grow"><b>${esc(m.name)}</b><span class="faint">${PVP_TIERS[m.tier]}${m.type === 'resourcepack' ? ' · Resource pack' : ''}</span></span></li>`
      )
      .join('')}</ul>
    ${grey.length ? `<p class="faint pvp-confirm-grey">${I.warning}Not included: ${grey.map((m) => esc(m.name)).join(', ')}. ${grey.length === 1 ? 'It is' : 'They are'} not allowed on every server, so install by hand after checking the rules.</p>` : ''}
    <div class="modal-actions">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn btn-primary" id="pvp-bulk-yes" data-autofocus>${ICONS.download} Install ${list.length}</button>
    </div>`);
  document.getElementById('pvp-bulk-yes').addEventListener('click', () => {
    closeModal();
    pvpInstallAll(style, list, ctx.target);
  });
}

async function pvpInstallAll(style, list, target) {
  const p = state.browse.pvp;
  p.bulk = true;
  patchPvpBulk();
  let done = 0;
  try {
    // One at a time: each install rewrites the instance's mod list.
    for (const m of list) {
      if (await installFromBrowse(m.id, m.type, { quiet: true, target: target.id })) done++;
    }
  } finally {
    p.bulk = false;
    patchPvpBulk();
  }
  const packs = list.some((m) => m.type === 'resourcepack') ? ' Turn resource packs on in Options > Resource Packs.' : '';
  if (done) toast(`Installed ${done} ${style.name} ${done === 1 ? 'mod' : 'mods'} into ${target.name}${done < list.length ? ` (${list.length - done} failed)` : ''}.${packs}`, '', 'installed');
}


const BACKGROUNDS = [
  ['end', 'End', 'Your End scenes, softly blurred'],
  ['nebula', 'Nebula', 'Drifting gas clouds'],
  ['horizon', 'Horizon', 'A planet at dawn'],
  ['eclipse', 'Eclipse', 'Corona and diamond ring'],
  ['aurora', 'Aurora', 'Northern lights'],
  ['warp', 'Warp', 'Hyperspace streaks'],
];

const SET_SECTIONS = [
  ['appearance', 'Appearance'],
  ['sound', 'Sound'],
  ['game', 'Game'],
  ['advanced', 'Advanced'],
  ['about', 'About'],
];
const SET_ICONS = { appearance: I.appearance, sound: I.sound, game: I.game, advanced: I.advanced, about: I.about };

function settingsHead(id, title, sub) {
  return `<div class="settings-title"><span class="set-ico" aria-hidden="true">${SET_ICONS[id]}</span><div><h2>${title}</h2><p>${sub}</p></div></div>`;
}

function appearanceHtml() {
  const p = Fx.prefs();
  const bg = p.background === 'orbit' ? 'eclipse' : p.background;
  const opt = (key, title, hint, k = '') => `
    <div class="opt-row set-item" data-k="${k}"><div class="grow"><div class="opt-title">${title}</div><div class="opt-hint">${hint}</div></div>
    <button class="switch ${p[key] ? 'on' : ''}" role="switch" aria-checked="${p[key]}" aria-label="${title}" data-pref="${key}"></button></div>`;
  // Theme, accent, background, shape, sidebar, Home and Library: parts/look.js builds the section.
  const bgGrid = `<div class="bg-grid">${BACKGROUNDS.map(([id, name, hint]) => `<button class="bg-pick" id="look-bg-${id}" data-bg="${id}" aria-pressed="${bg === id}"><span class="art art-${id}"></span><span class="bg-label"><span class="name">${name}</span><span class="hint">${hint}</span></span></button>`).join('')}</div>`;
  return `
    ${Look.html({ head: settingsHead('appearance', 'Appearance', 'Changes apply right away and are saved for you.'), bgGrid, prefRow: opt })}
    <section class="settings-panel set-sec" id="set-sound" data-k="audio">
      ${settingsHead('sound', 'Sound', 'Short, quiet recorded sounds (all CC0).')}
      ${opt('sound', 'Interface sounds', 'Clicks, toggles, launches and notifications.', 'audio mute sfx')}
      <div class="sound-dep">
        <div class="opt-row set-item" data-k="sound pack set main alternate recorded"><div class="grow"><div class="opt-title">Sound set</div><div class="opt-hint">Two recorded sets. Alternate has woodier clicks and real switch sounds.</div></div>
          <div class="seg seg-sm has-ind" role="radiogroup" aria-label="Sound set">
            <span class="seg-ind" aria-hidden="true"></span>
            <button type="button" data-sound-pack="main" aria-pressed="${p.soundPack !== 'alt'}">Main</button>
            <button type="button" data-sound-pack="alt" aria-pressed="${p.soundPack === 'alt'}">Alternate</button>
          </div></div>
        ${opt('hoverSounds', 'Hover and typing sounds', 'A soft tick when pointing at big buttons and when typing in a search box.', 'hover typing keys')}
        <div class="opt-row set-item" data-k="volume loud quiet audio"><div class="grow"><div class="opt-title">Volume</div><div class="opt-hint">Drag to hear it.</div></div>
          <div class="range-wrap vol-range"><input type="range" id="ui-volume" min="0" max="1" step="0.05" value="${p.volume}" data-unit="pct" aria-label="Interface volume"><output class="range-bubble" aria-hidden="true">${Math.round(p.volume * 100)}%</output></div></div>
        <div class="sound-grid set-item" data-k="preview test listen">${Fx.SOUND_LIST.map(([key, name, when]) => `<button class="sound-btn" data-test-sound="${key}" data-sound="hover"><span class="ic">${ICONS.play}<i class="eq" aria-hidden="true"><i></i><i></i><i></i></i></span><span class="grow"><span class="nm">${name}</span><span class="wh">${when}</span></span></button>`).join('')}</div>
      </div>
    </section>`;
}

function viewSettings() {
  const s = state.settings;
  const memMax = Math.max(2048, Math.floor(state.totalMemMb * 0.75 / 512) * 512);
  const memRec = Shell.recommendedMemory(state.totalMemMb, memMax);
  const memHalf = Math.floor(state.totalMemMb / 2 / 512) * 512;
  const at = (mb) => Math.min(1, Math.max(0, (mb - 1024) / (memMax - 1024)));
  const status = state.update.status || 'idle';
  return `
    <div class="page-head"><h1>Settings</h1></div>
    <div class="set-bar">
      <nav class="set-tabs" aria-label="Settings sections"><span class="set-tab-ind" aria-hidden="true"></span>${SET_SECTIONS.map(([id, label]) => `<button type="button" class="set-tab" data-set-jump="${id}">${label}</button>`).join('')}</nav>
      <label class="set-search">${ICONS.browse}<input type="search" id="settings-search" placeholder="Search settings" spellcheck="false" autocomplete="off" aria-label="Search settings"><kbd>Ctrl F</kbd></label>
    </div>
    <div class="settings-stack">
    ${appearanceHtml()}
    <section class="settings-panel set-sec" id="set-game" data-k="minecraft launch">
      ${settingsHead('game', 'Game', 'How Minecraft starts and runs.')}
      ${
        state.auth.configured && (state.auth.account || !canPlayOffline())
          ? ''
          : `<div class="field set-item" data-k="name offline player">
        <label for="username">Username</label>
        <input type="text" id="username" value="${esc(s.username)}" maxlength="16" spellcheck="false">
        <div class="hint">${canPlayOffline() ? 'Developer: offline play without signing in. Works in singleplayer and on offline-mode servers.' : 'Offline play: works in singleplayer and on offline-mode servers.'}</div>
        ${canPlayOffline() && state.auth.configured ? '<button class="btn" data-action="show-gate">Sign in with Microsoft instead</button>' : ''}
      </div>`
      }
      <div class="field set-item" data-k="ram memory allocation allocate gb">
        <label for="memory">Memory for Minecraft</label>
        <div class="row mem-row">
          <div class="range-wrap mem-range" data-half="${memHalf}" style="--rec:${at(memRec)};--half:${at(memHalf)}">
            <span class="mem-zone" aria-hidden="true"></span>
            <span class="mem-mark" aria-hidden="true" title="Recommended"></span>
            <input type="range" id="memory" min="1024" max="${memMax}" step="512" value="${s.memoryMb}" data-unit="gb" aria-describedby="mem-hint">
            <output class="range-bubble" aria-hidden="true">${(s.memoryMb / 1024).toFixed(1)} GB</output>
          </div>
          <span class="mem-value" id="memory-value">${(s.memoryMb / 1024).toFixed(1)} GB</span>
        </div>
        <div class="mem-foot">
          <span class="hint" id="mem-hint">Your computer has ${(state.totalMemMb / 1024).toFixed(1)} GB. We recommend <b>${memRec / 1024} GB</b>, which suits most modded play.</span>
          <button type="button" class="chip-btn" data-mem-rec="${memRec}">Use recommended</button>
        </div>
        <div class="mem-warn" id="mem-warn" role="status">More than half your memory. Windows may slow down while you play.</div>
      </div>
      <div class="field set-item" data-k="gc garbage collector zgc g1 stutter fps lag">
        <label for="gc">Java performance</label>
        <select id="gc">
          <option value="optimized" ${s.gcPreset === 'optimized' || !s.gcPreset ? 'selected' : ''}>Optimized: tuned G1 for fewer stutters (recommended)</option>
          <option value="lowlatency" ${s.gcPreset === 'lowlatency' ? 'selected' : ''}>Low latency: ZGC, smoothest frames, uses more memory</option>
          <option value="mojang" ${s.gcPreset === 'mojang' ? 'selected' : ''}>Mojang defaults: what Minecraft's own launcher uses for each version</option>
          <option value="default" ${s.gcPreset === 'default' ? 'selected' : ''}>Java defaults</option>
        </select>
        <div class="hint">Garbage collection pauses are a common cause of stutters in fights.</div>
      </div>
      ${/Windows/.test(navigator.userAgent) ? `<div class="field set-item" data-k="gpu graphics card nvidia amd intel integrated dedicated laptop battery fps">
        <label for="graphics-card">Graphics card</label>
        <select id="graphics-card">
          <option value="auto" ${!s.graphicsCard || s.graphicsCard === 'auto' ? 'selected' : ''}>Auto: Windows decides</option>
          <option value="high" ${s.graphicsCard === 'high' ? 'selected' : ''}>High performance</option>
          <option value="low" ${s.graphicsCard === 'low' ? 'selected' : ''}>Power saving</option>
        </select>
        <div class="hint">For PCs with two graphics cards, like most gaming laptops. Used from the next time Minecraft starts. Auto puts back what Windows had.</div>
      </div>` : ''}
      <div class="field set-item" data-k="minimize tray close hide">
        <label for="after-launch">When the game starts</label>
        <select id="after-launch">
          <option value="keep" ${!s.afterLaunch || s.afterLaunch === 'keep' ? 'selected' : ''}>Keep the launcher open</option>
          <option value="minimize" ${s.afterLaunch === 'minimize' ? 'selected' : ''}>Minimize the launcher</option>
          <option value="tray" ${s.afterLaunch === 'tray' ? 'selected' : ''}>Hide it in the system tray</option>
        </select>
        <div class="hint">It comes back when the game closes. Closing the launcher while you play puts it in the system tray too, and your game keeps running.</div>
      </div>
      <div class="field set-item" data-k="auto join ip address multiplayer">
        <label for="join-server">Join a server on launch</label>
        <input type="text" id="join-server" value="${esc(s.joinServer || '')}" placeholder="Optional, e.g. play.example.net" spellcheck="false">
        <div class="hint">Minecraft connects straight to this server when it starts.</div>
      </div>
      ${state.system.discordAvailable ? `<div class="opt-row set-item" data-k="discord rich presence status activity rpc">
        <div class="grow"><div class="opt-title">Discord status</div><div class="opt-hint">Show "Playing Stellar Client" on your Discord profile, in the launcher and in game, with the server you joined.</div></div>
        <label class="switch-box"><input type="checkbox" id="discord-rpc" class="sr-only" role="switch" aria-label="Discord status" ${s.discordRpc !== false ? 'checked' : ''}><span class="switch ${s.discordRpc !== false ? 'on' : ''}" aria-hidden="true"></span></label>
      </div>` : ''}
      <div class="opt-row set-item" data-k="social friends party messages store privacy online">
        <div class="grow"><div class="opt-title">Stellar Social</div><div class="opt-hint">Friends, parties, messages and the Store. Turned off, the launcher doesn't connect, so it sends nothing about you. In game, the Stellar Social module has its own switch.</div></div>
        <label class="switch-box"><input type="checkbox" id="social-on" class="sr-only" role="switch" aria-label="Stellar Social" ${s.social !== false ? 'checked' : ''}><span class="switch ${s.social !== false ? 'on' : ''}" aria-hidden="true"></span></label>
      </div>
    </section>
    <section class="settings-panel set-sec" id="set-advanced" data-k="expert">
      ${settingsHead('advanced', 'Advanced', 'For tinkering. The defaults are fine for almost everyone.')}
      <div class="field set-item" data-k="jvm flags arguments java">
        <label for="jvm-args">Extra JVM arguments</label>
        <input type="text" id="jvm-args" value="${esc(s.jvmArgs || '')}" placeholder="Optional, e.g. -XX:+AlwaysPreTouch" spellcheck="false">
        <div class="hint">These win over the memory and Java performance settings above.</div>
      </div>
      <div class="field set-item" data-k="java jre jdk runtime path">
        <label for="java">Custom Java path</label>
        <input type="text" id="java" value="${esc(s.javaPath)}" placeholder="Leave empty: Stellar downloads the right Java automatically" spellcheck="false">
      </div>
      ${state.system.devMode ? `<div class="field set-item" data-k="social server websocket friends url">
        <label for="social-url">Stellar Social server</label>
        <input type="text" id="social-url" value="${esc(s.socialUrl || '')}" placeholder="Leave empty to use the official Stellar servers" spellcheck="false">
        <div class="hint">Developer: for testing your own server, e.g. ws://127.0.0.1:8787.</div>
      </div>` : ''}
      <div class="opt-row set-item" data-k="snapshots versions beta">
        <div class="grow"><div class="opt-title">Show snapshot versions</div><div class="opt-hint">List Minecraft snapshots when you create an instance.</div></div>
        <label class="switch-box"><input type="checkbox" id="snapshots" class="sr-only" role="switch" aria-label="Show snapshot versions" ${s.showSnapshots ? 'checked' : ''}><span class="switch ${s.showSnapshots ? 'on' : ''}" aria-hidden="true"></span></label>
      </div>
    </section>
    <section class="settings-panel set-sec" id="set-about" data-k="version update">
      ${settingsHead('about', 'About', 'Stellar Client. Light Years Ahead.')}
      <div class="opt-row set-item about-row" data-k="version update upgrade">
        <img src="logo.png" alt="" class="about-logo">
        <div class="grow"><div class="opt-title">Stellar Launcher ${esc(state.version)}</div><div class="opt-hint upd-line"><span class="upd-dot upd-${esc(status)}" aria-hidden="true"></span>${esc(updateText())}</div></div>
        ${state.update.status === 'ready' || state.update.status === 'waiting' || state.update.status === 'restarting' ? '' : state.update.status === 'dev' ? '' : `<button class="btn btn-sm" data-action="check-update" ${state.update.status === 'checking' ? 'disabled' : ''}>Check for updates</button>`}
      </div>
      <div class="opt-row set-item" data-k="folder files data logs directory">
        <div class="grow"><div class="opt-title">Launcher folder</div><div class="opt-hint">Instances, logs and settings live here.</div></div>
        <button class="btn btn-sm" data-action="open-root">${ICONS.folder} Open folder</button>
      </div>
      <div class="opt-row set-item privacy-row" data-k="privacy data social uuid name github mclo.gs upload tracking">
        <div class="grow"><div class="opt-title">Privacy</div>
          <ul class="privacy-list">
            <li><b>Stellar Social</b> sends your Minecraft name, UUID, online status and the server you're on to your friends. Messages are passed along, not stored. Backups and workshop items are stored only when you choose to upload them.</li>
            <li>News, badges, server rules and the PvP Styles lists are downloaded from GitHub.</li>
            <li>A log is uploaded to mclo.gs only when you press <b>Get share link</b>.</li>
            <li>You can turn Stellar Social off here under Game, and in game with the Stellar Social module in Stellar's menu.</li>
          </ul>
        </div>
      </div>
      <div class="opt-row set-item legal-row" data-k="legal licence license mojang microsoft notices privacy policy">
        <div class="grow"><div class="opt-hint">Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.</div>
          <div class="legal-links"><a href="${STELLAR_DOCS}/PRIVACY.md" target="_blank" rel="noopener">${I.external}Privacy</a><a href="${STELLAR_DOCS}/THIRD_PARTY_NOTICES.md" target="_blank" rel="noopener">${I.external}Licences</a></div>
        </div>
      </div>
    </section>
    <div class="set-empty" hidden><div class="set-empty-orbit" aria-hidden="true"><i></i></div><p>No settings match “<b></b>”.</p><button type="button" class="btn btn-sm" data-set-clear>Clear search</button></div>
    </div>
    <div class="save-bar" role="region" aria-label="Unsaved changes" inert>
      <span class="save-dot" aria-hidden="true"></span><span class="save-count">Unsaved changes</span>
      <span class="grow"></span>
      <button type="button" class="btn btn-ghost btn-sm" data-set-reset>Reset</button>
      <button type="button" class="btn btn-primary btn-sm" data-action="save-settings">${ICONS.check} Save changes</button>
    </div>`;
}

// ---------- friends (Stellar Social) ----------

function socialBadge() {
  const S = window.StellarSocial;
  // The nav renders before the page: an open chat is read already.
  if (state.view === 'friends' && state.socialSelected) S.read(state.socialSelected);
  const n = state.social.incoming.length + state.social.partyInvites.length + S.totalUnread();
  if (n) {
    const b = S.bump('nav-badge', n);
    return `<span class="nav-badge${b.cls}" style="${b.style}">${n > 99 ? '99+' : n}</span>`;
  }
  S.bump('nav-badge', 0);
  const online = state.social.friends.filter((f) => f.online).length;
  const b = S.bump('nav-online', online, 1200);
  return online ? `<span class="nav-count${b.cls}" style="${b.style}">${online}</span>` : '';
}

/** Where a friend is, for the dot colour and the line under their name. Ordered by how available they are. */
function presenceOf(f, long = false) {
  if (!f.online) return { cls: 'offline', text: 'Offline', rank: 9 };
  if (f.status === 'busy') return { cls: 'busy', text: f.server && long ? `Do not disturb · ${f.server}` : 'Do not disturb', rank: 3 };
  if (f.status === 'away') return { cls: 'away', text: 'Away', rank: 2 };
  if (f.server) return { cls: 'ingame', text: long ? `Playing on ${f.server}` : f.server, rank: 0 };
  return { cls: 'online', text: long ? 'Online in the launcher' : 'In the launcher', rank: 1 };
}

/** The server a friend is playing on, if they share it and it can be joined (not singleplayer). */
function joinableServer(f) {
  if (!f?.online || typeof f.server !== 'string') return '';
  const server = f.server.trim();
  if (!server || /^singleplayer$/i.test(server)) return '';
  return /^[A-Za-z0-9.-]+(:\d{1,5})?$/.test(server) ? server : '';
}

/** Join: starts the current instance (the one Launch starts) straight into a friend's server. */
async function joinFriend(uuid) {
  const f = state.social.friends.find((x) => x.uuid === uuid);
  const server = joinableServer(f);
  if (!server) return toast(`${f ? f.name : 'Your friend'} isn't on a server you can join right now`, 'error');
  if (state.running.size) return toast(`Minecraft is already running. Type /stellar join ${server} in game to join ${f.name}.`);
  if (state.installing.size) return toast(`Minecraft is starting. Once it opens, type /stellar join ${server} to join ${f.name}.`);
  const target = launchTarget();
  if (target && !target.stellar) play(target.id, { join: server });
  else playStellar({ join: server });
}

function sortFriends(list) {
  return list.slice().sort((a, b) => presenceOf(a).rank - presenceOf(b).rank || (b.favorite ? 1 : 0) - (a.favorite ? 1 : 0) || a.name.localeCompare(b.name));
}

/** Rank star before a friend's name, only when they have more than the everyone-gets-it Member rank. */
function friendBadge(f) {
  const b = badgesOf({ id: f.uuid, name: f.name });
  return b.rank === 'member' && !b.badges.length ? '' : badgeIcons({ id: f.uuid, name: f.name });
}

function unreadPill(uuid) {
  const S = window.StellarSocial;
  const n = S.unreadOf(uuid);
  const b = S.bump(`unread:${uuid}`, n);
  return n ? `<span class="unread-pill${b.cls}" style="${b.style}" aria-label="${n} unread">${n > 9 ? '9+' : n}</span>` : '';
}

/** One friend row's arrival effects: lights up when they come online, settles when they leave. */
function friendFx(f) {
  const S = window.StellarSocial;
  const on = S.moment(`on:${f.uuid}`, 2000, 'just-online');
  if (on.cls) return on;
  const added = S.moment(`new:${f.uuid}`, 2000, 'just-online');
  if (added.cls) return added;
  const game = S.moment(`game:${f.uuid}`, 1200, 'just-game');
  if (game.cls) return game;
  return S.moment(`off:${f.uuid}`, 900, 'just-off');
}

/** The friends column on the right of every page, like a chat sidebar. */
function renderSocialPane() {
  const el = document.getElementById('social-pane');
  if (!el) return;
  const S = window.StellarSocial;
  const open = Fx.prefs().socialPane !== false;
  document.body.classList.toggle('pane-closed', !open);
  // The Friends page is the full version of this list; don't show it twice.
  document.body.classList.toggle('on-friends', state.view === 'friends');
  const so = state.social;
  const onlineCount = so.friends.filter((f) => f.online).length;
  const pc = S.bump('pane-count', onlineCount, 1200);
  const waiting = so.incoming.length + so.partyInvites.length + S.totalUnread();
  const toggle = `<button class="pane-toggle" data-action="toggle-pane" aria-label="${open ? 'Hide' : 'Show'} friends" title="${open ? 'Hide' : 'Show'} friends">${ICONS.friends}${
    !open && waiting ? `<span class="pane-count is-alert${pc.cls}" style="${pc.style}">${waiting}</span>` : !open && onlineCount ? `<span class="pane-count${pc.cls}" style="${pc.style}">${onlineCount}</span>` : ''
  }</button>`;
  if (!open) {
    S.setHtml(el, toggle);
    return;
  }
  let body;
  if (so.status !== 'online') {
    const text = {
      not_configured: 'Friends and parties turn on when the Stellar servers launch.',
      auth_failed: 'Sign in with Microsoft to see your friends.',
      signed_out: 'Sign in with Microsoft to see your friends.',
      connecting: 'Connecting…',
      offline: 'Friends are offline right now',
      disabled: 'Stellar Social is off. Turn it on in Settings.',
      outdated: 'Friends are offline right now',
    }[so.status] || '';
    // Social being unreachable is quiet: one line, no spinner (it keeps trying in the background).
    body = so.status === 'offline' || so.status === 'outdated' || so.status === 'disabled'
      ? `<div class="pane-quiet"><i aria-hidden="true"></i>${esc(text)}</div>`
      : `<div class="pane-empty"><div class="pane-orbit" aria-hidden="true"><i></i></div><p>${esc(text)}</p></div>`;
  } else {
    const sorted = sortFriends(so.friends);
    const online = sorted.filter((f) => f.online);
    const offline = sorted.filter((f) => !f.online);
    const row = (f) => {
      const p = presenceOf(f);
      const fx = friendFx(f);
      const html = `<button class="pane-friend is-${p.cls}${fx.cls}" style="${fx.style}" data-pane-friend="${esc(f.uuid)}" title="Message ${esc(f.name)}">${personTile(f.name, p.cls)}<span class="grow"><span class="pf-name">${friendBadge(f)}${esc(f.name)}</span><span class="pf-where ${p.cls === 'ingame' ? 'playing' : ''}">${p.cls === 'ingame' ? S.ICON.game : ''}${esc(p.text)}</span></span>${unreadPill(f.uuid)}</button>`;
      const server = joinableServer(f);
      return server
        ? `<div class="pane-row">${html}<button class="pane-join" data-join-friend="${esc(f.uuid)}" data-sound="on" title="Join ${esc(f.name)} on ${esc(server)}" aria-label="Join ${esc(f.name)} on ${esc(server)}">Join</button></div>`
        : html;
    };
    const reqs = so.incoming.length + so.partyInvites.length;
    const rq = S.moment('req', 1400, 'just-req');
    body = `
      ${reqs ? `<button class="pane-alert${rq.cls}" style="${rq.style}" data-nav="friends" data-sound="nav"><span class="nav-badge">${reqs}</span>${reqs === 1 ? 'New request' : 'New requests'}<span class="pane-alert-go">${ICONS.back}</span></button>` : ''}
      ${online.length ? `<div class="pane-label">Online <span>${online.length}</span></div>${online.map(row).join('')}` : ''}
      ${offline.length ? `<div class="pane-label">Offline <span>${offline.length}</span></div>${offline.map(row).join('')}` : ''}
      ${so.friends.length ? '' : '<div class="pane-empty"><p>No friends yet. Add someone on the Friends page.</p></div>'}`;
  }
  S.setHtml(el, `
    <div class="pane-head"><span>Friends${so.status === 'online' && so.friends.length ? ` <span class="pane-online"><i></i>${onlineCount}</span>` : ''}</span>${toggle}</div>
    <div class="pane-list">${body}</div>
    <button class="pane-add" data-nav="friends">${ICONS.plus} Add friend</button>`, '[data-pane-friend]', 'data-pane-friend');
}

/** A player's coloured initials tile. presence: true/false (online/offline) or a presenceOf() class. */
function personTile(name, presence) {
  const cls = presence === undefined ? null : presence === true ? 'online' : presence === false ? 'offline' : presence;
  return `<div class="ptile" style="${tileStyle(name)}">${initials(name)}${cls ? `<i class="pdot ${cls === 'offline' ? '' : 'on'} is-${cls}"></i>` : ''}</div>`;
}

function chatTime(at) {
  return at ? new Date(at).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) : '';
}

/**
 * A chat log as bubbles. Messages from the same person within a few minutes group together;
 * the newest just-arrived ones slide in. key = the friend's uuid or 'party'; names = show who said it.
 */
function chatHtml(lines, empty, key = '', names = true) {
  const S = window.StellarSocial;
  if (!lines.length) return `<div class="chat-empty faint"><span class="chat-empty-star" aria-hidden="true">${S.ICON.online}</span>${esc(empty)}</div>`;
  const same = (a, b) => a && b && a.from === b.from && !!a.mine === !!b.mine && Math.abs((b.at || 0) - (a.at || 0)) < 5 * 60000;
  return lines
    .map((l, i) => {
      const first = !same(lines[i - 1], l);
      const last = !same(l, lines[i + 1]);
      const fx = S.message(key, l);
      const time = chatTime(l.at);
      return `<div class="chat-line ${l.mine ? 'mine' : 'theirs'}${first ? ' head' : ' cont'}${last ? ' tail' : ''}${fx.cls}" style="${fx.style}"${time ? ` title="${esc(time)}"` : ''}>${
        names && first && !l.mine ? `<span class="chat-from">${esc(l.from)}</span>` : ''
      }<span class="chat-text">${esc(l.text)}</span>${last && time ? `<span class="chat-time">${esc(time)}</span>` : ''}</div>`;
    })
    .join('');
}

function viewFriends() {
  const S = window.StellarSocial;
  const so = state.social;
  const head = `<div class="page-head"><h1>Friends</h1><span class="social-status ${so.status}">${esc(so.label || '')}</span></div>`;
  if (so.status !== 'online') {
    const detail = {
      not_configured: 'Friends, parties and messages turn on when the Stellar servers launch.',
      auth_failed: 'Social needs a Microsoft account. Sign in from the account menu.',
      signed_out: 'Social needs a Microsoft account. Sign in from the account menu.',
      connecting: 'Your friends list will appear in a moment.',
      offline: "Stellar Social can't be reached. It keeps trying in the background, so there's nothing you need to do.",
      disabled: 'You turned Stellar Social off in Settings, so the launcher stays offline. Turn it on to see friends, parties and messages.',
      outdated: 'The Stellar Social server needs an update before the launcher can sign in. Try again later.',
    }[so.status] || '';
    return `${head}<div class="panel empty">${ICONS.friends.replace('class="ph"', 'class="ph empty-icon"')}<h2>${esc(so.label || '')}</h2><p class="muted">${esc(detail)}</p></div>`;
  }

  const sel = so.friends.find((f) => f.uuid === state.socialSelected);
  // Opening a chat reads it.
  if (sel) S.read(sel.uuid);
  if (S.changed('friends-sel', state.socialSelected)) S.mark('friends-sel');

  const rq = S.moment('req', 1400, 'just-req');
  const requests = so.incoming
    .map((p) => `<div class="frow req${rq.cls}" style="${rq.style}">${personTile(p.name)}<div class="grow"><div class="fname">${esc(p.name)}</div><div class="faint">wants to be friends</div></div>
      <button class="btn btn-sm btn-primary" data-social="friend_accept" data-uuid="${esc(p.uuid)}" data-sound="on">Accept</button>
      <button class="btn btn-sm btn-icon-sm" data-social="friend_decline" data-uuid="${esc(p.uuid)}" aria-label="Decline">${ICONS.x}</button></div>`)
    .join('');
  const pending = so.outgoing
    .map((p) => `<div class="frow dim">${personTile(p.name)}<div class="grow"><div class="fname">${esc(p.name)}</div><div class="faint pending-dots">request sent<span aria-hidden="true"><i></i><i></i><i></i></span></div></div>
      <button class="btn btn-sm" data-social="friend_cancel" data-uuid="${esc(p.uuid)}">Cancel</button></div>`)
    .join('');
  const friendRow = (f) => {
    const p = presenceOf(f, true);
    const fx = friendFx(f);
    return `<button class="frow friend is-${p.cls}${state.socialSelected === f.uuid ? ' selected' : ''}${fx.cls}" style="${fx.style}" data-select-friend="${esc(f.uuid)}">${personTile(f.name, p.cls)}
        <div class="grow"><div class="fname ${f.online ? '' : 'dim'}">${f.favorite ? '<span class="fav">★</span> ' : ''}${friendBadge(f)}${esc(f.name)}</div><div class="faint pf-where ${p.cls === 'ingame' ? 'playing' : ''}">${p.cls === 'ingame' ? S.ICON.game : ''}${esc(p.text)}</div></div>
        ${unreadPill(f.uuid)}</button>`;
  };
  const sorted = sortFriends(so.friends);
  const onlineList = sorted.filter((f) => f.online);
  const offlineList = sorted.filter((f) => !f.online);
  const online = onlineList.length;

  const inParty = (uuid) => so.party?.members.some((m) => m.uuid === uuid);
  const leader = so.party && so.self && so.party.leader === so.self.uuid;
  const enter = S.moment('friends-sel', 520, 'chat-enter');
  const messages = sel
    ? (() => {
        const p = presenceOf(sel, true);
        return `<div class="panel social-card msg-card${enter.cls}" style="${enter.style}">
        <div class="row msg-head" style="justify-content:space-between">
          <div class="row">${personTile(sel.name, p.cls)}<div><div class="fname">${friendBadge(sel)}${esc(sel.name)}</div>
          <div class="faint pf-where ${p.cls === 'ingame' ? 'playing' : ''}">${p.cls === 'ingame' ? S.ICON.game : ''}${esc(p.text)}</div></div></div>
          <div class="row">
            ${joinableServer(sel) ? `<button class="btn btn-sm btn-primary" data-join-friend="${esc(sel.uuid)}" data-sound="on" title="Start Minecraft and join ${esc(joinableServer(sel))}">${S.ICON.game} Join</button>` : ''}
            ${sel.online && !inParty(sel.uuid) && (!so.party || leader) ? `<button class="btn btn-sm" data-social="party_invite" data-uuid="${esc(sel.uuid)}" data-sound="send">Invite to party</button>` : ''}
            <button class="btn btn-sm btn-ghost" data-remove-friend="${esc(sel.uuid)}">Remove</button>
          </div>
        </div>
        <div class="chat" id="dm-log" data-uuid="${esc(sel.uuid)}">${chatHtml(so.dms[sel.uuid] || [], sel.online ? `No messages yet. Say hi to ${sel.name}!` : sel.name + ' is offline.', sel.uuid, false)}</div>
        <form class="chat-form" data-form="dm"><input type="text" id="social-dm" maxlength="256" placeholder="${sel.online ? 'Message ' + esc(sel.name) + '…' : "Can't message offline friends"}" ${sel.online ? '' : 'disabled'} autocomplete="off"><button class="btn btn-primary chat-send" aria-label="Send" data-sound="send" ${sel.online ? '' : 'disabled'}>${S.ICON.send}</button></form>
      </div>`;
      })()
    : `<div class="panel social-card msg-card empty-sm"><div class="chat-pick"><span class="chat-empty-star" aria-hidden="true">${S.ICON.message}</span><p class="muted">Pick a friend to message them or invite them to your party.</p></div></div>`;

  let party;
  if (so.party) {
    const members = so.party.members
      .map((m) => {
        const isLeader = m.uuid === so.party.leader;
        const me = so.self && m.uuid === so.self.uuid;
        return `<div class="frow">${personTile(m.name, m.online ? (m.server ? 'ingame' : 'online') : 'offline')}<div class="grow"><div class="fname">${isLeader ? '<span class="crown">♛</span> ' : ''}${esc(m.name)}${me ? ' <span class="faint">(you)</span>' : ''}</div>
          <div class="faint">${esc(m.server || 'Online')}</div></div>
          ${leader && !me ? `<button class="btn btn-sm" data-social="party_promote" data-uuid="${esc(m.uuid)}">Make leader</button><button class="btn btn-sm btn-ghost" data-social="party_kick" data-uuid="${esc(m.uuid)}">Kick</button>` : ''}</div>`;
      })
      .join('');
    const invited = so.party.invites.map((p) => `<div class="frow dim">${personTile(p.name)}<div class="grow"><div class="fname">${esc(p.name)}</div><div class="faint pending-dots">invited<span aria-hidden="true"><i></i><i></i><i></i></span></div></div></div>`).join('');
    party = `<div class="panel social-card">
        <div class="row" style="justify-content:space-between"><h2>Party <span class="faint">${so.party.members.length}/8</span></h2><button class="btn btn-sm btn-ghost" data-social="party_leave">Leave</button></div>
        ${members}${invited}
        <div class="chat chat-sm" id="party-log">${chatHtml(so.partyChat, 'Party chat shows here and in game.', 'party', true)}</div>
        <form class="chat-form" data-form="party"><input type="text" id="social-party" maxlength="256" placeholder="Message your party…" autocomplete="off"><button class="btn btn-primary chat-send" aria-label="Send" data-sound="send">${S.ICON.send}</button></form>
      </div>`;
  } else {
    const invites = so.partyInvites
      .map((i) => `<div class="frow req${rq.cls}" style="${rq.style}">${personTile(i.from.name)}<div class="grow"><div class="fname">${esc(i.from.name)}'s party</div><div class="faint">${i.size} ${i.size === 1 ? 'player' : 'players'}</div></div>
        <button class="btn btn-sm btn-primary" data-social="party_accept" data-id="${esc(i.id)}" data-sound="on">Join</button>
        <button class="btn btn-sm btn-icon-sm" data-social="party_decline" data-id="${esc(i.id)}" aria-label="Decline">${ICONS.x}</button></div>`)
      .join('');
    party = `<div class="panel social-card"><h2>Party</h2>${invites || '<p class="muted" style="margin:0">Not in a party. Pick an online friend and invite them, then queue together.</p>'}</div>`;
  }

  return `${head}
    <div class="social-grid">
      <div class="panel social-card">
        <form class="row" data-form="add-friend"><input type="text" id="social-add" maxlength="16" placeholder="Add a friend by Minecraft name" spellcheck="false" autocomplete="off"><button class="btn btn-primary" data-sound="send">Add</button></form>
        ${requests ? `<div class="section-label">Requests</div>${requests}` : ''}
        ${pending}
        <div class="section-label">Friends <span class="faint">${online} of ${so.friends.length} online</span></div>
        ${so.friends.length ? `${onlineList.map(friendRow).join('')}${online && offlineList.length ? '<div class="friend-sep" aria-hidden="true"></div>' : ''}${offlineList.map(friendRow).join('')}` : '<p class="muted">No friends yet. Add someone by their Minecraft name.</p>'}
      </div>
      <div class="social-side">${party}${messages}</div>
    </div>`;
}

const STELLAR_DOCS = 'https://github.com/superlavaman1000/Stellar-client1/blob/main';

function updateText() {
  const u = state.update;
  return {
    dev: 'Running from source: updates come from git.',
    checking: 'Checking for updates…',
    current: "You're on the latest version.",
    held: `Version ${u.version} is available. It downloads when your game closes.`,
    downloading: `Downloading ${u.version || 'update'} (${u.percent || 0}%)…`,
    ready: `Version ${u.version} is ready to install.`,
    waiting: `Version ${u.version} is ready. It installs when your game closes.`,
    restarting: `Restarting to update to ${u.version}…`,
    blocked: u.blocked
      ? `Windows didn't let version ${u.version} install yet, so you're still on this version. It tries again the next time the launcher opens.`
      : `Version ${u.version} couldn't start installing. It tries again the next time the launcher opens.`,
    error: u.error || "Couldn't check for updates right now. Try again later.",
  }[u.status] || 'Updates install automatically.';
}

function render() {
  renderNav();
  renderGate();
  const views = { home: viewHome, library: viewLibrary, instance: viewInstance, browse: viewBrowse, wardrobe: viewWardrobe, shop: viewShop, friends: viewFriends, settings: viewSettings };
  // Social updates and game log lines re-render often; keep whatever is being typed (and where the caret is).
  const kept = {};
  for (const id of ['social-add', 'social-dm', 'social-party', 'browse-query', 'pvp-query']) {
    const el = document.getElementById(id);
    if (el) kept[id] = el.value;
  }
  const focused = document.activeElement?.id;
  const caret = document.activeElement && typeof document.activeElement.selectionStart === 'number'
    ? [document.activeElement.selectionStart, document.activeElement.selectionEnd] : null;
  const oldModel = document.getElementById('skin-slot');
  const oldBackdrop = document.getElementById('hero-bg');
  Shell.beforeRender();
  document.getElementById('view').innerHTML = (views[state.view] || viewHome)();
  // Keep the same 3D player across re-renders (progress updates) so it doesn't jump.
  const newModel = document.getElementById('skin-slot');
  if (oldModel && newModel && oldModel.dataset.key === newModel.dataset.key) newModel.replaceWith(oldModel);
  // The hero's End backdrop keeps crossfading through re-renders instead of starting over.
  const newBackdrop = document.getElementById('hero-bg');
  if (oldBackdrop && newBackdrop) newBackdrop.replaceWith(oldBackdrop);
  // the 3D player (Home and Cosmetics share it; it pauses on other pages)
  Stage3D.place();
  if (state.view === 'home') startSpin();
  for (const [id, value] of Object.entries(kept)) {
    const el = document.getElementById(id);
    if (el) el.value = value;
  }
  if (focused && kept[focused] !== undefined) {
    const el = document.getElementById(focused);
    if (el) {
      el.focus();
      if (caret) try { el.setSelectionRange(caret[0], caret[1]); } catch {}
    }
  }
  for (const id of ['dm-log', 'party-log']) {
    const el = document.getElementById(id);
    if (el) el.scrollTop = el.scrollHeight;
  }
  const consoleEl = document.getElementById('console');
  if (consoleEl) consoleEl.scrollTop = consoleEl.scrollHeight;
  if (state.view === 'browse') bindBrowse();
  if (document.getElementById('gate').hidden) document.querySelector('.hero-logo-slot')?.append(heroLogo());
  // Settings: tabs, search, slider bubbles, unsaved-changes bar (parts/settings.js).
  Shell.afterRender(state.view);
  for (const r of document.querySelectorAll('input[type="range"]')) fillRange(r);
}

function fillRange(r) {
  r.style.setProperty('--fill', `${((r.value - r.min) / (r.max - r.min)) * 100}%`);
  Shell.syncRange(r);
}
document.addEventListener('input', (e) => {
  if (e.target.matches?.('input[type="range"]')) fillRange(e.target);
});

// ---------- browse ----------

let searchTimer = null;
let searchSeq = 0;
let browseObserver = null;

function bindBrowse() {
  const b = state.browse;
  const page = document.querySelector('.br-page');
  const input = document.getElementById('browse-query');
  const clearSearch = () => {
    if (!b.query) return;
    b.query = '';
    if (input) {
      input.value = '';
      input.focus();
    }
    clearTimeout(searchTimer);
    runSearch();
  };
  input?.addEventListener('input', () => {
    b.query = input.value;
    page?.classList.toggle('has-query', !!input.value);
    clearTimeout(searchTimer);
    searchTimer = setTimeout(runSearch, 300);
  });
  input?.addEventListener('keydown', (e) => {
    if (e.key === 'Enter') {
      clearTimeout(searchTimer);
      runSearch();
    } else if (e.key === 'Escape' && input.value) {
      e.stopPropagation();
      clearSearch();
    }
  });
  document.getElementById('browse-type').addEventListener('click', (e) => {
    const btn = e.target.closest('button[data-type]');
    if (!btn || btn.dataset.type === b.type) return;
    b.type = btn.dataset.type;
    b.results = null;
    b.error = null;
    render();
    runSearch();
  });
  document.getElementById('browse-target')?.addEventListener('change', (e) => {
    b.target = e.target.value;
    b.results = null;
    if (!refreshBrowse()) render();
    runSearch();
  });
  page?.addEventListener('click', (e) => {
    const sortBtn = e.target.closest('[data-br-sort]');
    if (sortBtn) {
      const current = b.sort || (b.query ? 'relevance' : 'downloads');
      if (sortBtn.dataset.brSort === current) return;
      b.sort = sortBtn.dataset.brSort;
      for (const x of sortBtn.parentElement.querySelectorAll('[data-br-sort]')) x.setAttribute('aria-pressed', String(x === sortBtn));
      window.StellarBrowse?.syncSegs(sortBtn.parentElement.parentElement);
      runSearch();
    } else if (e.target.closest('[data-br-clear]')) clearSearch();
    else if (e.target.closest('[data-br-more]')) runSearch(true);
    else if (e.target.closest('[data-br-retry]')) runSearch();
    else if (e.target.closest('[data-pvp-style]')) openPvpStyle(e.target.closest('[data-pvp-style]').dataset.pvpStyle);
    else if (e.target.closest('[data-pvp-all]')) {
      b.pvp.style = null;
      render();
      document.getElementById('view').scrollTo({ top: 0, behavior: 'instant' });
    } else if (e.target.closest('[data-pvp-bulk]')) confirmPvpBulk();
    else if (e.target.closest('[data-pvp-retry]')) {
      loadPvpStyles(true);
      render();
    }
    else if (e.target.closest('[data-pvp-clear]')) {
      pvpQuery.value = '';
      pvpQuery.focus();
      filterPvpStyles('');
    }
  });
  // PvP Styles: the style search filters in place, Enter opens the only match.
  const pvpQuery = document.getElementById('pvp-query');
  pvpQuery?.addEventListener('input', () => filterPvpStyles(pvpQuery.value));
  pvpQuery?.addEventListener('keydown', (e) => {
    if (e.key === 'Escape' && pvpQuery.value) {
      e.stopPropagation();
      pvpQuery.value = '';
      filterPvpStyles('');
    } else if (e.key === 'Enter') {
      const hits = (b.pvp.data?.styles || []).filter((s) => pvpMatches(s, pvpQuery.value));
      if (hits.length === 1) openPvpStyle(hits[0].id);
    }
  });
  // Infinite scroll: the next page loads as the end of the list comes into view.
  browseObserver?.disconnect();
  browseObserver = null;
  const more = document.getElementById('br-more');
  if (more && 'IntersectionObserver' in window) {
    browseObserver = new IntersectionObserver(
      (entries) => {
        if (entries.some((en) => en.isIntersecting) && more.querySelector('[data-br-more]:not([disabled])')) runSearch(true);
      },
      { root: document.getElementById('view'), rootMargin: '0px 0px 480px 0px' }
    );
    browseObserver.observe(more);
  }
}

function browseSearchOpts(offset = 0) {
  const b = state.browse;
  const target = state.instances.find((i) => i.id === b.target);
  return {
    query: b.query,
    type: b.type,
    mcVersion: b.type !== 'modpack' ? target?.mcVersion : undefined,
    loader: b.type === 'mod' ? 'fabric' : undefined,
    sort: b.sort || (b.query ? 'relevance' : 'downloads'),
    offset,
  };
}

/** Searches Modrinth. append = fetch the next page onto the current results (infinite scroll). */
async function runSearch(append = false) {
  const b = state.browse;
  if (append === true) {
    if (b.loading || b.error || !b.results || b.results.length >= b.total) return;
  } else append = false;
  const seq = append ? searchSeq : ++searchSeq;
  if (b.type === 'pvp') {
    // Not a Modrinth search: the style catalogue loads once and the page draws from it.
    b.results = [];
    loadPvpStyles();
    return;
  }
  if (b.type === 'opt') {
    // Not a search either: the vetted list for the picked instance (main/optimizations.js).
    b.results = [];
    if (b.target && !state.opt[b.target]) loadOptimizations(b.target);
    return;
  }
  const target = state.instances.find((i) => i.id === b.target);
  if (b.type !== 'modpack' && !target && !state.instances.some((i) => b.type === 'resourcepack' || i.loader === 'fabric')) {
    b.results = [];
    render();
    return;
  }
  b.loading = true;
  b.appending = append;
  b.error = null;
  if (state.view === 'browse') refreshBrowse('busy');
  try {
    const res = await api.modrinth.search(browseSearchOpts(append ? b.results.length : 0));
    if (seq !== searchSeq) return;
    if (append) {
      const have = new Set(b.results.map((h) => h.id));
      b.results = b.results.concat(res.hits.filter((h) => !have.has(h.id)));
      // A page of nothing but repeats means the list ran out.
      if (res.hits.every((h) => have.has(h.id))) b.total = b.results.length;
      else b.total = res.total;
    } else {
      b.results = res.hits;
      b.total = res.total;
    }
  } catch (err) {
    if (seq !== searchSeq) return;
    if (append) toast(`Couldn't load more: ${cleanError(err)}`, 'error');
    else b.error = `Couldn't reach Modrinth: ${cleanError(err)}`;
  } finally {
    if (seq === searchSeq) {
      b.loading = false;
      b.appending = false;
    }
  }
  if (state.view !== 'browse') return;
  if (refreshBrowse(append ? 'append' : 'all')) {
    const view = document.getElementById('view');
    if (!append) {
      // Back to the top of the new results, unless the list is already in view.
      const grid = document.getElementById('br-results');
      const sticky = document.querySelector('.br-sticky');
      if (grid && sticky && grid.getBoundingClientRect().top < sticky.getBoundingClientRect().bottom) {
        view.scrollTo({ top: 0, behavior: Fx.motionOn() ? 'smooth' : 'auto' });
      }
    } else {
      // Tall windows: keep filling until the list reaches past the bottom.
      const more = document.getElementById('br-more');
      if (more && more.getBoundingClientRect().top < view.getBoundingClientRect().bottom + 200) setTimeout(() => runSearch(true), 60);
    }
    return;
  }
  const focused = document.activeElement?.id === 'browse-query';
  const caret = focused ? document.activeElement.selectionStart : null;
  render();
  document.getElementById('view').scrollTo({ top: 0, behavior: 'instant' });
  if (focused) {
    const input = document.getElementById('browse-query');
    input.focus();
    input.setSelectionRange(caret, caret);
  }
}

/**
 * Installs one Browse result. kind: on PvP Styles, whether the card is a mod or a resource pack.
 * opts.quiet skips the "Installed" toast (PvP Styles' "Install all" shows one for the lot);
 * opts.target installs somewhere other than the picked instance. Resolves true when it installed.
 */
async function installFromBrowse(projectId, kind, opts = {}) {
  const b = state.browse;
  const Br = window.StellarBrowse;
  if (b.busy.has(projectId)) return false;
  // What and where, as they were on the click: switching tab or target mid-install mustn't change them.
  const type = b.type === 'pvp' ? (kind === 'resourcepack' ? 'resourcepack' : 'mod') : b.type;
  const target = opts.target || b.target;
  const say = opts.quiet ? () => {} : toast;
  b.busy.add(projectId);
  Br?.installStart(projectId);
  if (!patchInstall(projectId) && state.view === 'browse') render();
  if (b.type === 'pvp') patchPvpBulk();
  let ok = false;
  try {
    if (type === 'mod') {
      const added = await api.mods.install(target, projectId);
      b.done.add(`${target}:${projectId}`);
      const extra = added.length - 1;
      ok = true;
      say(`Installed ${added[0]?.title || 'mod'}${extra > 0 ? ` and ${extra} required mod${extra > 1 ? 's' : ''}` : ''}`, '', 'installed');
    } else if (type === 'resourcepack' || type === 'shader') {
      const res = await api.mods.installPack(target, projectId, type);
      b.done.add(`${target}:${projectId}`);
      const where = type === 'shader' ? 'Options > Video Settings > Shader Packs' : 'Options > Resource Packs';
      const extra = res.addedMods.length ? ` (and ${res.addedMods.join(', ')})` : '';
      const older = res.otherVersion ? ' It was made for another Minecraft version, so it may look a little off.' : '';
      ok = true;
      say(`Installed ${res.title}${extra}. Turn it on in ${where}.${older}`, '', 'installed');
    } else {
      toast('Downloading modpack. This can take a minute…');
      const inst = await api.modrinth.installModpack(projectId);
      b.done.add(`${target}:${projectId}`);
      ok = true;
      toast(`Created instance ${inst.name}`, '', 'installed');
    }
    await reloadInstances();
  } catch (err) {
    toast(cleanError(err), 'error');
  } finally {
    b.busy.delete(projectId);
    if (type === 'modpack') b.packProgress = null;
    Br?.installEnd(projectId, ok);
    if (state.view === 'browse') {
      const card = patchInstall(projectId);
      if (card) Br?.[ok ? 'celebrate' : 'shake'](card);
      else render();
      if (b.type === 'pvp') patchPvpBulk();
    }
  }
  return ok;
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

// ---------- profile settings ----------
// The Settings button on a profile, laid out like the Modrinth App's instance settings: "<profile> > Settings",
// Profile (General, Installation) and Game (Java and memory, Window, Launch hooks) tabs. A Game tab uses the
// launcher's Settings until you press Customize, and then only for this profile (main/profile-settings.js).
// Changes save as you make them.

const PS_GROUPS = [
  ['Profile', [['general', 'General', 'about'], ['install', 'Installation', 'repair']]],
  ['Game', [['java', 'Java and memory', 'advanced'], ['window', 'Window', 'appearance'], ['hooks', 'Launch hooks', 'game']]],
];
const ps = { id: null, tab: 'general', install: null, editing: false, javaTest: '', javas: null, detecting: false, exp: null };

function psSize(bytes) {
  const b = Number(bytes) || 0;
  if (b >= 1024 ** 3) return `${(b / 1024 ** 3).toFixed(1)} GB`;
  if (b >= 1024 ** 2) return `${Math.round(b / 1024 ** 2)} MB`;
  if (b >= 1024) return `${Math.round(b / 1024)} KB`;
  return `${b} B`;
}

/** Export profile: what it would hold (ticks), the button and how it went. */
function psExport() {
  const x = ps.exp;
  if (!x || !x.parts) return `<div class="opt-hint">${x?.error ? esc(x.error) : 'Looking at this profile\u2026'}</div>`;
  const rows = x.parts.map((p) => `<label class="ps-check${p.count ? '' : ' is-empty'}"><input type="checkbox" data-ps-part="${esc(p.key)}" ${x.picks[p.key] ? 'checked' : ''} ${p.count && !x.busy ? '' : 'disabled'}>
      <span>${esc(p.label)}</span><span class="faint">${p.count ? `${p.count} ${p.count === 1 ? 'file' : 'files'} \u00b7 ${psSize(p.bytes)}` : 'none'}</span></label>`).join('');
  const status = x.busy
    ? `<span class="br-spin" aria-hidden="true"></span>${esc(x.stage || 'Exporting')}${x.total ? ` ${x.done}/${x.total}` : ''}`
    : x.result
      ? `${I.check} Saved ${esc(x.result.name)} (${psSize(x.result.bytes)}).`
      : '';
  return `<div class="ps-export-parts">${rows}</div>
    <div class="ps-export-go">
      <button type="button" class="btn btn-sm btn-primary" data-ps-action="export" ${x.busy || !Object.values(x.picks).some(Boolean) ? 'disabled' : ''}>${I.send} Export\u2026</button>
      <span class="ps-export-status" role="status">${status}</span>
    </div>`;
}

async function psLoadExport() {
  ps.exp = { parts: null, picks: {}, busy: false };
  try {
    const parts = await api.instances.exportInfo(ps.id);
    ps.exp = { parts, picks: Object.fromEntries(parts.map((p) => [p.key, p.on && p.count > 0])), busy: false };
  } catch (err) {
    ps.exp = { error: `Couldn\u2019t read this profile: ${cleanError(err)}` };
  }
  if (ps.tab === 'general') psRender();
}

api.instances.onExportProgress((p) => {
  if (!ps.exp || p.id !== ps.id || !ps.exp.busy) return;
  Object.assign(ps.exp, { stage: p.stage, done: p.done, total: p.total });
  const el = document.querySelector('#modal-root .ps-export-status');
  if (el) el.innerHTML = `<span class="br-spin" aria-hidden="true"></span>${esc(p.stage || 'Exporting')}${p.total ? ` ${p.done}/${p.total}` : ''}`;
});

function psInst() {
  return state.instances.find((i) => i.id === ps.id);
}

function psOwn(inst) {
  return { window: null, javaPath: null, memoryMb: null, gcPreset: null, javaArgs: null, env: null, hooks: null, graphicsBackend: null, ...(inst.settings || {}) };
}

/** A Game tab's head: what it's using, and Launcher settings / Customize (or Use launcher settings). */
function psHead(title, custom, group) {
  return `<div class="ps-sec-head">
      <div class="grow"><h3>${esc(title)}</h3><div class="opt-hint">${custom ? 'Customized for this profile.' : 'Using the defaults from your launcher settings.'}</div></div>
      <button type="button" class="btn btn-sm" data-ps-action="app-settings">${ICONS.settings} Launcher settings</button>
      ${custom
        ? `<button type="button" class="btn btn-sm" data-ps-reset="${group}">Use launcher settings</button>`
        : `<button type="button" class="btn btn-sm btn-primary" data-ps-custom="${group}">${ICONS.settings} Customize</button>`}
    </div>`;
}

function psField(label, hint, control) {
  return `<div class="ps-field"><div class="ps-label">${esc(label)}</div>${hint ? `<div class="opt-hint">${hint}</div>` : ''}${control}</div>`;
}

function psGeneral(inst) {
  const busy = statusOf(inst.id) !== 'idle';
  return `<div class="ps-general">
    <div class="grow">
      ${psField('Name', '', `<input type="text" id="ps-name" value="${esc(inst.name)}" maxlength="40" spellcheck="false" data-ps-field="name">`)}
      ${psField('Duplicate', '', `<button type="button" class="btn btn-sm" data-ps-action="duplicate" ${busy ? 'disabled title="Close the game first"' : ''}>${I.copy} Duplicate</button>
        <div class="opt-hint ps-after">Creates a copy of this profile, including worlds, configs, mods and settings.${inst.stellar ? ' The copy is a normal profile with Add Stellar on.' : ''}</div>`)}
      ${psField('Export profile', 'Saves this profile as a <b>.mrpack</b> file you can send to friends. They open it with <b>Import</b> in Stellar Launcher, or in the Modrinth App or Prism Launcher. Mods and packs from Modrinth go in as download links, so the file stays small. Account and login files and this PC\u2019s Java and launch settings are never included.', psExport())}
      ${psField('Delete profile', '', `<button type="button" class="btn btn-sm btn-danger-solid" data-ps-action="delete" ${busy ? 'disabled title="Close the game first"' : ''}>${ICONS.trash} Delete profile</button>
        <div class="opt-hint ps-after">Permanently deletes this profile from your PC, including your worlds, configs and everything installed. Once deleted it can't be recovered.</div>`)}
    </div>
    <div class="ps-icon-card">
      <div class="ps-icon">${tileHtml(inst, true)}</div>
      <div class="ps-icon-btns">
        <button type="button" class="btn btn-sm" data-ps-action="icon">${ICONS.download} Upload</button>
        ${inst.icon ? '<button type="button" class="btn btn-sm" data-ps-action="icon-clear">Remove</button>' : ''}
      </div>
    </div>
  </div>`;
}

function psInstall(inst) {
  const busy = statusOf(inst.id) !== 'idle';
  const info = `<h3>Installation info</h3>
    <div class="ps-info">
      <div><span>Platform</span><b>${inst.loader === 'fabric' ? 'Fabric' : 'Vanilla'}</b></div>
      <div><span>Game version</span><b>${esc(inst.mcVersion)}</b></div>
      ${inst.loader === 'fabric' ? `<div><span>Fabric version</span><b>${esc(inst.loaderVersion || 'Newest')}</b></div>` : ''}
      ${inst.stellar || inst.addStellar ? '<div><span>Stellar Client</span><b>Kept up to date</b></div>' : ''}
    </div>`;
  const repair = `<h3>Repair profile</h3>
    <button type="button" class="btn btn-sm" data-ps-action="repair" ${busy ? 'disabled title="Close the game first"' : ''}>${ICONS.repair} Repair</button>
    <div class="opt-hint ps-after">Checks every Minecraft file for damage and downloads broken or missing ones again. Try it when the game won't start because of the launcher.</div>`;
  let edit = '';
  if (!ps.editing) {
    edit = `<button type="button" class="btn btn-sm btn-warn" data-ps-action="edit" ${busy ? 'disabled title="Close the game first"' : ''}>${I.pen} Edit</button>
      <div class="ps-warn">${I.warning || ''}<span>${inst.stellar ? 'Switching Minecraft version installs Stellar, Fabric and your mods for that version. Your worlds stay.' : 'We don\u2019t recommend changing the installation after installing mods. If you do, the mod fixer checks your mods when you press Play.'}</span></div>`;
  } else if (inst.stellar) {
    const sv = state.stellarVersions;
    const chips = sv
      ? sv.versions.filter((v) => v.available || v.version === sv.current)
          .map((v) => `<button type="button" class="chip-btn${v.version === sv.current ? ' is-on' : ''}" data-stellar-version="${esc(v.version)}">${esc(v.version)}</button>`).join('')
      : '<span class="muted">Loading versions…</span>';
    edit = `<div class="ps-edit">${psField('Minecraft version', 'Stellar Client is made for each of these.', `<div class="ps-chips">${chips}</div>`)}
      <div class="ps-edit-actions"><button type="button" class="btn btn-sm" data-ps-action="edit-cancel">Done</button></div></div>`;
  } else {
    const d = ps.install;
    let form = '<span class="muted">Loading versions…</span>';
    if (d && d.error) form = `<div class="error-box">${esc(d.error)}</div>`;
    else if (d && d.versions) {
      const games = d.loader === 'fabric' ? d.versions.filter((v) => d.fabricGames.includes(v)) : d.versions;
      const loaders = d.loaders || [];
      const same = d.mc === inst.mcVersion && d.loader === inst.loader && (d.loader !== 'fabric' || d.lv === inst.loaderVersion);
      form = `<div class="ps-grid">
          ${psField('Platform', '', `<select id="ps-loader" data-ps-install="loader"><option value="vanilla" ${d.loader === 'vanilla' ? 'selected' : ''}>Vanilla</option><option value="fabric" ${d.loader === 'fabric' ? 'selected' : ''}>Fabric</option></select>`)}
          ${psField('Game version', '', `<select id="ps-mc" data-ps-install="mc">${games.map((v) => `<option ${v === d.mc ? 'selected' : ''}>${esc(v)}</option>`).join('')}</select>`)}
          ${d.loader === 'fabric' ? psField('Fabric version', '', `<select id="ps-lv" data-ps-install="lv">${loaders.length ? loaders.map((l) => `<option value="${esc(l.version)}" ${l.version === d.lv ? 'selected' : ''}>${esc(l.version)}${l.stable ? '' : ' (beta)'}</option>`).join('') : '<option value="">Newest</option>'}</select>`) : ''}
        </div>
        <div class="ps-edit-actions">
          <button type="button" class="btn btn-sm" data-ps-action="edit-cancel">Cancel</button>
          <button type="button" class="btn btn-sm btn-primary" data-ps-action="install" ${same ? 'disabled' : ''}>Save installation</button>
        </div>`;
    }
    edit = `<div class="ps-edit">${form}</div>`;
  }
  return `${info}${edit}${repair}`;
}

function psJava(inst) {
  const o = psOwn(inst);
  const s = state.settings || {};
  const custom = ['javaPath', 'memoryMb', 'gcPreset', 'javaArgs', 'env'].some((k) => o[k] !== null);
  const total = state.totalMemMb || 8192;
  const mem = o.memoryMb ?? s.memoryMb ?? 4096;
  const gc = o.gcPreset ?? s.gcPreset ?? 'optimized';
  const envText = o.env ? Object.entries(o.env).map(([k, v]) => `${k}=${v}`).join('\n') : '';
  const javaList = ps.javas && ps.javas.length
    ? `<div class="ps-javas">${ps.javas.map((j) => `<button type="button" class="ps-java-pick${j.path === o.javaPath ? ' is-on' : ''}" data-ps-java="${esc(j.path)}"><b>${esc(j.version)}</b><span>${esc(j.path)}</span></button>`).join('')}</div>`
    : ps.javas ? '<div class="opt-hint ps-after">No Java found on this PC. The launcher downloads the right one by itself.</div>' : '';
  return `${psHead('Java and memory settings', custom, 'java')}
    <fieldset class="ps-fields" ${custom ? '' : 'disabled'}>
      ${psField('Memory allocation', '', `<div class="row ps-mem">
        <span class="faint">1 GB</span>
        <input type="range" id="ps-mem" min="1024" max="${Math.max(2048, Math.floor(total / 512) * 512)}" step="512" value="${mem}" data-ps-field="memoryMb">
        <span class="faint">${(total / 1024).toFixed(1)} GB</span>
        <input type="text" inputmode="numeric" class="ps-mem-box" id="ps-mem-box" value="${mem}" data-ps-field="memoryBox" aria-label="Memory in MB"><span class="faint">MB</span>
      </div>${mem > total / 2 ? '<div class="mem-warn is-on">More than half your memory. Windows may slow down while you play.</div>' : ''}`)}
      ${psField('Java installation', o.javaPath ? '' : 'Empty: the launcher downloads the right Java for this Minecraft version.', `<div class="row ps-java">
        <input type="text" id="ps-java" value="${esc(o.javaPath || '')}" placeholder="Automatic" spellcheck="false" data-ps-field="javaPath">
        <button type="button" class="btn btn-sm" data-ps-action="java-detect">${ICONS.browse} ${ps.detecting ? 'Detecting…' : 'Detect'}</button>
        <button type="button" class="btn btn-sm" data-ps-action="java-browse">${ICONS.folder} Browse</button>
        <button type="button" class="btn btn-sm" data-ps-action="java-test" ${o.javaPath ? '' : 'disabled'}>Test</button>
      </div>${ps.javaTest ? `<div class="opt-hint ps-after ${/^Works/.test(ps.javaTest) ? 'ps-ok' : ''}">${esc(ps.javaTest)}</div>` : ''}${javaList}`)}
      ${psField('Java arguments', 'Each one starts with "-".', `<input type="text" id="ps-args" value="${esc(o.javaArgs ?? s.jvmArgs ?? '')}" placeholder="Enter Java arguments…" spellcheck="false" data-ps-field="javaArgs">`)}
      ${psField('Environment variables', 'One per line, KEY=value.', `<textarea id="ps-env" rows="3" spellcheck="false" placeholder="Enter environment variables…" data-ps-field="env">${esc(envText)}</textarea>`)}
      ${psField('Java performance', 'How Java collects garbage. Its pauses are a common cause of stutters in fights.', `<select id="ps-gc" data-ps-field="gcPreset">
        <option value="optimized" ${gc === 'optimized' ? 'selected' : ''}>Optimized: tuned G1 for fewer stutters (recommended)</option>
        <option value="lowlatency" ${gc === 'lowlatency' ? 'selected' : ''}>Low latency: ZGC, smoothest frames, uses more memory</option>
        <option value="mojang" ${gc === 'mojang' ? 'selected' : ''}>Mojang defaults: what Minecraft's own launcher uses for each version</option>
        <option value="default" ${gc === 'default' ? 'selected' : ''}>Java defaults</option>
      </select>`)}
    </fieldset>`;
}

/** Minecraft 26.2 and newer can draw with Vulkan or OpenGL. */
const PICKS_GRAPHICS = /^(?:26\.(?:[2-9]|\d\d)|2[7-9]\.|[3-9]\d\.)/;

function psWindow(inst) {
  const gl = psOwn(inst).graphicsBackend;
  // Set by crash help's "Start with OpenGL"; changed back here.
  const graphics = gl || PICKS_GRAPHICS.test(inst.mcVersion)
    ? psField('Graphics API', 'Pick OpenGL if Minecraft crashes with Vulkan. It wins over the choice in the game\u2019s video settings.', `<select id="ps-graphics" data-ps-field="graphicsBackend">
        <option value="" ${gl ? '' : 'selected'}>Chosen in the game\u2019s video settings</option>
        <option value="opengl" ${gl === 'opengl' ? 'selected' : ''}>OpenGL</option>
      </select>`)
    : '';
  const w = psOwn(inst).window;
  const v = w || { fullscreen: false, width: 854, height: 480 };
  return `${psHead('Window settings', Boolean(w), 'window')}
    <fieldset class="ps-fields" ${w ? '' : 'disabled'}>
      <div class="ps-toggle-row"><div class="grow"><div class="ps-label">Fullscreen</div><div class="opt-hint">Make the game start in fullscreen when launched.</div></div>
        <button type="button" class="switch ${v.fullscreen ? 'on' : ''}" role="switch" aria-checked="${v.fullscreen}" aria-label="Fullscreen" data-ps-toggle="fullscreen"></button></div>
      ${psField('Width', 'The width of the game window when launched.', `<input type="text" inputmode="numeric" id="ps-w" value="${v.width}" data-ps-field="width">`)}
      ${psField('Height', 'The height of the game window when launched.', `<input type="text" inputmode="numeric" id="ps-h" value="${v.height}" data-ps-field="height">`)}
    </fieldset>${graphics}`;
}

function psHooks(inst) {
  const h = psOwn(inst).hooks;
  const v = h || { pre: '', wrapper: '', post: '' };
  const vars = /Windows/.test(navigator.userAgent) ? '%INST_DIR%, %INST_NAME%, %INST_ID% and %INST_JAVA%' : '$INST_DIR, $INST_NAME, $INST_ID and $INST_JAVA';
  return `${psHead('Launch hooks', Boolean(h), 'hooks')}
    <div class="opt-hint ps-after">Commands run in this profile's folder. They can use ${vars}.</div>
    <fieldset class="ps-fields" ${h ? '' : 'disabled'}>
      ${psField('Pre-launch', 'Ran before the game is launched. If it fails, the game doesn\u2019t start.', `<input type="text" id="ps-pre" value="${esc(v.pre)}" placeholder="Enter pre-launch command…" spellcheck="false" data-ps-field="pre">`)}
      ${psField('Wrapper', 'Wrapper command for launching Minecraft (Java and its arguments go after it).', `<input type="text" id="ps-wrap" value="${esc(v.wrapper)}" placeholder="Enter wrapper command…" spellcheck="false" data-ps-field="wrapper">`)}
      ${psField('Post-exit', 'Ran after the game closes.', `<input type="text" id="ps-post" value="${esc(v.post)}" placeholder="Enter post-exit command…" spellcheck="false" data-ps-field="post">`)}
    </fieldset>`;
}

function psBodyHtml(inst) {
  if (ps.tab === 'install') return psInstall(inst);
  if (ps.tab === 'window') return psWindow(inst);
  if (ps.tab === 'java') return psJava(inst);
  if (ps.tab === 'hooks') return psHooks(inst);
  return psGeneral(inst);
}

function psRender() {
  const inst = psInst();
  const modal = document.querySelector('#modal-root .ps-modal');
  if (!inst || !modal) return;
  modal.querySelector('.ps-crumb').textContent = inst.name;
  for (const b of modal.querySelectorAll('[data-ps-tab]')) b.setAttribute('aria-selected', String(b.dataset.psTab === ps.tab));
  const body = modal.querySelector('#ps-body');
  const focused = document.activeElement?.id;
  body.innerHTML = psBodyHtml(inst);
  if (focused) document.getElementById(focused)?.focus();
}

/** Saves a change to this profile's settings; the stored settings come back and are shown. */
async function psSave(patch) {
  try {
    const saved = await api.instances.saveSettings(ps.id, patch);
    const i = state.instances.findIndex((x) => x.id === ps.id);
    if (i >= 0) state.instances[i] = saved;
    Fx.play('on');
  } catch (err) {
    toast(cleanError(err), 'error');
  }
  psRender();
}

async function psLoadInstall(inst) {
  if (inst.stellar) {
    if (!state.stellarVersions) {
      try {
        state.stellarVersions = await api.stellar.versions();
      } catch {
        state.stellarVersions = { current: inst.mcVersion, versions: [{ version: inst.mcVersion, available: true }] };
      }
    }
    psRender();
    return;
  }
  ps.install = { loader: inst.loader, mc: inst.mcVersion, lv: inst.loaderVersion };
  try {
    const [list, fabricGames] = await Promise.all([api.versions.list(), api.versions.fabricGames()]);
    const releases = list.filter((v) => v.type === 'release' || (state.settings?.showSnapshots && v.type === 'snapshot')).map((v) => v.id);
    if (!releases.includes(inst.mcVersion)) releases.unshift(inst.mcVersion);
    Object.assign(ps.install, { versions: releases, fabricGames });
    await psLoadLoaders();
  } catch (err) {
    ps.install = { error: `Couldn't load Minecraft versions: ${cleanError(err)}` };
  }
  psRender();
}

async function psLoadLoaders() {
  const d = ps.install;
  if (!d || d.loader !== 'fabric') return;
  try {
    d.loaders = await api.versions.fabricLoaders(d.mc);
    if (!d.loaders.some((l) => l.version === d.lv)) d.lv = (d.loaders.find((l) => l.stable) || d.loaders[0])?.version || '';
  } catch {
    d.loaders = [];
    d.lv = '';
  }
}

async function openProfileSettings(id, tab = 'general') {
  if (!state.settings) state.settings = await api.settings.get().catch(() => ({}));
  if (!state.totalMemMb) state.totalMemMb = (await api.settings.system().catch(() => ({}))).totalMemMb;
  Object.assign(ps, { id, tab, install: null, editing: false, javaTest: '', javas: null, detecting: false, exp: null });
  const inst = psInst();
  if (!inst) return;
  openModal(`
    <div class="ps-top"><h2><span class="ps-crumb">${esc(inst.name)}</span><span class="ps-chev" aria-hidden="true">\u203A</span>Settings</h2>
      <button type="button" class="ps-close" data-action="close-modal" aria-label="Close">${ICONS.x}</button></div>
    <div class="ps-layout">
      <nav class="ps-tabs" role="tablist" aria-label="Profile settings">
        ${PS_GROUPS.map(([group, tabs]) => `<div class="ps-group">${group}</div>${tabs.map(([k, label, ic]) => `<button type="button" role="tab" data-ps-tab="${k}" aria-selected="${k === tab}">${I[ic] || ''}<span>${label}</span></button>`).join('')}`).join('')}
      </nav>
      <div class="ps-body" id="ps-body" role="tabpanel"></div>
    </div>`);
  const modal = document.querySelector('#modal-root .modal');
  modal.classList.add('ps-modal');
  psRender();
  psLoadExport();
  modal.addEventListener('click', psClick);
  modal.addEventListener('change', psChange);
  modal.addEventListener('input', (e) => {
    if (e.target.id === 'ps-mem') {
      const box = document.getElementById('ps-mem-box');
      if (box) box.value = e.target.value;
    }
  });
}

async function psClick(e) {
  const t = e.target.closest('[data-ps-tab],[data-ps-toggle],[data-ps-action],[data-ps-custom],[data-ps-reset],[data-ps-java]');
  if (!t || t.disabled) return;
  const inst = psInst();
  if (!inst) return;
  const o = psOwn(inst);
  const s = state.settings || {};
  if (t.dataset.psTab) {
    if (ps.tab === t.dataset.psTab) return;
    ps.tab = t.dataset.psTab;
    ps.editing = false;
    Fx.play('tab');
    psRender();
    return;
  }
  // Customize: start from what the launcher's Settings use now. Use launcher settings: back to them.
  const custom = t.dataset.psCustom;
  if (custom === 'java') return psSave({ memoryMb: s.memoryMb || 4096, javaArgs: s.jvmArgs || '', gcPreset: s.gcPreset || 'optimized', env: {} });
  if (custom === 'window') return psSave({ window: { fullscreen: false, width: 854, height: 480 } });
  if (custom === 'hooks') return psSave({ hooks: { pre: '', wrapper: '', post: '' } });
  const reset = t.dataset.psReset;
  if (reset === 'java') {
    ps.javaTest = '';
    return psSave({ javaPath: null, memoryMb: null, gcPreset: null, javaArgs: null, env: null });
  }
  if (reset === 'window') return psSave({ window: null });
  if (reset === 'hooks') return psSave({ hooks: null });
  if (t.dataset.psJava) {
    ps.javaTest = '';
    ps.javas = null;
    return psSave({ javaPath: t.dataset.psJava });
  }
  if (t.dataset.psToggle === 'fullscreen') return psSave({ window: { ...(o.window || { width: 854, height: 480 }), fullscreen: !o.window?.fullscreen } });

  const action = t.dataset.psAction;
  try {
    if (action === 'icon') {
      const saved = await api.instances.pickIcon(ps.id);
      if (saved) await reloadInstances();
      render();
    } else if (action === 'icon-clear') {
      await api.instances.clearIcon(ps.id);
      await reloadInstances();
      render();
    } else if (action === 'export') {
      const x = ps.exp;
      const parts = Object.keys(x.picks).filter((k) => x.picks[k]);
      Object.assign(x, { busy: true, result: null, stage: 'Starting', done: 0, total: 0 });
      psRender();
      try {
        const out = await api.instances.exportProfile(ps.id, parts);
        if (out) {
          x.result = { name: out.file.split(/[\\/]/).pop(), bytes: out.bytes };
          toast(`Exported ${x.result.name}: ${out.linked} from Modrinth, ${out.packed} packed in.`);
        }
      } finally {
        x.busy = false;
      }
    } else if (action === 'duplicate') {
      t.disabled = true;
      t.classList.add('busy');
      const copy = await api.instances.duplicate(ps.id);
      await reloadInstances();
      closeModal();
      toast(`Made ${copy.name}`);
      go('instance', copy.id);
      return;
    } else if (action === 'delete') {
      closeModal();
      setTimeout(() => confirmDelete(inst.id), 230);
      return;
    } else if (action === 'repair') {
      closeModal();
      play(inst.id, { repair: true });
      return;
    } else if (action === 'app-settings') {
      closeModal();
      go('settings');
      return;
    } else if (action === 'edit') {
      ps.editing = true;
      psRender();
      psLoadInstall(inst);
      return;
    } else if (action === 'edit-cancel') {
      ps.editing = false;
      ps.install = null;
    } else if (action === 'java-detect') {
      ps.detecting = true;
      psRender();
      try {
        ps.javas = await api.instances.detectJava();
      } finally {
        ps.detecting = false;
      }
    } else if (action === 'java-browse') {
      const picked = await api.instances.pickJava();
      if (picked) {
        ps.javaTest = '';
        return psSave({ javaPath: picked });
      }
    } else if (action === 'java-test') {
      ps.javaTest = 'Testing…';
      psRender();
      try {
        ps.javaTest = `Works: ${await api.instances.testJava(o.javaPath || '')}`;
      } catch (err) {
        ps.javaTest = cleanError(err);
      }
    } else if (action === 'install') {
      const d = ps.install;
      t.disabled = true;
      t.classList.add('busy');
      await api.instances.setVersion(ps.id, d.mc, d.loader, d.loader === 'fabric' ? d.lv : null);
      await reloadInstances();
      delete state.mods[ps.id];
      toast(`${inst.name} is now ${d.loader === 'fabric' ? 'Fabric' : 'Vanilla'} ${d.mc}. Press Play to install it.`);
      ps.editing = false;
      ps.install = null;
      render();
    }
  } catch (err) {
    toast(cleanError(err), 'error');
  }
  psRender();
}

async function psChange(e) {
  const t = e.target;
  const inst = psInst();
  if (!inst) return;
  const o = psOwn(inst);
  if (t.dataset.psInstall) {
    const d = ps.install;
    if (t.dataset.psInstall === 'loader') {
      d.loader = t.value;
      if (d.loader === 'fabric' && !d.fabricGames.includes(d.mc)) d.mc = d.versions.find((v) => d.fabricGames.includes(v)) || d.mc;
    } else if (t.dataset.psInstall === 'mc') d.mc = t.value;
    else d.lv = t.value;
    if (t.dataset.psInstall !== 'lv') await psLoadLoaders();
    psRender();
    return;
  }
  if (t.dataset.psPart && ps.exp?.picks) {
    ps.exp.picks[t.dataset.psPart] = t.checked;
    ps.exp.result = null;
    psRender();
    return;
  }
  const f = t.dataset.psField;
  if (!f) return;
  if (f === 'name') {
    try {
      await api.instances.update(ps.id, { name: t.value });
      await reloadInstances();
      render();
    } catch (err) {
      toast(cleanError(err), 'error');
    }
    psRender();
  } else if (f === 'width' || f === 'height') {
    psSave({ window: { ...(o.window || { fullscreen: false, width: 854, height: 480 }), [f]: t.value } });
  } else if (f === 'javaPath') {
    ps.javaTest = '';
    psSave({ javaPath: t.value.trim() ? t.value : null });
  } else if (f === 'memoryMb' || f === 'memoryBox') psSave({ memoryMb: Number(t.value) });
  else if (f === 'javaArgs') psSave({ javaArgs: t.value });
  else if (f === 'gcPreset') psSave({ gcPreset: t.value });
  else if (f === 'env') psSave({ env: t.value });
  else if (f === 'graphicsBackend') psSave({ graphicsBackend: t.value || null });
  else if (f === 'pre' || f === 'wrapper' || f === 'post') psSave({ hooks: { ...(o.hooks || { pre: '', wrapper: '', post: '' }), [f]: t.value } });
}

// ---------- modals ----------

function closeModal() {
  const root = document.getElementById('modal-root');
  const overlay = root.querySelector('.overlay');
  if (!overlay || overlay.classList.contains('closing')) return;
  Fx.play('dismiss');
  Shell.modalClosed(); // focus goes back to whatever opened the dialog
  if (!Fx.motionOn()) {
    root.innerHTML = '';
    return;
  }
  overlay.classList.add('closing');
  setTimeout(() => {
    if (overlay.isConnected) overlay.remove();
  }, 220);
}

/** Opens a dialog (synchronously, so callers can wire up its contents right after). Esc, the backdrop
 *  and [data-action="close-modal"] close it; Tab stays inside it; [data-autofocus] picks the first focus. */
function openModal(html) {
  const root = document.getElementById('modal-root');
  const prev = document.activeElement;
  Fx.play('dialog');
  root.innerHTML = `<div class="overlay" data-overlay><div class="modal panel" role="dialog" aria-modal="true">${html}</div></div>`;
  Shell.modalOpened(root, prev, closeModal);
  (root.querySelector('[data-autofocus]') || root.querySelector('input, select, button'))?.focus();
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
    <div class="field ni-stellar">
      <div class="grow"><label for="ni-stellar">Add Stellar Client</label><div class="hint" id="ni-stellar-hint"></div></div>
      <button type="button" class="switch" role="switch" aria-checked="false" id="ni-stellar" aria-label="Add Stellar Client to this instance"></button>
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
    // "Add Stellar Client": off unless you turn it on, and only on the Minecraft version Stellar is built for.
    const fits = !needs || versionSel.value === needs;
    if (!fits || loader !== 'fabric') addStellar = false;
    stellarSwitch.disabled = !fits || loader !== 'fabric';
    stellarSwitch.classList.toggle('on', addStellar);
    stellarSwitch.setAttribute('aria-checked', String(addStellar));
    document.getElementById('ni-stellar-hint').textContent = !fits
      ? `Stellar Client needs Minecraft ${needs}.`
      : loader !== 'fabric'
        ? 'Stellar Client needs Fabric.'
        : 'Installs Stellar Client and Fabric API when you press Play, and keeps them up to date.';
  };
  const stellarSwitch = document.getElementById('ni-stellar');
  const needs = state.stellarVersion;
  let addStellar = true;
  stellarSwitch.addEventListener('click', () => {
    if (stellarSwitch.disabled) return;
    addStellar = !addStellar;
    Fx.play(addStellar ? 'on' : 'off');
    syncLoader();
  });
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
      if (addStellar) {
        // The instance exists either way; if Stellar can't be added, say so and carry on.
        await api.stellar.setAddon(inst.id, true).catch((err) => toast(cleanError(err), 'error'));
      }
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

// ---------- Import instance (main/import.js) ----------
// Lists the instances other launchers have on this PC, plus a folder or zip the player picks. Importing copies
// mods, config, worlds, packs and options into a new instance; the other launcher's files are never changed.

const importState = { items: null, error: null, busy: null, done: {}, failed: {}, versions: null, progress: {}, picks: {} };

function importSummary(c) {
  const bits = [];
  const n = (count, one, many) => count && bits.push(`${count} ${count === 1 ? one : many}`);
  n(c.mods, 'mod', 'mods');
  n(c.saves, 'world', 'worlds');
  n(c.resourcepacks, 'resource pack', 'resource packs');
  n(c.shaderpacks, 'shader pack', 'shader packs');
  if (c.options) bits.push('options');
  return bits.join(' \u00b7 ') || 'Nothing to copy but its settings';
}

function importRowHtml(item, i) {
  const s = importState;
  const done = s.done[item.key];
  const failed = s.failed[item.key];
  const busy = s.busy === item.key;
  const loader = item.loader === 'fabric' ? 'Fabric' : item.loader === 'vanilla' ? 'Vanilla' : { forge: 'Forge', neoforge: 'NeoForge', quilt: 'Quilt' }[item.loader] || item.loader;
  const needsVersion = !item.mcVersion;
  const versionPick = needsVersion
    ? `<select class="imp-version" data-import-version="${esc(item.key)}" aria-label="Minecraft version for ${esc(item.name)}">
        <option value="">Minecraft version…</option>
        ${(s.versions || []).map((v) => `<option value="${esc(v)}" ${s.picks[item.key] === v ? 'selected' : ''}>${esc(v)}</option>`).join('')}
      </select>`
    : '';
  const p = s.progress[item.key];
  let action;
  if (done) action = `<button class="btn btn-sm" data-import-open="${esc(done)}">${ICONS.check} Open</button>`;
  else if (busy) action = `<span class="faint imp-copying"><span class="br-spin" aria-hidden="true"></span>${p && p.total ? `${p.done}/${p.total} files` : 'Copying…'}</span>`;
  else action = `<button class="btn btn-sm btn-primary" data-import-run="${esc(item.key)}" ${s.busy || (needsVersion && !s.picks[item.key]) ? 'disabled' : ''}>${ICONS.download} Import</button>`;
  return `
      <li class="mc-item imp-item${done ? ' is-done' : ''}" style="animation-delay:${Math.min(i, 10) * 30}ms">
        <div class="tile imp-tile" style="${tileStyle(item.name)}">${initials(item.name)}</div>
        <div class="grow">
          <div class="mc-text"><b>${esc(item.name)}</b> <span class="faint">${esc(item.from)}${item.detail ? ` \u00b7 ${esc(item.detail)}` : ''}</span></div>
          <div class="faint">${item.mcVersion ? `Minecraft ${esc(item.mcVersion)} \u00b7 ` : ''}${esc(loader)}${item.loaderVersion ? ` ${esc(item.loaderVersion)}` : ''} \u00b7 ${esc(importSummary(item.contents || {}))}</div>
          ${(item.warnings || []).filter((w) => !(needsVersion && /Pick its Minecraft version/.test(w))).map((w) => `<div class="mc-note">${I.warning}<span>${esc(w)}</span></div>`).join('')}
          ${failed ? `<div class="mc-note mc-error">${ICONS.x}<span>${esc(failed)}</span></div>` : ''}
        </div>
        ${versionPick}
        ${action}
      </li>`;
}

function importBodyHtml() {
  const s = importState;
  if (s.error) return `<div class="mc-note mc-error">${ICONS.x}<span>${esc(s.error)}</span></div>`;
  if (!s.items) return '<p class="muted">Looking for other launchers\u2026</p>';
  if (!s.items.length)
    return '<p class="muted imp-none">No instances from Prism Launcher, CurseForge, the Modrinth App or the Minecraft Launcher were found in their usual folders. MultiMC and others keep them wherever they were unzipped: pick the folder below.</p>';
  return `<ul class="mc-list imp-list">${s.items.map(importRowHtml).join('')}</ul>`;
}

function renderImport() {
  const body = document.getElementById('imp-body');
  if (body) body.innerHTML = importBodyHtml();
  for (const b of document.querySelectorAll('#imp-pick-folder, #imp-pick-zip')) b.disabled = !!importState.busy;
}

async function openImport() {
  Object.assign(importState, { items: null, error: null, busy: null, done: {}, failed: {}, progress: {}, picks: {} });
  openModal(`
    <div class="modal-head"><span class="modal-ico" aria-hidden="true">${ICONS.download}</span><div><div class="faint">Library</div><h2>Import an instance</h2></div></div>
    <p class="muted">Copies mods, config, worlds, resource packs and options into a new instance. The other launcher\u2019s files stay exactly as they are, and account or login files are never copied.</p>
    <div id="imp-body">${importBodyHtml()}</div>
    <div class="modal-actions">
      <button class="btn" id="imp-pick-folder">${ICONS.folder} Pick a folder\u2026</button>
      <button class="btn" id="imp-pick-zip">${ICONS.folder} Pick a file (.mrpack, .zip)\u2026</button>
      <span class="grow"></span>
      <button class="btn" data-action="close-modal">Close</button>
    </div>`);
  document.querySelector('#modal-root .modal')?.classList.add('mc-modal', 'imp-modal');
  const add = (items) => {
    if (!items) return;
    if (!items.length) {
      toast('No Minecraft instance in there', 'error');
      return;
    }
    importState.items = [...items, ...(importState.items || [])];
    loadImportVersions();
    renderImport();
  };
  document.getElementById('imp-pick-folder').addEventListener('click', () => api.importer.pickFolder().then(add, (err) => toast(cleanError(err), 'error')));
  document.getElementById('imp-pick-zip').addEventListener('click', () => api.importer.pickZip().then(add, (err) => toast(cleanError(err), 'error')));
  const body = document.getElementById('imp-body');
  body.addEventListener('change', (e) => {
    const sel = e.target.closest('[data-import-version]');
    if (!sel) return;
    importState.picks[sel.dataset.importVersion] = sel.value;
    renderImport();
  });
  body.addEventListener('click', (e) => {
    const run = e.target.closest('[data-import-run]');
    const open = e.target.closest('[data-import-open]');
    if (run && !run.disabled) runImport(run.dataset.importRun);
    else if (open) {
      closeModal();
      go('instance', open.dataset.importOpen);
    }
  });
  try {
    importState.items = await api.importer.detect();
    loadImportVersions();
  } catch (err) {
    importState.error = cleanError(err);
  }
  renderImport();
}

/** The Minecraft versions to pick from, for instances whose launcher doesn't say (only loaded when one needs it). */
async function loadImportVersions() {
  const s = importState;
  if (s.versions || !(s.items || []).some((x) => !x.mcVersion)) return;
  try {
    s.versions = (await api.versions.list()).filter((v) => v.type === 'release').map((v) => v.id);
  } catch {
    s.versions = [];
  }
  renderImport();
}

async function runImport(key) {
  const s = importState;
  const item = (s.items || []).find((x) => x.key === key);
  if (!item || s.busy) return;
  s.busy = key;
  delete s.failed[key];
  renderImport();
  try {
    const res = await api.importer.run(key, { mcVersion: s.picks[key] || undefined });
    s.done[key] = res.instance.id;
    Fx.play('on');
    toast(`${res.instance.name} imported: ${res.copied} ${res.copied === 1 ? 'file' : 'files'} copied${res.skippedPrivate ? ', account files left out' : ''}.`);
    await reloadInstances();
  } catch (err) {
    s.failed[key] = cleanError(err);
  } finally {
    s.busy = null;
    delete s.progress[key];
  }
  renderImport();
}

api.importer.onProgress(({ key, done, total }) => {
  importState.progress[key] = { done, total };
  const row = document.querySelector('.imp-copying');
  if (row && importState.busy === key) row.innerHTML = `<span class="br-spin" aria-hidden="true"></span>${total ? `${done}/${total} files` : 'Copying\u2026'}`;
});

function confirmDelete(id) {
  const inst = state.instances.find((i) => i.id === id);
  if (!inst) return;
  openModal(`
    <div class="modal-head danger"><span class="modal-ico" aria-hidden="true">${ICONS.trash}</span><div><div class="faint">Delete instance</div><h2>Delete ${esc(inst.name)}?</h2></div></div>
    <div class="modal-subject">${tileHtml(inst)}<div class="grow"><div class="opt-title">${esc(inst.name)}</div><div class="faint">${esc(loaderLabel(inst))} · ${esc(timeAgo(inst.lastPlayed))}</div></div></div>
    <p class="muted">This removes the instance folder, including its worlds, mods and settings. It can't be undone.</p>
    <div class="modal-actions">
      <button class="btn" data-action="close-modal" data-autofocus>Cancel</button>
      <button class="btn btn-danger btn-danger-solid" id="confirm-delete">${ICONS.trash} Delete forever</button>
    </div>`);
  document.getElementById('confirm-delete').addEventListener('click', async (e) => {
    const btn = e.currentTarget;
    btn.disabled = true;
    btn.classList.add('busy');
    try {
      await api.instances.remove(id);
      closeModal();
      delete state.logs[id];
      await reloadInstances();
      go('library');
    } catch (err) {
      btn.disabled = false;
      btn.classList.remove('busy');
      toast(cleanError(err), 'error');
    }
  });
}

// ---------- actions ----------

async function play(id, options = {}) {
  if (needsSignIn()) {
    state.pendingPlay = { id, options };
    openGate();
    return;
  }
  // A second click before the page re-rendered (a double click, Practice right after Launch) would
  // be refused by the main process and turn the launch screen of the first one into an error.
  if (state.installing.has(id) || state.running.has(id)) return;
  const inst = state.instances.find((i) => i.id === id);
  if (!options.repair) Fx.launchShow(id, inst ? inst.name : 'Minecraft');
  delete state.errors[id];
  state.logs[id] = [];
  state.installing.add(id);
  state.progress[id] = { stage: 'Preparing', done: 0, total: 1 };
  render();
  try {
    const result = await api.game.launch(id, options);
    // The mod check stopped it: mods that won't load together, with their fixes.
    if (result?.blocked) {
      state.installing.delete(id);
      delete state.progress[id];
      Fx.launchHide();
      render();
      openModCheck(id, result.modcheck, options);
    }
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
      social: document.getElementById('social-on').checked,
      gcPreset: document.getElementById('gc').value,
      afterLaunch: document.getElementById('after-launch').value,
      jvmArgs: document.getElementById('jvm-args').value,
      joinServer: document.getElementById('join-server').value,
    };
    const username = document.getElementById('username');
    if (username) patch.username = username.value;
    // Only shown when there's a Discord app (the Discord switch) or in developer mode (the Social server).
    const discordRpc = document.getElementById('discord-rpc');
    if (discordRpc) patch.discordRpc = discordRpc.checked;
    const graphicsCard = document.getElementById('graphics-card'); // Windows only
    if (graphicsCard) patch.graphicsCard = graphicsCard.value;
    const socialUrl = document.getElementById('social-url');
    if (socialUrl) patch.socialUrl = socialUrl.value;
    state.settings = await api.settings.save(patch);
    toast('Settings saved');
    render();
  } catch (err) {
    toast(cleanError(err), 'error');
  }
}

/** Launches the built-in Stellar Client instance, creating it on the first launch. */
async function playStellar(options = {}) {
  if (needsSignIn()) {
    state.pendingPlay = { stellar: true, options };
    openGate();
    return;
  }
  const existing = state.instances.find((i) => i.stellar);
  if (existing && statusOf(existing.id) !== 'idle') return;
  try {
    Fx.launchShow('pending', 'Stellar Client');
    const inst = await api.stellar.instance();
    await reloadInstances();
    play(inst.id, options);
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
    // ViaFabricPlus on or off here is the "Join servers on other versions" switch too
    if (mod && mod.slug === 'viafabricplus') await reloadInstances();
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
  // Fabric refused the mods: the same "Can't start yet" list and fixes as before a launch.
  if (d.modcheck) return openModCheck(id, d.modcheck, {}, true);
  openModal(`
    <div class="diag-head modal-head warn"><span class="diag-icon modal-ico" aria-hidden="true">!</span><div><div class="faint">Stellar Diagnostics</div><h2>${esc(d.title)}</h2></div></div>
    <p>${esc(d.explanation)}</p>
    ${d.fix ? '<p class="faint">The recommended fix makes a backup in the instance\'s stellar-backups folder before changing anything.</p>' : '<p class="faint">There\'s no automatic fix for this one.</p>'}
    <div class="modal-actions">
      ${d.crashReport ? '<button class="btn" data-action="open-crash-report">Open crash report</button>' : ''}
      ${(state.logs[id] || []).length ? `<button class="btn" data-action="share-log" data-instance="${esc(id)}" title="Upload the game output to mclo.gs and copy a link to it">Get share link</button>` : ''}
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

// ---------- mod check ----------
// "Can't start yet": mods that won't load together (missing, wrong version, made for another Minecraft
// version, breaking each other), each with the fix the mod check (main/modcheck.js) found on Modrinth.
// The main process keeps the plan; the window only says which fix to apply.

const modCheck = { id: null, result: null, options: {}, crashed: false, busy: false, error: '' };

function modCheckItemHtml(item, r) {
  const sub = item.fix
    ? `${esc(item.fix.label)}${item.fix.also.length ? `, with ${esc(item.fix.also.join(', '))}` : ''}`
    : item.note
      ? esc(item.note)
      : r.offline
        ? ''
        : 'No automatic fix for this one.';
  return `
    <li class="mc-item${item.fix ? '' : ' no-fix'}">
      <span class="mc-dot" aria-hidden="true"></span>
      <div class="grow"><div class="mc-text">${esc(item.text)}</div>${sub ? `<div class="faint">${sub}</div>` : ''}</div>
      ${item.fix ? `<button class="btn btn-sm" data-mc-fix="${esc(item.id)}">${item.fix.verb === 'disable' ? '' : `${ICONS.download} `}${esc(item.fix.button)}</button>` : ''}
    </li>`;
}

function modCheckHtml() {
  const { id, result: r, crashed } = modCheck;
  const inst = state.instances.find((i) => i.id === id);
  const name = esc(inst?.name || r.name || 'Minecraft');
  const progress = `
    <div class="mc-progress"${modCheck.busy ? '' : ' hidden'} aria-live="polite">
      <div class="mc-progress-row"><span class="mc-stage">Fixing your mods</span><span class="mc-count"></span></div>
      <div class="mc-bar indeterminate"><div></div></div>
    </div>`;
  if (r.ok) {
    return `
      <div class="modal-head"><span class="modal-ico mc-ico is-ok" aria-hidden="true">${ICONS.check}</span><div><div class="faint">Mod check · ${name}</div><h2>Ready to play</h2></div></div>
      <p class="muted">Every mod in ${name} loads with Minecraft ${esc(r.mcVersion)} now.</p>
      <div class="modal-actions">
        <button class="btn" data-action="close-modal">Close</button>
        <button class="btn btn-primary" data-mc-launch data-autofocus>${ICONS.play} Launch</button>
      </div>`;
  }
  const n = r.items.length;
  const fixable = r.plan.actions.length > 0;
  const lead = r.soft
    ? `${n === 1 ? 'This mod is' : 'These mods are'} made for another Minecraft version and will probably crash Minecraft ${esc(r.mcVersion)}.`
    : `${n === 1 ? 'One problem' : `${n} problems`} would stop Minecraft ${esc(r.mcVersion)} from starting.`;
  return `
    <div class="modal-head warn"><span class="modal-ico mc-ico" aria-hidden="true">${I.warning}</span><div><div class="faint">${crashed ? 'Stellar Diagnostics' : 'Mod check'} · ${name}</div><h2>${crashed ? 'Some mods don\'t work together' : 'Can\'t start yet'}</h2></div></div>
    <p class="muted">${lead}${fixable ? ' Each fix uses the newest version on Modrinth that works.' : ''}</p>
    <ul class="mc-list">${r.items.map((item) => modCheckItemHtml(item, r)).join('')}</ul>
    ${r.offline ? `<p class="mc-note">${I.warning}<span>Couldn't reach Modrinth, so there are no fixes right now. Check your internet connection and try again, or launch anyway.</span></p>` : ''}
    ${r.error && !r.offline ? `<p class="mc-note">${I.warning}<span>Stellar couldn't work out fixes this time. You can still launch anyway.</span></p>` : ''}
    ${fixable && r.plan.remaining.length ? `<p class="mc-note">${I.warning}<span>Fix all can't solve everything: ${esc(r.plan.remaining.join(' '))}</span></p>` : ''}
    ${modCheck.error ? `<p class="mc-note mc-error" role="alert">${I.warning}<span>${esc(modCheck.error)}</span></p>` : ''}
    ${progress}
    <p class="faint mc-foot">Replaced mods move to the instance's stellar-backups folder and turned-off mods stay in its mod list, so nothing is deleted.</p>
    <div class="modal-actions">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn" data-mc-anyway title="Start without changing anything. Minecraft may refuse to load or crash.">Launch anyway</button>
      ${fixable ? `<button class="btn btn-primary" data-mc-all data-autofocus>${ICONS.repair} Fix all and launch</button>` : ''}
    </div>`;
}

function openModCheck(id, result, options = {}, crashed = false) {
  if (!result) return;
  Object.assign(modCheck, { id, result, options: { ...options, skipModCheck: false }, crashed, busy: false, error: '' });
  openModal(modCheckHtml());
  const modal = document.querySelector('#modal-root .modal');
  modal.classList.add('mc-modal');
  modal.addEventListener('click', onModCheckClick);
}

/** Redraws the open dialog in place (after a fix); false when the player already closed it. */
function renderModCheck() {
  const modal = document.querySelector('#modal-root .modal.mc-modal');
  if (!modal || modal.closest('.overlay.closing')) return false;
  modal.innerHTML = modCheckHtml();
  modal.classList.toggle('is-busy', modCheck.busy);
  (modal.querySelector('[data-autofocus]') || modal.querySelector('button'))?.focus();
  return true;
}

function onModCheckClick(e) {
  const t = e.target.closest('button');
  if (!t || modCheck.busy) return;
  const { id, options } = modCheck;
  if (t.hasAttribute('data-mc-anyway')) {
    closeModal();
    play(id, { ...options, skipModCheck: true });
  } else if (t.hasAttribute('data-mc-launch')) {
    closeModal();
    play(id, options);
  } else if (t.hasAttribute('data-mc-all')) {
    applyModCheckFix('all', true);
  } else if (t.dataset.mcFix) {
    applyModCheckFix(t.dataset.mcFix, false);
  }
}

async function applyModCheckFix(which, launchAfter) {
  const { id, options } = modCheck;
  modCheck.busy = true;
  modCheck.error = '';
  renderModCheck();
  try {
    const next = await api.modcheck.fix(id, which);
    modCheck.busy = false;
    delete state.diagnoses[id];
    delete state.errors[id];
    await reloadInstances();
    if (state.view === 'instance' && state.instanceId === id) loadMods(id);
    if (next.stale) toast('Your mods changed, so Stellar checked them again.');
    modCheck.result = next;
    if (next.ok && launchAfter) {
      closeModal();
      toast('Mods fixed. Launching.', '', 'installed');
      play(id, options);
      return;
    }
    if (!renderModCheck()) {
      toast(next.ok ? 'Mods fixed. Ready to play.' : 'Fixed. Some mods still need attention: press Play to see them.');
    }
  } catch (err) {
    modCheck.busy = false;
    modCheck.error = `The fix didn't finish: ${cleanError(err)}`;
    if (!renderModCheck()) toast(modCheck.error, 'error');
  }
}

api.modcheck.onProgress(({ id, stage, done, total }) => {
  if (!modCheck.busy || id !== modCheck.id) return;
  const box = document.querySelector('#modal-root .mc-progress');
  if (!box) return;
  box.hidden = false;
  box.querySelector('.mc-stage').textContent = stage;
  box.querySelector('.mc-count').textContent = total > 1 ? `${Math.min(done + 1, total)} / ${total}` : '';
  const bar = box.querySelector('.mc-bar');
  const real = total > 1;
  bar.classList.toggle('indeterminate', !real);
  bar.firstElementChild.style.width = real ? `${Math.round((done / total) * 100)}%` : '';
});

/** "Get share link": asks first, because anyone with the link can read the uploaded log. */
function confirmShareLog(id) {
  if (!(state.logs[id] || []).length) return toast('There is no game output to share yet. Press Play first.');
  openModal(`
    <h2>Share this log?</h2>
    <p class="muted">The game output is uploaded to mclo.gs and becomes <b>public</b>: anyone with the link can read it. Sign-in tokens and your Windows user name are hidden first.</p>
    <div class="row" style="justify-content:flex-end;margin-top:18px">
      <button class="btn" data-action="close-modal">Cancel</button>
      <button class="btn btn-primary" data-action="share-log-yes" data-instance="${esc(id)}">Upload and copy link</button>
    </div>`);
}

async function shareLog(id) {
  closeModal();
  const lines = state.logs[id] || [];
  if (!lines.length) return;
  const redact = window.StellarBrowse?.redact;
  if (!redact) return toast("Couldn't hide sign-in details, so nothing was uploaded", 'error');
  toast('Uploading the log to mclo.gs…');
  try {
    const url = await api.diagnostics.shareLog(redact(lines.join('\n')));
    toast(`Share link copied: ${url}`);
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
  if (state.pickerOpen && !e.target.closest('.picker-wrap')) {
    state.pickerOpen = false;
    queueMicrotask(render);
  }
  // Clicking outside the account menu, or choosing something in it, closes it.
  if (state.accountMenu && (!e.target.closest('#account-chip') || e.target.closest('.account-menu'))) {
    queueMicrotask(() => setAccountMenu(false));
  }
  const t = e.target.closest('#bell,[data-addon],[data-via],[data-stellar-version],[data-pref],[data-sound-pack],[data-bg],[data-test-sound],[data-nav],[data-open],[data-play],[data-practice],[data-repair],[data-kill],[data-folder],[data-ps-open],[data-delete],[data-install],[data-remove-mod],[data-action],[data-overlay],[data-switch-account],[data-remove-account],[data-toggle-mod],[data-mod-tab],[data-opt],[data-opt-pin],[data-update-mod],[data-social],[data-select-friend],[data-remove-friend],[data-launch-target],[data-pane-friend],[data-join-friend]');
  if (!t) return;
  if (t.dataset.overlay !== undefined) {
    if (e.target === t) closeModal();
    return;
  }
  if (t.dataset.pref) {
    Fx.setPref(t.dataset.pref, !Fx.prefs()[t.dataset.pref]);
    t.classList.toggle('on', Fx.prefs()[t.dataset.pref]);
    t.setAttribute('aria-checked', String(Fx.prefs()[t.dataset.pref]));
    if (t.dataset.pref === 'socialPane') renderSocialPane();
    return;
  }
  if (t.dataset.soundPack) {
    Fx.setPref('soundPack', t.dataset.soundPack);
    for (const b of document.querySelectorAll('[data-sound-pack]')) b.setAttribute('aria-pressed', String(b === t));
    Fx.play('on', true);
    return;
  }
  if (t.dataset.bg) {
    Fx.setPref('background', t.dataset.bg);
    for (const b of document.querySelectorAll('[data-bg]')) b.setAttribute('aria-pressed', String(b === t));
    return;
  }
  if (t.dataset.addon) {
    toggleAddon(t.dataset.addon);
    return;
  }
  if (t.dataset.via) {
    toggleVia(t.dataset.via);
    return;
  }
  if (t.dataset.stellarVersion) {
    pickStellarVersion(t.dataset.stellarVersion);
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
  else if (t.dataset.kill) api.game.kill(t.dataset.kill).catch((err) => toast(cleanError(err), 'error'));
  else if (t.dataset.folder) api.instances.openFolder(t.dataset.folder).catch((err) => toast(cleanError(err), 'error'));
  else if (t.dataset.psOpen) openProfileSettings(t.dataset.psOpen);
  else if (t.dataset.delete) confirmDelete(t.dataset.delete);
  else if (t.dataset.install) installFromBrowse(t.dataset.install, t.dataset.installKind);
  else if (t.dataset.removeMod) removeMod(t.dataset.removeMod);
  else if (t.dataset.toggleMod) toggleMod(t.dataset.toggleMod);
  else if (t.dataset.modTab) {
    const id = state.instanceId;
    if ((state.modTab[id] || 'mods') === t.dataset.modTab) return;
    state.modTab[id] = t.dataset.modTab;
    Fx.play('tab');
    render();
    if (t.dataset.modTab === 'opt') loadOptimizations(id);
  } else if (t.dataset.opt) toggleOptimization(optInstanceId(), t.dataset.opt);
  else if (t.dataset.optPin) toggleOptimizationPin(optInstanceId(), t.dataset.optPin);
  else if (t.dataset.updateMod) applyUpdates(t.dataset.updateMod);
  else if (t.dataset.social) socialSend(t.dataset.social, t.dataset.uuid ? { uuid: t.dataset.uuid } : t.dataset.id ? { id: t.dataset.id } : {});
  else if (t.dataset.selectFriend) {
    state.socialSelected = state.socialSelected === t.dataset.selectFriend ? null : t.dataset.selectFriend;
    render();
    document.getElementById('social-dm')?.focus();
  } else if (t.dataset.removeFriend) confirmRemoveFriend(t.dataset.removeFriend);
  else if (t.dataset.joinFriend) joinFriend(t.dataset.joinFriend);
  else if (t.dataset.action === 'check-updates') checkUpdates();
  else if (t.dataset.action === 'update-all') applyUpdates(null);
  else if (t.dataset.action === 'diagnose') openDiagnosis(state.instanceId);
  else if (t.dataset.action === 'diag-fix') applyDiagnosisFix(t.dataset.instance);
  else if (t.dataset.action === 'share-log') {
    // From the Diagnostics window too: the question replaces it.
    confirmShareLog(t.dataset.instance || state.instanceId);
  } else if (t.dataset.action === 'share-log-yes') shareLog(t.dataset.instance);
  else if (t.dataset.action === 'open-crash-report') {
    const d = state.diagnoses[state.instanceId];
    if (d?.crashReport) api.diagnostics.openReport(state.instanceId, d.crashReport);
  }
  else if (t.dataset.open) go('instance', t.dataset.open);
  else if (t.dataset.action === 'play-stellar') playStellar();
  else if (t.dataset.action === 'account-chip') setAccountMenu(!state.accountMenu);
  else if (t.dataset.action === 'picker') {
    state.pickerOpen = !state.pickerOpen;
    if (state.pickerOpen) {
      state.stellarVersions = null;
      loadStellarVersions();
    }
    render();
  }
  else if (t.dataset.action === 'toggle-pane') {
    Fx.setPref('socialPane', Fx.prefs().socialPane === false);
    renderSocialPane();
  } else if (t.dataset.paneFriend) {
    state.socialSelected = t.dataset.paneFriend;
    go('friends');
    document.getElementById('social-dm')?.focus();
  }
  else if (t.dataset.action === 'news-shaders') {
    state.browse.type = 'shader';
    state.browse.results = null;
    go('browse');
  } else if (t.dataset.action === 'news-capes') {
    wardrobe.slot = 'cape';
    go('wardrobe');
  } else if (t.dataset.action === 'news-store') {
    shop.tab = 'featured';
    go('shop');
  } else if (t.dataset.action === 'news-practice' || t.dataset.action === 'practice-stellar') {
    // Works before the Stellar instance exists too: the first launch creates it.
    playStellar({ practice: true });
  } else if (t.dataset.action === 'news-link') {
    if (/^https:\/\//.test(t.dataset.url || '')) window.open(t.dataset.url, '_blank', 'noopener');
  }
  else if (t.dataset.action === 'offline-name') {
    go('settings');
    const field = document.getElementById('username');
    if (field) {
      const view = document.getElementById('view');
      view.scrollTop += field.getBoundingClientRect().top - view.getBoundingClientRect().top - view.clientHeight / 3;
      field.focus({ preventScroll: true });
    }
  } else if (t.dataset.action === 'sign-in') signIn();
  else if (t.dataset.action === 'dev-offline') resumePendingPlay();
  else if (t.dataset.action === 'gate-close') closeGate();
  else if (t.dataset.action === 'show-gate') openGate();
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
  } else if (t.dataset.action === 'opt-recommended') applyRecommendedOptimizations(optInstanceId());
  else if (t.dataset.action === 'opt-retry') {
    const id = optInstanceId();
    delete state.opt[id];
    render();
    loadOptimizations(id);
  } else if (t.dataset.action === 'new') openNewInstance();
  else if (t.dataset.action === 'import') openImport();
  else if (t.dataset.action === 'close-modal') closeModal();
  else if (t.dataset.action === 'install-update') api.updater.install();
  else if (t.dataset.action === 'check-update') api.updater.check();
  else if (t.dataset.action === 'discord-link') openDiscordLink();
  else if (t.dataset.action === 'discord-link-new') openDiscordLink(true);
  else if (t.dataset.action === 'discord-copy') copyText(t.dataset.copy || '');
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
  if (e.key === 'Escape' && state.gateOpen && !state.signingIn) {
    closeGate();
    return;
  }
  if (e.key === 'Escape') {
    if (document.getElementById('modal-root').innerHTML) Fx.play('close');
    toggleBell(false);
  }
  if (e.key === 'Escape' && state.accountMenu) setAccountMenu(false);
  if (e.key === 'Escape' && state.pickerOpen) {
    state.pickerOpen = false;
    render();
  }
  if (e.key === 'Escape') closeModal();
  // Instance cards are buttons: Enter and Space both open them.
  if ((e.key === 'Enter' || e.key === ' ') && e.target.matches('.card[data-open], .recent-card[data-open]')) {
    e.preventDefault();
    go('instance', e.target.dataset.open);
  }
});

document.addEventListener('submit', (e) => {
  const form = e.target.closest('[data-form]');
  if (!form) return;
  e.preventDefault();
  const input = form.querySelector('input');
  const value = input.value.trim();
  if (!value) return;
  let sent = null;
  if (form.dataset.form === 'add-friend') sent = socialSend('friend_add', { name: value });
  if (form.dataset.form === 'dm' && state.socialSelected) sent = socialSend('dm', { to: state.socialSelected, text: value });
  if (form.dataset.form === 'party') sent = socialSend('party_chat', { text: value });
  input.value = '';
  // Couldn't go out: give the text back to try again (unless something new was typed meanwhile).
  sent?.then((ok) => {
    const now = document.getElementById(input.id);
    if (!ok && now && !now.value) now.value = value;
  });
});

/** Sends a Social request. Resolves false (after saying so) when it couldn't go out, e.g. while Social is offline. */
async function socialSend(type, fields) {
  try {
    if (await api.social.send(type, fields)) return true;
    toast("Stellar Social isn't connected right now. Try again in a moment.", 'error');
  } catch (err) {
    toast(cleanError(err), 'error');
  }
  return false;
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
  const was = state.update.status;
  state.update = u;
  if (u.status === 'waiting' && was !== 'waiting') toast(`Stellar Launcher ${u.version} is ready. It will restart to update when your game closes.`);
  if (u.status === 'blocked' && was !== 'blocked') toast(`Windows didn't let Stellar Launcher ${u.version} install yet. You can keep using this version; it tries again next time.`);
  renderUpdate();
  if (state.view === 'settings') render();
});

/** What the Store and Cosmetics pages show from Social: whether it's online and the wallet (Stardust, owned items). */
const walletKey = (snap) => `${snap.status}|${JSON.stringify(snap.wallet || null)}`;

/** What the Home Discord banner shows from Social: whether linking is possible, and who is linked. */
const discordKey = (snap) => `${snap.status === 'online'}|${snap.discord ? snap.discord.linked?.name || '-' : ''}`;

api.social.onUpdate((snap) => {
  const walletChanged = walletKey(snap) !== walletKey(state.social);
  const discordChanged = discordKey(snap) !== discordKey(state.social);
  state.social = snap;
  refreshDiscordLink();
  if (discordChanged && state.view === 'home') return render();
  if (state.socialSelected && !snap.friends.some((f) => f.uuid === state.socialSelected)) state.socialSelected = null;
  // The Store and Cosmetics re-render (and their cards deal in again) only when the wallet or the
  // connection changed, not on every friend coming and going.
  if (state.view === 'friends' || ((state.view === 'shop' || state.view === 'wardrobe') && walletChanged)) render();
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
    party_left: `${who} left your party`,
    server_invite: `${who} invited you to play on ${n.server}`,
    join_request: `${who} wants to join you`,
    stardust_daily: n.amount ? `Daily bonus: +${n.amount} Stardust${n.streak > 1 ? ` (${n.streak}-day streak)` : ''}` : null,
    discord_linked: `Discord linked as ${n.name}: +${Number(n.amount || 0).toLocaleString()} Stardust and the Discord cape`,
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
  StellarHome.progress(id, stage, done, total);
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
  // e.g. "You're offline: singleplayer works, servers need you back online."
  if (s === 'running' && message) toast(message);
  else if (s === 'error') Fx.launchDone(id, false, message);
  else if (s === 'stopped' || s === 'repaired' || s === 'blocked') Fx.launchHide();
  if (s === 'blocked') delete state.progress[id];
  if (s === 'installing') state.installing.add(id);
  else state.installing.delete(id);
  if (s === 'running') state.running.add(id);
  else if (s !== 'installing') state.running.delete(id);
  Fx.setPlaying(state.running.size > 0);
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
  // what you wore in game is now what the launcher shows
  if (s === 'stopped') loadWardrobe().then(render);
  if (s === 'running' && state.view === 'instance' && state.instanceId === id) loadMods(id);
  // Browse re-renders would wipe what the user is typing; it doesn't show game state anyway.
  if (state.view !== 'browse') render();
});

api.modrinth.onModpackProgress(({ stage, done, total }) => {
  const pct = total > 1 ? Math.round((done / total) * 100) : null;
  state.browse.packProgress = { stage, pct };
  if (state.view !== 'browse') return;
  for (const btn of document.querySelectorAll('.br-install.is-busy')) {
    btn.querySelector('.br-label').textContent = `${stage}${pct != null ? ` ${pct}%` : ''}`;
    const fill = btn.querySelector('.br-fill');
    if (pct != null && fill) {
      btn.classList.add('is-real');
      fill.style.width = `${pct}%`;
    }
  }
});

// ---------- home player model ----------

const spin = { base: -24, angle: -24, drag: null, raf: 0 };
const calm = matchMedia('(prefers-reduced-motion: reduce)');

function spinFrame(ts) {
  const el = document.querySelector('#skin-slot .skin-model');
  if (!el || Fx.resting()) {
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
Fx.onRest((resting) => {
  if (!resting) startSpin();
  Stage3D.place();
});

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

// Whatever goes wrong while loading, the splash still lifts (on a page that says what failed) instead of
// staying up forever.
async function boot() {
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
  // The saved look, and the page the launcher opens on (Settings > Appearance > Start page).
  Look.hydrate(settings.appearance);
  const start = Look.get().startPage;
  if (state.view === 'home' && start !== 'home') state.view = start;
  api.stellar.supported().then((v) => {
    state.stellarVersion = v || '';
  }).catch(() => {});
  state.auth = auth;
  state.defaultSkin = await api.auth.defaultSkin().catch(() => null);
  api.stellar.links().then((l) => {
    // An invite already learned from Social's count (refreshCommunity) stays when links.json has none.
    state.links = { ...(state.links || {}), ...(l && l.discord ? l : {}) };
    showDiscordButton();
    render();
  }).catch(() => {});
  // "● 42 playing Stellar": soon after start (Social looks up its address first), then every minute.
  setTimeout(refreshCommunity, 4000);
  setInterval(refreshCommunity, 60000);
  api.stellar.news().then((list) => {
    if (!Array.isArray(list) || !list.length) return;
    // {storeCount} and {festiveCount} in the remote text read the live Store catalog.
    const fill = (v) => typeof v === 'string'
      ? v.replace(/\{storeCount\}/g, String(SHOP_ITEMS.length)).replace(/\{festiveCount\}/g, String(SHOP_ITEMS.filter((it) => it.festive).length))
      : v;
    state.news = list.map((n) => ({ ...n, title: fill(n.title), text: fill(n.text) }));
    if (state.view === 'home') render();
  }).catch(() => {});
  api.auth.badges().then((b) => {
    state.badges = b;
    render();
  }).catch(() => {});
  checkSkinHeight();
  loadWardrobe();
  state.totalMemMb = system.totalMemMb;
  state.system = system || {};
  active.running.forEach((id) => state.running.add(id));
  Fx.setPlaying(state.running.size > 0);
  active.installing.forEach((id) => state.installing.add(id));
  await reloadInstances();
}

boot()
  .catch((err) => {
    console.error('Startup failed', err);
    toast(`Something went wrong while starting: ${cleanError(err)}`, 'error');
  })
  .finally(() => {
    render();
    if (state.view === 'browse' && !state.browse.results) runSearch();
    bootDone();
  });
