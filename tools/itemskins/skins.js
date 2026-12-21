'use strict';
// The weapon and tool skins: each is a 3D box model (painted per face) or a 16 x 16 sprite, made from code so
// it can be changed and rebuilt (node tools/itemskins/build.js). Models are designed upright, the weapon's axis
// along y through x = z = 8 (s = y - 8 runs from the pommel at about -10.6 to the tip at +10.6; lx = x - 8 is
// across the blade, + to the right; lz = z - 8 is its thickness, + towards the viewer), and turned onto the
// diagonal like vanilla's handheld items. One part of each skin (its gem) is grey and takes the colour of the
// item's tier in game (wood, stone, copper, iron, gold, diamond, netherite), so you can still tell them apart.
const E = require('./engine');
const { hex, mix, shade, ramp, add, withAlpha, fbm, noise, hash, voronoi, BoxModel } = E;

const TAU = Math.PI * 2;
const CLEAR = 0;

/** A box centred on the weapon's axis: s0..s1 along it, hw half width, hd half depth, shifted by cx across. */
function seg(m, s0, s1, hw, hd, o, cx = 0, cz = 0) {
  return m.box([8 + cx - hw, 8 + s0, 8 + cz - hd], [8 + cx + hw, 8 + s1, 8 + cz + hd], o);
}
/** The same box and its mirror image across the axis. */
function pair(m, x0, x1, s0, s1, hd, o) {
  m.box([8 + x0, 8 + s0, 8 - hd], [8 + x1, 8 + s1, 8 + hd], o);
  m.box([8 - x1, 8 + s0, 8 - hd], [8 - x0, 8 + s1, 8 + hd], o);
}
/** A flat glowing sheet just in front of and behind a box (its south and north faces only), for emissive detail. */
function overlay(m, s0, s1, hw, hd, paint, cx = 0, gap = 0.05) {
  m.box([8 + cx - hw, 8 + s0, 8 + hd + gap], [8 + cx + hw, 8 + s1, 8 + hd + gap], { paint, emit: 15, faces: ['south'] });
  m.box([8 + cx - hw, 8 + s0, 8 - hd - gap], [8 + cx + hw, 8 + s1, 8 - hd - gap], { paint, emit: 15, faces: ['north'] });
}
const L = (x) => x - 8; // lateral
const S = (y) => y - 8; // along

/** Lit metal: a base colour with a soft highlight along the face and darker edges. */
function metal(base, face, k = 0) {
  const lift = face === 'up' ? 1.12 : face === 'down' ? 0.7 : face === 'east' || face === 'west' ? 0.86 : 1;
  return shade(base, lift * (1 + k));
}

/** A faint tier gem: grey, lighter in its middle (tinted in game). */
function gem(x, y, z, face) {
  const d = Math.min(1, Math.hypot(L(x), S(y) % 1 - 0.5, (z - 8) * 0.6) * 0.9);
  const g = mix(hex('#ffffff'), hex('#8a8a8a'), d);
  return face === 'down' || face === 'west' ? shade(g, 0.8) : g;
}

// ================================================================ swords

