#!/usr/bin/env python3
"""Builds the Stellar Client website into site/dist/.

Python 3 standard library only. Usage:

    python site/build.py                       # GitHub Pages: https://stellar-client.com/
    python site/build.py --base /              # local preview (python -m http.server --directory site/dist)
    python site/build.py --origin https://example.com --base /   # a custom domain later

Templates (site/templates/*.html, files starting with "_" are layouts/partials) are rendered once per
locale listed in site/i18n/locales.json "build". Every visible string comes from site/i18n/<lang>.json;
long pages come from site/content/<lang>/<page>.html (English is used, with a notice, if a locale lacks one).

Template tags:
    {{t:key}}      escaped string from i18n          {{html:key}}   i18n string as HTML (tags inside are rendered too)
    {{v:name}}     escaped context value              {{raw:name}}   context value as HTML
    {{url:page}}   link to a page in this locale      {{asset:path}} link to a file in assets/
    {{icon:name}}  inline SVG icon
    {% include name %}   templates/_name.html
    {% if name %}...{% else %}...{% endif %}   (also {% if !name %}; not nested)
"""
from __future__ import annotations

import argparse
import hashlib
import html
import json
import re
import os
import shutil
import sys
import urllib.request
from pathlib import Path

SITE = Path(__file__).resolve().parent
REPO = SITE.parent
DIST = SITE / "dist"

# ---- The one place the site's address lives -------------------------------------------------------
DEFAULT_ORIGIN = "https://stellar-client.com"
DEFAULT_BASE = "/"
# ----------------------------------------------------------------------------------------------------

REPO_URL = "https://github.com/superlavaman1000/Stellar-client1"
API_RELEASES = "https://api.github.com/repos/superlavaman1000/Stellar-client1/releases?per_page=10"
STYLES_JSON = REPO / "src/main/resources/assets/stellar/pvp/styles.json"
MODULES_JSON = REPO / "launcher/src/main/stellar-modules.json"

# id -> (output path under /<lang>/, template, content fragment or None)
PAGES = {
    "home": ("", "index.html", None),
    "features": ("features/", "features.html", None),
    "download": ("download/", "download.html", None),
    "pvp-styles": ("pvp-styles/", "pvp-styles.html", None),
    "changelog": ("changelog/", "changelog.html", None),
    "faq": ("faq/", "faq.html", None),
    "support": ("support/", "support.html", None),
    "press": ("press/", "press.html", None),
    "legal": ("legal/", "legal.html", None),
    "privacy": ("legal/privacy/", "legal-page.html", "privacy"),
    "terms": ("legal/terms/", "legal-page.html", "terms"),
    "copyright": ("legal/copyright/", "legal-page.html", "copyright"),
    "licenses": ("legal/licenses/", "legal-page.html", "licenses"),
    "brand": ("legal/brand/", "legal-page.html", "brand"),
    "security": ("legal/security/", "legal-page.html", "security"),
}
LEGAL_PAGES = ["privacy", "terms", "copyright", "licenses", "brand", "security"]
NAV = ["features", "pvp-styles", "download", "faq", "changelog", "support"]

FAQ_ORDER = ["allowed", "safe", "smartscreen", "free", "stardust", "platforms", "version", "java", "mods", "modfix",
             "crash", "data", "delete", "social", "languages", "contact"]
FAQ_TEASER = ["allowed", "free", "smartscreen", "java"]

# Feature groups: (id, icon, item ids, screenshots). Text lives in i18n features.<group>.*
FEATURE_GROUPS = [
    ("launcher", "rocket", ["play", "library", "profiles", "browse", "modfix", "pvpstyles", "updates", "steady", "extras", "store", "friends"],
     ["launcher-home", "launcher-library", "launcher-browse"]),
    ("hud", "layout", ["modules", "editor", "menu", "themes", "profiles", "texts", "serverhud"], ["hud-editor", "menu"]),
    ("map", "map", ["minimap", "worldmap", "waypoints", "beams", "slime", "borders", "nether"],
     ["minimap", "worldmap", "waypoint-editor"]),
    ("visuals", "eye", ["zoom", "freelook", "fullbright", "nofog", "worldlook", "outline", "hurtcam", "tnt", "hitboxes", "titlepic", "music", "vsounds"],
     ["freelook", "clear-water", "block-outline"]),
    ("chat", "chat", ["stellarchat", "heads", "search", "autotext", "reconnect"], ["chat"]),
    ("pvp", "swords", ["crosshair", "readouts", "optimizer", "practice", "insights", "stats", "tiertagger", "jumpreset"],
     ["practice", "insights", "shield"]),
    ("social", "users", ["social", "party", "join", "sync", "workshop"], ["social", "workshop"]),
    ("cosmetics", "shirt", ["wardrobe", "stardust", "fair"], ["wardrobe", "launcher-store"]),
    ("performance", "gauge", ["bundled", "crowds", "boost", "tweaks", "bgfps"], []),
    ("tools", "sliders", ["configs", "studio", "inventory", "hotbar", "orbit", "focus", "streamer", "rules"],
     ["studio", "shulker"]),
]
PERF_MODS = ["sodium", "lithium", "ferritecore", "entityculling", "immediatelyfast"]

SHOWCASE = ["title", "menu", "hud-editor", "wardrobe", "minimap", "launcher-pvp", "launcher-browse"]

STYLE_ICON = {"gem": "gem", "axe": "axe", "globe": "globe", "heart": "heart", "swords": "swords",
              "lightning": "bolt", "spear": "spear", "sword": "sword", "train": "train", "hammer": "hammer",
              "flask": "flask"}

