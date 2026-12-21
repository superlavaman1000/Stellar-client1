'use strict';
// Minimal PNG read/write (8-bit RGBA, no interlace) for the item skin generator. Pixels are 0xAARRGGBB numbers.
const zlib = require('zlib');

const CRC = (() => {
  const t = new Int32Array(256);
  for (let n = 0; n < 256; n++) {
    let c = n;
    for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    t[n] = c;
  }
  return t;
})();
function crc32(buf) {
  let c = -1;
  for (let i = 0; i < buf.length; i++) c = CRC[(c ^ buf[i]) & 0xff] ^ (c >>> 8);
  return (c ^ -1) >>> 0;
}
function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length);
  const td = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(td));
  return Buffer.concat([len, td, crc]);
}

/** Encodes w x h pixels (array of 0xAARRGGBB) as a PNG file. */
function encode(w, h, px) {
  const raw = Buffer.alloc((w * 4 + 1) * h);
  for (let y = 0; y < h; y++) {
    raw[y * (w * 4 + 1)] = 0;
    for (let x = 0; x < w; x++) {
      const p = px[y * w + x] >>> 0;
      const o = y * (w * 4 + 1) + 1 + x * 4;
      raw[o] = (p >>> 16) & 255;
      raw[o + 1] = (p >>> 8) & 255;
      raw[o + 2] = p & 255;
      raw[o + 3] = (p >>> 24) & 255;
    }
  }
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(w, 0);
  ihdr.writeUInt32BE(h, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(raw, { level: 9 })), chunk('IEND', Buffer.alloc(0))]);
}

/** Decodes an 8-bit PNG (RGBA, RGB, grey, grey+alpha or palette) to {w, h, px}. */
function decode(buf) {
  let o = 8, w, h, depth, type, plte, trns;
  const idat = [];
  while (o < buf.length) {
    const len = buf.readUInt32BE(o);
    const t = buf.toString('ascii', o + 4, o + 8);
    const d = buf.subarray(o + 8, o + 8 + len);
    if (t === 'IHDR') { w = d.readUInt32BE(0); h = d.readUInt32BE(4); depth = d[8]; type = d[9]; }
    else if (t === 'PLTE') plte = d;
    else if (t === 'tRNS') trns = d;
    else if (t === 'IDAT') idat.push(d);
    o += 12 + len;
  }
  const raw = zlib.inflateSync(Buffer.concat(idat));
  const ch = { 0: 1, 2: 3, 3: 1, 4: 2, 6: 4 }[type];
  if (depth !== 8 && type !== 3) throw new Error('Only 8-bit PNGs');
  const bpp = type === 3 ? depth / 8 : ch;
  const stride = Math.ceil((w * ch * depth) / 8);
  const out = new Uint8Array(stride * h);
  const bp = Math.max(1, Math.floor(bpp));
  for (let y = 0; y < h; y++) {
    const f = raw[y * (stride + 1)];
    for (let x = 0; x < stride; x++) {
      const r = raw[y * (stride + 1) + 1 + x];
      const a = x >= bp ? out[y * stride + x - bp] : 0;
      const b = y > 0 ? out[(y - 1) * stride + x] : 0;
      const c = x >= bp && y > 0 ? out[(y - 1) * stride + x - bp] : 0;
      let v;
      if (f === 0) v = r; else if (f === 1) v = r + a; else if (f === 2) v = r + b; else if (f === 3) v = r + ((a + b) >> 1);
      else { const p = a + b - c, pa = Math.abs(p - a), pb = Math.abs(p - b), pc = Math.abs(p - c); v = r + (pa <= pb && pa <= pc ? a : pb <= pc ? b : c); }
      out[y * stride + x] = v & 255;
    }
  }
  const px = new Array(w * h);
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    let r, g, b, a = 255;
    if (type === 3) {
      let i;
      if (depth === 8) i = out[y * stride + x];
      else { const bitpos = x * depth; i = (out[y * stride + (bitpos >> 3)] >> (8 - depth - (bitpos & 7))) & ((1 << depth) - 1); }
      r = plte[i * 3]; g = plte[i * 3 + 1]; b = plte[i * 3 + 2]; a = trns && i < trns.length ? trns[i] : 255;
    } else {
      const q = y * stride + x * ch;
      if (ch >= 3) { r = out[q]; g = out[q + 1]; b = out[q + 2]; if (ch === 4) a = out[q + 3]; }
      else { r = g = b = out[q]; if (ch === 2) a = out[q + 1]; }
    }
    px[y * w + x] = ((a << 24) | (r << 16) | (g << 8) | b) >>> 0;
  }
  return { w, h, px };
}

module.exports = { encode, decode };
