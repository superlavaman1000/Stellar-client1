// The launcher's 3D player: your real skin, slowly turning, wearing your Stellar cosmetics the way the game
// draws them. Hats, back items and pets are the game's own voxel models (exported by the game test to
// shop/models), capes are cloth that ripples, and auras are the same patterns and sprites as in game.
// Built on skinview3d + three.js (vendor/player3d.bundle.js, from `npm run build:3d`).
//
// Frames: skinview3d's player faces +z with +x on the wearer's left, the same as a cosmetic's author frame,
// so a model's voxels go in as they are. Units are skin pixels; the neck is the origin of the head, of the
// body (through a wrapper) and of the whole skin, and the feet are 24 below it.
const Player3D = (() => {
  const lib = window.SV3D;
  if (!lib) return { supported: false, create: () => null };
  const { skinview3d, THREE } = lib;
  const TICK_MS = 50; // the game's 20 ticks a second

  // ---------- loading ----------

  const scripts = new Map();
  function loadScript(src) {
    if (!scripts.has(src)) {
      scripts.set(src, new Promise((resolve, reject) => {
        const s = document.createElement('script');
        s.src = src;
        s.onload = resolve;
        s.onerror = () => {
          scripts.delete(src);
          reject(new Error(`Could not load ${src}`));
        };
        document.head.appendChild(s);
      }));
    }
    return scripts.get(src);
  }

  const images = new Map();
  function loadImage(src) {
    if (!images.has(src)) {
      images.set(src, new Promise((resolve, reject) => {
        const img = new Image();
        if (/^https?:/.test(src)) img.crossOrigin = 'anonymous';
        img.onload = () => resolve(img);
        img.onerror = () => {
          images.delete(src);
          reject(new Error(`Could not load ${src}`));
        };
        img.src = src;
      }));
    }
    return images.get(src);
  }

  // ---------- voxel models (a port of the game's voxel/Mesh.java) ----------

  const DIRS = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];
  /** Each face's corners (offsets from the voxel's low corner), counter-clockwise seen from outside. */
  const CORNERS = [
    [[1, 0, 0], [1, 1, 0], [1, 1, 1], [1, 0, 1]],
    [[0, 0, 0], [0, 0, 1], [0, 1, 1], [0, 1, 0]],
    [[0, 1, 0], [0, 1, 1], [1, 1, 1], [1, 1, 0]],
    [[0, 0, 0], [1, 0, 0], [1, 0, 1], [0, 0, 1]],
    [[0, 0, 1], [1, 0, 1], [1, 1, 1], [0, 1, 1]],
    [[0, 0, 0], [0, 1, 0], [1, 1, 0], [1, 0, 0]],
  ];
  const AO = [0.58, 0.72, 0.86, 1];
  const SOLID = 0;
  const GLOW = 1;
  const GLASS = 2;
  const groupOf = (argb) => {
    const a = argb >>> 24;
    return a === 0xff ? SOLID : a === 0xfe ? GLOW : GLASS;
  };
  const cellKey = (x, y, z) => ((x + 4096) * 8192 + (y + 4096)) * 8192 + (z + 4096);

  function base64(s) {
    const bin = atob(s);
    const out = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
    return out.buffer;
  }

  let materials = null;
  function voxelMaterials() {
    if (!materials) {
      materials = [
        new THREE.MeshStandardMaterial({ vertexColors: true }),
        new THREE.MeshBasicMaterial({ vertexColors: true }), // glow: lit at full brightness, like in game
        new THREE.MeshStandardMaterial({ vertexColors: true, transparent: true, depthWrite: false }),
      ];
    }
    return materials;
  }

  /** Turns one exported part into up to three geometries (solid, glowing, glass). */
  function bakePart(part) {
    const view = new DataView(base64(part.voxels));
    const cells = new Map();
    const list = [];
    for (let o = 0; o + 12 <= view.byteLength; o += 12) {
      const x = view.getInt16(o, true), y = view.getInt16(o + 2, true), z = view.getInt16(o + 4, true);
      const c = view.getUint32(o + 8, true);
      cells.set(cellKey(x, y, z), c);
      list.push([x, y, z, c]);
    }
    const solidAt = (x, y, z) => {
      const c = cells.get(cellKey(x, y, z));
      return c !== undefined && groupOf(c) !== GLASS;
    };
    const occlusion = (x, y, z, d, q) => {
      const n = DIRS[d];
      const [a1, a2] = n[0] ? [1, 2] : n[1] ? [0, 2] : [0, 1];
      const base = [x + n[0], y + n[1], z + n[2]];
      const o1 = q[a1] === 0 ? -1 : 1, o2 = q[a2] === 0 ? -1 : 1;
      const s1 = base.slice(), s2 = base.slice(), cr = base.slice();
      s1[a1] += o1;
      s2[a2] += o2;
      cr[a1] += o1;
      cr[a2] += o2;
      const b1 = solidAt(...s1), b2 = solidAt(...s2), bc = solidAt(...cr);
      if (b1 && b2) return 0;
      return 3 - (b1 + b2 + bc);
    };
    const r = part.res;
    const out = [0, 1, 2].map((g) => ({ pos: [], nor: [], col: [], alpha: g === GLASS }));
    for (const [x, y, z, c] of list) {
      const g = groupOf(c);
      const o = out[g];
      for (let d = 0; d < 6; d++) {
        const n = DIRS[d];
        const other = cells.get(cellKey(x + n[0], y + n[1], z + n[2]));
        // hidden behind a neighbour, unless that neighbour is glass and this voxel isn't
        if (other !== undefined && (groupOf(other) !== GLASS || g === GLASS)) continue;
        const corners = CORNERS[d].map((q) => {
          const k = g === GLOW ? 1 : AO[occlusion(x, y, z, d, q)];
          return [(x + q[0]) * r, (y + q[1]) * r, (z + q[2]) * r, k];
        });
        for (const i of [0, 1, 2, 0, 2, 3]) {
          const [px, py, pz, k] = corners[i];
          o.pos.push(px, py, pz);
          o.nor.push(n[0], n[1], n[2]);
          // Voxels.shade: each channel scaled and truncated, alpha kept
          o.col.push(Math.floor(((c >> 16) & 255) * k) / 255, Math.floor(((c >> 8) & 255) * k) / 255, Math.floor((c & 255) * k) / 255);
          if (o.alpha) o.col.push((c >>> 24) / 255);
        }
      }
    }
    const geometries = [];
    out.forEach((o, g) => {
      if (!o.pos.length) return;
      const geo = new THREE.BufferGeometry();
      geo.setAttribute('position', new THREE.BufferAttribute(new Float32Array(o.pos), 3));
      geo.setAttribute('normal', new THREE.BufferAttribute(new Float32Array(o.nor), 3));
      geo.setAttribute('color', new THREE.BufferAttribute(new Float32Array(o.col), o.alpha ? 4 : 3));
      geo.computeBoundingSphere();
      geometries.push({ geo, group: g });
    });
    return geometries;
  }

  const baked = new Map();
  /** A cosmetic's model, baked once and shared by every viewer: { parts: [{ anchor, capeSpread, geometries, frames, count }] }. */
  function model(id) {
    const key = id.toLowerCase();
    if (!baked.has(key)) {
      baked.set(key, loadScript(`shop/models/${key}.js`).then(() => {
        const data = (window.STELLAR_MODELS || {})[key];
        if (!data) return null;
        return {
          parts: data.parts.map((p) => ({
            anchor: p.anchor,
            capeSpread: p.capeSpread || 0,
            geometries: bakePart(p),
            frames: new Float32Array(base64(p.frames)),
            count: p.count,
          })),
        };
      }).catch((e) => {
        baked.delete(key);
        throw e;
      }));
    }
    return baked.get(key);
  }

  /**
   * A part's placement at time t (ticks), in place into m. The recorded motion is 240 ticks long and the
   * loop crossfades its last 40 ticks into its first, so it never jumps.
   */
  const tmpA = new Array(16);
  const tmpB = new Array(16);
  function sample(frames, count, t, out) {
    const i = Math.min(count - 1, Math.floor(t));
    const j = Math.min(count - 1, i + 1);
    const a = t - Math.floor(t);
    for (let k = 0; k < 16; k++) out[k] = frames[i * 16 + k] * (1 - a) + frames[j * 16 + k] * a;
  }
  function placePart(part, t, m) {
    const e = m.elements;
    if (part.count <= 1) {
      for (let k = 0; k < 16; k++) e[k] = part.frames[k];
      return;
    }
    const W = Math.min(40, Math.floor(part.count / 6));
    const L = part.count - W;
    const tau = ((t % L) + L) % L;
    sample(part.frames, part.count, tau, tmpA);
    if (tau < W) {
      sample(part.frames, part.count, tau + L, tmpB);
      const w = tau / W;
      for (let k = 0; k < 16; k++) e[k] = tmpB[k] * (1 - w) + tmpA[k] * w;
    } else {
      for (let k = 0; k < 16; k++) e[k] = tmpA[k];
    }
  }

  // ---------- capes ----------

  /**
   * A cape texture in the standard 64 x 32 layout (at K times the size), like the game's CosmeticTextures:
   * the art on the outer face at (1, 1), a darker mirror on the inner face at (12, 1), and edges that carry
   * on the art's border.
   */
  function artCapeCanvas(img) {
    const K = Math.max(1, Math.min(16, Math.round(img.naturalWidth / 10)));
    const c = document.createElement('canvas');
    c.width = 64 * K;
    c.height = 32 * K;
    const g = c.getContext('2d');
    // the average colour, from the art scaled down to one pixel
    const one = document.createElement('canvas');
    one.width = one.height = 1;
    const og = one.getContext('2d');
    og.drawImage(img, 0, 0, 1, 1);
    const [r, gr, b] = og.getImageData(0, 0, 1, 1).data;
    g.fillStyle = `rgb(${r * 0.65 | 0},${gr * 0.65 | 0},${b * 0.65 | 0})`;
    g.fillRect(0, 0, c.width, c.height);
    g.imageSmoothingEnabled = false;
    g.drawImage(img, K, K, 10 * K, 16 * K);
    g.save();
    g.translate(22 * K, K);
    g.scale(-1, 1);
    g.drawImage(img, 0, 0, 10 * K, 16 * K);
    g.restore();
    g.fillStyle = 'rgba(0,0,0,0.45)';
    g.fillRect(12 * K, K, 10 * K, 16 * K);
    // The cloth's thickness carries on the art's own border, a little darker: the sides at (0, 1) and
    // (11, 1), the shoulders at (1, 0) and the hem at (11, 0).
    const W = img.naturalWidth, H = img.naturalHeight;
    g.drawImage(img, 0, 0, 1, H, 0, K, K, 16 * K);
    g.drawImage(img, W - 1, 0, 1, H, 11 * K, K, K, 16 * K);
    g.drawImage(img, 0, 0, W, 1, K, 0, 10 * K, K);
    g.drawImage(img, 0, H - 1, W, 1, 11 * K, 0, 10 * K, K);
    g.fillStyle = 'rgba(0,0,0,0.18)';
    g.fillRect(0, K, K, 16 * K);
    g.fillRect(11 * K, K, K, 16 * K);
    g.fillRect(K, 0, 20 * K, K);
    return c;
  }

  /** A Mojang cape (64 x 32, or a multiple) drawn on a canvas, so it gets the same treatment. */
  function mojangCapeCanvas(img) {
    const c = document.createElement('canvas');
    c.width = img.naturalWidth;
    c.height = img.naturalHeight;
    c.getContext('2d').drawImage(img, 0, 0);
    return c;
  }

  const ROWS = 16;
  const COLS = 5;
  /**
   * The cape as cloth: 16 rows hinged one under the other, so it bends and ripples down its length, and
   * five columns that bulge and wave across it. Its top hangs from the back of the shoulders.
   */
  class ClothCape {
    constructor() {
      this.quads = ROWS * COLS * 2 + ROWS * 2 + COLS * 2;
      this.pos = new Float32Array(this.quads * 18);
      this.uv = new Float32Array(this.quads * 12);
      this.geo = new THREE.BufferGeometry();
      this.geo.setAttribute('position', new THREE.BufferAttribute(this.pos, 3));
      this.geo.setAttribute('uv', new THREE.BufferAttribute(this.uv, 2));
      this.material = new THREE.MeshStandardMaterial({ transparent: true, alphaTest: 0.1 });
      this.mesh = new THREE.Mesh(this.geo, this.material);
      this.mesh.frustumCulled = false;
      this.group = new THREE.Group();
      this.group.position.set(0, 0, -2.02); // the back of the body
      this.group.add(this.mesh);
      this.texture = null;
      this.flare = 0;
      this.ys = new Float32Array(ROWS + 1);
      this.zs = new Float32Array(ROWS + 1);
      this.angles = new Float32Array(ROWS + 1);
    }

    setTexture(canvas) {
      if (this.texture) this.texture.dispose();
      this.texture = canvas ? new THREE.CanvasTexture(canvas) : null;
      if (this.texture) {
        this.texture.magFilter = THREE.NearestFilter;
        this.texture.minFilter = THREE.NearestFilter;
        this.texture.generateMipmaps = false;
      }
      this.material.map = this.texture;
      this.material.needsUpdate = true;
      this.group.visible = !!canvas;
    }

    /** t in seconds; spin is how fast the player is being turned (radians a second); room limits how far it swings out. */
    update(t, spin, room) {
      if (!this.group.visible) return;
      // spinning the player flares the cape out; it settles back after
      const target = Math.min(0.7, Math.abs(spin) * 0.16);
      this.flare += (target - this.flare) * (target > this.flare ? 0.12 : 0.04);
      // under wings or a back item it stays close to the back, like the game (12 to 24 degrees)
      const under = room < 50;
      const limit = under ? 0.21 : 1.2;
      // segment angles: a gentle hang, a breeze that comes and goes, and a wave running down the cloth
      const breeze = 0.5 + 0.5 * Math.sin(t * 0.37) * Math.sin(t * 0.23 + 1);
      let y = 0, z = 0;
      const seg = new Float32Array(ROWS);
      for (let i = 0; i < ROWS; i++) {
        const f = i / ROWS;
        let a = 0.1 + 0.05 * breeze + f * (0.1 + 0.12 * breeze);
        a += Math.sin(t * 2.1 - i * 0.42) * (0.025 + 0.07 * breeze) * f;
        a += Math.sin(t * 0.8) * 0.02;
        a += this.flare * (0.6 + f);
        seg[i] = Math.min(limit + f * (under ? 0.2 : 0.4), a);
      }
      this.ys[0] = 0;
      this.zs[0] = 0;
      for (let i = 0; i < ROWS; i++) {
        y -= Math.cos(seg[i]);
        z -= Math.sin(seg[i]);
        this.ys[i + 1] = y;
        this.zs[i + 1] = z;
      }
      for (let i = 0; i <= ROWS; i++) this.angles[i] = i === 0 ? seg[0] : i === ROWS ? seg[ROWS - 1] : (seg[i - 1] + seg[i]) / 2;

      // the corner points: inner (against the back) and outer faces, a pixel apart
      const inner = (i, k, out) => {
        const x = 5 - (10 * k) / COLS;
        const a = this.angles[i];
        const f = i / ROWS;
        const across = 1 - (x / 5) ** 2;
        const bulge = across * Math.sin(Math.PI * f) * (0.25 + 0.35 * breeze)
          + Math.sin(t * 2.6 + i * 0.5 + x * 0.75) * 0.22 * f * (0.4 + breeze);
        // bulge is away from the body: along -n, n = (0, -sin a, cos a)
        out[0] = x;
        out[1] = this.ys[i] + Math.sin(a) * bulge;
        out[2] = this.zs[i] - Math.cos(a) * bulge;
        return out;
      };
      const outer = (i, k, out) => {
        inner(i, k, out);
        const a = this.angles[i];
        out[1] += Math.sin(a);
        out[2] -= Math.cos(a);
        return out;
      };
      let q = 0;
      const A = [0, 0, 0], B = [0, 0, 0], C = [0, 0, 0], D = [0, 0, 0];
      const quad = (pa, pb, pc, pd, uvs, fx, fy, fz) => {
        // wound so the face points the way given
        const ux = pb[0] - pa[0], uy = pb[1] - pa[1], uz = pb[2] - pa[2];
        const vx = pc[0] - pa[0], vy = pc[1] - pa[1], vz = pc[2] - pa[2];
        const nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        const order = nx * fx + ny * fy + nz * fz >= 0 ? [0, 1, 2, 0, 2, 3] : [0, 2, 1, 0, 3, 2];
        const pts = [pa, pb, pc, pd];
        for (let n = 0; n < 6; n++) {
          const p = pts[order[n]];
          const o = q * 18 + n * 3;
          this.pos[o] = p[0];
          this.pos[o + 1] = p[1];
          this.pos[o + 2] = p[2];
          const u = q * 12 + n * 2;
          this.uv[u] = uvs[order[n] * 2] / 64;
          this.uv[u + 1] = 1 - uvs[order[n] * 2 + 1] / 32;
        }
        q++;
      };
      for (let i = 0; i < ROWS; i++) {
        const v0 = 1 + (16 * i) / ROWS, v1 = 1 + (16 * (i + 1)) / ROWS;
        const a = this.angles[i];
        const nY = -Math.sin(a), nZ = Math.cos(a);
        for (let k = 0; k < COLS; k++) {
          // outer face: the art, its left edge on the wearer's left (+x)
          const u0 = 1 + (10 * k) / COLS, u1 = 1 + (10 * (k + 1)) / COLS;
          quad(outer(i, k, A), outer(i, k + 1, B), outer(i + 1, k + 1, C), outer(i + 1, k, D), [u0, v0, u1, v0, u1, v1, u0, v1], 0, -nY, -nZ);
          // inner face: mirrored, so each spot of cloth shows the same part of the art on both sides
          const w0 = 22 - (10 * k) / COLS, w1 = 22 - (10 * (k + 1)) / COLS;
          quad(inner(i, k, A), inner(i, k + 1, B), inner(i + 1, k + 1, C), inner(i + 1, k, D), [w0, v0, w1, v0, w1, v1, w0, v1], 0, nY, nZ);
        }
        quad(inner(i, 0, A), inner(i + 1, 0, B), outer(i + 1, 0, C), outer(i, 0, D), [1, v0, 1, v1, 0, v1, 0, v0], 1, 0, 0);
        quad(inner(i, COLS, A), inner(i + 1, COLS, B), outer(i + 1, COLS, C), outer(i, COLS, D), [11, v0, 11, v1, 12, v1, 12, v0], -1, 0, 0);
      }
      for (let k = 0; k < COLS; k++) {
        const u0 = 1 + (10 * k) / COLS, u1 = 1 + (10 * (k + 1)) / COLS;
        const top = this.angles[0], bottom = this.angles[ROWS];
        quad(inner(0, k, A), inner(0, k + 1, B), outer(0, k + 1, C), outer(0, k, D), [u0, 1, u1, 1, u1, 0, u0, 0], 0, Math.cos(top), Math.sin(top));
        quad(inner(ROWS, k, A), inner(ROWS, k + 1, B), outer(ROWS, k + 1, C), outer(ROWS, k, D), [u0 + 10, 1, u1 + 10, 1, u1 + 10, 0, u0 + 10, 0], 0, -Math.cos(bottom), -Math.sin(bottom));
      }
      this.geo.attributes.position.needsUpdate = true;
      this.geo.attributes.uv.needsUpdate = true;
      this.geo.computeVertexNormals();
    }

    dispose() {
      this.geo.dispose();
      this.material.dispose();
      if (this.texture) this.texture.dispose();
    }
  }

  // ---------- auras (a port of the game's AuraPattern.java) ----------

  const S = { SPARK: 0, ORB: 1, SNOWFLAKE: 2, BULB: 3, HEART: 4, FLAME: 5, SOUL_FLAME: 9, PETAL: 13, RUNE: 15, STAR: 19, NOTE: 20, NOTES: 21, DOT: 22, FLAKE: 23, TINSEL: 24 };
  const FESTIVE = [0xffff3b4e, 0xff3be36b, 0xffffd45a, 0xff5ab4ff];
  const GOLD = 0xffffd45a, PALE_GOLD = 0xfffff1b8;
  const SCALE = 1.45;
  const frac = (v) => v - Math.floor(v);
  const fade = (life, a, b) => Math.max(0, Math.min(1, Math.min(life / a, (1 - life) / b)));
  const count = (base, density) => Math.max(1, Math.round(base * density));
  const M64 = (1n << 64n) - 1n;
  const randCache = new Map();
  /** The same stable pseudo-random number 0..1 as the game's (64-bit maths). */
  function rand(i, salt) {
    const key = i * 64 + salt;
    let v = randCache.get(key);
    if (v === undefined) {
      let h = (BigInt(i) * 0x9e3779b97f4a7c15n + BigInt(salt) * 0xc2b2ae3d27d4eb4fn) & M64;
      h ^= h >> 29n;
      h = (h * 0xbf58476d1ce4e5b9n) & M64;
      h ^= h >> 32n;
      v = Number(h & 0xffffffn) / 0x1000000;
      if (randCache.size > 4000) randCache.clear();
      randCache.set(key, v);
    }
    return v;
  }
  const floorMod = (a, n) => ((a % n) + n) % n;
  function mix(a, b, f) {
    f = Math.max(0, Math.min(1, f));
    const ch = (s) => Math.floor(((a >> s) & 255) + (((b >> s) & 255) - ((a >> s) & 255)) * f);
    return (0xff000000 | (ch(16) << 16) | (ch(8) << 8) | ch(0)) >>> 0;
  }

  const PATTERNS = {
    SNOWFALL(t, density, s) {
      const n = count(22, density);
      for (let i = 0; i < n; i++) {
        const life = frac(t / (95 + rand(i, 1) * 40) + rand(i, 2));
        const a = rand(i, 3) * Math.PI * 2 + t * 0.004;
        const r = 0.35 + rand(i, 4) * 0.75;
        const sway = Math.sin(t * 0.045 + i * 1.7) * 0.12;
        const x = Math.cos(a) * r + sway, z = Math.sin(a) * r + Math.cos(t * 0.04 + i) * 0.06;
        const big = i % 3 === 0;
        s(x, 2.55 - life * 2.55, z, big ? S.SNOWFLAKE : S.FLAKE, 0xffffffff, big ? 0.17 : 0.12, fade(life, 0.12, 0.2) * 0.95, t * 0.02 * (i % 2 === 0 ? 1 : -1) + i);
      }
    },
    FESTIVE_LIGHTS(t, density, s) {
      const per = count(10, density);
      for (let k = 0; k < 2; k++) {
        const dir = k === 0 ? 1 : -1, r = k === 0 ? 0.78 : 0.62, base = k === 0 ? 0.75 : 1.45;
        for (let j = 0; j < per; j++) {
          const a = t * 0.025 * dir + (j * Math.PI * 2) / per + k * 0.3;
          const y = base + Math.sin(a * 2 + k) * 0.12;
          const am = a + Math.PI / per;
          s(Math.cos(am) * r, base + Math.sin(am * 2 + k) * 0.12 + 0.03, Math.sin(am) * r, S.DOT, 0xff2e7d3a, 0.07, 0.8, 0);
          const c = FESTIVE[(j + k * 2) % FESTIVE.length];
          const tw = Math.sin(t * 0.18 + j * 1.9 + k * 3.1);
          const alpha = 0.7 + 0.3 * tw * tw;
          s(Math.cos(a) * r, y, Math.sin(a) * r, S.ORB, c, 0.32, 0.28 * alpha, 0);
          s(Math.cos(a) * r, y - 0.02, Math.sin(a) * r, S.BULB, c, 0.15, alpha, 0);
        }
      }
    },
    TINSEL(t, density, s) {
      const per = count(15, density);
      for (let strand = 0; strand < 2; strand++) {
        for (let i = 0; i < per; i++) {
          const life = frac(t * 0.011 + i / per);
          const a = t * 0.14 + strand * Math.PI + life * Math.PI * 4;
          const r = 0.6 + Math.sin(life * Math.PI) * 0.12;
          const glint = i % 3 === 0;
          const tw = 0.75 + 0.25 * Math.sin(t * 0.3 + i * 2.3);
          s(Math.cos(a) * r, life * 2.3, Math.sin(a) * r, glint ? S.SPARK : S.TINSEL, glint ? PALE_GOLD : GOLD, glint ? 0.16 : 0.12, fade(life, 0.15, 0.25) * tw, 0);
        }
      }
      const cycle = Math.floor(t / 16);
      const life = frac(t / 16);
      const a = rand(cycle, 7) * Math.PI * 2, y = 0.3 + rand(cycle, 8) * 1.7;
      s(Math.cos(a) * 0.7, y, Math.sin(a) * 0.7, S.SPARK, 0xffffffff, 0.28 * Math.sin(life * Math.PI), Math.sin(life * Math.PI), 0);
    },
    HEARTS(t, density, s) {
      const n = count(6, density);
      for (let i = 0; i < n; i++) {
        const life = frac(t / 70 + i / n);
        const a = i * 2.4;
        const x = Math.cos(a) * 0.5 + Math.sin(t * 0.05 + i) * 0.07, z = Math.sin(a) * 0.5;
        const pop = life < 0.12 ? Math.sin((life / 0.12) * Math.PI * 0.75) / Math.sin(Math.PI * 0.75) : 1;
        s(x, 1.55 + life * 1.05, z, S.HEART, 0xffffffff, 0.17 * Math.min(1.25, pop), fade(life, 0.05, 0.3), Math.sin(t * 0.08 + i) * 0.25);
      }
    },
    EMBERS(t, density, s) {
      const n = count(12, density);
      for (let i = 0; i < n; i++) {
        const a = (i * Math.PI * 2) / n + Math.sin(t * 0.02) * 0.1;
        const size = 0.2 + 0.04 * Math.sin(t * 0.21 + i * 1.3);
        const frame = floorMod(Math.floor(t / 3) + i, 4);
        s(Math.cos(a) * 0.62, size * 0.45, Math.sin(a) * 0.62, S.FLAME + frame, 0xffffffff, size, 0.95, 0);
      }
      const sparks = count(12, density);
      for (let i = 0; i < sparks; i++) {
        const life = frac(t / (34 + rand(i, 1) * 20) + rand(i, 2));
        const a = rand(i, 3) * Math.PI * 2;
        const r = 0.62 + life * 0.25;
        s(Math.cos(a) * r, 0.15 + life * 1.5, Math.sin(a) * r, S.DOT, life < 0.5 ? 0xffffd27a : 0xffff6a2a, 0.06, fade(life, 0.1, 0.45), 0);
      }
    },
    SOUL_FIRE(t, density, s) {
      const per = count(10, density);
      for (let k = 0; k < 2; k++) {
        for (let i = 0; i < per; i++) {
          const life = frac(t * 0.009 + i / per + k * 0.5);
          const a = t * 0.09 + k * Math.PI + life * Math.PI * 3;
          const r = 0.66 - life * 0.18;
          const frame = floorMod(Math.floor(t / 3) + i + k * 2, 4);
          s(Math.cos(a) * r, 0.1 + life * 2, Math.sin(a) * r, S.SOUL_FLAME + frame, 0xffffffff, 0.2 * (1 - life * 0.45), fade(life, 0.08, 0.3), 0);
        }
      }
      const wisps = count(8, density);
      for (let i = 0; i < wisps; i++) {
        const life = frac(t / 60 + rand(i, 4));
        const a = rand(i, 5) * Math.PI * 2;
        s(Math.cos(a) * 0.4, life * 2.2, Math.sin(a) * 0.4, S.DOT, 0xff7fe8ff, 0.05, fade(life, 0.15, 0.4) * 0.8, 0);
      }
    },
    CHERRY_BLOSSOM(t, density, s) {
      const n = count(16, density);
      for (let i = 0; i < n; i++) {
        const life = frac(t / (110 + rand(i, 1) * 40) + rand(i, 2));
        const a = rand(i, 3) * Math.PI * 2 + t * 0.005;
        const r = 0.3 + rand(i, 4) * 0.8;
        const x = Math.cos(a) * r + Math.sin(t * 0.05 + i) * 0.18, z = Math.sin(a) * r + Math.cos(t * 0.04 + i) * 0.1;
        s(x, 2.65 - life * 2.65, z, i % 2 === 0 ? S.PETAL : S.PETAL + 1, 0xffffffff, 0.14, fade(life, 0.1, 0.18), t * 0.05 * (i % 2 === 0 ? 1 : -1) + i * 1.3);
      }
    },
    ENCHANTED(t, density, s) {
      const per = count(8, density);
      for (let k = 0; k < 2; k++) {
        const r = k === 0 ? 0.82 : 0.66, y0 = k === 0 ? 0.55 : 1.5;
        for (let i = 0; i < per; i++) {
          const a = t * 0.03 * (k === 0 ? 1 : -1) + (i * Math.PI * 2) / per;
          const glowWave = Math.sin(t * 0.08 - i * 0.8 + k * 2);
          const alpha = 0.75 + 0.25 * Math.max(0, glowWave);
          const c = (i + k) % 2 === 0 ? 0xffc9a6ff : 0xff8fe7ff;
          s(Math.cos(a) * r, y0 + Math.sin(t * 0.06 + i) * 0.05, Math.sin(a) * r, S.RUNE + ((i + k) % 4), c, 0.14, alpha, 0);
        }
      }
      const sparks = count(10, density);
      for (let i = 0; i < sparks; i++) {
        const life = frac(t / 45 + rand(i, 6));
        const a = rand(i, 7) * Math.PI * 2 + life * 2;
        const r = 0.3 + rand(i, 8) * 0.35;
        s(Math.cos(a) * r, 0.2 + life * 1.9, Math.sin(a) * r, i % 2 === 0 ? S.SPARK : S.DOT, 0xffd9c2ff, i % 2 === 0 ? 0.1 : 0.06, fade(life, 0.15, 0.35), 0);
      }
    },
    STARDUST_TRAIL(t, density, s) {
      const tail = count(9, density);
      for (let k = 0; k < 3; k++) {
        const tilt = 0.35 * Math.sin(k * 2.1 + 0.5);
        for (let j = tail; j >= 0; j--) {
          const a = (t - j * 1.1) * 0.09 + (k * Math.PI * 2) / 3;
          const y = 1.05 + Math.sin(a + k) * tilt + k * 0.12;
          const x = Math.cos(a) * 0.85, z = Math.sin(a) * 0.85;
          if (j === 0) {
            s(x, y, z, S.STAR, 0xffffffff, 0.17, 1, t * 0.05);
            s(x, y, z, S.ORB, 0xffb18cf7, 0.34, 0.35, 0);
          } else {
            const f = j / (tail + 1);
            s(x, y, z, S.DOT, mix(0xffc4a8ff, 0xff22d3ee, f), 0.09 * (1 - f * 0.6), 1 - f, 0);
          }
        }
      }
      const tw = count(6, density);
      for (let i = 0; i < tw; i++) {
        const life = frac(t / 30 + rand(i, 9));
        const a = rand(i + Math.floor(t / 30 + rand(i, 9)) * 17, 10) * Math.PI * 2;
        const y = 0.2 + rand(i, 11) * 1.8;
        s(Math.cos(a) * 0.95, y, Math.sin(a) * 0.95, S.SPARK, 0xffe9ddff, 0.12 * Math.sin(life * Math.PI), Math.sin(life * Math.PI), 0);
      }
    },
    MELODY(t, density, s) {
      const cols = [0xff5be37a, 0xffff5a8a, 0xff4fa8ff, 0xffffd45a, 0xffb18cf7];
      const n = count(6, density);
      for (let i = 0; i < n; i++) {
        const life = frac(t / 55 + i / n);
        const a = i * 2.2;
        const hop = Math.abs(Math.sin(life * Math.PI * 3)) * 0.1;
        const x = Math.cos(a) * 0.45 + Math.sin(life * 6 + i) * 0.06, z = Math.sin(a) * 0.45;
        s(x, 1.9 + life * 0.85 + hop, z, i % 3 === 0 ? S.NOTES : S.NOTE, cols[i % cols.length], 0.17, fade(life, 0.08, 0.3), Math.sin(t * 0.1 + i) * 0.2);
      }
    },
  };

  const MAX_SPRITES = 500;
  const SHEET_COLS = 8, SHEET_ROWS = 4;
  let atlasTexture = null;
  function atlas() {
    if (!atlasTexture) {
      atlasTexture = loadImage('shop/pictures/aura_sprites.png').then((img) => {
        const tex = new THREE.CanvasTexture(mojangCapeCanvas(img));
        tex.magFilter = THREE.NearestFilter;
        tex.minFilter = THREE.NearestFilter;
        tex.generateMipmaps = false;
        return tex;
      });
    }
    return atlasTexture;
  }

  /** Camera-facing sprites around the feet, laid out by the aura's pattern each frame. */
  class AuraSprites {
    constructor() {
      this.pos = new Float32Array(MAX_SPRITES * 12);
      this.uv = new Float32Array(MAX_SPRITES * 8);
      this.col = new Float32Array(MAX_SPRITES * 16);
      const index = new Uint32Array(MAX_SPRITES * 6);
      for (let i = 0; i < MAX_SPRITES; i++) index.set([i * 4, i * 4 + 1, i * 4 + 2, i * 4, i * 4 + 2, i * 4 + 3], i * 6);
      this.geo = new THREE.BufferGeometry();
      this.geo.setAttribute('position', new THREE.BufferAttribute(this.pos, 3));
      this.geo.setAttribute('uv', new THREE.BufferAttribute(this.uv, 2));
      this.geo.setAttribute('color', new THREE.BufferAttribute(this.col, 4));
      this.geo.setIndex(new THREE.BufferAttribute(index, 1));
      this.geo.setDrawRange(0, 0);
      this.material = new THREE.MeshBasicMaterial({ vertexColors: true, transparent: true, depthWrite: false, side: THREE.DoubleSide });
      this.mesh = new THREE.Mesh(this.geo, this.material);
      this.mesh.frustumCulled = false;
      this.mesh.renderOrder = 10;
      this.group = new THREE.Group();
      this.group.position.y = -16; // the feet
      this.group.add(this.mesh);
      this.id = null;
      atlas().then((tex) => {
        this.material.map = tex;
        this.material.needsUpdate = true;
      }).catch(() => {});
      this.right = new THREE.Vector3();
      this.up = new THREE.Vector3();
      this.q = new THREE.Quaternion();
    }

    update(ticks, camera) {
      const pattern = this.id && PATTERNS[this.id];
      if (!pattern || !this.material.map) {
        this.geo.setDrawRange(0, 0);
        return;
      }
      // the camera's right and up, in the aura's own frame
      this.group.getWorldQuaternion(this.q).invert().multiply(camera.quaternion);
      const R = this.right.set(1, 0, 0).applyQuaternion(this.q);
      const U = this.up.set(0, 1, 0).applyQuaternion(this.q);
      let n = 0;
      pattern(ticks, 1, (x, y, z, sprite, tint, size, alpha, rot) => {
        size *= SCALE;
        alpha *= (tint >>> 24) / 255;
        if (n >= MAX_SPRITES || alpha <= 0.01 || size <= 0.005) return;
        const half = (size / 2) * 16;
        const cx = x * 16, cy = y * 16, cz = z * 16;
        const c = Math.cos(rot) * half, s = Math.sin(rot) * half;
        const ax = R.x * c + U.x * s, ay = R.y * c + U.y * s, az = R.z * c + U.z * s;
        const bx = U.x * c - R.x * s, by = U.y * c - R.y * s, bz = U.z * c - R.z * s;
        const p = n * 12;
        this.pos.set([cx - ax - bx, cy - ay - by, cz - az - bz, cx + ax - bx, cy + ay - by, cz + az - bz,
          cx + ax + bx, cy + ay + by, cz + az + bz, cx - ax + bx, cy - ay + by, cz - az + bz], p);
        const col = sprite % SHEET_COLS, row = Math.floor(sprite / SHEET_COLS);
        const u0 = col / SHEET_COLS, u1 = (col + 1) / SHEET_COLS;
        const v0 = 1 - row / SHEET_ROWS, v1 = 1 - (row + 1) / SHEET_ROWS; // the texture is flipped: v counts up
        this.uv.set([u0, v1, u1, v1, u1, v0, u0, v0], n * 8);
        const r = ((tint >> 16) & 255) / 255, g = ((tint >> 8) & 255) / 255, b = (tint & 255) / 255;
        for (let k = 0; k < 4; k++) this.col.set([r, g, b, alpha], n * 16 + k * 4);
        n++;
      });
      this.geo.setDrawRange(0, n * 6);
      this.geo.attributes.position.needsUpdate = true;
      this.geo.attributes.uv.needsUpdate = true;
      this.geo.attributes.color.needsUpdate = true;
    }

    dispose() {
      this.geo.dispose();
      this.material.dispose();
    }
  }

  // ---------- the viewer ----------

  const calm = matchMedia('(prefers-reduced-motion: reduce)');

  // While a game runs and the launcher is in the background (fx.js setAsleep) no player is drawn. One made
  // meanwhile gets a few seconds first, so its skin and outfit are on the picture it stops at.
  const SETTLE_MS = 5000;
  const viewers = new Set();
  let asleep = false;
  window.StellarFx?.onSleep((value) => {
    asleep = value;
    viewers.forEach((viewer) => viewer.applyPause());
  });

  /**
   * A 3D player on a canvas. Options: width, height, skin (URL), slim, cape (a Mojang cape URL), outfit
   * ({ cape, hat, back, pet, aura } of cosmetic ids), spin (turn slowly by itself, default true), angle
   * (where it starts, radians), frame ('full' fits wings and auras, 'close' is nearer).
   */
  class Viewer {
    constructor(opts = {}) {
      this.canvas = document.createElement('canvas');
      this.canvas.className = 'player3d';
      this.madeAt = performance.now();
      this.wantPaused = false;
      this.width = opts.width || 300;
      this.height = opts.height || 400;
      this.v = new skinview3d.SkinViewer({
        canvas: this.canvas,
        width: this.width,
        height: this.height,
        fov: 32,
        enableControls: false,
      });
      viewers.add(this); // only once it can draw: without WebGL the line above throws
      const player = this.v.playerObject;
      player.cape.visible = false;
      player.elytra.visible = false;
      this.player = player;
      this.bodyAnchor = new THREE.Group();
      this.bodyAnchor.position.y = 6; // skinview3d's body is centred; the game's is hung from the neck
      player.skin.body.add(this.bodyAnchor);
      this.cape = new ClothCape();
      this.bodyAnchor.add(this.cape.group);
      this.aura = new AuraSprites();
      this.v.playerWrapper.add(this.aura.group);
      this.slots = {}; // slot -> { id, objects }
      this.tokens = {};
      this.outfit = {};
      this.mojangCape = null;
      this.angle = opts.angle ?? -0.45;
      this.spinSpeed = 0.42; // radians a second when left alone
      this.autoSpin = opts.spin !== false;
      this.vel = 0;
      this.drag = null;
      this.lastAngle = this.angle;
      this.spinRate = 0;
      this.frame = opts.frame || 'full';
      this.matrix = new THREE.Matrix4();
      this.placeCamera();
      this.v.animation = new skinview3d.FunctionAnimation((p, progress, delta) => this.tick(progress, delta));
      this.bindDrag();
      if (opts.skin) this.setSkin(opts.skin, opts.slim);
      if (opts.cape) this.setMojangCape(opts.cape);
      if (opts.outfit) this.setOutfit(opts.outfit);
    }

    placeCamera() {
      // 'full' fits a tall hat, wide wings and an aura; the camera looks a little down at the player
      const full = this.frame === 'full';
      // (the neck is at y 8, the feet at -16; hats reach about 30 and auras about 28)
      const halfHeight = full ? 27.5 : 21;
      const targetY = full ? 6 : 4;
      const fov = (this.v.fov * Math.PI) / 180;
      const dist = halfHeight / Math.tan(fov / 2);
      const pitch = 0.14;
      this.v.controls.target.set(0, targetY, 0);
      this.v.camera.position.set(0, targetY + Math.sin(pitch) * dist, Math.cos(pitch) * dist);
      this.v.camera.lookAt(0, targetY, 0);
      this.v.controls.update();
    }

    bindDrag() {
      this.canvas.addEventListener('pointerdown', (e) => {
        if (e.button !== 0) return;
        this.drag = { x: e.clientX, angle: this.angle, t: performance.now(), lastX: e.clientX };
        this.canvas.setPointerCapture(e.pointerId);
      });
      this.canvas.addEventListener('pointermove', (e) => {
        if (!this.drag) return;
        const now = performance.now();
        const dt = Math.max(1, now - this.drag.t) / 1000;
        const step = (e.clientX - this.drag.lastX) * 0.012;
        this.vel = this.vel * 0.5 + (step / dt) * 0.5;
        this.drag.t = now;
        this.drag.lastX = e.clientX;
        this.angle = this.drag.angle + (e.clientX - this.drag.x) * 0.012;
      });
      const end = () => {
        if (!this.drag) return;
        // a drag that stopped before letting go doesn't fling
        if (performance.now() - this.drag.t > 120) this.vel = 0;
        this.drag = null;
      };
      this.canvas.addEventListener('pointerup', end);
      this.canvas.addEventListener('pointercancel', end);
    }

    tick(seconds, delta) {
      const dt = Math.min(0.1, delta || 0);
      // turning: drag to spin, a fling carries on and eases back to the slow turn
      if (!this.drag) {
        const cruise = this.autoSpin && !calm.matches ? this.spinSpeed : 0;
        this.vel += (cruise - this.vel) * Math.min(1, dt * 1.6);
        this.angle += this.vel * dt;
      }
      this.v.playerWrapper.rotation.y = this.angle;
      const rate = dt > 0 ? (this.angle - this.lastAngle) / dt : 0;
      this.spinRate += (rate - this.spinRate) * Math.min(1, dt * 6);
      this.lastAngle = this.angle;

      // a relaxed idle: breathing arms, a head that looks around a little
      const skin = this.player.skin;
      const t = seconds;
      skin.leftArm.rotation.z = Math.cos(t * 1.6) * 0.035 + Math.PI * 0.02;
      skin.rightArm.rotation.z = -Math.cos(t * 1.6) * 0.035 - Math.PI * 0.02;
      skin.leftArm.rotation.x = Math.sin(t * 0.9) * 0.04;
      skin.rightArm.rotation.x = -Math.sin(t * 0.9) * 0.04;
      skin.head.rotation.y = Math.sin(t * 0.31) * 0.22;
      skin.head.rotation.x = Math.sin(t * 0.47) * 0.06 - 0.03;

      const ticks = (t * 1000) / TICK_MS;
      for (const slot of Object.values(this.slots)) {
        for (const o of slot.objects) {
          placePart(o.part, ticks, o.node.matrix);
          o.node.matrixWorldNeedsUpdate = true;
        }
      }
      const room = this.slots.back && this.slots.back.objects.length ? 12 : 100;
      this.cape.update(t, this.spinRate, room);
      this.aura.update(ticks, this.v.camera);
    }

    setSkin(url, slim) {
      if (!url) return Promise.resolve();
      return this.v.loadSkin(url, { model: slim ? 'slim' : 'default' }).catch(() => {});
    }

    /** The player's own Mojang cape (shown when no Stellar cape is worn). */
    async setMojangCape(url) {
      this.mojangCape = url || null;
      await this.updateCape();
    }

    async updateCape() {
      const token = (this.tokens.cape = (this.tokens.cape || 0) + 1);
      const id = this.outfit.cape;
      let canvas = null;
      try {
        if (id) canvas = artCapeCanvas(await loadImage(`shop/pictures/${id.toLowerCase()}.png`));
        else if (this.mojangCape) canvas = mojangCapeCanvas(await loadImage(this.mojangCape));
      } catch {
        canvas = null;
      }
      if (token !== this.tokens.cape) return;
      this.cape.setTexture(canvas);
      this.applyCapeSpread();
    }

    /** Back items sit on top of a cape: nudged back and out (the game's capeSpread). */
    applyCapeSpread() {
      const cape = this.cape.group.visible;
      const objects = this.slots.back ? this.slots.back.objects : [];
      for (const o of objects) {
        if (o.part.anchor !== 'BODY') continue;
        o.holder.position.set(cape ? o.part.capeSpread : 0, 0, cape ? -0.75 : 0);
      }
    }

    anchorFor(name) {
      if (name === 'HEAD') return this.player.skin.head;
      if (name === 'BODY') return this.bodyAnchor;
      return this.player.skin; // ROOT: the neck, not turning with the head or body
    }

    async setSlot(slot, id) {
      const current = this.slots[slot];
      // A newer call always wins, even one that keeps what's shown: it cancels a model still loading
      // (hovering an item and leaving it before its model arrived must not put it on).
      const token = (this.tokens[slot] = (this.tokens[slot] || 0) + 1);
      if ((current?.id || null) === (id || null)) return;
      let data = null;
      if (id) {
        try {
          data = await model(id);
        } catch {
          data = null;
        }
      }
      if (token !== this.tokens[slot]) return;
      if (current) for (const o of current.objects) o.holder.removeFromParent();
      const mats = voxelMaterials();
      const objects = [];
      for (const part of data ? data.parts : []) {
        const holder = new THREE.Group();
        const node = new THREE.Group();
        node.matrixAutoUpdate = false;
        for (const { geo, group } of part.geometries) {
          const mesh = new THREE.Mesh(geo, mats[group]);
          if (group === GLASS) mesh.renderOrder = 5;
          node.add(mesh);
        }
        holder.add(node);
        this.anchorFor(part.anchor).add(holder);
        objects.push({ part, holder, node });
      }
      this.slots[slot] = { id: id || null, objects };
      if (slot === 'back') this.applyCapeSpread();
    }

    /** What to wear: { cape, hat, back, pet, aura }, each a cosmetic id or nothing. */
    setOutfit(outfit = {}) {
      const prev = this.outfit;
      this.outfit = { ...outfit };
      const jobs = ['hat', 'back', 'pet'].map((slot) => this.setSlot(slot, outfit[slot]));
      if (prev.cape !== outfit.cape || !this.capeReady) {
        this.capeReady = true;
        jobs.push(this.updateCape());
      }
      this.aura.id = outfit.aura || null;
      return Promise.all(jobs);
    }

    setSize(width, height) {
      this.width = width;
      this.height = height;
      this.v.setSize(width, height);
    }

    /** Stops drawing (off screen) or starts again. */
    set paused(value) {
      this.wantPaused = !!value;
      this.applyPause();
    }

    get paused() {
      return this.wantPaused;
    }

    applyPause() {
      const pause = this.wantPaused || (asleep && performance.now() - this.madeAt > SETTLE_MS);
      if (this.v.renderPaused !== pause) this.v.renderPaused = pause;
    }

    dispose() {
      viewers.delete(this);
      this.cape.dispose();
      this.aura.dispose();
      this.v.dispose();
    }
  }

  return {
    supported: true,
    create: (opts) => new Viewer(opts),
    /** Starts loading a model before it's needed. */
    preload: (id) => model(id).catch(() => null),
  };
})();
window.Player3D = Player3D;
