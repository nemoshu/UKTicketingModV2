package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;

public record MinimumSingleFareQuery(
        StationId stationId,
        LocalDate date,
        DiscountEntitlement discountEntitlement,
        TravelcardContext travelcardContext
) {
    public MinimumSingleFareQuery {
        if (stationId == null || date == null || discountEntitlement == null) {
            throw new IllegalArgumentException("minimum single fare query fields must not be null");
        }
        travelcardContext = travelcardContext == null ? TravelcardContext.NONE : travelcardContext;
    }
}
