// The Stellar Store in the launcher: every cosmetic in the mod, with its picture, rarity and price.
// Buying spends the same Stardust wallet as the in-game store, through Stellar Social; you wear things from
// Cosmetics (parts/wardrobe.js) or in game.
// The catalog (shop/catalog.js) and pictures (shop/pictures) come from tools/catalog/sync.js.
// Look: the rebuilt launcher's (theme tokens, Phosphor icons from icons.js, recorded sounds via Fx.play).
/* global state, esc, render, openModal, closeModal, toast, Fx, socialSend */

const SI = window.StellarIcons;
/** Stardust's mark: the Phosphor sparkle (filled), sized by the surrounding text. */
const SD = `<span class="sd" aria-hidden="true">${SI.stardust}</span>`;

const SHOP_TABS = [
  ['featured', 'Winter Festival'],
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
  ['emote', 'Emotes'],
];
const SHOP_SLOT = { cape: 'Cape', hat: 'Hat', back: 'Back item', pet: 'Pet', aura: 'Aura', shield: 'Shield skin', sword: 'Sword skin', axe: 'Axe skin', pickaxe: 'Pickaxe skin', mace: 'Mace skin', elytra: 'Elytra skin', trim: 'Armor trim', sky: 'Sky', emote: 'Emote' };
const SHOP_RARITY = {
  COMMON: ['Common', '#a1a1aa'],
  UNCOMMON: ['Uncommon', '#4ade80'],
  RARE: ['Rare', '#38bdf8'],
  EPIC: ['Epic', '#a78bfa'],
  LEGENDARY: ['Legendary', '#facc15'],
  CELESTIAL: ['Celestial', '#22d3ee'],
  EXCLUSIVE: ['Exclusive', '#f472b6'],
};
const SHOP_RANK = Object.keys(SHOP_RARITY);
const SHOP_ITEMS = (window.STELLAR_SHOP && window.STELLAR_SHOP.items) || [];
const shop = { tab: 'featured', hideOwned: false, pending: null, justBought: null };

const fmt = (n) => Number(n).toLocaleString('en-US');
const shopItem = (id) => SHOP_ITEMS.find((it) => it.id === id);
const shopWallet = () => (state.social.status === 'online' ? state.social.wallet : null);

/** Why buying isn't possible right now, in plain words (the Store needs Stellar Social). */
function shopOfflineText() {
  const status = state.social.status;
  if (status === 'online') return 'Loading your Stardust…';
  if (status === 'disabled') return 'The Store is closed because Stellar Social is turned off. Turn it on in Settings to buy. You can still look around.';
  if (status === 'signed_out' || status === 'auth_failed') return 'Sign in with Microsoft to use the Store. You can still look around.';
  if (status === 'connecting') return 'Connecting to the Store…';
  return "The Store is offline right now. You can still look around, and buying opens again when it's back.";
}

/** "Earned: given to the first 100 players…", with your note ("#7 of 100") when you have it. */
function shopEarnedLine(it) {
  const w = shopWallet();
  const note = w && w.earned && w.earned[it.id] && w.earned[it.id].note;
  const how = it.earned.charAt(0).toLowerCase() + it.earned.slice(1);
  return `Earned: ${how}${note && shopOwns(it) ? ` (yours is ${note})` : ''}.`;
}

/** Developer mode (a launcher run from source): everything shows as yours, in this launcher and its games only. */
const shopDevUnlocked = () => !!(state.system && state.system.devMode);
const SHOP_DEV_NOTE = '<div class="wd-note shop-dev-note"><b>Developer: all unlocked.</b> Every cosmetic is yours in this launcher and in games it starts. Other players only see what you really own.</div>';

/** Yours when it's free, or the server says you bought it (or, for an earned item, that you earned it). */
function shopOwns(it) {
  if (shopDevUnlocked()) return true;
  if (it.earned) {
    const w = shopWallet();
    return !!w && w.owned.includes(it.id);
  }
  if (it.price === 0 || it.price === null) return true;
  const w = shopWallet();
  return !!w && w.owned.includes(it.id);
}

