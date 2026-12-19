// How the launcher looks and is laid out (Settings > Appearance), kept in settings.json as "appearance".
// This file is the one place that knows what is allowed: whatever the window sends is cleaned here, so a
// damaged or hand-edited settings.json can never leave the launcher unusable (no pages, no start page, an
// unreadable size). The defaults are the launcher's look from before these options existed.
// No Electron in here, so it runs in tests as it is.

/**
 * The themes. The colours themselves live in the window (renderer/css/themes.css); here is what the
 * main process needs: the name, the accent a theme starts with, and the title bar behind the window
 * buttons (Windows draws those itself, in these colours).
 */
const THEMES = {
  stellar: { name: 'Stellar Dark', accent: '#8b5cf6', titlebar: '#0b0d10', symbol: '#e6e8eb' },
  midnight: { name: 'Midnight', accent: '#4f8cff', titlebar: '#04060b', symbol: '#dfe6f5' },
  daylight: { name: 'Daylight', accent: '#6d42e8', titlebar: '#eceef3', symbol: '#1c2028' },
  contrast: { name: 'High Contrast', accent: '#ffd60a', titlebar: '#000000', symbol: '#ffffff' },
  ember: { name: 'Ember', accent: '#f0783c', titlebar: '#120d0b', symbol: '#f2e8e1' },
  aurora: { name: 'Aurora', accent: '#2fcfa3', titlebar: '#070f10', symbol: '#dff1ec' },
  // Four-colour themes (background, panel, accent, text). Midnight Red is the recommended one.
  'midnight-red': { name: 'Midnight Red', accent: '#8b0000', titlebar: '#0d0d0d', symbol: '#e5e5e5', recommended: true },
  'arctic-blue': { name: 'Arctic Blue', accent: '#56c8eb', titlebar: '#0d131a', symbol: '#f2f7fa' },
  'phantom-purple': { name: 'Phantom Purple', accent: '#8a58cc', titlebar: '#0f0e16', symbol: '#e6e0ef' },
  emerald: { name: 'Emerald', accent: '#36a86e', titlebar: '#0d110e', symbol: '#e5efe8' },
  monochrome: { name: 'Monochrome', accent: '#7a7a7a', titlebar: '#080808', symbol: '#f4f4f4' },
};

/** The pages of the sidebar that can be reordered or hidden. Settings is always there, at the bottom. */
const NAV_PAGES = ['home', 'library', 'browse', 'wardrobe', 'shop', 'friends'];
const BACKGROUND_MODES = ['scene', 'still', 'solid', 'image'];
const SIDEBARS = ['expanded', 'compact', 'icons'];
const LIBRARY_VIEWS = ['grid', 'list'];
const HOME_SECTIONS = ['quickPlay', 'news', 'friends', 'stats'];
/** A custom background's file name inside <launcher folder>/backgrounds. Only the main process makes these. */
const BACKGROUND_FILE = /^custom-\d{1,16}\.jpg$/;

const DEFAULTS = Object.freeze({
  theme: 'stellar',
  /** '' follows the theme's own accent; otherwise a #rrggbb colour. */
  accent: '',
  /** scene: the animated background picked below it. still: the same, not moving. solid: the theme's plain colour. image: your own picture. */
  backgroundMode: 'scene',
  backgroundImage: '',
  /** Extra blur on the background, in px. */
  backgroundBlur: 0,
  /** How strong the dark (or light) veil over the background is, in percent of the theme's own. */
  backgroundDim: 100,
  /** How solid panels and cards are, in percent. */
  panelOpacity: 92,
  /** Corner radius of panels in px; controls follow at two thirds. */
  roundness: 6,
  /** Size of the whole interface, in percent. */
  zoom: 100,
  /** null: follow the older Animations switch (and Windows); true or false: set here. */
  reduceMotion: null,
  sidebar: 'compact',
  navOrder: Object.freeze([...NAV_PAGES]),
  navHidden: Object.freeze([]),
  startPage: 'home',
  home: Object.freeze({ quickPlay: true, news: true, friends: false, stats: false }),
  libraryView: 'grid',
});

const clamp = (value, min, max, fallback) => {
  const n = Math.round(Number(value));
  return Number.isFinite(n) ? Math.max(min, Math.min(max, n)) : fallback;
};

const pick = (value, allowed, fallback) => (allowed.includes(value) ? value : fallback);

