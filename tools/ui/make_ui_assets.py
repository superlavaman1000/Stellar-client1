"""Builds the generated assets of Stellar's UI toolkit (com.stellarclient.ui).

    python tools/ui/make_ui_assets.py [fonts] [icons] [backdrops]      (no argument = all three)

fonts      assets/stellar/font/ui_<role>_<scale>.json: one ttf font per text role and GUI scale 1..6,
           so glyphs are rasterised at exactly the pixel size they are drawn at (crisp, never resampled).
           The role table must match com.stellarclient.ui.text.TextRole.
icons      assets/stellar/textures/gui/icons/<weight>_<px>.png atlases + icons.json, rendered from the
           Phosphor SVGs in tools/ui/icons/svg/<weight>/ (white shapes, alpha only, so tinting is exact).
           Needs resvg_py: pass its folder with --pylib <dir> if it is not installed.
           To add an icon: put <name>.svg into svg/fill, svg/regular and svg/bold, then rerun "icons".
backdrops  assets/stellar/textures/gui/title/bg/blur/<name>.png: small, strongly blurred copies of the
           title backgrounds, used as "frosted glass" inside panels; plus the .png.mcmeta files that
           give the backgrounds linear filtering.
"""
import io
import json
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "stellar")
ICON_SRC = os.path.join(ROOT, "tools", "ui", "icons", "svg")

# role -> (ttf file, em size in GUI pixels). Keep in sync with TextRole.java.
ROLES = {
    "caption": ("nunito_sans_semibold.ttf", 6.5),
    "small": ("nunito_sans_regular.ttf", 7.0),
    "body": ("nunito_sans_regular.ttf", 8.0),
    "label": ("nunito_sans_semibold.ttf", 7.5),
    "strong": ("nunito_sans_bold.ttf", 7.5),
    "button": ("nunito_sans_semibold.ttf", 8.5),
    "subtitle": ("nunito_sans_bold.ttf", 8.5),
    "title": ("nunito_sans_bold.ttf", 10.0),
    "heading": ("nunito_sans_bold.ttf", 12.0),
    "display": ("nunito_sans_extrabold.ttf", 18.0),
}
MAX_SCALE = 6

# weight -> atlas pixel sizes
ATLASES = {"fill": [32, 64, 128], "regular": [32, 64], "bold": [32, 64]}
COLUMNS = 16

BACKDROPS = ["end_forest", "end_pillars", "end_storm", "end_grove"]
BLUR_WIDTH = 480
BLUR_RADIUS = 7


def fonts():
    out = os.path.join(ASSETS, "font")
    count = 0
    for role, (ttf, size) in ROLES.items():
        for scale in range(1, MAX_SCALE + 1):
            data = {"providers": [
                {"type": "ttf", "file": "stellar:" + ttf, "size": size, "oversample": float(scale),
                 "shift": [0.0, 0.0], "skip": ""},
                {"type": "reference", "id": "minecraft:default"},
            ]}
            with open(os.path.join(out, f"ui_{role}_{scale}.json"), "w", newline="\n") as f:
                json.dump(data, f, indent=2)
                f.write("\n")
            count += 1
    print("fonts:", count, "json files")


def icons():
    import resvg_py
    from PIL import Image

    out = os.path.join(ASSETS, "textures", "gui", "icons")
    os.makedirs(out, exist_ok=True)
    names = sorted(n[:-4] for n in os.listdir(os.path.join(ICON_SRC, "fill")) if n.endswith(".svg"))
    for weight in ATLASES:
        have = set(n[:-4] for n in os.listdir(os.path.join(ICON_SRC, weight)))
        missing = [n for n in names if n not in have]
        if missing:
            raise SystemExit(f"{weight} is missing {missing}")
    rows = (len(names) + COLUMNS - 1) // COLUMNS
    for weight, sizes in ATLASES.items():
        for px in sizes:
            pad = max(2, px // 16)
            cell = px + 2 * pad
            sheet = Image.new("RGBA", (COLUMNS * cell, rows * cell), (255, 255, 255, 0))
            for i, name in enumerate(names):
                svg = open(os.path.join(ICON_SRC, weight, name + ".svg"), encoding="utf-8").read()
                svg = svg.replace("currentColor", "#FFFFFF")
                png = bytes(resvg_py.svg_to_bytes(svg_string=svg, width=px, height=px))
                im = Image.open(io.BytesIO(png)).convert("RGBA")
                alpha = im.getchannel("A")
                white = Image.new("RGBA", im.size, (255, 255, 255, 0))
                white.putalpha(alpha)
                sheet.paste(white, ((i % COLUMNS) * cell + pad, (i // COLUMNS) * cell + pad))
            sheet.save(os.path.join(out, f"{weight}_{px}.png"), optimize=True)
            with open(os.path.join(out, f"{weight}_{px}.png.mcmeta"), "w", newline="\n") as f:
                f.write('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')
    index = {"columns": COLUMNS, "names": names,
             "atlases": {w: [{"size": px, "pad": max(2, px // 16)} for px in s] for w, s in ATLASES.items()}}
    with open(os.path.join(out, "icons.json"), "w", newline="\n") as f:
        json.dump(index, f, indent=1)
        f.write("\n")
    print("icons:", len(names), "names,", sum(len(s) for s in ATLASES.values()), "atlases")


def backdrops():
    from PIL import Image, ImageFilter

    bg = os.path.join(ASSETS, "textures", "gui", "title", "bg")
    blur_dir = os.path.join(bg, "blur")
    os.makedirs(blur_dir, exist_ok=True)
    meta = '{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n'
    for name in BACKDROPS:
        im = Image.open(os.path.join(bg, name + ".png")).convert("RGB")
        h = round(im.height * BLUR_WIDTH / im.width)
        small = im.resize((BLUR_WIDTH, h), Image.LANCZOS)
        # Mirror-pad so the blur doesn't darken the edges, blur, then crop back.
        p = BLUR_RADIUS * 3
        padded = _mirror_pad(small, p)
        blurred = padded.filter(ImageFilter.GaussianBlur(BLUR_RADIUS)).crop((p, p, p + BLUR_WIDTH, p + h))
        blurred.save(os.path.join(blur_dir, name + ".png"), optimize=True)
        for path in (os.path.join(bg, name + ".png.mcmeta"), os.path.join(blur_dir, name + ".png.mcmeta")):
            with open(path, "w", newline="\n") as f:
                f.write(meta)
        print("backdrop:", name, im.size, "->", (BLUR_WIDTH, h))


def _mirror_pad(im, p):
    from PIL import Image, ImageOps

    w, h = im.size
    out = Image.new("RGB", (w + 2 * p, h + 2 * p))
    out.paste(im, (p, p))
    out.paste(ImageOps.mirror(im.crop((0, 0, p, h))), (0, p))
    out.paste(ImageOps.mirror(im.crop((w - p, 0, w, h))), (w + p, p))
    top = out.crop((0, p, w + 2 * p, 2 * p))
    out.paste(ImageOps.flip(top), (0, 0))
    bottom = out.crop((0, h, w + 2 * p, h + p))
    out.paste(ImageOps.flip(bottom), (0, h + p))
    return out


def main():
    args = sys.argv[1:]
    if "--pylib" in args:
        i = args.index("--pylib")
        sys.path.insert(0, args[i + 1])
        del args[i:i + 2]
    jobs = args or ["fonts", "icons", "backdrops"]
    for job in jobs:
        {"fonts": fonts, "icons": icons, "backdrops": backdrops}[job]()


main()
