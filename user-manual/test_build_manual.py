import json
from html.parser import HTMLParser
import unittest

import build_manual


class PageReferences(HTMLParser):
    def __init__(self):
        super().__init__()
        self.ids = set()
        self.anchors = set()

    def handle_starttag(self, tag, attrs):
        attrs = dict(attrs)
        if "id" in attrs:
            self.ids.add(attrs["id"])
        if tag == "a" and attrs.get("href", "").startswith("#"):
            self.anchors.add(attrs["href"][1:])


class ManualLookupNavigationTest(unittest.TestCase):
    def test_generated_cross_references_resolve(self):
        build_manual.main()
        references = PageReferences()
        references.feed(build_manual.OUT.read_text(encoding="utf-8"))

        self.assertEqual(set(), references.anchors - references.ids)
        self.assertIn("surface-getting-started", references.anchors)

    def test_getting_started_is_first_walkthrough(self):
        documents = [build_manual.parse(path) for path in build_manual.CONTENT.glob("*.md")]
        walkthroughs = sorted((meta for meta, _ in documents if meta["part"] == "using"),
                              key=lambda meta: meta["order"])

        self.assertEqual("surface-getting-started", walkthroughs[0]["id"])
        self.assertEqual(5, walkthroughs[0]["order"])
        meta, body = build_manual.parse(build_manual.CONTENT / "surface-getting-started.md")
        section = build_manual.render_section(meta, body)
        self.assertIn("ukticketing web-admin add &lt;username&gt; &lt;password&gt;", section)
        self.assertIn("/ukticketing pom-station &lt;x&gt; &lt;y&gt; &lt;z&gt; &lt;station-id&gt;", section)
        self.assertIn("http://127.0.0.1:8765/admin/login", section)

    def test_every_section_returns_to_contents(self):
        meta = {"id": "sample", "title": "Sample"}

        section = build_manual.render_section(meta, "Example text")

        self.assertIn('class="back-to-contents" href="#contents"', section)

    def test_citations_are_local_collapsed_source_disclosures(self):
        meta = {"id": "sample", "title": "Sample"}

        section = build_manual.render_section(meta, "Text.\n\n*Example Order article 1.*")

        self.assertIn('<details class="source"><summary>Source</summary>', section)
        self.assertIn("Example Order article 1.", section)
        self.assertNotIn('class="cite"', section)
        self.assertIn('id="sample-heading" tabindex="-1"', section)

    def test_search_entry_excludes_citation_text(self):
        meta = {"id": "sample", "title": "Sample"}

        entry = build_manual.search_entry(
            meta,
            "## Helpful heading\n\nPassenger explanation.\n\n- List-only phrase\n\n*Private citation phrase.*",
        )

        self.assertIn("Helpful heading", entry["text"])
        self.assertIn("Passenger explanation", entry["text"])
        self.assertNotIn("List-only phrase", entry["text"])
        self.assertNotIn("Private citation phrase", entry["text"])

    def test_generated_page_exposes_lookup_controls(self):
        build_manual.main()
        page = build_manual.OUT.read_text(encoding="utf-8")

        self.assertIn('id="manual-search"', page)
        self.assertIn('id="toc-toggle"', page)
        self.assertIn('id="search-results"', page)
        self.assertIn('id="previous-result"', page)
        self.assertIn('id="next-result"', page)
        self.assertIn('src="manual.js?v=', page)
        self.assertIn('href="style.css?v=', page)
        self.assertEqual(20, page.count('class="back-to-contents"'))
        self.assertEqual(0, page.count('<details class="source">'))

        marker = build_manual.MANIFEST.read_text(encoding="ascii").strip()
        self.assertEqual(build_manual.payload_hash(), marker)

        marker_text = page.split('<script type="application/json" id="manual-search-data">', 1)[1].split("</script>", 1)[0]
        entries = json.loads(marker_text)
        self.assertEqual(20, len(entries))
        self.assertTrue(all(entry["headingId"].endswith("-heading") for entry in entries))
        self.assertNotIn("The full list and their windows", " ".join(entry["text"] for entry in entries))
        self.assertIn("Bus and tram journeys have no zones", " ".join(entry["text"] for entry in entries))

        script = (build_manual.HERE / "site" / "manual.js").read_text(encoding="utf-8")
        self.assertIn('event.key === "Enter"', script)
        self.assertIn("appendHighlightedText(heading, result.title, query)", script)
        self.assertIn("appendHighlightedText(snippet, matchingSnippet(result.text, query), query)", script)
        self.assertIn("document.getElementById(result.headingId).focus()", script)


if __name__ == "__main__":
    unittest.main()
