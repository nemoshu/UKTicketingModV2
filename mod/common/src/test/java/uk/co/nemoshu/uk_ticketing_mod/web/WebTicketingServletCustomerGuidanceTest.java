package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletCustomerGuidanceTest {
    private final HtmlTemplateRenderer templates = new HtmlTemplateRenderer();

    @Test
    void explainsHowQueuedChangesReachTheCard() {
        assertTrue(templates.raw("customer-top-up.html").contains("present the card at a barrier or validator"));
        assertTrue(templates.raw("customer-travelcards.html").contains("present the card at a barrier or validator"));
        assertTrue(templates.raw("customer-card.html").contains("waiting to be collected"));
    }

    @Test
    void mapsKnownQueueResultsToSpecificConfirmationMessages() {
        assertEquals(
                "Top-up queued. Present the card at a barrier or validator to add it to the card.",
                WebTicketingServlet.customerQueueMessage("top-up")
        );
        assertEquals(
                "Travelcard queued. Present the card at a barrier or validator to load it onto the card.",
                WebTicketingServlet.customerQueueMessage("travelcard")
        );
        assertEquals("", WebTicketingServlet.customerQueueMessage("unknown"));
    }

    @Test
    void publicEntryPointsExplainTheirAudienceAndCapInput() {
        assertTrue(templates.raw("home.html").contains("My Nautilus account"));
        assertTrue(templates.raw("home.html").contains("Configure fares, products, devices"));
        assertTrue(templates.raw("fare-finder-bus-and-tram.html").contains("Bus and tram fares"));
        assertTrue(templates.raw("fare-finder-caps-and-travelcards.html").contains("Rail zones"));
        assertTrue(templates.raw("customer-cards.html").contains("hover over an issued Nautilus Card"));
    }

    @Test
    void instructionStateUsesCustomerFacingLanguage() {
        assertEquals("Top-up", WebTicketingServlet.fulTypeLabel(FulInstructionType.TOP_UP));
        assertEquals("Travelcard", WebTicketingServlet.fulTypeLabel(FulInstructionType.TRAVELCARD_LOAD));
        assertEquals("Card termination", WebTicketingServlet.fulTypeLabel(FulInstructionType.TERMINATION));
        assertTrue(templates.raw("customer-card.html").contains("These changes were not loaded onto the card"));
    }
}
