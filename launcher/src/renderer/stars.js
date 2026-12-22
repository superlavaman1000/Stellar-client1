// Animated launcher backgrounds, drawn on one canvas behind everything.
// Modes (Settings › Appearance): end (default: the owner's End art, drawn by CSS, so the canvas stays clear),
// nebula, horizon, eclipse, aurora, warp.
// Every mode sits on a 3-layer parallax starfield that leans toward the mouse a little.
(() => {
  const canvas = document.getElementById('stars');
  const ctx = canvas.getContext('2d');
  const fx = () => window.StellarFx;
  // Settings > Appearance > Background: "still" draws the scene once; a plain colour or your own picture needs no canvas.
  const bgMode = () => document.documentElement.dataset.bgMode || 'scene';
  const motion = () => (fx() ? fx().motionOn() && !fx().prefs().lowPower : true) && bgMode() !== 'still';
  // The scenes drift slowly and are soft: 30 frames a second at a little under full sharpness looks the same and
  // costs a fraction of drawing them as fast as the monitor goes.
  const FRAME_MS = 1000 / 30;
  const MAX_DPR = 1.25;
  const MODES = ['end', 'nebula', 'horizon', 'eclipse', 'aurora', 'warp'];
  let mode = 'nebula';
  let stars = [];
  let shooting = [];
  let streaks = [];
  let w = 0;
  let h = 0;
  let mx = 0;
  let my = 0;
  let px = 0;
  let py = 0;
  let raf = 0;
  let nextShot = 4000;

  // ---------- value noise, for the nebula clouds ----------

  function makeNoise(seed) {
    const perm = new Uint8Array(512);
    const p = Array.from({ length: 256 }, (_, i) => i);
    let s = seed;
    const rnd = () => ((s = (s * 16807) % 2147483647) / 2147483647);
    for (let i = 255; i > 0; i--) {
      const j = Math.floor(rnd() * (i + 1));
      [p[i], p[j]] = [p[j], p[i]];
    }
    for (let i = 0; i < 512; i++) perm[i] = p[i & 255];
    const val = (x, y) => perm[(perm[x & 255] + y) & 511] / 255;
    const fade = (t) => t * t * (3 - 2 * t);
    const noise = (x, y) => {
      const xi = Math.floor(x);
      const yi = Math.floor(y);
      const xf = fade(x - xi);
      const yf = fade(y - yi);
      const a = val(xi, yi);
      const b = val(xi + 1, yi);
      const c = val(xi, yi + 1);
      const d = val(xi + 1, yi + 1);
      return a + (b - a) * xf + (c - a) * yf + (a - b - c + d) * xf * yf;
    };
    return (x, y, oct = 5) => {
      let sum = 0;
      let amp = 0.5;
      let f = 1;
      let norm = 0;
      for (let o = 0; o < oct; o++) {
        sum += noise(x * f, y * f) * amp;
        norm += amp;
        amp *= 0.5;
        f *= 2.03;
      }
      return sum / norm;
    };
  }

  const smooth = (a, b, x) => {
    const t = Math.min(1, Math.max(0, (x - a) / (b - a)));
    return t * t * (3 - 2 * t);
  };

  /** Paints a nebula cloud texture once (small, then scaled up smoothly when drawn). */
  function nebulaTexture(seed, cols, scale) {
    const W = 480;
    const H = 300;
    const c = document.createElement('canvas');
    c.width = W;
    c.height = H;
    const g = c.getContext('2d');
    const img = g.createImageData(W, H);
    const n1 = makeNoise(seed);
    const n2 = makeNoise(seed + 7);
    const n3 = makeNoise(seed + 19);
    for (let y = 0; y < H; y++) {
      for (let x = 0; x < W; x++) {
        const u = (x / W) * scale;
        const v = (y / H) * scale * (H / W);
        // Domain warp: clouds curl instead of looking like plain blotches.
        const wx = n2(u * 0.8, v * 0.8, 3) * 1.6;
        const wy = n3(u * 0.8 + 3, v * 0.8, 3) * 1.6;
        const d = n1(u + wx, v + wy);
        const dens = smooth(0.42, 0.78, d);
        const hue = smooth(0.3, 0.7, n2(u * 0.6 + 9, v * 0.6, 2));
        const core = smooth(0.66, 0.86, d);
        const dust = 1 - 0.75 * smooth(0.55, 0.72, n3(u * 2.2, v * 2.2, 4));
        const a = cols[0];
        const b = cols[1];
        const i = (y * W + x) * 4;
        img.data[i] = a[0] + (b[0] - a[0]) * hue + (255 - a[0]) * core * 0.45;
        img.data[i + 1] = a[1] + (b[1] - a[1]) * hue + (255 - a[1]) * core * 0.35;
        img.data[i + 2] = a[2] + (b[2] - a[2]) * hue + (255 - a[2]) * core * 0.3;
        img.data[i + 3] = 255 * dens * dust * 0.85;
      }
    }
    g.putImageData(img, 0, 0);
    // One soft blur pass hides the noise grid when the texture is scaled up.
    const out = document.createElement('canvas');
    out.width = W;
    out.height = H;
    const o = out.getContext('2d');
    o.filter = 'blur(1.5px)';
    o.drawImage(c, 0, 0);
    return out;
  }

  let clouds = null;
  function ensureClouds() {
    if (clouds) return;
    clouds = [
      nebulaTexture(1337, [[124, 58, 237], [34, 211, 238]], 3.2),
      nebulaTexture(4242, [[59, 130, 246], [192, 132, 252]], 5.5),
    ];
  }

  // ---------- setup ----------

  function resize() {
    const dpr = Math.min(MAX_DPR, window.devicePixelRatio || 1);
    w = window.innerWidth;
    h = window.innerHeight;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    canvas.style.width = `${w}px`;
    canvas.style.height = `${h}px`;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    const count = Math.round((w * h) / 3200);
    stars = Array.from({ length: count }, () => {
      const layer = Math.random() < 0.62 ? 0 : Math.random() < 0.75 ? 1 : 2;
      return {
        x: Math.random() * w,
        y: Math.random() * h,
        layer,
        r: [0.45, 0.8, 1.25][layer] * (0.7 + Math.random() * 0.5),
        base: Math.random() * 0.45 + 0.25,
        speed: Math.random() * 0.0016 + 0.0004,
        phase: Math.random() * Math.PI * 2,
        tint: Math.random() < 0.2 ? (Math.random() < 0.5 ? '210,200,255' : '186,230,253') : '255,255,255',
      };
    });
    streaks = Array.from({ length: 220 }, () => ({ a: Math.random() * Math.PI * 2, d: Math.random(), v: 0.003 + Math.random() * 0.008 }));
  }

  function glow(x, y, r, rgb, a) {
    const g = ctx.createRadialGradient(x, y, 0, x, y, r);
    g.addColorStop(0, `rgba(${rgb},${a})`);
    g.addColorStop(0.5, `rgba(${rgb},${a * 0.35})`);
    g.addColorStop(1, `rgba(${rgb},0)`);
    ctx.fillStyle = g;
    ctx.fillRect(x - r, y - r, r * 2, r * 2);
  }

  // ---------- modes ----------

  function drawNebula(t) {
    ensureClouds();
    const drift = t / 1000;
    ctx.save();
    ctx.imageSmoothingQuality = 'high';
    ctx.globalCompositeOperation = 'lighter';
    // Far layer: big, slow, faint.
    const cover = (k) => {
      const W = Math.max(w, h * 1.6) * k;
      return [W, W * (300 / 480)];
    };
    const [W1, H1] = cover(1.3);
    ctx.globalAlpha = 0.5;
    ctx.drawImage(clouds[1], (w - W1) / 2 + Math.sin(drift / 40) * 30 - px * 10, (h - H1) / 2 + Math.cos(drift / 50) * 20 - py * 10, W1, H1);
    // Near layer: the main cloud.
    const [W2, H2] = cover(1.15);
    ctx.globalAlpha = 0.65;
    ctx.drawImage(clouds[0], (w - W2) / 2 + w * 0.06 + Math.sin(drift / 30) * 40 - px * 22, (h - H2) / 2 + Math.cos(drift / 36) * 24 - py * 22, W2, H2);
    ctx.restore();
    // Fade the left side a little so text over it stays readable.
    const fade = ctx.createLinearGradient(0, 0, w * 0.6, 0);
    fade.addColorStop(0, 'rgba(6,6,11,0.55)');
    fade.addColorStop(1, 'rgba(6,6,11,0)');
    ctx.fillStyle = fade;
    ctx.fillRect(0, 0, w, h);
  }

  let planet = null;
  function planetCache(R) {
    if (planet && planet.R === R) return planet.c;
    const S = Math.ceil(R * 2 + 200);
    // Only the top of the planet is ever on screen; keep the cache short.
    const c = document.createElement('canvas');
    c.width = S;
    c.height = Math.min(S, Math.ceil(R * 0.6 + 200));
    const g = c.getContext('2d');
    const cx = R + 100;
    const cy = R + 100;
    for (const [extra, rgb, a] of [[60, '139,92,246', 0.09], [28, '56,189,248', 0.16], [10, '165,243,252', 0.35]]) {
      g.beginPath();
      g.arc(cx, cy, R + extra, 0, Math.PI * 2);
      g.fillStyle = `rgba(${rgb},${a})`;
      g.filter = `blur(${extra * 0.6}px)`;
      g.fill();
    }
    g.filter = 'none';
    const body = g.createRadialGradient(cx, cy - R * 0.94, R * 0.05, cx, cy, R);
    body.addColorStop(0, '#1b1640');
    body.addColorStop(0.35, '#0c0a1e');
    body.addColorStop(1, '#06050d');
    g.beginPath();
    g.arc(cx, cy, R, 0, Math.PI * 2);
    g.fillStyle = body;
    g.fill();
    planet = { R, c };
    return c;
  }

  function drawHorizon(t) {
    // A huge planet rising at the bottom, lit from behind.
    const R = Math.max(w, h) * 1.05;
    const cx = w * 0.62 - px * 18;
    const cy = h + R * 0.72 - py * 10;
    glow(cx, cy - R, w * 0.55, '139,92,246', 0.28);
    glow(cx + w * 0.18, cy - R + 10, w * 0.3, '34,211,238', 0.22);
    // Atmosphere and body are drawn once per size into a cached canvas (blur is expensive).
    ctx.drawImage(planetCache(R), cx - R - 100, cy - R - 100);
    // Slow cloud bands across the face.
    ctx.save();
    ctx.beginPath();
    ctx.arc(cx, cy, R, 0, Math.PI * 2);
    ctx.clip();
    for (let i = 0; i < 5; i++) {
      const y = cy - R + 18 + i * 22;
      const off = ((t / (60000 + i * 9000)) % 1) * w * 2;
      ctx.fillStyle = `rgba(167,139,250,${0.035 - i * 0.005})`;
      for (let k = -1; k < 3; k++) ctx.fillRect(k * w - off + i * 120, y, w * 0.7, 6 + i * 2);
    }
    ctx.restore();
    // Bright rim with a moving glint.
    ctx.lineWidth = 1.6;
    const rim = ctx.createLinearGradient(cx - R * 0.6, 0, cx + R * 0.6, 0);
    const g = 0.5 + Math.sin(t / 9000) * 0.18;
    rim.addColorStop(0, 'rgba(139,92,246,0)');
    rim.addColorStop(Math.max(0, g - 0.25), 'rgba(139,92,246,0.55)');
    rim.addColorStop(g, 'rgba(236,254,255,1)');
    rim.addColorStop(Math.min(1, g + 0.25), 'rgba(34,211,238,0.6)');
    rim.addColorStop(1, 'rgba(34,211,238,0)');
    ctx.strokeStyle = rim;
    ctx.shadowColor = '#67e8f9';
    ctx.shadowBlur = 18;
    ctx.beginPath();
    ctx.arc(cx, cy, R, Math.PI * 1.15, Math.PI * 1.85);
    ctx.stroke();
    ctx.shadowBlur = 0;
    const gx = cx - R * 0.6 + g * R * 1.2;
    const gy = cy - Math.sqrt(Math.max(0, R * R - (gx - cx) ** 2));
    glow(gx, gy, 140, '236,254,255', 0.35);
    glow(gx, gy, 40, '255,255,255', 0.6);
  }

  let rayCanvas = null;
  function rayCache(R) {
    if (rayCanvas && rayCanvas.R === R) return rayCanvas.c;
    const S = Math.ceil(R * 7.2);
    const c = document.createElement('canvas');
    c.width = c.height = S;
    const g = c.getContext('2d');
    const cx = S / 2;
    const fill = g.createRadialGradient(cx, cx, R, cx, cx, R * 3.4);
    fill.addColorStop(0, 'rgba(196,181,253,0.3)');
    fill.addColorStop(0.35, 'rgba(139,92,246,0.1)');
    fill.addColorStop(1, 'rgba(139,92,246,0)');
    g.fillStyle = fill;
    g.filter = 'blur(10px)';
    for (let i = 0; i < 22; i++) {
      const a0 = (i / 22) * Math.PI * 2 + Math.sin(i * 7.3) * 0.12;
      const width = 0.06 + ((i * 37) % 7) * 0.014;
      const len = R * (2.2 + ((i * 53) % 9) * 0.13);
      g.beginPath();
      g.moveTo(cx + Math.cos(a0 - width * 2) * R, cx + Math.sin(a0 - width * 2) * R);
      g.lineTo(cx + Math.cos(a0) * len, cx + Math.sin(a0) * len);
      g.lineTo(cx + Math.cos(a0 + width * 2) * R, cx + Math.sin(a0 + width * 2) * R);
      g.fill();
    }
    rayCanvas = { R, c };
    return c;
  }

  function drawEclipse(t) {
    const R = Math.min(w, h) * 0.17;
    const cx = w * 0.74 - px * 16;
    const cy = h * 0.36 - py * 16;
    glow(cx, cy, R * 5, '124,58,237', 0.22);
    glow(cx, cy, R * 2.6, '56,189,248', 0.18);
    // Corona rays, slowly turning: soft blurred wedges, painted once and rotated.
    const rays = rayCache(R);
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    ctx.translate(cx, cy);
    ctx.rotate(t / 90000);
    ctx.drawImage(rays, -rays.width / 2, -rays.height / 2);
    ctx.restore();
    // Inner corona ring.
    const ring = ctx.createRadialGradient(cx, cy, R * 0.98, cx, cy, R * 1.5);
    ring.addColorStop(0, 'rgba(240,249,255,0.95)');
    ring.addColorStop(0.12, 'rgba(165,243,252,0.6)');
    ring.addColorStop(0.45, 'rgba(139,92,246,0.25)');
    ring.addColorStop(1, 'rgba(139,92,246,0)');
    ctx.fillStyle = ring;
    ctx.beginPath();
    ctx.arc(cx, cy, R * 1.5, 0, Math.PI * 2);
    ctx.fill();
    // The moon in front.
    ctx.fillStyle = '#05040a';
    ctx.beginPath();
    ctx.arc(cx, cy, R, 0, Math.PI * 2);
    ctx.fill();
    // Diamond ring: a bright bead that slowly breathes.
    const a = -0.9 + Math.sin(t / 12000) * 0.25;
    const bx = cx + Math.cos(a) * R;
    const by = cy + Math.sin(a) * R;
    const pulse = 0.75 + Math.sin(t / 1400) * 0.15;
    glow(bx, by, 90 * pulse, '224,242,254', 0.5);
    glow(bx, by, 18, '255,255,255', 1);
    ctx.fillStyle = `rgba(255,255,255,${0.35 * pulse})`;
    ctx.fillRect(bx - 70 * pulse, by - 0.6, 140 * pulse, 1.2);
    ctx.fillRect(bx - 0.6, by - 50 * pulse, 1.2, 100 * pulse);
  }

  function drawAurora(t) {
    ctx.save();
    ctx.globalCompositeOperation = 'lighter';
    const curtains = [
      { y: 0.3, amp: 46, len: 220, c1: '45,212,191', c2: '139,92,246', speed: 5200, ph: 0 },
      { y: 0.22, amp: 34, len: 170, c1: '56,189,248', c2: '192,132,252', speed: 7000, ph: 2 },
      { y: 0.4, amp: 28, len: 140, c1: '34,211,238', c2: '99,102,241', speed: 6100, ph: 4 },
    ];
    for (const [k, c] of curtains.entries()) {
      for (let x = -20; x <= w + 20; x += 3) {
        const xx = x - px * (10 + k * 8);
        const base = h * c.y + Math.sin(x / 210 + t / c.speed + c.ph) * c.amp + Math.sin(x / 63 + t / 1900 + c.ph) * 8;
        const ray = 0.5 + 0.5 * Math.sin(x / 9 + t / 800 + c.ph) * Math.sin(x / 37 - t / 2300);
        const along = Math.sin((x / w) * Math.PI);
        const a = (0.08 + ray * 0.17) * along;
        if (a < 0.004) continue;
        const len = c.len * (0.6 + ray * 0.6);
        const g = ctx.createLinearGradient(0, base - len, 0, base + 14);
        g.addColorStop(0, `rgba(${c.c2},0)`);
        g.addColorStop(0.55, `rgba(${c.c2},${a * 0.6})`);
        g.addColorStop(0.9, `rgba(${c.c1},${a})`);
        g.addColorStop(1, `rgba(${c.c1},0)`);
        ctx.fillStyle = g;
        ctx.fillRect(xx, base - len, 3, len + 14);
      }
    }
    ctx.restore();
    // A dark, blocky ridge along the bottom gives the sky scale.
    ctx.fillStyle = '#05040a';
    let y = h * 0.86;
    let seed = 7;
    const rnd = () => ((seed = (seed * 9301 + 49297) % 233280) / 233280);
    ctx.beginPath();
    ctx.moveTo(0, h);
    for (let x = -px * 8 - 20; x < w + 24; x += 24) {
      y = Math.max(h * 0.8, Math.min(h * 0.93, y + Math.round((rnd() - 0.5) * 2) * 12));
      ctx.lineTo(x, y);
      ctx.lineTo(x + 24, y);
    }
    ctx.lineTo(w, h);
    ctx.fill();
  }

  function drawWarp(t, dt) {
    const cx = w * 0.5 - px * 20;
    const cy = h * 0.45 - py * 20;
    glow(cx, cy, Math.max(w, h) * 0.5, '59,130,246', 0.16);
    glow(cx, cy, Math.max(w, h) * 0.25, '139,92,246', 0.14);
    const max = Math.hypot(w, h) * 0.6;
    for (const s of streaks) {
      if (motion()) s.d += s.v * (0.35 + s.d) * (dt / (1000 / 60));
      if (s.d > 1) {
        s.d = 0;
        s.a = Math.random() * Math.PI * 2;
      }
      const r1 = s.d * max;
      const r2 = r1 + 6 + s.d * s.d * 160;
      const tint = s.a % 1 < 0.5 ? '224,242,254' : '221,214,254';
      ctx.strokeStyle = `rgba(${tint},${Math.min(1, s.d * 1.5) * 0.65})`;
      ctx.lineWidth = 0.4 + s.d * 1.5;
      ctx.beginPath();
      ctx.moveTo(cx + Math.cos(s.a) * r1, cy + Math.sin(s.a) * r1);
      ctx.lineTo(cx + Math.cos(s.a) * r2, cy + Math.sin(s.a) * r2);
      ctx.stroke();
    }
  }

  // ---------- frame ----------

  let last = 0;
  function frame(t) {
    raf = 0;
    if (mode === 'end' || bgMode() === 'solid' || bgMode() === 'image') {
      // The End background is a CSS image behind this canvas; nothing to draw or animate.
      ctx.clearRect(0, 0, w, h);
      last = 0;
      return;
    }
    // A little slack, so a 60 Hz screen draws every second frame instead of every third.
    if (last && t - last < FRAME_MS - 4) {
      raf = requestAnimationFrame(frame);
      return;
    }
    const dt = Math.min(64, t - (last || t));
    last = t;
    // Ease the parallax toward the mouse.
    const ease = 1 - Math.pow(1 - 0.035, dt / (1000 / 60));
    px += (mx - px) * ease;
    py += (my - py) * ease;
    ctx.globalCompositeOperation = 'source-over';
    ctx.fillStyle = '#06060b';
    ctx.fillRect(0, 0, w, h);

    const animate = motion();
    for (const s of stars) {
      const alpha = animate ? s.base + Math.sin(t * s.speed + s.phase) * 0.22 : s.base;
      const shift = (s.layer + 1) * 7;
      let x = s.x - px * shift;
      const y = s.y - py * shift;
      if (animate) x = (((x + t * 0.0015 * (s.layer + 1)) % (w + 20)) + w + 20) % (w + 20);
      ctx.fillStyle = `rgba(${s.tint},${Math.max(0.05, alpha)})`;
      if (s.r < 0.7) ctx.fillRect(x, y, s.r * 2, s.r * 2);
      else {
        ctx.beginPath();
        ctx.arc(x, y, s.r, 0, Math.PI * 2);
        ctx.fill();
      }
      if (s.layer === 2 && alpha > 0.62) {
        ctx.fillStyle = `rgba(${s.tint},${(alpha - 0.62) * 1.1})`;
        ctx.fillRect(x - s.r * 3.5, y - 0.3, s.r * 7, 0.6);
        ctx.fillRect(x - 0.3, y - s.r * 3.5, 0.6, s.r * 7);
      }
    }

    if (mode === 'nebula') drawNebula(t);
    if (mode === 'horizon') drawHorizon(t);
    if (mode === 'eclipse') drawEclipse(t);
    if (mode === 'aurora') drawAurora(t);
    if (mode === 'warp') drawWarp(t, dt);

    if (animate && mode !== 'warp') {
      nextShot -= dt;
      if (nextShot <= 0) {
        nextShot = 7000 + Math.random() * 9000;
        const fromLeft = Math.random() < 0.5;
        shooting.push({ x: fromLeft ? Math.random() * w * 0.5 : w * 0.5 + Math.random() * w * 0.5, y: Math.random() * h * 0.35, vx: (fromLeft ? 1 : -1) * (6 + Math.random() * 3), vy: 2 + Math.random() * 1.5, life: 1 });
      }
      shooting = shooting.filter((s) => s.life > 0);
      for (const s of shooting) {
        const tail = ctx.createLinearGradient(s.x, s.y, s.x - s.vx * 18, s.y - s.vy * 18);
        tail.addColorStop(0, `rgba(255,255,255,${s.life * 0.9})`);
        tail.addColorStop(0.3, `rgba(165,243,252,${s.life * 0.45})`);
        tail.addColorStop(1, 'rgba(139,92,246,0)');
        ctx.strokeStyle = tail;
        ctx.lineWidth = 1.3;
        ctx.beginPath();
        ctx.moveTo(s.x, s.y);
        ctx.lineTo(s.x - s.vx * 18, s.y - s.vy * 18);
        ctx.stroke();
        s.x += s.vx * (dt / 16);
        s.y += s.vy * (dt / 16);
        s.life -= 0.011 * (dt / 16);
      }
    }
    if (animate && !document.hidden) raf = requestAnimationFrame(frame);
  }

  function redraw() {
    if (!raf) raf = requestAnimationFrame(frame);
  }

  window.addEventListener('pointermove', (e) => {
    mx = e.clientX / Math.max(1, w) - 0.5;
    my = e.clientY / Math.max(1, h) - 0.5;
    if (!motion()) return;
    redraw();
  }, { passive: true });
  window.addEventListener('resize', () => {
    resize();
    redraw();
  });
  document.addEventListener('visibilitychange', redraw);

  const pick = (m) => (m === 'orbit' ? 'eclipse' : MODES.includes(m) ? m : 'nebula');

  window.StellarBg = {
    set(next) {
      mode = pick(next);
      redraw();
    },
    get: () => mode,
    redraw,
  };

  resize();
  if (fx()) {
    mode = pick(fx().prefs().background);
    fx().onPrefs((p) => {
      mode = pick(p.background);
      redraw();
    });
  }
  redraw();
})();
