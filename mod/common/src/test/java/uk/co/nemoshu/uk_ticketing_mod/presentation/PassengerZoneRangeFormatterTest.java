package uk.co.nemoshu.uk_ticketing_mod.presentation;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PassengerZoneRangeFormatterTest {
    @Test
    void formatsSingleZoneAndContiguousRanges() {
        assertEquals("Zone 3", PassengerZoneRangeFormatter.format(ZoneSet.fromNumbers(3)));
        assertEquals("Zones 1-2", PassengerZoneRangeFormatter.format(ZoneSet.fromNumbers(1, 2)));
        assertEquals("Zones 1-6", PassengerZoneRangeFormatter.format(ZoneSet.fromNumbers(1, 2, 3, 4, 5, 6)));
    }

    @Test
    void preservesGapsInsteadOfImplyingCoverageBetweenSeparateRanges() {
        assertEquals("Zones 1 and 3", PassengerZoneRangeFormatter.format(ZoneSet.fromNumbers(1, 3)));
        assertEquals("Zones 1-2, 4 and 6-7",
                PassengerZoneRangeFormatter.format(ZoneSet.fromNumbers(7, 2, 1, 6, 4, 2)));
    }

    @Test
    void rejectsMissingCoverage() {
        assertThrows(IllegalArgumentException.class, () -> PassengerZoneRangeFormatter.format(ZoneSet.empty()));
        assertThrows(IllegalArgumentException.class, () -> PassengerZoneRangeFormatter.format(null));
    }
}
