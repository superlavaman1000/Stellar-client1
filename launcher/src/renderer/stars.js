// Animated launcher backgrounds, drawn on one canvas behind everything.
// Modes (Settings › Appearance): nebula (default), warp, aurora, orbit.
// Every mode has a 3-layer parallax starfield that follows the mouse a little.
(() => {
  const canvas = document.getElementById('stars');
  const ctx = canvas.getContext('2d');
  const fx = () => window.StellarFx;
  const motion = () => (fx() ? fx().motionOn() : true);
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

  function resize() {
    const dpr = window.devicePixelRatio || 1;
    w = window.innerWidth;
    h = window.innerHeight;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    canvas.style.width = `${w}px`;
    canvas.style.height = `${h}px`;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    const count = Math.round((w * h) / 3600);
    stars = Array.from({ length: count }, () => {
      const layer = Math.random() < 0.6 ? 0 : Math.random() < 0.7 ? 1 : 2;
      return {
        x: Math.random() * w,
        y: Math.random() * h,
        layer,
        r: [0.5, 0.9, 1.5][layer] * (0.6 + Math.random() * 0.6),
        base: Math.random() * 0.5 + 0.25,
        speed: Math.random() * 0.002 + 0.0006,
        phase: Math.random() * Math.PI * 2,
        tint: Math.random() < 0.18 ? (Math.random() < 0.5 ? '196,181,253' : '125,211,252') : '255,255,255',
      };
    });
    streaks = Array.from({ length: 160 }, () => ({ a: Math.random() * Math.PI * 2, d: Math.random(), v: 0.004 + Math.random() * 0.01 }));
  }

  function spawnShootingStar() {
    const fromLeft = Math.random() < 0.5;
    shooting.push({
      x: fromLeft ? Math.random() * w * 0.5 : w * 0.5 + Math.random() * w * 0.5,
      y: Math.random() * h * 0.4,
      vx: (fromLeft ? 1 : -1) * (7 + Math.random() * 4),
      vy: 2.5 + Math.random() * 2,
      life: 1,
    });
  }

  function blob(x, y, rx, ry, rgb, a) {
    const g = ctx.createRadialGradient(x, y, 0, x, y, Math.max(rx, ry));
    g.addColorStop(0, `rgba(${rgb},${a})`);
    g.addColorStop(1, `rgba(${rgb},0)`);
    ctx.save();
    ctx.translate(x, y);
    ctx.scale(rx / Math.max(rx, ry), ry / Math.max(rx, ry));
    ctx.translate(-x, -y);
    ctx.fillStyle = g;
    ctx.fillRect(x - Math.max(rx, ry), y - Math.max(rx, ry), Math.max(rx, ry) * 2, Math.max(rx, ry) * 2);
    ctx.restore();
  }

  function drawNebula(t) {
    const d = Math.sin(t / 7000);
    const e = Math.cos(t / 9000);
    blob(w * (0.72 + d * 0.03) - px * 8, h * (0.25 + e * 0.03) - py * 8, w * 0.42, h * 0.45, '139,92,246', 0.2);
    blob(w * (0.9 - e * 0.02) - px * 12, h * 0.72 - py * 12, w * 0.32, h * 0.32, '34,211,238', 0.1);
    blob(w * 0.18 - px * 6, h * (0.98 + d * 0.02) - py * 6, w * 0.38, h * 0.36, '56,189,248', 0.09);
    blob(w * 0.4 - px * 4, h * 0.5 - py * 4, w * 0.3, h * 0.3, '59,130,246', 0.04);
  }

  function drawAurora(t) {
    for (let band = 0; band < 3; band++) {
      const baseY = h * (0.16 + band * 0.1);
      const cols = band === 1 ? ['45,212,191', '56,189,248'] : band === 2 ? ['139,92,246', '34,211,238'] : ['56,189,248', '167,139,250'];
      ctx.save();
      ctx.filter = 'blur(28px)';
      ctx.beginPath();
      ctx.moveTo(-50, baseY + 120);
      for (let x = -50; x <= w + 50; x += 30) {
        const y = baseY + Math.sin(x / 180 + t / (2400 + band * 700) + band) * 40 + Math.sin(x / 70 + t / 1300) * 10;
        ctx.lineTo(x - px * (6 + band * 4), y);
      }
      ctx.lineTo(w + 50, baseY + 140);
      ctx.closePath();
      const g = ctx.createLinearGradient(0, 0, w, 0);
      g.addColorStop(0, `rgba(${cols[0]},0)`);
      g.addColorStop(0.35, `rgba(${cols[0]},0.32)`);
      g.addColorStop(0.7, `rgba(${cols[1]},0.28)`);
      g.addColorStop(1, `rgba(${cols[1]},0)`);
      ctx.fillStyle = g;
      ctx.fill();
      ctx.restore();
    }
  }

  function drawOrbit(t) {
    const cx = w * 0.78 - px * 14;
    const cy = h * 0.3 - py * 14;
    const R = Math.min(w, h) * 0.09;
    blob(cx, cy, R * 3, R * 3, '139,92,246', 0.22);
    const pg = ctx.createRadialGradient(cx - R * 0.35, cy - R * 0.35, R * 0.1, cx, cy, R);
    pg.addColorStop(0, '#a78bfa');
    pg.addColorStop(0.6, '#4c1d95');
    pg.addColorStop(1, '#1e1b4b');
    ctx.fillStyle = pg;
    ctx.beginPath();
    ctx.arc(cx, cy, R, 0, Math.PI * 2);
    ctx.fill();
    for (const [rad, speed, col, dashed] of [
      [R * 2.4, 20000, '125,211,252', false],
      [R * 3.8, -34000, '196,181,253', true],
    ]) {
      ctx.save();
      ctx.strokeStyle = `rgba(${col},0.25)`;
      if (dashed) ctx.setLineDash([4, 6]);
      ctx.beginPath();
      ctx.ellipse(cx, cy, rad, rad * 0.42, -0.35, 0, Math.PI * 2);
      ctx.stroke();
      ctx.restore();
      const a = (t / speed) * Math.PI * 2;
      const ox = Math.cos(a) * rad;
      const oy = Math.sin(a) * rad * 0.42;
      const x = cx + ox * Math.cos(-0.35) - oy * Math.sin(-0.35);
      const y = cy + ox * Math.sin(-0.35) + oy * Math.cos(-0.35);
      ctx.fillStyle = `rgb(${col})`;
      ctx.shadowColor = `rgb(${col})`;
      ctx.shadowBlur = 14;
      ctx.beginPath();
      ctx.arc(x, y, dashed ? 4 : 5, 0, Math.PI * 2);
      ctx.fill();
      ctx.shadowBlur = 0;
    }
  }

  function drawWarp() {
    const cx = w * 0.5 - px * 20;
    const cy = h * 0.45 - py * 20;
    blob(cx, cy, w * 0.4, h * 0.4, '59,130,246', 0.16);
    const max = Math.hypot(w, h) * 0.6;
    for (const s of streaks) {
      if (motion()) s.d += s.v * (0.4 + s.d);
      if (s.d > 1) {
        s.d = 0;
        s.a = Math.random() * Math.PI * 2;
      }
      const r1 = s.d * max;
      const r2 = r1 + 10 + s.d * 120;
      ctx.strokeStyle = `rgba(224,242,254,${Math.min(1, s.d * 1.6) * 0.7})`;
      ctx.lineWidth = 0.5 + s.d * 1.6;
      ctx.beginPath();
      ctx.moveTo(cx + Math.cos(s.a) * r1, cy + Math.sin(s.a) * r1);
      ctx.lineTo(cx + Math.cos(s.a) * r2, cy + Math.sin(s.a) * r2);
      ctx.stroke();
    }
  }

  function frame(t) {
    raf = 0;
    // Ease the parallax toward the mouse.
    px += (mx - px) * 0.04;
    py += (my - py) * 0.04;
    ctx.clearRect(0, 0, w, h);
    if (mode === 'nebula') drawNebula(t);
    if (mode === 'aurora') drawAurora(t);
    if (mode === 'orbit') drawOrbit(t);
    if (mode === 'warp') drawWarp(t);

    const animate = motion();
    for (const s of stars) {
      const alpha = animate ? s.base + Math.sin(t * s.speed + s.phase) * 0.25 : s.base;
      const shift = (s.layer + 1) * 6;
      let x = s.x - px * shift;
      let y = s.y - py * shift;
      if (animate) x = (x + t * 0.002 * (s.layer + 1)) % (w + 20);
      if (x < -10) x += w + 20;
      if (y < -10) y += h + 20;
      ctx.fillStyle = `rgba(${s.tint},${Math.max(0.05, alpha)})`;
      ctx.beginPath();
      ctx.arc(x, y, s.r, 0, Math.PI * 2);
      ctx.fill();
      if (s.layer === 2 && alpha > 0.7) {
        // Little cross glint on the brightest near stars.
        ctx.fillStyle = `rgba(${s.tint},${(alpha - 0.7) * 1.2})`;
        ctx.fillRect(x - s.r * 3, y - 0.3, s.r * 6, 0.6);
        ctx.fillRect(x - 0.3, y - s.r * 3, 0.6, s.r * 6);
      }
    }

    if (animate && mode !== 'warp') {
      if (shooting.length < 2 && Math.random() < 0.004) spawnShootingStar();
      shooting = shooting.filter((s) => s.life > 0 && s.x > -200 && s.x < w + 200 && s.y < h + 200);
      for (const s of shooting) {
        const tail = ctx.createLinearGradient(s.x, s.y, s.x - s.vx * 14, s.y - s.vy * 14);
        tail.addColorStop(0, `rgba(255,255,255,${s.life})`);
        tail.addColorStop(0.3, `rgba(125,211,252,${s.life * 0.6})`);
        tail.addColorStop(1, 'rgba(139,92,246,0)');
        ctx.strokeStyle = tail;
        ctx.lineWidth = 1.8;
        ctx.beginPath();
        ctx.moveTo(s.x, s.y);
        ctx.lineTo(s.x - s.vx * 14, s.y - s.vy * 14);
        ctx.stroke();
        ctx.fillStyle = `rgba(255,255,255,${s.life})`;
        ctx.beginPath();
        ctx.arc(s.x, s.y, 1.6, 0, Math.PI * 2);
        ctx.fill();
        s.x += s.vx;
        s.y += s.vy;
        s.life -= 0.012;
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

  window.StellarBg = {
    set(next) {
      mode = ['nebula', 'warp', 'aurora', 'orbit'].includes(next) ? next : 'nebula';
      redraw();
    },
    get: () => mode,
    redraw,
  };

  resize();
  if (fx()) {
    mode = fx().prefs().background;
    fx().onPrefs((p) => {
      mode = p.background;
      redraw();
    });
  }
  redraw();
})();
