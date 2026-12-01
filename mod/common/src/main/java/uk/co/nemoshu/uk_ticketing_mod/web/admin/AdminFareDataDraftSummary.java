package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record AdminFareDataDraftSummary(
        String draftId,
        String displayName,
        Optional<String> baseSnapshotId,
        String targetSnapshotId,
        String validFrom,
        Instant updatedAt,
        List<AdminValidationMessage> validationMessages
) {
    public AdminFareDataDraftSummary {
        if (draftId == null || draftId.isBlank() || displayName == null || displayName.isBlank()
                || targetSnapshotId == null || targetSnapshotId.isBlank() || validFrom == null || updatedAt == null) {
            throw new IllegalArgumentException("fare data draft summary fields must not be null or blank");
        }
        baseSnapshotId = baseSnapshotId == null ? Optional.empty() : baseSnapshotId;
        validationMessages = List.copyOf(validationMessages == null ? List.of() : validationMessages);
    }

    public boolean valid() {
        return validationMessages.isEmpty();
    }
}
