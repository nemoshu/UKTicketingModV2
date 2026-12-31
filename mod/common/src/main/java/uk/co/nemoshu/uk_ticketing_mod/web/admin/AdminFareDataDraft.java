package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import com.google.gson.JsonObject;

import java.time.Instant;
import java.util.Optional;

public record AdminFareDataDraft(
        String draftId,
        String displayName,
        Optional<String> baseSnapshotId,
        JsonObject snapshot,
        Instant createdAt,
        Instant updatedAt
) {
    public AdminFareDataDraft {
        if (draftId == null || draftId.isBlank() || displayName == null || displayName.isBlank()
                || snapshot == null || createdAt == null || updatedAt == null) {
            throw new IllegalArgumentException("fare data draft fields must not be null or blank");
        }
        displayName = displayName.trim();
        baseSnapshotId = baseSnapshotId == null ? Optional.empty() : baseSnapshotId.filter(value -> !value.isBlank());
        snapshot = snapshot.deepCopy().getAsJsonObject();
    }

    public JsonObject snapshotCopy() {
        return snapshot.deepCopy().getAsJsonObject();
    }
}
