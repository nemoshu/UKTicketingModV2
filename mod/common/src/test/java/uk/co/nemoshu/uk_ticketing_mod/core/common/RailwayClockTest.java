package uk.co.nemoshu.uk_ticketing_mod.core.common;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RailwayClockTest {
    private final RailwayClock clock = new RailwayClock();

    @Test
    void railwayDateStartsAtFourThirtyLondonTime() {
        Instant beforeStart = Instant.parse("2026-06-16T03:20:00Z");
        Instant afterStart = Instant.parse("2026-06-16T03:40:00Z");

        assertEquals(LocalDate.of(2026, 6, 15), clock.railwayDate(beforeStart));
        assertEquals(LocalDate.of(2026, 6, 16), clock.railwayDate(afterStart));
    }

    @Test
    void peakStatusHonoursWeekdayPeaksAndZoneOneEveningRule() {
        Instant morningPeak = Instant.parse("2026-06-16T07:00:00Z");
        Instant eveningPeak = Instant.parse("2026-06-16T17:00:00Z");

        assertEquals(PeakStatus.PEAK, clock.peakStatus(morningPeak, false, Set.of()));
        assertEquals(PeakStatus.PEAK, clock.peakStatus(eveningPeak, false, Set.of()));
        assertEquals(PeakStatus.OFF_PEAK, clock.peakStatus(eveningPeak, true, Set.of()));
    }

    @Test
    void peakStatusUsesDefinitionsOrderBoundaries() {
        assertEquals(
                PeakStatus.OFF_PEAK,
                clock.peakStatus(Instant.parse("2026-06-16T05:34:00Z"), false, Set.of())
        );
        assertEquals(
                PeakStatus.PEAK,
                clock.peakStatus(Instant.parse("2026-06-16T05:35:00Z"), false, Set.of())
        );
        assertEquals(
                PeakStatus.PEAK,
                clock.peakStatus(Instant.parse("2026-06-16T08:27:00Z"), false, Set.of())
        );
        assertEquals(
                PeakStatus.OFF_PEAK,
                clock.peakStatus(Instant.parse("2026-06-16T08:28:00Z"), false, Set.of())
        );
        assertEquals(
                PeakStatus.PEAK,
                clock.peakStatus(Instant.parse("2026-06-16T17:57:00Z"), false, Set.of())
        );
        assertEquals(
                PeakStatus.OFF_PEAK,
                clock.peakStatus(Instant.parse("2026-06-16T17:58:00Z"), false, Set.of())
        );
    }

    @Test
    void publicHolidaysAreOffPeak() {
        Instant morningPeak = Instant.parse("2026-06-16T07:00:00Z");

        assertEquals(
                PeakStatus.OFF_PEAK,
                clock.peakStatus(morningPeak, false, Set.of(LocalDate.of(2026, 6, 16)))
        );
    }
}
