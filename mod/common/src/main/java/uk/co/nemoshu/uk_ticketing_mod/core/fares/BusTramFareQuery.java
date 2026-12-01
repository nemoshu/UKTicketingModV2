package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;

import java.time.LocalDate;

public record BusTramFareQuery(
        LocalDate date,
        DiscountEntitlement discountEntitlement,
        TransportMode mode,
        TravelcardContext travelcardContext
) {
    public BusTramFareQuery {
        if (date == null || discountEntitlement == null || mode == null) {
            throw new IllegalArgumentException("bus/tram fare query fields must not be null");
        }
        if (mode != TransportMode.BUS && mode != TransportMode.TRAM) {
            throw new IllegalArgumentException("bus/tram fare query mode must be BUS or TRAM");
        }
        travelcardContext = travelcardContext == null ? TravelcardContext.NONE : travelcardContext;
    }
}
