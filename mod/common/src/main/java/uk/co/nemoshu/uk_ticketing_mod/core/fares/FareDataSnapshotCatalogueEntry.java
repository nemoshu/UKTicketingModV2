package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.time.LocalDate;

public record FareDataSnapshotCatalogueEntry(
        String snapshotId,
        LocalDate validFrom,
        String file
) {
    public FareDataSnapshotCatalogueEntry {
        if (snapshotId == null || snapshotId.isBlank() || validFrom == null || file == null || file.isBlank()) {
            throw new SnapshotValidationException("fare data snapshot catalogue entry is invalid");
        }
        snapshotId = snapshotId.trim();
        file = file.trim();
    }
}