function starforged() {
  const m = new BoxModel({ frames: 16, frametime: 2, density: 4 });
  const space = (x, y, z, f, t) => {
    const s = S(y), l = L(x);
    const n = fbm(l * 0.9 + 3, s * 0.35 - t * 0.6, 11, 4);
    const n2 = fbm(l * 1.3 - 5, s * 0.5 + t * 0.4, 23, 3);
    let c = ramp([hex('#060a24'), hex('#0e1650'), hex('#2a1468'), hex('#3c1a7a')], (s + 3) / 12);
    c = add(c, hex('#ff4fd8'), Math.max(0, n - 0.55) * 0.9);
    c = add(c, hex('#3fd0ff'), Math.max(0, n2 - 0.58) * 0.8);
    return f === 'east' || f === 'west' ? shade(c, 0.85) : c;
  };
  // the starlight: drifting stars, a bright fuller line and glowing edges, all on the glowing sheets
  const stars = (x, y, z, f, t) => {
    const s = S(y), l = L(x);
    const edge = 0.95 - Math.abs(l);
    if (edge < 0.18) return mix(hex('#7df9ff'), hex('#e8ffff'), Math.max(0, 0.18 - edge) * 4);
    if (Math.abs(l) < 0.09 && s > -2.6 && s < 8) return withAlpha(hex('#a8f4ff'), 255);
    const sv = s * 2.2 - t * 2; // two cells drift up the blade per loop
    const ci = Math.floor(sv), cl = Math.floor((l + 1) * 3.2);
    const h = hash(ci, cl, 0, 7);
    if (h < 0.6) return CLEAR;
    const cx = (cl + 0.5) / 3.2 - 1 + (hash(ci, cl, 1, 7) - 0.5) * 0.18, cy = (ci + 0.5 + (hash(ci, cl, 2, 7) - 0.5) * 0.5 + t * 2) / 2.2;
    const d = Math.hypot(l - cx, (s - cy) * 1.2);
    const tw = 0.55 + 0.45 * Math.sin(TAU * (t * 2 + hash(ci, cl, 3, 7)));
    if (d < 0.08 + 0.05 * tw) return mix(hex('#bfe8ff'), hex('#ffffff'), tw);
    if (h > 0.9 && d < 0.2 * tw && (Math.abs(l - cx) < 0.04 || Math.abs(s - cy) < 0.04)) return withAlpha(hex('#9fdcff'), 255);
    return CLEAR;
  };
  const silver = (x, y, z, f) => {
    const s = S(y), l = L(x);
    let c = mix(hex('#eef3ff'), hex('#8e9ac8'), Math.min(1, Math.abs(l) / 3.8 + (f === 'down' ? 0.4 : 0)));
    if (Math.abs(s + 3.4) < 0.1 && f !== 'up' && f !== 'down') c = hex('#55e6ff'); // the inlay line
    return metal(c, f);
  };
  // blade (core, tip steps) and its glowing sheets
  seg(m, -2.8, 8.4, 0.95, 0.38, { paint: space });
  seg(m, 8.4, 9.6, 0.62, 0.3, { paint: space });
  seg(m, 9.6, 10.5, 0.3, 0.22, { paint: (x, y, z, f, t) => mix(hex('#7df9ff'), hex('#ffffff'), 0.5), emit: 15 });
  overlay(m, -2.8, 8.4, 0.95, 0.38, stars);
  overlay(m, 8.4, 9.6, 0.62, 0.3, (x, y, z, f, t) => (Math.abs(L(x)) > 0.42 || (Math.abs(L(x)) < 0.09) ? hex('#a8f8ff') : stars(x, y, z, f, t)));
  // the blade's two edges glow along their length
  pair(m, 0.95, 1.12, -2.6, 8.4, 0.2, { paint: () => hex('#8cf7ff'), emit: 15 });
  // crescent guard
  seg(m, -4.0, -2.8, 1.7, 0.7, { paint: silver });
  pair(m, 1.7, 3.0, -3.7, -2.7, 0.55, { paint: silver });
  pair(m, 3.0, 3.7, -3.1, -1.7, 0.45, { paint: silver });
  pair(m, 3.25, 3.65, -1.7, -1.2, 0.3, { paint: () => hex('#8cf7ff'), emit: 15 });
  seg(m, -3.85, -2.95, 0.45, 0.82, { paint: gem, tint: true });
  // grip: midnight leather wound with silver wire
  seg(m, -8.6, -4.0, 0.55, 0.55, {
    paint: (x, y, z, f) => {
      const w = (S(y) * 1.6 + (f === 'east' || f === 'west' ? z - 8 : L(x)) * 1.6) % 1;
      const c = (w + 1) % 1 < 0.22 ? hex('#c9d4f5') : mix(hex('#1b2150'), hex('#2a3270'), noise(L(x) * 4, S(y) * 4, 3));
      return metal(c, f);
    },
  });
  // pommel
  seg(m, -9.2, -8.6, 0.85, 0.85, { paint: silver });
  seg(m, -10.25, -9.2, 0.62, 0.62, { paint: gem, tint: true });
  seg(m, -10.6, -10.25, 0.3, 0.3, { paint: silver });
  return m;
}

