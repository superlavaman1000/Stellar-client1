'use strict';
// Stardust ✦: Stellar's currency. Earned by playing (a little every minute the game is open, up to a daily
// cap) and a daily login bonus that grows with your streak; spent in the shop on cosmetics.
// Everything happens here on the server, so a modified client can't give itself Stardust.
// Buying Stardust with real money can be added later as another way to call `grant`.

/** Price by rarity. Uncommon capes stay free for everyone. Keep in step with the mod's Rarity. */
const RARITY_PRICE = { UNCOMMON: 0, RARE: 150, EPIC: 300, LEGENDARY: 500, CELESTIAL: 800 };

/** Every cape's rarity, as in the mod's Cosmetic enum. */
const CAPE_RARITY = {
  CAPYBARA: 'RARE',
  LANTERN_LANE: 'EPIC',
  KOI: 'EPIC',
  ABYSS: 'CELESTIAL',
  FUJI: 'LEGENDARY',
  NIGHT_SHIFT: 'EPIC',
  LAVENDER_HAZE: 'RARE',
  RONIN: 'LEGENDARY',
  NEVERMORE: 'EPIC',
  SOLITUDE: 'UNCOMMON',
  GHOST: 'CELESTIAL',
  SUMI: 'LEGENDARY',
  WINDOW_SEAT: 'RARE',
  POLAR_SKY: 'CELESTIAL',
  RED_TIDE: 'LEGENDARY',
  WEST_COAST: 'UNCOMMON',
  ALPENGLOW: 'RARE',
  EMBER_MOON: 'EPIC',
  HOLIDAY_KITTEN: 'LEGENDARY',
  TORII: 'RARE',
  GOLDEN_HOUR: 'UNCOMMON',
};

/** Shop item id -> price in Stardust. */
const PRICES = Object.fromEntries(Object.entries(CAPE_RARITY).map(([id, r]) => [id, RARITY_PRICE[r]]));

const EARN = {
  /** Stardust per minute with the game open. */
  perMinute: 2,
  /** Most Stardust from playtime per day (2 hours of play). */
  dailyCap: 240,
  /** Daily login bonus: base plus a step for each day of streak, up to maxSteps. */
  dailyBase: 50,
  streakStep: 10,
  maxSteps: 5,
};

/** Today's date in UTC, e.g. "2026-12-16". */
function day(now = Date.now()) {
  return new Date(now).toISOString().slice(0, 10);
}

function wallet(u) {
  if (!u.wallet) u.wallet = { stardust: 0, owned: [], lastDay: null, streak: 0, earnedDay: null, earnedToday: 0, lifetime: 0 };
  return u.wallet;
}

function grant(u, amount) {
  const w = wallet(u);
  w.stardust += amount;
  w.lifetime += amount;
  return w.stardust;
}

/** The daily login bonus, once per UTC day. Returns {amount, streak} or null when already claimed today. */
function claimDaily(u, now = Date.now()) {
  const w = wallet(u);
  const today = day(now);
  if (w.lastDay === today) return null;
  const yesterday = day(now - 86400000);
  w.streak = w.lastDay === yesterday ? w.streak + 1 : 1;
  w.lastDay = today;
  const amount = EARN.dailyBase + EARN.streakStep * Math.min(w.streak - 1, EARN.maxSteps);
  grant(u, amount);
  return { amount, streak: w.streak };
}

/** One minute of play. Returns the Stardust given (0 once today's cap is reached). */
function earnMinute(u, now = Date.now()) {
  const w = wallet(u);
  const today = day(now);
  if (w.earnedDay !== today) {
    w.earnedDay = today;
    w.earnedToday = 0;
  }
  const amount = Math.max(0, Math.min(EARN.perMinute, EARN.dailyCap - w.earnedToday));
  if (amount > 0) {
    w.earnedToday += amount;
    grant(u, amount);
  }
  return amount;
}

function owns(u, id, founder) {
  if (!(id in PRICES)) return false;
  return founder || PRICES[id] === 0 || wallet(u).owned.includes(id);
}

/** Buys an item. Returns {ok} or {error}. */
function buy(u, id, founder) {
  if (!(id in PRICES)) return { error: "That isn't in the shop." };
  if (owns(u, id, founder)) return { error: 'You already own that.' };
  const w = wallet(u);
  const price = PRICES[id];
  if (w.stardust < price) return { error: `You need ${price - w.stardust} more Stardust.` };
  w.stardust -= price;
  w.owned.push(id);
  return { ok: true, price };
}

/** What the client sees: balance, owned items, prices and today's progress. */
function view(u, founder, now = Date.now()) {
  const w = wallet(u);
  const today = day(now);
  return {
    t: 'wallet',
    stardust: w.stardust,
    owned: Object.keys(PRICES).filter((id) => owns(u, id, founder)),
    prices: PRICES,
    earnedToday: w.earnedDay === today ? w.earnedToday : 0,
    dailyCap: EARN.dailyCap,
    perMinute: EARN.perMinute,
    streak: w.lastDay === today || w.lastDay === day(now - 86400000) ? w.streak : 0,
    claimedToday: w.lastDay === today,
  };
}

module.exports = { PRICES, EARN, RARITY_PRICE, claimDaily, earnMinute, owns, buy, view, grant, day };
