#!/usr/bin/env node
'use strict';
// Draws the PvP Styles icons: one original 16x16 pixel-art icon per style, shaded from the top left, with
// the same 1px dark outline added around every shape. Writes them to the mod
// (src/main/resources/assets/stellar/textures/gui/pvp/<style id>.png) and the launcher
// (launcher/src/renderer/img/pvp/<style id>.png).
//   node tools/pvp-icons/make-pvp-icons.js                 (from the repo root)
//   node tools/pvp-icons/make-pvp-icons.js --sheet out.png (also writes an 8x preview sheet on dark tiles)
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

const N = 16;
const OUTLINE = 0x140f1c;
const P = {
  // netherite
  N: 0x988ea3, n: 0x685e72, m: 0x463d4f,
  // steel
  S: 0xf4f6fa, s: 0xbfc5d2, t: 0x7f879a,
  // wood
  W: 0xd39a5a, w: 0x93602f, v: 0x5e3b1c,
  // gold
  G: 0xfff09a, g: 0xf5bd32, h: 0xb8761a,
  // red
  R: 0xff7a6a, r: 0xe0352f, e: 0x951d22,
  // green
  L: 0x9ae35f, l: 0x5fae3c, j: 0x3b7a2b,
  // dirt
  D: 0xb07a4c, d: 0x7d5434, f: 0x553620,
  // end crystal: glass and pink core
  C: 0xeefaff, c: 0xa3dcf2, b: 0x5d97c6,
  Q: 0xffb0ea, q: 0xe158b5, u: 0x8f2a78,
  // stellar purple
  V: 0xc8a8ff, p: 0x8f5ff0, o: 0x5a34b0,
  // white
  X: 0xffffff,
};

function grid() {
  const g = [];
  for (let y = 0; y < N; y++) g.push(new Array(N).fill(null));
  return g;
}
function set(g, x, y, c) {
  if (x >= 0 && y >= 0 && x < N && y < N) g[y][x] = c;
}
function rows(g, x0, y0, lines) {
  lines.forEach((line, dy) => {
    [...line].forEach((ch, dx) => {
      if (ch !== '.' && ch !== ' ') set(g, x0 + dx, y0 + dy, ch);
    });
  });
}

// ------------------------------------------------------------------ the icons

const ICONS = {};

// Sword: a dark netherite blade, tip top right, wooden grip and a heavy guard.
ICONS.sword = () => {
  const g = grid();
  for (let x = 7; x <= 13; x++) {
    set(g, x, 15 - x, 'N');
    set(g, x, 16 - x, 'n');
    set(g, x + 1, 16 - x, 'm');
  }
  set(g, 14, 1, 'N');
  set(g, 14, 2, 'm');
  set(g, 9, 6, 'X'); set(g, 11, 4, 'X');
  // guard
  rows(g, 3, 6, ['N.....', '.Nn...', '..nm..', '...nm.', '....mm']);
  set(g, 3, 7, 'n'); set(g, 8, 11, 'm');
  // grip and pommel
  set(g, 5, 10, 'W'); set(g, 4, 11, 'W'); set(g, 5, 11, 'w'); set(g, 4, 12, 'w'); set(g, 3, 12, 'W');
  set(g, 3, 13, 'v');
  rows(g, 1, 13, ['NN', 'nm']);
  return g;
};

// Axe: netherite head on a long handle, handle bottom left.
ICONS.axe = () => {
  const g = grid();
  for (let i = 0; i < 9; i++) { set(g, 3 + i, 13 - i, i % 2 ? 'w' : 'W'); set(g, 4 + i, 13 - i, 'v'); }
  rows(g, 4, 1, [
    'S.......',
    'SNN.....',
    'SNNnn...',
    'SNnnnnnm',
    'SNnnnnmm',
    'SNnnm...',
    'SNm.....',
    'S.......',
  ]);
  set(g, 4, 1, 'X'); set(g, 4, 8, 's');
  // handle top end and pommel
  set(g, 12, 3, 'W'); set(g, 13, 2, 'v');
  rows(g, 2, 13, ['nm', 'm.']);
  return g;
};