function emberfang() {
  const m = new BoxModel({ frames: 16, frametime: 2, density: 4 });
  const crack = (l, s) => {
    const [d1, d2] = voronoi(l * 1.5 + 4, s * 0.75, 5);
    return d2 - d1;
  };
  const obsidian = (x, y, z, f) => {
    const s = S(y), l = L(x);
    let c = mix(hex('#120d18'), hex('#2a1c34'), fbm(l * 2 + 1, s * 0.8, 9, 3));
    if (crack(l, s) < 0.12) c = mix(hex('#5a1408'), c, crack(l, s) / 0.12);
    // a gloss streak along the flat
    if (Math.abs(l + 0.45) < 0.12 && f !== 'east' && f !== 'west') c = add(c, hex('#6a5a88'), 0.35);
    return f === 'east' || f === 'west' ? mix(hex('#ff7a1a'), hex('#8a1c06'), Math.abs(Math.sin(s * 1.3))) : c;
  };
  const lava = (x, y, z, f, t) => {
    const s = S(y), l = L(x);
    const c = crack(l, s);
    if (c > 0.075) return CLEAR;
    const flow = 0.55 + 0.45 * Math.sin(TAU * (t - s / 5));
    const core = 1 - c / 0.075;
    return ramp([hex('#9a1e04'), hex('#ff5a0a'), hex('#ffb32a'), hex('#fff0b0')], core * 0.6 + flow * 0.4);
  };
  const gold = (x, y, z, f) => {
    const s = S(y), l = L(x);
    const c = mix(hex('#ffd36a'), hex('#a8580e'), Math.min(1, Math.abs(l) / 3.4 + (s + 4) * 0.1));
    return metal(c, f);
  };
  seg(m, -2.8, 8.0, 1.3, 0.45, { paint: obsidian });
  seg(m, 8.0, 9.4, 0.85, 0.36, { paint: obsidian });
  seg(m, 9.4, 10.4, 0.38, 0.26, { paint: obsidian });
  overlay(m, -2.8, 8.0, 1.3, 0.45, lava);
  overlay(m, 8.0, 9.4, 0.85, 0.36, lava);
  // serrated back edge: fangs with glowing roots
  for (const s0 of [-1.4, 0.8, 3.0, 5.2]) {
    m.box([8 + 1.3, 8 + s0, 8 - 0.28], [8 + 1.85, 8 + s0 + 0.9, 8 + 0.28], { paint: obsidian });
    m.box([8 + 1.85, 8 + s0 + 0.3, 8 - 0.18], [8 + 2.2, 8 + s0 + 0.9, 8 + 0.18], { paint: () => hex('#ff8a2a'), emit: 12 });
  }
  // flame guard
  seg(m, -4.0, -2.8, 1.9, 0.75, { paint: gold });
  pair(m, 1.9, 2.7, -3.7, -1.6, 0.6, { paint: gold });
  pair(m, 2.7, 3.2, -2.6, -0.9, 0.45, { paint: gold });
  pair(m, 1.2, 1.7, -2.8, -2.0, 0.5, { paint: gold });
  pair(m, 2.8, 3.1, -0.9, -0.5, 0.3, { paint: () => hex('#ffb84a'), emit: 13 });
  seg(m, -3.85, -2.95, 0.5, 0.84, { paint: gem, tint: true });
  // grip: crimson leather and black cord
  seg(m, -8.4, -4.0, 0.56, 0.56, {
    paint: (x, y, z, f) => {
      const w = (S(y) * 1.4 + (f === 'east' || f === 'west' ? z - 8 : L(x)) * 1.4) % 1;
      return metal((w + 1) % 1 < 0.3 ? hex('#1a0c0c') : mix(hex('#5c1212'), hex('#7a1a16'), noise(L(x) * 5, S(y) * 5, 4)), f);
    },
  });
  seg(m, -9.0, -8.4, 0.9, 0.9, { paint: gold });
  seg(m, -10.1, -9.0, 0.6, 0.6, { paint: gem, tint: true });
  seg(m, -10.6, -10.1, 0.3, 0.3, { paint: gold });
  return m;
}

// ================================================================ axe

