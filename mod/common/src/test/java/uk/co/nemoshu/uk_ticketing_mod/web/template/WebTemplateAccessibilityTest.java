package uk.co.nemoshu.uk_ticketing_mod.web.template;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTemplateAccessibilityTest {
    private static final Path TEMPLATES = Path.of(
            "src/main/resources/assets/uk-ticketing-mod/web/templates"
    );
    private static final Path STYLESHEET = Path.of(
            "src/main/resources/assets/uk-ticketing-mod/web/static/style.css"
    );
    private static final Path HISTORY_SCRIPT = Path.of(
            "src/main/resources/assets/uk-ticketing-mod/web/static/history-details.js"
    );

    @Test
    void everyPageDeclaresTheResponsiveViewport() throws IOException {
        List<Path> templates;
        try (var paths = Files.list(TEMPLATES)) {
            templates = paths.filter(path -> path.toString().endsWith(".html")).toList();
        }

        assertEquals(59, templates.size(), "template inventory changed; review the new page as part of the baseline");
        for (Path template : templates) {
            String html = Files.readString(template);
            assertTrue(
                    html.contains("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"),
                    () -> template.getFileName() + " has no responsive viewport"
            );
        }
    }

    @Test
    void pageMessagesExposePoliteStatusSemantics() throws IOException {
        try (var paths = Files.list(TEMPLATES)) {
            for (Path template : paths.filter(path -> path.toString().endsWith(".html")).toList()) {
                String html = Files.readString(template);
                assertTrue(
                        !html.contains("<p class=\"message\">")
                                && (!html.contains("<p class=\"message\"")
                                || html.contains("<p class=\"message\" role=\"status\" aria-live=\"polite\">")),
                        () -> template.getFileName() + " has a message without status semantics"
                );
            }
        }
    }

    @Test
    void historyControlsExposeExpandedState() throws IOException {
        for (String name : List.of("customer-history.html", "admin-card-history.html")) {
            String html = Files.readString(TEMPLATES.resolve(name));
            assertTrue(html.contains("id=\"toggle-details\" aria-expanded=\"false\""));
            assertTrue(html.contains("<script src=\"/static/history-details.js\" defer></script>"));
            assertTrue(!html.contains("row.addEventListener"));
        }
        String script = Files.readString(HISTORY_SCRIPT);
        assertTrue(script.contains("button.setAttribute(\"aria-expanded\", String(open))"));
        assertTrue(script.contains("if (!button.contains(event.target))"));
        assertTrue(script.contains("button.click()"));
        assertTrue(script.contains("document.querySelectorAll(\".history-summary-control\")"));
        assertTrue(!script.contains("keydown"), "native button keyboard behaviour must remain intact");
    }

    @Test
    void sharedStylesPreventNarrowViewportOverflowAndShowKeyboardFocus() throws IOException {
        String css = Files.readString(STYLESHEET);

        assertTrue(css.contains("box-sizing: border-box"));
        assertTrue(css.contains(":focus-visible"));
        assertTrue(css.contains("overflow-x: auto"));
        assertTrue(css.contains(".form > *"));
        assertTrue(css.contains(".form input:not([type=\"checkbox\"]):not([type=\"radio\"])"));
        assertTrue(css.contains("max-width: 100%"));
    }
}
