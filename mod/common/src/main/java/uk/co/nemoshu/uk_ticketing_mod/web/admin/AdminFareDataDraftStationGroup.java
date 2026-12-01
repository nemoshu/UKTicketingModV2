package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminFareDataDraftStationGroup(
        String groupId,
        String purpose,
        List<String> stationIds
) {
    public AdminFareDataDraftStationGroup {
        if (groupId == null || groupId.isBlank() || purpose == null || purpose.isBlank() || stationIds == null) {
            throw new IllegalArgumentException("draft station group fields must not be null or blank");
        }
        groupId = groupId.trim();
        purpose = purpose.trim();
        stationIds = stationIds.stream()
                .map(String::trim)
                .filter(value -> !value.isBlank())
                .distinct()
                .sorted()
                .toList();
    }

    public String stationIdsText() {
        return String.join(", ", stationIds);
    }
}
