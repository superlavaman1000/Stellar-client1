// Stellar Home: the Launch button's states, launch progress on the button, the home page's
// entrance and the cursor light on its cards. Loaded before app.js; exposes window.StellarHome.
(() => {
  const Fx = window.StellarFx;

  // ---------- greeting ----------

  function greeting(name) {
    const h = new Date().getHours();
    const part = h < 5 ? 'Late night' : h < 12 ? 'Good morning' : h < 18 ? 'Good afternoon' : 'Good evening';
    return name ? `${part}, ${name}` : part;
  }

  // ---------- hero backdrop: the owner's End scenes, crossfading slowly ----------

  const HERO_IMAGES = ['img/end/end_forest.jpg', 'img/end/end_pillars.jpg', 'img/end/end_storm.jpg'];
  const HERO_HOLD_MS = 9000;

  function heroBackdrop() {
    const layers = HERO_IMAGES.map((src, i) => `<i class="hero-img${i === 0 ? ' on' : ''}" style="background-image:url('${src}')"></i>`).join('');
    return `<div class="hero-bg" id="hero-bg" aria-hidden="true">${layers}<i class="hero-shade"></i></div>`;
  }

  // One timer for the launcher's lifetime; it only moves the backdrop while Home is on screen and
  // motion is on (reduced motion keeps the first scene, still).
  setInterval(() => {
    if (!Fx.motionOn() || document.hidden || document.documentElement.dataset.bgMode === 'still') return;
    const imgs = document.querySelectorAll('#hero-bg .hero-img');
    if (imgs.length < 2) return;
    const cur = [...imgs].findIndex((el) => el.classList.contains('on'));
    imgs.forEach((el) => el.classList.remove('on'));
    imgs[(cur + 1) % imgs.length].classList.add('on');
  }, HERO_HOLD_MS);

  // ---------- launch progress on the button ----------

  // One forward-only percentage per instance, so the button never jumps back when a new stage starts.
  const overall = new Map();

  function percent(id, p) {
    if (!p) return overall.get(id) || 0;
    if (p.stage === 'Preparing' && !p.done) overall.set(id, 0);
    const pct = Math.max(overall.get(id) || 0, Fx.launchPercent(p.stage, p.done, p.total));
    overall.set(id, pct);
    return pct;
  }

  function progress(id, stage, done, total) {
    const pct = percent(id, { stage, done, total });
    const btn = document.querySelector(`.btn-play.busy[data-progress="${CSS.escape(id)}"]`);
    if (!btn) return;
    btn.querySelector('.play-fill').style.transform = `scaleX(${pct / 100})`;
    btn.querySelector('.play-pct').textContent = `${pct}%`;
    const label = btn.querySelector('.play-stage');
    if (label.textContent !== stage) label.textContent = stage;
    btn.setAttribute('aria-label', `${stage}, ${pct}%`);
  }

  // ---------- after each home render ----------

  let lastState = null;

  function mount() {
    const wrap = document.querySelector('#view .play-wrap');
    if (!wrap) {
      lastState = null;
      return;
    }
    // The Launch button changed state (idle, busy, live): a short morph instead of a hard swap.
    const now = wrap.dataset.state;
    if (lastState && lastState !== now && Fx.motionOn()) wrap.classList.add(`morph-${now}`);
    lastState = now;
  }

  // The home entrance plays once per visit. Home re-renders on every game event; while
  // .view-enter stays on the page the whole page would rise in again each time, and the
  // animating hero would also slide under the cards below it (hiding the instance picker).
  const view = document.getElementById('view');
  let settleTimer = 0;
  if (view) {
    new MutationObserver(() => {
      if (!view.classList.contains('view-enter') || !view.querySelector('.play-wrap')) return;
      clearTimeout(settleTimer);
      settleTimer = setTimeout(() => {
        if (view.querySelector('.play-wrap')) view.classList.remove('view-enter');
      }, 1800);
    }).observe(view, { attributes: true, attributeFilter: ['class'] });
  }

  // ---------- pointer light and press feedback ----------

  const LIT = '.recent-card, .news-card, .discord-banner';
  let litEl = null;
  let litFrame = 0;
  let litX = 0;
  let litY = 0;

  document.addEventListener('pointermove', (e) => {
    if (!Fx.motionOn()) return;
    const el = e.target.closest?.(LIT);
    if (!el) return;
    litEl = el;
    litX = e.clientX;
    litY = e.clientY;
    if (litFrame) return;
    litFrame = requestAnimationFrame(() => {
      litFrame = 0;
      if (!litEl) return;
      const r = litEl.getBoundingClientRect();
      litEl.style.setProperty('--lx', `${(((litX - r.left) / r.width) * 100).toFixed(1)}%`);
      litEl.style.setProperty('--ly', `${(((litY - r.top) / r.height) * 100).toFixed(1)}%`);
    });
  }, { passive: true });

  // Pressing Launch: the halo flares right away, before the launch itself has answered.
  document.addEventListener('pointerdown', (e) => {
    if (e.button !== 0) return;
    const wrap = e.target.closest?.('.play-wrap');
    if (!wrap || wrap.querySelector('.btn-play:disabled') || !Fx.motionOn()) return;
    wrap.classList.remove('firing');
    void wrap.offsetWidth;
    wrap.classList.add('firing');
  });

  // News cards that link somewhere open with Enter or Space, like the instance cards.
  document.addEventListener('keydown', (e) => {
    if ((e.key === 'Enter' || e.key === ' ') && e.target.matches?.('.news-card[data-action]')) {
      e.preventDefault();
      e.target.click();
    }
  });

  window.StellarHome = { greeting, percent, progress, mount, heroBackdrop };
})();
