package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.TimeCategory;

public record AdminFareDataDraftMjtOverride(
        String rowKey,
        String originStationId,
        String destinationStationId,
        TimeCategory timeCategory,
        long durationSeconds,
        String reason
) {
    public AdminFareDataDraftMjtOverride {
        if (rowKey == null || rowKey.isBlank() || originStationId == null || originStationId.isBlank()
                || destinationStationId == null || destinationStationId.isBlank() || timeCategory == null
                || durationSeconds < 0) {
            throw new IllegalArgumentException("draft MJT override fields must be valid");
        }
        reason = reason == null ? "" : reason;
    }

    public String durationSecondsText() {
        return String.valueOf(durationSeconds);
    }
}
