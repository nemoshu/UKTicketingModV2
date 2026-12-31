package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminFareDataDraftOsiLink(
        String osiId,
        String fromStationId,
        String toStationId,
        boolean directional,
        long windowSeconds,
        int weight,
        boolean routeDemonstrationEligible,
        List<String> demonstratesStationIds,
        boolean inService,
        List<String> fromDeviceIds,
        List<String> toDeviceIds
) {
    public AdminFareDataDraftOsiLink {
        if (osiId == null || osiId.isBlank()
                || fromStationId == null || fromStationId.isBlank()
                || toStationId == null || toStationId.isBlank()
                || windowSeconds < 0 || weight < 0) {
            throw new IllegalArgumentException("draft OSI fields must be valid");
        }
        osiId = osiId.trim();
        fromStationId = fromStationId.trim();
        toStationId = toStationId.trim();
        fromDeviceIds = List.copyOf(fromDeviceIds);
        toDeviceIds = List.copyOf(toDeviceIds);
        demonstratesStationIds = demonstratesStationIds == null ? List.of() : List.copyOf(demonstratesStationIds);
    }

    public String windowSecondsText() {
        return Long.toString(windowSeconds);
    }

    public String weightText() {
        return Integer.toString(weight);
    }

    public String demonstratesStationsText() {
        return AdminIdentifierList.format(demonstratesStationIds);
    }
}
