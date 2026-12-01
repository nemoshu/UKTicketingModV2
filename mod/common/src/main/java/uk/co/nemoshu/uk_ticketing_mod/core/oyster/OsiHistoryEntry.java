package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Instant;
import java.util.List;

public record OsiHistoryEntry(
        StationId fromStation,
        StationId toStation,
        Instant priorTouchOutTime,
        Instant reentryTime,
        List<StationId> demonstratedStations
) {
    public OsiHistoryEntry {
        if (fromStation == null || toStation == null || priorTouchOutTime == null || reentryTime == null) {
            throw new IllegalArgumentException("OSI history fields must not be null");
        }
        demonstratedStations = demonstratedStations == null ? List.of() : List.copyOf(demonstratedStations);
    }
}
