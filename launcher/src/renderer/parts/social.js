// Stellar Social FX: watches Social snapshots for moments worth animating (a friend comes online, a message
// lands, a request arrives), keeps unread counts, rate-limits notification sounds and moves rows smoothly.
// Loaded after fx.js and before app.js; exposes window.StellarSocial. app.js renders, this only remembers.
(() => {
  const Fx = window.StellarFx;
  const api = window.stellar;
  const now = () => performance.now();

  // ---------- moments ----------
  // A moment is "this happened at t". Templates render it as a class plus --ago (a negative animation delay),
  // so when the launcher re-renders mid-animation the new element carries on instead of starting over.

  const moments = new Map();
  function mark(key) {
    moments.set(key, now());
  }
  function moment(key, ms, cls) {
    const t = moments.get(key);
    if (t === undefined) return { cls: '', style: '' };
    const age = now() - t;
    if (age > ms) {
      moments.delete(key);
      return { cls: '', style: '' };
    }
    if (!Fx.motionOn()) return { cls: '', style: '' };
    return { cls: ` ${cls}`, style: `--ago:-${Math.round(age)}ms;` };
  }

  // A number that went up gets a short "bump" (badges and counters).
  const counts = new Map();
  function bump(key, n, ms = 520) {
    const last = counts.get(key) ?? n;
    counts.set(key, n);
    if (n > last) mark(`bump:${key}`);
    return moment(`bump:${key}`, ms, 'bump');
  }

  // Remembers a value and reports when it changes (not on the first look).
  const seen = new Map();
  function changed(key, value) {
    const had = seen.has(key);
    const last = seen.get(key);
    seen.set(key, value);
    return had && last !== value;
  }

  // ---------- snapshot diffing ----------

  let prev = null;
  let onlineAt = 0; // when Social last connected: the first lists after that are history, not news
  const unread = {}; // friend uuid -> unread messages
  const pendingSent = {}; // log key -> messages sent but not yet echoed back
  const msgKey = (l) => `${l.at}|${l.mine ? 1 : 0}|${l.from}|${l.text}`;

  /** Is this chat on screen right now (the last render)? */
  function chatOpen(key) {
    const log = document.getElementById(key === 'party' ? 'party-log' : 'dm-log');
    return !!log && (key === 'party' || log.dataset.uuid === key);
  }

  function diffLog(key, before, after) {
    const old = new Set((before || []).map(msgKey));
    let incoming = 0;
    for (const l of after || []) {
      const k = msgKey(l);
      if (old.has(k)) continue;
      if (l.mine && pendingSent[key] > 0) {
        pendingSent[key]--;
        mark(`sent:${key}|${k}`);
      } else {
        mark(`msg:${key}|${k}`);
      }
      if (!l.mine) incoming++;
    }
    return incoming;
  }

  function diff(snap) {
    if (!prev || snap.status !== 'online') {
      if (snap.status === 'online' && prev?.status !== 'online') onlineAt = now();
      prev = snap;
      return;
    }
    if (prev.status !== 'online') onlineAt = now();
    const settled = now() - onlineAt > 1500;
    const before = new Map((prev.friends || []).map((f) => [f.uuid, f]));
    for (const f of snap.friends || []) {
      const b = before.get(f.uuid);
      if (!settled) continue;
      if (!b) mark(`new:${f.uuid}`);
      else if (!b.online && f.online) mark(`on:${f.uuid}`);
      else if (b.online && !f.online) mark(`off:${f.uuid}`);
      else if (f.online && f.server && b.server !== f.server) mark(`game:${f.uuid}`);
    }
    if (settled && ((snap.incoming || []).length > (prev.incoming || []).length || (snap.partyInvites || []).length > (prev.partyInvites || []).length)) mark('req');

    for (const [uuid, log] of Object.entries(snap.dms || {})) {
      const n = diffLog(uuid, prev.dms?.[uuid], log);
      if (!n) continue;
      // The open chat is read as it arrives (no toast then, so give it its own soft sound).
      if (chatOpen(uuid)) ping('message');
      else unread[uuid] = (unread[uuid] || 0) + n;
    }
    if (diffLog('party', prev.partyChat, snap.partyChat) && chatOpen('party')) ping('message');
    prev = snap;
  }

  if (api?.social) {
    api.social.get().then((s) => {
      if (!prev) {
        prev = s;
        if (s.status === 'online') onlineAt = now() - 2000;
      }
    }).catch(() => {});
    // Registered before app.js's listener, so the diff is ready when app.js renders.
    api.social.onUpdate(diff);
    api.social.onNotify((n) => {
      lastNotify = { n, t: now() };
    });
  }

  // app.js's toast() asks what Social notification it is showing, to draw it richly.
  let lastNotify = null;
  function takeNotify(message) {
    const x = lastNotify;
    lastNotify = null;
    if (!x || now() - x.t > 150) return null;
    if (x.n.who?.name && !String(message).includes(x.n.who.name)) return null;
    return x.n;
  }

  function read(uuid) {
    if (unread[uuid]) delete unread[uuid];
  }
  const unreadOf = (uuid) => unread[uuid] || 0;
  const totalUnread = () => Object.values(unread).reduce((a, b) => a + b, 0);

  /** Class/style for one chat line: slides in when it just arrived, glows when your sent message is confirmed. */
  function message(key, line) {
    const k = `${key}|${msgKey(line)}`;
    const sent = moment(`sent:${k}`, 700, 'is-sent');
    if (sent.cls) return sent;
    return moment(`msg:${k}`, 520, 'is-new');
  }

  // ---------- notification sounds, rate-limited ----------
  // At most one every 0.7 s and four per 8 s per bucket, so a burst (ten friends logging in) is one chime.

  const buckets = {};
  function ping(name, bucket = 'notify') {
    const t = now();
    const recent = (buckets[bucket] ||= []);
    while (recent.length && t - recent[0] > 8000) recent.shift();
    if (recent.length && t - recent[recent.length - 1] < 700) return false;
    if (recent.length >= 4) return false;
    recent.push(t);
    Fx.play(name);
    return true;
  }

  // ---------- smooth list moves (FLIP) ----------

  /** Swaps el's HTML (skipped when unchanged), keeping scroll, and glides keyed rows from where they were. */
  function setHtml(el, html, rowSel, keyAttr) {
    if (!el || el.__html === html) return false;
    const scrollers = [...el.querySelectorAll('.pane-list')].map((s) => s.scrollTop);
    const motion = Fx.motionOn() && rowSel && el.__html !== undefined;
    const before = new Map();
    if (motion) for (const r of el.querySelectorAll(rowSel)) before.set(r.getAttribute(keyAttr), r.getBoundingClientRect().top);
    el.__html = html;
    el.innerHTML = html;
    el.querySelectorAll('.pane-list').forEach((s, i) => {
      if (scrollers[i]) s.scrollTop = scrollers[i];
    });
    if (!motion || !before.size) return true;
    for (const r of el.querySelectorAll(rowSel)) {
      const top = before.get(r.getAttribute(keyAttr));
      if (top === undefined) continue;
      const dy = top - r.getBoundingClientRect().top;
      if (Math.abs(dy) < 2) continue;
      r.animate([{ transform: `translateY(${dy}px)` }, { transform: 'none' }], { duration: 560, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' });
    }
    return true;
  }

  // ---------- sending: an instant bubble while the server echoes it back ----------

  document.addEventListener('submit', (e) => {
    const form = e.target.closest?.('[data-form="dm"], [data-form="party"]');
    if (!form) return;
    const input = form.querySelector('input');
    const text = input?.value.trim();
    if (!text || input.disabled) return;
    const log = document.getElementById(form.dataset.form === 'party' ? 'party-log' : 'dm-log');
    if (!log) return;
    const key = form.dataset.form === 'party' ? 'party' : log.dataset.uuid;
    pendingSent[key] = (pendingSent[key] || 0) + 1;
    setTimeout(() => {
      if (pendingSent[key] > 0) pendingSent[key]--;
    }, 6000);
    // A click on Send already played it on pointerdown (data-sound); Enter plays it here.
    if (!e.submitter) Fx.play('send');
    log.querySelector('.chat-empty')?.remove();
    const b = document.createElement('div');
    b.className = 'chat-line mine tail is-pending';
    b.innerHTML = '<span class="chat-text"></span><span class="chat-dots" aria-label="Sending"><i></i><i></i><i></i></span>';
    b.firstChild.textContent = text;
    log.append(b);
    log.scrollTop = log.scrollHeight;
    // The echo re-renders the chat and replaces this; if nothing comes back, don't leave it hanging.
    setTimeout(() => {
      if (b.isConnected) {
        b.classList.add('is-failed');
        b.querySelector('.chat-dots').textContent = 'Not sent';
      }
    }, 6000);
  });

  // ---------- small things ----------

  // Do not disturb shows on the bell itself.
  function syncDnd(p) {
    document.getElementById('bell')?.classList.toggle('is-dnd', !!p.dnd);
  }
  Fx.onPrefs(syncDnd);
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => syncDnd(Fx.prefs()));
  else syncDnd(Fx.prefs());

  /** Restarts a CSS animation class on an element that stays in the page (the bell, its badge). */
  function replay(el, cls) {
    if (!el || !Fx.motionOn()) return;
    el.classList.remove(cls);
    void el.offsetWidth;
    el.classList.add(cls);
    const done = (e) => {
      if (e.target !== el) return;
      el.classList.remove(cls);
      el.removeEventListener('animationend', done);
    };
    el.addEventListener('animationend', done);
  }

  const ICON = {
    message: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 6.5A2.5 2.5 0 0 1 6.5 4h11A2.5 2.5 0 0 1 20 6.5v7a2.5 2.5 0 0 1-2.5 2.5H10l-4.5 3.5V16H6.5A2.5 2.5 0 0 1 4 13.5z"/></svg>',
    request: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="9.5" cy="8" r="3.5"/><path d="M3 20a6.5 6.5 0 0 1 13 0M19 8v6M16 11h6"/></svg>',
    party: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="7.5" r="3"/><circle cx="5" cy="10" r="2.2"/><circle cx="19" cy="10" r="2.2"/><path d="M7 20a5 5 0 0 1 10 0M1.5 19a3.6 3.6 0 0 1 5-3.2M22.5 19a3.6 3.6 0 0 0-5-3.2"/></svg>',
    online: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 3l1.9 6.1L20 11l-6.1 1.9L12 19l-1.9-6.1L4 11l6.1-1.9z"/></svg>',
    game: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M14.5 17.5 3 6V3h3l11.5 11.5M13 19l6-6M16 16l4 4"/></svg>',
    send: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 19V5M6 11l6-6 6 6"/></svg>',
    error: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round"><path d="M12 7v6M12 17h.01"/></svg>',
    check: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.6" stroke-linecap="round" stroke-linejoin="round"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>',
    user: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/></svg>',
    swap: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 8h13l-3-3M20 16H7l3 3"/></svg>',
    pen: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h4L19 9l-4-4L4 16z"/></svg>',
  };

  window.StellarSocial = { mark, moment, bump, changed, read, unreadOf, totalUnread, message, takeNotify, ping, setHtml, replay, ICON };
})();
