#!/usr/bin/env python3
"""Integrate the UK Ticketing Mod user manual.

Reads every ``content/*.md`` fragment and generates ``site/index.html``: the full
table-of-contents navigation and one ``<section class="manual-section">`` per
fragment, in (part, order) sequence. Content authors write Markdown in
``content/`` and embed no HTML or styling (see ``README.md``); this script is the
Architecture Secretary's integration step.

Run from the ``user-manual`` directory:  ``python3 build_manual.py``
"""

import hashlib
import html
from html.parser import HTMLParser
import json
import pathlib
import re
import sys

from markdown_it import MarkdownIt

MD = MarkdownIt("commonmark").enable("table")

HERE = pathlib.Path(__file__).resolve().parent
CONTENT = HERE / "content"
OUT = HERE / "site" / "index.html"
MANIFEST = HERE / "site" / "manifest.sha256"
PAYLOAD_FILES = ("index.html", "manual.js", "style.css")

PART_TITLES = [
    ("understanding", "Understanding the system"),
    ("using", "Using the system"),
]

# Architecture-Secretary-curated navigation labels (shorter than section titles).
# Every content id must appear here; the build fails otherwise so nothing is
# silently dropped from the contents.
NAV_LABELS = {
    "concept-overview": "What this is",
    "concept-fares": "How single fares work",
    "concept-caps": "Caps",
    "concept-travelcards": "Travelcards",
    "concept-journeys": "Journeys and interchanges",
    "concept-devices": "Barriers, validators and machines",
    "concept-transition-fares": "Fares around a price change",
    "surface-getting-started": "Getting started",
    "surface-fare-finder": "Finding a fare",
    "surface-customer-account": "Your account",
    "surface-customer-card": "Your card",
    "surface-inworld-card-and-barriers": "Card and barriers in-world",
    "surface-inworld-pom": "The ticket machine",
    "surface-inworld-device-config": "Setting up a device",
    "surface-admin-accounts": "Administrator accounts",
    "surface-admin-devices-gateline": "Devices and gatelines",
    "surface-admin-products": "Concessions and Travelcards",
    "surface-admin-cards-customers": "Cards and customers",
    "surface-admin-configuration-bundle": "Backup and restore",
    "surface-admin-fare-data": "Fare data",
}

FRONTMATTER = re.compile(r"^---\s*\n(.*?)\n---\s*\n", re.DOTALL)
# A paragraph that is wholly one emphasis span is a citation line.
CITE = re.compile(r"<p><em>(.*?)</em></p>", re.DOTALL)


class TextExtractor(HTMLParser):
    def __init__(self):
        super().__init__()
        self.parts = []
        self.searchable_depth = 0

    def handle_starttag(self, tag, attrs):
        if tag in {"h1", "h2", "h3", "h4", "h5", "h6", "p"}:
            self.searchable_depth += 1

    def handle_endtag(self, tag):
        if tag in {"h1", "h2", "h3", "h4", "h5", "h6", "p"}:
            self.searchable_depth -= 1

    def handle_data(self, data):
        if self.searchable_depth == 0:
            return
        value = " ".join(data.split())
        if value:
            self.parts.append(value)

    def text(self):
        return " ".join(self.parts)


def parse(path):
    text = path.read_text(encoding="utf-8")
    m = FRONTMATTER.match(text)
    if not m:
        raise SystemExit(f"{path.name}: missing frontmatter")
    meta = {}
    for line in m.group(1).splitlines():
        if ":" in line:
            k, v = line.split(":", 1)
            meta[k.strip()] = v.strip()
    body = text[m.end():]
    for key in ("id", "title", "part", "order"):
        if key not in meta:
            raise SystemExit(f"{path.name}: frontmatter missing '{key}'")
    meta["order"] = int(meta["order"])
    return meta, body


def render_section(meta, body):
    inner = MD.render(body).rstrip("\n")
    inner = CITE.sub(
        r'<details class="source"><summary>Source</summary><p>\1</p></details>',
        inner,
    )
    heading = (
        f'<h1 id="{meta["id"]}-heading" tabindex="-1">'
        f"{html.escape(meta['title'])}</h1>"
    )
    return (
        f'    <section class="manual-section" id="{meta["id"]}">\n'
        f"      {heading}\n"
        f"{inner}\n"
        f'      <a class="back-to-contents" href="#contents">Back to contents</a>\n'
        f"    </section>"
    )


