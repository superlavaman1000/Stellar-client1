// Stellar Look: Settings > Appearance. Theme, accent, background, shape, size, sidebar, Home sections
// and the Library layout. Every change shows at once and is saved in the launcher's settings
// (settings.json "appearance"; main/appearance.js decides what is valid). A copy in localStorage only
// paints the right theme before the settings have arrived. Loaded after fx.js; exposes window.StellarLook.
(() => {
  const Fx = window.StellarFx;
  const I = window.StellarIcons;
  const root = document.documentElement;
  const CACHE_KEY = 'stellar.look';

  // Same ids as main/appearance.js THEMES (a unit test keeps the two in step). sw: preview swatches
  // [background, panel, text, accent].
  const THEMES = [
    ['stellar', 'Stellar Dark', 'The original', ['#0a0c0f', '#15181c', '#e6e8eb', '#8b5cf6']],
    ['midnight', 'Midnight', 'Blue-black and cool', ['#05070d', '#121724', '#dfe6f5', '#4f8cff']],
    ['daylight', 'Daylight', 'Light and clean', ['#eef0f4', '#ffffff', '#262a33', '#6d42e8']],
    ['contrast', 'High Contrast', 'Black, white, strong lines', ['#000000', '#000000', '#ffffff', '#ffd60a']],
    ['ember', 'Ember', 'Warm charcoal', ['#0f0b09', '#231a15', '#f0e6de', '#f0783c']],
    ['aurora', 'Aurora', 'Deep teal', ['#071011', '#122224', '#dff1ec', '#2fcfa3']],
    ['midnight-red', 'Midnight Red', 'Recommended: black, deep red', ['#111111', '#222222', '#e5e5e5', '#8b0000']],
    ['arctic-blue', 'Arctic Blue', 'Slate and ice blue', ['#101820', '#243447', '#f2f7fa', '#56c8eb']],
    ['phantom-purple', 'Phantom Purple', 'Charcoal and purple', ['#13111c', '#2b2538', '#e6e0ef', '#8a58cc']],
    ['emerald', 'Emerald', 'Forest green', ['#101512', '#273a30', '#e5efe8', '#36a86e']],
    ['monochrome', 'Monochrome', 'Black, grey, white', ['#0a0a0a', '#232323', '#f4f4f4', '#7a7a7a']],
  ];
  const ACCENTS = [
    ['#8b5cf6', 'Purple'], ['#6366f1', 'Indigo'], ['#3b82f6', 'Blue'], ['#06b6d4', 'Cyan'], ['#14b8a6', 'Teal'],
    ['#22c55e', 'Green'], ['#eab308', 'Gold'], ['#f97316', 'Orange'], ['#ef4444', 'Red'], ['#ec4899', 'Pink'],
    ['#8b0000', 'Deep red'], ['#56c8eb', 'Ice blue'], ['#8a58cc', 'Phantom purple'], ['#36a86e', 'Emerald'], ['#7a7a7a', 'Grey'],
  ];
  const PAGES = { home: 'Home', library: 'Library', browse: 'Browse', wardrobe: 'Cosmetics', shop: 'Store', friends: 'Friends' };
  const PAGE_IDS = Object.keys(PAGES);
  const BG_MODES = [['scene', 'Animated'], ['still', 'Still'], ['solid', 'Solid colour'], ['image', 'Your picture']];
  const SIDEBARS = [['expanded', 'Expanded'], ['compact', 'Compact'], ['icons', 'Icons only']];
  const ZOOMS = [80, 90, 100, 110, 120, 130];
  const HOME = [
    ['quickPlay', 'Jump back in', 'Your most recent instances, one click from playing.', 'quick play recent instances'],
    ['news', "What's new", 'News about Stellar Client and the launcher.', 'news updates cards'],
    ['friends', 'Friends online', 'Who is online right now, and where they are playing.', 'friends social online'],
    ['stats', 'Your stats', 'Time played, launches and what you play most.', 'stats statistics playtime hours'],
  ];

  const DEFAULTS = {
    theme: 'stellar', accent: '', backgroundMode: 'scene', backgroundImage: '', backgroundBlur: 0, backgroundDim: 100,
    panelOpacity: 92, roundness: 6, zoom: 100, reduceMotion: null, sidebar: 'compact', navOrder: PAGE_IDS.slice(),
    navHidden: [], startPage: 'home', home: { quickPlay: true, news: true, friends: false, stats: false }, libraryView: 'grid',
  };

  let look = { ...DEFAULTS, home: { ...DEFAULTS.home } };
  let imageUrl = null; // the custom background as a data: URL
  let imageFor = '';
  const listeners = new Set();
  let pending = null;
  let saveTimer = 0;

  const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);

  /** White or near-black, whichever reads better on this colour. */
  function onColor(hex) {
    const n = parseInt(hex.slice(1), 16);
    const lin = (c) => (c / 255 <= 0.03928 ? c / 255 / 12.92 : ((c / 255 + 0.055) / 1.055) ** 2.4);
    const L = 0.2126 * lin((n >> 16) & 255) + 0.7152 * lin((n >> 8) & 255) + 0.0722 * lin(n & 255);
    return 1.05 / (L + 0.05) >= (L + 0.05) / 0.05 ? '#fff' : '#0b0d10';
  }

  function backdrop() {
    let el = document.getElementById('backdrop');
    if (!el && document.body) {
      el = document.createElement('div');
      el.id = 'backdrop';
      el.setAttribute('aria-hidden', 'true');
      document.body.prepend(el);
    }
    return el;
  }

  /** Puts the current look on the page. */
  function apply() {
    root.dataset.theme = look.theme;
    root.dataset.bgMode = look.backgroundMode;
    root.dataset.sidebar = look.sidebar;
    root.dataset.lib = look.libraryView;
    const st = root.style;
    if (look.accent) {
      st.setProperty('--accent', look.accent);
      st.setProperty('--on-accent', onColor(look.accent));
    } else {
      st.removeProperty('--accent');
      st.removeProperty('--on-accent');
    }
    const set = (name, value, isDefault) => (isDefault ? st.removeProperty(name) : st.setProperty(name, value));
    set('--r', `${look.roundness}px`, look.roundness === 6);
    set('--r-lg', `${look.roundness}px`, look.roundness === 6);
    set('--r-sm', `${Math.round((look.roundness * 2) / 3)}px`, look.roundness === 6);
    set('--panel-alpha', String(look.panelOpacity / 100), look.panelOpacity === 92);
    set('--bg-dim', String(look.backgroundDim / 100), look.backgroundDim === 100);
    set('--bg-blur', `${look.backgroundBlur}px`, look.backgroundBlur === 0);
    set('--zoom', String(look.zoom / 100), look.zoom === 100);
    root.classList.toggle('bg-blur', look.backgroundBlur > 0);
    // See-through panels blur what is behind them, so text stays readable over a picture.
    root.classList.toggle('glass', look.panelOpacity < 85 && look.backgroundMode !== 'solid');
    const el = backdrop();
    if (el) el.style.backgroundImage = look.backgroundMode === 'image' && imageUrl ? `url("${imageUrl}")` : '';
    root.classList.toggle('bg-custom', look.backgroundMode === 'image' && !!imageUrl);
    window.StellarBg?.redraw();
  }

  function cache() {
    try {
      localStorage.setItem(CACHE_KEY, JSON.stringify(look));
    } catch {
      // storage unavailable: the settings file still has it
    }
  }

  async function loadImage() {
    if (look.backgroundMode !== 'image' || !look.backgroundImage) return;
    if (imageFor === look.backgroundImage && imageUrl) return;
    const want = look.backgroundImage;
    try {
      const url = await window.stellar.look.background();
      if (look.backgroundImage !== want) return;
      imageUrl = url || null;
      imageFor = want;
    } catch {
      imageUrl = null;
    }
    apply();
  }

  function adopt(next) {
    if (!next || typeof next !== 'object') return;
    look = { ...DEFAULTS, ...next, home: { ...DEFAULTS.home, ...(next.home || {}) } };
    apply();
    cache();
    loadImage();
  }

  /** Called once the settings have arrived (and whenever they are saved elsewhere). */
  function hydrate(appearance) {
    adopt(appearance);
    if (look.reduceMotion !== null && Fx.prefs().animations === look.reduceMotion) Fx.setPref('animations', !look.reduceMotion);
  }

  function save() {
    saveTimer = 0;
    const patch = pending;
    pending = null;
    if (!patch) return;
    window.stellar.settings
      .save({ appearance: patch })
      .then((saved) => {
        // Something newer is already on its way: let that one have the last word.
        if (pending || saveTimer || !saved?.appearance) return;
        const before = JSON.stringify(look);
        adopt(saved.appearance);
        if (JSON.stringify(look) !== before) listeners.forEach((fn) => fn(look, {}));
        savedListeners.forEach((fn) => fn(saved));
      })
      .catch((err) => console.error('Could not save the appearance', err));
  }
  const savedListeners = new Set();

  /** Changes part of the look: shown at once, saved a moment later. */
  function set(patch, { quiet = false } = {}) {
    const next = { ...look, ...patch };
    if (patch.home) next.home = { ...look.home, ...patch.home };
    look = next;
    apply();
    cache();
    pending = { ...(pending || {}), ...patch };
    if (patch.home) pending.home = { ...look.home };
    clearTimeout(saveTimer);
    saveTimer = setTimeout(save, 250);
    if (!quiet) listeners.forEach((fn) => fn(look, patch));
  }

  /** The sidebar's pages in your order, without the hidden ones. */
  function navPages() {
    return look.navOrder.filter((id) => PAGES[id] && !look.navHidden.includes(id)).map((id) => [id, PAGES[id]]);
  }

  function reduceMotion() {
    return look.reduceMotion === null ? !Fx.prefs().animations : look.reduceMotion;
  }

  // ---------- the Appearance section ----------

  const sub = (title) => `<h3 class="set-sub">${title}</h3>`;
  const seg = (name, options, current, label) => `<div class="seg seg-sm look-seg" role="group" aria-label="${label}">${options
    .map(([id, text]) => `<button type="button" id="look-${name}-${id}" data-look="${name}" data-value="${id}" aria-pressed="${String(current) === String(id)}">${text}</button>`)
    .join('')}</div>`;
  const row = (k, title, hint, control) => `<div class="opt-row set-item" data-k="${k}"><div class="grow"><div class="opt-title">${title}</div><div class="opt-hint">${hint}</div></div>${control}</div>`;
  const toggle = (id, on, label, attrs) => `<button class="switch ${on ? 'on' : ''}" role="switch" aria-checked="${on}" aria-label="${label}" id="${id}" ${attrs}></button>`;
  const slider = (key, min, max, step, unit, label) => `<div class="range-wrap vol-range"><input type="range" id="look-${key}" data-look-range="${key}" min="${min}" max="${max}" step="${step}" value="${look[key]}" data-suffix="${unit}" aria-label="${label}"><output class="range-bubble" aria-hidden="true">${look[key]}${unit}</output></div>`;

  function themeCard([id, name, hint, sw]) {
    return `<button type="button" class="look-theme" id="look-theme-${id}" data-look="theme" data-value="${id}" aria-pressed="${look.theme === id}" style="--tb:${sw[0]};--tp:${sw[1]};--tt:${sw[2]};--ta:${sw[3]}">
      <span class="look-mock" aria-hidden="true"><i class="lm-rail"><b></b><b></b><b></b></i><i class="lm-main"><b class="lm-head"></b><b class="lm-card"></b><b class="lm-card"></b><b class="lm-btn"></b></i></span>
      <span class="look-label"><span class="look-name">${name}</span><span class="look-hint">${hint}</span></span></button>`;
  }

  /** The Appearance section of the Settings page. bgGrid: the scene picker's HTML (app.js owns that list). */
  function html({ head, bgGrid, prefRow }) {
    const custom = look.accent && !ACCENTS.some(([c]) => c === look.accent);
    const scenes = look.backgroundMode === 'scene' || look.backgroundMode === 'still';
    const shown = look.navOrder.filter((id) => !look.navHidden.includes(id));
    const rm = reduceMotion();
    const pages = look.navOrder
      .map((id, i) => {
        const on = !look.navHidden.includes(id);
        return `<div class="look-page${on ? '' : ' is-off'}">
          <span class="look-page-ic" aria-hidden="true">${I[id] || ''}</span><span class="grow look-name">${PAGES[id]}</span>
          <button type="button" class="btn btn-sm btn-icon-sm look-move up" id="look-up-${id}" data-look-move="${id}" data-dir="-1" aria-label="Move ${PAGES[id]} up" title="Move up" ${i === 0 ? 'disabled' : ''}>${I.chevron}</button>
          <button type="button" class="btn btn-sm btn-icon-sm look-move" id="look-down-${id}" data-look-move="${id}" data-dir="1" aria-label="Move ${PAGES[id]} down" title="Move down" ${i === look.navOrder.length - 1 ? 'disabled' : ''}>${I.chevron}</button>
          ${toggle(`look-show-${id}`, on, `Show ${PAGES[id]} in the sidebar`, `data-look-page="${id}"`)}
        </div>`;
      })
      .join('');
    return `
    <section class="settings-panel set-sec" id="set-appearance" data-k="look theme customize customise">
      ${head}
      <div class="set-group">${sub('Theme')}
        <div class="look-themes set-item" data-k="theme dark light midnight daylight high contrast ember warm aurora colours colors">${THEMES.map(themeCard).join('')}</div>
        <div class="opt-row set-item look-accent-row" data-k="accent colour color highlight tint custom">
          <div class="grow"><div class="opt-title">Accent colour</div><div class="opt-hint">Buttons, switches and highlights.</div></div>
          <div class="look-accents" role="group" aria-label="Accent colour">
            <button type="button" class="look-dot is-auto" id="look-accent-auto" data-look="accent" data-value="" aria-pressed="${!look.accent}" title="The theme's own colour" aria-label="The theme's own colour"></button>
            ${ACCENTS.map(([c, n]) => `<button type="button" class="look-dot" id="look-accent-${c.slice(1)}" data-look="accent" data-value="${c}" aria-pressed="${look.accent === c}" style="--c:${c}" title="${n}" aria-label="${n}"></button>`).join('')}
            <label class="look-dot is-custom${custom ? ' is-on' : ''}" style="${custom ? `--c:${esc(look.accent)}` : ''}" title="Pick any colour"><input type="color" id="look-accent-custom" value="${esc(look.accent || '#8b5cf6')}" aria-label="Custom accent colour"></label>
          </div>
        </div>
      </div>
      <div class="set-group">${sub('Background')}
        ${row('background wallpaper animated still solid picture image custom photo', 'Background', 'A moving scene, the same scene standing still, a plain colour or a picture of your own.', seg('backgroundMode', BG_MODES.filter(([id]) => id !== 'image' || look.backgroundImage), look.backgroundMode, 'Background'))}
        ${scenes ? `<div class="set-item" data-k="background wallpaper scene end nebula horizon eclipse aurora warp">${bgGrid}</div>` : ''}
        <div class="opt-row set-item" data-k="background picture image custom photo wallpaper own file">
          <div class="grow"><div class="opt-title">Your picture</div><div class="opt-hint">${look.backgroundImage ? 'A copy of your picture is kept in the launcher folder.' : 'Use a PNG or JPEG from your PC as the background.'}</div></div>
          ${look.backgroundImage ? '<button type="button" class="btn btn-sm btn-ghost" id="look-image-clear" data-look-action="clear-image">Remove</button>' : ''}
          <button type="button" class="btn btn-sm" id="look-image-pick" data-look-action="pick-image">${look.backgroundImage ? 'Change picture' : 'Choose picture'}</button>
        </div>
        ${look.backgroundMode === 'solid' ? '' : row('background blur soft focus', 'Background blur', 'Softens the background.', slider('backgroundBlur', 0, 30, 1, ' px', 'Background blur'))}
        ${look.backgroundMode === 'solid' ? '' : row('background dim veil darken brightness opacity', 'Background veil', 'How much the background is toned down. Lower shows more of it.', slider('backgroundDim', 0, 100, 5, '%', 'Background veil'))}
        ${row('panel opacity transparent transparency glass see-through', 'Panel opacity', 'How solid panels and cards are. Lower lets the background through.', slider('panelOpacity', 40, 100, 1, '%', 'Panel opacity'))}
      </div>
      <div class="set-group">${sub('Shape and size')}
        ${row('corner roundness radius rounded square sharp', 'Corner roundness', 'From square to soft corners.', slider('roundness', 0, 18, 1, ' px', 'Corner roundness'))}
        ${row('zoom size scale font text bigger smaller interface ui', 'Interface size', 'Makes everything, text included, smaller or bigger.', seg('zoom', ZOOMS.map((z) => [z, `${z}%`]), look.zoom, 'Interface size'))}
      </div>
      <div class="set-group">${sub('Motion and effects')}
        ${row('motion reduce animations effects transitions still', 'Reduce motion', 'No page transitions, sliding highlights or moving backgrounds.', toggle('look-reduce-motion', rm, 'Reduce motion', 'data-look-action="reduce-motion"'))}
        ${prefRow('lowPower', 'Low power look', 'No blur behind panels, no endless animations and a still background. For slower PCs and laptops on battery.', 'performance fps lag slow blur battery laptop')}
        ${prefRow('clickFx', 'Click effects', 'A soft ripple on buttons and a burst of stars when you launch.', 'ripple sparkle particles')}
        ${prefRow('trail', 'Cursor stardust', 'A faint trail of stars follows your mouse.', 'mouse pointer trail')}
        ${prefRow('bootSplash', 'Startup animation', 'The 3D logo builds itself when the launcher opens.', 'splash intro boot')}
      </div>
      <div class="set-group" id="look-layout">${sub('Sidebar')}
        ${row('sidebar navigation rail menu expanded compact icons only labels', 'Sidebar style', 'Names beside the icons, under them, or icons alone.', seg('sidebar', SIDEBARS, look.sidebar, 'Sidebar style'))}
        <div class="set-item look-pages-row" data-k="sidebar pages reorder order hide show navigation home library browse cosmetics store friends">
          <div class="opt-title">Sidebar pages</div><div class="opt-hint">Put them in your order and hide the ones you don't use. Settings always stays.</div>
          <div class="look-pages">${pages}</div>
        </div>
        <div class="opt-row set-item" data-k="start page startup open first landing default">
          <div class="grow"><div class="opt-title">Start page</div><div class="opt-hint">The page the launcher opens on.</div></div>
          <select id="look-start" data-look-select="startPage" aria-label="Start page">${[...shown, 'settings'].map((id) => `<option value="${id}" ${look.startPage === id ? 'selected' : ''}>${PAGES[id] || 'Settings'}</option>`).join('')}</select>
        </div>
        ${prefRow('socialPane', 'Friends sidebar', 'Your friends list on the right of every page.', 'social panel friends list right')}
      </div>
      <div class="set-group">${sub('Home page')}
        ${HOME.map(([key, title, hint, k]) => row(`home page section ${k}`, title, hint, toggle(`look-home-${key}`, look.home[key], title, `data-look-home="${key}"`))).join('')}
      </div>
      <div class="set-group">${sub('Library')}
        ${row('library instances list grid view layout rows cards', 'Instance list', 'Cards in a grid, or compact rows.', seg('libraryView', [['grid', 'Grid'], ['list', 'List']], look.libraryView, 'Instance list'))}
      </div>
      <div class="opt-row set-item look-reset-row" data-k="reset default appearance restore original">
        <div class="grow"><div class="opt-title">Reset appearance</div><div class="opt-hint">Back to the original look and layout. Your picture is kept.</div></div>
        <button type="button" class="btn btn-sm" id="look-reset" data-look-action="reset">Reset</button>
      </div>
    </section>`;
  }

  // ---------- wiring (document-level, so it survives re-renders) ----------

  document.addEventListener('click', async (e) => {
    const t = e.target.closest?.('[data-look], [data-look-move], [data-look-page], [data-look-home], [data-look-action]');
    if (!t || t.disabled) return;
    if (t.dataset.look) {
      const key = t.dataset.look;
      const value = key === 'zoom' ? Number(t.dataset.value) : t.dataset.value;
      if (look[key] === value) return;
      Fx.play('tab');
      set({ [key]: value });
    } else if (t.dataset.lookMove) {
      const order = look.navOrder.slice();
      const i = order.indexOf(t.dataset.lookMove);
      const j = i + Number(t.dataset.dir);
      if (i < 0 || j < 0 || j >= order.length) return;
      [order[i], order[j]] = [order[j], order[i]];
      Fx.play('tab');
      set({ navOrder: order });
      // The button moved with its row: keep the keyboard on it (or on its twin at either end).
      const again = document.getElementById(t.id);
      (again && !again.disabled ? again : document.getElementById(t.id.replace(/^look-(up|down)/, (m, d) => `look-${d === 'up' ? 'down' : 'up'}`)))?.focus();
    } else if (t.dataset.lookPage) {
      const id = t.dataset.lookPage;
      const hidden = look.navHidden.includes(id) ? look.navHidden.filter((x) => x !== id) : [...look.navHidden, id];
      const patch = { navHidden: hidden };
      // The start page has to be one you can still reach from the sidebar.
      if (hidden.includes(look.startPage)) patch.startPage = look.navOrder.find((x) => !hidden.includes(x)) || 'settings';
      Fx.play(hidden.includes(id) ? 'off' : 'on');
      set(patch);
    } else if (t.dataset.lookHome) {
      const key = t.dataset.lookHome;
      Fx.play(look.home[key] ? 'off' : 'on');
      set({ home: { [key]: !look.home[key] } });
    } else if (t.dataset.lookAction === 'reduce-motion') {
      const on = !reduceMotion();
      Fx.setPref('animations', !on);
      set({ reduceMotion: on });
    } else if (t.dataset.lookAction === 'reset') {
      Fx.play('off');
      set({ ...DEFAULTS, home: { ...DEFAULTS.home }, backgroundImage: look.backgroundImage });
    } else if (t.dataset.lookAction === 'pick-image' || t.dataset.lookAction === 'clear-image') {
      try {
        const saved = await (t.dataset.lookAction === 'pick-image' ? window.stellar.look.pickBackground() : window.stellar.look.clearBackground());
        if (!saved) return; // the picker was cancelled
        imageUrl = null;
        imageFor = '';
        adopt(saved.appearance);
        savedListeners.forEach((fn) => fn(saved));
        listeners.forEach((fn) => fn(look, {}));
      } catch (err) {
        errorListeners.forEach((fn) => fn(err));
      }
    }
  });
  const errorListeners = new Set();

  document.addEventListener('input', (e) => {
    const t = e.target;
    if (t.dataset?.lookRange) {
      // Sliders change the page under the pointer: no re-render while dragging.
      set({ [t.dataset.lookRange]: Number(t.value) }, { quiet: true });
      const bubble = t.closest('.range-wrap')?.querySelector('.range-bubble');
      if (bubble) bubble.textContent = `${t.value}${t.dataset.suffix || ''}`;
    } else if (t.id === 'look-accent-custom') {
      set({ accent: t.value }, { quiet: true });
      const dot = t.closest('.look-dot');
      dot.classList.add('is-on');
      dot.style.setProperty('--c', t.value);
      for (const b of document.querySelectorAll('[data-look="accent"]')) b.setAttribute('aria-pressed', 'false');
    }
  });
  document.addEventListener('change', (e) => {
    const t = e.target;
    if (t.dataset?.lookSelect) set({ [t.dataset.lookSelect]: t.value });
  });

  // Before the settings arrive: the look from last time, so the window never flashes another theme.
  try {
    const saved = JSON.parse(localStorage.getItem(CACHE_KEY) || 'null');
    if (saved && typeof saved === 'object') look = { ...DEFAULTS, ...saved, home: { ...DEFAULTS.home, ...(saved.home || {}) } };
  } catch {
    // keep defaults
  }
  apply();
  if (!document.body) document.addEventListener('DOMContentLoaded', apply);

  window.StellarLook = {
    get: () => ({ ...look, home: { ...look.home } }),
    set,
    hydrate,
    html,
    navPages,
    reduceMotion,
    onChange: (fn) => listeners.add(fn),
    onSaved: (fn) => savedListeners.add(fn),
    onError: (fn) => errorListeners.add(fn),
    THEMES,
    PAGES,
  };
})();
