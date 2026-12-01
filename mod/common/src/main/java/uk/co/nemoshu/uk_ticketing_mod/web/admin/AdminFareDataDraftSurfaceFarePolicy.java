package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.List;

public record AdminFareDataDraftSurfaceFarePolicy(
        List<AdminFareDataDraftBusTramFare> fares,
        long hopperWindowSeconds,
        ZoneSet tramEligibleTravelcardZones
) {
    public AdminFareDataDraftSurfaceFarePolicy {
        fares = List.copyOf(fares == null ? List.of() : fares);
        if (hopperWindowSeconds < 0 || tramEligibleTravelcardZones == null) {
            throw new IllegalArgumentException("draft surface-fare policy fields must be valid");
        }
    }

    public String hopperWindowSecondsText() {
        return String.valueOf(hopperWindowSeconds);
    }

    public String tramEligibleTravelcardZonesText() {
        return String.join(", ", tramEligibleTravelcardZones.numbers().stream()
                .map(String::valueOf)
                .toList());
    }
}
