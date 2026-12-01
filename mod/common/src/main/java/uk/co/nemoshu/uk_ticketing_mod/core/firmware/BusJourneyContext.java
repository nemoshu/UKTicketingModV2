package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;

public record BusJourneyContext(
        String busId,
        RouteId routeId,
        String driverSessionId,
        String farewiseJourneyId
) {
    public BusJourneyContext {
        if (busId == null || busId.isBlank() || routeId == null || driverSessionId == null || driverSessionId.isBlank()
                || farewiseJourneyId == null || farewiseJourneyId.isBlank()) {
            throw new IllegalArgumentException("bus journey context required fields must not be blank");
        }
    }
}