// Mace: a heavy flanged head on a short handle.
ICONS.mace = () => {
  const g = grid();
  rows(g, 7, 1, [
    '..n.n...',
    '.NNNnn..',
    'nNSsnmm.',
    '.NstnmN.',
    'nnnnmmm.',
    '.nmmmm..',
    '..m.m...',
  ]);
  set(g, 13, 4, 'n');
  for (let i = 0; i < 6; i++) { set(g, 3 + i, 13 - i, i % 2 ? 'w' : 'W'); set(g, 4 + i, 13 - i, 'v'); }
  rows(g, 2, 13, ['gh', 'h.']);
  return g;
};

// Spear: a long shaft with a steel leaf blade, tip top right.
ICONS.spear = () => {
  const g = grid();
  for (let i = 0; i < 9; i++) { set(g, 2 + i, 13 - i, i % 2 ? 'w' : 'W'); set(g, 3 + i, 13 - i, 'v'); }
  rows(g, 9, 1, [
    '....SS',
    '..SSSt',
    '.SSsst',
    '.Ssst.',
    '..sst.',
    '..tt..',
  ]);
  // collar
  set(g, 9, 5, 'g'); set(g, 10, 6, 'h'); set(g, 9, 6, 'g');
  set(g, 14, 1, 'X');
  rows(g, 1, 13, ['tt', 't.']);
  return g;
};

// Crystal: an end crystal, a pink core in a glass cube, on its dark base.
ICONS.crystal = () => {
  const g = grid();
  rows(g, 3, 1, [
    '....cC....',
    '..cCCCCc..',
    '.cCcQQccb.',
    'cCcQXqqcbb',
    'cCQQQqqubb',
    'ccqQqqqubb',
    '.cbqquubb.',
    '..bbuubb..',
    '....bb....',
  ]);
  rows(g, 2, 11, [
    '..nnnnnnnn..',
    'NNNNnnnnnnmm',
    'nnnnnnmmmmmm',
    '.mmmmmmmmmm.',
  ]);
  set(g, 5, 11, 'q'); set(g, 9, 11, 'q');
  return g;
};

// Splash potion: round bottle, red healing liquid, cork.
function potion(g, x0, y0, small) {
  if (small) {
    rows(g, x0, y0, [
      '.WW.',
      '.cc.',
      'cRRb',
      'RrrB',
      '.eb.',
    ].map((l) => l.replace('B', 'e')));
    return;
  }
  rows(g, x0, y0, [
    '...ww...',
    '...WW...',
    '...cC...',
    '..cCCb..',
    '.cCXRRb.',
    'cCRRRrrb',
    'cRRrrrre',
    'cRrrrree',
    '.rrrree.',
    '..eeee..',
  ]);
}
ICONS.pot = () => {
  const g = grid();
  potion(g, 4, 3, false);
  // splash sparkle
  set(g, 13, 2, 'C'); set(g, 2, 4, 'C'); set(g, 13, 13, 'c');
  return g;
};

// NethPot: a netherite helmet with a healing potion in front of it.
ICONS.nethpot = () => {
  const g = grid();
  rows(g, 1, 1, [
    '...NNNN...',
    '.NNNnnnnm.',
    'NNnnnnnnmm',
    'Nnnnnnnnmm',
    'Nnmmmmmmmm',
    'Nn......mm',
    'Nn......mm',
    'nm......m.',
  ]);
  set(g, 3, 2, 'X'); set(g, 2, 3, 'S');
  // potion bottom right
  rows(g, 10, 8, [
    '..w..',
    '..W..',
    '.cCb.',
    'cCRRb',
    'cRRre',
    'cRrre',
    '.ree.',
  ]);
  set(g, 11, 11, 'X');
  return g;
};

