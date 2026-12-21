'use strict';
// The item skin generator's engine: colours, noise, painted textures, box models (written as Minecraft item
// models) and the shop pictures, drawn by a small software renderer that lays the textures on the boxes the
// way Minecraft does. Skins themselves are in skins.js; build.js writes the files.

// ---------------------------------------------------------------- colours (0xAARRGGBB numbers)

const A = (c) => (c >>> 24) & 255, R = (c) => (c >>> 16) & 255, G = (c) => (c >>> 8) & 255, B = (c) => c & 255;
const clamp = (v, lo = 0, hi = 255) => (v < lo ? lo : v > hi ? hi : v);
const argb = (a, r, g, b) => ((clamp(Math.round(a)) << 24) | (clamp(Math.round(r)) << 16) | (clamp(Math.round(g)) << 8) | clamp(Math.round(b))) >>> 0;
const hex = (s) => (0xff000000 | parseInt(s.replace('#', ''), 16)) >>> 0;
function mix(a, b, t) {
  t = t < 0 ? 0 : t > 1 ? 1 : t;
  return argb(A(a) + (A(b) - A(a)) * t, R(a) + (R(b) - R(a)) * t, G(a) + (G(b) - G(a)) * t, B(a) + (B(b) - B(a)) * t);
}
/** Lighter (k > 1) or darker (k < 1), keeping alpha. */
const shade = (c, k) => argb(A(c), R(c) * k, G(c) * k, B(c) * k);
const withAlpha = (c, a) => argb(a, R(c), G(c), B(c));
/** Adds light (additive blend of b at strength t). */
const add = (a, b, t) => argb(A(a), R(a) + R(b) * t, G(a) + G(b) * t, B(a) + B(b) * t);
/** A gradient through colour stops at even spacing, t in 0..1. */
function ramp(stops, t) {
  t = t < 0 ? 0 : t > 1 ? 1 : t;
  const p = t * (stops.length - 1), i = Math.min(stops.length - 2, Math.floor(p));
  return mix(stops[i], stops[i + 1], p - i);
}
/** Turns a colour grey (for parts tinted by the item's tier in the game). */
function grey(c) {
  const l = R(c) * 0.3 + G(c) * 0.59 + B(c) * 0.11;
  return argb(A(c), l, l, l);
}

// ---------------------------------------------------------------- noise

function hash(x, y, z = 0, seed = 0) {
  let h = (x * 374761393 + y * 668265263 + z * 2147483647 + seed * 144269504) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177);
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}
const smooth = (t) => t * t * (3 - 2 * t);
/** Value noise in 0..1, wrapping every `period` cells on x and y when period is given. */
function noise(x, y, seed = 0, period = 0) {
  const x0 = Math.floor(x), y0 = Math.floor(y), fx = smooth(x - x0), fy = smooth(y - y0);
  const w = (v) => (period ? ((v % period) + period) % period : v);
  const h = (ix, iy) => hash(w(ix), w(iy), 0, seed);
  const a = h(x0, y0), b = h(x0 + 1, y0), c = h(x0, y0 + 1), d = h(x0 + 1, y0 + 1);
  return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
}
function fbm(x, y, seed = 0, octaves = 4, period = 0) {
  let v = 0, amp = 0.5, f = 1, sum = 0;
  for (let i = 0; i < octaves; i++) {
    v += amp * noise(x * f, y * f, seed + i * 17, period ? period * f : 0);
    sum += amp;
    amp *= 0.5;
    f *= 2;
  }
  return v / sum;
}
/** Distance to the nearest and second nearest feature point (cells of size 1): for cracks and crystals. */
function voronoi(x, y, seed = 0) {
  const xi = Math.floor(x), yi = Math.floor(y);
  let d1 = 9, d2 = 9;
  for (let j = -1; j <= 1; j++) for (let i = -1; i <= 1; i++) {
    const cx = xi + i + hash(xi + i, yi + j, 1, seed), cy = yi + j + hash(xi + i, yi + j, 2, seed);
    const d = Math.hypot(cx - x, cy - y);
    if (d < d1) { d2 = d1; d1 = d; } else if (d < d2) d2 = d;
  }
  return [d1, d2];
}

