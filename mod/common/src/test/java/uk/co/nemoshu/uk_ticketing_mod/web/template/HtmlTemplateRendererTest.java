package uk.co.nemoshu.uk_ticketing_mod.web.template;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class HtmlTemplateRendererTest {
    private final HtmlTemplateRenderer renderer = new HtmlTemplateRenderer();

    @Test
    void escapesRenderedValues() {
        String html = renderer.render("home.html", Map.of("message", "<script>alert(1)</script>"));

        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    }

    @Test
    void rendersExplicitTrustedHtmlFragments() {
        String html = renderer.renderWithTrustedHtml(
                "customer-cards.html",
                Map.of("csrf", "token", "message", "<script>alert(1)</script>"),
                Map.of("cards", "<table><tbody><tr><td>safe fragment</td></tr></tbody></table>")
        );

        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
        assertTrue(html.contains("<table><tbody><tr><td>safe fragment</td></tr></tbody></table>"));
    }
}
