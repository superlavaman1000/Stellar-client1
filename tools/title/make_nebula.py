"""Renders the Stellar title screen's background textures (white clouds + vignette, tinted in game).

    python tools/title/make_nebula.py

Writes src/main/resources/assets/stellar/textures/gui/title/{nebula_far,nebula_near,vignette}.png.
The clouds are white with alpha so the game can tint them with the current theme's colours.
Seeds are fixed, so the output is the same every run.
"""
import os
import numpy as np
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "stellar", "textures", "gui", "title")
W, H = 512, 288


def smooth_grid(rng, gw, gh, w, h):
    """Random values on a gw x gh grid, upsampled to w x h with smoothstep interpolation."""
    grid = rng.random((gh + 2, gw + 2))
    ys = np.linspace(0, gh, h, endpoint=False)
    xs = np.linspace(0, gw, w, endpoint=False)
    y0 = ys.astype(int)
    x0 = xs.astype(int)
    fy = ys - y0
    fx = xs - x0
    fy = fy * fy * (3 - 2 * fy)
    fx = fx * fx * (3 - 2 * fx)
    a = grid[np.ix_(y0, x0)]
    b = grid[np.ix_(y0, x0 + 1)]
    c = grid[np.ix_(y0 + 1, x0)]
    d = grid[np.ix_(y0 + 1, x0 + 1)]
    top = a + (b - a) * fx[None, :]
    bot = c + (d - c) * fx[None, :]
    return top + (bot - top) * fy[:, None]


def fbm(seed, octaves, base=4, ridged=False):
    rng = np.random.default_rng(seed)
    total = np.zeros((H, W))
    amp, norm = 1.0, 0.0
    for o in range(octaves):
        f = base * (2 ** o)
        n = smooth_grid(rng, f, max(2, round(f * H / W)), W, H)
        if ridged:
            n = 1 - np.abs(n * 2 - 1)
            n = n * n
        total += n * amp
        norm += amp
        amp *= 0.5
    return total / norm


def mask(cx, cy, rx, ry):
    y, x = np.mgrid[0:H, 0:W]
    d = ((x / W - cx) / rx) ** 2 + ((y / H - cy) / ry) ** 2
    return np.clip(1 - d, 0, 1) ** 1.6


def save(name, alpha, lum=None):
    alpha = np.clip(alpha, 0, 1)
    if lum is None:
        lum = 0.78 + 0.22 * alpha
    rgb = np.clip(lum * 255, 0, 255).astype(np.uint8)
    img = np.dstack([rgb, rgb, rgb, (alpha * 255).astype(np.uint8)])
    Image.fromarray(img, "RGBA").save(os.path.join(OUT, name + ".png"), optimize=True)


def main():
    os.makedirs(OUT, exist_ok=True)
    # Far layer: a broad soft cloud behind the middle and right, where the player stands.
    soft = fbm(11, 6, base=4)
    m = np.maximum(mask(0.62, 0.42, 0.60, 0.80), 0.7 * mask(0.88, 0.18, 0.35, 0.45))
    far = np.clip((soft - 0.34) * 3.2, 0, 1) ** 1.3 * m
    save("nebula_far", far)
    # Near layer: thin bright filaments that wind through the cloud.
    ridge = fbm(23, 6, base=4, ridged=True)
    detail = fbm(37, 5, base=5)
    m2 = np.maximum(mask(0.60, 0.46, 0.52, 0.70), 0.7 * mask(0.22, 0.88, 0.40, 0.35))
    near = np.clip((ridge - 0.30) * 2.4, 0, 1) ** 1.4 * np.clip(detail * 2.2 - 0.6, 0, 1) * m2
    save("nebula_near", near)
    # Vignette: dark corners, clear middle.
    y, x = np.mgrid[0:144, 0:256]
    d = np.sqrt(((x / 255 - 0.5) / 0.62) ** 2 + ((y / 143 - 0.5) / 0.58) ** 2)
    v = np.clip((d - 0.45) / 0.55, 0, 1) ** 1.5 * 0.85
    img = np.dstack([np.zeros_like(v, dtype=np.uint8)] * 3 + [(v * 255).astype(np.uint8)])
    Image.fromarray(img, "RGBA").save(os.path.join(OUT, "vignette.png"), optimize=True)
    for n in ("nebula_far", "nebula_near", "vignette"):
        with open(os.path.join(OUT, n + ".png.mcmeta"), "w") as f:
            f.write('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')


if __name__ == "__main__":
    main()
