#!/usr/bin/env python3
"""Checks that every internal link, image, script and stylesheet in site/dist resolves, and that #anchors exist.

    python site/tools/check_links.py [--base /Stellar-client1/]
"""
import argparse
import re
import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import urlsplit, unquote

DIST = Path(__file__).resolve().parents[1] / "dist"


class Collect(HTMLParser):
    def __init__(self):
        super().__init__()
        self.links, self.ids = [], set()

    def handle_starttag(self, tag, attrs):
        a = dict(attrs)
        if "id" in a:
            self.ids.add(a["id"])
        for k in ("href", "src"):
            if a.get(k):
                self.links.append(a[k])
        if a.get("srcset"):
            self.links += [p.strip().split(" ")[0] for p in a["srcset"].split(",")]


def target(path):
    p = DIST / unquote(path).lstrip("/")
    if path.endswith("/") or p.is_dir():
        p = p / "index.html"
    return p


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="/")
    base = ap.parse_args().base
    pages, bad, checked = {}, [], 0
    for f in DIST.rglob("*.html"):
        c = Collect()
        c.feed(f.read_text(encoding="utf-8"))
        pages[f.resolve()] = c
    for f, c in pages.items():
        for link in c.links:
            u = urlsplit(link)
            if u.scheme or link.startswith(("mailto:", "data:", "//")):
                continue
            path = u.path
            if not path:  # same-page anchor
                if u.fragment and u.fragment not in c.ids:
                    bad.append(f"{f.relative_to(DIST)}: missing anchor #{u.fragment}")
                continue
            if not path.startswith(base):
                bad.append(f"{f.relative_to(DIST)}: link outside base: {link}")
                continue
            t = target("/" + path[len(base):])
            checked += 1
            if not t.exists():
                bad.append(f"{f.relative_to(DIST)}: broken {link}")
            elif u.fragment and t.suffix == ".html":
                ids = pages.get(t.resolve())
                if ids and u.fragment not in ids.ids:
                    bad.append(f"{f.relative_to(DIST)}: missing anchor {link}")
    for b in bad:
        print(b)
    print(f"{len(pages)} pages, {checked} internal links checked, {len(bad)} problems")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
