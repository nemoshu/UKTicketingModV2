package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftNetworkNode(
        String nodeId,
        String stationId,
        String kind,
        boolean inService
) {
    public AdminFareDataDraftNetworkNode {
        if (nodeId == null || nodeId.isBlank() || stationId == null || stationId.isBlank()
                || kind == null || kind.isBlank()) {
            throw new IllegalArgumentException("draft network-node fields must not be blank");
        }
        nodeId = nodeId.trim();
        stationId = stationId.trim();
        kind = kind.trim();
    }
}
