package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.presentation.UkDateDisplay;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class BackOfficeHistoryPeriods {

    private final RailwayClock clock;

    public BackOfficeHistoryPeriods(RailwayClock clock) {
        this.clock = clock;
    }

    public BackOfficeHistoryView emptyView(Optional<String> selectedPeriodId, Instant now) {
        List<BackOfficeHistoryPeriod> periods = periods(now);
        return new BackOfficeHistoryView(periods, select(periods, selectedPeriodId), List.of());
    }

    public BackOfficeHistoryView customView(LocalDate from, LocalDate until, Instant now) {
        List<BackOfficeHistoryPeriod> periods = new ArrayList<>(periods(now));
        LocalDate current = clock.railwayDate(now);
        if (from == null || until == null || until.isBefore(from)
                || from.isBefore(current.minusDays(56)) || !until.isBefore(current)) {
            throw new IllegalArgumentException("Choose start and end dates within the last eight weeks, with the end no earlier than the start and before today's railway day.");
        }
        BackOfficeHistoryPeriod custom = new BackOfficeHistoryPeriod("custom", "Custom date range",
                railwayStart(from), railwayStart(until.plusDays(1)));
        periods.add(custom);
        return new BackOfficeHistoryView(periods, custom, List.of());
    }

    public List<BackOfficeHistoryPeriod> periods(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("history period time must not be null");
        }
        LocalDate currentRailwayDate = clock.railwayDate(now);
        Instant currentRailwayDayStart = railwayStart(currentRailwayDate);
        List<BackOfficeHistoryPeriod> periods = new ArrayList<>();
        periods.add(new BackOfficeHistoryPeriod(
                "eight-weeks",
                "Last eight weeks",
                railwayStart(currentRailwayDate.minusDays(56)),
                currentRailwayDayStart
        ));
        periods.add(new BackOfficeHistoryPeriod(
                "recent",
                "Last seven days",
                railwayStart(currentRailwayDate.minusDays(7)),
                currentRailwayDayStart
        ));

        LocalDate currentWeekStartDate = clock.railwayWeekStart(now);
        for (int weekOffset = 0; weekOffset <= 8; weekOffset++) {
            LocalDate weekStartDate = currentWeekStartDate.minusWeeks(weekOffset);
            if (!weekStartDate.isBefore(currentRailwayDate) || weekStartDate.isBefore(currentRailwayDate.minusDays(56))) {
                continue;
            }
            periods.add(new BackOfficeHistoryPeriod(
                    "week-" + weekStartDate,
                    UkDateDisplay.date(weekStartDate) + "-" + UkDateDisplay.date(weekStartDate.plusDays(6)),
                    railwayStart(weekStartDate),
                    weekStartDate.plusWeeks(1).isAfter(currentRailwayDate)
                            ? currentRailwayDayStart : railwayStart(weekStartDate.plusWeeks(1))
            ));
        }
        return List.copyOf(periods);
    }

    public BackOfficeHistoryPeriod select(List<BackOfficeHistoryPeriod> periods, Optional<String> selectedPeriodId) {
        if (periods.isEmpty()) {
            throw new IllegalArgumentException("at least one history period is required");
        }
        return selectedPeriodId
                .flatMap(id -> periods.stream().filter(period -> period.periodId().equals(id)).findFirst())
                .orElse(periods.get(0));
    }

    private Instant railwayStart(LocalDate railwayDate) {
        return railwayDate.atTime(RailwayClock.RAILWAY_DAY_START)
                .atZone(RailwayClock.LONDON)
                .toInstant();
    }
}