// ---------------------------------------------------------------- 16 x 16 pixel art (sprite skins)

/**
 * A sprite from rows of letters and a palette ({letter: colour}); '.' is clear. Rows are top to bottom, like
 * the picture. Returns {w, h, px}.
 */
function sprite(rows, palette) {
  const h = rows.length, w = rows[0].length, px = new Array(w * h).fill(0);
  for (let y = 0; y < h; y++) {
    if (rows[y].length !== w) throw new Error('Row ' + y + ' is ' + rows[y].length + ' wide, not ' + w + ': ' + rows[y]);
    for (let x = 0; x < w; x++) {
      const ch = rows[y][x];
      if (ch === '.' || ch === ' ') continue;
      if (!(ch in palette)) throw new Error('No colour for ' + ch);
      px[y * w + x] = palette[ch];
    }
  }
  return { w, h, px };
}

// ---------------------------------------------------------------- box models

const FACES = ['north', 'south', 'east', 'west', 'up', 'down'];
const NORMAL = { north: [0, 0, -1], south: [0, 0, 1], east: [1, 0, 0], west: [-1, 0, 0], up: [0, 1, 0], down: [0, -1, 0] };

/**
 * The point of a box face at (fu, fv) (0..1 across the face's texture, v down), as Minecraft lays a face's
 * texture: seen from outside, unmirrored and upright (the default UVs of BlockElement).
 */
function facePoint(box, face, fu, fv) {
  const [x0, y0, z0] = box.from, [x1, y1, z1] = box.to;
  const dx = x1 - x0, dy = y1 - y0, dz = z1 - z0;
  switch (face) {
    case 'south': return [x0 + fu * dx, y1 - fv * dy, z1];
    case 'north': return [x1 - fu * dx, y1 - fv * dy, z0];
    case 'east': return [x1, y1 - fv * dy, z1 - fu * dz];
    case 'west': return [x0, y1 - fv * dy, z0 + fu * dz];
    case 'up': return [x0 + fu * dx, y1, z0 + fv * dz];
    case 'down': return [x0 + fu * dx, y0, z1 - fv * dz];
  }
  throw new Error(face);
}
/** A face's size in model units (across, down). */
function faceSize(box, face) {
  const d = [box.to[0] - box.from[0], box.to[1] - box.from[1], box.to[2] - box.from[2]];
  switch (face) {
    case 'south': case 'north': return [d[0], d[1]];
    case 'east': case 'west': return [d[2], d[1]];
    default: return [d[0], d[2]];
  }
}

/**
 * A model: boxes in the item's 16-unit space, designed upright (the weapon's axis along y at x = z = 8) and
 * turned 45 degrees on the z axis about the centre so it lies on the diagonal like vanilla's handheld items.
 * Each box has a paint function (x, y, z, face, t) -> colour for points on its surface, in that upright space;
 * t is the animation time 0..1. Boxes with `emit` glow (light_emission); `tint` boxes take the tier colour.
 */
class BoxModel {
  constructor(opts = {}) {
    this.boxes = [];
    this.angle = opts.angle == null ? -45 : opts.angle;
    this.display = opts.display || 'handheld';
    this.density = opts.density || 4; // texels per model unit
    this.frames = opts.frames || 1;
    this.frametime = opts.frametime || 2;
    this.interpolate = !!opts.interpolate;
  }
  /** Adds a box from [x0,y0,z0] to [x1,y1,z1]; o: {paint, emit, tint, faces: ['north', ...] (default all)}. */
  box(from, to, o) {
    for (let i = 0; i < 3; i++) if (from[i] > to[i]) [from[i], to[i]] = [to[i], from[i]];
    this.boxes.push({ from, to, paint: o.paint, emit: o.emit || 0, tint: !!o.tint, faces: o.faces || FACES, name: o.name || '' });
    return this;
  }
}

