// Stellar FX: synth sounds, click ripples and spark bursts, cursor trail, the 3D voxel logo,
// the boot splash and the launch (loading) screen. Loaded before app.js; exposes window.StellarFx.
(() => {
  // ---------- UI preferences (kept in localStorage, applied live) ----------

  const PREF_KEY = 'stellar.ui';
  const DEFAULT_PREFS = { sound: true, volume: 0.7, animations: true, clickFx: true, trail: true, background: 'nebula', bootSplash: true };
  let prefs = { ...DEFAULT_PREFS };
  try {
    prefs = { ...DEFAULT_PREFS, ...JSON.parse(localStorage.getItem(PREF_KEY) || '{}') };
  } catch {
    // keep defaults
  }
  const osReduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const listeners = new Set();

  function motionOn() {
    return prefs.animations && !osReduced;
  }

  function applyPrefs() {
    document.documentElement.classList.toggle('no-motion', !motionOn());
    document.documentElement.dataset.bg = prefs.background;
    listeners.forEach((fn) => fn(prefs));
  }

  function setPref(key, value) {
    prefs[key] = value;
    localStorage.setItem(PREF_KEY, JSON.stringify(prefs));
    applyPrefs();
  }

  // ---------- Sounds: short synth tones made in code (no audio files) ----------

  let ctx = null;
  let master = null;

  function audio() {
    if (!ctx) {
      const A = window.AudioContext || window.webkitAudioContext;
      if (!A) return null;
      ctx = new A();
      master = ctx.createGain();
      // A gentle compressor keeps stacked sounds from clipping.
      const comp = ctx.createDynamicsCompressor();
      comp.threshold.value = -14;
      comp.ratio.value = 4;
      master.connect(comp);
      comp.connect(ctx.destination);
    }
    if (ctx.state === 'suspended') ctx.resume();
    master.gain.value = prefs.volume;
    return ctx;
  }

  function tone(o) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + (o.at || 0);
    const d = o.dur || 0.1;
    const osc = c.createOscillator();
    const g = c.createGain();
    osc.type = o.type || 'sine';
    osc.frequency.setValueAtTime(o.f0, t);
    if (o.f1) osc.frequency.exponentialRampToValueAtTime(o.f1, t + d);
    if (o.detune) osc.detune.value = o.detune;
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(o.vol || 0.15, t + Math.min(0.015, d / 3));
    g.gain.exponentialRampToValueAtTime(0.0001, t + d);
    let node = osc;
    if (o.lp) {
      const f = c.createBiquadFilter();
      f.type = 'lowpass';
      f.frequency.setValueAtTime(o.lp, t);
      if (o.lp1) f.frequency.exponentialRampToValueAtTime(o.lp1, t + d);
      osc.connect(f);
      node = f;
    }
    if (o.pan) {
      const p = c.createStereoPanner();
      p.pan.value = o.pan;
      node.connect(p);
      node = p;
    }
    node.connect(g);
    g.connect(master);
    osc.start(t);
    osc.stop(t + d + 0.05);
  }

  // Soft filtered noise, used for the launch whoosh.
  function noise(o) {
    const c = audio();
    if (!c) return;
    const t = c.currentTime + (o.at || 0);
    const d = o.dur || 0.5;
    const buf = c.createBuffer(1, Math.ceil(c.sampleRate * d), c.sampleRate);
    const data = buf.getChannelData(0);
    for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1;
    const src = c.createBufferSource();
    src.buffer = buf;
    const f = c.createBiquadFilter();
    f.type = 'bandpass';
    f.Q.value = 1.2;
    f.frequency.setValueAtTime(o.f0 || 300, t);
    f.frequency.exponentialRampToValueAtTime(o.f1 || 3000, t + d);
    const g = c.createGain();
    g.gain.setValueAtTime(0.0001, t);
    g.gain.exponentialRampToValueAtTime(o.vol || 0.08, t + d * 0.6);
    g.gain.exponentialRampToValueAtTime(0.0001, t + d);
    src.connect(f);
    f.connect(g);
    g.connect(master);
    src.start(t);
  }

  const SOUNDS = {
    hover: () => tone({ f0: 2200, dur: 0.035, vol: 0.025 }),
    click: () => {
      tone({ type: 'triangle', f0: 700, f1: 320, dur: 0.07, vol: 0.18 });
      tone({ f0: 2400, dur: 0.03, vol: 0.03 });
    },
    nav: () => {
      tone({ type: 'triangle', f0: 520, f1: 780, dur: 0.08, vol: 0.12 });
      tone({ f0: 1560, dur: 0.12, vol: 0.04, at: 0.04 });
    },
    on: () => {
      tone({ type: 'triangle', f0: 660, dur: 0.07, vol: 0.14 });
      tone({ type: 'triangle', f0: 990, dur: 0.09, vol: 0.14, at: 0.06 });
    },
    off: () => {
      tone({ type: 'triangle', f0: 990, dur: 0.07, vol: 0.12 });
      tone({ type: 'triangle', f0: 560, dur: 0.1, vol: 0.12, at: 0.06 });
    },
    open: () => {
      tone({ f0: 880, f1: 1320, dur: 0.14, vol: 0.08 });
      tone({ f0: 1760, dur: 0.2, vol: 0.04, at: 0.06 });
    },
    close: () => tone({ f0: 1320, f1: 660, dur: 0.12, vol: 0.07 }),
    launch: () => {
      tone({ type: 'sawtooth', f0: 110, f1: 880, dur: 0.9, vol: 0.09, lp: 400, lp1: 4000 });
      tone({ f0: 1200, f1: 2600, dur: 0.9, vol: 0.05, at: 0.1 });
      tone({ f0: 1568, dur: 0.5, vol: 0.08, at: 0.85 });
      noise({ f0: 200, f1: 5000, dur: 1.1, vol: 0.06 });
    },
    ready: () => [784, 988, 1175, 1568].forEach((f, i) => tone({ f0: f, dur: 0.35, vol: 0.08, at: i * 0.07 })),
    notify: () => {
      tone({ f0: 1318, dur: 0.6, vol: 0.1 });
      tone({ f0: 1976, dur: 0.7, vol: 0.06, at: 0.08 });
    },
    friend: () => [880, 1108, 1318].forEach((f, i) => tone({ f0: f, dur: 0.25, vol: 0.1, at: i * 0.08 })),
    startup: () => {
      [523, 659, 784, 1046, 1318].forEach((f, i) =>
        tone({ type: i < 4 ? 'triangle' : 'sine', f0: f, dur: 1.2 - i * 0.12, vol: 0.09, at: i * 0.11, pan: (i - 2) * 0.25 })
      );
      tone({ f0: 2093, f1: 4186, dur: 1.2, vol: 0.03, at: 0.5 });
    },
    voxel: () => tone({ type: 'triangle', f0: 900 + Math.random() * 500, dur: 0.05, vol: 0.035 }),
    whoosh: () => noise({ f0: 2000, f1: 300, dur: 0.45, vol: 0.05 }),
    error: () => {
      tone({ type: 'square', f0: 220, dur: 0.12, vol: 0.06, lp: 900 });
      tone({ type: 'square', f0: 165, dur: 0.18, vol: 0.06, lp: 900, at: 0.12 });
    },
  };

  function play(name, force = false) {
    if (!prefs.sound && !force) return;
    try {
      (SOUNDS[name] || SOUNDS.click)();
    } catch {
      // audio unavailable
    }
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

  const RIPPLE_SEL = '.btn, .nav-item, .play-fab, .account-btn, .seg button, .card, .switch, .bg-pick, .frow.friend, .hdr-btn, .update-pill.ready';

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
    const el = e.target.closest?.(RIPPLE_SEL);
    if (el && el !== hovered && !el.disabled) play('hover');
    hovered = el;
  });

  document.addEventListener('pointerdown', (e) => {
    if (e.button !== 0) return;
    const el = e.target.closest?.(RIPPLE_SEL + ', button, select, input[type="checkbox"], input[type="range"]');
    if (!el || el.disabled) return;
    let sound = el.dataset.sound;
    if (!sound) {
      if (el.matches('.switch')) sound = el.classList.contains('on') ? 'off' : 'on';
      else if (el.matches('input[type="checkbox"]')) sound = el.checked ? 'off' : 'on';
      else if (el.matches('[data-play], [data-practice], [data-action="play-stellar"]')) sound = 'launch';
      else if (el.matches('[data-nav]')) sound = 'nav';
      else if (el.matches('[data-kill], .btn-danger')) sound = 'off';
      else if (el.matches('input[type="range"]')) sound = 'hover';
      else sound = 'click';
    }
    play(sound);
    if (el.matches(RIPPLE_SEL)) ripple(el, e.clientX, e.clientY);
    const big = el.matches('[data-play], [data-practice], [data-action="play-stellar"]');
    burst(e.clientX, e.clientY, big ? { count: 26, power: 1.7 } : el.matches('.btn-primary, .switch') ? { count: 16 } : { count: 9, power: 0.75 });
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
        v.style.animationDelay = `${(n * 0.07).toFixed(2)}s`;
        v.innerHTML = `
          <i style="background:${FRONT[r]}" class="vf f-front"></i>
          <i style="background:${SIDE[r]}" class="vf f-back"></i>
          <i style="background:${SIDE[r]}" class="vf f-right"></i>
          <i style="background:${SIDE[r]}" class="vf f-left"></i>
          <i style="background:${TOP[r]}" class="vf f-top"></i>
          <i style="background:#140c45" class="vf f-bottom"></i>`;
        if (fly && onVoxel) setTimeout(onVoxel, n * 70 + 500);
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

  function bootSplash(ready) {
    if (!prefs.bootSplash) {
      ready.then(() => play('startup'));
      return;
    }
    const el = document.createElement('div');
    el.id = 'boot';
    el.innerHTML = `
      <div class="boot-stars art-stars"></div>
      <div class="boot-shoot"></div><div class="boot-shoot" style="top:30%;left:70%;animation-delay:1.6s"></div>
      <div class="boot-logo"></div>
      <img src="wordmark.png" alt="Stellar" class="boot-wordmark">
      <div class="boot-status">Starting up<span class="dots"><i></i><i></i><i></i></span></div>
      <div class="boot-ver">LAUNCHER</div>`;
    el.querySelector('.boot-logo').append(voxelLogo(26, { fly: motionOn(), interactive: false, ring: true, onVoxel: () => play('voxel') }));
    document.body.append(el);
    const started = performance.now();
    const status = el.querySelector('.boot-status');
    setTimeout(() => {
      status.firstChild.textContent = 'Checking for updates';
    }, 700);
    ready.then(() => {
      status.firstChild.textContent = 'Ready';
      const wait = Math.max(0, (motionOn() ? 2100 : 500) - (performance.now() - started));
      setTimeout(() => {
        play('startup');
        el.classList.add('boot-out');
        setTimeout(() => el.remove(), 700);
      }, wait);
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

  const launch = { el: null, id: null, tipTimer: null, pct: 0, hidden: false };

  function launchShow(id, name) {
    if (launch.el && (launch.id === id || launch.id === 'pending')) {
      launch.id = id;
      return;
    }
    launchHide(true);
    launch.id = id;
    launch.pct = 0;
    launch.hidden = false;
    const el = document.createElement('div');
    el.id = 'launch';
    el.setAttribute('role', 'dialog');
    el.setAttribute('aria-label', `Launching ${name}`);
    el.innerHTML = `
      <canvas class="warp" aria-hidden="true"></canvas>
      <div class="launch-nebula"></div>
      <div class="launch-logo"></div>
      <img src="wordmark.png" alt="" class="launch-wordmark">
      <div class="launch-name">${String(name).replace(/[&<>"']/g, '')}</div>
      <div class="launch-progress">
        <div class="launch-row"><span class="launch-stage">Preparing</span><span class="launch-pct">0%</span></div>
        <div class="launch-bar"><div></div></div>
        <div class="launch-sub"></div>
      </div>
      <div class="launch-tip"><b>TIP</b><span></span></div>
      <button class="btn launch-hide" data-sound="close">Hide</button>
      <div class="launch-foot">STELLAR CLIENT</div>`;
    el.querySelector('.launch-logo').append(voxelLogo(44, { fly: motionOn(), interactive: true }));
    el.querySelector('.launch-hide').addEventListener('click', () => {
      launch.hidden = true;
      el.classList.add('launch-out');
      setTimeout(() => {
        if (launch.el === el) {
          el.remove();
          stopWarp();
        }
      }, 400);
    });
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
  }

  function launchProgress(id, stage, done, total) {
    if (!launch.el || launch.id !== id || launch.hidden) return;
    const raw = total ? Math.round((done / total) * 100) : 0;
    // Stages restart at 0; keep the big bar moving forward a little across stages.
    launch.pct = Math.max(raw, Math.min(95, launch.pct + (raw < launch.pct ? 1 : 0)));
    launch.el.querySelector('.launch-stage').textContent = stage;
    launch.el.querySelector('.launch-pct').textContent = `${raw}%`;
    launch.el.querySelector('.launch-bar > div').style.width = `${raw}%`;
    launch.el.querySelector('.launch-sub').textContent = total > 1 ? `${done} / ${total}` : '';
  }

  function launchDone(id, ok, message) {
    if (!launch.el || launch.id !== id) return;
    const el = launch.el;
    if (ok) {
      el.querySelector('.launch-stage').textContent = 'Launched! Have fun out there.';
      el.querySelector('.launch-pct').textContent = '100%';
      el.querySelector('.launch-bar > div').style.width = '100%';
      el.classList.add('launch-ok');
      if (!launch.hidden) play('ready');
      setTimeout(() => launchHide(), 1300);
    } else {
      if (!launch.hidden) play('error');
      el.classList.add('launch-err');
      el.querySelector('.launch-stage').textContent = message || 'Launch failed';
      setTimeout(() => launchHide(), 1600);
    }
  }

  function launchHide(now = false) {
    clearInterval(launch.tipTimer);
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
  let warpRaf = 0;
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
    };
    size();
    const N = 420;
    const stars = Array.from({ length: N }, () => ({ x: (Math.random() - 0.5) * 2, y: (Math.random() - 0.5) * 2, z: Math.random() }));
    let speed = 0.002;
    const frame = () => {
      if (canvas.clientWidth !== w) size();
      speed = Math.min(motionOn() ? 0.022 : 0, speed * 1.035 + 0.0002);
      c.fillStyle = 'rgba(4,3,10,0.35)';
      c.fillRect(0, 0, w, h);
      const cx = w / 2;
      const cy = h * 0.42;
      for (const s of stars) {
        const pz = s.z;
        s.z -= speed;
        if (s.z <= 0.02) {
          s.x = (Math.random() - 0.5) * 2;
          s.y = (Math.random() - 0.5) * 2;
          s.z = 1;
          continue;
        }
        const k = 0.5 * Math.max(w, h);
        const x1 = cx + (s.x / pz) * k * 0.5;
        const y1 = cy + (s.y / pz) * k * 0.5;
        const x2 = cx + (s.x / s.z) * k * 0.5;
        const y2 = cy + (s.y / s.z) * k * 0.5;
        const a = Math.min(1, (1 - s.z) * 1.4);
        const hue = s.x > 0 ? '165,243,252' : '196,181,253';
        c.strokeStyle = `rgba(${hue},${a})`;
        c.lineWidth = (1 - s.z) * 2.4 + 0.3;
        c.beginPath();
        c.moveTo(x1, y1);
        c.lineTo(x2, y2);
        c.stroke();
      }
      warpRaf = requestAnimationFrame(frame);
    };
    warpRaf = requestAnimationFrame(frame);
  }
  function stopWarp() {
    cancelAnimationFrame(warpRaf);
    warpRaf = 0;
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
    applyPrefs();
  }
  if (document.body) mount();
  else document.addEventListener('DOMContentLoaded', mount);

  window.StellarFx = {
    prefs: () => ({ ...prefs }),
    setPref,
    onPrefs: (fn) => listeners.add(fn),
    motionOn,
    play,
    burst,
    voxelLogo,
    bootSplash,
    launchShow,
    launchProgress,
    launchDone,
    launchHide,
    enterView,
    SOUND_LIST: [
      ['startup', 'Startup chime', 'Launcher opens'],
      ['launch', 'Launch whoosh', 'Play pressed'],
      ['ready', 'Ready', 'Game started'],
      ['click', 'Click', 'Any button'],
      ['nav', 'Navigate', 'Changing pages'],
      ['on', 'Toggle on', 'Mod or option enabled'],
      ['off', 'Toggle off', 'Mod or option disabled'],
      ['notify', 'Notification', 'News or update ready'],
      ['friend', 'Friend online', 'A friend comes online'],
      ['error', 'Error', 'Something failed'],
    ],
  };
})();
