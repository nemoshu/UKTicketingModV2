package uk.co.nemoshu.uk_ticketing_mod.web.display;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Instant;

public interface LocationDisplayNameResolver {
    String stationName(StationId stationId, Instant at, DisplaySurface surface);

    default String tramStopName(StationId stationId, Instant at, DisplaySurface surface) {
        return stationName(stationId, at, surface);
    }

    static LocationDisplayNameResolver raw() {
        return (stationId, at, surface) -> stationId.value();
    }
}
