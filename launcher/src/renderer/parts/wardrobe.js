// Cosmetics in the launcher: your player in 3D (Home and this page share one), wearing what you picked.
// Hover an item to try it on, click to wear it. Saved to the game's wardrobe.json (every Stellar instance) and
// to Stellar Social, so everyone sees it. Items you don't own yet can be tried on and bought from the Store.
/* global state, esc, render, toast, cleanError, Fx, player, skinUrl, SkinModel, SHOP_ITEMS, SHOP_RARITY, SHOP_SLOT, SHOP_RANK, shopOwns, openShopItem */

const WD_TABS = [
  ['cape', 'Capes'],
  ['hat', 'Hats'],
  ['back', 'Back'],
  ['pet', 'Pets'],
  ['aura', 'Auras'],
  ['shield', 'Shields'],
  ['sword', 'Swords'],
  ['axe', 'Axes'],
  ['pickaxe', 'Pickaxes'],
  ['mace', 'Maces'],
  ['elytra', 'Elytra'],
  ['trim', 'Trims'],
  ['sky', 'Skies'],
];
// Trim colours, as the game names them (cosmetics/trim/TrimColor.java). No colour picked = each trim's own.
const WD_TRIM_COLORS = [
  ['GOLD', 'Gold', '#f2c53d'], ['SILVER', 'Silver', '#d5dbe3'], ['COPPER', 'Copper', '#d9774a'], ['RUBY', 'Ruby', '#e0304a'],
  ['EMBER', 'Ember', '#ff8a1f'], ['EMERALD', 'Emerald', '#2fd67a'], ['AQUA', 'Aqua', '#3fd9e6'], ['SAPPHIRE', 'Sapphire', '#3f7bf0'],
  ['AMETHYST', 'Amethyst', '#a865f0'], ['ROSE', 'Rose', '#f58ab8'], ['ONYX', 'Onyx', '#3a3d4a'], ['PEARL', 'Pearl', '#f4f1ea'],
];
const WD_SLOT = { cape: 'Cape', hat: 'Hat', back: 'Back', pet: 'Pet', aura: 'Aura', shield: 'Shield', sword: 'Sword', axe: 'Axe', pickaxe: 'Pickaxe', mace: 'Mace', elytra: 'Elytra', trim: 'Trim', sky: 'Sky' };
const wardrobe = { equipped: {}, slot: 'cape', loaded: false, preview: null, saving: false };

// ---------- the 3D stage ----------

/**
 * One 3D player for the whole launcher, moved into whichever page shows it (an element with class
 * p3d-slot and data-w / data-h / data-frame). Paused while no page shows it.
 */
const Stage3D = (() => {
  let viewer = null;
  let failed = !window.Player3D || !Player3D.supported;
  let skinKey = '';
  let capeKey = null;

  function ensure() {
    if (viewer || failed) return viewer;
    try {
      viewer = Player3D.create({ width: 340, height: 400 });
    } catch (e) {
      console.warn('3D player unavailable', e);
      failed = true;
    }
    return viewer;
  }

  /** The outfit to show: what you wear, with the item you're hovering swapped in. */
  function outfit() {
    const o = { ...wardrobe.equipped };
    if (wardrobe.preview) {
      const { slot, id } = wardrobe.preview;
      if (id) o[slot] = id;
      else delete o[slot];
    }
    return o;
  }

  function sync() {
    if (!viewer) return;
    const who = player();
    const url = skinUrl(who);
    const key = `${url || ''}|${who.slim}`;
    if (key !== skinKey && url) {
      skinKey = key;
      viewer.setSkin(url, who.slim);
    }
    const cape = who.cape || null;
    if (cape !== capeKey) {
      capeKey = cape;
      viewer.setMojangCape(cape);
    }
    viewer.setOutfit(outfit());
  }

  function place() {
    const slot = document.querySelector('.p3d-slot');
    if (!slot) {
      if (viewer) viewer.paused = true;
      return;
    }
    const v = ensure();
    if (!v) {
      // no WebGL: the flat CSS player instead
      const who = player();
      const url = skinUrl(who);
      if (url && !slot.querySelector('.skin-model')) slot.innerHTML = SkinModel.html(url, { slim: who.slim, texH: state.skinHeights[url] || 64 });
      slot.classList.add('is-flat');
      return;
    }
    const w = Number(slot.dataset.w) || 340;
    const h = Number(slot.dataset.h) || 400;
    if (v.width !== w || v.height !== h) v.setSize(w, h);
    const frame = slot.dataset.frame || 'full';
    if (v.frame !== frame) {
      v.frame = frame;
      v.placeCamera();
    }
    if (v.canvas.parentNode !== slot) slot.appendChild(v.canvas);
    v.paused = false;
    sync();
  }

  return { place, sync, get viewer() { return viewer; } };
})();

// ---------- loading and saving ----------

