package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminFareDataDraftRouteEvidenceRequirement(
        int requirementIndex,
        String stationId,
        List<String> methods,
        boolean required,
        boolean pinkCountsForHigherFare
) {
    public AdminFareDataDraftRouteEvidenceRequirement {
        if (requirementIndex < 0) {
            throw new IllegalArgumentException("route evidence requirement index must not be negative");
        }
        if (stationId == null || stationId.isBlank()) {
            throw new IllegalArgumentException("route evidence requirement station must not be blank");
        }
        stationId = stationId.trim();
        methods = methods == null ? List.of() : List.copyOf(methods);
        if (methods.isEmpty()) {
            throw new IllegalArgumentException("route evidence requirement methods must not be empty");
        }
    }

    public String methodsText() {
        return String.join(", ", methods);
    }
}
