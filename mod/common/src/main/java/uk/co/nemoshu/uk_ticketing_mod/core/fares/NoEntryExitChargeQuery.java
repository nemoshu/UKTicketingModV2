package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;

public record NoEntryExitChargeQuery(
        StationId stationId,
        LocalDate date,
        DiscountEntitlement discountEntitlement,
        TravelcardContext travelcardContext
) {
    public NoEntryExitChargeQuery {
        if (stationId == null || date == null || discountEntitlement == null) {
            throw new IllegalArgumentException("no-entry exit charge query fields must not be null");
        }
        travelcardContext = travelcardContext == null ? TravelcardContext.NONE : travelcardContext;
    }
}
