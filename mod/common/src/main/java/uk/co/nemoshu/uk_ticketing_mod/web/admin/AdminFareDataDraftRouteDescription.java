package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.Optional;

public record AdminFareDataDraftRouteDescription(
        String routeId,
        String operatorCode,
        String description,
        boolean defaultRoute,
        Optional<Integer> displayPriority
) {
    public AdminFareDataDraftRouteDescription {
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException("draft route description id must not be null or blank");
        }
        routeId = routeId.trim();
        operatorCode = operatorCode == null ? "" : operatorCode.trim();
        description = description == null || description.isBlank() ? routeId : description.trim();
        displayPriority = displayPriority == null ? Optional.empty() : displayPriority;
        displayPriority.ifPresent(priority -> {
            if (priority < 0) {
                throw new IllegalArgumentException("draft route description display priority must not be negative");
            }
        });
    }

    public String displayPriorityText() {
        return displayPriority.map(String::valueOf).orElse("");
    }
}