/** Packs every face's texels into one square texture; returns {size, frames, px, uv: Map(box -> {face: [u0,v0,u1,v1]})}. */
function bake(model) {
  const rects = [];
  for (const b of model.boxes) for (const f of b.faces) {
    const [w, h] = faceSize(b, f);
    if (w <= 0 || h <= 0) continue;
    rects.push({ b, f, w: Math.max(1, Math.round(w * model.density)), h: Math.max(1, Math.round(h * model.density)) });
  }
  // shelf packing, tallest first, a texel of gap so neighbours never bleed
  rects.sort((p, q) => q.h - p.h || q.w - p.w);
  let size = 16;
  for (;;) {
    let x = 0, y = 0, row = 0, ok = true;
    for (const r of rects) {
      if (r.w + 1 > size) { ok = false; break; }
      if (x + r.w + 1 > size) { x = 0; y += row + 1; row = 0; }
      r.x = x; r.y = y;
      x += r.w + 1;
      row = Math.max(row, r.h);
    }
    if (ok && y + row <= size) break;
    size *= 2;
    if (size > 512) throw new Error('Faces do not fit in 512 x 512');
  }
  const frames = model.frames;
  const px = new Array(size * size * frames).fill(0);
  const uv = new Map();
  const k = 16 / size;
  for (const r of rects) {
    if (!uv.has(r.b)) uv.set(r.b, {});
    uv.get(r.b)[r.f] = [r.x * k, r.y * k, (r.x + r.w) * k, (r.y + r.h) * k];
    for (let fr = 0; fr < frames; fr++) {
      const t = fr / frames;
      for (let j = 0; j < r.h; j++) for (let i = 0; i < r.w; i++) {
        const p = facePoint(r.b, r.f, (i + 0.5) / r.w, (j + 0.5) / r.h);
        let c = r.b.paint(p[0], p[1], p[2], r.f, t) >>> 0;
        if (r.b.tint) c = grey(c);
        px[(fr * size + r.y + j) * size + r.x + i] = c;
      }
    }
  }
  return { size, frames, px, uv };
}

/** The Minecraft item model JSON for a baked box model whose texture is `texture` (e.g. stellar:item/skins/x). */
function modelJson(model, baked, texture) {
  const elements = [];
  for (const b of model.boxes) {
    const faces = {};
    const uvs = baked.uv.get(b) || {};
    for (const f of b.faces) {
      if (!uvs[f]) continue;
      const face = { uv: uvs[f].map((v) => +v.toFixed(4)), texture: '#skin' };
      if (b.tint) face.tintindex = 1;
      faces[f] = face;
    }
    const e = { from: b.from.map((v) => +v.toFixed(4)), to: b.to.map((v) => +v.toFixed(4)) };
    if (model.angle) e.rotation = { origin: [8, 8, 8], axis: 'z', angle: model.angle };
    if (b.emit) e.light_emission = b.emit;
    e.faces = faces;
    elements.push(e);
  }
  // No parent: a model whose parents end in item/generated is drawn from its texture layers, not its boxes,
  // so the hand positions of vanilla's handheld (or handheld_mace) model are written out here.
  return { gui_light: 'front', display: DISPLAY[model.display], textures: { skin: texture, particle: texture }, elements };
}

/** The .mcmeta for an animated texture, or null. */
function mcmeta(model) {
  if (model.frames <= 1) return null;
  return { animation: { frametime: model.frametime, interpolate: model.interpolate } };
}

// Where vanilla holds handheld items (item/generated with item/handheld's and item/handheld_mace's hands).
const BASE_DISPLAY = {
  ground: { rotation: [0, 0, 0], translation: [0, 2, 0], scale: [0.5, 0.5, 0.5] },
  head: { rotation: [0, 180, 0], translation: [0, 13, 7], scale: [1, 1, 1] },
  fixed: { rotation: [0, 180, 0], scale: [1, 1, 1] },
};
const DISPLAY = {
  handheld: { ...BASE_DISPLAY,
    thirdperson_righthand: { rotation: [0, -90, 55], translation: [0, 4.0, 0.5], scale: [0.85, 0.85, 0.85] },
    thirdperson_lefthand: { rotation: [0, 90, -55], translation: [0, 4.0, 0.5], scale: [0.85, 0.85, 0.85] },
    firstperson_righthand: { rotation: [0, -90, 25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] },
    firstperson_lefthand: { rotation: [0, 90, -25], translation: [1.13, 3.2, 1.13], scale: [0.68, 0.68, 0.68] } },
  mace: { ...BASE_DISPLAY,
    thirdperson_righthand: { rotation: [0, -90, 55], translation: [0, 4.0, 1], scale: [1, 1, 1] },
    thirdperson_lefthand: { rotation: [0, 90, -55], translation: [0, 4.0, 1], scale: [1, 1, 1] },
    firstperson_righthand: { rotation: [0, -90, 25], translation: [0, 3, 0.8], scale: [0.9, 0.9, 0.9] },
    firstperson_lefthand: { rotation: [0, 90, -25], translation: [0, 3, 0.8], scale: [0.9, 0.9, 0.9] } },
};

