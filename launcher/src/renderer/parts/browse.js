// Stellar Browse, Library and instance page motion: sliding segment pills, card entrances,
// install states, library sort/filter, and the game output tools (level filter, find, copy, follow).
// Loaded after fx.js and before app.js; exposes window.StellarBrowse. Everything here is
// progressive: with animations off (Settings or the OS) the UI is calm and still, and nothing
// here makes a sound on its own except through Fx.play, which respects the sound setting.
(() => {
  const Fx = () => window.StellarFx;
  const motionOn = () => !!Fx()?.motionOn?.();
  const store = {
    get(key, fallback) {
      try {
        return localStorage.getItem(key) ?? fallback;
      } catch {
        return fallback;
      }
    },
    set(key, value) {
      try {
        localStorage.setItem(key, value);
      } catch {
        // storage unavailable: lasts until the launcher closes
      }
    },
  };
  const escHtml = (value) => String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);

  // ---------- Segment pills: the highlight slides from the old choice to the new one ----------

  const segMem = {}; // data-seg key -> { x, w } of the last highlighted button

  function syncSegs(root = document) {
    if (!root) return;
    for (const seg of root.querySelectorAll('.br-seg[data-seg]')) {
      const ind = seg.querySelector(':scope > .br-seg-ind');
      const on = seg.querySelector(':scope > [aria-pressed="true"]');
      if (!ind || !on || !on.offsetWidth) {
        seg.classList.remove('has-ind');
        continue;
      }
      const key = seg.dataset.seg;
      const to = { x: on.offsetLeft, w: on.offsetWidth };
      const from = segMem[key];
      const place = (p) => {
        ind.style.width = `${p.w}px`;
        ind.style.transform = `translateX(${p.x}px)`;
      };
      seg.classList.add('has-ind');
      if (from && motionOn() && (from.x !== to.x || from.w !== to.w)) {
        ind.style.transition = 'none';
        place(from);
        void ind.offsetWidth;
        ind.style.transition = '';
      }
      place(to);
      segMem[key] = to;
    }
  }

  // ---------- Browse: which cards animate in, and install states ----------

  let seenList = null;
  let seenLen = 0;
  /** Index from which result cards should play their entrance: new results animate, re-renders don't. */
  function enterFrom(list) {
    let from;
    if (list === seenList) from = Infinity;
    else if (seenList && seenLen && list.length > seenLen && list[0] === seenList[0] && list[seenLen - 1] === seenList[seenLen - 1]) from = seenLen;
    else from = 0;
    seenList = list;
    seenLen = list.length;
    return motionOn() ? from : Infinity;
  }

  const installStarts = new Map();
  const fresh = new Set();
  function installStart(pid) {
    installStarts.set(pid, performance.now());
  }
  /** How long this install has run, so a re-rendered progress fill carries on from where it was. */
  function installElapsed(pid) {
    const t = installStarts.get(pid);
    return t ? Math.round(Math.min(60000, performance.now() - t)) : 0;
  }
  function installEnd(pid, ok) {
    installStarts.delete(pid);
    if (!ok) return;
    fresh.add(pid);
    setTimeout(() => fresh.delete(pid), 1600);
  }
  const isFresh = (pid) => fresh.has(pid) && motionOn();

  function restartClass(el, cls, ms) {
    el.classList.remove(cls);
    void el.offsetWidth;
    el.classList.add(cls);
    setTimeout(() => el.classList.remove(cls), ms);
  }

  /** Installed: the card glows once and sparks fly from the button (both follow the effects settings). */
  function celebrate(card) {
    if (!card || !motionOn()) return;
    restartClass(card, 'just-installed', 1400);
    const btn = card.querySelector('.br-install');
    if (!btn) return;
    const r = btn.getBoundingClientRect();
    setTimeout(() => Fx()?.burst?.(r.left + r.width / 2, r.top + r.height / 2, { count: 16, power: 1.1 }), 120);
  }

  function shake(card) {
    if (card && motionOn()) restartClass(card, 'install-failed', 520);
  }

  // Missing or broken icons fall back to the blank tile instead of a broken-image glyph.
  document.addEventListener(
    'error',
    (e) => {
      if (e.target?.matches?.('img.br-icon, img.mod-icon')) e.target.classList.add('is-broken');
    },
    true
  );

  // Cursor spotlight on result and library cards.
  document.addEventListener(
    'pointermove',
    (e) => {
      if (!motionOn()) return;
      const card = e.target.closest?.('.br-card:not(.br-skel), .lib-card, .lib-new');
      if (!card) return;
      const r = card.getBoundingClientRect();
      card.style.setProperty('--mx', `${(((e.clientX - r.left) / r.width) * 100).toFixed(1)}%`);
      card.style.setProperty('--my', `${(((e.clientY - r.top) / r.height) * 100).toFixed(1)}%`);
    },
    { passive: true }
  );

  // ---------- Library: sort and filter ----------

  const LIB_SORT_KEY = 'stellar.librarySort';
  let libQuery = '';
  const libSort = () => {
    const v = store.get(LIB_SORT_KEY, 'recent');
    return ['recent', 'name', 'version'].includes(v) ? v : 'recent';
  };
  const libMatches = (name) => !libQuery || String(name).toLowerCase().includes(libQuery.toLowerCase());

  function versionKey(v) {
    return String(v || '')
      .split(/[.\-]/)
      .map((p) => (/^\d+$/.test(p) ? Number(p) : -1));
  }
  function compareVersions(a, b) {
    const x = versionKey(a);
    const y = versionKey(b);
    for (let i = 0; i < Math.max(x.length, y.length); i++) {
      const d = (y[i] ?? 0) - (x[i] ?? 0);
      if (d) return d;
    }
    return 0;
  }
  function comparer(mode) {
    if (mode === 'name') return (a, b) => a.name.localeCompare(b.name);
    if (mode === 'version') return (a, b) => compareVersions(a.ver, b.ver) || a.name.localeCompare(b.name);
    return (a, b) => b.played - a.played;
  }

  /** The library in the chosen order: recently played, by name, or newest Minecraft version first. */
  function sortInstances(list) {
    const cmp = comparer(libSort());
    return list
      .map((inst) => ({ inst, name: String(inst.name).toLowerCase(), ver: inst.mcVersion, played: inst.lastPlayed || inst.created || 0 }))
      .sort(cmp)
      .map((x) => x.inst);
  }

  /** Re-orders the cards already on screen and glides each one to its new place (FLIP). */
  function sortLibrary(mode) {
    store.set(LIB_SORT_KEY, mode);
    const grid = document.getElementById('lib-grid');
    if (!grid) return;
    const cards = [...grid.querySelectorAll('.lib-card')];
    const before = new Map(cards.map((c) => [c, c.getBoundingClientRect()]));
    const cmp = comparer(mode);
    const keyed = cards.map((el) => ({ el, name: el.dataset.name || '', ver: el.dataset.ver, played: Number(el.dataset.played) || 0 }));
    keyed.sort(cmp);
    const tail = grid.querySelector('.lib-new');
    grid.classList.add('is-sorted');
    for (const { el } of keyed) grid.insertBefore(el, tail);
    if (!motionOn()) return;
    for (const { el } of keyed) {
      const a = before.get(el);
      const b = el.getBoundingClientRect();
      const dx = a.left - b.left;
      const dy = a.top - b.top;
      if (!dx && !dy) continue;
      el.animate([{ transform: `translate(${dx}px, ${dy}px)` }, { transform: 'translate(0, 0)' }], { duration: 460, easing: 'cubic-bezier(0.22, 1, 0.36, 1)' });
    }
  }

  function filterLibrary(q) {
    libQuery = q.trim();
    const grid = document.getElementById('lib-grid');
    if (!grid) return;
    let shown = 0;
    for (const card of grid.querySelectorAll('.lib-card')) {
      const hit = !libQuery || (card.dataset.name || '').includes(libQuery.toLowerCase());
      card.classList.toggle('is-filtered', !hit);
      if (hit) shown++;
    }
    const none = document.getElementById('lib-none');
    if (none) none.hidden = shown > 0;
  }

  // ---------- Instance page: mods list ----------

  const modsSeen = {};
  /** True the first time an instance's mods arrive after the skeleton, so rows cascade in once. */
  function modsEnter(id, mods) {
    const prev = modsSeen[id];
    modsSeen[id] = mods ? 'list' : 'skel';
    return motionOn() && !!mods && prev === 'skel';
  }

  let modQuery = '';
  function filterMods(q) {
    modQuery = q.trim().toLowerCase();
    const list = document.querySelector('.mod-list');
    if (!list) return;
    let shown = 0;
    const rows = list.querySelectorAll('.mod-row');
    for (const row of rows) {
      const hit = !modQuery || (row.dataset.modName || '').includes(modQuery);
      row.classList.toggle('is-filtered', !hit);
      if (hit) shown++;
    }
    const none = list.querySelector('.mod-none');
    if (none) none.hidden = !rows.length || shown > 0;
  }

  // ---------- Instance page: game output ----------

  const log = { level: 'all', query: '', follow: true, top: 0, unseen: 0, inst: null, observer: null, timer: 0 };

  function markText(text, q) {
    if (!q) return escHtml(text);
    const lower = text.toLowerCase();
    const ql = q.toLowerCase();
    let out = '';
    let i = 0;
    let j;
    while ((j = lower.indexOf(ql, i)) !== -1) {
      out += `${escHtml(text.slice(i, j))}<mark>${escHtml(text.slice(j, j + ql.length))}</mark>`;
      i = j + ql.length;
    }
    return out + escHtml(text.slice(i));
  }

  /** One log line's inner HTML: the timestamp dimmed, matches of the find box highlighted. */
  function lineInner(line, q) {
    const text = String(line);
    const m = /^\[\d{1,2}:\d{2}:\d{2}(?:\.\d+)?\]\s?/.exec(text);
    if (!m) return markText(text, q);
    return `<span class="log-ts">${markText(m[0], q)}</span>${markText(text.slice(m[0].length), q)}`;
  }

  function filterLog(q) {
    log.query = q;
    const con = document.getElementById('console');
    if (!con) return;
    for (const el of con.children) {
      if (el.classList.contains('log-empty')) continue;
      const text = el.textContent;
      const hit = !q || text.toLowerCase().includes(q.toLowerCase());
      el.classList.toggle('is-hidden', !hit);
      if (q ? hit : el.querySelector('mark')) el.innerHTML = lineInner(text, q);
    }
    if (log.follow) con.scrollTop = con.scrollHeight;
  }

  const atBottom = (el) => el.scrollHeight - el.scrollTop - el.clientHeight < 40;

  function setJump(show) {
    const jump = document.querySelector('[data-log-jump]');
    if (!jump) return;
    if (show) {
      jump.querySelector('span').textContent = log.unseen ? `${log.unseen > 999 ? '999+' : log.unseen} new line${log.unseen === 1 ? '' : 's'}` : 'Jump to latest';
    }
    jump.hidden = !show;
  }

  /** Redacts things that shouldn't leave this PC when output is shared: sign-in tokens and the Windows user name. */
  function redact(text) {
    return text
      .replace(/(--(?:accessToken|session|uuid|xuid|clientId)\s+)\S+/gi, '$1<hidden>')
      .replace(/((?:access_?token|session(?:id)?|token)["']?\s*[=:]\s*["']?)[^\s"',]+/gi, '$1<hidden>')
      .replace(/([A-Za-z]:[\\/]+Users[\\/]+)[^\\/\s]+/gi, '$1<user>')
      .replace(/(\/(?:home|Users)\/)[^/\s]+/g, '$1<user>');
  }

  async function copyLog(btn) {
    const con = document.getElementById('console');
    if (!con) return;
    const lines = [];
    for (const el of con.children) {
      if (el.classList.contains('log-empty') || el.classList.contains('is-hidden') || !el.offsetParent) continue;
      lines.push(el.textContent);
    }
    try {
      await navigator.clipboard.writeText(redact(lines.join('\n')));
      btn.classList.add('is-copied');
      btn.title = 'Copied';
      setTimeout(() => btn.classList.remove('is-copied'), 1400);
    } catch {
      restartClass(btn, 'is-denied', 450);
    }
  }

  function bindConsole() {
    log.observer?.disconnect();
    log.observer = null;
    const con = document.getElementById('console');
    if (!con) {
      log.inst = null; // coming back to an instance starts fresh, following the newest output
      return;
    }
    const inst = document.querySelector('[data-inst]')?.dataset.inst || null;
    if (inst !== log.inst) {
      log.inst = inst;
      log.follow = true;
      log.unseen = 0;
      log.query = '';
      const q = document.getElementById('log-query');
      if (q && q.value) {
        q.value = '';
        filterLog('');
      }
    }
    // A re-render always jumps to the bottom; put a reader back where they were.
    if (!log.follow) con.scrollTop = log.top;
    setJump(!log.follow);
    log.observer = new MutationObserver((records) => {
      let added = 0;
      for (const r of records) {
        for (const n of r.addedNodes) {
          if (n.nodeType !== 1 || n.classList.contains('log-empty')) continue;
          added++;
          const level = n.classList.contains('err') ? 'err' : n.classList.contains('warn') ? 'warn' : null;
          const badge = level && document.querySelector(`[data-log-n="${level}"]`);
          if (badge) {
            badge.textContent = String((Number(badge.textContent) || 0) + 1);
            badge.hidden = false;
          }
        }
      }
      if (!added) return;
      if (log.follow) con.scrollTop = con.scrollHeight;
      else {
        log.unseen += added;
        setJump(true);
      }
    });
    log.observer.observe(con, { childList: true });
  }

  // The Browse toolbar gets its backdrop only while it is pinned over scrolled results.
  function syncStuck() {
    const sticky = document.querySelector('.br-sticky');
    if (!sticky) return;
    const view = document.getElementById('view');
    // Where the bar sits once pinned: the view's top edge, after its padding and the bar's own top offset.
    const pinned = view.getBoundingClientRect().top + (parseFloat(getComputedStyle(view).paddingTop) || 0) + (parseFloat(getComputedStyle(sticky).top) || 0);
    sticky.classList.toggle('is-stuck', view.scrollTop > 0 && sticky.getBoundingClientRect().top <= pinned + 1);
  }

  document.addEventListener(
    'scroll',
    (e) => {
      if (e.target?.id === 'view') {
        syncStuck();
        return;
      }
      if (e.target?.id !== 'console') return;
      const con = e.target;
      log.top = con.scrollTop;
      const bottom = atBottom(con);
      if (bottom && !log.follow) {
        log.follow = true;
        log.unseen = 0;
        setJump(false);
      } else if (!bottom && log.follow && con.scrollHeight > con.clientHeight) {
        log.follow = false;
        setJump(true);
      }
    },
    true
  );

  // ---------- Delegated controls ----------

  function press(btn, attr) {
    for (const x of btn.parentElement.querySelectorAll(`[${attr}]`)) x.setAttribute('aria-pressed', String(x === btn));
    syncSegs(btn.parentElement.parentElement);
  }

  document.addEventListener('click', (e) => {
    const t = e.target.closest?.('[data-lib-sort], [data-log-level], [data-log-copy], [data-log-jump]');
    if (!t) return;
    if (t.dataset.libSort) {
      if (t.getAttribute('aria-pressed') === 'true') return;
      press(t, 'data-lib-sort');
      sortLibrary(t.dataset.libSort);
    } else if (t.dataset.logLevel) {
      log.level = t.dataset.logLevel;
      press(t, 'data-log-level');
      const con = document.getElementById('console');
      if (con) {
        con.classList.remove('lv-all', 'lv-warn', 'lv-err');
        con.classList.add(`lv-${log.level}`);
        if (log.follow) con.scrollTop = con.scrollHeight;
      }
    } else if (t.dataset.logCopy !== undefined) copyLog(t);
    else if (t.dataset.logJump !== undefined) {
      const con = document.getElementById('console');
      if (!con) return;
      log.follow = true;
      log.unseen = 0;
      setJump(false);
      con.scrollTo({ top: con.scrollHeight, behavior: motionOn() ? 'smooth' : 'auto' });
    }
  });

  document.addEventListener('input', (e) => {
    const id = e.target.id;
    if (id === 'lib-filter') filterLibrary(e.target.value);
    else if (id === 'mod-filter') filterMods(e.target.value);
    else if (id === 'log-query') {
      clearTimeout(log.timer);
      const value = e.target.value;
      log.timer = setTimeout(() => filterLog(value.trim()), 120);
    }
  });

  document.addEventListener('keydown', (e) => {
    if (e.key !== 'Escape' || !e.target.matches?.('#lib-filter, #mod-filter, #log-query') || !e.target.value) return;
    e.stopPropagation();
    e.target.value = '';
    e.target.dispatchEvent(new Event('input', { bubbles: true }));
  });

  // ---------- After every page render ----------

  function afterRender() {
    const view = document.getElementById('view');
    syncSegs(view);
    syncStuck();
    if (document.getElementById('lib-grid')) filterLibrary(libQuery);
    if (document.querySelector('.mod-list')) filterMods(modQuery);
    bindConsole();
  }

  function mount() {
    const view = document.getElementById('view');
    if (!view) return;
    // render() swaps the page's children; this runs right after, before the next paint.
    new MutationObserver(afterRender).observe(view, { childList: true });
    // Pills are measured in px; re-measure when the window changes size.
    let raf = 0;
    window.addEventListener('resize', () => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => {
        for (const k of Object.keys(segMem)) delete segMem[k];
        syncSegs(view);
      });
    });
    // Fonts arriving late change button widths.
    document.fonts?.ready?.then(() => syncSegs(view));
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', mount);
  else mount();

  window.StellarBrowse = {
    syncSegs,
    enterFrom,
    installStart,
    installElapsed,
    installEnd,
    isFresh,
    celebrate,
    shake,
    libSort,
    libFilter: () => libQuery,
    libMatches,
    sortInstances,
    modsEnter,
    modFilter: () => modQuery,
    logLevel: () => log.level,
    logQuery: () => log.query,
    lineInner,
    redact,
  };
})();