function runecleaver() {
  const m = new BoxModel({ frames: 12, frametime: 2, density: 4 });
  const wood = (x, y, z, f) => {
    const s = S(y), a = f === 'east' || f === 'west' ? z - 8 : L(x);
    const g = fbm(a * 6, s * 0.6, 13, 3);
    return metal(mix(hex('#2c1f1a'), hex('#4a3428'), g), f);
  };
  const bronze = (x, y, z, f) => metal(mix(hex('#e0a35a'), hex('#8a5426'), fbm(L(x) * 3, S(y) * 3, 2, 2)), f);
  const steel = (x, y, z, f) => {
    const s = S(y), l = L(x);
    let c = mix(hex('#6a7282'), hex('#3c4250'), fbm(l * 1.6, s * 1.6, 8, 3));
    if (l < -5.3) c = mix(hex('#e8eef8'), hex('#9aa6b8'), (l + 5.9) / 0.6); // the honed edge
    return metal(c, f);
  };
  const runes = (x, y, z, f, t) => {
    const s = S(y), l = L(x);
    // three glyphs down the blade, drawn from strokes on a 3 x 4 grid each
    const glyphs = [[[0, 0, 0, 3], [0, 1, 2, 0], [0, 2, 2, 3]], [[1, 0, 1, 3], [0, 1, 2, 2], [0, 2, 2, 1]], [[0, 0, 2, 3], [2, 0, 0, 3], [0, 3, 2, 3]]];
    const gx = (-l - 1.4) / 0.38, gy = (8.4 - s) / 0.38; // glyph grid (x 0..2 across a glyph, y down)
    for (let i = 0; i < 3; i++) {
      const ox = i === 1 ? 4.2 : 0.4, oy = i * 1.9 + (i === 1 ? 0.9 : 0) + 0.6;
      const px = gx - ox, py = gy - oy;
      if (px < -0.5 || px > 2.5 || py < -0.5 || py > 3.5) continue;
      for (const [x0, y0, x1, y1] of glyphs[i]) {
        const vx = x1 - x0, vy = y1 - y0, len2 = vx * vx + vy * vy || 1;
        const k = Math.max(0, Math.min(1, ((px - x0) * vx + (py - y0) * vy) / len2));
        if (Math.hypot(px - x0 - vx * k, py - y0 - vy * k) < 0.5) {
          const pulse = 0.5 + 0.5 * Math.sin(TAU * (t - i / 3));
          return mix(hex('#2a7cff'), hex('#b8f2ff'), pulse);
        }
      }
    }
    return CLEAR;
  };
  // haft and bands
  seg(m, -10.0, 8.6, 0.55, 0.55, { paint: wood });
  for (const s of [-6.2, -1.6, 3.2]) seg(m, s, s + 0.55, 0.66, 0.66, { paint: bronze });
  seg(m, -10.6, -9.9, 0.72, 0.72, { paint: steel });
  // head: socket, bearded blade on the left, back spike on the right, top spike
  seg(m, 4.6, 8.4, 1.0, 0.82, { paint: steel });
  m.box([8 - 4.4, 8 + 4.9, 8 - 0.36], [8 - 1.0, 8 + 8.0, 8 + 0.36], { paint: steel });
  m.box([8 - 5.3, 8 + 3.9, 8 - 0.3], [8 - 4.4, 8 + 8.9, 8 + 0.3], { paint: steel });
  m.box([8 - 5.9, 8 + 3.4, 8 - 0.18], [8 - 5.3, 8 + 9.4, 8 + 0.18], { paint: steel });
  m.box([8 - 4.4, 8 + 4.2, 8 - 0.3], [8 - 3.2, 8 + 4.9, 8 + 0.3], { paint: steel });
  overlay(m, 3.4, 9.4, 2.45, 0.36, runes, -3.45, 0.06);
  m.box([8 + 1.0, 8 + 5.8, 8 - 0.45], [8 + 2.5, 8 + 7.2, 8 + 0.45], { paint: steel });
  m.box([8 + 2.5, 8 + 6.1, 8 - 0.3], [8 + 3.3, 8 + 6.9, 8 + 0.3], { paint: steel });
  seg(m, 8.4, 9.6, 0.34, 0.34, { paint: steel });
  seg(m, 6.0, 6.9, 0.42, 0.96, { paint: gem, tint: true });
  return m;
}

