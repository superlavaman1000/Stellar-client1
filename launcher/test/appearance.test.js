// Settings > Appearance: what the launcher accepts and saves (main/appearance.js, main/settings.js), and
// that the window's theme list, the stylesheet and the back end agree. Temp folders only.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('fs');
const path = require('path');
const { sandbox } = require('./helpers');

const appearance = require('../src/main/appearance.js');
const RENDERER = path.join(__dirname, '..', 'src', 'renderer');

test('the defaults are the original look', () => {
  const d = appearance.defaults();
  assert.equal(d.theme, 'stellar');
  assert.equal(d.accent, '');
  assert.equal(d.backgroundMode, 'scene');
  assert.equal(d.sidebar, 'compact');
  assert.equal(d.zoom, 100);
  assert.equal(d.roundness, 6);
  assert.equal(d.panelOpacity, 92);
  assert.equal(d.startPage, 'home');
  assert.equal(d.libraryView, 'grid');
  assert.deepEqual(d.navOrder, appearance.NAV_PAGES);
  assert.deepEqual(d.navHidden, []);
  assert.deepEqual(d.home, { quickPlay: true, news: true, friends: false, stats: false });
});

test('bad values fall back, numbers are kept in range, unknown keys are dropped', () => {
  const look = appearance.sanitize({
    theme: 'neon', accent: 'red; background:url(x)', backgroundMode: 'video', backgroundBlur: 999, backgroundDim: -5,
    panelOpacity: 3, roundness: 'lots', zoom: 400, sidebar: 'huge', libraryView: 'table', reduceMotion: 'yes', extra: 1,
  });
  assert.equal(look.theme, 'stellar');
  assert.equal(look.accent, '');
  assert.equal(look.backgroundMode, 'scene');
  assert.equal(look.backgroundBlur, 30);
  assert.equal(look.backgroundDim, 0);
  assert.equal(look.panelOpacity, 40);
  assert.equal(look.roundness, 6);
  assert.equal(look.zoom, 130);
  assert.equal(look.sidebar, 'compact');
  assert.equal(look.libraryView, 'grid');
  assert.equal(look.reduceMotion, null);
  assert.equal('extra' in look, false);
});

test('accent colours: six or three hex digits, nothing else', () => {
  assert.equal(appearance.cleanColor('#8B5CF6'), '#8b5cf6');
  assert.equal(appearance.cleanColor('#85f'), '#8855ff');
  assert.equal(appearance.cleanColor('8b5cf6'), '');
  assert.equal(appearance.cleanColor('rgb(1,2,3)'), '');
  assert.equal(appearance.cleanColor(null), '');
});

test('the sidebar always lists every page once, in your order', () => {
  const look = appearance.sanitize({ navOrder: ['friends', 'friends', 'nope', 'home'], navHidden: ['shop', 'nope'] });
  assert.deepEqual(look.navOrder.slice(0, 2), ['friends', 'home']);
  assert.deepEqual(look.navOrder.slice().sort(), appearance.NAV_PAGES.slice().sort());
  assert.deepEqual(look.navHidden, ['shop']);
});

test('the start page is one you can reach: a hidden page falls back to the first shown one', () => {
  assert.equal(appearance.sanitize({ startPage: 'library', navHidden: ['library'] }).startPage, 'home');
  assert.equal(appearance.sanitize({ startPage: 'library', navHidden: ['library'], navOrder: ['browse'] }).startPage, 'browse');
  assert.equal(appearance.sanitize({ startPage: 'settings', navHidden: appearance.NAV_PAGES }).startPage, 'settings');
  assert.equal(appearance.sanitize({ startPage: 'home', navHidden: appearance.NAV_PAGES }).startPage, 'settings');
});

test('"your picture" needs a picture the launcher saved itself', () => {
  assert.equal(appearance.sanitize({ backgroundMode: 'image' }).backgroundMode, 'scene');
  const bad = appearance.sanitize({ backgroundMode: 'image', backgroundImage: '..\\..\\secret.jpg' });
  assert.equal(bad.backgroundImage, '');
  assert.equal(bad.backgroundMode, 'scene');
  const ok = appearance.sanitize({ backgroundMode: 'image', backgroundImage: 'custom-1700000000000.jpg' });
  assert.equal(ok.backgroundMode, 'image');
});