# 24x24 stroke icons drawn for this site.
ICONS = {
    "download": '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 21h14"/>',
    "play": '<path d="M7 4.5v15l12.5-7.5z" fill="currentColor" stroke="none"/>',
    "rocket": '<path d="M5 15c-1.5 1.5-2 5-2 5s3.5-.5 5-2"/><path d="M9 15l-3-3c1-4 4-8.5 9.5-9 .3 0 .5.2.5.5-.5 5.5-5 8.5-9 9.5z"/><path d="M9 15v4l3-2v-3M6 12H2l2-3h3"/><circle cx="14.5" cy="9.5" r="1.5"/>',
    "sparkle": '<path d="M12 3c.6 4.6 3.4 7.4 8 8-4.6.6-7.4 3.4-8 8-.6-4.6-3.4-7.4-8-8 4.6-.6 7.4-3.4 8-8z"/>',
    "layout": '<rect x="3" y="4" width="18" height="16" rx="2.5"/><path d="M3 9h18M9 9v11"/>',
    "map": '<path d="M9 4 3 6v14l6-2 6 2 6-2V4l-6 2z"/><path d="M9 4v14M15 6v14"/>',
    "eye": '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/>',
    "chat": '<path d="M20.5 12a8.5 8.5 0 0 1-12.3 7.6L3.5 21l1.3-4.4A8.5 8.5 0 1 1 20.5 12z"/>',
    "swords": '<path d="M14.5 17.5 3 6V3h3l11.5 11.5"/><path d="m13 19 6-6M16 16l4 4M19 21l2-2"/><path d="M9.5 6.5 18 3h3v3l-3.5 8.5"/><path d="m5 14 4 4M7 17l-3 3M3 19l2 2"/>',
    "sword": '<path d="M14.5 17.5 3 6V3h3l11.5 11.5"/><path d="m13 19 6-6M16 16l4 4M19 21l2-2"/>',
    "users": '<circle cx="9" cy="8" r="3.5"/><path d="M2.5 20a6.5 6.5 0 0 1 13 0"/><path d="M15.5 4.6a3.5 3.5 0 0 1 0 6.8M18 14a6.5 6.5 0 0 1 3.5 6"/>',
    "shirt": '<path d="M8.5 3 3 6l2 5 2.5-1v11h9V10l2.5 1 2-5-5.5-3a3.5 3.5 0 0 1-7 0z"/>',
    "gauge": '<path d="M3.5 17.5a9 9 0 1 1 17 0"/><path d="m12 14.5 4-5"/><circle cx="12" cy="15" r="1.2"/>',
    "sliders": '<path d="M4 6h9M17 6h3M4 12h3M11 12h9M4 18h11M19 18h1"/><circle cx="15" cy="6" r="2"/><circle cx="9" cy="12" r="2"/><circle cx="17" cy="18" r="2"/>',
    "shield": '<path d="M12 3 4.5 6v5.5c0 5 3.3 8.3 7.5 9.5 4.2-1.2 7.5-4.5 7.5-9.5V6z"/><path d="m9 12 2.2 2.2L15.5 10"/>',
    "tag": '<path d="M3 12.5V4a1 1 0 0 1 1-1h8.5L21 11.5 12.5 20z"/><circle cx="7.5" cy="7.5" r="1.5"/>',
    "heart": '<path d="M12 20s-8-4.6-8-10.5A4.5 4.5 0 0 1 12 7a4.5 4.5 0 0 1 8 2.5C20 15.4 12 20 12 20z"/>',
    "check": '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
    "x": '<path d="M6 6l12 12M18 6 6 18"/>',
    "globe": '<circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3c2.5 2.7 3.8 5.7 3.8 9s-1.3 6.3-3.8 9c-2.5-2.7-3.8-5.7-3.8-9S9.5 5.7 12 3z"/>',
    "code": '<path d="m8.5 7-5 5 5 5M15.5 7l5 5-5 5"/>',
    "refresh": '<path d="M20 11a8 8 0 0 0-14.7-4.3L4 8.5M4 4v4.5h4.5"/><path d="M4 13a8 8 0 0 0 14.7 4.3l1.3-1.8M20 20v-4.5h-4.5"/>',
    "buoy": '<circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="3.8"/><path d="m5.6 5.6 3.7 3.7M14.7 14.7l3.7 3.7M18.4 5.6l-3.7 3.7M9.3 14.7l-3.7 3.7"/>',
    "grid": '<rect x="3.5" y="3.5" width="7" height="7" rx="1.5"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.5"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.5"/><rect x="13.5" y="13.5" width="7" height="7" rx="1.5"/>',
    "search": '<circle cx="11" cy="11" r="7"/><path d="m20.5 20.5-4.5-4.5"/>',
    "camera": '<path d="M4 8h3.5l1.8-2.5h5.4L16.5 8H20v11H4z"/><circle cx="12" cy="13.2" r="3.4"/>',
    "chart": '<path d="M5 20V11M11 20V5M17 20v-6M3 20h18"/>',
    "target": '<circle cx="12" cy="12" r="7.5"/><circle cx="12" cy="12" r="2"/><path d="M12 2v4M12 18v4M2 12h4M18 12h4"/>',
    "cloud": '<path d="M7 18.5a4.5 4.5 0 0 1-.4-9A6 6 0 0 1 18.3 9 4.8 4.8 0 0 1 17.5 18.5z"/><path d="m9.5 13.5 2.5-2.5 2.5 2.5M12 11v5"/>',
    "box": '<path d="M3.5 7.5 12 3l8.5 4.5v9L12 21l-8.5-4.5z"/><path d="M3.5 7.5 12 12l8.5-4.5M12 12v9"/>',
    "sun": '<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.3 5.3l1.4 1.4M17.3 17.3l1.4 1.4M5.3 18.7l1.4-1.4M17.3 6.7l1.4-1.4"/>',
    "lock": '<rect x="4.5" y="10.5" width="15" height="10" rx="2"/><path d="M8 10.5V7.5a4 4 0 0 1 8 0v3"/>',
    "info": '<circle cx="12" cy="12" r="9"/><path d="M12 11v5.5M12 7.6v.4"/>',
    "warn": '<path d="M10.3 4.2 2.6 18a2 2 0 0 0 1.7 3h15.4a2 2 0 0 0 1.7-3L13.7 4.2a2 2 0 0 0-3.4 0z"/><path d="M12 9.5v4.5M12 17.2v.3"/>',
    "mail": '<rect x="3" y="5" width="18" height="14" rx="2"/><path d="m3.5 6.5 8.5 6.5 8.5-6.5"/>',
    "external": '<path d="M14 4h6v6M20 4l-9 9"/><path d="M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/>',
    "menu": '<path d="M4 7h16M4 12h16M4 17h16"/>',
    "arrow": '<path d="M5 12h14M13 6l6 6-6 6"/>',
    "chevron": '<path d="m6 9 6 6 6-6"/>',
    "book": '<path d="M4 4.5A1.5 1.5 0 0 1 5.5 3H20v15H5.5A1.5 1.5 0 0 0 4 19.5z"/><path d="M4 19.5A1.5 1.5 0 0 0 5.5 21H20v-3"/>',
    "scale": '<path d="M12 3v18M7 21h10M4 7h16"/><path d="m6.5 7-3 6.5a3 3 0 0 0 6 0zM17.5 7l-3 6.5a3 3 0 0 0 6 0z"/>',
    "palette": '<path d="M12 3a9 9 0 0 0 0 18c1.2 0 1.8-.8 1.8-1.7 0-1.4-1.3-1.7-1.3-3 0-1 .8-1.8 1.8-1.8H17a4 4 0 0 0 4-4C21 6.4 17 3 12 3z"/><circle cx="7.5" cy="11" r="1"/><circle cx="10" cy="7" r="1"/><circle cx="15" cy="7.2" r="1"/>',
    "image": '<rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="9" cy="9.5" r="1.8"/><path d="m21 15.5-5-5L5 20"/>',
    "bug": '<rect x="7" y="7" width="10" height="13" rx="5"/><path d="M9 7.5V6a3 3 0 0 1 6 0v1.5M3 13h4M17 13h4M4 8l3 2M20 8l-3 2M4 19l3-2.5M20 19l-3-2.5M12 11v9"/>',
    "key": '<circle cx="8" cy="15" r="4.5"/><path d="m11.2 11.8 8.3-8.3M16.5 6.5l2.5 2.5M14 9l2 2"/>',
    "bolt": '<path d="M13.5 2.5 4.5 14h7l-1 7.5 9-11.5h-7z"/>',
    "gem": '<path d="M6.5 3.5h11L21 9l-9 11.5L3 9z"/><path d="M3 9h18M9.5 3.5 8 9l4 11.5L16 9l-1.5-5.5"/>',
    "axe": '<path d="m13 7-9.5 9.5a1.5 1.5 0 0 0 0 2.1l1.9 1.9a1.5 1.5 0 0 0 2.1 0L17 11"/><path d="M12 6c2.5-2.5 6-3.5 9-3 .5 3-.5 6.5-3 9z"/>',
    "spear": '<path d="M4 20 15 9"/><path d="M14 4.5 20.5 3.5 19.5 10l-3 1.5-4-4z"/>',
    "train": '<rect x="5" y="3" width="14" height="13" rx="3"/><path d="M5 10h14"/><circle cx="9" cy="13" r=".6"/><circle cx="15" cy="13" r=".6"/><path d="m8 19-2 2.5M16 19l2 2.5M8 16v3h8v-3"/>',
    "hammer": '<path d="m14 10-9.5 9.5a1.5 1.5 0 0 0 2.1 2.1L16 12"/><path d="M10.5 6.5 15 2l7 7-4.5 4.5z"/>',
    "flask": '<path d="M9 3h6M10 3v6.5L4.4 18.6A1.6 1.6 0 0 0 5.8 21h12.4a1.6 1.6 0 0 0 1.4-2.4L14 9.5V3"/><path d="M7 15h10"/>',
    "store": '<path d="M4 9.5V20h16V9.5"/><path d="M3 4h18l-1.5 5.5a2.5 2.5 0 0 1-4.8 0 2.6 2.6 0 0 1-5.2 0 2.5 2.5 0 0 1-4.8 0z"/>',
    "window": '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 8.5h18"/>',
    "folder": '<path d="M3 6.5A1.5 1.5 0 0 1 4.5 5H9l2 2.5h8.5A1.5 1.5 0 0 1 21 9v9.5a1.5 1.5 0 0 1-1.5 1.5h-15A1.5 1.5 0 0 1 3 18.5z"/>',
    "trash": '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3"/>',
    "user": '<circle cx="12" cy="8" r="4"/><path d="M4 21a8 8 0 0 1 16 0"/>',
    "keyboard": '<rect x="2.5" y="6" width="19" height="12" rx="2"/><path d="M6 10h.5M9.5 10h.5M13 10h.5M16.5 10h1M6 14h1M9.5 14h5M17 14h1"/>',
}

