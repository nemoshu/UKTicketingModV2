package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletCustomerRegistrationTest {
    private final HtmlTemplateRenderer templates = new HtmlTemplateRenderer();

    @Test
    void registrationExplainsAndEnforcesVisibleCredentialRules() {
        String html = templates.raw("customer-register.html");

        assertTrue(html.contains("value=\"{{username}}\""));
        assertTrue(html.contains("3-32 letters, numbers, dots, underscores, or hyphens"));
        assertTrue(html.contains("name=\"passwordConfirmation\""));
        assertTrue(html.contains("Use at least 8 characters"));
        assertTrue(html.contains("{{defects}}"));
        assertTrue(html.contains("{{passwordAttributes}}"));
        assertTrue(html.contains("{{passwordConfirmationAttributes}}"));
        assertTrue(html.contains("/static/admin-form-errors.js"));
    }

    @Test
    void passwordConfirmationMustMatchExactly() {
        assertEquals("", WebTicketingServlet.registrationPasswordMessage("password", "password"));
        assertEquals(
                "Passwords do not match.",
                WebTicketingServlet.registrationPasswordMessage("password", "different")
        );
    }

    @Test
    void customerHomeUsesCardholderLanguage() {
        String html = templates.raw("customer-home.html");

        assertTrue(html.contains("My Nautilus account"));
        assertFalse(html.contains("Customer Back-office"));
    }
}
