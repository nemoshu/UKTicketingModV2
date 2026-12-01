package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class JourneyFareAssessmentTest {
    private static final Instant TIME = Instant.parse("2026-06-17T09:00:00Z");

    @Test
    void cappingIsStrictReductionNotZeroChargeOrExactEquality() {
        assertTrue(assessment(300, 0, 90, false).capReducedCharge());
        assertTrue(assessment(300, 0, 0, false).capReducedCharge());
        assertFalse(assessment(300, 0, 300, false).capReducedCharge());
        assertFalse(assessment(0, 0, 0, false).capReducedCharge());
        assertFalse(assessment(300, 300, 300, false).capReducedCharge());
    }

    @Test
    void extensionRecordsOnlyPositiveIncrementAndCanCoexistWithCapping() {
        JourneyFareAssessment partial = assessment(400, 200, 250, true);
        assertTrue(partial.capReducedCharge());
        assertEquals(Money.ofPence(50), partial.outsideTravelcardCharge());
        assertEquals(Money.ZERO, assessment(400, 200, 200, true).outsideTravelcardCharge());
        assertEquals(Money.ZERO, assessment(400, 200, 250, false).outsideTravelcardCharge());
    }

    @Test
    void rejectsContradictoryPersistedEvidence() {
        assertThrows(IllegalArgumentException.class, () -> assessment(100, 0, 101, false));
        assertThrows(IllegalArgumentException.class, () -> assessment(100, 50, 49, false));
        assertThrows(IllegalArgumentException.class, () -> new JourneyFareAssessment(
                TransportMode.RAIL, "chain", TIME, TIME, Money.ofPence(100), Money.ZERO,
                Money.ofPence(100), true, Money.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new JourneyFareAssessment(
                TransportMode.RAIL, "chain", TIME, TIME, Money.ofPence(100), Money.ZERO,
                Money.ofPence(50), true, Money.ofPence(51)));
    }

    private static JourneyFareAssessment assessment(long uncapped, long before, long after, boolean extension) {
        return JourneyFareAssessment.settled(TransportMode.RAIL, "chain", TIME, TIME,
                Money.ofPence(uncapped), Money.ofPence(before), Money.ofPence(after), extension);
    }
}