ICON_ALIASES = {}


class BuildError(Exception):
    pass


# --------------------------------------------------------------------------------- helpers
def esc(s) -> str:
    return html.escape(str(s), quote=True)


def flatten(d, prefix=""):
    out = {}
    for k, v in d.items():
        key = f"{prefix}{k}"
        if isinstance(v, dict):
            out.update(flatten(v, key + "."))
        elif isinstance(v, list):
            out[key] = "\n".join(str(x) for x in v)
        else:
            out[key] = str(v)
    return out


def load_json(path: Path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


def icon(name: str, cls: str = "ic") -> str:
    name = ICON_ALIASES.get(name, name)
    if name not in ICONS:
        raise BuildError(f"unknown icon '{name}'")
    return (f'<svg class="{cls}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" '
            f'stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">{ICONS[name]}</svg>')


def human_count(n: int) -> str:
    return f"{n:,}"


# --------------------------------------------------------------------------------- i18n
class I18n:
    def __init__(self, locales_cfg):
        self.cfg = locales_cfg
        self.all = {l["code"]: l for l in locales_cfg["locales"]}
        self.build = locales_cfg["build"]
        for code in self.build:
            if code not in self.all:
                raise BuildError(f"locales.json: '{code}' is in build but not in locales")
        self.strings = {}
        self.warned = set()
        en_path = SITE / "i18n" / "en.json"
        self.strings["en"] = flatten(load_json(en_path))
        for code in self.build:
            if code == "en":
                continue
            p = SITE / "i18n" / f"{code}.json"
            if not p.exists():
                print(f"WARNING: i18n/{code}.json missing; {code} pages use English", file=sys.stderr)
                self.strings[code] = {}
            else:
                self.strings[code] = flatten(load_json(p))

    def get(self, lang, key):
        s = self.strings.get(lang, {})
        if key in s:
            return s[key]
        en = self.strings["en"]
        if key not in en:
            raise BuildError(f"missing i18n key '{key}' in en.json")
        if lang != "en":
            self.warned.add((lang, key))
        return en[key]

    def has(self, lang, key):
        return key in self.strings.get(lang, {}) or key in self.strings["en"]


# --------------------------------------------------------------------------------- site
class Site:
    def __init__(self, origin, base):
        if not base.startswith("/"):
            base = "/" + base
        if not base.endswith("/"):
            base += "/"
        self.origin = origin.rstrip("/")
        self.base = base
        self.config = load_json(SITE / "config.json")
        self.i18n = I18n(load_json(SITE / "i18n" / "locales.json"))
        self.templates = {p.name: p.read_text(encoding="utf-8") for p in (SITE / "templates").glob("*.html")}
        self.asset_hash = {}
        self.shots = self.load_shots()
        self.styles = load_json(STYLES_JSON)
        self.modules = load_json(MODULES_JSON).get("modules", {}) if MODULES_JSON.exists() else {}
        self.used_keys = set()

    # ---- urls
    def page_path(self, lang, page_id):
        return f"{self.base}{lang}/{PAGES[page_id][0]}"

    def abs_url(self, path):
        return self.origin + path

    def asset(self, path):
        url = f"{self.base}assets/{path}"
        if path.endswith((".css", ".js")):
            h = self.asset_hash.get(path)
            if h is None:
                h = hashlib.sha1((SITE / "assets" / path).read_bytes()).hexdigest()[:10]
                self.asset_hash[path] = h
            url += f"?v={h}"
        return url

    # ---- screenshots
    def load_shots(self):
        mf = SITE / "assets" / "img" / "shots" / "manifest.json"
        return load_json(mf) if mf.exists() else {}

    def shot(self, lang, name, sizes="(min-width: 1100px) 1100px, 100vw", eager=False, cls="shot", priority=False):
        if name not in self.shots:
            raise BuildError(f"screenshot '{name}' missing from assets/img/shots/manifest.json (run tools/make_assets.py)")
        s = self.shots[name]
        alt = self.t(lang, f"shots.{name}")
        srcset = ", ".join(f"{self.base}assets/img/shots/{f} {w}w" for f, w in s["files"])
        largest = s["files"][-1][0]
        load = 'decoding="async"' if eager else 'loading="lazy" decoding="async"'
        if priority:
            load = 'fetchpriority="high"'
        return (f'<img class="{cls}" src="{self.base}assets/img/shots/{largest}" srcset="{srcset}" sizes="{sizes}" '
                f'width="{s["w"]}" height="{s["h"]}" alt="{esc(alt)}" {load}>')

    # ---- strings
    def t(self, lang, key):
        self.used_keys.add(key)
        return self.i18n.get(lang, key)

    # ---- template engine
    TAG = re.compile(r"\{\{\s*(t|html|v|raw|url|asset|icon|abs):([^}]+?)\s*\}\}")
    INCLUDE = re.compile(r"\{%\s*include\s+([\w-]+)\s*%\}")
    IF = re.compile(r"\{%\s*if\s+(!?)([\w-]+)\s*%\}(.*?)(?:\{%\s*else\s*%\}(.*?))?\{%\s*endif\s*%\}", re.S)

    def render(self, text, ctx, depth=0):
        if depth > 6:
            raise BuildError("template recursion too deep")
        lang = ctx["lang"]
        for _ in range(5):
            new = self.INCLUDE.sub(lambda m: self.templates[f"_{m.group(1)}.html"], text)
            if new == text:
                break
            text = new

        def do_if(m):
            neg, name, yes, no = m.group(1), m.group(2), m.group(3), m.group(4) or ""
            val = bool(ctx.get(name))
            return yes if val != bool(neg) else no

        text = self.IF.sub(do_if, text)

        def do_tag(m):
            kind, arg = m.group(1), m.group(2).strip()
            if kind == "t":
                return esc(self.t(lang, arg))
            if kind == "html":
                return self.render(self.t(lang, arg), ctx, depth + 1)
            if kind == "v":
                if arg not in ctx:
                    raise BuildError(f"unknown template value '{arg}'")
                return esc(ctx[arg])
            if kind == "raw":
                if arg not in ctx:
                    raise BuildError(f"unknown template value '{arg}'")
                return str(ctx[arg])
            if kind == "url":
                if arg not in PAGES:
                    raise BuildError(f"unknown page '{arg}'")
                return self.page_path(lang, arg)
            if kind == "abs":
                return self.abs_url(self.page_path(lang, arg))
            if kind == "asset":
                return self.asset(arg)
            if kind == "icon":
                return icon(arg)
            raise BuildError(kind)

        return self.TAG.sub(do_tag, text)

    # ---- context
    def base_ctx(self, lang):
        cfg = self.config
        loc = self.i18n.all[lang]
        email = (cfg.get("contact_email") or "").strip()
        discord = (cfg.get("discord") or "").strip()
        entity = (cfg.get("legal_entity") or "").strip()
        juris = (cfg.get("jurisdiction") or "").strip()
        ctx = {
            "lang": lang,
            "dir": loc.get("dir", "ltr"),
            "lang_name": loc["name"],
            "base": self.base,
            "origin": self.origin,
            "repo_url": REPO_URL,
            "issues_url": f"{REPO_URL}/issues",
            "new_issue_url": f"{REPO_URL}/issues/new",
            "releases_url": f"{REPO_URL}/releases",
            "latest_url": f"{REPO_URL}/releases/latest",
            "advisory_url": f"{REPO_URL}/security/advisories/new",
            "api_latest": "https://api.github.com/repos/superlavaman1000/Stellar-client1/releases/latest",
            "api_releases": API_RELEASES,
            "snapshot_url": f"{self.base}releases.json",
            "contact_email": email,
            "has_email": bool(email),
            "discord": discord,
            "has_discord": bool(discord),
            "legal_entity": entity or self.t(lang, "common.operatorDefault"),
            "has_entity": bool(entity),
            "jurisdiction": juris,
            "has_jurisdiction": bool(juris),
            "year": "2026",
        }
        if email:
            ctx["contact_href"] = f"mailto:{email}"
            ctx["contact_label"] = email
        else:
            ctx["contact_href"] = ctx["issues_url"]
            ctx["contact_label"] = self.t(lang, "common.githubIssues")
        return ctx

    def lang_links(self, page_id, lang):
        items = []
        for code in self.i18n.build:
            loc = self.i18n.all[code]
            cur = ' aria-current="true"' if code == lang else ""
            items.append(f'<li><a href="{self.page_path(code, page_id)}" hreflang="{esc(code)}" lang="{esc(code)}" '
                         f'data-lang="{esc(code)}"{cur}>{esc(loc["name"])}</a></li>')
        return "".join(items)

    def head_alternates(self, page_id, is_root=False):
        out = []
        for code in self.i18n.build:
            out.append(f'<link rel="alternate" hreflang="{esc(code)}" href="{self.abs_url(self.page_path(code, page_id))}">')
        xdef = self.abs_url(self.base) if page_id == "home" else self.abs_url(self.page_path("en", page_id))
        out.append(f'<link rel="alternate" hreflang="x-default" href="{xdef}">')
        return "\n".join(out)

    def nav_html(self, lang, page_id):
        items = []
        for pid in NAV:
            cur = ' aria-current="page"' if pid == page_id else ""
            items.append(f'<li><a href="{self.page_path(lang, pid)}"{cur}>{esc(self.t(lang, f"nav.{pid}"))}</a></li>')
        return "".join(items)

    # ---- generated blocks
    def faq_html(self, lang, ids, open_first=False):
        out = []
        for i, fid in enumerate(ids):
            q = self.t(lang, f"faq.items.{fid}.q")
            a = self.render(self.t(lang, f"faq.items.{fid}.a"), self.base_ctx(lang))
            op = " open" if open_first and i == 0 else ""
            out.append(f'<details class="faq-item" id="{fid}"{op}><summary><span>{esc(q)}</span>{icon("chevron", "ic faq-chev")}</summary>'
                       f'<div class="faq-a">{a}</div></details>')
        return "".join(out)

    def features_html(self, lang):
        ctx = self.base_ctx(lang)
        out = []
        toc = []
        for gid, ic, items, shots in FEATURE_GROUPS:
            title = self.t(lang, f"features.groups.{gid}.title")
            intro = self.render(self.t(lang, f"features.groups.{gid}.intro"), ctx)
            toc.append(f'<li><a href="#{gid}">{icon(ic)}<span>{esc(title)}</span></a></li>')
            cards = []
            for it in items:
                cards.append(f'<li class="fcard"><h3>{esc(self.t(lang, f"features.groups.{gid}.items.{it}.title"))}</h3>'
                             f'<p>{self.render(self.t(lang, f"features.groups.{gid}.items.{it}.desc"), ctx)}</p></li>')
            gallery = ""
            if shots:
                figs = "".join(
                    f'<figure class="fshot">{self.shot(lang, s, sizes="(min-width: 1100px) 560px, 100vw")}'
                    f'<figcaption>{esc(self.t(lang, f"shots.{s}"))}</figcaption></figure>' for s in shots)
                gallery = f'<div class="fshots n{len(shots)}">{figs}</div>'
            out.append(f'<section class="fgroup reveal" id="{gid}" aria-labelledby="{gid}-h">'
                       f'<div class="fgroup-head"><span class="fgroup-ic">{icon(ic)}</span><div><h2 id="{gid}-h">{esc(title)}</h2>'
                       f'<p class="lead">{intro}</p></div></div><ul class="fcards">{"".join(cards)}</ul>{gallery}</section>')
        return "".join(out), "".join(toc)

    def module_name(self, mid):
        return self.modules.get(mid) or " ".join(w.capitalize() for w in str(mid).split("_"))

    def style_text(self, value):
        # Stellar module ids ("pvp_engine") become their names; other setting ids ("no_explosions") become words
        return esc(re.sub(r"\b[a-z][a-z0-9]*(?:_[a-z0-9]+)+\b",
                          lambda m: self.modules.get(m.group(0)) or m.group(0).replace("_", " "), str(value or "")))

    def pvp_html(self, lang):
        styles = self.styles["styles"]
        tier_label = {k: self.t(lang, f"pvp.tier.{k}") for k in ("essential", "recommended", "optional")}
        tier_order = {"essential": 0, "recommended": 1, "optional": 2}
        tabs, sections = [], []
        palette = ["#8B5CF6", "#38BDF8", "#A78BFA", "#22D3EE", "#818CF8", "#C084FC", "#60A5FA", "#F472B6"]

        def card(m):
            name = m.get("name") or m.get("slug")
            kind = "resourcepack" if m.get("type") == "resourcepack" else "mod"
            href = f"https://modrinth.com/{kind}/{m['slug']}"
            initials = "".join(w[0] for w in re.findall(r"[A-Za-z0-9]+", name)[:2]).upper() or "?"
            col = palette[int(hashlib.md5(m["slug"].encode()).hexdigest(), 16) % len(palette)]
            badges = [f'<span class="badge tier-{esc(m.get("tier", "optional"))}">{esc(tier_label.get(m.get("tier"), m.get("tier", "")))}</span>',
                      f'<span class="badge">{esc(self.t(lang, "pvp.type." + kind))}</span>']
            if m.get("bundled"):
                badges.append(f'<span class="badge badge-blue">{esc(self.t(lang, "pvp.bundled"))}</span>')
            grey = m.get("legal") == "grey"
            if grey:
                badges.append(f'<span class="badge badge-grey">{icon("warn")}{esc(self.t(lang, "pvp.grey"))}</span>')
            note = ""
            if m.get("note"):
                note = f'<p class="mod-note{" is-grey" if grey else ""}">{icon("info")}<span>{self.style_text(m["note"])}</span></p>'
            why = f'<p class="mod-why"><b>{esc(self.t(lang, "pvp.why"))}</b> {self.style_text(m["why"])}</p>' if m.get("why") else ""
            return (f'<li class="mod{" grey" if grey else ""}" data-kind="{kind}"><div class="mod-top"><span class="mono" style="--c:{col}" aria-hidden="true">{esc(initials)}</span>'
                    f'<div class="mod-title"><a href="{esc(href)}" rel="noopener" target="_blank">{esc(name)}<span class="sr-only"> {esc(self.t(lang, "common.opensModrinth"))}</span>{icon("external", "ic ext")}</a>'
                    f'<div class="badges">{"".join(badges)}</div></div></div>'
                    f'<p class="mod-what">{self.style_text(m.get("what"))}</p>{why}{note}</li>')

        def sort_key(m):
            return (tier_order.get(m.get("tier"), 3), -(m.get("downloads") or 0))

        total = 0
        for st in styles:
            sid, name = st["id"], st["name"]
            mods = st.get("mods", [])
            total += len(mods)
            made = sorted([m for m in mods if m.get("specific")], key=sort_key)
            also = sorted([m for m in mods if not m.get("specific")], key=sort_key)
            ic = STYLE_ICON.get(st.get("icon"), "swords")
            tabs.append(f'<li><a href="#{esc(sid)}" data-style="{esc(sid)}">{icon(ic)}<span>{esc(name)}</span></a></li>')
            stellar = "".join(
                f'<li><div class="sm-head"><b>{esc(self.module_name(x["id"]))}</b><span class="badge tier-{esc(x.get("tier", "optional"))}">{esc(tier_label.get(x.get("tier"), ""))}</span></div>'
                f'<p>{self.style_text(x.get("why"))}</p></li>' for x in st.get("stellar", []))
            builtin = "".join(
                f'<li><span class="bi-from">{esc(b["name"])}</span><span class="bi-arrow" aria-label="{esc(self.t(lang, "pvp.builtInAs"))}">{icon("arrow")}</span>'
                f'<span class="bi-to">{esc(", ".join(self.module_name(i) for i in b.get("modules", [])))}</span></li>' for b in st.get("builtin", []))
            tips = "".join(f"<li>{self.style_text(t)}</li>" for t in st.get("tips", []))
            made_h = self.t(lang, "pvp.madeFor").replace("{style}", name)
            also_h = self.t(lang, "pvp.alsoGood").replace("{style}", name)
            mods_h = self.t(lang, "pvp.modulesFor").replace("{style}", name)
            counts = (self.t(lang, "pvp.counts").replace("{made}", str(len(made))).replace("{also}", str(len(also)))
                      .replace("{modules}", str(len(st.get("stellar", [])))))
            sec = [f'<section class="style" id="{esc(sid)}" aria-labelledby="{esc(sid)}-h" data-style-panel="{esc(sid)}">',
                   f'<header class="style-head glass"><span class="style-ic">{icon(ic)}</span><div><h2 id="{esc(sid)}-h">{esc(name)}</h2>'
                   f'<p class="lead">{esc(st.get("blurb", ""))}</p><p class="style-counts">{esc(counts)}</p></div></header>',
                   '<div class="style-cols">',
                   f'<section class="panel"><h3>{esc(mods_h)}</h3><p class="muted">{esc(self.t(lang, "pvp.modulesIntro"))}</p><ul class="sm-list">{stellar}</ul></section>',
                   '<div class="style-side">']
            if builtin:
                sec.append(f'<section class="panel"><h3>{esc(self.t(lang, "pvp.builtin"))}</h3><p class="muted">{esc(self.t(lang, "pvp.builtinIntro"))}</p><ul class="bi-list">{builtin}</ul></section>')
            if tips:
                sec.append(f'<section class="panel"><h3>{esc(self.t(lang, "pvp.tips"))}</h3><ul class="tips">{tips}</ul></section>')
            sec.append('</div></div>')
            filt = (f'<div class="mod-filter" role="group" aria-label="{esc(self.t(lang, "pvp.filter"))}" hidden>'
                    f'<button type="button" data-filter="all" aria-pressed="true">{esc(self.t(lang, "pvp.filterAll"))}</button>'
                    f'<button type="button" data-filter="mod" aria-pressed="false">{esc(self.t(lang, "pvp.filterMods"))}</button>'
                    f'<button type="button" data-filter="resourcepack" aria-pressed="false">{esc(self.t(lang, "pvp.filterPacks"))}</button></div>')
            sec.append(f'<div class="mods-head"><h3>{esc(made_h)} <span class="count">{len(made)}</span></h3>{filt}</div><ul class="mods">{"".join(card(m) for m in made)}</ul>')
            if also:
                sec.append(f'<div class="mods-head"><h3>{esc(also_h)} <span class="count">{len(also)}</span></h3></div><ul class="mods">{"".join(card(m) for m in also)}</ul>')
            sec.append('</section>')
            sections.append("".join(sec))
        return "".join(tabs), "".join(sections), total

    def pvp_teaser(self, lang):
        out = []
        for st in self.styles["styles"]:
            ic = STYLE_ICON.get(st.get("icon"), "swords")
            out.append(f'<li><a href="{self.page_path(lang, "pvp-styles")}#{esc(st["id"])}">{icon(ic)}<span>{esc(st["name"])}</span></a></li>')
        return "".join(out)

    def showcase_html(self, lang):
        tabs, panels = [], []
        for i, s in enumerate(SHOWCASE):
            sel = "true" if i == 0 else "false"
            tabs.append(f'<button type="button" role="tab" id="sc-tab-{s}" aria-controls="sc-{s}" aria-selected="{sel}" tabindex="{0 if i == 0 else -1}">'
                        f'{esc(self.t(lang, f"home.showcase.tabs.{s}"))}</button>')
            panels.append(f'<figure class="sc-panel" role="tabpanel" id="sc-{s}" aria-labelledby="sc-tab-{s}"{" data-active" if i == 0 else ""}>'
                          f'<div class="frame">{self.shot(lang, s, sizes="(min-width: 1200px) 1000px, 100vw", eager=i == 0)}</div>'
                          f'<figcaption>{esc(self.t(lang, f"home.showcase.captions.{s}"))}</figcaption></figure>')
        return "".join(tabs), "".join(panels)

    def notices_html(self, lang):
        """THIRD_PARTY_NOTICES.md and LICENSE, rendered from the repo so this page always matches them."""
        md = (REPO / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")
        lic = (REPO / "LICENSE").read_text(encoding="utf-8")

        def inline(s):
            s = esc(s)
            s = re.sub(r"`([^`]+)`", r"<code>\1</code>", s)
            s = re.sub(r"\*\*([^*]+)\*\*", r"<strong>\1</strong>", s)

            def link(m):
                text, href = m.group(1), html.unescape(m.group(2))
                if not re.match(r"https?://", href):
                    href = f"{REPO_URL}/blob/main/{href.lstrip('./')}"
                return f'<a href="{esc(href)}" rel="noopener">{text}</a>'

            return re.sub(r"\[([^\]]+)\]\(([^)\s]+)\)", link, s)

        out, rows = [], []
        for line in md.splitlines():
            line = line.rstrip()
            if line.startswith("# "):
                continue
            if line.startswith("|"):
                cells = [c.strip() for c in line.strip("|").split("|")]
                if all(re.fullmatch(r":?-{2,}:?", c) for c in cells):
                    continue
                rows.append(cells)
                continue
            if rows:
                head, body = rows[0], rows[1:]
                out.append('<div class="table-wrap"><table><thead><tr>' + "".join(f"<th scope=\"col\">{inline(c)}</th>" for c in head) +
                           "</tr></thead><tbody>" + "".join("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>" for r in body) +
                           "</tbody></table></div>")
                rows = []
            if line:
                out.append(f"<p>{inline(line)}</p>")
        if rows:
            out.append("<table>" + "".join("<tr>" + "".join(f"<td>{inline(c)}</td>" for c in r) + "</tr>" for r in rows) + "</table>")
        return "".join(out), f'<pre class="license">{esc(lic.strip())}</pre>'

    # ---- pages
    def content_fragment(self, lang, name, ctx):
        p = SITE / "content" / lang / f"{name}.html"
        fallback = False
        if not p.exists():
            p = SITE / "content" / "en" / f"{name}.html"
            fallback = lang != "en"
            if not p.exists():
                raise BuildError(f"content/en/{name}.html is missing")
        return self.render(p.read_text(encoding="utf-8"), ctx), fallback

    def render_page(self, lang, page_id, is_root=False, is_404=False):
        path, tpl, content = PAGES[page_id]
        ctx = self.base_ctx(lang)
        ctx["page_id"] = page_id
        title = self.t(lang, f"meta.{page_id}.title")
        ctx["page_title"] = title
        ctx["meta_title"] = title if page_id == "home" else f"{title} · Stellar Client"
        ctx["meta_description"] = self.t(lang, f"meta.{page_id}.description")
        canonical = self.abs_url(self.page_path(lang, page_id))
        ctx["canonical"] = canonical
        ctx["og_image"] = self.abs_url(f"{self.base}assets/img/og.png")
        ctx["alternates"] = self.head_alternates(page_id)
        ctx["nav"] = self.nav_html(lang, page_id)
        ctx["lang_links"] = self.lang_links(page_id, lang)
        ctx["is_root"] = is_root
        ctx["is_404"] = is_404
        ctx["robots"] = "noindex" if is_404 else "index,follow"
        ctx["is_legal"] = page_id in LEGAL_PAGES
        ctx["og_locale"] = lang.replace("-", "_")
        ctx["json_ld"] = ""
        ctx["locales_json"] = json.dumps({"base": self.base, "default": "en", "build": self.i18n.build})
        ctx["js_strings"] = json.dumps({k[3:]: v for k, v in self.i18n.strings["en"].items() if k.startswith("js.")} |
                                       {k[3:]: v for k, v in self.i18n.strings.get(lang, {}).items() if k.startswith("js.")},
                                       ensure_ascii=False).replace("</", "<\\/")
        for k in [k for k in self.i18n.strings["en"] if k.startswith("js.")]:
            self.used_keys.add(k)
        ctx["footer_legal"] = "".join(f'<li><a href="{self.page_path(lang, p)}">{esc(self.t(lang, f"meta.{p}.title"))}</a></li>' for p in LEGAL_PAGES)

        if page_id == "home":
            tabs, panels = self.showcase_html(lang)
            ctx["showcase_tabs"], ctx["showcase_panels"] = tabs, panels
            ctx["faq_teaser"] = self.faq_html(lang, FAQ_TEASER)
            ctx["pvp_teaser"] = self.pvp_teaser(lang)
            ctx["pvp_total"] = human_count(sum(len(s.get("mods", [])) for s in self.styles["styles"]))
            ctx["pvp_styles_n"] = str(len(self.styles["styles"]))
            ctx["hero_shot"] = self.shot(lang, "launcher-home", sizes="(min-width: 1200px) 1100px, 100vw", eager=True, cls="shot hero-shot", priority=True)
            ctx["shot_title"] = self.shot(lang, "title", sizes="(min-width: 1000px) 560px, 100vw")
            ctx["shot_pvp"] = self.shot(lang, "launcher-pvp", sizes="(min-width: 1000px) 640px, 100vw")
            ctx["perf_list"] = "".join(f'<li><b>{esc(self.t(lang, f"perf.{m}.name"))}</b><span>{esc(self.t(lang, f"perf.{m}.desc"))}</span></li>' for m in PERF_MODS)
            ctx["json_ld"] = self.json_ld(lang)
        elif page_id == "features":
            ctx["feature_groups"], ctx["feature_toc"] = self.features_html(lang)
            ctx["perf_list"] = "".join(f'<li><b>{esc(self.t(lang, f"perf.{m}.name"))}</b><span>{esc(self.t(lang, f"perf.{m}.desc"))}</span></li>' for m in PERF_MODS)
        elif page_id == "faq":
            ctx["faq_all"] = self.faq_html(lang, FAQ_ORDER, open_first=True)
        elif page_id == "pvp-styles":
            ctx["pvp_tabs"], ctx["pvp_sections"], total = self.pvp_html(lang)
            ctx["pvp_intro"] = (self.t(lang, "pvp.intro").replace("{styles}", str(len(self.styles["styles"])))
                                .replace("{total}", human_count(total)))
            ctx["pvp_updated"] = self.styles.get("updated", "")
            ctx["pvp_about"] = self.styles.get("about", "")
        elif page_id == "download":
            ctx["shot_launcher"] = self.shot(lang, "launcher-home", sizes="(min-width: 1000px) 560px, 100vw")
        elif page_id == "press":
            ctx["press_shots"] = "".join(
                f'<li><a href="{self.base}assets/img/shots/{self.shots[s]["files"][-1][0]}">{self.shot(lang, s, sizes="(min-width: 1000px) 360px, 100vw")}</a>'
                f'<span>{esc(self.t(lang, f"shots.{s}"))}</span></li>'
                for s in ["launcher-home", "title", "menu", "hud-editor", "wardrobe", "minimap", "launcher-pvp", "launcher-browse", "social"])
        elif page_id == "legal":
            ctx["legal_cards"] = "".join(
                f'<li><a class="lcard glass" href="{self.page_path(lang, p)}"><h2>{esc(self.t(lang, f"meta.{p}.title"))}</h2>'
                f'<p>{esc(self.t(lang, f"meta.{p}.description"))}</p><span class="more">{esc(self.t(lang, "common.read"))} {icon("arrow")}</span></a></li>'
                for p in LEGAL_PAGES)

        if content:
            if page_id == "licenses":
                ctx["notices_table"], ctx["license_text"] = self.notices_html(lang)
            body, fallback = self.content_fragment(lang, content, ctx)
            ctx["content"] = body
            ctx["fallback_notice"] = fallback
            ctx["translation_notice"] = lang != "en" and not fallback
            ctx["legal_toc"] = self.toc_from(body)
        body = self.render(self.templates[tpl], ctx)
        ctx["body"] = body
        return self.render(self.templates["_layout.html"], ctx)

    @staticmethod
    def toc_from(body):
        items = re.findall(r'<h2 id="([^"]+)">(.*?)</h2>', body)
        return "".join(f'<li><a href="#{i}">{t}</a></li>' for i, t in items)

    def json_ld(self, lang):
        data = {
            "@context": "https://schema.org",
            "@type": "SoftwareApplication",
            "name": "Stellar Client",
            "description": self.t(lang, "meta.home.description"),
            "operatingSystem": "Windows 10, Windows 11",
            "applicationCategory": "GameApplication",
            "url": self.abs_url(self.page_path(lang, "home")),
            "downloadUrl": f"{REPO_URL}/releases/latest",
            "image": self.abs_url(f"{self.base}assets/img/og.png"),
            "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
        }
        return '<script type="application/ld+json">' + json.dumps(data, ensure_ascii=False).replace("</", "<\\/") + "</script>"

    def releases_snapshot(self):
        """The newest releases, saved into the site at build time. The download buttons and changelog
        ask GitHub's API live first, but GitHub allows each network only 60 requests an hour, so on
        shared Wi-Fi they fall back to this copy. The site rebuilds after every release and daily."""
        keep = ("tag_name", "name", "body", "published_at", "html_url", "draft", "prerelease")
        try:
            req = urllib.request.Request(API_RELEASES, headers={"Accept": "application/vnd.github+json",
                                                                "User-Agent": "stellar-site-build"})
            token = os.environ.get("GITHUB_TOKEN", "").strip()
            if token:
                req.add_header("Authorization", f"Bearer {token}")
            with urllib.request.urlopen(req, timeout=20) as r:
                data = json.load(r)
            rels = [{**{k: rel.get(k) for k in keep},
                     "assets": [{"name": a.get("name"), "size": a.get("size"),
                                 "browser_download_url": a.get("browser_download_url")} for a in rel.get("assets") or []]}
                    for rel in data if not rel.get("draft")]
        except Exception as e:  # offline builds still work: the pages then rely on the live API only
            print(f"WARNING: couldn't save the release list ({e}); releases.json is empty", file=sys.stderr)
            rels = []
        return json.dumps(rels, ensure_ascii=False, separators=(",", ":"))

    # ---- output
    def write(self, rel, text):
        p = DIST / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8", newline="\n")

    def build(self):
        if DIST.exists():
            shutil.rmtree(DIST)
        DIST.mkdir(parents=True)
        shutil.copytree(SITE / "assets", DIST / "assets", ignore=shutil.ignore_patterns("manifest.json"))
        for lang in self.i18n.build:
            for pid in PAGES:
                self.write(f"{lang}/{PAGES[pid][0]}index.html", self.render_page(lang, pid))
        self.write("index.html", self.render_page("en", "home", is_root=True))
        self.write("404.html", self.render_404())
        self.write("sitemap.xml", self.sitemap())
        self.write("releases.json", self.releases_snapshot())
        self.write("robots.txt", f"User-agent: *\nAllow: /\n\nSitemap: {self.abs_url(self.base)}sitemap.xml\n")
        self.write("site.webmanifest", json.dumps({
            "name": "Stellar Client", "short_name": "Stellar",
            "start_url": f"{self.base}en/", "scope": self.base, "display": "browser",
            "background_color": "#09090F", "theme_color": "#09090F",
            "icons": [{"src": f"{self.base}assets/img/icon-192.png", "sizes": "192x192", "type": "image/png"},
                      {"src": f"{self.base}assets/img/icon-512.png", "sizes": "512x512", "type": "image/png"}],
        }, indent=2))
        # favicon.ico at the root too, for browsers that ask for it there
        ico = SITE / "assets" / "img" / "favicon.ico"
        if ico.exists():
            shutil.copy(ico, DIST / "favicon.ico")
        (DIST / ".nojekyll").write_text("", encoding="utf-8")
        # keys only used in a branch that wasn't rendered still count as used
        static = set()
        texts = list(self.templates.values()) + [p.read_text(encoding="utf-8") for p in (SITE / "content").rglob("*.html")]
        texts += list(self.i18n.strings["en"].values())
        for text in texts:
            static |= set(re.findall(r"\{\{\s*(?:t|html):([^}]+?)\s*\}\}", text))
        for code in self.i18n.build:
            miss = sorted(k for (l, k) in self.i18n.warned if l == code)
            if miss:
                print(f"WARNING: {code}: {len(miss)} strings missing, shown in English: {', '.join(miss[:8])}{' ...' if len(miss) > 8 else ''}",
                      file=sys.stderr)
        unused = sorted(k for k in self.i18n.strings["en"] if k not in self.used_keys and k not in static)
        if unused:
            print(f"note: {len(unused)} en.json keys not used: {', '.join(unused[:12])}{' ...' if len(unused) > 12 else ''}")
        n = len(self.i18n.build) * len(PAGES)
        print(f"Built {n} pages + root, 404, sitemap into {DIST} (base {self.base}, {len(self.i18n.strings['en'])} en keys)")

    def render_404(self):
        lang = "en"
        ctx = self.base_ctx(lang)
        ctx.update({
            "page_id": "404", "page_title": self.t(lang, "meta.404.title"),
            "meta_title": f'{self.t(lang, "meta.404.title")} · Stellar Client',
            "meta_description": self.t(lang, "meta.404.description"),
            "canonical": self.abs_url(self.base), "og_image": self.abs_url(f"{self.base}assets/img/og.png"),
            "alternates": "", "nav": self.nav_html(lang, "404"), "lang_links": self.lang_links("home", lang),
            "is_root": False, "is_404": True, "robots": "noindex", "is_legal": False, "og_locale": "en",
            "json_ld": "", "locales_json": json.dumps({"base": self.base, "default": "en", "build": self.i18n.build}),
            "js_strings": json.dumps({k[3:]: v for k, v in self.i18n.strings["en"].items() if k.startswith("js.")}, ensure_ascii=False),
            "footer_legal": "".join(f'<li><a href="{self.page_path(lang, p)}">{esc(self.t(lang, f"meta.{p}.title"))}</a></li>' for p in LEGAL_PAGES),
        })
        ctx["body"] = self.render(self.templates["404.html"], ctx)
        return self.render(self.templates["_layout.html"], ctx)

    def sitemap(self):
        out = ['<?xml version="1.0" encoding="UTF-8"?>',
               '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" xmlns:xhtml="http://www.w3.org/1999/xhtml">']
        for pid in PAGES:
            for lang in self.i18n.build:
                out.append("<url>")
                out.append(f"<loc>{esc(self.abs_url(self.page_path(lang, pid)))}</loc>")
                for code in self.i18n.build:
                    out.append(f'<xhtml:link rel="alternate" hreflang="{esc(code)}" href="{esc(self.abs_url(self.page_path(code, pid)))}"/>')
                out.append(f'<xhtml:link rel="alternate" hreflang="x-default" href="{esc(self.abs_url(self.base if pid == "home" else self.page_path("en", pid)))}"/>')
                out.append("</url>")
        out.append("</urlset>")
        return "\n".join(out) + "\n"


def main():
    ap = argparse.ArgumentParser(description="Build the Stellar Client website into site/dist/")
    ap.add_argument("--base", default=DEFAULT_BASE, help=f"URL path the site is served under (default {DEFAULT_BASE})")
    ap.add_argument("--origin", default=DEFAULT_ORIGIN, help=f"scheme and host for canonical links (default {DEFAULT_ORIGIN})")
    args = ap.parse_args()
    try:
        Site(args.origin, args.base).build()
    except BuildError as e:
        print(f"BUILD FAILED: {e}", file=sys.stderr)
        sys.exit(1)


if __name__ == "__main__":
    main()
