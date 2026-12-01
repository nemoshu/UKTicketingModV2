package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.time.LocalDate;

public record AdminFareDataSnapshotSummary(
        String snapshotId,
        LocalDate validFrom,
        String file,
        boolean active,
        boolean withdrawable
) {
    public AdminFareDataSnapshotSummary(String snapshotId, LocalDate validFrom, String file, boolean active) {
        this(snapshotId, validFrom, file, active, false);
    }

    public AdminFareDataSnapshotSummary {
        if (snapshotId == null || snapshotId.isBlank() || validFrom == null || file == null || file.isBlank()) {
            throw new IllegalArgumentException("fare data snapshot summary fields must not be null or blank");
        }
    }
}
