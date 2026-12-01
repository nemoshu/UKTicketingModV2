package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.time.LocalDate;

public record TravelcardEntitlement(
        ZoneSet zoneCoverage,
        LocalDate validFrom,
        LocalDate validUntil
) {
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
}
