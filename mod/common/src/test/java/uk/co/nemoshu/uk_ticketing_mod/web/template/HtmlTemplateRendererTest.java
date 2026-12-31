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
    void retainsInvalidAdministratorValuesThatNativeInputsWouldClear() {
        String amounts = renderer.render("admin-fare-data-draft-cap-levels.html", Map.of("amountPence", "1<2"));
        assertTrue(amounts.contains("type=\"text\" name=\"amountPence\" value=\"1&lt;2\""));
        String date = renderer.render("admin-fare-data-draft.html", Map.of("validFrom", "2026-02-29"));
        assertTrue(date.contains("type=\"text\" name=\"validFrom\" value=\"2026-02-29\""));
        assertTrue(renderer.render("admin-fare-data-draft.html", Map.of("validFrom", "2028-02-29"))
                .contains("type=\"date\" name=\"validFrom\" value=\"2028-02-29\""));
        assertTrue(renderer.render("admin-fare-data-draft-cap-levels.html", Map.of("amountPence", "0"))
                .contains("type=\"number\" min=\"0\" name=\"amountPence\" value=\"0\""));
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
