'use strict';
// Stardust ✦: Stellar's currency. Earned by playing (a little every minute the game is open, up to a daily
// cap) and a daily login bonus that grows with your streak; spent in the shop on cosmetics.
// Everything happens here on the server, so a modified client can't give itself Stardust.
// Buying Stardust with real money can be added later as another way to call `grant`.

/** Price by rarity. Uncommon cosmetics stay free for everyone. Keep in step with the mod's Stardust.DEFAULT_PRICES. */
const RARITY_PRICE = { UNCOMMON: 0, RARE: 150, EPIC: 300, LEGENDARY: 500, CELESTIAL: 800 };

/** Every cosmetic's rarity, from catalog.json (written from the mod's Cosmetic enum by tools/catalog/sync.js). */
const CATALOG = require('./catalog.json').items;
const RARITY = Object.fromEntries(CATALOG.map((item) => [item.id, item.rarity]));

/**
 * Earned cosmetics: id -> how you get it (the catalog's "earned" text). They are never for sale and never
 * given by a purchase; the server alone decides who has them (see AWARDS).
 */
const EARNED = Object.fromEntries(CATALOG.filter((item) => item.earned).map((item) => [item.id, item.earned]));

/** Shop item id -> price in Stardust. */
const PRICES = Object.fromEntries(Object.entries(RARITY).filter(([id, r]) => r in RARITY_PRICE && !(id in EARNED)).map(([id, r]) => [id, RARITY_PRICE[r]]));

/** How many accounts get the First 100 cape: the first ones that ever signed in to Stellar Social. */
const FIRST_PLAYERS = 100;

/**
 * Who has each earned cosmetic, and the note shown with it. An earned cosmetic without a rule here belongs
 * to nobody.
 * FIRST_100 follows the account's join number (store.js gives each account one, once, for good), so it can't
 * be handed out again or won by reconnecting. STELLAR_TESTER is written to the account when it signs in
 * during testing (see `award`), and stays after testing ends.
 */
const AWARDS = {
  FIRST_100: {
    has: (u) => Number.isInteger(u.joined) && u.joined >= 1 && u.joined <= FIRST_PLAYERS,
    note: (u) => `#${u.joined} of ${FIRST_PLAYERS}`,
  },
  STELLAR_TESTER: {
    has: (u) => Array.isArray(u.awards) && u.awards.includes('STELLAR_TESTER'),
  },
  /** For players who support Stellar by buying Stardust (written to the account with `award` when that exists). */
  SUPPORTER: {
    has: (u) => Array.isArray(u.awards) && u.awards.includes('SUPPORTER'),
  },
  /** For linking a Discord account to Stellar (/link in the Stellar Discord). */
  DISCORD_LINKED: {
    has: (u) => Array.isArray(u.awards) && u.awards.includes('DISCORD_LINKED'),
  },
};

const isEarned = (id) => id in EARNED;

/** Whether this account has an earned cosmetic. */
function hasEarned(u, id) {
  return !!u && id in EARNED && id in AWARDS && AWARDS[id].has(u);
}

/** Writes a stored award to the account (once). Returns true when it's new. */
function award(u, id) {
  if (!(id in EARNED) || !(id in AWARDS)) return false;
  if (!Array.isArray(u.awards)) u.awards = [];
  if (u.awards.includes(id)) return false;
  u.awards.push(id);
  return true;
}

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
  // Earned cosmetics go by their own rule: nobody gets them for being a founder, free or by paying.
  if (id in EARNED) return hasEarned(u, id);
  if (!(id in PRICES)) return false;
  return founder || PRICES[id] === 0 || wallet(u).owned.includes(id);
}

/** Buys an item. Returns {ok} or {error}. */
function buy(u, id, founder) {
  if (id in EARNED) return { error: "That can't be bought. It's earned." };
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
  const earned = {};
  for (const id of Object.keys(EARNED)) {
    if (!hasEarned(u, id)) continue;
    earned[id] = AWARDS[id].note ? { note: AWARDS[id].note(u) } : {};
  }
  return {
    t: 'wallet',
    stardust: w.stardust,
    owned: Object.keys(PRICES).filter((id) => owns(u, id, founder)).concat(Object.keys(earned)),
    /** Earned cosmetics this account has: id -> {note}, e.g. FIRST_100: {note: "#7 of 100"}. */
    earned,
    /** This account's join number: 1 for the first account that ever signed in. */
    joined: Number.isInteger(u.joined) ? u.joined : null,
    prices: PRICES,
    earnedToday: w.earnedDay === today ? w.earnedToday : 0,
    dailyCap: EARN.dailyCap,
    perMinute: EARN.perMinute,
    streak: w.lastDay === today || w.lastDay === day(now - 86400000) ? w.streak : 0,
    claimedToday: w.lastDay === today,
  };
}

module.exports = { PRICES, EARN, RARITY_PRICE, EARNED, FIRST_PLAYERS, claimDaily, earnMinute, owns, buy, view, grant, day, isEarned, hasEarned, award };
