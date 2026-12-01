package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;

public record EntryChargeQuery(
        StationId stationId,
        LocalDate date,
        DiscountEntitlement discountEntitlement,
        TravelcardContext travelcardContext
) {
    public EntryChargeQuery {
        if (stationId == null || date == null || discountEntitlement == null) {
            throw new IllegalArgumentException("entry charge query fields must not be null");
        }
        travelcardContext = travelcardContext == null ? TravelcardContext.NONE : travelcardContext;
    }
}
