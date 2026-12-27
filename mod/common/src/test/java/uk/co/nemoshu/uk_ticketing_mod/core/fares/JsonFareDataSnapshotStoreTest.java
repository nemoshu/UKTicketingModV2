package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class JsonFareDataSnapshotStoreTest {
    @TempDir
    private Path directory;

    @Test
    void publishesValidSnapshotAndMaintainsIndex() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);

        FareDataSnapshotCatalogueEntry entry = store.publish(FareDataFixtures.BASE_SNAPSHOT);

        assertEquals("2026-01-01", entry.snapshotId());
        assertEquals(LocalDate.parse("2026-01-01"), entry.validFrom());
        assertEquals("snapshots/2026-01-01.json", entry.file());
        assertTrue(Files.exists(directory.resolve("snapshots/2026-01-01.json")));
        assertEquals(List.of(entry), store.catalogue());
        assertEquals(
                "2026-01-01",
                new JsonFareDataRepository(directory)
                        .snapshotFor(LocalDate.parse("2026-02-01"))
                        .orElseThrow()
                        .snapshotId()
        );
    }

    @Test
    void strictPublicationRejectsAlternativeWithoutEnRouteMjtCoverage() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        String snapshot = strictAdminSnapshot(FareDataFixtures.withScheduleCase19AlternativeWithoutPartialMjts());

        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> store.publishStrictAdminSubmission(snapshot)
        );

        assertTrue(exception.getMessage().contains("A-B-via-C"));
        assertTrue(exception.getMessage().contains("A to C"));
        assertTrue(exception.getMessage().contains("WEEKDAY_DAYTIME"));
        assertTrue(store.catalogue().isEmpty());
    }

    @Test
    void strictPublicationAcceptsAlternativeWithCompleteEnRouteMjtCoverage() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        String snapshot = strictAdminSnapshot(FareDataFixtures.withScheduleCase19AlternativeAndPartialMjts());

        FareDataSnapshotCatalogueEntry entry = store.publishStrictAdminSubmission(snapshot);

        assertEquals("2026-01-01", entry.snapshotId());
    }

    @Test
    void invalidReplacementDoesNotOverwritePublishedSnapshot() throws IOException {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        store.publish(FareDataFixtures.BASE_SNAPSHOT);
        Path snapshotFile = directory.resolve("snapshots/2026-01-01.json");
        String before = Files.readString(snapshotFile);

        String invalid = FareDataFixtures.BASE_SNAPSHOT.replace("\"amountPence\": 390", "\"amountPence\": -390");

        assertThrows(SnapshotValidationException.class, () -> store.publish(invalid));
        assertEquals(before, Files.readString(snapshotFile));
        assertEquals(
                "2026-01-01",
                new JsonFareDataRepository(directory)
                        .snapshotFor(LocalDate.parse("2026-02-01"))
                        .orElseThrow()
                        .snapshotId()
        );
    }

    private static String strictAdminSnapshot(String snapshot) {
        JsonObject object = JsonParser.parseString(snapshot).getAsJsonObject();
        object.remove("travelcardProducts");
        return object.toString();
    }

    @Test
    void validSameIdPublicationIsRejectedWithoutReplacingPublishedSnapshot() throws IOException {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        store.publish(FareDataFixtures.BASE_SNAPSHOT);
        Path snapshotFile = directory.resolve("snapshots/2026-01-01.json");
        String before = Files.readString(snapshotFile);
        String replacement = FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"amountPence\": 390",
                "\"amountPence\": 391"
        );

        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> store.publish(replacement)
        );

        assertTrue(exception.getMessage().contains("already published"));
        assertEquals(before, Files.readString(snapshotFile));
        assertEquals(List.of("2026-01-01"), store.catalogue().stream()
                .map(FareDataSnapshotCatalogueEntry::snapshotId)
                .toList());
    }

    @Test
    void unsafeSnapshotIdIsRejectedBeforeWriting() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        String unsafe = FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"snapshotId\": \"2026-01-01\"",
                "\"snapshotId\": \"../2026-01-01\""
        );

        assertThrows(SnapshotValidationException.class, () -> store.publish(unsafe));

        assertFalse(Files.exists(directory.resolve("snapshots")));
        assertFalse(Files.exists(directory.resolve("index.json")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{}",
            "null",
            "[",
            "{\"schemaVersion\":null,\"snapshots\":[]}",
            "{\"schemaVersion\":{},\"snapshots\":[]}",
            "{\"schemaVersion\":1,\"snapshots\":{}}",
            "{\"schemaVersion\":1,\"snapshots\":[null]}",
            "{\"schemaVersion\":1,\"snapshots\":[{\"file\":{}}]}"
    })
    void malformedIndexIsAValidationFailureEvenAfterASuccessfulLookup(String data) throws IOException {
        new JsonFareDataSnapshotStore(directory).publish(FareDataFixtures.BASE_SNAPSHOT);
        ReloadingFareDataRepository repository = new ReloadingFareDataRepository(directory);
        LocalDate date = LocalDate.parse("2026-02-01");
        assertTrue(repository.snapshotFor(date).isPresent());
        Path index = directory.resolve("index.json");
        String original = Files.readString(index);
        Files.writeString(index, data);

        assertThrows(SnapshotValidationException.class, () -> repository.snapshotFor(date));
        assertEquals(data, Files.readString(index));
        Files.writeString(index, original);
        assertTrue(repository.snapshotFor(date).isPresent());
    }

    @Test
    void reloadingRepositorySeesSnapshotsPublishedAfterConstruction() {
        ReloadingFareDataRepository repository = new ReloadingFareDataRepository(directory);
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);

        assertTrue(repository.snapshotFor(LocalDate.parse("2026-02-01")).isEmpty());

        store.publish(FareDataFixtures.BASE_SNAPSHOT);

        assertEquals(
                "2026-01-01",
                repository.snapshotFor(LocalDate.parse("2026-02-01")).orElseThrow().snapshotId()
        );
    }

    @Test
    void exportsValidatedRouteCatalogueForReview() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        store.publish(snapshotWithRouteCatalogue());

        JsonObject export = JsonParser.parseString(store.exportRouteCatalogue("2026-01-01")).getAsJsonObject();

        assertEquals("2026-01-01", export.get("snapshotId").getAsString());
        assertEquals(1, export.getAsJsonArray("routeDescriptions").size());
        assertEquals(1, export.getAsJsonArray("fareRouteCandidates").size());
        assertEquals(1, export.getAsJsonArray("routePricing").size());
        JsonObject summary = export.getAsJsonObject("summary");
        assertEquals(1, summary.get("routeDescriptionCount").getAsInt());
        assertEquals(1, summary.get("fareRouteCandidateCount").getAsInt());
        assertEquals(1, summary.get("routePricingRowCount").getAsInt());
        assertEquals(1, summary.get("orderedPairCount").getAsInt());
        assertEquals(1, summary.get("defaultCandidateCount").getAsInt());
    }

    @Test
    void routeCataloguePreviewWarnsWhenSnapshotUsesGeneratedFallbackOnly() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);

        FareDataRouteCatalogueSummary summary = store.previewRouteCatalogue(FareDataFixtures.BASE_SNAPSHOT);

        assertEquals("2026-01-01", summary.snapshotId());
        assertEquals(0, summary.fareRouteCandidateCount());
        assertTrue(summary.warnings().stream().anyMatch(warning -> warning.contains("generated fallback")));
    }

    @Test
    void exportsSnapshotForAdminWithoutRetiredTravelcardProductSection() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        store.publish(FareDataFixtures.BASE_SNAPSHOT);

        JsonObject export = store.exportSnapshotForAdmin("2026-01-01");

        assertEquals("2026-01-01", export.get("snapshotId").getAsString());
        assertFalse(export.has("travelcardProducts"));
    }

    @Test
    void withdrawsOnlyFutureFareDataSnapshots() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);
        store.publish(FareDataFixtures.BASE_SNAPSHOT);
        store.publish(FareDataFixtures.BASE_SNAPSHOT
                .replace("\"snapshotId\": \"2026-01-01\"", "\"snapshotId\": \"2026-09-01\"")
                .replace("\"validFrom\": \"2026-01-01\"", "\"validFrom\": \"2026-09-01\""));

        FareDataSnapshotCatalogueEntry withdrawn =
                store.withdrawFutureSnapshot("2026-09-01", LocalDate.parse("2026-07-02"));

        assertEquals("2026-09-01", withdrawn.snapshotId());
        assertEquals(List.of("2026-01-01"), store.catalogue().stream().map(FareDataSnapshotCatalogueEntry::snapshotId).toList());
        assertFalse(Files.exists(directory.resolve("snapshots/2026-09-01.json")));
        assertThrows(IllegalArgumentException.class,
                () -> store.withdrawFutureSnapshot("2026-01-01", LocalDate.parse("2026-07-02")));
        assertTrue(Files.exists(directory.resolve("snapshots/2026-01-01.json")));
    }

    @Test
    void routeCataloguePreviewWarnsWhenBeyondZoneNineCandidateLacksMjtCoverage() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);

        FareDataRouteCatalogueSummary summary = store.previewRouteCatalogue(snapshotWithBeyondZoneNineRouteCatalogue(
                "\"mjtOverrideSecondsByTimeCategory\": {\"WEEKDAY_DAYTIME\": 5100},",
                ""
        ));

        assertTrue(summary.warnings().stream().anyMatch(warning ->
                warning.contains("1 beyond-zone-9 route candidate lacks full maximum journey time coverage")
                        && warning.contains("uncovered time categories")));
    }

    @Test
    void routeCataloguePreviewDoesNotWarnWhenBeyondZoneNineCandidateHasFullMjtCoverage() {
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(directory);

        FareDataRouteCatalogueSummary summary = store.previewRouteCatalogue(snapshotWithBeyondZoneNineRouteCatalogue(
                "",
                """
                  "maximumJourneyTimeOverrides": [
                    {"origin": "A", "destination": "Z10", "timeCategory": "WEEKDAY_DAYTIME", "durationSeconds": 5100, "reason": "test"},
                    {"origin": "A", "destination": "Z10", "timeCategory": "WEEKDAY_EVENING_SATURDAY", "durationSeconds": 5700, "reason": "test"},
                    {"origin": "A", "destination": "Z10", "timeCategory": "SUNDAY_PUBLIC_HOLIDAY", "durationSeconds": 6300, "reason": "test"}
                  ],
                """
        ));

        assertTrue(summary.warnings().stream().noneMatch(warning -> warning.contains("maximum journey time coverage")));
    }

    private static String snapshotWithRouteCatalogue() {
        return FareDataFixtures.BASE_SNAPSHOT.replace(
                "  \"alternativeFares\": [\n",
                """
                  "routeDescriptions": [
                    {"routeId": "A-B-default-route", "operatorCode": "default", "description": "Default A to B", "defaultRoute": true, "displayPriority": 1}
                  ],
                  "fareRouteCandidates": [
                    {
                      "id": "A-B-default", "origin": "A", "destination": "B", "routeId": "A-B-default-route",
                      "routingType": "DEFAULT", "description": "Default A to B", "zones": [1, 2, 3],
                      "zoneSequence": [1, 2, 3], "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"],
                      "source": "OPERATOR_TABLE"
                    }
                  ],
                  "routePricing": [
                    {
                      "candidateId": "A-B-default", "discount": "adult", "peakStatus": "OFF_PEAK",
                      "pricingType": "FIXED_AMOUNT_OVERRIDE", "amountPence": 300, "fareSource": "test route table"
                    }
                  ],
                  "alternativeFares": [
                """
        );
    }

    private static String snapshotWithBeyondZoneNineRouteCatalogue(String candidateMjtOverrides, String maximumJourneyTimeOverrides) {
        String snapshot = maximumJourneyTimeOverrides.isBlank()
                ? FareDataFixtures.BASE_SNAPSHOT
                : FareDataFixtures.BASE_SNAPSHOT.replace("\"maximumJourneyTimeOverrides\": [],", maximumJourneyTimeOverrides.stripTrailing());
        return snapshot.replace(
                "  \"alternativeFares\": [\n",
                """
                  "routeDescriptions": [
                    {"routeId": "A-Z10-default-route", "operatorCode": "default", "description": "Default A to Z10", "defaultRoute": true, "displayPriority": 1}
                  ],
                  "fareRouteCandidates": [
                    {
                      "id": "A-Z10-default", "origin": "A", "destination": "Z10", "routeId": "A-Z10-default-route",
                      "routingType": "DEFAULT", "description": "Default A to Z10", "zones": [1, 10],
                      "zoneSequence": [1, 10], "fareScale": "nr_t", "tariffAttributes": ["nr_required", "tfl_lu_allowed"],
                """ + candidateMjtOverrides + """
                      "source": "OPERATOR_TABLE"
                    }
                  ],
                  "routePricing": [
                    {
                      "candidateId": "A-Z10-default", "discount": "adult", "peakStatus": "OFF_PEAK",
                      "pricingType": "FIXED_AMOUNT_OVERRIDE", "amountPence": 800, "fareSource": "test route table"
                    }
                  ],
                  "alternativeFares": [
                """
        );
    }
}