/** "#8B5CF6" or "#85f" as "#8b5cf6"; anything else as ''. */
function cleanColor(value) {
  const text = String(value ?? '').trim().toLowerCase();
  if (/^#[0-9a-f]{6}$/.test(text)) return text;
  const short = /^#([0-9a-f])([0-9a-f])([0-9a-f])$/.exec(text);
  return short ? `#${short[1]}${short[1]}${short[2]}${short[2]}${short[3]}${short[3]}` : '';
}

/**
 * A complete, valid appearance from whatever was saved or sent. Unknown keys are dropped, bad values
 * fall back to the defaults, and the sidebar always lists every page exactly once.
 */
function sanitize(raw) {
  const src = raw && typeof raw === 'object' ? raw : {};
  const out = {};
  out.theme = pick(src.theme, Object.keys(THEMES), DEFAULTS.theme);
  out.accent = cleanColor(src.accent);
  out.backgroundImage = BACKGROUND_FILE.test(String(src.backgroundImage || '')) ? String(src.backgroundImage) : '';
  out.backgroundMode = pick(src.backgroundMode, BACKGROUND_MODES, DEFAULTS.backgroundMode);
  // "Your own picture" without a picture would be a blank window.
  if (out.backgroundMode === 'image' && !out.backgroundImage) out.backgroundMode = DEFAULTS.backgroundMode;
  out.backgroundBlur = clamp(src.backgroundBlur, 0, 30, DEFAULTS.backgroundBlur);
  out.backgroundDim = clamp(src.backgroundDim, 0, 100, DEFAULTS.backgroundDim);
  out.panelOpacity = clamp(src.panelOpacity, 40, 100, DEFAULTS.panelOpacity);
  out.roundness = clamp(src.roundness, 0, 18, DEFAULTS.roundness);
  out.zoom = clamp(src.zoom, 80, 130, DEFAULTS.zoom);
  out.reduceMotion = typeof src.reduceMotion === 'boolean' ? src.reduceMotion : null;
  out.sidebar = pick(src.sidebar, SIDEBARS, DEFAULTS.sidebar);

  const order = [];
  for (const id of Array.isArray(src.navOrder) ? src.navOrder : []) {
    if (NAV_PAGES.includes(id) && !order.includes(id)) order.push(id);
  }
  // Pages this list doesn't know yet (a newer launcher added one) keep their usual place at the end.
  for (const id of NAV_PAGES) if (!order.includes(id)) order.push(id);
  out.navOrder = order;
  out.navHidden = NAV_PAGES.filter((id) => Array.isArray(src.navHidden) && src.navHidden.includes(id));

  // The launcher opens on a page you can see in the sidebar (Settings is always there).
  const shown = order.filter((id) => !out.navHidden.includes(id));
  const start = pick(src.startPage, [...NAV_PAGES, 'settings'], DEFAULTS.startPage);
  out.startPage = start === 'settings' || shown.includes(start) ? start : shown[0] || 'settings';

  const home = src.home && typeof src.home === 'object' ? src.home : {};
  out.home = {};
  for (const key of HOME_SECTIONS) out.home[key] = typeof home[key] === 'boolean' ? home[key] : DEFAULTS.home[key];
  out.libraryView = pick(src.libraryView, LIBRARY_VIEWS, DEFAULTS.libraryView);
  return out;
}

/** The saved appearance with a change from the window laid over it (home's switches merge one by one). */
function merge(current, patch) {
  const base = sanitize(current);
  if (!patch || typeof patch !== 'object') return base;
  const next = { ...base, ...patch };
  if (patch.home && typeof patch.home === 'object') next.home = { ...base.home, ...patch.home };
  return sanitize(next);
}

const defaults = () => sanitize({});

/** The accent in use: the one picked, else the theme's own. */
function accentOf(look) {
  return look.accent || THEMES[look.theme]?.accent || THEMES.stellar.accent;
}

/** What the window itself needs: the zoom factor and the title bar behind the window buttons. */
function windowLook(look) {
  const clean = sanitize(look);
  const theme = THEMES[clean.theme];
  const zoom = clean.zoom / 100;
  return { zoom, overlay: { color: theme.titlebar, symbolColor: theme.symbol, height: Math.round(52 * zoom) }, background: theme.titlebar };
}

/** Applies windowLook to a BrowserWindow. Safe on platforms without a title bar overlay. */
function applyToWindow(win, look) {
  if (!win || win.isDestroyed()) return;
  const w = windowLook(look);
  try {
    win.webContents.setZoomFactor(w.zoom);
  } catch {
    // the page isn't ready yet: did-finish-load applies it again
  }
  try {
    win.setTitleBarOverlay?.(w.overlay);
  } catch {
    // no overlay on this platform
  }
}

module.exports = { THEMES, NAV_PAGES, BACKGROUND_MODES, SIDEBARS, LIBRARY_VIEWS, HOME_SECTIONS, DEFAULTS, sanitize, merge, defaults, accentOf, windowLook, applyToWindow, cleanColor };
