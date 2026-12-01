package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Set;

public final class RailwayClock {
    public static final ZoneId LONDON = ZoneId.of("Europe/London");
    public static final LocalTime RAILWAY_DAY_START = LocalTime.of(4, 30);

    private static final LocalTime MORNING_PEAK_START = LocalTime.of(6, 35);
    private static final LocalTime MORNING_PEAK_END = LocalTime.of(9, 27);
    private static final LocalTime EVENING_PEAK_START = LocalTime.of(16, 5);
    private static final LocalTime EVENING_PEAK_END = LocalTime.of(18, 57);

    public LocalDate railwayDate(Instant instant) {
        LocalDateTime local = LocalDateTime.ofInstant(instant, LONDON);
        if (local.toLocalTime().isBefore(RAILWAY_DAY_START)) {
            return local.toLocalDate().minusDays(1);
        }
        return local.toLocalDate();
    }

    public LocalDate railwayWeekStart(Instant instant) {
        LocalDate railwayDate = railwayDate(instant);
        int daysSinceMonday = railwayDate.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue();
        return railwayDate.minusDays(daysSinceMonday);
    }

    public PeakStatus peakStatus(Instant instant, boolean travellingIntoZoneOne, Set<LocalDate> publicHolidays) {
        Objects.requireNonNull(instant, "instant");
        publicHolidays = publicHolidays == null ? Set.of() : publicHolidays;

        LocalDateTime local = LocalDateTime.ofInstant(instant, LONDON);
        LocalDate date = local.toLocalDate();
        DayOfWeek day = date.getDayOfWeek();
        if (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY || publicHolidays.contains(date)) {
            return PeakStatus.OFF_PEAK;
        }

        LocalTime time = local.toLocalTime();
        boolean morningPeak = !time.isBefore(MORNING_PEAK_START) && !time.isAfter(MORNING_PEAK_END);
        boolean eveningPeak = !time.isBefore(EVENING_PEAK_START) && !time.isAfter(EVENING_PEAK_END);
        if (morningPeak || (eveningPeak && !travellingIntoZoneOne)) {
            return PeakStatus.PEAK;
        }
        return PeakStatus.OFF_PEAK;
    }
}
