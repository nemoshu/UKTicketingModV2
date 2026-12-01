package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;

public record OsiLinkQuery(StationId fromStation, StationId toStation, LocalDate date) {
    public OsiLinkQuery {
        if (fromStation == null || toStation == null || date == null) {
            throw new IllegalArgumentException("OSI link query fields must not be null");
        }
    }
}
