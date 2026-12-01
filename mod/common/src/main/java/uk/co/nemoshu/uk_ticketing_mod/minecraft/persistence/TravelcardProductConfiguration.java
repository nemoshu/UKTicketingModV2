package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.time.LocalDate;

public record TravelcardProductConfiguration(
        String id,
        String displayName,
        ZoneSet zoneCoverage,
        Money fare,
        int validityDays,
        boolean available
) {
    public TravelcardProductConfiguration {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Travelcard product id must not be blank");
        }
        if (displayName == null || displayName.isBlank()) {
            displayName = id;
        }
        if (zoneCoverage == null || zoneCoverage.zones().size() < 2 || !zoneCoverage.isContiguous()) {
            throw new IllegalArgumentException("Travelcard product zones must contain at least two adjacent zones");
        }
        if (fare == null) {
            fare = Money.ZERO;
        }
        if (fare.isNegative()) {
            throw new IllegalArgumentException("Travelcard product fare must not be negative");
        }
        if (validityDays <= 0) {
            throw new IllegalArgumentException("Travelcard product validity days must be positive");
        }
    }

    public TravelcardEntitlement entitlementStarting(LocalDate validFrom) {
        return new TravelcardEntitlement(zoneCoverage, validFrom, validFrom.plusDays(validityDays - 1L));
    }
}
