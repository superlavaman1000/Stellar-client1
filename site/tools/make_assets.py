#!/usr/bin/env python3
"""Makes the site's images (screenshots, icons, OG image) into site/assets/. Needs Pillow; run it by hand
when screenshots or branding change and commit the output. build.py itself needs only the standard library.

    python site/tools/make_assets.py --game <dir with game-test screenshots> --launcher <dir with launcher shots>

Game screenshots are matched by name without the NNNN_ prefix (the newest file wins), e.g. the mod's
client game test writes build/run/clientGameTest/screenshots/0287_stellar-91-title-1920x1080.png.
"""
import argparse
import json
import re
import shutil
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

SITE = Path(__file__).resolve().parents[1]
REPO = SITE.parent
OUT = SITE / "assets" / "img"

# name -> ("game" | "launcher", file name or relative path)
SHOTS = {
    "launcher-home": ("launcher", "launcher-feather/shots-after/01-home.png"),
    "launcher-library": ("launcher", "launcher-feather/shots-after/03-instance.png"),
    "launcher-browse": ("launcher", "shots/12-shaders.png"),
    "launcher-pvp": ("launcher", "pvpstyles-launcher/01-styles.png"),
    "launcher-store": ("launcher", "pvptest/shots6/store.png"),
    "title": ("game", "stellar-91-title-1920x1080.png"),
    "menu": ("game", "stellar-92-menu-1080p-scale3.png"),
    "hud-editor": ("game", "stellar-93-hud-1080p.png"),
    "wardrobe": ("game", "stellar-94-wardrobe-1080p.png"),
    "minimap": ("game", "stellar-50-minimap.png"),
    "worldmap": ("game", "stellar-52-world-map.png"),
    "waypoint-editor": ("game", "stellar-66-waypoint-editor.png"),
    "freelook": ("game", "stellar-55-freelook.png"),
    "clear-water": ("game", "stellar-65-clear-water.png"),
    "block-outline": ("game", "cv-3-block-outline-fill.png"),
    "chat": ("game", "stellar-25-chat.png"),
    "practice": ("game", "stellar-94-practice.png"),
    "insights": ("game", "stellar-94-insights.png"),
    "shield": ("game", "stellar-62-shield-ready.png"),
    "social": ("game", "stellar-94-social-1080p.png"),
    "workshop": ("game", "stellar-94-workshop.png"),
    "studio": ("game", "stellar-94-studio-1080p.png"),
    "shulker": ("game", "stellar-26-shulker-preview.png"),
}
WIDTHS = [640, 1280]


def find_game(game_dir: Path, name: str) -> Path:
    hits = [p for p in game_dir.glob("*.png") if re.sub(r"^\d+_", "", p.name) == name]
    if not hits:
        raise SystemExit(f"game screenshot not found: {name}")
    return max(hits, key=lambda p: p.stat().st_mtime)


def save_webp(im, path, q=82):
    im.save(path, "WEBP", quality=q, method=6)


def shots(game_dir, launcher_dir):
    out = OUT / "shots"
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    manifest = {}
    for name, (kind, rel) in SHOTS.items():
        src = find_game(game_dir, rel) if kind == "game" else launcher_dir / rel
        im = Image.open(src).convert("RGB")
        w, h = im.size
        files = []
        for tw in WIDTHS:
            if tw >= w:
                continue
            r = im.resize((tw, round(h * tw / w)), Image.LANCZOS)
            fn = f"{name}-{tw}.webp"
            save_webp(r, out / fn)
            files.append([fn, tw])
        top = min(w, 1600)
        r = im if top == w else im.resize((top, round(h * top / w)), Image.LANCZOS)
        fn = f"{name}-{top}.webp"
        save_webp(r, out / fn)
        files.append([fn, top])
        manifest[name] = {"w": r.size[0], "h": r.size[1], "files": files, "source": src.name}
        print(f"{name}: {src.name} {w}x{h} -> {[f for f, _ in files]}")
    (out / "manifest.json").write_text(json.dumps(manifest, indent=1), encoding="utf-8")


def trimmed(path):
    im = Image.open(path).convert("RGBA")
    return im.crop(im.getbbox())


