package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.time.LocalDate;
import java.util.List;

public record FareDataRouteCatalogueSummary(
        String snapshotId,
        LocalDate validFrom,
        int routeDescriptionCount,
        int fareRouteCandidateCount,
        int routePricingRowCount,
        int orderedPairCount,
        int defaultCandidateCount,
        int alternativeCandidateCount,
        int generatedCandidateCount,
        List<String> warnings
) {
    public FareDataRouteCatalogueSummary {
        if (snapshotId == null || snapshotId.isBlank() || validFrom == null) {
            throw new IllegalArgumentException("route catalogue summary snapshot fields must be present");
        }
        if (routeDescriptionCount < 0
                || fareRouteCandidateCount < 0
                || routePricingRowCount < 0
                || orderedPairCount < 0
                || defaultCandidateCount < 0
                || alternativeCandidateCount < 0
                || generatedCandidateCount < 0) {
            throw new IllegalArgumentException("route catalogue summary counts must not be negative");
        }
        warnings = warnings == null ? List.of() : List.copyOf(warnings);
    }
}
