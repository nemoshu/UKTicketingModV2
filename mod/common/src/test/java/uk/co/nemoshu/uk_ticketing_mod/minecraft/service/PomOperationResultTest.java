package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PomOperationResultTest {
    @Test
    void confirmationFitsEvenWhenTheClassNameFillsTheStringField() {
        String name = "x".repeat(32_767 - "Updated concession to .".length());
        assertEquals("Updated concession to " + name + ".", PomOperationResult.concessionUpdated(name));
        assertEquals("Concession updated.", PomOperationResult.concessionUpdated(name + "x"));
        assertEquals("Concession updated.", PomOperationResult.concessionUpdated("x".repeat(32_767)));
    }

    @Test
    void openingHistoryReturnsRowsWithoutStatusText() {
        var cardNumber = new CardNumber("test-card");
        var home = new PomSnapshot(PomView.CARD_HOME, Optional.empty(), true, Optional.of(cardNumber),
                "£15.40", List.of(), "", List.of(), Optional.empty(), List.of(), false, List.of());
        var row = new PomHistoryRow("Fri 20 Nov", "06:47", "MTP to CRS", "£4.60", "£15.40");

        for (List<PomHistoryRow> rows : List.of(List.<PomHistoryRow>of(), List.of(row))) {
            var result = PomOperationResult.openJourneyHistory(home, rows);
            var history = result.snapshot().orElseThrow();

            assertTrue(result.success());
            assertEquals("", result.displayText());
            assertTrue(history.message().isEmpty());
            assertEquals(PomView.JOURNEY_HISTORY, history.view());
            assertEquals(rows, history.journeyHistoryRows());
            assertEquals(Optional.of(cardNumber), history.cardNumber());
        }
    }
}
