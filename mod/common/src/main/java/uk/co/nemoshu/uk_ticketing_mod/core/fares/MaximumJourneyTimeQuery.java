package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;

public record MaximumJourneyTimeQuery(StationId origin, StationId destination, LocalDate date) {
    public MaximumJourneyTimeQuery {
        if (origin == null || destination == null || date == null) {
            throw new IllegalArgumentException("maximum journey time query fields must not be null");
        }
    }
}
