// The Stellar Store in the launcher: every cosmetic in the mod, with its picture, rarity and price.
// Buying spends the same Stardust wallet as the in-game store, through Stellar Social; you wear things in game.
// The catalog (shop/catalog.js) and pictures (shop/pictures) come from tools/catalog/sync.js.
/* global state, esc, render, openModal, closeModal, toast, Fx, socialSend */

const SHOP_TABS = [
  ['featured', 'Winter Festival'],
  ['cape', 'Capes'],
  ['hat', 'Hats'],
  ['back', 'Back'],
  ['pet', 'Pets'],
  ['aura', 'Auras'],
];
const SHOP_SLOT = { cape: 'Cape', hat: 'Hat', back: 'Back item', pet: 'Pet', aura: 'Aura' };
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

/** Yours when it's free, or the server says you bought it. */
function shopOwns(it) {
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
  if (shopOwns(it)) return `<span class="shop-price owned">${it.price ? 'Owned' : 'Free'}</span>`;
  return `<span class="shop-price">✦ ${fmt(it.price)}</span>`;
}

function shopCard(it, i) {
  const [rarity, color] = SHOP_RARITY[it.rarity] || SHOP_RARITY.COMMON;
  const owned = shopOwns(it);
  const fresh = shop.justBought === it.id;
  return `<button class="shop-card ${owned ? 'is-owned' : ''} ${fresh ? 'just-bought' : ''}" data-shop-item="${esc(it.id)}" style="--r:${color};--i:${Math.min(i, 18)}" aria-label="${esc(it.name)}, ${rarity} ${SHOP_SLOT[it.slot]}">
    ${shopPicture(it)}
    ${it.festive ? '<span class="shop-tag" title="Winter Festival">❄</span>' : ''}
    ${owned && it.price ? '<span class="shop-check" title="Owned">✓</span>' : ''}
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
  const bulbs = Array.from({ length: 22 }, (_, i) => `<span style="--b:${i}"></span>`).join('');
  return `<section class="shop-hero ${shop.tab === 'featured' ? '' : 'compact'}">
    <div class="sh-snow" aria-hidden="true"></div>
    <div class="sh-lights" aria-hidden="true">${bulbs}</div>
    <div class="sh-copy">
      <div class="sh-eyebrow">❄ Limited collection</div>
      <h2>Winter Festival</h2>
      <p>${festive.length} holiday cosmetics: a cosy Santa hat, frosted wings, a snowman that follows you around, snowfall auras and more.</p>
      ${shop.tab === 'featured' ? '' : '<button class="btn btn-festive" data-shop-tab="featured">Shop the collection</button>'}
    </div>
    <div class="sh-pics" aria-hidden="true">${pick.map((it, i) => `<div class="sh-pic hp${i}" data-shop-item="${esc(it.id)}">${shopPicture(it)}</div>`).join('')}</div>
  </section>`;
}

function shopWalletPill() {
  const w = shopWallet();
  if (!w) return `<div class="shop-wallet off" title="Stellar Social is offline"><span class="sd">✦</span><b>—</b><span class="muted">Stardust</span></div>`;
  const pct = Math.min(100, Math.round((w.earnedToday / Math.max(1, w.dailyCap)) * 100));
  return `<div class="shop-wallet" title="Earned today: ${fmt(w.earnedToday)} of ${fmt(w.dailyCap)}">
    <span class="sd">✦</span><b>${fmt(w.stardust)}</b><span class="muted">Stardust</span>
    <span class="shop-today"><span style="width:${pct}%"></span></span>
  </div>`;
}

function shopEarnStrip() {
  const w = shopWallet();
  if (state.social.status !== 'online') {
    return `<div class="shop-earn off"><span class="sd">✦</span><span>The store opens when Stellar Social is online. You can still look around.</span></div>`;
  }
  if (!w) return '';
  const streak = w.streak > 1 ? `<span class="chip-streak">🔥 ${w.streak}-day streak</span>` : '';
  return `<div class="shop-earn"><span class="sd">✦</span><span>Earn Stardust by playing Stellar: <b>${fmt(w.perMinute)}</b> a minute, up to <b>${fmt(w.dailyCap)}</b> a day, plus a daily login bonus.</span>
    <span class="grow"></span><span class="faint">Today ${fmt(w.earnedToday)} / ${fmt(w.dailyCap)}</span>${streak}</div>`;
}

function viewShop() {
  const w = shopWallet();
  if (shop.pending && w && w.owned.includes(shop.pending)) {
    shop.justBought = shop.pending;
    shop.pending = null;
  }
  const counts = Object.fromEntries(SHOP_TABS.map(([id]) => [id, SHOP_ITEMS.filter((it) => (id === 'featured' ? it.festive : it.slot === id)).length]));
  const tabs = SHOP_TABS.map(([id, label]) => `<button class="shop-tab ${id === 'featured' ? 'festive' : ''}" data-shop-tab="${id}" aria-pressed="${shop.tab === id}">
    ${id === 'featured' ? '❄ ' : ''}${label}<span class="count">${counts[id]}</span></button>`).join('');
  const items = shopList();
  const ownedCount = SHOP_ITEMS.filter((it) => it.price && shopOwns(it)).length;
  const grid = items.length
    ? `<div class="shop-grid">${items.map(shopCard).join('')}</div>`
    : `<div class="panel empty empty-sm"><h2>You own everything here</h2><p class="muted">Turn off “Hide owned” to see them again.</p></div>`;
  return `<div class="page-head"><h1>Store</h1>${shopWalletPill()}</div>
    ${shopHero()}
    <div class="shop-bar-row">
      <div class="shop-tabs" role="tablist">${tabs}</div>
      <button class="shop-toggle ${shop.hideOwned ? 'on' : ''}" data-shop-hide aria-pressed="${shop.hideOwned}"><span class="box"></span>Hide owned${ownedCount ? ` <span class="faint">(${ownedCount})</span>` : ''}</button>
    </div>
    ${shopEarnStrip()}
    ${grid}`;
}

function openShopItem(id) {
  const it = shopItem(id);
  if (!it) return;
  const [rarity, color] = SHOP_RARITY[it.rarity] || SHOP_RARITY.COMMON;
  const w = shopWallet();
  const owned = shopOwns(it);
  let action;
  if (owned) {
    action = `<div class="shop-note good">✓ ${it.price ? 'You own this.' : 'Free for everyone.'} Wear it in game: Stellar Store or Wardrobe.</div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
  } else if (!w) {
    action = `<div class="shop-note">Stellar Social is offline, so buying is paused. Prices and items are still here to browse.</div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button></div>`;
  } else if (w.stardust < it.price) {
    const need = it.price - w.stardust;
    const minutes = w.perMinute ? Math.ceil(need / w.perMinute) : null;
    action = `<div class="shop-note">You need <b>✦ ${fmt(need)}</b> more${minutes ? `, about ${minutes >= 60 ? `${Math.round(minutes / 6) / 10} hours` : `${minutes} minutes`} of play` : ''}.</div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Close</button><button class="btn btn-primary" disabled>✦ ${fmt(it.price)}</button></div>`;
  } else {
    action = `<div class="shop-ledger"><span>Your Stardust</span><b>✦ ${fmt(w.stardust)}</b><span>Price</span><b>− ${fmt(it.price)}</b><span>After</span><b class="after">✦ ${fmt(w.stardust - it.price)}</b></div>
      <div class="modal-actions"><button class="btn" data-action="close-modal">Cancel</button><button class="btn btn-primary" data-shop-buy="${esc(it.id)}">Buy for ✦ ${fmt(it.price)}</button></div>`;
  }
  openModal(`<div class="shop-detail" style="--r:${color}">
    <div class="shop-detail-art">${shopPicture(it, 'big')}${it.festive ? '<span class="shop-tag">❄ Winter</span>' : ''}</div>
    <div class="shop-detail-body">
      <div class="shop-rarity-chip">${rarity} · ${SHOP_SLOT[it.slot]}</div>
      <h2>${esc(it.name)}</h2>
      <p class="muted">${esc(it.description)}</p>
      ${owned ? '' : `<div class="shop-detail-price">✦ ${fmt(it.price)}</div>`}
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
  socialSend('shop_buy', { id });
  render();
}

document.addEventListener('click', (e) => {
  const t = e.target.closest('[data-shop-tab],[data-shop-item],[data-shop-buy],[data-shop-hide]');
  if (!t) return;
  if (t.dataset.shopTab) {
    shop.tab = t.dataset.shopTab;
    shop.justBought = null;
    Fx.play('click');
    render();
  } else if (t.dataset.shopItem) openShopItem(t.dataset.shopItem);
  else if (t.dataset.shopBuy) buyShopItem(t.dataset.shopBuy);
  else if (t.dataset.shopHide !== undefined) {
    shop.hideOwned = !shop.hideOwned;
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

// A failed purchase (not enough Stardust, already owned) clears "Buying…".
window.stellar.social.onNotify((n) => {
  if (n.kind === 'error' && shop.pending) {
    shop.pending = null;
    if (state.view === 'shop') render();
  }
});
