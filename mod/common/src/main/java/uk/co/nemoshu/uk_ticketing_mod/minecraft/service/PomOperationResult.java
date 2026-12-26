package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import java.util.List;
import java.util.Optional;

public record PomOperationResult(
        boolean success,
        String displayText,
        Optional<PomSnapshot> snapshot
) {
    public PomOperationResult {
        if (displayText == null) {
            throw new IllegalArgumentException("display text must not be null");
        }
        snapshot = snapshot == null ? Optional.empty() : snapshot;
    }

    public static String concessionUpdated(String name) {
        String message = "Updated concession to " + name + ".";
        return message.length() <= PomSnapshot.CATALOGUE_TEXT_LIMIT ? message : "Concession updated.";
    }

    public static PomOperationResult success(String displayText) {
        return new PomOperationResult(true, displayText, Optional.empty());
    }

    public static PomOperationResult success(String displayText, PomSnapshot snapshot) {
        return new PomOperationResult(true, displayText, Optional.of(snapshot));
    }

    static PomOperationResult openJourneyHistory(PomSnapshot snapshot, List<PomHistoryRow> rows) {
        return success("", snapshot.withJourneyHistory(rows));
    }

    public static PomOperationResult failure(String displayText) {
        return new PomOperationResult(false, displayText, Optional.empty());
    }

    public static PomOperationResult failure(String displayText, PomSnapshot snapshot) {
        return new PomOperationResult(false, displayText, Optional.of(snapshot));
    }
}
