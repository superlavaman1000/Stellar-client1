// Browse > PvP Styles icons as the real Minecraft items (a netherite sword for Sword, a golden apple for UHC...).
// The launcher ships no Mojang textures: they come from the player's own game, the client jar the launcher
// downloaded into its versions folder. The first time, the few item textures are read out of that jar, made
// into 16x16 icons (a splash potion gets its red healing tint, the grass block is drawn as a small cube) and
// cached under <launcher folder>/cache/pvp-icons. Until a game has been installed there is nothing to read,
// and the window keeps its own drawn icons.
const fs = require('fs');
const path = require('path');

const TEX = 'assets/minecraft/textures/';
/** style id -> the texture(s) its icon is made of, in the order tried (a later one only when the first is missing). */
const SOURCES = {
  crystal: [{ item: 'end_crystal' }],
  sword: [{ item: 'netherite_sword' }],
  axe: [{ item: 'netherite_axe' }],
  mace: [{ item: 'mace' }],
  spear: [{ item: 'netherite_spear' }, { item: 'trident' }],
  pot: [{ potion: 'splash_potion', tint: [0xf8, 0x24, 0x23] }],
  nethpot: [{ item: 'netherite_chestplate' }],
  uhc: [{ item: 'golden_apple' }],
  smp: [{ cube: ['grass_block_top', 'grass_block_side'], tint: [0x7c, 0xbd, 0x6b] }],
  cart: [{ item: 'tnt_minecart' }],
  hypixel: [{ item: 'diamond_sword' }],
  general: [{ item: 'totem_of_undying' }],
};
/** Bumped when the icons are made differently, so old cached ones are made again. */
const CACHE_VERSION = 1;

/** The texture entries a source needs inside the client jar. */
function entriesOf(src) {
  if (src.item) return [`${TEX}item/${src.item}.png`];
  if (src.potion) return [`${TEX}item/${src.potion}.png`, `${TEX}item/potion_overlay.png`];
  if (src.cube) return src.cube.map((b) => `${TEX}block/${b}.png`);
  return [];
}

/** Version folders newest first ("26.3" before "26.2", "1.21.10" before "1.21.9"); only names that look like versions. */
function newestFirst(ids) {
  const parts = (id) => id.split(/[.\-]/).map((p) => (/^\d+$/.test(p) ? Number(p) : p));
  return ids
    .filter((id) => /^[0-9A-Za-z][0-9A-Za-z.\-_+ ]{0,63}$/.test(id))
    .sort((a, b) => {
      const pa = parts(a);
      const pb = parts(b);
      for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
        const x = pa[i] ?? -1;
        const y = pb[i] ?? -1;
        if (x === y) continue;
        if (typeof x === 'number' && typeof y === 'number') return y - x;
        return String(y).localeCompare(String(x));
      }
      return 0;
    });
}

/** The newest installed client jar that has the item textures, or null. */
function findClientJar(versionsDir, AdmZip = require('adm-zip')) {
  let ids = [];
  try {
    ids = fs.readdirSync(versionsDir);
  } catch {
    return null;
  }
  for (const id of newestFirst(ids)) {
    const jar = path.join(versionsDir, id, `${id}.jar`);
    if (!fs.existsSync(jar)) continue;
    try {
      if (new AdmZip(jar).getEntry(`${TEX}item/netherite_sword.png`)) return jar;
    } catch {
      // unreadable: try the next one
    }
  }
  return null;
}

// ---- drawing, on raw 4-bytes-per-pixel bitmaps (Electron's nativeImage gives BGRA on Windows, RGBA elsewhere) ----

const red = process.platform === 'win32' || process.platform === 'darwin' ? 2 : 0;
const blue = 2 - red;

/** A pixel of a w x h bitmap as [r,g,b,a]. */
function px(bmp, w, x, y) {
  const i = (y * w + x) * 4;
  return [bmp[i + red], bmp[i + 1], bmp[i + blue], bmp[i + 3]];
}
function put(out, w, x, y, [r, g, b, a]) {
  const i = (y * w + x) * 4;
  // straight alpha over what's there
  const da = out[i + 3] / 255;
  const sa = a / 255;
  const oa = sa + da * (1 - sa);
  if (oa <= 0) return;
  const mix = (s, d) => Math.round((s * sa + d * da * (1 - sa)) / oa);
  out[i + red] = mix(r, out[i + red]);
  out[i + 1] = mix(g, out[i + 1]);
  out[i + blue] = mix(b, out[i + blue]);
  out[i + 3] = Math.round(oa * 255);
}
const tinted = ([r, g, b, a], t, k = 1) => [Math.round((r * t[0] * k) / 255), Math.round((g * t[1] * k) / 255), Math.round((b * t[2] * k) / 255), a];