function shopList() {
  const list = SHOP_ITEMS.filter((it) => (shop.tab === 'featured' ? it.festive : it.slot === shop.tab))
    .filter((it) => !shop.hideOwned || !shopOwns(it));
  const slotOrder = SHOP_TABS.map(([id]) => id);
  return list.sort((a, b) => (shop.tab === 'featured' ? slotOrder.indexOf(a.slot) - slotOrder.indexOf(b.slot) : b.festive - a.festive)
    || SHOP_RANK.indexOf(b.rarity) - SHOP_RANK.indexOf(a.rarity)
    || a.name.localeCompare(b.name));
}

function shopPicture(it, cls = '') {
  return `<div class="shop-pic ${it.slot === 'cape' ? 'is-cape' : ''} ${cls}"><img class="shop-img" src="shop/pictures/${it.id.toLowerCase()}.png" alt="" draggable="false"></div>`;
}

function shopPrice(it) {
  if (shop.pending === it.id) return '<span class="shop-price busy">Buying…</span>';
  // Earned items have no price: yours or not, the card says how they come.
  if (it.earned) return `<span class="shop-price owned" title="${esc(shopEarnedLine(it))}">${shopOwns(it) ? '' : SI.lock}Earned</span>`;
  if (shopOwns(it)) return `<span class="shop-price owned">${it.price ? 'Owned' : 'Free'}</span>`;
  const w = shopWallet();
  const short = w && w.stardust < it.price ? ' short' : '';
  return `<span class="shop-price${short}">${SD}${fmt(it.price)}</span>`;
}

function shopCard(it, i) {
  const [rarity, color] = SHOP_RARITY[it.rarity] || SHOP_RARITY.COMMON;
  const owned = shopOwns(it);
  const fresh = shop.justBought === it.id;
  return `<button class="shop-card ${owned ? 'is-owned' : ''} ${fresh ? 'just-bought' : ''}" data-shop-item="${esc(it.id)}" style="--rar:${color};--i:${Math.min(i, 18)}" aria-label="${esc(it.name)}, ${rarity} ${SHOP_SLOT[it.slot]}">
    ${shopPicture(it)}
    ${it.festive ? `<span class="shop-tag" title="Winter Festival">${SI.festive}</span>` : ''}
    ${owned && (it.price || it.earned) ? `<span class="shop-check" title="${it.earned ? 'Earned' : 'Owned'}">${SI.check}</span>` : ''}
    <div class="shop-meta">
      <div class="shop-name">${esc(it.name)}</div>
      <div class="shop-sub"><span class="shop-rarity">${rarity}</span><span class="dot">·</span>${SHOP_SLOT[it.slot]}</div>
    </div>
    ${shopPrice(it)}
    <span class="shop-bar" aria-hidden="true"></span>
  </button>`;
}

function shopHero() {
  const festive = SHOP_ITEMS.filter((it) => it.festive);
  const pick = ['WINTER_AURORA', 'SANTA_HAT', 'SNOWMAN'].map(shopItem).filter(Boolean);
  const bulbs = Array.from({ length: 18 }, (_, i) => `<span style="--b:${i}"></span>`).join('');
  return `<section class="shop-hero ${shop.tab === 'featured' ? '' : 'compact'}">
    <div class="sh-snow" aria-hidden="true"></div>
    <div class="sh-lights" aria-hidden="true">${bulbs}</div>
    <div class="sh-copy">
      <div class="sh-eyebrow">${SI.festive}Limited collection</div>
      <h2>Winter Festival</h2>
      <p>${festive.length} holiday cosmetics: a cosy Santa hat, frosted wings, a snowman that follows you around, snowfall auras and more.</p>
      ${shop.tab === 'featured' ? '' : '<button class="btn" data-shop-tab="featured">Shop the collection</button>'}
    </div>
    <div class="sh-pics" aria-hidden="true">${pick.map((it, i) => `<div class="sh-pic hp${i}" data-shop-item="${esc(it.id)}">${shopPicture(it)}</div>`).join('')}</div>
  </section>`;
}

