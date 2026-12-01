package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PublicCapQueryInputTest {
    @Test
    void mapsRailBoundsToEveryZoneInTheInclusiveRange() {
        PublicCapQueryInput input = PublicCapQueryInput.parse("RAIL", "2", "5", null);

        assertEquals(PublicCapQueryInput.CapType.RAIL, input.capType());
        assertEquals(Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(2, 3, 4, 5))), input.zoneConfiguration());
        assertEquals("2", input.lowZoneValue());
        assertEquals("5", input.highZoneValue());
    }

    @Test
    void busAndTramModeNeverUsesSubmittedZoneValues() {
        PublicCapQueryInput input = PublicCapQueryInput.parse("BUS_TRAM", "bad", "99", null);

        assertEquals(PublicCapQueryInput.CapType.BUS_TRAM, input.capType());
        assertEquals(Optional.empty(), input.zoneConfiguration());
    }

    @Test
    void rejectsInvalidNewRailQueriesAndUnknownTypes() {
        assertThrows(IllegalArgumentException.class, () -> PublicCapQueryInput.parse("RAIL", "", "2", null));
        assertThrows(IllegalArgumentException.class, () -> PublicCapQueryInput.parse("RAIL", "one", "2", null));
        assertThrows(IllegalArgumentException.class, () -> PublicCapQueryInput.parse("RAIL", "0", "2", null));
        assertThrows(IllegalArgumentException.class, () -> PublicCapQueryInput.parse("RAIL", "1", "16", null));
        assertThrows(IllegalArgumentException.class, () -> PublicCapQueryInput.parse("RAIL", "4", "2", null));
        assertThrows(IllegalArgumentException.class, () -> PublicCapQueryInput.parse("OTHER", "1", "2", null));
    }

    @Test
    void preservesTheFormerZoneGrammarOnlyWhenCapTypeIsAbsent() {
        PublicCapQueryInput rail = PublicCapQueryInput.parse(null, null, null, "1-3");
        PublicCapQueryInput busTram = PublicCapQueryInput.parse(null, null, null, "");

        assertEquals(PublicCapQueryInput.CapType.RAIL, rail.capType());
        assertEquals(Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(1, 2, 3))), rail.zoneConfiguration());
        assertEquals(PublicCapQueryInput.CapType.BUS_TRAM, busTram.capType());
        assertEquals(Optional.empty(), busTram.zoneConfiguration());
    }

    @Test
    void explicitModeDoesNotFallBackToLegacyZones() {
        assertThrows(
                IllegalArgumentException.class,
                () -> PublicCapQueryInput.parse("RAIL", "", "", "1-2")
        );
    }
}
