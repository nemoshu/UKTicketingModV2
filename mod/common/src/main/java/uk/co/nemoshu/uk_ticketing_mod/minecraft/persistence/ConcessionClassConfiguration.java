package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;

import java.time.LocalDate;
import java.util.Optional;

public record ConcessionClassConfiguration(
        String id,
        String displayName,
        DiscountEntitlement discountEntitlement,
        Optional<Integer> validityDays,
        boolean available
) {
    public static final ConcessionClassConfiguration ADULT = new ConcessionClassConfiguration(
            DiscountEntitlement.ADULT.value(),
            "Adult",
            DiscountEntitlement.ADULT,
            Optional.empty(),
            true
    );

    public ConcessionClassConfiguration {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("concession class id must not be blank");
        }
        if (displayName == null || displayName.isBlank()) {
            displayName = id;
        }
        if (discountEntitlement == null) {
            throw new IllegalArgumentException("discount entitlement must not be null");
        }
        validityDays = validityDays == null ? Optional.empty() : validityDays;
        validityDays.ifPresent(days -> {
            if (days <= 0) {
                throw new IllegalArgumentException("concession class validity days must be positive when present");
            }
        });
    }

    public ConcessionEntitlement entitlementStarting(LocalDate validFrom) {
        Optional<LocalDate> validUntil = validityDays.map(days -> validFrom.plusDays(days - 1L));
        return new ConcessionEntitlement(discountEntitlement, validUntil);
    }
}