def brand():
    OUT.mkdir(parents=True, exist_ok=True)
    logo = trimmed(REPO / "branding/logo.png")
    word = trimmed(REPO / "branding/wordmark.png")
    icon = Image.open(REPO / "launcher/assets/icon.png").convert("RGBA")

    def square(im, size, pad=0.0, bg=None):
        canvas = Image.new("RGBA", (size, size), bg or (0, 0, 0, 0))
        inner = round(size * (1 - 2 * pad))
        r = im.copy()
        r.thumbnail((inner, inner), Image.LANCZOS)
        canvas.alpha_composite(r, ((size - r.size[0]) // 2, (size - r.size[1]) // 2))
        return canvas

    square(logo, 64).save(OUT / "logo-64.png", optimize=True)
    square(logo, 256).save(OUT / "logo-256.png", optimize=True)
    square(logo, 32).save(OUT / "favicon-32.png", optimize=True)
    square(logo, 48).save(OUT / "favicon.ico", sizes=[(16, 16), (32, 32), (48, 48)])
    square(logo, 180, pad=0.12, bg=(9, 9, 15, 255)).convert("RGB").save(OUT / "apple-touch-icon.png", optimize=True)
    square(icon, 192).save(OUT / "icon-192.png", optimize=True)
    square(icon, 512).save(OUT / "icon-512.png", optimize=True)
    for name, h in (("wordmark-small.png", 78), ("wordmark-hero.png", 440)):
        r = word.resize((round(word.size[0] * h / word.size[1]), h), Image.LANCZOS)
        r.save(OUT / name, optimize=True)
        print(name, r.size)

    bg = Image.open(REPO / "launcher/src/renderer/img/end/end_forest.jpg").convert("RGB")
    save_webp(bg, OUT / "bg-end.webp", q=72)

    press = SITE / "assets" / "press"
    press.mkdir(parents=True, exist_ok=True)
    shutil.copy(REPO / "branding/logo.png", press / "stellar-logo.png")
    shutil.copy(REPO / "branding/wordmark.png", press / "stellar-wordmark.png")
    shutil.copy(REPO / "launcher/assets/icon.png", press / "stellar-icon.png")

    # Open Graph image, 1200x630
    W, H = 1200, 630
    og = bg.resize((W, round(bg.size[1] * W / bg.size[0])), Image.LANCZOS).crop((0, 0, W, H)).convert("RGBA")
    og = og.filter(ImageFilter.GaussianBlur(2))
    shade = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(shade)
    for y in range(H):
        a = int(150 + 70 * (y / H))
        d.line([(0, y), (W, y)], fill=(9, 9, 15, a))
    og.alpha_composite(shade)
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(glow).ellipse((W / 2 - 420, 60, W / 2 + 420, 470), fill=(139, 92, 246, 110))
    og.alpha_composite(glow.filter(ImageFilter.GaussianBlur(90)))
    wm = word.resize((760, round(word.size[1] * 760 / word.size[0])), Image.LANCZOS)
    og.alpha_composite(wm, ((W - wm.size[0]) // 2, 150))
    fonts = REPO / "launcher/src/renderer/fonts"
    f1 = ImageFont.truetype(str(fonts / "NunitoSans-ExtraBold.ttf"), 64)
    f2 = ImageFont.truetype(str(fonts / "NunitoSans-SemiBold.ttf"), 30)
    dd = ImageDraw.Draw(og)
    for text, font, y, fill in (("Light Years Ahead.", f1, 150 + wm.size[1] + 24, (255, 255, 255, 255)),
                                ("Free Minecraft: Java Edition client for Windows", f2, 150 + wm.size[1] + 112, (205, 200, 230, 255))):
        tw = dd.textlength(text, font=font)
        dd.text(((W - tw) / 2, y), text, font=font, fill=fill)
    og.convert("RGB").save(OUT / "og.png", optimize=True)
    print("og.png", og.size)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--game", type=Path, help="folder with the mod's game-test screenshots")
    ap.add_argument("--launcher", type=Path, help="folder holding the launcher screenshot folders")
    a = ap.parse_args()
    brand()
    if a.game and a.launcher:
        shots(a.game, a.launcher)


if __name__ == "__main__":
    main()
