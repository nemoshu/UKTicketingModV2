package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class BackOfficeHistoryPeriodsTest {
    @Test
    void exposesEightWeeksBeforeTheCurrentRailwayDayThenConvenienceRanges() {
        Instant now = Instant.parse("2026-06-17T10:00:00Z");
        BackOfficeHistoryPeriods periods = new BackOfficeHistoryPeriods(new RailwayClock());

        List<BackOfficeHistoryPeriod> options = periods.periods(now);

        assertEquals("eight-weeks", options.get(0).periodId());
        assertEquals("Last eight weeks", options.get(0).label());
        assertEquals(Instant.parse("2026-04-22T03:30:00Z"), options.get(0).startInclusive());
        assertEquals(Instant.parse("2026-06-17T03:30:00Z"), options.get(0).endExclusive());
        assertEquals(10, options.size());
        assertEquals("recent", options.get(1).periodId());
        assertEquals("Last seven days", options.get(1).label());
        assertEquals(Instant.parse("2026-06-10T03:30:00Z"), options.get(1).startInclusive());
        assertEquals(Instant.parse("2026-06-17T03:30:00Z"), options.get(1).endExclusive());
        assertEquals("week-2026-06-15", options.get(2).periodId());
        assertEquals("15/06/2026-21/06/2026", options.get(2).label());
        assertEquals(Instant.parse("2026-06-15T03:30:00Z"), options.get(2).startInclusive());
        assertEquals(Instant.parse("2026-06-17T03:30:00Z"), options.get(2).endExclusive());
        assertEquals("week-2026-06-08", options.get(3).periodId());
        assertEquals(Instant.parse("2026-06-08T03:30:00Z"), options.get(3).startInclusive());
        assertEquals(Instant.parse("2026-06-15T03:30:00Z"), options.get(3).endExclusive());
    }

    @Test
    void selectsRequestedPeriodOrFallsBackToEightWeeksBeforeCurrentRailwayDay() {
        Instant now = Instant.parse("2026-06-17T10:00:00Z");
        BackOfficeHistoryPeriods periods = new BackOfficeHistoryPeriods(new RailwayClock());
        List<BackOfficeHistoryPeriod> options = periods.periods(now);

        assertEquals(options.get(2), periods.select(options, Optional.of(options.get(2).periodId())));
        assertEquals(options.get(0), periods.select(options, Optional.of("unknown")));
        assertEquals(options.get(0), periods.select(options, Optional.empty()));
    }

    @Test
    void recentPeriodUsesLondonRailwayDatesAcrossBothClockChanges() {
        BackOfficeHistoryPeriods periods = new BackOfficeHistoryPeriods(new RailwayClock());
        BackOfficeHistoryPeriod spring = periods.periods(Instant.parse("2026-04-01T12:00:00Z")).get(1);
        assertEquals(Instant.parse("2026-03-25T04:30:00Z"), spring.startInclusive());
        assertEquals(Instant.parse("2026-04-01T03:30:00Z"), spring.endExclusive());
        BackOfficeHistoryPeriod autumn = periods.periods(Instant.parse("2026-10-28T12:00:00Z")).get(1);
        assertEquals(Instant.parse("2026-10-21T03:30:00Z"), autumn.startInclusive());
        assertEquals(Instant.parse("2026-10-28T04:30:00Z"), autumn.endExclusive());
    }

    @Test
    void customRangeIncludesWholeLondonRailwayDaysAcrossClockChanges() {
        BackOfficeHistoryPeriods periods = new BackOfficeHistoryPeriods(new RailwayClock());
        BackOfficeHistoryPeriod spring = periods.customView(LocalDate.parse("2026-03-28"),
                LocalDate.parse("2026-03-29"), Instant.parse("2026-04-01T12:00:00Z")).selectedPeriod();
        assertEquals(Instant.parse("2026-03-28T04:30:00Z"), spring.startInclusive());
        assertEquals(Instant.parse("2026-03-30T03:30:00Z"), spring.endExclusive());
        BackOfficeHistoryPeriod autumn = periods.customView(LocalDate.parse("2026-10-24"),
                LocalDate.parse("2026-10-25"), Instant.parse("2026-10-28T12:00:00Z")).selectedPeriod();
        assertEquals(Instant.parse("2026-10-24T03:30:00Z"), autumn.startInclusive());
        assertEquals(Instant.parse("2026-10-26T04:30:00Z"), autumn.endExclusive());
    }

    @Test
    void customRangeRejectsMissingReversedCurrentAndOutOfWindowDates() {
        BackOfficeHistoryPeriods periods = new BackOfficeHistoryPeriods(new RailwayClock());
        Instant now = Instant.parse("2026-11-02T12:00:00Z");
        LocalDate today = LocalDate.parse("2026-11-02");
        assertThrows(IllegalArgumentException.class, () -> periods.customView(null, today.minusDays(1), now));
        assertThrows(IllegalArgumentException.class, () -> periods.customView(today.minusDays(1), null, now));
        assertThrows(IllegalArgumentException.class, () -> periods.customView(today.minusDays(1), today.minusDays(2), now));
        assertThrows(IllegalArgumentException.class, () -> periods.customView(today.minusDays(1), today, now));
        assertThrows(IllegalArgumentException.class, () -> periods.customView(today.minusDays(57), today.minusDays(1), now));
        var all = periods.customView(today.minusDays(56), today.minusDays(1), now).selectedPeriod();
        assertEquals(Instant.parse("2026-09-07T03:30:00Z"), all.startInclusive());
        assertEquals(Instant.parse("2026-11-02T04:30:00Z"), all.endExclusive());
        assertEquals(8, periods.periods(now).stream().filter(period -> period.periodId().startsWith("week-")).count());
    }
}
