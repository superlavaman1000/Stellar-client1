// Animated starfield with the occasional shooting star, drawn behind the whole launcher.
(() => {
  const canvas = document.getElementById('stars');
  const ctx = canvas.getContext('2d');
  const reduceMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  let stars = [];
  let shooting = null;
  let w = 0;
  let h = 0;

  function resize() {
    const dpr = window.devicePixelRatio || 1;
    w = window.innerWidth;
    h = window.innerHeight;
    canvas.width = w * dpr;
    canvas.height = h * dpr;
    canvas.style.width = `${w}px`;
    canvas.style.height = `${h}px`;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    const count = Math.round((w * h) / 5200);
    stars = Array.from({ length: count }, () => ({
      x: Math.random() * w,
      y: Math.random() * h,
      r: Math.random() * 1.1 + 0.2,
      base: Math.random() * 0.5 + 0.2,
      speed: Math.random() * 0.002 + 0.0006,
      phase: Math.random() * Math.PI * 2,
      tint: Math.random() < 0.15 ? (Math.random() < 0.5 ? '196,181,253' : '125,211,252') : '255,255,255',
    }));
  }

  function spawnShootingStar() {
    const fromLeft = Math.random() < 0.5;
    shooting = {
      x: fromLeft ? Math.random() * w * 0.5 : w * 0.5 + Math.random() * w * 0.5,
      y: Math.random() * h * 0.4,
      vx: (fromLeft ? 1 : -1) * (7 + Math.random() * 4),
      vy: 2.5 + Math.random() * 2,
      life: 1,
    };
  }

  function frame(t) {
    ctx.clearRect(0, 0, w, h);
    for (const s of stars) {
      const alpha = reduceMotion ? s.base : s.base + Math.sin(t * s.speed + s.phase) * 0.25;
      ctx.fillStyle = `rgba(${s.tint},${Math.max(0.05, alpha)})`;
      ctx.beginPath();
      ctx.arc(s.x, s.y, s.r, 0, Math.PI * 2);
      ctx.fill();
    }

    if (!reduceMotion) {
      if (!shooting && Math.random() < 0.0035) spawnShootingStar();
      if (shooting) {
        const s = shooting;
        const tail = ctx.createLinearGradient(s.x, s.y, s.x - s.vx * 12, s.y - s.vy * 12);
        tail.addColorStop(0, `rgba(255,255,255,${s.life})`);
        tail.addColorStop(1, 'rgba(139,92,246,0)');
        ctx.strokeStyle = tail;
        ctx.lineWidth = 1.6;
        ctx.beginPath();
        ctx.moveTo(s.x, s.y);
        ctx.lineTo(s.x - s.vx * 12, s.y - s.vy * 12);
        ctx.stroke();
        s.x += s.vx;
        s.y += s.vy;
        s.life -= 0.012;
        if (s.life <= 0 || s.x < -200 || s.x > w + 200 || s.y > h + 200) shooting = null;
      }
      requestAnimationFrame(frame);
    }
  }

  window.addEventListener('resize', () => {
    resize();
    if (reduceMotion) frame(0);
  });
  resize();
  requestAnimationFrame(frame);
})();