async function loadWardrobe() {
  try {
    wardrobe.equipped = (await window.stellar.wardrobe.get()) || {};
  } catch {
    wardrobe.equipped = {};
  }
  wardrobe.loaded = true;
  Stage3D.sync();
}

let wearSeq = 0;

async function wearCosmetic(slot, id) {
  const next = { ...wardrobe.equipped };
  if (id) next[slot] = id;
  else delete next[slot];
  wardrobe.equipped = next;
  wardrobe.preview = null;
  Stage3D.sync();
  render();
  const seq = ++wearSeq;
  try {
    const saved = await window.stellar.wardrobe.set(next);
    // Picking quickly: only the newest pick's answer counts, an older one would undo it.
    if (seq !== wearSeq) return;
    wardrobe.equipped = saved;
    Stage3D.sync();
    const running = state.running && state.running.size > 0;
    if (running) toast('Saved. Your game picks it up next time it starts.', '', 'success');
  } catch (e) {
    toast(`Couldn't save your outfit: ${cleanError(e)}`, 'error');
  }
}

// ---------- the page ----------

const wdItem = (id) => SHOP_ITEMS.find((it) => it.id === id);

function wdCard(it, i, worn) {
  const [rarity, color] = SHOP_RARITY[it.rarity] || SHOP_RARITY.COMMON;
  const owned = shopOwns(it);
  return `<button class="wd-card ${worn ? 'is-worn' : ''} ${owned ? '' : 'is-locked'}" data-wd-item="${esc(it.id)}" style="--rar:${color};--i:${Math.min(i, 18)}"
      aria-pressed="${worn}" aria-label="${esc(it.name)}, ${rarity}${owned ? '' : ', not owned'}">
    <div class="shop-pic ${it.slot === 'cape' ? 'is-cape' : ''}"><img class="shop-img" src="shop/pictures/${it.id.toLowerCase()}.png" alt="" draggable="false"></div>
    ${worn ? `<span class="wd-badge">${window.StellarIcons.check}</span>` : ''}
    ${owned ? '' : `<span class="wd-lock">${window.StellarIcons.lock}</span>`}
    <div class="wd-name">${esc(it.name)}</div>
    <div class="wd-sub" style="color:${color}">${rarity}${it.earned ? ' · Earned' : ''}</div>
  </button>`;
}

function viewWardrobe() {
  if (!wardrobe.loaded) loadWardrobe();
  queueMicrotask(Stage3D.place);
  const slot = wardrobe.slot;
  const online = state.social.status === 'online';
  const sort = (a, b) => b.festive - a.festive || SHOP_RANK.indexOf(b.rarity) - SHOP_RANK.indexOf(a.rarity) || a.name.localeCompare(b.name);
  const inSlot = SHOP_ITEMS.filter((it) => it.slot === slot);
  const owned = inSlot.filter((it) => shopOwns(it) || wardrobe.equipped[slot] === it.id).sort(sort);
  const locked = inSlot.filter((it) => !owned.includes(it)).sort(sort);
  const worn = wardrobe.equipped[slot] || null;
  const counts = Object.fromEntries(WD_TABS.map(([id]) => [id, SHOP_ITEMS.filter((it) => it.slot === id && shopOwns(it)).length]));
  const tabs = WD_TABS.map(([id, label]) => `<button type="button" class="shop-tab" data-wd-tab="${id}" aria-pressed="${slot === id}">${label}<span class="count">${counts[id]}</span></button>`).join('');
  const none = `<button class="wd-card wd-none ${worn ? '' : 'is-worn'}" data-wd-item="" aria-pressed="${!worn}" aria-label="No ${SHOP_SLOT[slot].toLowerCase()}">
    <div class="shop-pic"><span class="wd-none-mark">${window.StellarIcons.x}</span></div>
    ${worn ? '' : `<span class="wd-badge">${window.StellarIcons.check}</span>`}
    <div class="wd-name">None</div><div class="wd-sub">&nbsp;</div></button>`;
  const ownedGrid = `<div class="wd-grid">${none}${owned.map((it, i) => wdCard(it, i + 1, worn === it.id)).join('')}</div>`;
  const lockedGrid = locked.length
    ? `<div class="wd-more"><h3>Try on, then get it in the Store</h3><span class="faint">${locked.length}</span></div>
       <div class="wd-grid">${locked.map((it, i) => wdCard(it, i + owned.length + 1, false)).join('')}</div>`
    : '';
  // Shields, trims, weapon/tool/elytra skins and skies are drawn by the game, so here they are picked from their pictures.
  const inGame = ['shield', 'trim', 'sword', 'axe', 'pickaxe', 'mace', 'elytra', 'sky'].includes(slot);
  const inGameNote = { shield: 'Shield skins show on the shield you hold in game.', trim: 'Trims show on the armor you wear in game.',
    elytra: 'Elytra skins show on your elytra wings in game.', sky: 'Skies replace the overworld sky on your screen only.' }[slot] || 'Weapon and tool skins show on every ' + slot + ' you hold in game, from wood to netherite.';
  const colour = wardrobe.equipped.trim_color || '';
  const colours = slot === 'trim'
    ? `<div class="wd-colours" role="group" aria-label="Trim colour"><span class="wd-colours-label">Colour</span>
        <button type="button" class="wd-colour is-auto" data-wd-colour="" aria-pressed="${!colour}" title="Each trim's own colour">A</button>
        ${WD_TRIM_COLORS.map(([id, label, hex]) => `<button type="button" class="wd-colour" data-wd-colour="${id}" aria-pressed="${colour === id}" title="${label}" aria-label="${label}" style="--c:${hex}"></button>`).join('')}</div>`
    : '';
  const wornList = WD_TABS.map(([id, label]) => {
    const it = wdItem(wardrobe.equipped[id]);
    return `<button class="wd-chip ${it ? '' : 'is-empty'}" data-wd-tab="${id}" title="${esc(label)}"><span class="wd-chip-slot">${esc(WD_SLOT[id])}</span><span class="wd-chip-name">${it ? esc(it.name) : 'None'}</span></button>`;
  }).join('');
  return `<div class="wd-page">
    <div class="page-head"><h1>Cosmetics</h1><button class="btn" data-nav="shop">${window.StellarIcons.shop}<span>Store</span></button></div>
    <div class="wd-layout">
      <section class="wd-stage" title="Drag to spin">
        <div class="stage-ring" aria-hidden="true"></div>
        <div class="p3d-slot" data-w="380" data-h="470" data-frame="full"></div>
        <div class="wd-worn">${wornList}</div>
      </section>
      <section class="wd-pick">
        <div class="seg br-seg shop-tabs" data-seg="wd-tab" role="group" aria-label="Slot"><span class="br-seg-ind" aria-hidden="true"></span>${tabs}</div>
        ${shopDevUnlocked() ? SHOP_DEV_NOTE : ''}
        ${online || shopDevUnlocked() ? '' : '<div class="wd-note">Stellar Social is offline, so only free items show as yours. What you pick still saves to the game.</div>'}
        ${inGame ? `<div class="wd-note">${inGameNote} The pictures here show how they look.</div>` : ''}
        ${colours}
        ${ownedGrid}
        ${lockedGrid}
      </section>
    </div>
  </div>`;
}

