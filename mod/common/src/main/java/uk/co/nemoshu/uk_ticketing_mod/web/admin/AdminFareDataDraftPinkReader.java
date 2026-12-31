package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminFareDataDraftPinkReader(
        String readerId, String stationId, String demonstratesStationId,
        List<String> transferEdgeIds, boolean inService
) {
    public AdminFareDataDraftPinkReader {
        transferEdgeIds = transferEdgeIds == null ? List.of() : List.copyOf(transferEdgeIds);
    }

    public String transferEdgesText() { return AdminIdentifierList.format(transferEdgeIds); }
}
