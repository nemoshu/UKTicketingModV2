package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;

import java.time.LocalDate;
import java.util.Optional;

public record CapLevelQuery(
        CapIdentity capIdentity,
        Optional<ZoneConfiguration> zoneConfiguration,
        LocalDate date,
        DiscountEntitlement discountEntitlement
) {
    public CapLevelQuery {
        if (capIdentity == null || date == null || discountEntitlement == null) {
            throw new IllegalArgumentException("cap level query fields must not be null");
        }
        zoneConfiguration = zoneConfiguration == null ? Optional.empty() : zoneConfiguration;
    }
}
