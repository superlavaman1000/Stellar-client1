// Stellar FX: UI sounds, click ripples and spark bursts, cursor trail, the 3D voxel logo,
// the boot splash and the launch (loading) screen. Loaded before app.js; exposes window.StellarFx.
(() => {
  // ---------- UI preferences (kept in localStorage, applied live) ----------

  const PREF_KEY = 'stellar.ui';
  // soundPack: 'main' or 'alt' (the alternate recordings). hoverSounds: a soft tick when pointing at big targets.
  const DEFAULT_PREFS = { v: 3, sound: true, soundPack: 'main', hoverSounds: false, volume: 0.6, animations: true, clickFx: false, trail: false, background: 'end', bootSplash: true, socialPane: true, lowPower: false };
  let prefs = { ...DEFAULT_PREFS };
  try {
    const saved = JSON.parse(localStorage.getItem(PREF_KEY) || '{}');
    // 0.9.3 replaced the synthesized sounds with recorded ones and restyled the launcher:
    // start everyone on the new sound set, the End background and the calmer click effects once.
    if (saved.v !== 3) Object.assign(saved, { v: 3, trail: false, soundPack: 'main', hoverSounds: false, clickFx: false, background: 'end' });
    prefs = { ...DEFAULT_PREFS, ...saved };
  } catch {
    // keep defaults
  }
  // Live: turning "Show animations" off in Windows while the launcher is open stills it straight away.
  const osReduced = window.matchMedia('(prefers-reduced-motion: reduce)');
  const listeners = new Set();

  // Asleep: a game is running and the launcher isn't the window in front, so it leaves the graphics card to the
  // game. The canvas loops stop through motionOn(); endless CSS animations are paused, not removed, so nothing
  // replays its entrance on waking. Short ones (a toast sliding in) still finish.
  const SLEEP_SWEEP_MS = 2000;
  let asleep = false;
  let sweepTimer = 0;
  let paused = [];
  const sleepers = new Set();

  function motionAllowed() {
    return prefs.animations && !osReduced.matches;
  }

  function motionOn() {
    return motionAllowed() && !asleep;
  }

  /** Pauses what still moves. Repeated while asleep: a page drawn meanwhile brings new animations. */
  function sweep() {
    for (const a of document.getAnimations()) {
      if (a.playState !== 'running' || a.effect?.getComputedTiming().iterations !== Infinity) continue;
      a.pause();
      paused.push(a);
    }
    paused = paused.filter((a) => a.playState === 'paused');
    sleepers.forEach((fn) => fn(true));
  }

  function setAsleep(value) {
    if (asleep === Boolean(value)) return;
    asleep = Boolean(value);
    clearInterval(sweepTimer);
    if (asleep) {
      sweep();
      sweepTimer = setInterval(sweep, SLEEP_SWEEP_MS);
      return;
    }
    for (const a of paused.splice(0)) if (a.playState === 'paused') a.play();
    sleepers.forEach((fn) => fn(false));
    window.StellarBg?.redraw();
  }

  function applyPrefs() {
    document.documentElement.classList.toggle('no-motion', !motionAllowed());
    document.documentElement.classList.toggle('low-power', Boolean(prefs.lowPower));
    document.documentElement.dataset.bg = prefs.background;
    listeners.forEach((fn) => fn(prefs));
  }

  function setPref(key, value) {
    prefs[key] = value;
    localStorage.setItem(PREF_KEY, JSON.stringify(prefs));
    applyPrefs();
    if (key === 'soundPack') preloadSounds();
  }

  // ---------- Sounds: recorded CC0 UI sounds (sounds/*.ogg, credits in sounds/LICENSES.md) ----------
  // Every file is decoded once into an AudioBuffer when the launcher opens, so a sound starts the
  // moment it is asked for. Levels are baked into the files (the click peaks at -6 dBFS and the rest
  // sit relative to it), so one master gain sets the loudness of the whole set.

  const SOUND_FILES = ['click', 'hover', 'back', 'menu_open', 'menu_close', 'toggle_on', 'toggle_off', 'slider_tick', 'tab', 'type', 'notify', 'success', 'error', 'transition', 'launch'];
  // The older names the UI still calls, mapped onto the recorded events.
  const SOUND_ALIAS = {
    nav: 'tab', on: 'toggle_on', off: 'toggle_off', open: 'menu_open', close: 'menu_close',
    dialog: 'menu_open', dismiss: 'menu_close', ready: 'success', installed: 'success',
    startup: 'transition', whoosh: 'transition', jump: 'transition', charge: 'hover',
    stage: 'tab', voxel: 'slider_tick', tick: 'slider_tick', message: 'notify', request: 'friend',
    send: 'tab', copy: 'click',
  };
  // friend has no file of its own in the main set: it is the brighter notify (the toy-bell arpeggio).
  const SOUND_SRC = (name, alt) => (name === 'friend' ? 'sounds/alt/notify_alt.ogg' : alt ? `sounds/alt/${name}_alt.ogg` : `sounds/${name}.ogg`);
  // The shortest gap between two plays of one sound; quick repeats (hovering down a list, a slider) thin out.
  const SOUND_GAP = { hover: 70, click: 35, tab: 40, type: 25, slider_tick: 30, toggle_on: 40, toggle_off: 40 };
  const SOUND_PITCH = { click: 0.03, tab: 0.03, type: 0.08, slider_tick: 0.08, hover: 0.04 }; // +/- random rate
  const MASTER = 0.8; // volume 0.6 (the default) lands near Minecraft's own click

  let ctx = null;
  let master = null;
  const buffers = new Map(); // "name|alt" -> AudioBuffer
  const lastPlayed = {};
  let loading = null;
  let stageNote = 0; // the launch screen's step; each step plays its tick a little higher

  function audio() {
    if (!ctx) {
      const A = window.AudioContext || window.webkitAudioContext;
      if (!A) return null;
      ctx = new A({ latencyHint: 'interactive' });
      master = ctx.createGain();
      master.connect(ctx.destination);
    }
    if (ctx.state === 'suspended') ctx.resume().catch(() => {});
    master.gain.value = prefs.volume * MASTER;
    return ctx;
  }

  function fetchBytes(url) {
    // fetch() of file:// is not allowed everywhere; XHR works for a page loaded from disk.
    return fetch(url)
      .then((r) => (r.ok || r.status === 0 ? r.arrayBuffer() : Promise.reject(new Error(String(r.status)))))
      .catch(
        () =>
          new Promise((resolve, reject) => {
            const x = new XMLHttpRequest();
            x.open('GET', url);
            x.responseType = 'arraybuffer';
            x.onload = () => (x.response && x.response.byteLength ? resolve(x.response) : reject(new Error(`empty ${url}`)));
            x.onerror = () => reject(new Error(`cannot load ${url}`));
            x.send();
          })
      );
  }

  function loadSet(alt) {
    const c = audio();
    if (!c) return Promise.resolve();
    const names = [...SOUND_FILES, 'friend'];
    return Promise.all(
      names.map((name) => {
        const key = `${name}|${alt ? 1 : 0}`;
        if (buffers.has(key)) return null;
        return fetchBytes(SOUND_SRC(name, alt))
          .then((bytes) => c.decodeAudioData(bytes))
          .then((buf) => buffers.set(key, buf))
          .catch((err) => console.warn(`[sounds] ${name}${alt ? ' (alt)' : ''}: ${err.message}`));
      })
    );
  }

  function preloadSounds() {
    loading = loadSet(prefs.soundPack === 'alt');
    return loading;
  }

  function resolveSound(name) {
    const base = SOUND_ALIAS[name] || name;
    return SOUND_FILES.includes(base) || base === 'friend' ? base : 'click';
  }

  function play(name, force = false) {
    if (!prefs.sound && !force) return;
    if ((name === 'hover' || name === 'charge' || name === 'type') && !prefs.hoverSounds && !force) return;
    const sound = resolveSound(name);
    const now = performance.now();
    if (!force && now - (lastPlayed[sound] || 0) < (SOUND_GAP[sound] || 60)) return;
    lastPlayed[sound] = now;
    const alt = prefs.soundPack === 'alt';
    let rateBoost = 1;
    if (name === 'stage') rateBoost = 1 + Math.min(stageNote, 4) * 0.05;
    if (name === 'tick' || name === 'voxel') rateBoost = 0.9 + Math.min(1, Math.max(0, Number(window.StellarFx?.tickLevel ?? 0.5))) * 0.25;
    const go = () => {
      const buf = buffers.get(`${sound}|${alt ? 1 : 0}`) || buffers.get(`${sound}|0`);
      if (!buf) return;
      try {
        const c = audio();
        const src = c.createBufferSource();
        src.buffer = buf;
        const spread = SOUND_PITCH[sound] || 0;
        src.playbackRate.value = rateBoost * (1 + (Math.random() * 2 - 1) * spread);
        src.connect(master);
        src.start();
      } catch {
        // audio unavailable
      }
    };
    if (buffers.size) go();
    // Asked for before the files finished decoding (the startup sound): play it once they land,
    // unless that takes long enough that it would no longer match what happened.
    else if (loading) loading.then(() => performance.now() - now < 600 && go());
  }

  // ---------- FX canvas: spark bursts, shockwave rings and the cursor trail ----------

  const fx = document.createElement('canvas');
  fx.id = 'fx';
  fx.setAttribute('aria-hidden', 'true');
  const fctx = fx.getContext('2d');
  let parts = [];
  let rings = [];
  let fw = 0;
  let fh = 0;
  let running = false;
  const SPARK_COLORS = ['#ffffff', '#c4b5fd', '#8b5cf6', '#38bdf8', '#22d3ee', '#a5f3fc'];

  function sizeFx() {
    const dpr = window.devicePixelRatio || 1;
    fw = window.innerWidth;
    fh = window.innerHeight;
    fx.width = fw * dpr;
    fx.height = fh * dpr;
    fctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }

  function star(c, x, y, r) {
    // 4-point sparkle
    c.beginPath();
    c.moveTo(x, y - r);
    c.quadraticCurveTo(x, y, x + r, y);
    c.quadraticCurveTo(x, y, x, y + r);
    c.quadraticCurveTo(x, y, x - r, y);
    c.quadraticCurveTo(x, y, x, y - r);
    c.fill();
  }

  function loop() {
    fctx.clearRect(0, 0, fw, fh);
    rings = rings.filter((r) => r.life > 0);
    for (const r of rings) {
      r.life -= r.decay;
      r.radius += (r.max - r.radius) * 0.16;
      fctx.strokeStyle = `rgba(${r.rgb},${Math.max(0, r.life) * 0.8})`;
      fctx.lineWidth = 2 * r.life + 0.5;
      fctx.beginPath();
      fctx.arc(r.x, r.y, r.radius, 0, Math.PI * 2);
      fctx.stroke();
    }
    parts = parts.filter((p) => p.life > 0);
    for (const p of parts) {
      p.life -= p.decay;
      p.vx *= p.drag;
      p.vy = p.vy * p.drag + p.grav;
      p.x += p.vx;
      p.y += p.vy;
      p.rot += p.spin;
      const a = Math.max(0, p.life);
      fctx.globalAlpha = a;
      fctx.fillStyle = p.color;
      if (p.kind === 'star') {
        fctx.shadowColor = p.color;
        fctx.shadowBlur = 8;
        star(fctx, p.x, p.y, p.size * (0.6 + a * 0.6));
        fctx.shadowBlur = 0;
      } else {
        fctx.beginPath();
        fctx.arc(p.x, p.y, p.size * a, 0, Math.PI * 2);
        fctx.fill();
      }
    }
    fctx.globalAlpha = 1;
    if (parts.length || rings.length) requestAnimationFrame(loop);
    else running = false;
  }

  function kick() {
    if (!running) {
      running = true;
      requestAnimationFrame(loop);
    }
  }

  function burst(x, y, opts = {}) {
    if (!prefs.clickFx || !motionOn()) return;
    const count = opts.count || 14;
    const power = opts.power || 1;
    for (let i = 0; i < count; i++) {
      const ang = (Math.PI * 2 * i) / count + Math.random() * 0.5;
      const sp = (1.6 + Math.random() * 3.2) * power;
      parts.push({
        x,
        y,
        vx: Math.cos(ang) * sp,
        vy: Math.sin(ang) * sp - 0.6,
        drag: 0.92,
        grav: 0.06,
        life: 1,
        decay: 0.022 + Math.random() * 0.02,
        size: 2 + Math.random() * 3 * power,
        color: SPARK_COLORS[(Math.random() * SPARK_COLORS.length) | 0],
        kind: Math.random() < 0.55 ? 'star' : 'dot',
        rot: 0,
        spin: 0,
      });
    }
    rings.push({ x, y, radius: 4, max: 34 * power, life: 1, decay: 0.05, rgb: opts.rgb || '167,139,250' });
    if (power > 1.4) rings.push({ x, y, radius: 2, max: 70 * power, life: 1, decay: 0.03, rgb: '34,211,238' });
    kick();
  }

  let lastTrail = 0;
  function trail(x, y) {
    if (!prefs.trail || !motionOn()) return;
    const now = performance.now();
    if (now - lastTrail < 28) return;
    lastTrail = now;
    parts.push({
      x: x + (Math.random() - 0.5) * 6,
      y: y + (Math.random() - 0.5) * 6,
      vx: (Math.random() - 0.5) * 0.4,
      vy: 0.2 + Math.random() * 0.3,
      drag: 0.98,
      grav: 0.004,
      life: 0.8,
      decay: 0.025,
      size: 1.2 + Math.random() * 1.8,
      color: SPARK_COLORS[(Math.random() * SPARK_COLORS.length) | 0],
      kind: Math.random() < 0.4 ? 'star' : 'dot',
      rot: 0,
      spin: 0,
    });
    kick();
  }

  // ---------- Ripple inside the pressed element ----------

  const RIPPLE_SEL = '.btn, .btn-play, .play-fab, .seg button, .bg-pick, .hdr-btn, .update-pill.ready, .version-pick';

  function ripple(el, x, y) {
    if (!prefs.clickFx || !motionOn()) return;
    const rect = el.getBoundingClientRect();
    const size = Math.max(rect.width, rect.height) * 2.2;
    const r = document.createElement('span');
    r.className = 'ripple';
    r.style.width = r.style.height = `${size}px`;
    r.style.left = `${x - rect.left - size / 2}px`;
    r.style.top = `${y - rect.top - size / 2}px`;
    el.append(r);
    setTimeout(() => r.remove(), 650);
  }

  // ---------- Global wiring: every button gets hover ticks, click sounds and effects ----------

  let hovered = null;
  document.addEventListener('pointerover', (e) => {
    // Only the big targets tick on hover; ticking on every button gets tiring fast.
    const el = e.target.closest?.('.nav-item, .card, .news-card, .btn-play, .bg-pick, .recent-card, .rail-btn');
    if (el && el !== hovered && !el.disabled) play(el.dataset.hoverSound || 'hover');
    hovered = el;
  });

  document.addEventListener('pointerdown', (e) => {
    if (e.button !== 0) return;
    const el = e.target.closest?.(RIPPLE_SEL + ', button, [role="button"], select, input[type="checkbox"], input[type="range"]');
    if (!el || el.disabled) return;
    let sound = el.dataset.sound;
    if (!sound) {
      if (el.matches('.switch')) sound = el.classList.contains('on') ? 'off' : 'on';
      else if (el.matches('input[type="checkbox"]')) sound = el.checked ? 'off' : 'on';
      else if (el.matches('[data-play], [data-practice], [data-action="play-stellar"]')) sound = 'launch';
      else if (el.matches('.back')) sound = 'back';
      else if (el.matches('[role="button"][data-open]')) sound = 'nav';
      else if (el.matches('[data-nav]')) sound = 'nav';
      else if (el.matches('[data-kill], .btn-danger')) sound = 'off';
      else if (el.matches('input[type="range"]')) sound = 'tick';
      else sound = 'click';
    }
    play(sound);
    if (el.matches(RIPPLE_SEL)) ripple(el, e.clientX, e.clientY);
    // Sparks are saved for the moments that matter: launching the game.
    if (el.matches('.btn-play, [data-action="play-stellar"]')) burst(e.clientX, e.clientY, { count: 22, power: 1.5 });
  });

  // Typing in a search box: a soft key tick (off unless "Hover and typing sounds" is on).
  document.addEventListener('keydown', (e) => {
    if (e.ctrlKey || e.altKey || e.metaKey || e.repeat) return;
    if (!(e.key.length === 1 || e.key === 'Backspace')) return;
    if (e.target.matches?.('input[type="text"], input[type="search"]')) play('type');
  });

  document.addEventListener('pointermove', (e) => trail(e.clientX, e.clientY), { passive: true });

  // Magnetic tilt on the big Play button and instance cards.
  document.addEventListener('pointermove', (e) => {
    if (!motionOn()) return;
    const el = e.target.closest?.('.btn-play, .card');
    if (!el) return;
    const r = el.getBoundingClientRect();
    const dx = (e.clientX - r.left) / r.width - 0.5;
    const dy = (e.clientY - r.top) / r.height - 0.5;
    el.style.setProperty('--mx', `${(dx + 0.5) * 100}%`);
    el.style.setProperty('--my', `${(dy + 0.5) * 100}%`);
    el.style.setProperty('--tilt-x', `${(-dy * 6).toFixed(2)}deg`);
    el.style.setProperty('--tilt-y', `${(dx * 8).toFixed(2)}deg`);
  }, { passive: true });
  document.addEventListener('pointerout', (e) => {
    const el = e.target.closest?.('.btn-play, .card');
    if (el && !el.contains(e.relatedTarget)) {
      el.style.setProperty('--tilt-x', '0deg');
      el.style.setProperty('--tilt-y', '0deg');
    }
  });

  // ---------- 3D voxel logo (CSS 3D, like the brand mark) ----------

  const S_SHAPE = ['#####', '##...', '#####', '...##', '#####'];
  const FRONT = ['#26e6f7', '#2cb8f8', '#3b82f6', '#5b5ef4', '#8b3ff0'];
  const TOP = ['#8ff5ff', '#7fd8ff', '#7aa8ff', '#9294ff', '#b585ff'];
  const SIDE = ['#1a5fc4', '#1d4fb8', '#2440a8', '#2f2f98', '#3b1f88'];

  /**
   * Builds the voxel "S". size = one cube's edge in px. fly = cubes fly in one by one.
   * Returns a wrapper element: hover tilts it toward the cursor, click spins it.
   */
  function voxelLogo(size = 34, { fly = false, sparkle = true, interactive = true, ring = true, onVoxel = null } = {}) {
    const wrap = document.createElement('div');
    wrap.className = 'vx-wrap';
    wrap.style.setProperty('--vx', `${size}px`);
    wrap.setAttribute('aria-hidden', 'true');
    const span = size * 5;
    wrap.style.width = `${span * 1.9}px`;
    wrap.style.height = `${span * 1.9}px`;
    wrap.innerHTML = `
      ${ring ? `<div class="vx-ring"></div><div class="vx-ring vx-ring2"><i></i></div><div class="vx-shadow"></div>` : ''}
      <div class="vx-glow"></div>
      <div class="vx-tilt"><div class="vx-spin"></div></div>`;
    const spin = wrap.querySelector('.vx-spin');
    spin.style.width = spin.style.height = `${span}px`;
    let n = 0;
    S_SHAPE.forEach((row, r) =>
      row.split('').forEach((ch, c) => {
        if (ch !== '#') return;
        const v = document.createElement('div');
        v.className = `vx${fly ? ' vx-fly' : ''}`;
        v.style.left = `${c * size}px`;
        v.style.top = `${r * size}px`;
        v.style.animationDelay = `${(n * 0.03).toFixed(2)}s`;
        v.innerHTML = `
          <i style="background:${FRONT[r]}" class="vf f-front"></i>
          <i style="background:${SIDE[r]}" class="vf f-back"></i>
          <i style="background:${SIDE[r]}" class="vf f-right"></i>
          <i style="background:${SIDE[r]}" class="vf f-left"></i>
          <i style="background:${TOP[r]}" class="vf f-top"></i>
          <i style="background:#140c45" class="vf f-bottom"></i>`;
        if (fly && onVoxel) setTimeout(onVoxel, n * 30 + 330);
        spin.append(v);
        n++;
      })
    );
    if (sparkle) {
      const s = document.createElement('div');
      s.className = 'vx-sparkle';
      s.style.left = `${span + size * 0.2}px`;
      s.style.top = `${-size}px`;
      spin.append(s);
    }
    if (interactive) {
      const tilt = wrap.querySelector('.vx-tilt');
      wrap.addEventListener('pointermove', (e) => {
        if (!motionOn()) return;
        const r = wrap.getBoundingClientRect();
        const dx = (e.clientX - r.left) / r.width - 0.5;
        const dy = (e.clientY - r.top) / r.height - 0.5;
        tilt.style.transform = `rotateX(${(-dy * 30).toFixed(1)}deg) rotateY(${(dx * 40).toFixed(1)}deg)`;
      });
      wrap.addEventListener('pointerleave', () => {
        tilt.style.transform = '';
      });
      wrap.addEventListener('click', (e) => {
        play('whoosh');
        play('notify');
        burst(e.clientX, e.clientY, { count: 30, power: 1.8 });
        wrap.classList.remove('vx-barrel');
        void wrap.offsetWidth;
        wrap.classList.add('vx-barrel');
      });
    }
    return wrap;
  }

  // ---------- Boot splash ----------

  // [ms after start, text, how full the meter is]
  const BOOT_STEPS = [[0, 'Starting up', 0.2], [400, 'Checking for updates', 0.5], [800, 'Loading your library', 0.76]];

  function bootSplash(ready) {
    const enterHome = () => enterView(document.getElementById('view'));
    if (!prefs.bootSplash) {
      ready.then(() => {
        play('startup');
        enterHome();
      });
      return;
    }
    const el = document.createElement('div');
    el.id = 'boot';
    el.innerHTML = `
      <div class="boot-stars art-stars"></div>
      <div class="boot-shoot"></div><div class="boot-shoot" style="top:30%;left:70%;animation-delay:1.6s"></div>
      <div class="boot-logo"></div>
      <img src="wordmark.png" alt="Stellar" class="boot-wordmark">
      <div class="boot-status" role="status"><span class="boot-step">Starting up</span></div>
      <div class="boot-meter" aria-hidden="true"><i></i></div>
      <div class="boot-ver">LAUNCHER<span></span></div>`;
    el.querySelector('.boot-logo').append(voxelLogo(26, { fly: motionOn(), interactive: false, ring: true, onVoxel: () => play('voxel') }));
    document.body.append(el);
    window.stellar?.version?.().then((v) => {
      if (v) el.querySelector('.boot-ver span').textContent = ` v${v}`;
    }).catch(() => {});
    const started = performance.now();
    const meter = el.querySelector('.boot-meter i');
    let stepEl = el.querySelector('.boot-step');
    let ended = false;
    let loaded = false;
    const setStep = (text, fill) => {
      meter.style.transform = `scaleX(${fill})`;
      if (stepEl.textContent === text) return;
      const next = document.createElement('span');
      next.className = 'boot-step boot-step-in';
      next.textContent = text;
      stepEl.replaceWith(next);
      stepEl = next;
    };
    // One frame at 0 first so the meter eases in instead of starting part-full.
    requestAnimationFrame(() => requestAnimationFrame(() => !loaded && setStep(BOOT_STEPS[0][1], BOOT_STEPS[0][2])));
    const timers = BOOT_STEPS.slice(1).map(([at, text, fill]) => setTimeout(() => !loaded && setStep(text, fill), at));
    const exit = () => {
      if (ended) return;
      ended = true;
      document.removeEventListener('keydown', onKey);
      play('startup');
      el.classList.add('boot-out');
      // The home page rises in underneath while the splash zooms away.
      enterHome();
      setTimeout(() => el.remove(), 700);
    };
    // Once everything is loaded, any of these keys skips the rest of the intro.
    const onKey = (e) => {
      if (loaded && (e.key === 'Escape' || e.key === 'Enter' || e.key === ' ')) exit();
    };
    document.addEventListener('keydown', onKey);
    ready.then(() => {
      loaded = true;
      timers.forEach(clearTimeout);
      setStep('Ready', 1);
      el.classList.add('boot-ready');
      const elapsed = performance.now() - started;
      const wait = motionOn() ? Math.max(300, 1100 - elapsed) : Math.max(0, 500 - elapsed);
      setTimeout(exit, wait);
    });
  }

  // ---------- Launch / loading screen ----------

  const TIPS = [
    'Press Right Shift in game to open Stellar mods.',
    'Hold C to zoom, then scroll to zoom further.',
    'Hold Left Alt to look around with Freelook.',
    'Drag HUD elements anywhere from Edit HUD.',
    'Your friends see your cosmetics on any server.',
    'Turn on the Hunger overlay to see saturation at a glance.',
    'Death waypoints mark where you died, so you can get your stuff back.',
    'Profiles let you keep separate HUD layouts for each server.',
  ];

  // A launch runs through these steps; the stage names the main process sends map onto them.
  const LAUNCH_STEPS = ['Prepare', 'Java', 'Game files', 'Assets', 'Start'];
  const STEP_SPAN = [[0, 8], [8, 18], [18, 50], [50, 94], [94, 99]];
  const STALL_MS = 15000;
  const CHECK_SVG = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M5 12.5l4.5 4.5L19 7.5"/></svg>';

  function launchStep(stage) {
    const s = String(stage || '');
    if (/starting/i.test(s)) return 4;
    if (/assets/i.test(s)) return 3;
    if (/game files|native|librar/i.test(s)) return 2;
    if (/java|version info/i.test(s)) return 1;
    return 0;
  }

  /** One percentage for the whole launch (stages each restart at 0), from the stage and its own progress. */
  function launchPercent(stage, done, total) {
    const [a, b] = STEP_SPAN[launchStep(stage)];
    const frac = total ? Math.min(1, Math.max(0, done / total)) : 0;
    return Math.round(a + (b - a) * frac);
  }

  const launch = { el: null, id: null, tipTimer: null, clock: null, pct: 0, step: -1, hidden: false, ended: false, started: 0, heard: 0, stageSound: 0, onKey: null };

  function clockText(ms) {
    const s = Math.max(0, Math.floor(ms / 1000));
    return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
  }

  function markSteps(el, step, failed = false) {
    el.querySelectorAll('.launch-steps li').forEach((li, i) => {
      li.classList.toggle('done', i < step);
      li.classList.toggle('active', i === step && !failed);
      li.classList.toggle('failed', i === step && failed);
    });
  }

  function launchShow(id, name) {
    if (launch.el && (launch.id === id || launch.id === 'pending')) {
      launch.id = id;
      return;
    }
    launchHide(true);
    const now = performance.now();
    Object.assign(launch, { id, pct: 0, step: -1, hidden: false, ended: false, started: now, heard: now, stageSound: 0 });
    const el = document.createElement('div');
    el.id = 'launch';
    el.setAttribute('role', 'dialog');
    el.setAttribute('aria-label', `Launching ${name}`);
    el.innerHTML = `
      <canvas class="warp" aria-hidden="true"></canvas>
      <div class="launch-nebula"></div>
      <div class="launch-flash" aria-hidden="true"></div>
      <div class="launch-logo"></div>
      <img src="wordmark.png" alt="" class="launch-wordmark">
      <div class="launch-name">${String(name).replace(/[&<>"']/g, '')}</div>
      <div class="launch-progress">
        <div class="launch-row"><span class="launch-ok-icon">${CHECK_SVG}</span><span class="launch-stage" aria-live="polite">Preparing</span><span class="launch-pct">0%</span></div>
        <div class="launch-bar"><div></div></div>
        <ol class="launch-steps" aria-hidden="true">${LAUNCH_STEPS.map((s, i) => `<li style="--i:${i}"><i></i><span>${s}</span></li>`).join('')}</ol>
        <div class="launch-sub"><span class="launch-count"></span><span class="launch-time">0:00</span></div>
        <div class="launch-stall" hidden>Still working on it. The first launch after an update can take a minute.</div>
      </div>
      <div class="launch-tip"><b>TIP</b><span></span></div>
      <button class="btn launch-hide" data-sound="close" title="Hide (Esc). The game keeps launching.">Hide</button>
      <div class="launch-foot">STELLAR CLIENT</div>`;
    el.querySelector('.launch-logo').append(voxelLogo(38, { fly: motionOn(), interactive: true }));
    markSteps(el, 0);
    const hide = () => {
      if (launch.el !== el || launch.hidden) return;
      launch.hidden = true;
      el.classList.add('launch-out');
      setTimeout(() => {
        if (launch.el === el) {
          el.remove();
          stopWarp();
        }
      }, 400);
    };
    el.querySelector('.launch-hide').addEventListener('click', hide);
    document.removeEventListener('keydown', launch.onKey);
    launch.onKey = (e) => {
      if (e.key === 'Escape') hide();
    };
    document.addEventListener('keydown', launch.onKey);
    document.body.append(el);
    startWarp(el.querySelector('.warp'));
    launch.el = el;
    let tip = (Math.random() * TIPS.length) | 0;
    const tipEl = el.querySelector('.launch-tip span');
    tipEl.textContent = TIPS[tip];
    launch.tipTimer = setInterval(() => {
      tip = (tip + 1) % TIPS.length;
      tipEl.classList.remove('tip-in');
      void tipEl.offsetWidth;
      tipEl.textContent = TIPS[tip];
      tipEl.classList.add('tip-in');
    }, 4500);
    // The elapsed clock, and a calm note if nothing has moved for a while.
    const timeEl = el.querySelector('.launch-time');
    const stallEl = el.querySelector('.launch-stall');
    launch.clock = setInterval(() => {
      if (launch.el !== el || launch.ended) return;
      const t = performance.now();
      timeEl.textContent = clockText(t - launch.started);
      stallEl.hidden = t - launch.heard < STALL_MS;
    }, 1000);
  }

  function launchProgress(id, stage, done, total) {
    if (!launch.el || launch.id !== id || launch.hidden || launch.ended) return;
    const el = launch.el;
    launch.heard = performance.now();
    launch.pct = Math.max(launch.pct, launchPercent(stage, done, total));
    const step = launchStep(stage);
    if (step > launch.step) {
      // Skipped steps (already installed) light up together; one soft tick per real move.
      if (launch.step >= 0 && launch.heard - launch.stageSound > 220) {
        stageNote = step;
        play('stage');
        launch.stageSound = launch.heard;
      }
      launch.step = step;
      markSteps(el, step);
    }
    warp.target = 0.01 + 0.014 * (launch.pct / 100);
    el.querySelector('.launch-stage').textContent = stage;
    el.querySelector('.launch-pct').textContent = `${launch.pct}%`;
    el.querySelector('.launch-bar > div').style.width = `${launch.pct}%`;
    el.querySelector('.launch-count').textContent = total > 1 ? `${done.toLocaleString()} / ${total.toLocaleString()}` : '';
    el.querySelector('.launch-stall').hidden = true;
  }

  function launchDone(id, ok, message) {
    if (!launch.el || launch.id !== id) return;
    const el = launch.el;
    launch.ended = true;
    el.querySelector('.launch-stall').hidden = true;
    if (ok) {
      markSteps(el, LAUNCH_STEPS.length);
      el.querySelector('.launch-stage').textContent = 'Launched! Have fun out there.';
      el.querySelector('.launch-pct').textContent = '100%';
      el.querySelector('.launch-bar > div').style.width = '100%';
      el.querySelector('.launch-count').textContent = '';
      el.classList.add('launch-ok');
      // The stars rush past, then a flash and the ready chime land together.
      warp.target = 0.09;
      if (!launch.hidden) play('jump');
      setTimeout(() => {
        if (launch.el !== el) return;
        el.classList.add('launch-flare');
        if (!launch.hidden) play('ready');
      }, 560);
      setTimeout(() => {
        if (launch.el === el) launchHide();
      }, motionOn() ? 1900 : 1500);
    } else {
      if (!launch.hidden) play('error');
      markSteps(el, Math.max(0, launch.step), true);
      warp.target = 0.004;
      el.classList.add('launch-err');
      el.querySelector('.launch-stage').textContent = message || 'Launch failed';
      setTimeout(() => {
        if (launch.el === el) launchHide();
      }, 2600);
    }
  }

  function launchHide(now = false) {
    clearInterval(launch.tipTimer);
    clearInterval(launch.clock);
    document.removeEventListener('keydown', launch.onKey);
    launch.onKey = null;
    const el = launch.el;
    launch.el = null;
    launch.id = null;
    if (!el) return;
    if (now) {
      el.remove();
      stopWarp();
      return;
    }
    el.classList.add('launch-out');
    setTimeout(() => {
      el.remove();
      if (!launch.el) stopWarp();
    }, 500);
  }

  // Warp speed: stars streaking out from the centre, drawn on the launch screen canvas.
  // Speed follows the launch progress and surges when the game is ready. With animations off
  // it draws one still frame of stars and stops.
  const warp = { raf: 0, target: 0.012 };
  function startWarp(canvas) {
    stopWarp();
    const c = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    let w = 0;
    let h = 0;
    const size = () => {
      w = canvas.clientWidth;
      h = canvas.clientHeight;
      canvas.width = w * dpr;
      canvas.height = h * dpr;
      c.setTransform(dpr, 0, 0, dpr, 0, 0);
      c.lineCap = 'round';
    };
    size();
    const N = 420;
    const stars = Array.from({ length: N }, () => ({ x: (Math.random() - 0.5) * 2, y: (Math.random() - 0.5) * 2, z: 0.05 + Math.random() * 0.95 }));
    let speed = 0.002;
    warp.target = 0.012;
    const draw = (fade) => {
      c.fillStyle = `rgba(4,3,10,${fade})`;
      c.fillRect(0, 0, w, h);
      const cx = w / 2;
      const cy = h * 0.42;
      const k = 0.25 * Math.max(w, h);
      for (const s of stars) {
        const pz = s.z;
        s.z -= speed;
        if (s.z <= 0.02) {
          s.x = (Math.random() - 0.5) * 2;
          s.y = (Math.random() - 0.5) * 2;
          s.z = 1;
          continue;
        }
        const a = Math.min(1, (1 - s.z) * 1.4);
        c.strokeStyle = `rgba(${s.x > 0 ? '165,243,252' : '196,181,253'},${a})`;
        c.lineWidth = (1 - s.z) * 2.4 + 0.3;
        c.beginPath();
        c.moveTo(cx + (s.x / pz) * k, cy + (s.y / pz) * k);
        c.lineTo(cx + (s.x / s.z) * k, cy + (s.y / s.z) * k);
        c.stroke();
      }
    };
    if (!motionOn()) {
      // One still frame: a field of stars, brighter and larger toward the viewer.
      c.fillStyle = '#04030a';
      c.fillRect(0, 0, w, h);
      const k = 0.25 * Math.max(w, h);
      for (const s of stars) {
        const r = (1 - s.z) * 1.3 + 0.35;
        c.fillStyle = `rgba(${s.x > 0 ? '165,243,252' : '196,181,253'},${Math.min(1, (1 - s.z) * 1.4 + 0.15)})`;
        c.beginPath();
        c.arc(w / 2 + (s.x / s.z) * k, h * 0.42 + (s.y / s.z) * k, r, 0, Math.PI * 2);
        c.fill();
      }
      return;
    }
    const frame = () => {
      if (canvas.clientWidth !== w) size();
      speed += (warp.target - speed) * (warp.target > speed ? 0.035 : 0.06);
      draw(0.35);
      warp.raf = requestAnimationFrame(frame);
    };
    warp.raf = requestAnimationFrame(frame);
  }
  function stopWarp() {
    cancelAnimationFrame(warp.raf);
    warp.raf = 0;
  }

  // ---------- Page transitions ----------

  function enterView(el) {
    if (!motionOn() || !el) return;
    el.classList.remove('view-enter');
    void el.offsetWidth;
    el.classList.add('view-enter');
  }

  // ---------- start ----------

  function mount() {
    document.body.append(fx);
    sizeFx();
    window.addEventListener('resize', sizeFx);
    osReduced.addEventListener('change', applyPrefs);
    applyPrefs();
    preloadSounds();
  }
  if (document.body) mount();
  else document.addEventListener('DOMContentLoaded', mount);

  window.StellarFx = {
    prefs: () => ({ ...prefs }),
    setPref,
    onPrefs: (fn) => listeners.add(fn),
    motionOn,
    setAsleep,
    /** fn(asleep): called on waking, and on falling asleep and every sweep after it. */
    onSleep: (fn) => sleepers.add(fn),
    play,
    burst,
    voxelLogo,
    bootSplash,
    launchShow,
    launchProgress,
    launchDone,
    launchHide,
    launchPercent,
    enterView,
    soundStatus: () => ({ loaded: [...buffers.keys()].sort(), context: ctx ? ctx.state : 'none' }),
    // One row per recorded sound: [event, name, the moments that use it].
    SOUND_LIST: [
      ['click', 'Click', 'Buttons and links'],
      ['tab', 'Tab', 'Changing pages and tabs'],
      ['back', 'Back', 'Going back a page'],
      ['menu_open', 'Open', 'A menu or dialog opens'],
      ['menu_close', 'Close', 'A menu or dialog closes'],
      ['toggle_on', 'Toggle on', 'A mod or option turned on'],
      ['toggle_off', 'Toggle off', 'A mod or option turned off'],
      ['slider_tick', 'Slider tick', 'Dragging a slider'],
      ['type', 'Typing', 'Searching'],
      ['hover', 'Hover', 'Pointing at a big button'],
      ['notify', 'Notification', 'Messages and news'],
      ['friend', 'Friend', 'Friends online and requests'],
      ['success', 'Success', 'Game started, something installed'],
      ['error', 'Error', 'Something failed'],
      ['launch', 'Launch', 'Play pressed'],
      ['transition', 'Transition', 'Launcher opens, game ready'],
    ],
  };
})();