test('a change merges into what was saved; Home switches merge one by one', () => {
  const saved = appearance.sanitize({ theme: 'ember', home: { stats: true } });
  const next = appearance.merge(saved, { sidebar: 'icons', home: { news: false } });
  assert.equal(next.theme, 'ember');
  assert.equal(next.sidebar, 'icons');
  assert.deepEqual(next.home, { quickPlay: true, news: false, friends: false, stats: true });
  assert.deepEqual(appearance.merge(saved, null), saved);
});

test('the window follows the look: zoom factor and title bar colours', () => {
  const dark = appearance.windowLook({ zoom: 120 });
  assert.equal(dark.zoom, 1.2);
  assert.equal(dark.overlay.height, 62);
  const light = appearance.windowLook({ theme: 'daylight' });
  assert.notEqual(light.overlay.color, dark.overlay.color);
  assert.equal(appearance.accentOf({ theme: 'ember', accent: '' }), appearance.THEMES.ember.accent);
  assert.equal(appearance.accentOf({ theme: 'ember', accent: '#112233' }), '#112233');
  // The four-colour themes keep their ids through a save, and Midnight Red is the recommended one.
  for (const id of ['midnight-red', 'arctic-blue', 'phantom-purple', 'emerald', 'monochrome']) {
    assert.equal(appearance.sanitize({ theme: id }).theme, id);
  }
  assert.equal(appearance.accentOf({ theme: 'midnight-red', accent: '' }), '#8b0000');
  assert.equal(appearance.THEMES['midnight-red'].recommended, true);
});

test('settings.json keeps the appearance, and other settings are untouched by it', () => {
  const box = sandbox();
  try {
    const settings = box.load('settings');
    const before = settings.get();
    assert.deepEqual(before.appearance, appearance.defaults());
    const saved = settings.save({ appearance: { theme: 'midnight', zoom: 110, home: { friends: true }, junk: true } });
    assert.equal(saved.appearance.theme, 'midnight');
    assert.equal(saved.appearance.zoom, 110);
    assert.equal(saved.appearance.home.friends, true);
    assert.equal(saved.appearance.home.news, true);
    assert.equal('junk' in saved.appearance, false);
    assert.equal(saved.memoryMb, before.memoryMb);
    // Saving something else leaves the look alone.
    const later = settings.save({ memoryMb: before.memoryMb });
    assert.equal(later.appearance.theme, 'midnight');
    // And it is what a fresh start reads back from disk.
    const onDisk = JSON.parse(fs.readFileSync(path.join(box.root, 'settings.json'), 'utf8'));
    assert.equal(onDisk.appearance.theme, 'midnight');
    assert.equal(sandboxReload(box).get().appearance.zoom, 110);
  } finally {
    box.cleanup();
  }
});

/** settings.js loaded again from the same folder, as after a restart. */
function sandboxReload(box) {
  delete require.cache[require.resolve('../src/main/settings.js')];
  return box.load('settings');
}

test('the window, the stylesheet and the back end know the same themes and pages', () => {
  const look = fs.readFileSync(path.join(RENDERER, 'parts', 'look.js'), 'utf8');
  const css = fs.readFileSync(path.join(RENDERER, 'css', 'themes.css'), 'utf8');
  const block = /const THEMES = \[([\s\S]*?)\n {2}\];/.exec(look);
  assert.ok(block, 'look.js has a THEMES list');
  const ids = [...block[1].matchAll(/^\s*\['([a-z-]+)'/gm)].map((m) => m[1]);
  assert.deepEqual(ids.slice().sort(), Object.keys(appearance.THEMES).sort());
  for (const id of ids) {
    if (id === 'stellar') continue; // the default is styles.css itself
    assert.ok(css.includes(`html[data-theme="${id}"] {`), `themes.css has a block for ${id}`);
  }
  const pages = /const PAGES = \{([^}]*)\}/.exec(look);
  assert.deepEqual([...pages[1].matchAll(/(\w+):/g)].map((m) => m[1]), appearance.NAV_PAGES);
});

test('developer mode: games get -Dstellar.dev=true only from a developer-mode launcher, and only with Stellar', () => {
  const devmode = require(path.join(__dirname, '..', 'src', 'main', 'devmode.js'));
  assert.deepEqual(devmode.gameArgs(true, true), ['-Dstellar.dev=true']);
  assert.deepEqual(devmode.gameArgs(false, true), []);
  assert.deepEqual(devmode.gameArgs(true, false), []);
  assert.deepEqual(devmode.gameArgs(true, 'yes'), []);
  // Outside Electron (no app to ask) it is never on.
  assert.deepEqual(devmode.gameArgs(true), []);
});
