package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftMjtExtraChunks(
        String rowKey,
        String originStationId,
        String destinationStationId,
        int chunks,
        String reason
) {
    public AdminFareDataDraftMjtExtraChunks {
        if (rowKey == null || rowKey.isBlank() || originStationId == null || originStationId.isBlank()
                || destinationStationId == null || destinationStationId.isBlank() || chunks < 0) {
            throw new IllegalArgumentException("draft MJT extra-chunk fields must be valid");
        }
        reason = reason == null ? "" : reason;
    }

    public String chunksText() {
        return String.valueOf(chunks);
    }
}
