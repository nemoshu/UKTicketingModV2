package uk.co.nemoshu.uk_ticketing_mod.web.template;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebAdminNavigationTest {
    private final HtmlTemplateRenderer templates = new HtmlTemplateRenderer();

    @Test
    void groupsTheAdminHomeByOperatorTask() {
        String html = templates.raw("admin-home.html");

        assertTrue(html.contains("Customers and access"));
        assertTrue(html.contains("Fares and products"));
        assertTrue(html.contains("Network and devices"));
        assertTrue(html.contains("Build, validate, and publish fare snapshots"));
        assertTrue(html.contains("Link rail stations and tram stops for in-gateline interchange."));
        assertFalse(html.contains("Pair entrance and exit devices into managed gatelines."));
        assertTrue(html.contains("href=\"/manual/#surface-admin-fare-data\""));
    }

    @Test
    void linksThePrimaryProductSurfacesToStableManualSections() {
        assertTrue(templates.raw("home.html").contains("href=\"/manual/\""));
        assertTrue(templates.raw("fare-finder.html").contains("href=\"/manual/#surface-fare-finder\""));
        assertTrue(templates.raw("fare-finder-caps-and-travelcards.html").contains("href=\"/manual/#concept-caps\""));
        assertTrue(templates.raw("fare-finder-caps-and-travelcards.html").contains(
                "href=\"/manual/#concept-travelcards\""
        ));
        assertTrue(templates.raw("customer-home.html").contains(
                "href=\"/manual/#surface-customer-account\""
        ));
    }

    @Test
    void presentsDraftEditorsInReferenceDependencyOrder() {
        String html = templates.raw("admin-fare-data-draft.html");

        assertBefore(html, "/stations", "/network-nodes");
        assertBefore(html, "/network-nodes", "/network-links");
        assertBefore(html, "/fare-scales", "/fare-table");
        assertBefore(html, "/route-descriptions", "/route-candidates");
        assertBefore(html, "/route-candidates", "/route-pricing");
        assertBefore(html, "/cap-identities", "/cap-levels");
        assertBefore(html, "/mjt-policy", "/mjt-overrides");
    }

    private static void assertBefore(String html, String earlier, String later) {
        int earlierIndex = html.indexOf(earlier);
        int laterIndex = html.indexOf(later);
        assertTrue(earlierIndex >= 0, () -> "Missing " + earlier);
        assertTrue(laterIndex >= 0, () -> "Missing " + later);
        assertTrue(earlierIndex < laterIndex, () -> earlier + " should appear before " + later);
    }
}
