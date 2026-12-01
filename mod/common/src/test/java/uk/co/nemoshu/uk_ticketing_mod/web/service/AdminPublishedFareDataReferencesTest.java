package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminPublishedFareDataReferencesTest {
    @TempDir Path directory;

    @Test
    void exposesTheActiveAndFuturePublishedReferenceUnionAndRejectsUnknownValues() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        store.publishStrictAdminSubmission(snapshot("old", "2025-01-01", "OLD_ONLY", "old-discount"));
        store.publishStrictAdminSubmission(snapshot("active", "2026-01-01", "ACTIVE_ONLY", "active-discount"));
        store.publishStrictAdminSubmission(snapshot("future", "2026-09-01", "FUTURE_ONLY", "future-discount"));
        AdminPublishedFareDataReferences service = new AdminPublishedFareDataReferences(directory, new RailwayClock());

        AdminPublishedFareDataReferences.References references = service.references(Instant.parse("2026-07-02T10:00:00Z"));

        assertFalse(references.stations().stream().anyMatch(option -> option.value().equals("OLD_ONLY")));
        assertTrue(references.stations().stream().anyMatch(option -> option.value().equals("ACTIVE_ONLY")));
        assertTrue(references.stations().stream().anyMatch(option -> option.value().equals("FUTURE_ONLY")));
        references.requireDiscount("future-discount");
        assertThrows(IllegalArgumentException.class, () -> references.requireStation("OLD_ONLY"));
    }

    private static String snapshot(String id, String validFrom, String stationId, String discount) {
        JsonObject object = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        object.remove("travelcardProducts"); object.addProperty("snapshotId", id); object.addProperty("validFrom", validFrom);
        JsonObject station = new JsonObject(); station.addProperty("id", stationId); station.addProperty("name", stationId);
        JsonArray zones = new JsonArray(); zones.add(1); station.add("zones", zones); object.getAsJsonArray("stations").add(station);
        JsonObject fare = object.getAsJsonArray("fareTable").get(0).getAsJsonObject().deepCopy();
        fare.addProperty("discount", discount); object.getAsJsonArray("fareTable").add(fare);
        return object.toString();
    }
}