// ---------------------------------------------------------------- shop pictures

/**
 * Draws a box model as Minecraft would (the boxes turned onto the diagonal, textures laid as in the game),
 * seen from a little to the side so its depth shows: size x size pixels, supersampled. tint: the tier colour
 * for tinted boxes.
 */
function renderModel(model, baked, size, opts = {}) {
  const ss = 3, W = size * ss;
  const yaw = (opts.yaw == null ? -22 : opts.yaw) * Math.PI / 180, pitch = (opts.pitch == null ? 12 : opts.pitch) * Math.PI / 180;
  const ang = model.angle * Math.PI / 180;
  const scale = (opts.scale || 0.82) * W / 16;
  const frame = opts.frame || 0;
  const tint = opts.tint == null ? 0xffffffff : opts.tint;
  const col = new Array(W * W).fill(0), depth = new Float64Array(W * W).fill(-1e9);
  const ca = Math.cos(ang), sa = Math.sin(ang), cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
  // model point -> view (x right, y up, z towards the viewer)
  const view = (p) => {
    let x = p[0] - 8, y = p[1] - 8, z = p[2] - 8;
    [x, y] = [x * ca - y * sa, x * sa + y * ca];
    [x, z] = [x * cy + z * sy, -x * sy + z * cy];
    [y, z] = [y * cp - z * sp, y * sp + z * cp];
    return [x, y, z];
  };
  const light = [-0.35, 0.55, 0.76];
  const ln = Math.hypot(...light);
  for (const b of model.boxes) {
    const uvs = baked.uv.get(b) || {};
    for (const f of b.faces) {
      if (!uvs[f]) continue;
      const nrm = view([8 + NORMAL[f][0], 8 + NORMAL[f][1], 8 + NORMAL[f][2]]);
      if (nrm[2] <= 1e-4) continue; // facing away
      const lit = b.emit ? 1 : 0.55 + 0.45 * Math.max(0, (nrm[0] * light[0] + nrm[1] * light[1] + nrm[2] * light[2]) / ln);
      const p00 = view(facePoint(b, f, 0, 0)), p10 = view(facePoint(b, f, 1, 0)), p01 = view(facePoint(b, f, 0, 1));
      const sx = (p) => W / 2 + p[0] * scale, sy2 = (p) => W / 2 - p[1] * scale;
      const ox = sx(p00), oy = sy2(p00), ux = sx(p10) - ox, uy = sy2(p10) - oy, vx = sx(p01) - ox, vy = sy2(p01) - oy;
      const det = ux * vy - uy * vx;
      if (Math.abs(det) < 1e-6) continue;
      const xs = [ox, ox + ux, ox + vx, ox + ux + vx], ys = [oy, oy + uy, oy + vy, oy + uy + vy];
      const minX = Math.max(0, Math.floor(Math.min(...xs))), maxX = Math.min(W - 1, Math.ceil(Math.max(...xs)));
      const minY = Math.max(0, Math.floor(Math.min(...ys))), maxY = Math.min(W - 1, Math.ceil(Math.max(...ys)));
      const [u0, v0, u1, v1] = uvs[f].map((v) => v / 16 * baked.size);
      for (let y = minY; y <= maxY; y++) for (let x = minX; x <= maxX; x++) {
        const dx = x + 0.5 - ox, dy = y + 0.5 - oy;
        const fu = (dx * vy - dy * vx) / det, fv = (ux * dy - uy * dx) / det;
        if (fu < 0 || fu >= 1 || fv < 0 || fv >= 1) continue;
        const z = p00[2] + (p10[2] - p00[2]) * fu + (p01[2] - p00[2]) * fv;
        const i = y * W + x;
        if (z <= depth[i]) continue;
        const tx = Math.min(baked.size - 1, Math.floor(u0 + fu * (u1 - u0))), ty = Math.min(baked.size - 1, Math.floor(v0 + fv * (v1 - v0)));
        let c = baked.px[(frame * baked.size + ty) * baked.size + tx];
        if (A(c) < 128) continue;
        if (b.tint) c = argb(255, R(c) * R(tint) / 255, G(c) * G(tint) / 255, B(c) * B(tint) / 255);
        depth[i] = z;
        col[i] = shade(withAlpha(c, 255), lit);
      }
    }
  }
  return downsample(col, W, ss);
}

