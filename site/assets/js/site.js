/* Stellar Client website. No dependencies, no trackers. The only network call is to GitHub's public
   releases API (latest version, download link, changelog). */
(function () {
  'use strict';
  var dataEl = document.getElementById('site-data');
  var SITE = dataEl ? JSON.parse(dataEl.textContent) : { strings: {}, api: {} };
  var S = SITE.strings || {};
  var reduceMotion = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

  function fmt(str, vars) {
    return String(str || '').replace(/\{(\w+)\}/g, function (m, k) { return vars && k in vars ? vars[k] : m; });
  }
  function esc(s) {
    return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
      return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c];
    });
  }
  function fmtDate(iso) {
    try { return new Intl.DateTimeFormat(SITE.lang || 'en', { year: 'numeric', month: 'long', day: 'numeric' }).format(new Date(iso)); }
    catch (e) { return String(iso).slice(0, 10); }
  }

  /* ---------- language choice: remembered in localStorage only */
  document.addEventListener('click', function (e) {
    var a = e.target.closest && e.target.closest('a[data-lang]');
    if (a) { try { localStorage.setItem('stellar-lang', a.getAttribute('data-lang')); } catch (err) { /* storage off */ } }
  });
  // close open <details> language menus on outside click / Escape
  document.addEventListener('click', function (e) {
    document.querySelectorAll('details.lang-menu[open]').forEach(function (d) { if (!d.contains(e.target)) d.removeAttribute('open'); });
  });
  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape') document.querySelectorAll('details.lang-menu[open]').forEach(function (d) { d.removeAttribute('open'); d.querySelector('summary').focus(); });
  });

  /* ---------- mobile nav */
  var toggle = document.querySelector('.nav-toggle');
  var nav = document.getElementById('main-nav');
  if (toggle && nav) {
    toggle.addEventListener('click', function () {
      var open = nav.classList.toggle('open');
      toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      toggle.setAttribute('aria-label', open ? (S.menuClose || 'Close menu') : (S.menuOpen || 'Open menu'));
    });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' && nav.classList.contains('open')) { nav.classList.remove('open'); toggle.setAttribute('aria-expanded', 'false'); toggle.focus(); }
    });
    nav.addEventListener('click', function (e) { if (e.target.closest('a')) { nav.classList.remove('open'); toggle.setAttribute('aria-expanded', 'false'); } });
  }

  /* ---------- reveal on scroll */
  var reveals = document.querySelectorAll('.reveal, .frame-hero');
  if (!('IntersectionObserver' in window) || reduceMotion) {
    reveals.forEach(function (el) { el.classList.add('in'); });
  } else {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) { if (en.isIntersecting) { en.target.classList.add('in'); io.unobserve(en.target); } });
    }, { rootMargin: '0px 0px -8% 0px', threshold: 0.08 });
    reveals.forEach(function (el) { io.observe(el); });
  }

  /* ---------- starfield: paused off screen, in background tabs, and static for reduced motion */
  document.querySelectorAll('canvas.starfield').forEach(function (cv) {
    var ctx = cv.getContext('2d');
    if (!ctx) return;
    var stars = [], w = 0, h = 0, dpr = Math.min(window.devicePixelRatio || 1, 2), visible = true, raf = 0, t0 = 0;
    function resize() {
      var r = cv.getBoundingClientRect();
      w = Math.max(1, r.width); h = Math.max(1, r.height);
      cv.width = Math.round(w * dpr); cv.height = Math.round(h * dpr);
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      var n = Math.round(Math.min(260, (w * h) / 5200));
      stars = [];
      for (var i = 0; i < n; i++) {
        var z = Math.random();
        stars.push({ x: Math.random() * w, y: Math.random() * h, z: z, r: 0.35 + z * 1.25, tw: Math.random() * Math.PI * 2,
          hue: Math.random() < 0.18 ? (Math.random() < 0.5 ? '167,139,250' : '125,211,252') : '255,255,255' });
      }
      draw(0);
    }
    function draw(dt) {
      ctx.clearRect(0, 0, w, h);
      for (var i = 0; i < stars.length; i++) {
        var s = stars[i];
        if (dt) {
          s.y -= (0.006 + s.z * 0.02) * dt; s.x += (s.z - 0.5) * 0.004 * dt; s.tw += 0.0016 * dt;
          if (s.y < -2) { s.y = h + 2; s.x = Math.random() * w; }
        }
        var a = 0.35 + 0.45 * s.z + Math.sin(s.tw) * 0.18;
        ctx.beginPath(); ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2);
        ctx.fillStyle = 'rgba(' + s.hue + ',' + Math.max(0.08, Math.min(1, a)).toFixed(3) + ')';
        ctx.fill();
        if (s.r > 1.3) { ctx.beginPath(); ctx.arc(s.x, s.y, s.r * 3, 0, Math.PI * 2); ctx.fillStyle = 'rgba(' + s.hue + ',0.06)'; ctx.fill(); }
      }
    }
    function loop(t) {
      raf = 0;
      if (!visible || document.hidden) return;
      var dt = t0 ? Math.min(64, t - t0) : 16; t0 = t;
      draw(dt);
      raf = requestAnimationFrame(loop);
    }
    function start() { if (!reduceMotion && !raf && visible && !document.hidden) { t0 = 0; raf = requestAnimationFrame(loop); } }
    resize();
    var rt; window.addEventListener('resize', function () { clearTimeout(rt); rt = setTimeout(resize, 150); });
    if ('IntersectionObserver' in window) {
      new IntersectionObserver(function (en) { visible = en[0].isIntersecting; if (visible) start(); }).observe(cv);
    }
    document.addEventListener('visibilitychange', start);
    start();
  });

  /* ---------- showcase tabs */
  document.querySelectorAll('[data-showcase]').forEach(function (root) {
    var tabs = Array.prototype.slice.call(root.querySelectorAll('[role="tab"]'));
    function select(tab, focus) {
      tabs.forEach(function (t) {
        var on = t === tab;
        t.setAttribute('aria-selected', on ? 'true' : 'false');
        t.tabIndex = on ? 0 : -1;
        var p = document.getElementById(t.getAttribute('aria-controls'));
        if (p) { if (on) p.setAttribute('data-active', ''); else p.removeAttribute('data-active'); }
      });
      if (focus) tab.focus();
    }
    tabs.forEach(function (t, i) {
      t.addEventListener('click', function () { select(t); });
      t.addEventListener('keydown', function (e) {
        var k = e.key, n = null;
        if (k === 'ArrowDown' || k === 'ArrowRight') n = tabs[(i + 1) % tabs.length];
        if (k === 'ArrowUp' || k === 'ArrowLeft') n = tabs[(i - 1 + tabs.length) % tabs.length];
        if (k === 'Home') n = tabs[0];
        if (k === 'End') n = tabs[tabs.length - 1];
        if (n) { e.preventDefault(); select(n, true); }
      });
    });
  });

  /* ---------- PvP Styles: one style at a time, chosen by the URL hash */
  var stylesRoot = document.querySelector('.styles');
  if (stylesRoot) {
    var panels = Array.prototype.slice.call(stylesRoot.querySelectorAll('[data-style-panel]'));
    var links = Array.prototype.slice.call(document.querySelectorAll('.style-tabs a[data-style]'));
    stylesRoot.classList.add('tabbed');
    function show(id, scroll) {
      var target = panels.filter(function (p) { return p.id === id; })[0] || panels[0];
      panels.forEach(function (p) { p.classList.toggle('active', p === target); });
      links.forEach(function (a) { if (a.getAttribute('data-style') === target.id) a.setAttribute('aria-current', 'true'); else a.removeAttribute('aria-current'); });
      var cur = links.filter(function (a) { return a.getAttribute('data-style') === target.id; })[0];
      if (cur && cur.scrollIntoView) { var ul = cur.parentNode.parentNode; ul.scrollLeft = cur.parentNode.offsetLeft - 20; }
      if (scroll) { var tabsBar = document.querySelector('.style-tabs'); window.scrollTo({ top: Math.max(0, tabsBar.offsetTop - 70), behavior: reduceMotion ? 'auto' : 'smooth' }); }
    }
    links.forEach(function (a) {
      a.addEventListener('click', function (e) {
        e.preventDefault();
        var id = a.getAttribute('data-style');
        history.replaceState(null, '', '#' + id);
        show(id, true);
      });
    });
    window.addEventListener('hashchange', function () { show(location.hash.slice(1), true); });
    show(location.hash.slice(1), false);
    // filters
    stylesRoot.querySelectorAll('.mod-filter').forEach(function (f) {
      f.hidden = false;
      var panel = f.closest('[data-style-panel]');
      f.addEventListener('click', function (e) {
        var b = e.target.closest('button[data-filter]');
        if (!b) return;
        var kind = b.getAttribute('data-filter');
        f.querySelectorAll('button').forEach(function (x) { x.setAttribute('aria-pressed', x === b ? 'true' : 'false'); });
        panel.querySelectorAll('.mod').forEach(function (m) { m.hidden = kind !== 'all' && m.getAttribute('data-kind') !== kind; });
      });
    });
  }

  /* ---------- legal TOC highlight */
  var tocLinks = document.querySelectorAll('.legal-toc a');
  if (tocLinks.length && 'IntersectionObserver' in window) {
    var map = {};
    tocLinks.forEach(function (a) { map[a.getAttribute('href').slice(1)] = a; });
    var tio = new IntersectionObserver(function (en) {
      en.forEach(function (x) {
        if (x.isIntersecting) { tocLinks.forEach(function (a) { a.classList.remove('active'); }); var a = map[x.target.id]; if (a) a.classList.add('active'); }
      });
    }, { rootMargin: '-20% 0px -70% 0px' });
    document.querySelectorAll('.prose h2[id]').forEach(function (h) { tio.observe(h); });
  }

  /* ---------- copy buttons (press kit) */
  document.querySelectorAll('button.copy').forEach(function (b) {
    b.addEventListener('click', function () {
      var text = b.getAttribute('data-copy');
      var from = b.getAttribute('data-copy-from');
      if (from) { var el = document.getElementById(from); text = el ? el.textContent : ''; }
      var label = b.textContent;
      function done() { b.textContent = S.copied || 'Copied'; setTimeout(function () { b.textContent = label; }, 1400); }
      if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(text).then(done, function () {});
    });
  });

  /* ---------- GitHub releases: one request, cached for 10 minutes in sessionStorage */
  function getJSON(url, key) {
    try {
      var c = JSON.parse(sessionStorage.getItem(key) || 'null');
      if (c && Date.now() - c.t < 600000) return Promise.resolve(c.d);
    } catch (e) { /* ignore */ }
    if (!window.fetch) return Promise.reject(new Error('no fetch'));
    return fetch(url, { headers: { Accept: 'application/vnd.github+json' }, credentials: 'omit', referrerPolicy: 'no-referrer' })
      .then(function (r) { if (!r.ok) throw new Error('HTTP ' + r.status); return r.json(); })
      .then(function (d) { try { sessionStorage.setItem(key, JSON.stringify({ t: Date.now(), d: d })); } catch (e) { /* ignore */ } return d; });
  }
  /* The release list: GitHub's API first, then the copy saved into the site when it was last built
     (it rebuilds after every release), for networks that hit GitHub's 60-requests-an-hour limit. */
  function releaseList() {
    return getJSON(SITE.api.releases, 'stellar-release-list').catch(function () {
      if (!SITE.api.snapshot) throw new Error('no snapshot');
      return getJSON(SITE.api.snapshot, 'stellar-release-snapshot').then(function (list) {
        if (!list || !list.length) throw new Error('empty snapshot');
        return list;
      });
    });
  }
  function published(list) { return (list || []).filter(function (r) { return !r.draft && !r.prerelease; }); }
  function installerAsset(rel) {
    var list = (rel && rel.assets) || [];
    for (var i = 0; i < list.length; i++) if (/^Stellar-Launcher-Setup-.*\.exe$/i.test(list[i].name)) return list[i];
    return null;
  }
  function mb(bytes) { return fmt(S.mb || '{n} MB', { n: Math.round(bytes / 1048576) }); }

  var dlLinks = document.querySelectorAll('[data-dl]');
  var needsLatest = dlLinks.length || document.querySelector('[data-dl-version]');
  if (needsLatest && SITE.api && SITE.api.releases) {
    releaseList().then(function (list) {
      var rel = published(list)[0];
      if (!rel) throw new Error('no release');
      var asset = installerAsset(rel);
      var ver = rel.tag_name || '';
      if (asset) {
        dlLinks.forEach(function (a) {
          a.href = asset.browser_download_url;
          var meta = a.querySelector('[data-dl-meta]');
          if (meta) meta.textContent = fmt(S.dlMeta, { version: ver, size: mb(asset.size) });
        });
      }
      document.querySelectorAll('[data-dl-version]').forEach(function (el) { el.textContent = ver || '—'; });
      document.querySelectorAll('[data-dl-date]').forEach(function (el) { el.textContent = rel.published_at ? fmtDate(rel.published_at) : '—'; });
      document.querySelectorAll('[data-dl-size]').forEach(function (el) { el.textContent = asset ? mb(asset.size) : '—'; });
      if (!asset) document.querySelectorAll('[data-dl-fallback]').forEach(function (el) { el.hidden = false; });
    }).catch(function () {
      document.querySelectorAll('[data-dl-version],[data-dl-date],[data-dl-size]').forEach(function (el) { el.textContent = '—'; });
      document.querySelectorAll('[data-dl-fallback]').forEach(function (el) { el.hidden = false; });
    });
  }

  /* ---------- changelog: a tiny, safe markdown renderer (everything escaped first) */
  function inline(s) {
    s = esc(s);
    s = s.replace(/`([^`]+)`/g, '<code>$1</code>');
    s = s.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
    s = s.replace(/(^|[^*])\*([^*\s][^*]*)\*/g, '$1<em>$2</em>');
    s = s.replace(/(^|[\s(])_([^_\s][^_]*?)_(?=$|[\s).,!?:;])/g, '$1<em>$2</em>');
    s = s.replace(/\[([^\]]+)\]\((https:\/\/[^\s)]+)\)/g, '<a href="$2" rel="noopener">$1</a>');
    s = s.replace(/(^|[\s(])(https:\/\/[^\s<)]+)/g, function (m, pre, url) {
      var label = url.replace(/^https:\/\/github\.com\/[^/]+\/[^/]+\/compare\//, '').replace(/^https:\/\/github\.com\/[^/]+\/[^/]+\/(?:pull|issues)\/(\d+).*$/, '#$1');
      return pre + '<a href="' + url + '" rel="noopener">' + label + '</a>';
    });
    return s;
  }
  function markdown(md) {
    var lines = String(md || '').replace(/\r\n?/g, '\n').split('\n');
    var out = [], list = null, para = [];
    function flushPara() { if (para.length) { out.push('<p>' + inline(para.join(' ')) + '</p>'); para = []; } }
    function flushList() { if (list) { out.push('<' + list.type + '>' + list.items.map(function (i) { return '<li>' + inline(i) + '</li>'; }).join('') + '</' + list.type + '>'); list = null; } }
    lines.forEach(function (raw) {
      var line = raw.replace(/\s+$/, '');
      var m;
      if (!line.trim()) { flushPara(); flushList(); return; }
      if ((m = line.match(/^(#{1,6})\s+(.*)$/))) { flushPara(); flushList(); var lv = Math.min(4, m[1].length + 2); out.push('<h' + lv + '>' + inline(m[2]) + '</h' + lv + '>'); return; }
      if ((m = line.match(/^\s*[-*+]\s+(.*)$/))) { flushPara(); if (!list || list.type !== 'ul') { flushList(); list = { type: 'ul', items: [] }; } list.items.push(m[1]); return; }
      if ((m = line.match(/^\s*\d+[.)]\s+(.*)$/))) { flushPara(); if (!list || list.type !== 'ol') { flushList(); list = { type: 'ol', items: [] }; } list.items.push(m[1]); return; }
      if (/^\s*(---|\*\*\*|___)\s*$/.test(line)) { flushPara(); flushList(); out.push('<hr>'); return; }
      if (list && /^\s{2,}\S/.test(raw)) { list.items[list.items.length - 1] += ' ' + line.trim(); return; }
      flushList(); para.push(line.trim());
    });
    flushPara(); flushList();
    return out.join('');
  }
  var cl = document.getElementById('changelog');
  if (cl && SITE.api && SITE.api.releases) {
    releaseList().then(function (list) {
      var rels = published(list);
      if (!rels.length) { cl.innerHTML = '<p class="muted">' + esc(S.clEmpty) + '</p>'; return; }
      cl.innerHTML = rels.map(function (r, i) {
        var asset = installerAsset(r);
        var title = r.name && r.name !== r.tag_name ? r.name : r.tag_name;
        var body = r.body && r.body.trim() ? markdown(r.body) : '<p class="muted">' + esc(S.clNoNotes) + '</p>';
        return '<article class="release glass">' +
          '<header class="release-head"><h2>' + esc(title) + '</h2>' + (i === 0 ? '<span class="badge tier-essential">' + esc(S.clLatest) + '</span>' : '') +
          '<span class="release-date"><time datetime="' + esc(r.published_at) + '">' + esc(fmtDate(r.published_at)) + '</time></span></header>' +
          '<div class="release-body">' + body + '</div>' +
          '<div class="release-actions">' +
          (asset && i === 0 ? '<a class="btn btn-primary btn-sm" href="' + esc(asset.browser_download_url) + '">' + esc(fmt(S.clDownload, { name: asset.name })) + '</a>' : '') +
          '<a class="btn btn-ghost btn-sm" href="' + esc(r.html_url) + '" rel="noopener">' + esc(S.clView) + '</a></div></article>';
      }).join('');
    }).catch(function () {
      cl.innerHTML = '<div class="notice notice-info"><p>' + esc(S.clError) + ' <a href="' + esc(SITE.latest.replace(/\/latest$/, '')) + '" rel="noopener">' + esc(S.clErrorLink) + '</a>.</p></div>';
    });
  }
})();