/** A splash potion: the overlay in the potion's colour, the bottle over it. Both 16x16. */
function drawPotion(bottle, overlay, tint) {
  const out = Buffer.alloc(16 * 16 * 4);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) put(out, 16, x, y, tinted(px(overlay, 16, x, y), tint));
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) put(out, 16, x, y, px(bottle, 16, x, y));
  return out;
}

/** A small block seen from above at an angle (32x32): the top tinted, the two sides shaded. Textures are 16x16. */
function drawCube(top, side, tint) {
  const W = 32;
  const out = Buffer.alloc(W * W * 4);
  const tex = (bmp, s, t) => px(bmp, 16, Math.min(15, Math.max(0, Math.floor(s * 16))), Math.min(15, Math.max(0, Math.floor(t * 16))));
  const inside = (v) => v >= 0 && v < 1;
  for (let y = 0; y < W; y++) {
    for (let x = 0; x < W; x++) {
      const cx = x + 0.5;
      const cy = y + 0.5;
      // top: a diamond from (16,0); right edge (16,8), left edge (-16,8)
      const s = ((cx - 16) / 16 + cy / 8) / 2;
      const t = (cy / 8 - (cx - 16) / 16) / 2;
      if (inside(s) && inside(t)) {
        put(out, W, x, y, tinted(tex(top, s, t), tint));
        continue;
      }
      if (cx < 16) {
        const u = cx / 16;
        const v = (cy - 8 - 8 * u) / 16;
        if (inside(u) && inside(v)) put(out, W, x, y, tinted(tex(side, u, v), [255, 255, 255], 0.82));
      } else {
        const u = (cx - 16) / 16;
        const v = (cy - 16 + 8 * u) / 16;
        if (inside(u) && inside(v)) put(out, W, x, y, tinted(tex(side, u, v), [255, 255, 255], 0.62));
      }
    }
  }
  return out;
}

/**
 * The icons as data: URLs, id -> url, for every style it could make. Reads the cache first; makes the
 * missing ones from the newest installed client jar. nativeImage is Electron's (passed in, so tests can
 * leave it out and get only what's cached).
 */
function load({ versionsDir, cacheDir, nativeImage, AdmZip = require('adm-zip') }) {
  const out = {};
  const dir = path.join(cacheDir, `v${CACHE_VERSION}`);
  const missing = [];
  for (const id of Object.keys(SOURCES)) {
    try {
      out[id] = `data:image/png;base64,${fs.readFileSync(path.join(dir, `${id}.png`)).toString('base64')}`;
    } catch {
      missing.push(id);
    }
  }
  if (!missing.length || !nativeImage) return out;
  const jarPath = findClientJar(versionsDir, AdmZip);
  if (!jarPath) return out;
  let zip;
  try {
    zip = new AdmZip(jarPath);
  } catch {
    return out;
  }
  const bitmap = (entry) => {
    const e = zip.getEntry(entry);
    if (!e) return null;
    const img = nativeImage.createFromBuffer(e.getData());
    const { width, height } = img.getSize();
    if (width !== 16 || height < 16) return null;
    // Animated textures are a strip of frames: the first frame.
    return img.toBitmap().subarray(0, 16 * 16 * 4);
  };
  for (const id of missing) {
    for (const src of SOURCES[id]) {
      try {
        const maps = entriesOf(src).map(bitmap);
        if (maps.some((m) => !m)) continue;
        let raw;
        let size = 16;
        if (src.item) raw = maps[0];
        else if (src.potion) raw = drawPotion(maps[0], maps[1], src.tint);
        else if (src.cube) {
          raw = drawCube(maps[0], maps[1], src.tint);
          size = 32;
        }
        const png = nativeImage.createFromBitmap(Buffer.from(raw), { width: size, height: size }).toPNG();
        fs.mkdirSync(dir, { recursive: true });
        fs.writeFileSync(path.join(dir, `${id}.png`), png);
        out[id] = `data:image/png;base64,${png.toString('base64')}`;
        break;
      } catch {
        // this source didn't work: try the next, else the window keeps its drawn icon
      }
    }
  }
  return out;
}

module.exports = { SOURCES, entriesOf, newestFirst, findClientJar, drawPotion, drawCube, load };
