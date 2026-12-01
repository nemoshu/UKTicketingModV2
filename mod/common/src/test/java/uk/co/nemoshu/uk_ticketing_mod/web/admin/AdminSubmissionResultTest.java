package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminSubmissionResultTest {
    @Test
    void preservesSubmittedValuesAndCheckboxState() {
        AdminFormValues values = AdminFormValues.submittedBuilder()
                .value("productId", "z1_2")
                .value("displayName", "Zones 1-2")
                .checked("available", false)
                .build();

        assertTrue(values.submitted());
        assertEquals("z1_2", values.value("productId"));
        assertEquals("", values.checkedAttribute("available", true));
        assertEquals("", values.value("missing"));
    }

    @Test
    void appliesDefaultCheckboxStateBeforeSubmission() {
        AdminFormValues values = AdminFormValues.empty();

        assertFalse(values.submitted());
        assertEquals("checked", values.checkedAttribute("available", true));
        assertEquals("", values.checkedAttribute("available", false));
    }

    @Test
    void rejectedResultCarriesAllMessagesAndPreservedForm() {
        AdminFormValues values = AdminFormValues.submittedBuilder()
                .value("fare", "bad")
                .build();
        AdminSubmissionResult<String> result = AdminSubmissionResult.rejected(List.of(
                AdminValidationMessage.error("productId", "Product id is required."),
                AdminValidationMessage.error("fare", "Fare is not valid.", "bad")
        ), values);

        assertFalse(result.accepted());
        assertTrue(result.value().isEmpty());
        assertEquals(2, result.messages().size());
        assertEquals("bad", result.preservedFormValues().value("fare"));
    }

    @Test
    void acceptedResultMustCarryValue() {
        assertThrows(IllegalArgumentException.class, () -> new AdminSubmissionResult<>(
                true,
                java.util.Optional.empty(),
                List.of(),
                AdminFormValues.empty()
        ));
    }
}
