package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftTransferEdge(
        String edgeId, String interchangeName, String fromNodeId, String toNodeId,
        boolean directional, boolean requiresTap, int weight, boolean inService
) { }
