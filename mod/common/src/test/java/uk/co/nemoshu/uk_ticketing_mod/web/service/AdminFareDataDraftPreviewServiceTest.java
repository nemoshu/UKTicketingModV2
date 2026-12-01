package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

final class AdminFareDataDraftPreviewServiceTest {
    @TempDir
    private Path directory;

    @Test
    void queriesTheDefensiveDraftSnapshotWithoutMutation() {
        Path fareData = directory.resolve("fare-data");
        new JsonFareDataSnapshotStore(fareData).publish(FareDataFixtures.BASE_SNAPSHOT);
        AdminFareDataDraftService drafts = new AdminFareDataDraftService(fareData, new RailwayClock());
        var draft = drafts.createDraftFromSnapshot(
                "2026-01-01", "Preview", Instant.parse("2026-07-23T10:00:00Z")
        );
        String before = draft.snapshotCopy().toString();
        AdminFareDataDraftPreviewService service = new AdminFareDataDraftPreviewService(drafts);

        var preview = service.preview(
                draft.draftId(), "A", "B", "adult", LocalDate.parse("2026-07-23"), true
        );

        assertNotNull(preview.result());
        assertFalse(preview.result().resolvedResult().candidates().isEmpty());
        assertEquals(before, drafts.draft(draft.draftId()).orElseThrow().snapshotCopy().toString());
        assertEquals(1, new JsonFareDataRepository(fareData).snapshots().size());
    }
}
