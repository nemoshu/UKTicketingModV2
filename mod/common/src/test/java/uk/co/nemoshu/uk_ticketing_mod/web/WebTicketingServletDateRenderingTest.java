package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapRule;
import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletDateRenderingTest {
    @Test
    void customerTravelcardAndPendingInstructionUseUkDates() throws Exception {
        TravelcardEntitlement travelcard = new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2),
                LocalDate.of(2026, 10, 19), LocalDate.of(2026, 10, 25));
        Method travelcards = WebTicketingServlet.class.getDeclaredMethod("travelcardsFragment", List.class);
        travelcards.setAccessible(true);
        String travelcardHtml = (String) travelcards.invoke(null, List.of(travelcard));
        assertTrue(travelcardHtml.contains("19/10/2026"));
        assertTrue(travelcardHtml.contains("25/10/2026"));

        FulInstruction instruction = new FulInstruction(new FulInstructionId("ful-1"),
                new CardNumber("1234567890"), FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(), Optional.of(travelcard), Instant.parse("2026-10-19T10:30:00Z"));
        Method pending = WebTicketingServlet.class.getDeclaredMethod("pendingFulFragment", List.class, boolean.class);
        pending.setAccessible(true);
        String pendingHtml = (String) pending.invoke(null, List.of(instruction), false);
        assertTrue(pendingHtml.contains("19/10/2026 to 25/10/2026"));
        assertTrue(pendingHtml.contains("19/10/2026 11:30"));
        assertFalse(pendingHtml.contains("11:30:00 BST"));

        String adminPendingHtml = (String) pending.invoke(null, List.of(instruction), true);
        assertTrue(adminPendingHtml.contains("19/10/2026 11:30:00 BST"));

        Method failed = WebTicketingServlet.class.getDeclaredMethod("failedFulFragment", List.class, boolean.class);
        failed.setAccessible(true);
        FulInstructionFailure failure = new FulInstructionFailure(instruction,
                Instant.parse("2026-10-19T10:30:00Z"), FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS);
        String failedHtml = (String) failed.invoke(null, List.of(failure), false);
        assertTrue(failedHtml.contains("19/10/2026 11:30"));
        assertFalse(failedHtml.contains("11:30:00 BST"));

        String form = new HtmlTemplateRenderer().renderWithTrustedHtml("customer-travelcards.html",
                Map.of("cardNumber", "1234567890", "cardUrlPart", "1234567890",
                "csrf", "token", "message", "",
                        "startDate", "2026-10-19"),
                Map.of("productOptions", "<option value=\"weekly\">Weekly</option>"));
        assertTrue(form.contains("type=\"date\" name=\"startDate\" value=\"2026-10-19\""));
    }

    @Test
    void capOverrideLabelIsUkDateButHiddenActionValueStaysIso() throws Exception {
        AdminFareDataDraftCapRule rule = new AdminFareDataDraftCapRule("daily", "DAY", true, "holiday",
                Optional.of("2026-12-25"), "Christmas", List.of("RAIL"), List.of("HOLIDAY"),
                "04:30", "04:30_NEXT_DAY", List.of("OFF_PEAK"), List.of(), List.of(), "test");
        Method fragment = WebTicketingServlet.class.getDeclaredMethod("adminCapRulesFragment",
                String.class, String.class, List.class);
        fragment.setAccessible(true);
        String html = (String) fragment.invoke(null, "draft-1", "csrf", List.of(rule));

        assertTrue(html.contains("Override 25/12/2026"));
        assertTrue(html.contains("name=\"overrideDate\" value=\"2026-12-25\""));
    }
}