function shopWalletPill() {
  const w = shopWallet();
  if (!w) {
    const label = state.social.status === 'online' || state.social.status === 'connecting' ? 'Loading…' : 'Store offline';
    return `<div class="shop-wallet off" title="${esc(shopOfflineText())}">${SD}<span class="muted">${label}</span></div>`;
  }
  const pct = Math.min(100, Math.round((w.earnedToday / Math.max(1, w.dailyCap)) * 100));
  return `<div class="shop-wallet" title="Earned today: ${fmt(w.earnedToday)} of ${fmt(w.dailyCap)}">
    ${SD}<b>${fmt(w.stardust)}</b><span class="muted">Stardust</span>
    <span class="shop-today" aria-hidden="true"><span style="width:${pct}%"></span></span>
  </div>`;
}

function shopEarnStrip() {
  const w = shopWallet();
  if (state.social.status !== 'online') {
    return `<div class="shop-earn off">${SI.warning}<span>${esc(shopOfflineText())}</span></div>`;
  }
  if (!w) return '';
  const streak = w.streak > 1 ? `<span class="chip-streak">${w.streak}-day streak</span>` : '';
  return `<div class="shop-earn">${SD}<span>Earn Stardust by playing Stellar: <b>${fmt(w.perMinute)}</b> a minute, up to <b>${fmt(w.dailyCap)}</b> a day, plus a daily login bonus.</span>
    <span class="grow"></span><span class="faint">Today ${fmt(w.earnedToday)} / ${fmt(w.dailyCap)}</span>${streak}</div>`;
}

function viewShop() {
  const w = shopWallet();
  if (shop.pending && w && w.owned.includes(shop.pending)) {
    shop.justBought = shop.pending;
    shop.pending = null;
    Fx.play('success');
  }
  const counts = Object.fromEntries(SHOP_TABS.map(([id]) => [id, SHOP_ITEMS.filter((it) => (id === 'featured' ? it.festive : it.slot === id)).length]));
  const tabs = SHOP_TABS.map(([id, label]) => `<button type="button" class="shop-tab ${id === 'featured' ? 'festive' : ''}" data-shop-tab="${id}" aria-pressed="${shop.tab === id}">
    ${id === 'featured' ? SI.festive : ''}${label}<span class="count">${counts[id]}</span></button>`).join('');
  const items = shopList();
  const ownedCount = SHOP_ITEMS.filter((it) => it.price && shopOwns(it)).length;
  const grid = items.length
    ? `<div class="shop-grid">${items.map(shopCard).join('')}</div>`
    : `<div class="empty empty-sm"><h2>You own everything here</h2><p class="muted">Turn off “Hide owned” to see them again.</p></div>`;
  return `<div class="shop-page">
    <div class="page-head"><h1>Store</h1>${shopWalletPill()}</div>
    ${shopDevUnlocked() ? SHOP_DEV_NOTE : ''}
    ${shopHero()}
    <div class="shop-bar-row">
      <div class="seg br-seg shop-tabs" data-seg="shop-tab" role="group" aria-label="Category"><span class="br-seg-ind" aria-hidden="true"></span>${tabs}</div>
      <label class="shop-toggle" data-shop-hide>Hide owned${ownedCount ? ` <span class="faint">${ownedCount}</span>` : ''}
        <button type="button" class="switch switch-sm ${shop.hideOwned ? 'on' : ''}" role="switch" aria-checked="${shop.hideOwned}" aria-label="Hide owned"></button></label>
    </div>
    ${shopEarnStrip()}
    ${grid}
  </div>`;
}