// ================================================================ pickaxe

function geodeBreaker() {
  const m = new BoxModel({ frames: 12, frametime: 3, density: 4 });
  const wood = (x, y, z, f) => {
    const a = f === 'east' || f === 'west' ? z - 8 : L(x);
    return metal(mix(hex('#2a201c'), hex('#43322a'), fbm(a * 6, S(y) * 0.6, 21, 3)), f);
  };
  const wrap = (x, y, z, f) => {
    const w = (S(y) * 1.5 + (f === 'east' || f === 'west' ? z - 8 : L(x)) * 1.5) % 1;
    return metal((w + 1) % 1 < 0.25 ? hex('#2a1448') : hex('#6b3fa8'), f);
  };
  const stone = (x, y, z, f) => {
    const [d1, d2] = voronoi(L(x) * 1.4, S(y) * 1.4 + (z - 8), 31);
    const c = mix(hex('#625e70'), hex('#3a3644'), Math.min(1, d1));
    return metal(d2 - d1 < 0.06 ? hex('#1c1a22') : c, f);
  };
  const crystal = (x, y, z, f, t) => {
    const s = S(y), l = L(x);
    const facet = f === 'up' ? 0.25 : f === 'east' ? 0.1 : f === 'west' ? 0.55 : f === 'south' ? 0.3 : 0.6;
    let c = ramp([hex('#f1dcff'), hex('#c58cff'), hex('#8a4fe0'), hex('#4b1f96')], facet + fbm(l * 3, s * 3, 41, 2) * 0.35);
    const sp = hash(Math.floor(l * 5), Math.floor(s * 5), Math.floor((z - 8) * 5), 3);
    if (sp > 0.93 && Math.sin(TAU * (t + sp * 7)) > 0.6) c = hex('#ffffff');
    return c;
  };
  // haft, grip wrap, butt
  seg(m, -10.2, 6.6, 0.5, 0.5, { paint: wood });
  seg(m, -9.6, -5.4, 0.6, 0.6, { paint: wrap });
  seg(m, -10.6, -10.0, 0.66, 0.66, { paint: stone });
  // head: a stone bar that curves down to crystal points at both ends
  seg(m, 5.6, 7.8, 1.05, 0.82, { paint: stone });
  pair(m, 1.05, 3.4, 5.9, 7.3, 0.62, { paint: stone });
  pair(m, 3.4, 4.7, 5.1, 6.7, 0.52, { paint: stone });
  pair(m, 4.7, 5.3, 4.3, 5.8, 0.42, { paint: crystal, emit: 6 });
  pair(m, 5.0, 5.5, 3.2, 4.3, 0.32, { paint: crystal, emit: 6 });
  pair(m, 5.15, 5.45, 2.6, 3.2, 0.2, { paint: crystal, emit: 6 });
  // crystal clusters growing from the top of the bar
  const cl = [[1.4, 0.38, 7.3, 8.6, 0.38], [2.3, 0.3, 7.3, 8.2, 0.3], [3.1, 0.34, 6.7, 7.9, 0.34], [3.9, 0.26, 6.6, 7.5, 0.26], [0.0, 0.42, 7.8, 9.1, 0.42]];
  for (const [cx, hw, s0, s1, hd] of cl) {
    seg(m, s0, s1, hw, hd, { paint: crystal, emit: 6 }, cx);
    if (cx) seg(m, s0 + 0.15, s1 - 0.25, hw * 0.9, hd, { paint: crystal, emit: 6 }, -cx - 0.1);
    seg(m, s1, s1 + 0.4, hw * 0.5, hd * 0.5, { paint: crystal, emit: 6 }, cx);
  }
  seg(m, 6.1, 7.0, 0.42, 0.95, { paint: gem, tint: true });
  return m;
}

// ================================================================ mace

