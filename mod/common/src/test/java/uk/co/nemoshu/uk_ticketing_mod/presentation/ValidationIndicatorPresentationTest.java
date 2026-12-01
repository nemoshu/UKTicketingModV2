package uk.co.nemoshu.uk_ticketing_mod.presentation;

import org.junit.jupiter.api.Test;

import static uk.co.nemoshu.uk_ticketing_mod.presentation.ValidationIndicatorPresentation.State.*;
import static uk.co.nemoshu.uk_ticketing_mod.presentation.ValidationIndicatorPresentation.state;
import static org.junit.jupiter.api.Assertions.*;

final class ValidationIndicatorPresentationTest {
    @Test
    void configuredIdleReaderIsAmberNotGreen() {
        assertEquals(AMBER, state(-1, false, -1, 100));
    }

    @Test
    void acceptedFeedbackIsGreenThenReturnsToAmberAtTheBoundary() {
        assertEquals(GREEN, state(0, false, 100, 100));
        assertEquals(GREEN, state(0, false, 100, 159));
        assertEquals(AMBER, state(0, false, 100, 160));
    }

    @Test
    void rejectionIsRedThenWorkingReaderReturnsToAmber() {
        assertEquals(RED, state(21, false, 100, 100));
        assertEquals(RED, state(21, false, 100, 159));
        assertEquals(AMBER, state(21, false, 100, 160));
    }

    @Test
    void configurationFailureDoesNotInventAnOutOfServiceLightState() {
        assertEquals(AMBER, state(-1, false, -1, 100));
        assertEquals(RED, state(75, false, 100, 120));
        assertEquals(AMBER, state(75, false, 100, 160));
    }

    @Test
    void emergencyAcceptanceFlashesGreenDistinctFromOrdinaryAcceptance() {
        assertEquals(GREEN, state(0, true, 100, 100));
        assertEquals(OFF, state(0, true, 100, 105));
        assertEquals(GREEN, state(0, true, 100, 110));
        assertEquals(AMBER, state(0, true, 100, 160));
    }

    @Test
    void restartWithoutTransientReceiptDoesNotReplayOldSuccess() {
        assertEquals(AMBER, state(0, false, -1, 100));
        assertEquals(AMBER, state(0, false, 200, 100));
        assertEquals(AMBER, state(-1, false, 100, 100));
    }
}
