// Stellar shell: page transitions, the gliding nav-rail indicator, dialog behaviour (focus, Esc,
// zoom-from-the-click), the sign-in gate's enter/leave, and the Settings page's live parts
// (section tabs + scrollspy, search, slider bubbles + ticks, the unsaved-changes bar).
// Loaded after fx.js and before app.js; exposes window.StellarShell. Pure DOM, no app state.
(() => {
  const Fx = window.StellarFx;
  const motion = () => Fx.motionOn();
  const $ = (sel, root = document) => root.querySelector(sel);
  const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];

  // ---------- Page transitions ----------
  // Moving down the rail, the new page rises from below; moving up, it settles from above;
  // opening an instance from the Library slides in from the right, and back out to the left.

  // The rail's order, top to bottom (an instance page sits under Library).
  const ORDER = { home: 0, library: 1, instance: 1.5, browse: 2, wardrobe: 3, shop: 4, friends: 5, settings: 6 };
  /** The rail's order after Settings > Appearance > Sidebar pages moved things around. */
  function setOrder(ids) {
    ids.forEach((id, i) => (ORDER[id] = i));
    ORDER.instance = (ORDER.library ?? 1) + 0.5;
    ORDER.settings = ids.length + 1;
  }
  let enterTimer = 0;

  function enterView(el, from, to) {
    if (!el) return;
    clearTimeout(enterTimer);
    el.classList.remove('view-enter');
    if (!motion()) return;
    let dir = 'fade';
    if (from === 'library' && to === 'instance') dir = 'in';
    else if (from === 'instance' && to === 'library') dir = 'out';
    else if ((ORDER[to] ?? 0) > (ORDER[from] ?? 0)) dir = 'down';
    else if ((ORDER[to] ?? 0) < (ORDER[from] ?? 0)) dir = 'up';
    el.dataset.enter = dir;
    void el.offsetWidth;
    el.classList.add('view-enter');
    // Once the entrance has played, drop the class: later re-renders of the same page
    // (progress, social updates) must not replay it.
    enterTimer = setTimeout(() => el.classList.remove('view-enter'), to === 'home' ? 1800 : 1100);
  }

  // ---------- Nav rail: one indicator that glides (and stretches) between every item ----------

  const ind = { el: null, y: null, id: null };

  function placeNav(activeId, dirty = false) {
    const rail = $('.rail');
    if (!rail) return;
    if (!ind.el || !ind.el.isConnected) {
      ind.el = document.createElement('span');
      ind.el.className = 'nav-ind rail-ind';
      ind.el.setAttribute('aria-hidden', 'true');
      rail.prepend(ind.el);
    }
    $('[data-nav="settings"]', rail)?.classList.toggle('has-dot', dirty);
    const el = ind.el;
    const btn = activeId ? $(`[data-nav="${activeId}"]`, rail) : null;
    if (!btn) {
      el.style.opacity = '0';
      ind.y = null;
      ind.id = null;
      return;
    }
    const y = Math.round(btn.getBoundingClientRect().top - rail.getBoundingClientRect().top);
    el.style.opacity = '1';
    if (ind.y === y && ind.id === activeId) return;
    const from = ind.y;
    const moved = ind.id !== activeId;
    ind.y = y;
    ind.id = activeId;
    el.style.transform = `translateY(${y}px)`;
    if (from === null || !moved || !motion()) return; // first paint or a window resize: just jump
    const dist = Math.abs(y - from);
    const stretch = 1 + Math.min(0.3, dist / 1000);
    for (const a of el.getAnimations()) a.cancel();
    el.animate(
      [
        { transform: `translateY(${from}px) scaleY(1)` },
        { transform: `translateY(${from + (y - from) * 0.6}px) scaleY(${stretch})`, offset: 0.45 },
        { transform: `translateY(${y}px) scaleY(1)` },
      ],
      { duration: Math.round(320 + Math.min(dist, 600) * 0.3), easing: 'cubic-bezier(0.22, 1, 0.36, 1)' },
    );
    btn.classList.add('nav-pop');
  }

  window.addEventListener('resize', () => {
    if (ind.id) placeNav(ind.id, !!$('[data-nav="settings"].has-dot'));
  });

  // ---------- Dialogs ----------

  let lastPointer = { x: 0, y: 0, t: -1e9 };
  let returnFocus = null;
  let closeFn = null;
  document.addEventListener('pointerdown', (e) => (lastPointer = { x: e.clientX, y: e.clientY, t: performance.now() }), true);

  const FOCUSABLE = 'a[href], button:not([disabled]), input:not([disabled]):not([type="hidden"]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

  /** Called right after a dialog's HTML is in the page. `prev` is what had focus before it opened. */
  function modalOpened(root, prev, close) {
    closeFn = close;
    const modal = $('.modal', root);
    if (!modal) return;
    if (prev && prev !== document.body && prev.isConnected && !root.contains(prev)) returnFocus = prev;
    modal.tabIndex = -1;
    const h = $('h1, h2, h3', modal);
    if (h) {
      h.id ||= 'modal-title';
      modal.setAttribute('aria-labelledby', h.id);
    }
    // Grow out of whatever was just clicked, so the window feels attached to its button.
    if (motion() && performance.now() - lastPointer.t < 800) {
      const r = modal.getBoundingClientRect();
      const ox = Math.max(-r.width * 0.4, Math.min(r.width * 1.4, lastPointer.x - r.left));
      const oy = Math.max(-r.height * 0.4, Math.min(r.height * 1.4, lastPointer.y - r.top));
      modal.style.transformOrigin = `${ox}px ${oy}px`;
    }
  }

  function modalClosed() {
    const target = returnFocus;
    returnFocus = null;
    if (target && target.isConnected && !target.closest('[inert]')) target.focus({ preventScroll: true });
    else document.getElementById('view')?.focus({ preventScroll: true });
  }

  // While a dialog is up it owns the keyboard: Esc closes just the dialog, Tab stays inside it.
  window.addEventListener(
    'keydown',
    (e) => {
      const overlay = $('#modal-root .overlay');
      if (!overlay) return;
      if (e.key === 'Escape') {
        e.preventDefault();
        e.stopPropagation();
        if (!overlay.classList.contains('closing')) closeFn?.();
        return;
      }
      if (e.key !== 'Tab' || overlay.classList.contains('closing')) return;
      const modal = $('.modal', overlay);
      const items = $$(FOCUSABLE, modal).filter((x) => x.offsetParent !== null);
      if (!items.length) {
        e.preventDefault();
        modal.focus();
        return;
      }
      const first = items[0];
      const last = items[items.length - 1];
      if (!modal.contains(document.activeElement)) {
        e.preventDefault();
        (e.shiftKey ? last : first).focus();
      } else if (e.shiftKey && (document.activeElement === first || document.activeElement === modal)) {
        e.preventDefault();
        last.focus();
      } else if (!e.shiftKey && document.activeElement === last) {
        e.preventDefault();
        first.focus();
      }
    },
    true,
  );

  // ---------- Sign-in gate: enter once, leave with a flourish ----------

  let gateTimer = 0;

  /**
   * Shows or hides the gate with motion. Returns true when the gate should be (re)built now.
   * `opts.success`: an account just arrived (chime + sparks); `opts.onHidden`: runs once it's gone.
   */
  function gateState(gate, needed, opts = {}) {
    if (needed) {
      clearTimeout(gateTimer);
      if (gate.hidden || gate.classList.contains('gate-leave')) {
        gate.classList.remove('gate-leave');
        gate.hidden = false;
        gate.dataset.key = '';
        if (motion()) {
          gate.classList.add('gate-enter');
          setTimeout(() => gate.classList.remove('gate-enter'), 1400);
        }
      }
      return true;
    }
    if (gate.hidden || gate.classList.contains('gate-leave')) return false;
    const done = () => {
      gate.hidden = true;
      gate.classList.remove('gate-leave');
      gate.dataset.key = '';
      opts.onHidden?.();
    };
    if (opts.success) Fx.play('ready');
    if (!motion()) {
      done();
      return false;
    }
    if (opts.success) {
      const r = $('.gate-card', gate)?.getBoundingClientRect();
      if (r) Fx.burst(r.left + r.width / 2, r.top + r.height * 0.3, { count: 26, power: 1.6 });
    }
    gate.classList.add('gate-leave');
    gateTimer = setTimeout(done, 650);
    return false;
  }

  // ---------- Settings page ----------

  const FIELD_IDS = ['username', 'memory', 'gc', 'graphics-card', 'after-launch', 'jvm-args', 'join-server', 'java', 'social-url', 'snapshots', 'discord-rpc', 'social-on'];
  const S = { draft: new Map(), baseline: new Map(), query: '', focus: null, observer: null, lastView: null, tickAt: 0, spyRaf: 0 };
  const valOf = (el) => (el.type === 'checkbox' ? el.checked : el.value);
  const isPage = () => !!document.getElementById('settings-search');

  /** A sensible memory amount: 3 GB on 8 GB PCs, 4 GB on 16, 6 GB on 32+, never over half. */
  function recommendedMemory(totalMb, maxMb) {
    const gb = totalMb / 1024;
    let mb = gb >= 31 ? 6144 : gb >= 15 ? 4096 : gb >= 7 ? 3072 : 2048;
    mb = Math.min(mb, Math.floor(totalMb / 2 / 512) * 512, maxMb);
    return Math.max(1024, mb);
  }

  function rangeText(r) {
    const v = Number(r.value);
    if (r.dataset.unit === 'gb') return `${(v / 1024).toFixed(1)} GB`;
    if (r.dataset.unit === 'pct') return `${Math.round(v * 100)}%`;
    if (r.dataset.suffix) return `${v}${r.dataset.suffix}`;
    return String(v);
  }

  /** Keeps a slider's bubble and marks in step with its value (called from app.js fillRange). */
  function syncRange(r) {
    const wrap = r.closest('.range-wrap');
    if (!wrap) return;
    const p = (r.value - r.min) / (r.max - r.min || 1);
    wrap.style.setProperty('--p', String(p));
    const bubble = $('.range-bubble', wrap);
    if (bubble) bubble.textContent = rangeText(r);
    if (r.id === 'memory') {
      const half = Number(wrap.dataset.half || Infinity);
      wrap.classList.toggle('warn', Number(r.value) > half);
      document.getElementById('mem-warn')?.classList.toggle('show', Number(r.value) > half);
      const out = document.getElementById('memory-value');
      if (out) out.textContent = rangeText(r);
    }
  }

  function tick(r) {
    const now = performance.now();
    if (now - S.tickAt < 45) return; // a fast drag would otherwise machine-gun
    S.tickAt = now;
    Fx.tickLevel = (r.value - r.min) / (r.max - r.min || 1);
    Fx.play('tick');
  }

  function syncSwitchBox(input) {
    input.closest('.switch-box')?.querySelector('.switch')?.classList.toggle('on', input.checked);
  }

  function updateDirty() {
    let n = 0;
    for (const [id, base] of S.baseline) {
      const el = document.getElementById(id);
      if (el && valOf(el) !== base) n++;
    }
    const bar = $('.save-bar');
    if (bar) {
      bar.classList.toggle('show', n > 0);
      bar.inert = n === 0;
      $('.save-count', bar).textContent = n === 1 ? '1 unsaved change' : `${n} unsaved changes`;
    }
    $('[data-nav="settings"]')?.classList.toggle('has-dot', S.draft.size > 0);
  }

  function resetDraft() {
    for (const [id, base] of S.baseline) {
      const el = document.getElementById(id);
      if (!el) continue;
      if (el.type === 'checkbox') {
        el.checked = base;
        syncSwitchBox(el);
      } else el.value = base;
      if (el.type === 'range') el.dispatchEvent(new Event('input', { bubbles: true }));
    }
    S.draft.clear();
    updateDirty();
    Fx.play('off');
  }

  // Tabs: the pill under the active section name glides; the page scrolls under a sticky bar.
  function placeTabs(animate) {
    const tabs = $('.set-tabs');
    if (!tabs) return;
    const pill = $('.set-tab-ind', tabs);
    const cur = $('.set-tab[aria-current="true"]', tabs) || $('.set-tab', tabs);
    if (!pill || !cur) return;
    if (!animate) pill.style.transition = 'none';
    pill.style.transform = `translateX(${cur.offsetLeft}px)`;
    pill.style.width = `${cur.offsetWidth}px`;
    if (!animate) {
      void pill.offsetWidth;
      pill.style.transition = '';
    }
  }

  function placeSeg(animate) {
    for (const seg of $$('.seg.has-ind')) {
      const pill = $('.seg-ind', seg);
      const cur = $('[aria-pressed="true"]', seg);
      if (!pill || !cur) continue;
      if (!animate) pill.style.transition = 'none';
      pill.style.transform = `translateX(${cur.offsetLeft - 3}px)`;
      pill.style.width = `${cur.offsetWidth}px`;
      if (!animate) {
        void pill.offsetWidth;
        pill.style.transition = '';
      }
    }
  }

  function spy() {
    S.spyRaf = 0;
    const view = document.getElementById('view');
    const bar = $('.set-bar');
    if (!view || !bar) return;
    const line = bar.getBoundingClientRect().bottom + 40;
    const secs = $$('.set-sec').filter((s) => !s.classList.contains('set-hide'));
    if (!secs.length) return;
    let cur = secs[0];
    for (const s of secs) if (s.getBoundingClientRect().top <= line) cur = s;
    if (view.scrollTop + view.clientHeight >= view.scrollHeight - 4) cur = secs[secs.length - 1];
    const id = cur.id.replace('set-', '');
    let changed = false;
    for (const t of $$('.set-tab')) {
      const on = t.dataset.setJump === id;
      if (on !== (t.getAttribute('aria-current') === 'true')) changed = true;
      if (on) t.setAttribute('aria-current', 'true');
      else t.removeAttribute('aria-current');
    }
    if (changed) placeTabs(true);
  }

  function jumpTo(id) {
    const sec = document.getElementById(`set-${id}`);
    if (!sec || sec.classList.contains('set-hide')) return;
    for (const t of $$('.set-tab')) t.toggleAttribute('aria-current', t.dataset.setJump === id);
    for (const t of $$('.set-tab[aria-current]')) t.setAttribute('aria-current', 'true');
    placeTabs(true);
    sec.scrollIntoView({ block: 'start', behavior: motion() ? 'smooth' : 'instant' });
    if (motion()) {
      sec.classList.remove('set-flash');
      void sec.offsetWidth;
      sec.classList.add('set-flash');
    }
  }

  // Search: hides rows that don't match, hides empty sections, highlights the matched words.
  const HILITE_SEL = '.settings-title h2, .set-sub, .opt-title, .opt-hint, .field > label, .field .hint, .bg-label .name, .sound-btn .nm, .look-name';

  function applySearch() {
    const q = S.query.trim().toLowerCase();
    let any = false;
    for (const sec of $$('.set-sec')) {
      const secHit = q && (`${$('h2', sec)?.textContent || ''} ${sec.dataset.k || ''}`).toLowerCase().includes(q);
      let hits = 0;
      for (const it of $$('.set-item', sec)) {
        const m = !q || secHit || `${it.textContent} ${it.dataset.k || ''}`.toLowerCase().includes(q);
        it.classList.toggle('set-hide', !m);
        if (m) hits++;
      }
      sec.classList.toggle('set-hide', hits === 0);
      // A group's heading goes when none of its rows match.
      for (const g of $$('.set-group', sec)) g.classList.toggle('set-hide', !$('.set-item:not(.set-hide)', g));
      $(`.set-tab[data-set-jump="${sec.id.replace('set-', '')}"]`)?.toggleAttribute('disabled', hits === 0);
      if (hits) any = true;
    }
    const empty = $('.set-empty');
    if (empty) {
      empty.hidden = any;
      const b = $('b', empty);
      if (b) b.textContent = S.query.trim();
    }
    if (window.Highlight && CSS.highlights) {
      CSS.highlights.delete('set-hit');
      if (q) {
        const ranges = [];
        for (const el of $$(HILITE_SEL, $('.settings-stack') || document)) {
          const walker = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
          for (let n = walker.nextNode(); n; n = walker.nextNode()) {
            const text = n.data.toLowerCase();
            for (let i = text.indexOf(q); i !== -1; i = text.indexOf(q, i + q.length)) {
              const r = new Range();
              r.setStart(n, i);
              r.setEnd(n, i + q.length);
              ranges.push(r);
            }
          }
        }
        if (ranges.length) CSS.highlights.set('set-hit', new Highlight(...ranges));
      }
    }
    const view = document.getElementById('view');
    const head = $('#view .page-head');
    if (q && view && head && view.scrollTop > head.offsetHeight) view.scrollTop = head.offsetHeight;
    spy();
  }

  function reveal() {
    S.observer?.disconnect();
    const view = document.getElementById('view');
    const secs = $$('.set-sec');
    S.observer = new IntersectionObserver(
      (entries) => {
        let i = 0;
        for (const en of entries) {
          if (!en.isIntersecting) continue;
          const el = en.target;
          el.style.setProperty('--d', `${80 + i++ * 70}ms`);
          el.classList.add('set-in');
          el.classList.remove('set-wait');
          S.observer.unobserve(el);
        }
      },
      { root: view, rootMargin: '0px 0px -6% 0px', threshold: 0.02 },
    );
    for (const s of secs) {
      s.classList.add('set-wait');
      $$('.set-item', s).forEach((it, i) => it.style.setProperty('--ri', String(Math.min(i, 8))));
      S.observer.observe(s);
    }
  }

  function mountSettings(entered) {
    if (!isPage()) return;
    if (entered) S.query = '';
    S.baseline.clear();
    for (const id of FIELD_IDS) {
      const el = document.getElementById(id);
      if (el) S.baseline.set(id, valOf(el));
    }
    // Bring back anything typed but not saved (a re-render, or a trip to another page and back).
    for (const [id, v] of [...S.draft]) {
      const el = document.getElementById(id);
      if (!el || S.baseline.get(id) === v) {
        S.draft.delete(id);
        continue;
      }
      if (el.type === 'checkbox') {
        el.checked = v;
        syncSwitchBox(el);
      } else el.value = v;
    }
    for (const r of $$('#view .range-wrap input[type="range"]')) syncRange(r);
    updateDirty();
    const search = document.getElementById('settings-search');
    if (S.query) {
      search.value = S.query;
      applySearch();
    }
    if (S.focus) {
      const a = document.activeElement;
      const el = document.getElementById(S.focus.id);
      if (el && (!a || a === document.body || a.id === 'view')) {
        el.focus({ preventScroll: true });
        try {
          if (S.focus.s != null) el.setSelectionRange(S.focus.s, S.focus.e);
        } catch {
          // not a text field
        }
      }
      S.focus = null;
    }
    placeSeg(false);
    spy();
    placeTabs(false);
    if (entered && motion()) reveal();
  }

  /** app.js render() calls this before it replaces the page, so focus can come back afterwards. */
  function beforeRender() {
    const a = document.activeElement;
    S.focus = null;
    if (a && a.id && a.closest?.('#view') && isPage()) {
      let s = null;
      let e = null;
      try {
        s = a.selectionStart;
        e = a.selectionEnd;
      } catch {
        // not a text field
      }
      S.focus = { id: a.id, s, e };
    }
  }

  /** app.js render() calls this after the page is in place. */
  function afterRender(view) {
    const entered = view !== S.lastView;
    S.lastView = view;
    if (view === 'settings') {
      mountSettings(entered);
      return;
    }
    if (entered) {
      S.observer?.disconnect();
      if (window.CSS?.highlights) CSS.highlights.delete('set-hit');
    }
  }

  // --- live wiring (document-level, so it survives re-renders) ---

  document.addEventListener('input', (e) => {
    const t = e.target;
    if (!t?.closest?.('#view') || !isPage()) return;
    if (t.id === 'settings-search') {
      S.query = t.value;
      applySearch();
      return;
    }
    if (t.type === 'range' && t.closest('.range-wrap')) {
      syncRange(t);
      // Let the volume pref land first, so the tick plays at the new loudness.
      if (e.isTrusted) queueMicrotask(() => tick(t));
    }
    if (FIELD_IDS.includes(t.id)) {
      const v = valOf(t);
      if (S.baseline.get(t.id) === v) S.draft.delete(t.id);
      else S.draft.set(t.id, v);
      updateDirty();
    }
  });

  document.addEventListener('change', (e) => {
    const t = e.target;
    if (!isPage() || !FIELD_IDS.includes(t.id)) return;
    if (t.type === 'checkbox') {
      syncSwitchBox(t);
      Fx.play(t.checked ? 'on' : 'off');
      const sw = t.closest('.switch-box')?.querySelector('.switch');
      if (sw) flashSwitch(sw, t.checked);
    }
    const v = valOf(t);
    if (S.baseline.get(t.id) === v) S.draft.delete(t.id);
    else S.draft.set(t.id, v);
    updateDirty();
  });

  function flashSwitch(sw, on) {
    sw.classList.remove('just-on', 'just-off');
    if (!motion()) return;
    void sw.offsetWidth;
    sw.classList.add(on ? 'just-on' : 'just-off');
    if (on) {
      const r = sw.getBoundingClientRect();
      Fx.burst(r.right - 12, r.top + r.height / 2, { count: 7, power: 0.45 });
    }
  }

  document.addEventListener('click', (e) => {
    const t = e.target.closest?.('[data-pref], [data-sound-pack], [data-set-jump], [data-set-reset], [data-mem-rec], [data-set-clear]');
    if (!t) return;
    if (t.dataset.pref) {
      // app.js flips the pref and the class in its own click handler; react once it has.
      const wasSoundOff = t.dataset.pref === 'sound' && !Fx.prefs().sound;
      requestAnimationFrame(() => {
        flashSwitch(t, t.classList.contains('on'));
        if (wasSoundOff && Fx.prefs().sound) Fx.play('on');
      });
    } else if (t.dataset.soundPack) requestAnimationFrame(() => placeSeg(true));
    else if (t.dataset.setJump) jumpTo(t.dataset.setJump);
    else if (t.dataset.setReset !== undefined) resetDraft();
    else if (t.dataset.setClear !== undefined) {
      const input = document.getElementById('settings-search');
      if (input) {
        input.value = '';
        S.query = '';
        applySearch();
        input.focus();
      }
    } else if (t.dataset.memRec) {
      const r = document.getElementById('memory');
      if (!r) return;
      r.value = t.dataset.memRec;
      r.dispatchEvent(new Event('input', { bubbles: true }));
      Fx.tickLevel = (r.value - r.min) / (r.max - r.min || 1);
      Fx.play('tick');
      const mark = $('.mem-mark');
      if (mark && motion()) {
        mark.classList.remove('ping');
        void mark.offsetWidth;
        mark.classList.add('ping');
      }
    }
  });

  // A slider's bubble stays up while it's dragged.
  document.addEventListener('pointerdown', (e) => {
    const r = e.target.closest?.('.range-wrap input[type="range"]');
    if (!r) return;
    const wrap = r.closest('.range-wrap');
    wrap.classList.add('dragging');
    window.addEventListener('pointerup', () => wrap.classList.remove('dragging'), { once: true });
  });

  document.addEventListener('keydown', (e) => {
    if (!isPage() || $('#modal-root .overlay')) return;
    const search = document.getElementById('settings-search');
    const typing = e.target.matches?.('input, select, textarea');
    if ((e.ctrlKey && e.key.toLowerCase() === 'f') || (e.key === '/' && !typing)) {
      e.preventDefault();
      search.focus();
      search.select();
    } else if (e.ctrlKey && e.key.toLowerCase() === 's') {
      e.preventDefault();
      if (S.draft.size) $('.save-bar [data-action="save-settings"]')?.click();
    } else if (e.key === 'Escape' && e.target === search && search.value) {
      search.value = '';
      S.query = '';
      applySearch();
    }
  });

  let spyBound = false;
  function bindSpy() {
    const view = document.getElementById('view');
    if (!view || spyBound) return;
    spyBound = true;
    view.addEventListener(
      'scroll',
      () => {
        if (isPage() && !S.spyRaf) S.spyRaf = requestAnimationFrame(spy);
      },
      { passive: true },
    );
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', bindSpy);
  else bindSpy();

  window.addEventListener('resize', () => {
    if (!isPage()) return;
    placeTabs(false);
    placeSeg(false);
  });

  window.StellarShell = {
    enterView,
    setOrder,
    placeNav,
    modalOpened,
    modalClosed,
    gateState,
    beforeRender,
    afterRender,
    syncRange,
    recommendedMemory,
    settingsDirty: () => S.draft.size > 0,
  };
})();
