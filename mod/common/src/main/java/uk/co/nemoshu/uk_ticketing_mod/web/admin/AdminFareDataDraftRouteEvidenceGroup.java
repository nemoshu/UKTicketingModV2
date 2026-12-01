package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminFareDataDraftRouteEvidenceGroup(
        int groupIndex,
        String groupId,
        List<AdminFareDataDraftRouteEvidenceRequirement> requirements
) {
    public AdminFareDataDraftRouteEvidenceGroup {
        if (groupIndex < 0) {
            throw new IllegalArgumentException("route evidence group index must not be negative");
        }
        groupId = groupId == null ? "" : groupId.trim();
        requirements = requirements == null ? List.of() : List.copyOf(requirements);
        if (requirements.isEmpty()) {
            throw new IllegalArgumentException("route evidence group requirements must not be empty");
        }
    }

    public String displayId() {
        return groupId.isBlank() ? "Group " + (groupIndex + 1) : groupId;
    }
}
