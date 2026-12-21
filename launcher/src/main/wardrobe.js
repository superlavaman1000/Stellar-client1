// What you're wearing, shared with the game: the same config/stellar/wardrobe.json the mod reads and writes
// ({ slot: COSMETIC_ID }), kept in every Stellar instance (the Stellar Client profile and your own instances with
// "Add Stellar" on), plus a launcher copy for before the instance
// exists. Whichever was changed last wins, so picking in game or in the launcher both stick.
const fs = require('fs');
const path = require('path');
const paths = require('./paths');
const instances = require('./instances');

const SLOTS = ['cape', 'hat', 'back', 'pet', 'aura', 'shield', 'sword', 'axe', 'pickaxe', 'mace', 'elytra', 'trim', 'sky'];
// The colour of a cosmetic armor trim (the game's TrimColor names); a choice, not an item.
const TRIM_COLORS = ['GOLD', 'SILVER', 'COPPER', 'RUBY', 'EMBER', 'EMERALD', 'AQUA', 'SAPPHIRE', 'AMETHYST', 'ROSE', 'ONYX', 'PEARL'];

const ownFile = () => path.join(paths.root(), 'wardrobe.json');
const fileOf = (id) => path.join(instances.dir(id), 'config', 'stellar', 'wardrobe.json');
const stellarInstances = () => instances.list().filter((i) => i.stellar || i.addStellar);

/** Keeps only known slots with an item id (upper-case letters, digits and underscores). */
function clean(equipped) {
  const out = {};
  if (!equipped || typeof equipped !== 'object') return out;
  for (const slot of SLOTS) {
    const id = equipped[slot];
    if (typeof id === 'string' && /^[A-Z0-9_]{1,40}$/.test(id)) out[slot] = id;
  }
  if (TRIM_COLORS.includes(equipped.trim_color)) out.trim_color = equipped.trim_color;
  return out;
}

function mtime(f) {
  try {
    return fs.statSync(f).mtimeMs;
  } catch {
    return -1;
  }
}

function read(f) {
  try {
    return clean(JSON.parse(fs.readFileSync(f, 'utf8')));
  } catch {
    return null;
  }
}

function write(f, outfit) {
  fs.mkdirSync(path.dirname(f), { recursive: true });
  fs.writeFileSync(f, JSON.stringify(outfit, null, 2));
}

/** The newest outfit file: a Stellar instance's or the launcher's own. */
function newest() {
  let best = null;
  let bestTime = -1;
  for (const f of [ownFile(), ...stellarInstances().map((i) => fileOf(i.id))]) {
    const t = mtime(f);
    if (t > bestTime) {
      bestTime = t;
      best = f;
    }
  }
  return best;
}

/** What you're wearing ({} if nothing yet). */
function get() {
  const f = newest();
  return (f && read(f)) || {};
}

/** Saves the outfit for the launcher and every Stellar instance; returns what was saved. */
function set(equipped) {
  const outfit = clean(equipped);
  write(ownFile(), outfit);
  for (const inst of stellarInstances()) write(fileOf(inst.id), outfit);
  return outfit;
}

/** Before a launch: give the instance the launcher's outfit if that's newer than its own. */
function seed(instanceId) {
  const own = ownFile();
  const target = fileOf(instanceId);
  if (mtime(own) <= mtime(target)) return;
  const outfit = read(own);
  if (outfit) write(target, outfit);
}

module.exports = { get, set, seed, clean };