// UHC: a golden apple.
ICONS.uhc = () => {
  const g = grid();
  rows(g, 7, 1, ['.v', 'v.']);
  rows(g, 9, 1, ['LL', 'Lj']);
  rows(g, 2, 3, [
    '..ggg.ggg...',
    '.gGGggggggh.',
    'gGXGggggghhh',
    'gGGgggggghhh',
    'gGggggggghhh',
    'gggggggghhhh',
    'gggggggghhh.',
    '.gggggghhhh.',
    '.hgghhhhhhh.',
    '..hhh.hhhh..',
  ]);
  set(g, 3, 5, 'X');
  return g;
};

// SMP: a grass block seen from above at an angle.
ICONS.smp = () => {
  const g = grid();
  rows(g, 1, 1, [
    '......LL......',
    '....LLLLLL....',
    '..LLLLLLLLLL..',
    'LLLLLLLLLLLLLL',
    'lLLLLLLLLLLLLj',
    'lllLLLLLLLLjjj',
    'dlllllLLjjjjjf',
    'ddlldllljjfjff',
    'dDdddddfffffff',
    'dddDdddfffdfff',
    'dddddDdffffff.',
    '.dDddddffdff..',
    '...dddDfff....',
    '.....ddf......',
  ]);
  set(g, 5, 3, 'l'); set(g, 9, 2, 'l'); set(g, 10, 4, 'l');
  return g;
};

// Cart: a minecart with a TNT block in it.
ICONS.cart = () => {
  const g = grid();
  rows(g, 4, 1, [
    'rRRRRrre',
    'rRRRrree',
    'SXSXSSXs',
    'SXSSSXXs',
    'reRrreee',
    'rrreeeee',
  ]);
  rows(g, 1, 6, [
    'ss..........ss',
    'sSssssssssssst',
    'sStttttttttttt',
    'sSssssssssssst',
    '.ssssssssssst.',
    '..tttttttttt..',
  ]);
  rows(g, 3, 12, ['nn......nn', 'nm......nm']);
  set(g, 3, 12, 'N'); set(g, 11, 12, 'N');
  return g;
};

// Hypixel & Duels: two steel swords crossed.
function blade(g, dir) {
  // dir 1: tip top right, handle bottom left. dir -1: mirrored.
  const X = (x) => (dir > 0 ? x : N - 1 - x);
  for (let x = 6; x <= 13; x++) {
    set(g, X(x), 15 - x, dir > 0 ? 'S' : 's');
    set(g, X(x), 16 - x, dir > 0 ? 's' : 't');
  }
  set(g, X(14), 1, 'S');
  rows2(g, X, 2, 8, ['N...', '.Nn.', '..nm']);
  set(g, X(4), 11, 'W'); set(g, X(3), 12, 'w');
  set(g, X(2), 13, 'g'); set(g, X(1), 14, 'h');
}
function rows2(g, X, x0, y0, lines) {
  lines.forEach((line, dy) => [...line].forEach((ch, dx) => { if (ch !== '.') set(g, X(x0 + dx), y0 + dy, ch); }));
}
ICONS.hypixel = () => {
  const g = grid();
  blade(g, -1);
  blade(g, 1);
  return g;
};

// All PvP: Stellar's badge, a purple shield with a gold rim and a star.
ICONS.general = () => {
  const g = grid();
  rows(g, 2, 1, [
    'gggggggggggg',
    'gVVVVVppppph',
    'gVVVVGpppooh',
    'gVVVVGGpoooh',
    'gVGGGGGGGGoh',
    'gVpGGXGGGooh',
    'gVppGGGGoooh',
    '.gppGGoGGoh.',
    '.gpGGoooGGh.',
    '..gpoooooh..',
    '..ghoooohh..',
    '...ghoohh...',
    '....ghhh....',
    '.....hh.....',
  ]);
  return g;
};

// ------------------------------------------------------------------ outline + png