function thunderhead() {
  const m = new BoxModel({ frames: 16, frametime: 2, density: 4, display: 'mace' });
  const steel = (x, y, z, f) => metal(mix(hex('#4a5060'), hex('#2a2e38'), fbm(L(x) * 2, S(y) * 2, 6, 2)), f);
  const gold = (x, y, z, f) => metal(mix(hex('#ffe08a'), hex('#b07a1e'), fbm(L(x) * 3, S(y) * 3, 4, 2)), f);
  const storm = (x, y, z, f) => {
    const u = f === 'east' || f === 'west' ? z - 8 : L(x), v = f === 'up' || f === 'down' ? z - 8 : S(y);
    const n = fbm(u * 0.8 + 7, v * 0.8, 51, 4);
    return metal(ramp([hex('#2a3146'), hex('#4b5874'), hex('#8796b8'), hex('#c8d2ea')], n * 1.1 - 0.1), f);
  };
  // lightning: bright forks that flash, a different fork lit every few frames
  const bolts = (x, y, z, f, t) => {
    const u = f === 'east' || f === 'west' ? z - 8 : L(x), v = f === 'up' || f === 'down' ? z - 8 : S(y);
    const fi = FACE_SEED[f];
    const [d1, d2] = voronoi(u * 0.9 + fi * 3.1, v * 0.9, 60 + fi);
    if (d2 - d1 > 0.07) return CLEAR;
    const cell = Math.floor((u * 0.9 + fi * 3.1) * 0.5) + Math.floor(v * 0.45) * 3;
    const ph = (t * 4 + hash(cell, fi, 0, 9)) % 1;
    const flash = ph < 0.18 ? 1 : ph < 0.32 ? 0.45 : 0;
    if (flash === 0) return d2 - d1 < 0.025 ? withAlpha(hex('#3a5a9a'), 255) : CLEAR;
    return mix(hex('#7ab8ff'), hex('#f4fbff'), flash);
  };
  // handle, grip, pommel
  seg(m, -10.0, 2.0, 0.55, 0.55, { paint: steel });
  seg(m, -9.4, -5.0, 0.62, 0.62, {
    paint: (x, y, z, f) => {
      const w = (S(y) * 1.5 + (f === 'east' || f === 'west' ? z - 8 : L(x)) * 1.5) % 1;
      return metal((w + 1) % 1 < 0.25 ? hex('#ffd36a') : hex('#1e2a4a'), f);
    },
  });
  for (const s of [-3.6, -1.4]) seg(m, s, s + 0.45, 0.68, 0.68, { paint: gold });
  seg(m, -10.6, -9.8, 0.85, 0.85, { paint: gold });
  // the head: a storm-stone core with four flanges, a gold collar and cap, lightning across it
  seg(m, 1.5, 2.4, 1.35, 1.35, { paint: gold });
  seg(m, 2.4, 7.6, 2.2, 2.2, { paint: storm });
  seg(m, 7.6, 8.5, 1.4, 1.4, { paint: gold });
  seg(m, 8.5, 9.0, 0.6, 0.6, { paint: gold });
  pair(m, 2.2, 3.4, 3.4, 6.6, 0.5, { paint: storm });
  m.box([8 - 0.5, 8 + 3.4, 8 + 2.2], [8 + 0.5, 8 + 6.6, 8 + 3.4], { paint: storm });
  m.box([8 - 0.5, 8 + 3.4, 8 - 3.4], [8 + 0.5, 8 + 6.6, 8 - 2.2], { paint: storm });
  m.box([8 - 2.26, 8 + 2.34, 8 - 2.26], [8 + 2.26, 8 + 7.66, 8 + 2.26], { paint: bolts, emit: 15 });
  seg(m, 4.5, 5.5, 0.4, 0.12, { paint: gem, tint: true }, 0, 3.52);
  return m;
}
const FACE_SEED = { north: 0, south: 1, east: 2, west: 3, up: 4, down: 5 };

// ================================================================ sprites (16 x 16, like vanilla's)

// Sprites are drawn in diagonal coordinates: a runs along the item from the bottom-left corner (0) to the
// top-right one (30), b across it (0 on the diagonal, negative towards the top-left). Pixel (x, y) has
// a = x + 15 - y and b = x + y - 15 (a and b are both odd or both even).
function drawAB(fn) {
  const px = new Array(256).fill(0);
  for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) px[y * 16 + x] = (fn(x + 15 - y, x + y - 15, x, y) || 0) >>> 0;
  return { w: 16, h: 16, px };
}

