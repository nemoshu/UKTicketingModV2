package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

public record TravelcardEntitlement(
        ZoneSet zoneCoverage,
        LocalDate validFrom,
        LocalDate validUntil
) {
    private static final LocalTime START_TIME = LocalTime.of(0, 1);
    private static final LocalTime NEXT_DAY_CUTOFF = LocalTime.of(4, 30);

    public TravelcardEntitlement {
        if (zoneCoverage == null || zoneCoverage.zones().size() < 2 || !zoneCoverage.isContiguous()) {
            throw new IllegalArgumentException("travelcard zone coverage must contain at least two adjacent zones");
        }
        if (validFrom == null || validUntil == null) {
            throw new IllegalArgumentException("travelcard validity dates must not be null");
        }
        if (validUntil.isBefore(validFrom)) {
            throw new IllegalArgumentException("travelcard validUntil must not be before validFrom");
        }
    }

    public boolean isValidAt(Instant instant) {
        ZonedDateTime london = instant.atZone(RailwayClock.LONDON);
        LocalDate date = london.toLocalDate();
        LocalTime time = london.toLocalTime();
        if (date.isBefore(validFrom) || (date.equals(validFrom) && time.isBefore(START_TIME))) {
            return false;
        }
        return !date.isAfter(validUntil)
                || (date.minusDays(1).equals(validUntil) && time.isBefore(NEXT_DAY_CUTOFF));
    }
}
