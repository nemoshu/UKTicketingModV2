package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Station;

import java.util.stream.Collectors;

public record AdminFareDataDraftStation(
        String stationId,
        String displayName,
        ZoneSet zones,
        String pomShortName
) {
    public AdminFareDataDraftStation(String stationId, String displayName, ZoneSet zones) {
        this(stationId, displayName, zones, "");
    }

    public AdminFareDataDraftStation {
        if (stationId == null || stationId.isBlank() || displayName == null || displayName.isBlank() || zones == null || zones.isEmpty()) {
            throw new IllegalArgumentException("draft station fields must not be null or blank");
        }
        stationId = stationId.trim();
        displayName = displayName.trim();
        pomShortName = Station.checkedPomShortName(pomShortName);
    }

    public String zonesText() {
        return zones.numbers().stream()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
    }
}