/** Frostbite: a blade of clear ice with frost crystals, a light that runs up it, and a frozen guard. */
function frostbite() {
  const O = hex('#0f2a46'), O2 = hex('#0a1c30');
  const spikes = new Map([['17,-3', 1], ['18,-4', 2], ['23,-3', 1], ['24,-4', 2], ['14,3', 1], ['15,4', 2], ['20,3', 1], ['21,4', 2], ['26,3', 1]]);
  const art = (t) => drawAB((a, b) => {
    // pommel crystal
    if (a <= 2) return Math.abs(b) <= 2 - (a === 0 ? 1 : 0) ? (b < 0 ? hex('#dff8ff') : b === 0 ? hex('#8fdcf5') : O) : 0;
    // grip: wound dark blue and steel
    if (a <= 8) return Math.abs(b) <= 1 ? (b === -1 ? hex('#5d7396') : (a % 3 === 0 ? hex('#a9c3e0') : b === 1 ? hex('#1c2a48') : hex('#2f4168'))) : 0;
    // guard: a frozen bar ending in crystals
    if (a <= 11) {
      if (Math.abs(b) > 5) return 0;
      if (Math.abs(b) >= 4) return a === 10 || a === 11 ? (b < 0 ? hex('#e8fbff') : hex('#9fe6ff')) : 0;
      return a === 9 ? O : b < 0 ? hex('#cfe9fb') : a === 11 ? hex('#7f9fc4') : hex('#a8c6e6');
    }
    // the blade, with frost crystals jutting off both edges
    const sp = spikes.get(a + ',' + b);
    if (sp) return sp === 2 ? hex('#f4feff') : hex('#bff3ff');
    if (a > 30 || Math.abs(b) > (a >= 29 ? 30 - a : 2)) return 0;
    if (b === -2 || (a >= 29 && b < 0)) return O;
    if (b === 2 || (a >= 29 && b > 0)) return O2;
    let c = b === -1 ? hex('#e9fdff') : b === 0 ? hex('#9fe4f7') : hex('#4fb3db');
    if (hash(a, b, 0, 5) > 0.8) c = mix(c, hex('#ffffff'), 0.5); // frost speckles
    // the light running up the blade
    const run = 12 + t * 26;
    const k = Math.max(0, 1 - Math.abs(a - run) / 2.2);
    return mix(c, hex('#ffffff'), k * 0.85);
  });
  const frames = [];
  for (let i = 0; i < 12; i++) frames.push(art(i / 12));
  // the gem: in the middle of the guard and in the pommel
  const gemPx = drawAB((a, b) => (a === 10 && b === 0) || (a === 11 && Math.abs(b) === 1) ? hex('#ffffff') : a === 1 && b === -1 ? hex('#dddddd') : 0);
  return { frames, frametime: 2, gem: gemPx };
}

/** Blossom Edge: a single-edged polished blade with a wavy temper line, blossom petals and a round gold guard. */
function blossom() {
  const art = drawAB((a, b) => {
    // pommel cap
    if (a <= 2) return Math.abs(b) <= 1 ? (a === 0 ? hex('#7a5418') : b < 0 ? hex('#ffe08a') : hex('#b8862a')) : 0;
    // grip: black wrap crossed with pink cord
    if (a <= 8) {
      if (Math.abs(b) > 1) return 0;
      return (a + b + 8) % 4 === 0 ? hex('#ff9ec4') : b === -1 ? hex('#3a3040') : hex('#18141c');
    }
    // round guard
    if (a <= 10) {
      if (Math.abs(b) > 3) return 0;
      if (Math.abs(b) === 3) return hex('#6a4410');
      return a === 9 ? hex('#5a3c10') : b < 0 ? hex('#ffd76a') : hex('#c8922c');
    }
    // the blade: dark spine on the top-left, white edge on the bottom-right
    if (a > 30 || b < -2 || b > (a >= 28 ? 30 - a : 2)) return 0;
    if (b === -2) return a >= 27 ? 0 : hex('#2a2e38');
    if (a === 30 || (a >= 28 && b === 30 - a)) return hex('#ffffff');
    // petals drifting by the guard
    const petals = { '12,0': '#ff7eb0', '13,-1': '#ffb6d2', '14,0': '#ff7eb0', '16,0': '#ffb6d2', '17,-1': '#ff7eb0', '19,1': '#ffb6d2' };
    if (petals[a + ',' + b]) return hex(petals[a + ',' + b]);
    if (b === 2) return hex('#f6f9ff');
    // the temper line: a white wave between steel and edge
    if (b === 1) return (a % 4 < 2) ? hex('#e8eef8') : hex('#aab4c4');
    return b === -1 ? hex('#7c8596') : hex('#cdd5e2');
  });
  const gemPx = drawAB((a, b) => (a === 10 && b === 0) || (a === 1 && Math.abs(b) === 1) ? hex('#ffffff') : 0);
  return { frames: [art], gem: gemPx };
}