function openShopItem(id) {
  const it = shopItem(id);
  if (!it) return;
  const [rarity, color] = SHOP_RARITY[it.rarity] || SHOP_RARITY.COMMON;
  const w = shopWallet();
  const owned = shopOwns(it);
  let action;
  if (it.earned) {
    // Never for sale: say how it's earned, and whether it's yours.
    action = `<div class="shop-note ${owned ? 'good' : ''}">${owned ? SI.check : SI.lock}<span>${esc(shopEarnedLine(it))}${owned ? ' Wear it from Cosmetics, here or in game.' : " It can't be bought."}</span></div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
  } else if (owned) {
    action = `<div class="shop-note good">${SI.check}<span>${it.price ? 'You own this.' : 'Free for everyone.'} ${it.slot === 'emote' ? 'Put it on your emote wheel in the game\'s Wardrobe.' : 'Wear it from Cosmetics, here or in game.'}</span></div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
  } else if (!w) {
    action = `<div class="shop-note">${esc(shopOfflineText())}</div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
  } else if (w.stardust < it.price) {
    const need = it.price - w.stardust;
    const minutes = w.perMinute ? Math.ceil(need / w.perMinute) : null;
    action = `<div class="shop-note">You need <b>${SD}${fmt(need)}</b> more${minutes ? `, about ${minutes >= 60 ? `${Math.round(minutes / 6) / 10} hours` : `${minutes} minutes`} of play` : ''}.</div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button><button class="btn btn-primary" disabled>${SD}${fmt(it.price)}</button></div>`;
  } else {
    action = `<div class="shop-ledger"><span>Your Stardust</span><b>${SD}${fmt(w.stardust)}</b><span>Price</span><b>− ${fmt(it.price)}</b><span>After</span><b class="after">${SD}${fmt(w.stardust - it.price)}</b></div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Cancel</button><button class="btn btn-primary" data-shop-buy="${esc(it.id)}">${SD}Buy for ${fmt(it.price)}</button></div>`;
  }
  openModal(`<div class="shop-detail" style="--rar:${color}">
    <div class="shop-detail-art">${shopPicture(it, 'big')}${it.festive ? `<span class="shop-tag wide">${SI.festive}Winter</span>` : ''}</div>
    <div class="shop-detail-body">
      <div class="shop-rarity-chip">${rarity} · ${SHOP_SLOT[it.slot]}${it.animated ? ' · Animated' : ''}${it.earned ? ' · Earned' : ''}</div>
      <h2>${esc(it.name)}</h2>
      <p class="muted">${esc(it.description)}</p>
      ${owned || it.earned ? '' : `<div class="shop-detail-price">${SD}${fmt(it.price)}</div>`}
      ${action}
    </div>
  </div>`);
  document.querySelector('.modal')?.classList.add('modal-shop');
}

function buyShopItem(id) {
  const it = shopItem(id);
  if (!it) return;
  shop.pending = id;
  shop.justBought = null;
  closeModal();
  render();
  // Not sent (Social dropped since the dialog opened): don't leave the card on "Buying…".
  socialSend('shop_buy', { id }).then((sent) => {
    if (sent || shop.pending !== id) return;
    shop.pending = null;
    if (state.view === 'shop') render();
  });
}

document.addEventListener('click', (e) => {
  const t = e.target.closest('[data-shop-tab],[data-shop-item],[data-shop-buy],[data-shop-hide]');
  if (!t) return;
  if (t.dataset.shopTab) {
    if (shop.tab === t.dataset.shopTab) return;
    shop.tab = t.dataset.shopTab;
    shop.justBought = null;
    Fx.play('tab');
    render();
  } else if (t.dataset.shopItem) {
    Fx.play('click');
    openShopItem(t.dataset.shopItem);
  } else if (t.dataset.shopBuy) buyShopItem(t.dataset.shopBuy);
  else if (t.dataset.shopHide !== undefined) {
    e.preventDefault(); // the label would click its switch a second time
    shop.hideOwned = !shop.hideOwned;
    Fx.play(shop.hideOwned ? 'toggle_on' : 'toggle_off');
    render();
  }
});

// A picture that hasn't been exported yet shows the slot's placeholder instead of a broken image.
document.addEventListener('error', (e) => {
  if (e.target instanceof HTMLImageElement && e.target.classList.contains('shop-img')) {
    e.target.parentElement.classList.add('missing');
    e.target.remove();
  }
}, true);

// Social dropping before the server answered clears "Buying…" too (app.js re-renders the page after this).
window.stellar.social.onUpdate((snap) => {
  if (snap.status !== 'online') shop.pending = null;
});

// A failed purchase (not enough Stardust, already owned) clears "Buying…".
window.stellar.social.onNotify((n) => {
  if (n.kind === 'error' && shop.pending) {
    shop.pending = null;
    if (state.view === 'shop') render();
  }
});
