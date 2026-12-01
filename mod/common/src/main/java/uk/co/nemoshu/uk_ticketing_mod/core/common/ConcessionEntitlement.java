package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.time.LocalDate;
import java.util.Optional;

public record ConcessionEntitlement(
        DiscountEntitlement discountEntitlement,
        Optional<LocalDate> validUntil
) {
    public static final ConcessionEntitlement ADULT = new ConcessionEntitlement(
            DiscountEntitlement.ADULT,
            Optional.empty()
    );

    public ConcessionEntitlement {
        if (discountEntitlement == null) {
            throw new IllegalArgumentException("discount entitlement must not be null");
        }
        validUntil = validUntil == null ? Optional.empty() : validUntil;
    }
}
