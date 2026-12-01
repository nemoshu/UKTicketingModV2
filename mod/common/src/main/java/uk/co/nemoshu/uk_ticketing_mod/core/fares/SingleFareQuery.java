package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;

public record SingleFareQuery(
        StationId origin,
        StationId destination,
        LocalDate date,
        DiscountEntitlement discountEntitlement,
        TravelcardContext travelcardContext
) {
    public SingleFareQuery {
        if (origin == null || destination == null || date == null || discountEntitlement == null) {
            throw new IllegalArgumentException("single fare query fields must not be null");
        }
        travelcardContext = travelcardContext == null ? TravelcardContext.NONE : travelcardContext;
    }
}
