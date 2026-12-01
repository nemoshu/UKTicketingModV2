package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class TravelcardLoadPreflightTest {
    private final TravelcardLoadPreflight preflight = new TravelcardLoadPreflight();

    @Test
    void rejectsRequestedLoadSeparatedFromPendingCoverage() {
        assertThrows(IllegalArgumentException.class, () -> preflight.requireContiguousCoverage(
                List.of(),
                List.of(pending("first", entitlement(1, 2))),
                entitlement(5, 6)
        ));
    }

    @Test
    void acceptsRequestedLoadAdjacentToPendingCoverage() {
        assertDoesNotThrow(() -> preflight.requireContiguousCoverage(
                List.of(),
                List.of(pending("first", entitlement(1, 2))),
                entitlement(3, 4)
        ));
    }

    private static FulInstruction pending(String id, TravelcardEntitlement travelcard) {
        return new FulInstruction(
                new FulInstructionId(id),
                new CardNumber("card-1"),
                FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(),
                Optional.of(travelcard),
                Instant.parse("2026-07-15T10:00:00Z")
        );
    }

    private static TravelcardEntitlement entitlement(int firstZone, int secondZone) {
        return new TravelcardEntitlement(
                ZoneSet.fromNumbers(firstZone, secondZone),
                LocalDate.parse("2026-07-15"),
                LocalDate.parse("2026-07-21")
        );
    }
}
