package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminFieldErrorIndexTest {
    @Test
    void linksKnownPathsAndRetainsUnknownMessagesInSourceOrder() {
        AdminFieldErrorIndex index = new AdminFieldErrorIndex(List.of(
                AdminValidationMessage.error("zones", "First <problem>", "1 & 2"),
                AdminValidationMessage.error("snapshot.fares", "Whole-form problem"),
                AdminValidationMessage.error("zones", "Second problem")
        ), Map.of("zones", "fare-zones"));

        String summary = index.summaryFragment();
        assertTrue(summary.contains("tabindex=\"-1\" data-error-summary"));
        assertTrue(summary.contains("href=\"#fare-zones\""));
        assertTrue(summary.contains("First &lt;problem&gt;"));
        assertTrue(summary.contains("Submitted: 1 &amp; 2"));
        assertTrue(summary.contains("snapshot.fares"));
        assertFalse(summary.contains("href=\"#snapshot.fares\""));
        assertTrue(summary.indexOf("First") < summary.indexOf("Whole-form"));
        assertTrue(summary.indexOf("Whole-form") < summary.indexOf("Second"));
    }

    @Test
    void exposesDeterministicAriaAndOrderedEscapedInlineMessages() {
        AdminFieldErrorIndex index = new AdminFieldErrorIndex(List.of(
                AdminValidationMessage.error("zones", "First <problem>"),
                AdminValidationMessage.error("zones", "Second & problem")
        ), Map.of("zones", "fare-zones"));

        assertEquals(
                "aria-invalid=\"true\" aria-describedby=\"error-fare-zones\"",
                index.attributesFor("zones")
        );
        assertEquals(
                "aria-invalid=\"true\" aria-describedby=\"zones-help error-fare-zones\"",
                index.attributesFor("zones", "zones-help")
        );
        assertEquals(
                "<span class=\"field-error\" id=\"error-fare-zones\">"
                        + "First &lt;problem&gt;<br>Second &amp; problem</span>",
                index.inlineFragmentFor("zones")
        );
        assertEquals("", index.attributesFor("form"));
        assertEquals("aria-describedby=\"form-help\"", index.attributesFor("form", "form-help"));
        assertEquals("", index.inlineFragmentFor("form"));
    }

    @Test
    void rejectsUnstableControlIds() {
        assertThrows(IllegalArgumentException.class, () -> new AdminFieldErrorIndex(
                List.of(), Map.of("zones", "bad id")
        ));
    }

    @Test
    void derivesStableIdsForMechanicalFormAdoption() {
        AdminFieldErrorIndex index = AdminFieldErrorIndex.forFields(
                List.of(AdminValidationMessage.error("validityDays", "Invalid value")),
                "travelcard",
                "productId",
                "validityDays"
        );

        assertEquals(
                "aria-invalid=\"true\" aria-describedby=\"error-travelcard-validity-days\"",
                index.attributesFor("validityDays")
        );
        assertTrue(index.summaryFragment().contains("href=\"#travelcard-validity-days\""));
    }
}
