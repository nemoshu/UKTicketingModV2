package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PomOptionPresentationTest {
    @Test
    void confirmationLabelFitsTheButtonAndNamesTheAction() {
        String label = PomOptionPresentation.buttonLabel(
                "Adult Zones 1-9 Annual Travelcard",
                true
        );

        assertTrue(label.startsWith("Confirm: "));
        assertTrue(label.length() <= 18);
    }

    @Test
    void tooltipRetainsTheCompleteConfiguredText() {
        assertEquals(
                "Adult Zones 1-9 Annual Travelcard\nValid from the selected railway day",
                PomOptionPresentation.tooltip(
                        "Adult Zones 1-9 Annual Travelcard",
                        "Valid from the selected railway day"
                )
        );
    }

    @Test
    void selectionKeysKeepActionsDistinct() {
        assertEquals("travelcard:adult", PomOptionPresentation.selectionKey("travelcard", "adult"));
        assertEquals("concession:adult", PomOptionPresentation.selectionKey("concession", "adult"));
    }

    @Test
    void confirmationMessageStatesTheActionWithoutTruncatedText() {
        assertEquals("Select again to load this Travelcard.",
                PomOptionPresentation.confirmationMessage("travelcard"));
        assertEquals("Select again to apply this concession.",
                PomOptionPresentation.confirmationMessage("concession"));
        assertEquals("Select again to confirm this option.",
                PomOptionPresentation.confirmationMessage("other"));
    }
}
