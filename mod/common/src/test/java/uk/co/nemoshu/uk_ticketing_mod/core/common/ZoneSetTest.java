package uk.co.nemoshu.uk_ticketing_mod.core.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneSetTest {
    @Test
    void validatesZoneRange() {
        assertThrows(IllegalArgumentException.class, () -> new Zone(0));
        assertThrows(IllegalArgumentException.class, () -> new Zone(16));
    }

    @Test
    void detectsContiguousZones() {
        assertTrue(ZoneSet.fromNumbers(1, 2, 3).isContiguous());
        assertFalse(ZoneSet.fromNumbers(1, 3).isContiguous());
    }

    @Test
    void travelcardsRequireTwoAdjacentZones() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new TravelcardEntitlement(ZoneSet.fromNumbers(1), java.time.LocalDate.now(), java.time.LocalDate.now())
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> new TravelcardEntitlement(ZoneSet.fromNumbers(1, 3), java.time.LocalDate.now(), java.time.LocalDate.now())
        );
    }
}
