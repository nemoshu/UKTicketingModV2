package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.QueryResult;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public record PublicSingleFareResult(
        QueryResult<SingleFareValue> resolvedResult,
        Map<String, List<PublicSingleFareTransition>> transitionsByCandidateId,
        Map<StationId, String> stationDisplayNames
) {
    public PublicSingleFareResult {
        resolvedResult = resolvedResult == null ? new QueryResult<>(List.of()) : resolvedResult;
        Map<String, List<PublicSingleFareTransition>> copy = new HashMap<>();
        if (transitionsByCandidateId != null) {
            for (Map.Entry<String, List<PublicSingleFareTransition>> entry : transitionsByCandidateId.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isBlank()) {
                    copy.put(entry.getKey(), List.copyOf(entry.getValue() == null ? List.of() : entry.getValue()));
                }
            }
        }
        transitionsByCandidateId = Map.copyOf(copy);
        stationDisplayNames = stationDisplayNames == null ? Map.of() : Map.copyOf(stationDisplayNames);
    }

    public PublicSingleFareResult(
            QueryResult<SingleFareValue> resolvedResult,
            Map<String, List<PublicSingleFareTransition>> transitionsByCandidateId
    ) {
        this(resolvedResult, transitionsByCandidateId, Map.of());
    }

    public List<PublicSingleFareTransition> transitionsFor(String candidateId) {
        if (candidateId == null || candidateId.isBlank()) {
            return List.of();
        }
        return transitionsByCandidateId.getOrDefault(candidateId, List.of());
    }
}