/** Frontier Hatchet: a broad honed steel head on hickory, leather-wrapped under the head, with a brass rivet. */
function frontier() {
  const reach = { 16: -3, 17: -5, 18: -6, 19: -6, 20: -6, 21: -6, 22: -5, 23: -3 };
  const art = drawAB((a, b) => {
    // the head: blade widening to the top-left (edge honed bright), a short poll to the bottom-right
    if (a >= 16 && a <= 23) {
      const r = reach[a];
      if (b >= r && b <= -2) {
        if (b === r) return hex('#f4f8fc'); // honed edge
        if (b === r + 1) return hex('#c4ccd8');
        if (a === 16 || a === 23) return hex('#3a404a');
        return b === -2 ? hex('#5a6272') : (a + b) % 4 === 0 ? hex('#8a94a4') : hex('#a2acbb');
      }
      if (a >= 18 && a <= 21 && b >= -1 && b <= 3) {
        if (b === 3 || a === 18 || a === 21) return hex('#30353e');
        return b === -1 ? hex('#7a8494') : hex('#5c6674');
      }
    }
    // handle: hickory, with leather wrap below the head
    if (a >= 2 && a <= 22 && b >= -1 && b <= 1) {
      if (a >= 12 && a <= 15) return (a + b) % 2 === 0 ? hex('#8a5634') : b === 1 ? hex('#3e2210') : hex('#6a3e22');
      if (a === 2) return hex('#3a2414');
      return b === -1 ? hex('#d8a066') : b === 0 ? hex('#b07c46') : hex('#6e4622');
    }
    return 0;
  });
  const gemPx = drawAB((a, b) => (a === 19 && b === 1) || (a === 20 && b === 0) || (a === 20 && b === 2) ? hex('#ffffff') : 0);
  return { frames: [art], gem: gemPx };
}

/** Prospector: a brass pick with copper points on a banded ash handle. */
function prospector() {
  const art = drawAB((a, b) => {
    // the head: an arch across the top of the handle
    const crest = Math.round(23.4 - (b * b) / 9);
    if (Math.abs(b) <= 8 && a <= crest && a >= crest - 2) {
      const top = a === crest;
      if (Math.abs(b) >= 7) return top ? hex('#ffb38a') : hex('#b8542a'); // copper points
      return top ? hex('#ffe9a0') : a === crest - 1 ? hex('#e0b44a') : hex('#9a7426');
    }
    
    if (a >= 2 && a <= 21 && b >= -1 && b <= 1) {
      if (a === 6 || a === 7 || a === 17) return b <= 0 ? hex('#e0b44a') : hex('#8a6420'); // brass bands
      if (a === 2) return hex('#4a3220');
      return b === -1 ? hex('#d8b07a') : b === 0 ? hex('#b08852') : hex('#7a5a34');
    }
    return 0;
  });
  const gemPx = drawAB((a, b) => (a === 22 && b === 0) || (a === 21 && Math.abs(b) === 1) ? hex('#ffffff') : 0);
  return { frames: [art], gem: gemPx };
}

module.exports = { models: { starforged, emberfang, runecleaver, geodeBreaker, thunderhead }, sprites: { frostbite, blossom, frontier, prospector } };
