// A 3D Minecraft player made of CSS boxes, textured straight from the skin file.
// Each body part is a box whose six faces show the matching parts of the skin; the outer layer
// (hat, jacket, sleeves, pants) is a slightly larger box around it.
const SkinModel = (() => {
  const K = 7; // screen pixels per skin pixel

  // [faceName, u, v, texW, texH, transform] for a box of w x h x d skin pixels with its texture at (u, v).
  function faces(u, v, w, h, d) {
    const W = w * K, H = h * K, D = d * K;
    return [
      [u + d, v + d, w, h, W, H, `translateZ(${D / 2}px)`],
      [u + 2 * d + w, v + d, w, h, W, H, `rotateY(180deg) translateZ(${D / 2}px)`],
      [u, v + d, d, h, D, H, `rotateY(-90deg) translateZ(${W / 2}px)`],
      [u + d + w, v + d, d, h, D, H, `rotateY(90deg) translateZ(${W / 2}px)`],
      [u + d, v, w, d, W, D, `rotateX(90deg) translateZ(${H / 2}px)`],
      [u + d + w, v, w, d, W, D, `rotateX(-90deg) translateZ(${H / 2}px)`],
    ];
  }

  function box(url, texH, [w, h, d], [u, v], scale) {
    const bg = `background-image:url('${url}');background-size:${64 * K}px ${texH * K}px`;
    const inner = faces(u, v, w, h, d)
      .map(
        ([fu, fv, , , fw, fh, t]) =>
          `<i style="${bg};width:${fw}px;height:${fh}px;left:${-fw / 2}px;top:${-fh / 2}px;background-position:${-fu * K}px ${-fv * K}px;transform:${t}"></i>`
      )
      .join('');
    return `<b class="box" style="transform:scale3d(${scale.join(',')})">${inner}</b>`;
  }

  /**
   * One body part: a pivot point at (x, y) in skin pixels from the top of the head (x = 0 is the middle),
   * an optional swing around that pivot, and the box hanging below or centred on it.
   */
  function part(url, texH, size, uv, overlayUv, x, y, centreY, swing) {
    const [w, h, d] = size;
    const grow = (n, by) => (n + by) / n;
    const pad = size[0] === 8 && size[1] === 8 ? 1 : 0.5; // the hat sticks out further than sleeves
    const base = box(url, texH, size, uv, [1, 1, 1]);
    const over = overlayUv ? box(url, texH, size, overlayUv, [grow(w, pad), grow(h, pad), grow(d, pad)]) : '';
    const rotate = swing ? `rotateX(${swing})` : '';
    return `<b class="part" style="transform:translate3d(${x * K}px,${y * K}px,0) ${rotate} translateY(${centreY * K}px)">${base}${over}</b>`;
  }

  /** The model's HTML. slim: 3-pixel arms (Alex style). texH: 64, or 32 for old skins without a second layer. */
  function html(url, { slim = false, texH = 64 } = {}) {
    const aw = slim ? 3 : 4;
    const legacy = texH === 32;
    const swing = 'calc(var(--swing) * 1)';
    const back = 'calc(var(--swing) * -1)';
    return `
      <div class="skin-model" style="--k:${K}px">
        ${part(url, texH, [8, 8, 8], [0, 0], [32, 0], 0, 4, 0, null)}
        ${part(url, texH, [8, 12, 4], [16, 16], legacy ? null : [16, 32], 0, 14, 0, null)}
        ${part(url, texH, [aw, 12, 4], [40, 16], legacy ? null : [40, 32], -(4 + aw / 2), 8, 6, back)}
        ${part(url, texH, [aw, 12, 4], legacy ? [40, 16] : [32, 48], legacy ? null : [48, 48], 4 + aw / 2, 8, 6, swing)}
        ${part(url, texH, [4, 12, 4], [0, 16], legacy ? null : [0, 32], -2, 20, 6, swing)}
        ${part(url, texH, [4, 12, 4], legacy ? [0, 16] : [16, 48], legacy ? null : [0, 48], 2, 20, 6, back)}
      </div>`;
  }

  return { html, height: 32 * K };
})();