function withOutline(g) {
  const out = g.map((r) => r.slice());
  for (let y = 0; y < N; y++) {
    for (let x = 0; x < N; x++) {
      if (g[y][x]) continue;
      let near = false;
      for (const [dx, dy] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        const nx = x + dx;
        const ny = y + dy;
        if (nx >= 0 && ny >= 0 && nx < N && ny < N && g[ny][nx]) near = true;
      }
      if (near) out[y][x] = 'k';
    }
  }
  return out;
}

const CRC = (() => {
  const t = new Uint32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[n] = c >>> 0;
  }
  return (buf) => {
    let c = 0xffffffff;
    for (const b of buf) c = t[(c ^ b) & 0xff] ^ (c >>> 8);
    return (c ^ 0xffffffff) >>> 0;
  };
})();
function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(CRC(td));
  return Buffer.concat([len, td, crc]);
}
function png(w, h, rgba) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) rgba.copy(raw, y * (w * 4 + 1) + 1, y * w * 4, (y + 1) * w * 4);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0);
  ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}
function pixels(g) {
  const buf = Buffer.alloc(N * N * 4);
  for (let y = 0; y < N; y++) {
    for (let x = 0; x < N; x++) {
      const ch = g[y][x];
      if (!ch) continue;
      const rgb = ch === 'k' ? OUTLINE : P[ch];
      if (rgb === undefined) throw new Error(`unknown colour ${ch}`);
      const i = (y * N + x) * 4;
      buf[i] = (rgb >> 16) & 255;
      buf[i + 1] = (rgb >> 8) & 255;
      buf[i + 2] = rgb & 255;
      buf[i + 3] = 255;
    }
  }
  return buf;
}

const repo = path.join(__dirname, '..', '..');
const outs = [
  path.join(repo, 'src/main/resources/assets/stellar/textures/gui/pvp'),
  path.join(repo, 'launcher/src/renderer/img/pvp'),
];
const made = {};
for (const [id, draw] of Object.entries(ICONS)) made[id] = pixels(withOutline(draw()));
for (const dir of outs) {
  fs.mkdirSync(dir, { recursive: true });
  for (const [id, buf] of Object.entries(made)) fs.writeFileSync(path.join(dir, `${id}.png`), png(N, N, buf));
}
console.log(`Wrote ${Object.keys(made).length} icons: ${Object.keys(made).join(', ')}`);

const sheetAt = process.argv.indexOf('--sheet');
if (sheetAt > 0) {
  // Each icon at 1x, 2x and 8x on the in-game tile colour, one row per icon.
  const ids = Object.keys(made);
  const tile = 8 * N + 16;
  const W = tile + 2 * N + 8 + N + 8 + 8;
  const H = ids.length * tile;
  const sheet = Buffer.alloc(W * H * 4);
  const put = (x, y, rgb) => {
    const i = (y * W + x) * 4;
    sheet[i] = (rgb >> 16) & 255; sheet[i + 1] = (rgb >> 8) & 255; sheet[i + 2] = rgb & 255; sheet[i + 3] = 255;
  };
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) put(x, y, Math.floor(y / tile) % 2 ? 0x2a2440 : 0x322a4c);
  ids.forEach((id, r) => {
    const buf = made[id];
    const draw = (ox, oy, s) => {
      for (let y = 0; y < N; y++) for (let x = 0; x < N; x++) {
        const i = (y * N + x) * 4;
        if (!buf[i + 3]) continue;
        const rgb = (buf[i] << 16) | (buf[i + 1] << 8) | buf[i + 2];
        for (let a = 0; a < s; a++) for (let b = 0; b < s; b++) put(ox + x * s + a, oy + y * s + b, rgb);
      }
    };
    draw(8, r * tile + 8, 8);
    draw(tile, r * tile + 8, 2);
    draw(tile + 2 * N + 8, r * tile + 8, 1);
  });
  fs.writeFileSync(process.argv[sheetAt + 1], png(W, H, sheet));
}