// ---------- input ----------

document.addEventListener('click', (e) => {
  const t = e.target.closest('[data-wd-tab],[data-wd-item],[data-wd-colour]');
  if (!t) return;
  if (t.dataset.wdColour !== undefined) {
    const id = t.dataset.wdColour || null;
    if ((wardrobe.equipped.trim_color || null) === id) return;
    Fx.play('click');
    wearCosmetic('trim_color', id);
    return;
  }
  if (t.dataset.wdTab) {
    if (wardrobe.slot === t.dataset.wdTab) return;
    wardrobe.slot = t.dataset.wdTab;
    wardrobe.preview = null;
    Fx.play('tab');
    render();
    return;
  }
  const id = t.dataset.wdItem || null;
  const it = id && wdItem(id);
  if (it && !shopOwns(it) && wardrobe.equipped[it.slot] !== id) {
    Fx.play('click');
    openShopItem(id);
    return;
  }
  const slot = it ? it.slot : wardrobe.slot;
  if ((wardrobe.equipped[slot] || null) === id) return;
  Fx.play(id ? 'toggle_on' : 'toggle_off');
  wearCosmetic(slot, id);
});

// Hovering an item tries it on, and so does moving to it with the keyboard.
function wdTryOn(e) {
  const t = e.target.closest?.('[data-wd-item]');
  if (!t) return;
  const id = t.dataset.wdItem || null;
  const slot = id ? (wdItem(id) || {}).slot : wardrobe.slot;
  if (!slot || (wardrobe.preview && wardrobe.preview.id === id && wardrobe.preview.slot === slot)) return;
  wardrobe.preview = { slot, id };
  Stage3D.sync();
}
function wdTakeOff(e) {
  const t = e.target.closest?.('[data-wd-item]');
  if (!t || (e.relatedTarget && t.contains(e.relatedTarget))) return;
  wardrobe.preview = null;
  Stage3D.sync();
}
document.addEventListener('pointerover', wdTryOn);
document.addEventListener('pointerout', wdTakeOff);
// (only focus that came from the keyboard: a click focuses the card too, and the click itself decides)
let wdKeyboard = false;
document.addEventListener('keydown', () => (wdKeyboard = true), true);
document.addEventListener('pointerdown', () => (wdKeyboard = false), true);
document.addEventListener('focusin', (e) => {
  if (wdKeyboard) wdTryOn(e);
});
document.addEventListener('focusout', wdTakeOff);

// Missing pictures fall back like the Store's (its handler covers .shop-img everywhere).