/** A flat sprite (16 x 16, layers drawn in order, tinted layers by tint) as a picture, size x size. */
function renderSprite(layers, size, opts = {}) {
  const ss = 3, W = size * ss, col = new Array(W * W).fill(0);
  const scale = (opts.scale || 0.86) * W / 16, off = (W - 16 * scale) / 2;
  for (const { spr, tint } of layers) {
    for (let y = 0; y < W; y++) for (let x = 0; x < W; x++) {
      const sx = Math.floor((x + 0.5 - off) / scale), sy = Math.floor((y + 0.5 - off) / scale);
      if (sx < 0 || sy < 0 || sx >= spr.w || sy >= spr.h) continue;
      let c = spr.px[sy * spr.w + sx];
      if (A(c) < 128) continue;
      if (tint != null) c = argb(255, R(c) * R(tint) / 255, G(c) * G(tint) / 255, B(c) * B(tint) / 255);
      col[y * W + x] = withAlpha(c, 255);
    }
  }
  return downsample(col, W, ss);
}

function downsample(col, W, ss) {
  const size = W / ss, out = new Array(size * size);
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    let a = 0, r = 0, g = 0, b = 0;
    for (let j = 0; j < ss; j++) for (let i = 0; i < ss; i++) {
      const c = col[(y * ss + j) * W + x * ss + i];
      const ca = A(c);
      a += ca; r += R(c) * ca; g += G(c) * ca; b += B(c) * ca;
    }
    out[y * size + x] = a ? argb(a / (ss * ss), r / a, g / a, b / a) : 0;
  }
  return out;
}

/** A soft dark shadow under a picture's shape, so it stands off the card. */
function dropShadow(px, size, dx = 2, dy = 3, blur = 3, alpha = 0.45) {
  const mask = new Float64Array(size * size);
  for (let i = 0; i < px.length; i++) mask[i] = A(px[i]) / 255;
  const blurred = new Float64Array(size * size);
  for (let y = 0; y < size; y++) for (let x = 0; x < size; x++) {
    let s = 0, n = 0;
    for (let j = -blur; j <= blur; j++) for (let i = -blur; i <= blur; i++) {
      const sx = x - dx + i, sy = y - dy + j;
      if (sx >= 0 && sy >= 0 && sx < size && sy < size) s += mask[sy * size + sx];
      n++;
    }
    blurred[y * size + x] = s / n;
  }
  const out = new Array(size * size);
  for (let i = 0; i < px.length; i++) {
    const a = A(px[i]) / 255, sa = blurred[i] * alpha * (1 - a);
    const oa = a + sa;
    out[i] = oa <= 0 ? 0 : argb(oa * 255, R(px[i]) * a / oa, G(px[i]) * a / oa, B(px[i]) * a / oa);
  }
  return out;
}

module.exports = {
  A, R, G, B, argb, hex, mix, shade, withAlpha, add, ramp, grey, clamp,
  hash, noise, fbm, voronoi, sprite,
  BoxModel, bake, modelJson, mcmeta, renderModel, renderSprite, dropShadow, FACES,
};