def search_entry(meta, body):
    rendered = MD.render(body).rstrip("\n")
    without_citations = CITE.sub("", rendered)
    extractor = TextExtractor()
    extractor.feed(without_citations)
    return {
        "id": meta["id"],
        "headingId": f'{meta["id"]}-heading',
        "title": meta["title"],
        "text": extractor.text(),
    }


def payload_hash():
    digest = hashlib.sha256()
    for name in PAYLOAD_FILES:
        digest.update(name.encode("utf-8"))
        digest.update(b"\0")
        digest.update((HERE / "site" / name).read_bytes())
        digest.update(b"\0")
    return digest.hexdigest()


def asset_revision(name):
    return hashlib.sha256((HERE / "site" / name).read_bytes()).hexdigest()[:12]


def main():
    docs = []
    part_rank = {p: i for i, (p, _) in enumerate(PART_TITLES)}
    for path in sorted(CONTENT.glob("*.md")):
        meta, body = parse(path)
        if meta["id"] not in NAV_LABELS:
            raise SystemExit(f"{path.name}: id '{meta['id']}' has no nav label")
        if meta["part"] not in part_rank:
            raise SystemExit(f"{path.name}: unknown part '{meta['part']}'")
        docs.append((meta, body))
    docs.sort(key=lambda d: (part_rank[d[0]["part"]], d[0]["order"]))

    labelled = {m["id"] for m, _ in docs}
    missing = set(NAV_LABELS) - labelled
    if missing:
        raise SystemExit(f"nav labels without a content file: {sorted(missing)}")

    nav = [
        '  <nav class="toc" id="contents" aria-label="Contents">',
        '    <div class="toc-heading">',
        "      <h1>UK Ticketing Mod<br>User Manual</h1>",
        '      <button type="button" id="toc-toggle" aria-expanded="true" aria-controls="toc-body">Contents</button>',
        "    </div>",
        '    <div id="toc-body">',
        '      <label class="manual-search">',
        '        <span class="visually-hidden">Search manual</span>',
        '        <input type="search" id="manual-search" placeholder="Search manual" autocomplete="off">',
        "      </label>",
        '      <p class="search-status" id="search-status" role="status" aria-live="polite"></p>',
        '      <div class="search-navigation" id="search-navigation" hidden>',
        '        <button type="button" id="previous-result" aria-label="Previous result" title="Previous result">&larr;</button>',
        '        <span id="search-position"></span>',
        '        <button type="button" id="next-result" aria-label="Next result" title="Next result">&rarr;</button>',
        "      </div>",
        '      <ol class="search-results" id="search-results" hidden></ol>',
        '      <div class="toc-links" id="toc-links">',
    ]
    for part, part_title in PART_TITLES:
        nav.append(f'        <div class="part" data-part="{part}">{html.escape(part_title)}</div>')
        for meta, _ in docs:
            if meta["part"] == part:
                nav.append(
                    f'        <a data-part="{part}" href="#{meta["id"]}">{html.escape(NAV_LABELS[meta["id"]])}</a>'
                )
    nav.extend(["      </div>", "    </div>", "  </nav>"])
    nav_html = "\n".join(nav)

    sections = "\n\n".join(render_section(m, b) for m, b in docs)
    search_data = json.dumps(
        [search_entry(meta, body) for meta, body in docs],
        ensure_ascii=True,
        separators=(",", ":"),
    ).replace("<", "\\u003c")

    style_revision = asset_revision("style.css")
    script_revision = asset_revision("manual.js")
    page = f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>UK Ticketing Mod — User Manual</title>
  <link rel="stylesheet" href="style.css?v={style_revision}">
  <script src="manual.js?v={script_revision}" defer></script>
</head>
<body>
<!--
  GENERATED by build_manual.py from content/*.md — do not edit by hand.
  Content authors write Markdown in content/; re-run the build to regenerate.
-->
<div class="toolbar">
  <button type="button" onclick="var r=document.documentElement;r.dataset.theme=(r.dataset.theme==='dark'?'light':'dark');">Toggle theme</button>
</div>
<div class="layout">
{nav_html}
  <main>
{sections}
  </main>
</div>
<script type="application/json" id="manual-search-data">{search_data}</script>
</body>
</html>
"""
    OUT.write_text(page, encoding="utf-8")
    MANIFEST.write_text(payload_hash() + "\n", encoding="ascii")
    print(f"wrote {OUT} ({len(docs)} sections, {len(page)} bytes) and {MANIFEST}")


if __name__ == "__main__":
    sys.exit(main())
