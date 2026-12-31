package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshotCatalogueEntry;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SnapshotValidationException;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftBusTramFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapLevel;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScale;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScaleRule;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareTableEntry;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftNetworkNode;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftOsiLink;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftPublicHoliday;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteCandidate;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteDescription;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceRequirement;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteGenerationPolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRoutePricing;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStation;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationCharge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationPairFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSurfaceFarePolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class AdminFareDataDraftServiceTest {
    private static final Instant NOW = Instant.parse("2026-07-02T10:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void checksStationAndSnapshotLengthsBeforeWritingAndRetainsInput() {
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createBlankDraft("Bounds", NOW);
        String id = "駅".repeat(256);
        var rejected = service.upsertStation(draft.draftId(), id + "A", "Station", "1", NOW);
        assertFalse(rejected.accepted());
        assertEquals(id + "A", rejected.preservedFormValues().value("stationId"));
        assertTrue(service.draftStations(draft.draftId()).isEmpty());
        assertTrue(service.upsertStation(draft.draftId(), id, "Station", "1", NOW).accepted());
        var blank = service.createBlankDraft("Publication", NOW);
        String key = "s".repeat(250);
        var tooLong = service.publishDraft(blank.draftId(), key + "x", "2026-07-02", NOW);
        assertFalse(tooLong.accepted());
        assertEquals("targetSnapshotId", tooLong.messages().get(0).path());
        var published = service.publishDraft(blank.draftId(), key, "2026-07-02", NOW);
        assertTrue(published.accepted(), published.messages().toString());
        assertEquals(key, published.value().orElseThrow().snapshotId());
    }

    @Test
    void createsPersistsEditsValidatesAndPublishesFirstSnapshotFromBlankBaseline() {
        Path fareDataDirectory = directory.resolve("fare-data");
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());

        AdminFareDataDraft created = service.createBlankDraft("First fares", NOW);

        assertTrue(created.baseSnapshotId().isEmpty());
        assertEquals("new-snapshot-2026-07-02", service.suggestedTargetSnapshotId(created));
        assertEquals("new-snapshot-2026-07-02", created.snapshotCopy().get("snapshotId").getAsString());
        assertTrue(created.snapshotCopy().getAsJsonArray("stations").isEmpty());
        assertTrue(created.snapshotCopy().has("transportNetwork"));
        assertTrue(created.snapshotCopy().has("maximumJourneyTimePolicy"));
        assertTrue(service.validateDraft(created.draftId()).isEmpty());

        AdminFareDataDraftService reloaded = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft persisted = reloaded.draft(created.draftId()).orElseThrow();
        assertTrue(persisted.baseSnapshotId().isEmpty());
        assertTrue(reloaded.upsertStation(
                persisted.draftId(), "A", "Station A", "1", NOW.plusSeconds(1)
        ).accepted());
        assertTrue(reloaded.validateDraft(persisted.draftId()).isEmpty());

        AdminSubmissionResult<FareDataSnapshotCatalogueEntry> published = reloaded.publishDraft(
                persisted.draftId(), "first-version", "2026-07-03", NOW.plusSeconds(2)
        );

        assertTrue(published.accepted());
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        assertEquals(List.of("first-version"), store.catalogue().stream()
                .map(FareDataSnapshotCatalogueEntry::snapshotId)
                .toList());
        assertEquals("first-version", store.snapshotFor(java.time.LocalDate.parse("2026-07-03"))
                .orElseThrow()
                .snapshotId());

        AdminSubmissionResult<FareDataSnapshotCatalogueEntry> duplicate = reloaded.publishDraft(
                persisted.draftId(), "first-version", "2026-08-01", NOW.plusSeconds(3)
        );
        assertFalse(duplicate.accepted());
        assertTrue(duplicate.messages().stream().anyMatch(message ->
                message.path().equals("targetSnapshotId") && message.message().contains("new version id")
        ));
    }

    @Test
    void createsValidatesPublishesAndWithdrawsDraftFareDataSnapshot() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());

        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "September draft", NOW);

        AdminFareDataDraftSummary summary = service.draftSummary(draft);
        assertEquals("September draft", summary.displayName());
        assertEquals("2026-01-01", summary.baseSnapshotId().orElseThrow());
        assertEquals("2026-01-01", summary.targetSnapshotId());
        assertEquals("2026-01-01-v2", service.suggestedTargetSnapshotId(draft));
        assertEquals("2026-01-01", summary.validFrom());
        assertTrue(summary.valid());
        assertTrue(service.validateDraft(draft.draftId()).isEmpty());
        assertTrue(service.previewRouteCatalogue(draft.draftId()).warnings().stream()
                .anyMatch(warning -> warning.contains("generated fallback")));

        AdminSubmissionResult<FareDataSnapshotCatalogueEntry> publish =
                service.publishDraft(draft.draftId(), "2026-09-01", "2026-09-01", NOW.plusSeconds(1));

        assertTrue(publish.accepted());
        assertEquals("2026-09-01", publish.value().orElseThrow().snapshotId());
        assertEquals(
                List.of("2026-01-01", "2026-09-01"),
                store.catalogue().stream().map(FareDataSnapshotCatalogueEntry::snapshotId).toList()
        );
        assertEquals("2026-09-01", service.draft(draft.draftId()).orElseThrow()
                .snapshotCopy()
                .get("snapshotId")
                .getAsString());
        assertEquals("2026-09-01-v2", service.suggestedTargetSnapshotId(
                service.draft(draft.draftId()).orElseThrow()
        ));

        FareDataSnapshotCatalogueEntry withdrawn = service.withdrawFutureSnapshot("2026-09-01", NOW);

        assertEquals("2026-09-01", withdrawn.snapshotId());
        assertEquals(
                List.of("2026-01-01"),
                store.catalogue().stream().map(FareDataSnapshotCatalogueEntry::snapshotId).toList()
        );
    }

    @Test
    void checksBothRailwayTimesWithTheOtherRuleFields() {
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createBlankDraft("Caps", NOW);
        var result = service.upsertCapRule(draft.draftId(), "cap", "RAILWAY_DAY", true,
                "rule", "wrong", "", "RAIL:ANY", "ANY", "25:00", "missing_NEXT_DAY", "ANY", "", "", "", NOW);
        assertFalse(result.accepted());
        assertEquals(List.of("startRailwayTime", "endRailwayTime", "overrideDate"),
                result.messages().stream().map(message -> message.path()).toList());
        assertEquals("25:00", result.preservedFormValues().value("startRailwayTime"));
        assertEquals("missing_NEXT_DAY", result.preservedFormValues().value("endRailwayTime"));
    }

    @Test
    void checksDeletionTargetsWithoutTreatingAMissingConfirmationAsConsent() {
        new JsonFareDataSnapshotStore(directory).publishStrictAdminSubmission(adminSnapshot());
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createDraftFromSnapshot("2026-01-01", "Deletion", NOW);
        var network = service.deleteNetworkLink(draft.draftId(), AdminFormValues.submittedBuilder()
                .value("networkKind", "serviceEdges").value("id", "gone").build(), NOW);
        assertEquals(List.of("delete", "id"), network.messages().stream().map(message -> message.path()).toList());
        var cap = service.deleteCapConfiguration(draft.draftId(), AdminFormValues.submittedBuilder()
                .checked("deleteRule", true).value("identityId", "missing").value("overrideDate", "bad").build(), NOW);
        assertEquals(List.of("delete", "ruleId", "overrideDate", "cap"),
                cap.messages().stream().map(message -> message.path()).toList());
        var both = service.deleteCapConfiguration(draft.draftId(), AdminFormValues.submittedBuilder()
                .checked("deleteIdentity", true).checked("deleteRule", true).checked("confirmed", true)
                .value("identityId", "all_day").value("ruleId", "all-day-anytime").build(), NOW);
        assertFalse(both.accepted());
        assertTrue(both.messages().stream().anyMatch(message -> message.message().contains("one cap deletion")));
        assertEquals(draft.snapshotCopy(), service.draft(draft.draftId()).orElseThrow().snapshotCopy());
    }

    @Test
    void reportsUnknownStationsAlongsideMissingGroupDetails() {
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createBlankDraft("Groups", NOW);
        var result = service.upsertStationGroup(draft.draftId(), "", "", "missing", NOW);
        assertFalse(result.accepted());
        assertEquals(List.of("groupId", "purpose", "stationIds"),
                result.messages().stream().map(message -> message.path()).toList());
        assertEquals("missing", result.preservedFormValues().value("stationIds"));
        assertEquals(draft.snapshotCopy(), service.draft(draft.draftId()).orElseThrow().snapshotCopy());
    }

    @Test
    void checksTheOriginalCapAndDuplicateKeyEvenWhenTheAmountIsInvalid() {
        new JsonFareDataSnapshotStore(directory).publishStrictAdminSubmission(adminSnapshot());
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createDraftFromSnapshot("2026-01-01", "Caps", NOW);
        var result = service.upsertCapLevel(draft.draftId(), "removed", "all_day", "1-2", "adult", "bad", NOW);

        assertFalse(result.accepted());
        assertEquals(List.of("amountPence", "originalRowKey", "capIdentityId"),
                result.messages().stream().map(message -> message.path()).toList());
        assertEquals("removed", result.preservedFormValues().value("originalRowKey"));
        assertEquals(draft.snapshotCopy(), service.draft(draft.draftId()).orElseThrow().snapshotCopy());
    }

    @Test
    void checksEachCandidateReferenceWithAnInvalidZone() {
        new JsonFareDataSnapshotStore(directory).publishStrictAdminSubmission(adminSnapshotWithNestedCandidateData());
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createDraftFromSnapshot("2026-01-01", "Routes", NOW);
        var result = service.upsertRouteCandidate(
                draft.draftId(), "", "new", "gone-a", "gone-b", "gone-route", "DEFAULT",
                "", "bad", "", "", "", "gone-scale", "", "", "", "MANUAL", "", "", NOW
        );
        assertFalse(result.accepted());
        assertEquals(List.of("originStationId", "destinationStationId", "routeId", "fareScaleId", "zones"),
                result.messages().stream().map(message -> message.path()).toList());
        assertEquals("gone-route", result.preservedFormValues().value("routeId"));
        assertEquals(draft.snapshotCopy(), service.draft(draft.draftId()).orElseThrow().snapshotCopy());
    }

    @Test
    void checksEvidenceDestinationOriginalAndMethodsTogetherBeforeMovingARequirement() {
        new JsonFareDataSnapshotStore(directory).publishStrictAdminSubmission(adminSnapshotWithAlternativeEvidence());
        var service = new AdminFareDataDraftService(directory, new RailwayClock());
        var draft = service.createDraftFromSnapshot("2026-01-01", "Evidence", NOW);
        for (String target : List.of("bad", "99")) {
            var result = service.upsertRouteEvidenceRequirement(
                    draft.draftId(), "A-B-alternative", target, "0", "99", "off-route",
                    false, false, false, true, false, NOW
            );
            assertFalse(result.accepted());
            assertEquals(List.of("stationId", "stationId", "methods", "requirementGroupIndex", "originalRequirementIndex"),
                    result.messages().stream().map(message -> message.path()).toList());
            assertEquals(target, result.preservedFormValues().value("requirementGroupIndex"));
            assertEquals("99", result.preservedFormValues().value("originalRequirementIndex"));
        }
        var group = service.createRouteEvidenceGroup(
                draft.draftId(), "A-B-alternative", "group", "off-route", false, false, false, false, NOW
        );
        assertEquals(List.of("evidenceStationId", "evidenceStationId", "evidenceMethods"),
                group.messages().stream().map(message -> message.path()).toList());
        assertEquals(draft.snapshotCopy(), service.draft(draft.draftId()).orElseThrow().snapshotCopy());
    }

    @Test
    void rejectsDraftPublishWithPreservedInvalidFields() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "", NOW);

        AdminSubmissionResult<FareDataSnapshotCatalogueEntry> result =
                service.publishDraft(draft.draftId(), "", "not-a-date", NOW);

        assertFalse(result.accepted());
        assertEquals("", result.preservedFormValues().value("targetSnapshotId"));
        assertEquals("not-a-date", result.preservedFormValues().value("validFrom"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("targetSnapshotId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("validFrom")));
        assertEquals(List.of("2026-01-01"), store.catalogue().stream().map(FareDataSnapshotCatalogueEntry::snapshotId).toList());
    }

    @Test
    void createsUpdatesAndDeletesDraftStations() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStation> create =
                service.upsertStation(draft.draftId(), "NEW", "New Station", "2,3", NOW.plusSeconds(1));

        assertTrue(create.accepted());
        assertEquals(List.of(2, 3), create.value().orElseThrow().zones().numbers());
        assertTrue(service.draftStations(draft.draftId()).stream().anyMatch(station -> station.stationId().equals("NEW")));

        AdminSubmissionResult<AdminFareDataDraftStation> update =
                service.upsertStation(draft.draftId(), "NEW", "Renamed Station", "3-4", NOW.plusSeconds(2));

        assertTrue(update.accepted());
        AdminFareDataDraftStation station = service.draftStation(draft.draftId(), "NEW").orElseThrow();
        assertEquals("Renamed Station", station.displayName());
        assertEquals(List.of(3, 4), station.zones().numbers());

        AdminSubmissionResult<AdminFareDataDraftStation> deleteNew =
                service.deleteStation(draft.draftId(), "NEW", NOW.plusSeconds(3));

        assertTrue(deleteNew.accepted());
        assertTrue(service.draftStation(draft.draftId(), "NEW").isEmpty());
    }

    @Test
    void validatesAndPersistsPomShortNamesWithoutChangingFullNamesOrRejectedDrafts() {
        Path fareDataDirectory = directory.resolve("short-names");
        var service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        var draft = service.createBlankDraft("Short names", NOW);
        assertTrue(service.upsertStation(draft.draftId(), "A", "Full station name", "ABCDEFGHIJKLMNO", "1", NOW).accepted());
        var reloaded = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        var station = reloaded.draftStation(draft.draftId(), "A").orElseThrow();
        assertEquals("ABCDEFGHIJKLMNO", station.pomShortName());
        assertEquals("Full station name", station.displayName());
        String before = reloaded.draft(draft.draftId()).orElseThrow().snapshotCopy().toString();
        var rejected = reloaded.upsertStation(draft.draftId(), "A", "Changed name", "ABCDEFGHIJKLMNOP", "2", NOW.plusSeconds(1));
        assertFalse(rejected.accepted());
        assertTrue(rejected.messages().stream().anyMatch(message -> message.path().equals("pomShortName")));
        assertEquals("ABCDEFGHIJKLMNOP", rejected.preservedFormValues().value("pomShortName"));
        assertEquals(before, reloaded.draft(draft.draftId()).orElseThrow().snapshotCopy().toString());
        assertTrue(reloaded.upsertStation(draft.draftId(), "A", "Full station name", "1", NOW.plusSeconds(2)).accepted());
        assertEquals("ABCDEFGHIJKLMNO", reloaded.draftStation(draft.draftId(), "A").orElseThrow().pomShortName());
    }

    @Test
    void rejectsInvalidDraftStationFormWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStation> result =
                service.upsertStation(draft.draftId(), "", "", "0", NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertEquals("", result.preservedFormValues().value("stationId"));
        assertEquals("", result.preservedFormValues().value("displayName"));
        assertEquals("0", result.preservedFormValues().value("zones"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("stationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("displayName")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("zones")));
    }

    @Test
    void rejectsDraftStationDeletionWhenReferencesWouldBreak() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStation> result =
                service.deleteStation(draft.draftId(), "A", NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertTrue(result.messages().stream().anyMatch(message -> message.message().contains("unknown station: A")));
        assertTrue(service.draftStation(draft.draftId(), "A").isPresent());
    }

    @Test
    void createsUpdatesAndDeletesDraftStationGroups() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station group edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStationGroup> create =
                service.upsertStationGroup(draft.draftId(), "central", "DISPLAY", "B, A", NOW.plusSeconds(1));

        assertTrue(create.accepted());
        assertEquals(List.of("A", "B"), create.value().orElseThrow().stationIds());
        assertTrue(service.draftStationGroups(draft.draftId()).stream().anyMatch(group -> group.groupId().equals("central")));

        AdminSubmissionResult<AdminFareDataDraftStationGroup> update =
                service.upsertStationGroup(draft.draftId(), "central", "CAP_APPLICABILITY", "Q P", NOW.plusSeconds(2));

        assertTrue(update.accepted());
        AdminFareDataDraftStationGroup group = service.draftStationGroup(draft.draftId(), "central").orElseThrow();
        assertEquals("CAP_APPLICABILITY", group.purpose());
        assertEquals(List.of("P", "Q"), group.stationIds());

        AdminSubmissionResult<AdminFareDataDraftStationGroup> deleteNew =
                service.deleteStationGroup(draft.draftId(), "central", NOW.plusSeconds(3));

        assertTrue(deleteNew.accepted());
        assertTrue(service.draftStationGroup(draft.draftId(), "central").isEmpty());
    }

    @Test
    void rejectsDraftStationGroupWithUnknownStationsAndPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station group edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStationGroup> result =
                service.upsertStationGroup(draft.draftId(), "central", "DISPLAY", "A, MISSING", NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertEquals("central", result.preservedFormValues().value("groupId"));
        assertEquals("DISPLAY", result.preservedFormValues().value("purpose"));
        assertEquals("A, MISSING", result.preservedFormValues().value("stationIds"));
        assertTrue(result.messages().stream().anyMatch(message -> message.message().contains("Unknown station ids: MISSING")));
    }

    @Test
    void rejectsDraftStationGroupDeletionWhenReferencesWouldBreak() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station group edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStationGroup> result =
                service.deleteStationGroup(draft.draftId(), "early_off_peak_cap_0910", NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertTrue(result.messages().stream().anyMatch(message -> message.message().contains("unknown station group in cap rule")));
        assertTrue(service.draftStationGroup(draft.draftId(), "early_off_peak_cap_0910").isPresent());
    }

    @Test
    void createsUpdatesAndDeletesZonalAndNonZonalCapLevels() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Cap levels", NOW);
        int identityCount = draft.snapshotCopy().getAsJsonArray("capIdentities").size();

        AdminSubmissionResult<AdminFareDataDraftCapLevel> create = service.upsertCapLevel(
                draft.draftId(), "", "bus_tram_daily", "", "child", "260", NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertTrue(create.value().orElseThrow().zones().isEmpty());
        assertEquals(260, create.value().orElseThrow().amount().pence());

        AdminSubmissionResult<AdminFareDataDraftCapLevel> update = service.upsertCapLevel(
                draft.draftId(), create.value().orElseThrow().rowKey(),
                "all_day", "1-3", "child", "500", NOW.plusSeconds(2)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        assertTrue(service.draftCapLevel(draft.draftId(), create.value().orElseThrow().rowKey()).isEmpty());
        AdminFareDataDraftCapLevel updated = service.draftCapLevel(
                draft.draftId(), update.value().orElseThrow().rowKey()
        ).orElseThrow();
        assertEquals(List.of(1, 2, 3), updated.zones().numbers());
        assertEquals("all_day", updated.capIdentityId());
        assertEquals(identityCount, service.draft(draft.draftId()).orElseThrow()
                .snapshotCopy().getAsJsonArray("capIdentities").size());

        AdminSubmissionResult<AdminFareDataDraftCapLevel> delete =
                service.deleteCapLevel(draft.draftId(), updated.rowKey(), NOW.plusSeconds(3));

        assertTrue(delete.accepted(), () -> delete.messages().toString());
        assertTrue(service.draftCapLevel(draft.draftId(), updated.rowKey()).isEmpty());
        assertEquals(4, service.draftCapLevels(draft.draftId()).size());
    }

    @Test
    void rejectsCapLevelsThatViolateIdentityZonalityAndPreservesValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Cap levels", NOW);

        AdminSubmissionResult<AdminFareDataDraftCapLevel> nonZonalWithZones = service.upsertCapLevel(
                draft.draftId(), "", "bus_tram_daily", "1,2", "adult", "bad", NOW.plusSeconds(1)
        );

        assertFalse(nonZonalWithZones.accepted());
        assertEquals("bus_tram_daily", nonZonalWithZones.preservedFormValues().value("capIdentityId"));
        assertEquals("1,2", nonZonalWithZones.preservedFormValues().value("zones"));
        assertEquals("bad", nonZonalWithZones.preservedFormValues().value("amountPence"));
        assertTrue(nonZonalWithZones.messages().stream().anyMatch(message -> message.path().equals("zones")));
        assertTrue(nonZonalWithZones.messages().stream().anyMatch(message -> message.path().equals("amountPence")));

        AdminSubmissionResult<AdminFareDataDraftCapLevel> zonalWithoutZones = service.upsertCapLevel(
                draft.draftId(), "", "all_day", "", "new-discount", "500", NOW.plusSeconds(2)
        );

        assertFalse(zonalWithoutZones.accepted());
        assertTrue(zonalWithoutZones.messages().stream().anyMatch(message -> message.path().equals("zones")));
        assertEquals(4, service.draftCapLevels(draft.draftId()).size());
    }

    @Test
    void createsUpdatesAndDeletesNetworkNodesWithoutChangingNetworkLinks() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Network node edits", NOW);
        com.google.gson.JsonObject originalNetwork = draft.snapshotCopy().getAsJsonObject("transportNetwork");
        int serviceEdges = originalNetwork.getAsJsonArray("serviceEdges").size();
        int transferEdges = originalNetwork.getAsJsonArray("transferEdges").size();
        int osiLinks = originalNetwork.getAsJsonArray("osiLinks").size();
        int pinkReaders = originalNetwork.getAsJsonArray("pinkReaders").size();

        AdminSubmissionResult<AdminFareDataDraftNetworkNode> create = service.upsertNetworkNode(
                draft.draftId(), "", "new-node", "B", "lu", true, NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertEquals("B", create.value().orElseThrow().stationId());

        AdminSubmissionResult<AdminFareDataDraftNetworkNode> update = service.upsertNetworkNode(
                draft.draftId(), "new-node", "renamed-node", "Q", "nr", false, NOW.plusSeconds(2)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        assertTrue(service.draftNetworkNode(draft.draftId(), "new-node").isEmpty());
        AdminFareDataDraftNetworkNode renamed = service.draftNetworkNode(draft.draftId(), "renamed-node").orElseThrow();
        assertEquals("Q", renamed.stationId());
        assertEquals("nr", renamed.kind());
        assertFalse(renamed.inService());

        com.google.gson.JsonObject editedNetwork = service.draft(draft.draftId()).orElseThrow()
                .snapshotCopy().getAsJsonObject("transportNetwork");
        assertEquals(serviceEdges, editedNetwork.getAsJsonArray("serviceEdges").size());
        assertEquals(transferEdges, editedNetwork.getAsJsonArray("transferEdges").size());
        assertEquals(osiLinks, editedNetwork.getAsJsonArray("osiLinks").size());
        assertEquals(pinkReaders, editedNetwork.getAsJsonArray("pinkReaders").size());

        AdminSubmissionResult<AdminFareDataDraftNetworkNode> delete =
                service.deleteNetworkNode(draft.draftId(), "renamed-node", NOW.plusSeconds(3));

        assertTrue(delete.accepted(), () -> delete.messages().toString());
        assertTrue(service.draftNetworkNode(draft.draftId(), "renamed-node").isEmpty());
    }

    @Test
    void rejectsInvalidNetworkNodeAndDeletionOfReferencedNodeWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Network node edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftNetworkNode> invalid = service.upsertNetworkNode(
                draft.draftId(), "", "bad-node", "MISSING", "", true, NOW.plusSeconds(1)
        );

        assertFalse(invalid.accepted());
        assertEquals("bad-node", invalid.preservedFormValues().value("nodeId"));
        assertEquals("MISSING", invalid.preservedFormValues().value("stationId"));
        assertTrue(invalid.messages().stream().anyMatch(message -> message.path().equals("kind")));
        assertTrue(invalid.messages().stream().anyMatch(message -> message.path().equals("stationId")));
        assertTrue(service.draftNetworkNode(draft.draftId(), "bad-node").isEmpty());

        AdminSubmissionResult<AdminFareDataDraftNetworkNode> referenced =
                service.deleteNetworkNode(draft.draftId(), "A-lu", NOW.plusSeconds(2));

        assertFalse(referenced.accepted());
        assertTrue(referenced.messages().stream().anyMatch(message -> message.message().contains("unknown network node: A-lu")));
        assertTrue(service.draftNetworkNode(draft.draftId(), "A-lu").isPresent());
    }

    @Test
    void createsRenamesAndDeletesDraftOsiLinksWithoutChangingOtherNetworkData() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "OSI edits", NOW);
        com.google.gson.JsonObject originalNetwork = draft.snapshotCopy().getAsJsonObject("transportNetwork");
        int originalServiceEdges = originalNetwork.getAsJsonArray("serviceEdges").size();
        int originalTransferEdges = originalNetwork.getAsJsonArray("transferEdges").size();

        AdminSubmissionResult<AdminFareDataDraftOsiLink> create = service.upsertOsiLink(
                draft.draftId(), "", "B-Q-osi", "B", "Q", "", "", false,
                "900", "3", false, "", true, devices(), NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertEquals(900, create.value().orElseThrow().windowSeconds());

        AdminSubmissionResult<AdminFareDataDraftOsiLink> rename = service.upsertOsiLink(
                draft.draftId(), "B-Q-osi", "B-Q-route-osi", "B", "Q", "", "", true,
                "1200", "4", true, "Q", false, devices(), NOW.plusSeconds(2)
        );

        assertTrue(rename.accepted(), () -> rename.messages().toString());
        assertTrue(service.draftOsiLink(draft.draftId(), "B-Q-osi").isEmpty());
        AdminFareDataDraftOsiLink renamed = service.draftOsiLink(draft.draftId(), "B-Q-route-osi").orElseThrow();
        assertTrue(renamed.directional());
        assertTrue(renamed.routeDemonstrationEligible());
        assertEquals(List.of("Q"), renamed.demonstratesStationIds());
        assertFalse(renamed.inService());

        com.google.gson.JsonObject editedNetwork = service.draft(draft.draftId()).orElseThrow()
                .snapshotCopy().getAsJsonObject("transportNetwork");
        assertEquals(originalServiceEdges, editedNetwork.getAsJsonArray("serviceEdges").size());
        assertEquals(originalTransferEdges, editedNetwork.getAsJsonArray("transferEdges").size());
        assertTrue(editedNetwork.has("routeGenerationPolicy"));

        AdminSubmissionResult<AdminFareDataDraftOsiLink> delete =
                service.deleteOsiLink(draft.draftId(), "B-Q-route-osi", NOW.plusSeconds(3));

        assertTrue(delete.accepted(), () -> delete.messages().toString());
        assertTrue(service.draftOsiLink(draft.draftId(), "B-Q-route-osi").isEmpty());
        assertTrue(service.draftOsiLink(draft.draftId(), "P-Q-osi").isPresent());
    }

    private JsonValidationDeviceConfigurationRepository devices() {
        return new JsonValidationDeviceConfigurationRepository(directory.resolve("devices.json"));
    }

    @Test
    void rejectsManagedNumberEvenWhenItLooksLikeAPlacedDeviceId() {
        Path fares = directory.resolve("fare-data");
        new JsonFareDataSnapshotStore(fares).publishStrictAdminSubmission(adminSnapshot());
        var service = new AdminFareDataDraftService(fares, new RailwayClock());
        var draft = service.createDraftFromSnapshot("2026-01-01", "Interchange", NOW);
        var devices = devices();
        String managed = "exit_barrier-1-64-5";
        devices.upsert(new ValidationDeviceConfiguration(
                managed, ValidationDeviceForm.EXIT_BARRIER, ValidationDeviceMode.STANDARD_EXIT,
                Optional.empty(), "Managed exit", true, Optional.empty()));
        String first = "exit_barrier-2-64-5\n\n" + managed;
        String second = "entry_barrier--7--2-1";
        var rejected = service.upsertOsiLink(
                draft.draftId(), "", "B-self", "B", "B", first, second, true,
                "900", "1", false, "", true, devices, NOW);
        assertFalse(rejected.accepted());
        assertEquals(first, rejected.preservedFormValues().value("fromDeviceIds"));
        assertEquals(second, rejected.preservedFormValues().value("toDeviceIds"));
        assertEquals(1, rejected.messages().size());
        var issue = rejected.messages().get(0);
        assertEquals("fromDeviceIds", issue.path());
        assertTrue(issue.message().contains("Line 3. This is a managed configuration number"));
        assertTrue(issue.message().contains("/data get block"));
        assertTrue(service.draftOsiLink(draft.draftId(), "B-self").isEmpty());

        devices.delete(managed);
        var corrected = service.upsertOsiLink(
                draft.draftId(), "", "B-self", "B", "B", first, second, true,
                "900", "1", false, "", true, devices, NOW);
        assertTrue(corrected.accepted(), () -> corrected.messages().toString());
    }

    @Test
    void rejectsMalformedPlacedIdsOnBothSidesOfAnOsi() {
        Path fares = directory.resolve("fare-data");
        new JsonFareDataSnapshotStore(fares).publishStrictAdminSubmission(adminSnapshot());
        var service = new AdminFareDataDraftService(fares, new RailwayClock());
        var draft = service.createDraftFromSnapshot("2026-01-01", "Interchange", NOW);
        String first = "exit_barrier-2-64-5\nwrong-1-2-3\npom-0-1-2";
        String second = "entry_barrier-01-2-3\nentry_barrier-1-2\nentry_barrier-1-2-2147483648";
        var rejected = service.upsertOsiLink(
                draft.draftId(), "", "B-self", "B", "B", first, second, true,
                "900", "1", false, "", true, devices(), NOW);
        assertFalse(rejected.accepted());
        assertEquals(first, rejected.preservedFormValues().value("fromDeviceIds"));
        assertEquals(second, rejected.preservedFormValues().value("toDeviceIds"));
        assertEquals(List.of("fromDeviceIds", "fromDeviceIds", "toDeviceIds", "toDeviceIds", "toDeviceIds"),
                rejected.messages().stream().map(m -> m.path()).toList());
        assertTrue(rejected.messages().stream().allMatch(m -> m.message().contains("/data get block")));
        assertTrue(service.draftOsiLink(draft.draftId(), "B-self").isEmpty());
    }

    @Test
    void sameStationOsiDraftPersistsBothDeviceGroupsAndRejectsOverlap() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Same station OSI", NOW);

        var create = service.upsertOsiLink(
                draft.draftId(), "", "B-self", "B", "B",
                "exit_barrier--1-64-1\nentry_barrier-0-64-1", "exit_barrier-7--4--3\nentry_barrier-8--4--3", true,
                "900", "1", false, "", true, devices(), NOW.plusSeconds(1)
        );
        assertTrue(create.accepted(), () -> create.messages().toString());
        AdminFareDataDraftOsiLink saved = service.draftOsiLink(draft.draftId(), "B-self").orElseThrow();
        assertEquals(List.of("entry_barrier-0-64-1", "exit_barrier--1-64-1"), saved.fromDeviceIds());
        assertEquals(List.of("entry_barrier-8--4--3", "exit_barrier-7--4--3"), saved.toDeviceIds());
        assertEquals(create.value().orElseThrow(), saved);

        var invalid = service.upsertOsiLink(
                draft.draftId(), "B-self", "B-self", "B", "B",
                "exit_barrier--1-64-1\nentry_barrier-0-64-1", "exit_barrier-7--4--3\nentry_barrier-0-64-1", true,
                "900", "1", false, "", true, devices(), NOW.plusSeconds(2)
        );
        assertFalse(invalid.accepted());
        assertEquals("exit_barrier-7--4--3\nentry_barrier-0-64-1", invalid.preservedFormValues().value("toDeviceIds"));
        assertEquals(saved, service.draftOsiLink(draft.draftId(), "B-self").orElseThrow());
    }

    @Test
    void rejectsInvalidOrNonDemonstrableDraftOsiWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "OSI edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftOsiLink> invalid = service.upsertOsiLink(
                draft.draftId(), "", "new-osi", "MISSING", "Q", "", "", false,
                "-1", "bad", true, "UNKNOWN", true, devices(), NOW.plusSeconds(1)
        );

        assertFalse(invalid.accepted());
        assertEquals("new-osi", invalid.preservedFormValues().value("osiId"));
        assertEquals("MISSING", invalid.preservedFormValues().value("fromStationId"));
        assertEquals("-1", invalid.preservedFormValues().value("windowSeconds"));
        assertTrue(invalid.messages().stream().anyMatch(message -> message.path().equals("windowSeconds")));
        assertTrue(invalid.messages().stream().anyMatch(message -> message.path().equals("weight")));

        AdminSubmissionResult<AdminFareDataDraftOsiLink> parallelNoTouch = service.upsertOsiLink(
                draft.draftId(), "", "P-self-osi", "P", "P", "standalone_validator-0-64-0", "standalone_validator-1-64-0", false,
                "600", "1", true, "P", true, devices(), NOW.plusSeconds(2)
        );

        assertFalse(parallelNoTouch.accepted());
        assertTrue(parallelNoTouch.messages().stream()
                .anyMatch(message -> message.message().contains("parallel no-touch transfer edge")));
        assertTrue(service.draftOsiLink(draft.draftId(), "P-self-osi").isEmpty());
    }

    @Test
    void createsUpdatesAndDeletesDraftFareScalesAndRules() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare scale edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftFareScale> createScale = service.upsertFareScale(
                draft.draftId(), "special", "Special scale", "CURRENT_Z1_9", NOW.plusSeconds(1)
        );

        assertTrue(createScale.accepted());
        assertEquals("Special scale", service.draftFareScale(draft.draftId(), "special").orElseThrow().displayName());

        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> createRule = service.upsertFareScaleRule(
                draft.draftId(),
                "special-route",
                "special",
                "5",
                "special_allowed",
                "tfl_lu_allowed",
                "special_allowed, tfl_lu_allowed",
                NOW.plusSeconds(2)
        );

        assertTrue(createRule.accepted());
        AdminFareDataDraftFareScaleRule rule = service.draftFareScaleRule(draft.draftId(), "special-route").orElseThrow();
        assertEquals(5, rule.priority());
        assertEquals(List.of("special_allowed"), rule.requiredAnyAttributes());
        assertEquals(List.of("tfl_lu_allowed"), rule.requiredAllAttributes());

        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> updateRule = service.upsertFareScaleRule(
                draft.draftId(), "special-route", "special", "6", "", "special_allowed", "special_allowed", NOW.plusSeconds(3)
        );

        assertTrue(updateRule.accepted());
        assertEquals(6, service.draftFareScaleRule(draft.draftId(), "special-route").orElseThrow().priority());
        assertTrue(service.deleteFareScaleRule(draft.draftId(), "special-route", NOW.plusSeconds(4)).accepted());
        assertTrue(service.deleteFareScale(draft.draftId(), "special", NOW.plusSeconds(5)).accepted());
        assertTrue(service.draftFareScale(draft.draftId(), "special").isEmpty());
    }

    @Test
    void rejectsInvalidFareScaleRuleWithAllPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare scale edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> result = service.upsertFareScaleRule(
                draft.draftId(),
                "bad-rule",
                "missing-scale",
                "not-a-number",
                "nr_required",
                "tfl_lu_allowed",
                "different_attribute",
                NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("bad-rule", result.preservedFormValues().value("ruleId"));
        assertEquals("missing-scale", result.preservedFormValues().value("ruleFareScaleId"));
        assertEquals("not-a-number", result.preservedFormValues().value("priority"));
        assertEquals("nr_required", result.preservedFormValues().value("requiredAnyAttributes"));
        assertEquals("tfl_lu_allowed", result.preservedFormValues().value("requiredAllAttributes"));
        assertEquals("different_attribute", result.preservedFormValues().value("permittedAttributes"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("priority")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("permittedAttributes")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("fareScaleId")));
    }

    @Test
    void rejectsFareScaleRuleWithUnknownScaleAndReferencedScaleDeletion() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare scale edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> unknownScale = service.upsertFareScaleRule(
                draft.draftId(), "unknown-scale", "missing", "1", "", "", "", NOW.plusSeconds(1)
        );
        AdminSubmissionResult<AdminFareDataDraftFareScale> referencedDelete =
                service.deleteFareScale(draft.draftId(), "tfl_lu", NOW.plusSeconds(2));

        assertFalse(unknownScale.accepted());
        assertTrue(unknownScale.messages().stream().anyMatch(message -> message.message().contains("not recognised")));
        assertFalse(referencedDelete.accepted());
        assertTrue(referencedDelete.messages().stream().anyMatch(message -> message.message().contains("unknown fare scale: tfl_lu")));
        assertTrue(service.draftFareScale(draft.draftId(), "tfl_lu").isPresent());
    }

    @Test
    void draftValidationAndPreviewIdentifyCandidateAfterLoadBearingRuleDeletion() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare scale edits", NOW);

        assertTrue(service.deleteFareScaleRule(draft.draftId(), "tfl_lu-current", NOW.plusSeconds(1)).accepted());

        List<String> defects = service.validateDraft(draft.draftId()).stream()
                .map(message -> message.message())
                .toList();
        SnapshotValidationException previewFailure = assertThrows(
                SnapshotValidationException.class,
                () -> service.previewRouteCatalogue(draft.draftId())
        );
        assertTrue(defects.stream().anyMatch(message -> message.contains("no fare scale rule matches route candidate A-B-rule-resolved")));
        assertTrue(defects.stream().anyMatch(message -> message.contains("catalogue:A-B-rule-resolved")));
        assertTrue(previewFailure.getMessage().contains("candidate A-B-rule-resolved"));
    }

    @Test
    void draftValidationIdentifiesCandidateWhenRulesTieAtTheSamePriority() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare scale edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> createTie = service.upsertFareScaleRule(
                draft.draftId(),
                "tfl_lu-tie",
                "tfl_lu",
                "20",
                "tfl_lu_allowed",
                "",
                "tfl_lu_allowed",
                NOW.plusSeconds(1)
        );

        assertTrue(createTie.accepted());
        assertTrue(service.validateDraft(draft.draftId()).stream()
                .anyMatch(message -> message.message().contains("fare scale rules tie at priority 20 for route candidate A-B-rule-resolved")));
    }

    @Test
    void createsUpdatesAndDeletesDraftFareTableEntries() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare table edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> create = service.upsertFareTableEntry(
                draft.draftId(), "", "1, 4", "tfl_lu", "adult", "PEAK", "1234", NOW.plusSeconds(1)
        );

        assertTrue(create.accepted());
        AdminFareDataDraftFareTableEntry created = create.value().orElseThrow();
        assertEquals("1, 4", created.zonesText());
        assertEquals("1234", created.amountPenceText());

        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> update = service.upsertFareTableEntry(
                draft.draftId(), created.rowKey(), "1, 4", "tfl_lu", "adult", "PEAK", "1250", NOW.plusSeconds(2)
        );

        assertTrue(update.accepted());
        AdminFareDataDraftFareTableEntry updated = service.draftFareTableEntry(draft.draftId(), created.rowKey()).orElseThrow();
        assertEquals("1250", updated.amountPenceText());

        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> delete = service.deleteFareTableEntry(
                draft.draftId(), created.rowKey(), NOW.plusSeconds(3)
        );

        assertTrue(delete.accepted());
        assertTrue(service.draftFareTableEntry(draft.draftId(), created.rowKey()).isEmpty());
    }

    @Test
    void rejectsInvalidFareTableEntryWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare table edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> result = service.upsertFareTableEntry(
                draft.draftId(), "original-row", "0", "missing-scale", "", "UNKNOWN", "-1", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("original-row", result.preservedFormValues().value("rowKey"));
        assertEquals("0", result.preservedFormValues().value("zones"));
        assertEquals("missing-scale", result.preservedFormValues().value("fareScaleId"));
        assertEquals("", result.preservedFormValues().value("discount"));
        assertEquals("UNKNOWN", result.preservedFormValues().value("peakStatus"));
        assertEquals("-1", result.preservedFormValues().value("amountPence"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("zones")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("fareScaleId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("discount")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("peakStatus")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("amountPence")));
    }

    @Test
    void createsUpdatesAndDeletesDraftStationPairFares() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station-pair fare edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStationPairFare> create = service.upsertStationPairFare(
                draft.draftId(), "", "B-A-special", "B", "A", "special", "PEAK", "575",
                NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        AdminFareDataDraftStationPairFare created = create.value().orElseThrow();
        assertEquals("B-A-special", created.fareId());
        assertEquals("575", created.amountPenceText());

        AdminSubmissionResult<AdminFareDataDraftStationPairFare> update = service.upsertStationPairFare(
                draft.draftId(), created.rowKey(), "B-A-special-renamed", "B", "A", "special",
                "PEAK", "600", NOW.plusSeconds(2)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        AdminFareDataDraftStationPairFare updated = service.draftStationPairFare(
                draft.draftId(), created.rowKey()
        ).orElseThrow();
        assertEquals("B-A-special-renamed", updated.fareId());
        assertEquals("600", updated.amountPenceText());

        assertTrue(service.deleteStationPairFare(
                draft.draftId(), created.rowKey(), NOW.plusSeconds(3)
        ).accepted());
        assertTrue(service.draftStationPairFare(draft.draftId(), created.rowKey()).isEmpty());
    }

    @Test
    void rejectsInvalidStationPairFareWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Station-pair fare edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftStationPairFare> result = service.upsertStationPairFare(
                draft.draftId(), "old-row", "fare <one>", "missing-origin", "missing-destination", "",
                "UNKNOWN", "-1", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("old-row", result.preservedFormValues().value("rowKey"));
        assertEquals("fare <one>", result.preservedFormValues().value("fareId"));
        assertEquals("missing-origin", result.preservedFormValues().value("originStationId"));
        assertEquals("missing-destination", result.preservedFormValues().value("destinationStationId"));
        assertEquals("UNKNOWN", result.preservedFormValues().value("peakStatus"));
        assertEquals("-1", result.preservedFormValues().value("amountPence"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("originStationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("destinationStationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("discount")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("peakStatus")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("amountPence")));
    }

    @Test
    void editsSurfaceFarePolicyAndBusTramRowsTogether() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Surface fares", NOW);

        AdminFareDataDraftSurfaceFarePolicy initial = service.draftSurfaceFarePolicy(draft.draftId());
        assertEquals(3720, initial.hopperWindowSeconds());
        assertEquals(ZoneSet.fromNumbers(3, 4, 5, 6), initial.tramEligibleTravelcardZones());
        assertEquals(2, initial.fares().size());

        AdminFareDataDraftBusTramFare busAdult = initial.fares().stream()
                .filter(fare -> fare.mode() == TransportMode.BUS && fare.discount().equals("adult"))
                .findFirst()
                .orElseThrow();
        AdminSubmissionResult<AdminFareDataDraftBusTramFare> update = service.upsertBusTramFare(
                draft.draftId(), busAdult.rowKey(), "BUS", "adult", "200", NOW.plusSeconds(1)
        );
        AdminSubmissionResult<AdminFareDataDraftBusTramFare> create = service.upsertBusTramFare(
                draft.draftId(), "", "TRAM", "child", "90", NOW.plusSeconds(2)
        );
        AdminSubmissionResult<AdminFareDataDraftSurfaceFarePolicy> policy = service.updateSurfaceFarePolicy(
                draft.draftId(), "120", "2, 4-5", NOW.plusSeconds(3)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        assertTrue(create.accepted(), () -> create.messages().toString());
        assertTrue(policy.accepted(), () -> policy.messages().toString());
        assertEquals("200", service.draftBusTramFare(draft.draftId(), busAdult.rowKey())
                .orElseThrow().amountPenceText());
        assertEquals(120, service.draftSurfaceFarePolicy(draft.draftId()).hopperWindowSeconds());
        assertEquals(
                ZoneSet.fromNumbers(2, 4, 5),
                service.draftSurfaceFarePolicy(draft.draftId()).tramEligibleTravelcardZones()
        );
        assertTrue(service.validateDraft(draft.draftId()).isEmpty());

        assertTrue(service.deleteBusTramFare(
                draft.draftId(), create.value().orElseThrow().rowKey(), NOW.plusSeconds(4)
        ).accepted());
        assertTrue(service.draftBusTramFare(
                draft.draftId(), create.value().orElseThrow().rowKey()
        ).isEmpty());
    }

    @Test
    void rejectsInvalidSurfaceFareValuesAndRuntimeKeyCollisionWithPreservedInputs() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Surface fares", NOW);

        AdminSubmissionResult<AdminFareDataDraftBusTramFare> invalidFare = service.upsertBusTramFare(
                draft.draftId(), "old-row", "RAIL", "", "-1", NOW.plusSeconds(1)
        );
        AdminSubmissionResult<AdminFareDataDraftSurfaceFarePolicy> invalidPolicy = service.updateSurfaceFarePolicy(
                draft.draftId(), "-60", "0, north", NOW.plusSeconds(2)
        );

        assertFalse(invalidFare.accepted());
        assertEquals("old-row", invalidFare.preservedFormValues().value("rowKey"));
        assertEquals("RAIL", invalidFare.preservedFormValues().value("mode"));
        assertEquals("-1", invalidFare.preservedFormValues().value("amountPence"));
        assertTrue(invalidFare.messages().stream().anyMatch(message -> message.path().equals("mode")));
        assertTrue(invalidFare.messages().stream().anyMatch(message -> message.path().equals("discount")));
        assertTrue(invalidFare.messages().stream().anyMatch(message -> message.path().equals("amountPence")));
        assertFalse(invalidPolicy.accepted());
        assertEquals("-60", invalidPolicy.preservedFormValues().value("hopperWindowSeconds"));
        assertEquals("0, north", invalidPolicy.preservedFormValues().value("tramEligibleTravelcardZones"));
        assertTrue(invalidPolicy.messages().stream()
                .anyMatch(message -> message.path().equals("hopperWindowSeconds")));
        assertTrue(invalidPolicy.messages().stream()
                .anyMatch(message -> message.path().equals("tramEligibleTravelcardZones")));

        List<AdminFareDataDraftBusTramFare> rows = service.draftBusTramFares(draft.draftId());
        AdminFareDataDraftBusTramFare tramAdult = rows.stream()
                .filter(fare -> fare.mode() == TransportMode.TRAM)
                .findFirst()
                .orElseThrow();
        AdminSubmissionResult<AdminFareDataDraftBusTramFare> collision = service.upsertBusTramFare(
                draft.draftId(), tramAdult.rowKey(), "BUS", "adult", "190", NOW.plusSeconds(3)
        );

        assertFalse(collision.accepted());
        assertTrue(collision.messages().stream()
                .anyMatch(message -> message.message().contains("duplicate bus/tram fare key")));
        assertEquals(2, service.draftBusTramFares(draft.draftId()).size());
        assertEquals(3720, service.draftSurfaceFarePolicy(draft.draftId()).hopperWindowSeconds());
    }

    @Test
    void editsMjtTimingPolicyWithoutReplacingExtraChunkRules() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "MJT policy", NOW);
        int extraChunkRules = service.draft(draft.draftId()).orElseThrow().snapshotCopy()
                .getAsJsonObject("maximumJourneyTimePolicy").getAsJsonArray("extraChunks").size();

        var result = service.updateMjtPolicy(
                draft.draftId(), "MINECRAFT_SHORT", "30", "60", "1.05", "1.1", "10", "0",
                false, true, "EXPLICIT_OVERRIDE_REQUIRED", "120", NOW.plusSeconds(1)
        );

        assertTrue(result.accepted(), () -> result.messages().toString());
        assertEquals("MINECRAFT_SHORT", service.draftMjtPolicy(draft.draftId()).profile());
        assertEquals(30, service.draftMjtPolicy(draft.draftId()).baseChunkSeconds());
        assertFalse(service.draftMjtPolicy(draft.draftId()).useHighestReasonableRouteChunkCount());
        assertEquals(extraChunkRules, service.draft(draft.draftId()).orElseThrow().snapshotCopy()
                .getAsJsonObject("maximumJourneyTimePolicy").getAsJsonArray("extraChunks").size());
        assertTrue(service.validateDraft(draft.draftId()).isEmpty());
    }

    @Test
    void rejectsInvalidMjtTimingPolicyAndPreservesEverySubmittedValue() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "MJT policy", NOW);

        var result = service.updateMjtPolicy(
                draft.draftId(), "", "0", "-1", "0.5", "not-a-number", "0", "-2",
                false, false, "", "-3", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("0", result.preservedFormValues().value("baseChunkSeconds"));
        assertEquals("0.5", result.preservedFormValues().value("weekdayEveningSaturdayMultiplier"));
        assertEquals("not-a-number", result.preservedFormValues().value("sundayPublicHolidayMultiplier"));
        assertEquals("-2", result.preservedFormValues().value("dualZonedStationExtraChunks"));
        assertEquals("-3", result.preservedFormValues().value("minimumAllowanceSeconds"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("profile")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("baseChunkSeconds")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("beyondZoneNineStrategy")));
        assertEquals(600, service.draftMjtPolicy(draft.draftId()).baseChunkSeconds());
    }

    @Test
    void editsRouteGenerationPolicyWithoutReplacingTransportNetworkData() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route policy", NOW);
        com.google.gson.JsonObject originalNetwork = draft.snapshotCopy().getAsJsonObject("transportNetwork");
        int nodes = originalNetwork.getAsJsonArray("nodes").size();
        int serviceEdges = originalNetwork.getAsJsonArray("serviceEdges").size();
        int transferEdges = originalNetwork.getAsJsonArray("transferEdges").size();
        int osiLinks = originalNetwork.getAsJsonArray("osiLinks").size();

        AdminSubmissionResult<AdminFareDataDraftRouteGenerationPolicy> result =
                service.updateRouteGenerationPolicy(
                        draft.draftId(), "LOWEST_WEIGHT", "BOUNDED_K_SHORTEST", "CONFIGURED_BOUNDS",
                        "5", "1.25", "2", "1", false, false, NOW.plusSeconds(1)
                );

        assertTrue(result.accepted(), () -> result.messages().toString());
        AdminFareDataDraftRouteGenerationPolicy policy = service.draftRouteGenerationPolicy(draft.draftId());
        assertEquals(5, policy.maxAlternatives());
        assertEquals(1.25, policy.maxWeightRatioToDefault());
        assertEquals(2, policy.maxAdditionalTransfers());
        assertEquals(1, policy.maxOsiLinks());
        assertFalse(policy.requireObservableEvidenceForAlternativeFare());
        assertFalse(policy.collapseEquivalentFareCandidates());
        com.google.gson.JsonObject editedNetwork = service.draft(draft.draftId()).orElseThrow()
                .snapshotCopy().getAsJsonObject("transportNetwork");
        assertEquals(nodes, editedNetwork.getAsJsonArray("nodes").size());
        assertEquals(serviceEdges, editedNetwork.getAsJsonArray("serviceEdges").size());
        assertEquals(transferEdges, editedNetwork.getAsJsonArray("transferEdges").size());
        assertEquals(osiLinks, editedNetwork.getAsJsonArray("osiLinks").size());
    }

    @Test
    void rejectsUnsupportedOrInvalidRouteGenerationPolicyWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route policy", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteGenerationPolicy> result =
                service.updateRouteGenerationPolicy(
                        draft.draftId(), "UNKNOWN", "OTHER", "UNBOUNDED",
                        "-1", "NaN", "bad", "-2", false, true, NOW.plusSeconds(1)
                );

        assertFalse(result.accepted());
        assertEquals("UNKNOWN", result.preservedFormValues().value("defaultPathStrategy"));
        assertEquals("NaN", result.preservedFormValues().value("maxWeightRatioToDefault"));
        assertTrue(result.preservedFormValues().checkedFields().contains("collapseEquivalentFareCandidates"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("defaultPathStrategy")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("maxAlternatives")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("maxWeightRatioToDefault")));
        assertEquals(8, service.draftRouteGenerationPolicy(draft.draftId()).maxAlternatives());
    }

    @Test
    void readsCreatesAndDeletesDraftPublicHolidays() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Public holiday edits", NOW);

        assertEquals(List.of("2026-12-25"), service.draftPublicHolidays(draft.draftId()).stream()
                .map(AdminFareDataDraftPublicHoliday::dateText)
                .toList());

        AdminSubmissionResult<AdminFareDataDraftPublicHoliday> create = service.addPublicHoliday(
                draft.draftId(), "2026-01-01", NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertEquals(List.of("2026-01-01", "2026-12-25"), service.draftPublicHolidays(draft.draftId()).stream()
                .map(AdminFareDataDraftPublicHoliday::dateText)
                .toList());
        assertTrue(service.validateDraft(draft.draftId()).isEmpty());

        AdminSubmissionResult<AdminFareDataDraftPublicHoliday> delete = service.deletePublicHoliday(
                draft.draftId(), "2026-01-01", NOW.plusSeconds(2)
        );

        assertTrue(delete.accepted(), () -> delete.messages().toString());
        assertTrue(service.draftPublicHoliday(draft.draftId(), "2026-01-01").isEmpty());
        assertTrue(service.draftPublicHoliday(draft.draftId(), "2026-12-25").isPresent());
    }

    @Test
    void rejectsInvalidAndDuplicatePublicHolidayDatesWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Public holiday edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftPublicHoliday> malformed = service.addPublicHoliday(
                draft.draftId(), "25/12/2026", NOW.plusSeconds(1)
        );
        AdminSubmissionResult<AdminFareDataDraftPublicHoliday> duplicate = service.addPublicHoliday(
                draft.draftId(), "2026-12-25", NOW.plusSeconds(2)
        );

        assertFalse(malformed.accepted());
        assertEquals("25/12/2026", malformed.preservedFormValues().value("date"));
        assertTrue(malformed.messages().stream().anyMatch(message -> message.path().equals("date")));
        assertFalse(duplicate.accepted());
        assertEquals("2026-12-25", duplicate.preservedFormValues().value("date"));
        assertTrue(duplicate.messages().stream().anyMatch(message -> message.path().equals("date")));
        assertEquals(1, service.draftPublicHolidays(draft.draftId()).size());
    }

    @Test
    void createsReplacesAndDeletesMjtOverrideByNaturalKey() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "MJT overrides", NOW);

        var create = service.upsertMjtOverride(
                draft.draftId(), "A", "B", "WEEKDAY_DAYTIME", "120", "Minecraft timing", NOW.plusSeconds(1));
        var replace = service.upsertMjtOverride(
                draft.draftId(), "A", "B", "WEEKDAY_DAYTIME", "180", "Revised", NOW.plusSeconds(2));

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertTrue(replace.accepted(), () -> replace.messages().toString());
        assertEquals(1, service.draftMjtOverrides(draft.draftId()).size());
        assertEquals(180, service.draftMjtOverrides(draft.draftId()).get(0).durationSeconds());
        assertEquals("Revised", service.draftMjtOverrides(draft.draftId()).get(0).reason());
        assertTrue(service.validateDraft(draft.draftId()).isEmpty());

        assertTrue(service.deleteMjtOverride(
                draft.draftId(), replace.value().orElseThrow().rowKey(), NOW.plusSeconds(3)).accepted());
        assertTrue(service.draftMjtOverrides(draft.draftId()).isEmpty());
    }

    @Test
    void rejectsInvalidMjtOverrideWithPreservedValuesAndNoMutation() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "MJT overrides", NOW);

        var result = service.upsertMjtOverride(
                draft.draftId(), "missing <origin>", "missing destination", "UNKNOWN", "-1", "reason <one>",
                NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertEquals("missing <origin>", result.preservedFormValues().value("originStationId"));
        assertEquals("missing destination", result.preservedFormValues().value("destinationStationId"));
        assertEquals("UNKNOWN", result.preservedFormValues().value("timeCategory"));
        assertEquals("-1", result.preservedFormValues().value("durationSeconds"));
        assertEquals("reason <one>", result.preservedFormValues().value("reason"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("originStationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("timeCategory")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("durationSeconds")));
        assertTrue(service.draftMjtOverrides(draft.draftId()).isEmpty());
    }

    @Test
    void createsReplacesAndDeletesMjtExtraChunksWithoutChangingOtherMjtData() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "MJT extra chunks", NOW);
        long baseChunkSeconds = service.draftMjtPolicy(draft.draftId()).baseChunkSeconds();
        int overrideCount = service.draftMjtOverrides(draft.draftId()).size();

        var create = service.upsertMjtExtraChunks(
                draft.draftId(), "A", "B", "2", "Long interchange", NOW.plusSeconds(1));
        var replace = service.upsertMjtExtraChunks(
                draft.draftId(), "A", "B", "3", "Revised", NOW.plusSeconds(2));

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertTrue(replace.accepted(), () -> replace.messages().toString());
        assertEquals(1, service.draftMjtExtraChunks(draft.draftId()).size());
        assertEquals(3, service.draftMjtExtraChunks(draft.draftId()).get(0).chunks());
        assertEquals(baseChunkSeconds, service.draftMjtPolicy(draft.draftId()).baseChunkSeconds());
        assertEquals(overrideCount, service.draftMjtOverrides(draft.draftId()).size());
        assertTrue(service.validateDraft(draft.draftId()).isEmpty());

        assertTrue(service.deleteMjtExtraChunks(
                draft.draftId(), replace.value().orElseThrow().rowKey(), NOW.plusSeconds(3)).accepted());
        assertTrue(service.draftMjtExtraChunks(draft.draftId()).isEmpty());
    }

    @Test
    void rejectsInvalidMjtExtraChunksWithPreservedValuesAndNoMutation() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "MJT extra chunks", NOW);

        var result = service.upsertMjtExtraChunks(
                draft.draftId(), "missing <origin>", "missing destination", "-1", "reason <one>",
                NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertEquals("missing <origin>", result.preservedFormValues().value("originStationId"));
        assertEquals("missing destination", result.preservedFormValues().value("destinationStationId"));
        assertEquals("-1", result.preservedFormValues().value("chunks"));
        assertEquals("reason <one>", result.preservedFormValues().value("reason"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("originStationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("destinationStationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("chunks")));
        assertTrue(service.draftMjtExtraChunks(draft.draftId()).isEmpty());
    }

    @Test
    void createsUpdatesAndDeletesDraftEntryChargesInTheirExplicitArray() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Entry charge edits", NOW);
        int untouchedNoEntryExitCount = service.draftNoEntryExitCharges(draft.draftId()).size();

        AdminSubmissionResult<AdminFareDataDraftStationCharge> create = service.upsertEntryCharge(
                draft.draftId(), "", "B", "special", "PEAK", "850", "175", NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        AdminFareDataDraftStationCharge created = create.value().orElseThrow();
        assertEquals("850", created.chargePenceText());
        assertEquals("175", created.thresholdPenceText());
        assertEquals(untouchedNoEntryExitCount, service.draftNoEntryExitCharges(draft.draftId()).size());

        AdminSubmissionResult<AdminFareDataDraftStationCharge> update = service.upsertEntryCharge(
                draft.draftId(), created.rowKey(), "B", "visitor", "OFF_PEAK", "900", "200",
                NOW.plusSeconds(2)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        assertTrue(service.draftEntryCharge(draft.draftId(), created.rowKey()).isEmpty());
        AdminFareDataDraftStationCharge updated = update.value().orElseThrow();
        assertEquals("visitor", updated.discount());
        com.google.gson.JsonObject stored = service.draft(draft.draftId()).orElseThrow().snapshotCopy()
                .getAsJsonArray("entryCharges").asList().stream()
                .map(com.google.gson.JsonElement::getAsJsonObject)
                .filter(row -> row.get("discount").getAsString().equals("visitor"))
                .findFirst().orElseThrow();
        assertEquals(900L, stored.get("chargePence").getAsLong());
        assertEquals(200L, stored.get("thresholdPence").getAsLong());

        assertTrue(service.deleteEntryCharge(
                draft.draftId(), updated.rowKey(), NOW.plusSeconds(3)
        ).accepted());
        assertTrue(service.draftEntryCharge(draft.draftId(), updated.rowKey()).isEmpty());
    }

    @Test
    void createsAndDeletesNoEntryExitChargeWithSignedThreshold() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "No-entry edits", NOW);
        int untouchedEntryCount = service.draftEntryCharges(draft.draftId()).size();

        AdminSubmissionResult<AdminFareDataDraftStationCharge> create = service.upsertNoEntryExitCharge(
                draft.draftId(), "", "B", "special", "OFF_PEAK", "625", "-250", NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        AdminFareDataDraftStationCharge created = create.value().orElseThrow();
        assertEquals("-250", created.thresholdPenceText());
        assertEquals(untouchedEntryCount, service.draftEntryCharges(draft.draftId()).size());
        assertEquals(-250L, service.draft(draft.draftId()).orElseThrow().snapshotCopy()
                .getAsJsonArray("noEntryExitCharges").asList().stream()
                .map(com.google.gson.JsonElement::getAsJsonObject)
                .filter(row -> row.get("discount").getAsString().equals("special"))
                .findFirst().orElseThrow().get("thresholdPence").getAsLong());

        assertTrue(service.deleteNoEntryExitCharge(
                draft.draftId(), created.rowKey(), NOW.plusSeconds(2)
        ).accepted());
        assertTrue(service.draftNoEntryExitCharge(draft.draftId(), created.rowKey()).isEmpty());
    }

    @Test
    void readsAndNormalisesCodecSupportedLegacyStationChargeRows() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithLegacyStationCharges());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Legacy charge edits", NOW);

        AdminFareDataDraftStationCharge legacy = service.draftEntryCharges(draft.draftId()).get(0);
        assertEquals(legacy.chargePenceText(), legacy.thresholdPenceText());

        AdminSubmissionResult<AdminFareDataDraftStationCharge> update = service.upsertEntryCharge(
                draft.draftId(), legacy.rowKey(), legacy.stationId(), legacy.discount(), legacy.peakStatus().name(),
                "710", "205", NOW.plusSeconds(1)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        com.google.gson.JsonObject stored = service.draft(draft.draftId()).orElseThrow().snapshotCopy()
                .getAsJsonArray("entryCharges").asList().stream()
                .map(com.google.gson.JsonElement::getAsJsonObject)
                .filter(row -> row.get("station").getAsString().equals(legacy.stationId())
                        && row.get("discount").getAsString().equals(legacy.discount())
                        && row.get("peakStatus").getAsString().equals(legacy.peakStatus().name()))
                .findFirst().orElseThrow();
        assertFalse(stored.has("amountPence"));
        assertEquals(710L, stored.get("chargePence").getAsLong());
        assertEquals(205L, stored.get("thresholdPence").getAsLong());
    }

    @Test
    void rejectsInvalidStationChargeWithPreservedValuesAndNoMutation() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Charge edits", NOW);
        int originalCount = service.draftEntryCharges(draft.draftId()).size();

        AdminSubmissionResult<AdminFareDataDraftStationCharge> result = service.upsertEntryCharge(
                draft.draftId(), "old-row", "missing <station>", "", "UNKNOWN", "-1", "not-pence",
                NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("old-row", result.preservedFormValues().value("rowKey"));
        assertEquals("missing <station>", result.preservedFormValues().value("stationId"));
        assertEquals("", result.preservedFormValues().value("discount"));
        assertEquals("UNKNOWN", result.preservedFormValues().value("peakStatus"));
        assertEquals("-1", result.preservedFormValues().value("chargePence"));
        assertEquals("not-pence", result.preservedFormValues().value("thresholdPence"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("stationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("discount")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("peakStatus")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("chargePence")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("thresholdPence")));
        assertEquals(originalCount, service.draftEntryCharges(draft.draftId()).size());
    }

    @Test
    void readsUpdatesCreatesAndDeletesDraftRoutePricing() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRoutePricingReference());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route pricing edits", NOW);

        AdminFareDataDraftRoutePricing existing = service.draftRoutePricing(draft.draftId()).get(0);
        assertEquals("FARE_TABLE_REFERENCE", existing.pricingType());
        assertEquals("1, 2, 3", existing.zonesText());
        assertEquals("tfl_lu", existing.fareScaleId());

        AdminSubmissionResult<AdminFareDataDraftRoutePricing> update = service.upsertRoutePricing(
                draft.draftId(), existing.rowKey(), "A-B-rule-resolved", "adult", "OFF_PEAK",
                "FIXED_AMOUNT_OVERRIDE", "ignored-scale", "not-zones", "425", "MANUAL_OVERRIDE",
                NOW.plusSeconds(1)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        AdminFareDataDraftRoutePricing updated = service.draftRoutePricing(
                draft.draftId(), existing.rowKey()
        ).orElseThrow();
        assertEquals("425", updated.amountPenceText());
        assertEquals("", updated.fareScaleId());
        assertEquals("", updated.zonesText());

        AdminSubmissionResult<AdminFareDataDraftRoutePricing> create = service.upsertRoutePricing(
                draft.draftId(), "", "A-B-rule-resolved", "adult", "PEAK",
                "FARE_TABLE_REFERENCE", "tfl_lu", "1, 2, 3", "ignored", "ROUTE_TABLE",
                NOW.plusSeconds(2)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        assertEquals(2, service.draftRoutePricing(draft.draftId()).size());
        assertTrue(service.deleteRoutePricing(
                draft.draftId(), create.value().orElseThrow().rowKey(), NOW.plusSeconds(3)
        ).accepted());
        assertEquals(1, service.draftRoutePricing(draft.draftId()).size());
    }

    @Test
    void rejectsInvalidRoutePricingWithAllPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route pricing edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRoutePricing> result = service.upsertRoutePricing(
                draft.draftId(), "old-row", "missing-candidate", "", "UNKNOWN", "UNKNOWN_TYPE",
                "missing-scale", "not-zones", "not-money", "source <one>", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("old-row", result.preservedFormValues().value("rowKey"));
        assertEquals("missing-candidate", result.preservedFormValues().value("candidateId"));
        assertEquals("UNKNOWN_TYPE", result.preservedFormValues().value("pricingType"));
        assertEquals("not-zones", result.preservedFormValues().value("zones"));
        assertEquals("not-money", result.preservedFormValues().value("amountPence"));
        assertEquals("source <one>", result.preservedFormValues().value("fareSource"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("candidateId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("discount")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("peakStatus")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("pricingType")));
    }

    @Test
    void rejectsRoutePricingWhenCanonicalFareTableKeyIsMissing() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route pricing edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRoutePricing> result = service.upsertRoutePricing(
                draft.draftId(), "", "A-B-rule-resolved", "adult", "PEAK",
                "FARE_TABLE_REFERENCE", "tfl_lu", "8, 9", "", "ROUTE_TABLE", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertTrue(result.messages().stream()
                .anyMatch(message -> message.message().contains("route pricing references missing fare table key")));
        assertTrue(service.draftRoutePricing(draft.draftId()).isEmpty());
    }

    @Test
    void rejectsFareTableEntryDeletionWhenRoutePricingWouldBreak() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRoutePricingReference());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Fare table edits", NOW);
        AdminFareDataDraftFareTableEntry target = service.draftFareTableEntries(draft.draftId()).stream()
                .filter(entry -> entry.zonesText().equals("1, 2, 3"))
                .filter(entry -> entry.fareScaleId().equals("tfl_lu"))
                .filter(entry -> entry.discount().equals("adult"))
                .filter(entry -> entry.peakStatus().name().equals("OFF_PEAK"))
                .findFirst()
                .orElseThrow();

        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> result =
                service.deleteFareTableEntry(draft.draftId(), target.rowKey(), NOW.plusSeconds(1));

        assertFalse(result.accepted());
        assertTrue(result.messages().stream().anyMatch(message -> message.message().contains("route pricing references missing fare table key")));
        assertTrue(service.draftFareTableEntry(draft.draftId(), target.rowKey()).isPresent());
    }

    @Test
    void createsUpdatesAndDeletesDraftRouteDescriptions() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route description edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteDescription> create = service.upsertRouteDescription(
                draft.draftId(), "", "route-one", "op", "Route <one>", true, "5", NOW.plusSeconds(1)
        );

        assertTrue(create.accepted());
        AdminFareDataDraftRouteDescription created = service.draftRouteDescription(draft.draftId(), "route-one").orElseThrow();
        assertEquals("Route <one>", created.description());
        assertEquals(5, created.displayPriority().orElseThrow());
        assertTrue(created.defaultRoute());

        AdminSubmissionResult<AdminFareDataDraftRouteDescription> update = service.upsertRouteDescription(
                draft.draftId(), "route-one", "route-two", "", "Route two", false, "", NOW.plusSeconds(2)
        );

        assertTrue(update.accepted());
        assertTrue(service.draftRouteDescription(draft.draftId(), "route-one").isEmpty());
        AdminFareDataDraftRouteDescription updated = service.draftRouteDescription(draft.draftId(), "route-two").orElseThrow();
        assertEquals("Route two", updated.description());
        assertTrue(updated.displayPriority().isEmpty());
        assertFalse(updated.defaultRoute());

        AdminSubmissionResult<AdminFareDataDraftRouteDescription> delete =
                service.deleteRouteDescription(draft.draftId(), "route-two", NOW.plusSeconds(3));

        assertTrue(delete.accepted());
        assertTrue(service.draftRouteDescription(draft.draftId(), "route-two").isEmpty());
    }

    @Test
    void rejectsInvalidRouteDescriptionWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route description edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteDescription> result = service.upsertRouteDescription(
                draft.draftId(), "old-route", "", "op", "Route one", true, "-1", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("old-route", result.preservedFormValues().value("originalRouteId"));
        assertEquals("", result.preservedFormValues().value("routeId"));
        assertEquals("op", result.preservedFormValues().value("operatorCode"));
        assertEquals("Route one", result.preservedFormValues().value("description"));
        assertEquals("-1", result.preservedFormValues().value("displayPriority"));
        assertEquals("checked", result.preservedFormValues().checkedAttribute("defaultRoute", false));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("routeId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("displayPriority")));
    }

    @Test
    void rejectsRouteDescriptionRenameWhenCandidateWouldReferenceUnknownRoute() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route description edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteDescription> result = service.upsertRouteDescription(
                draft.draftId(), "A-B-rule-route", "renamed-route", "test", "Renamed route", true, "", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertTrue(result.messages().stream()
                .anyMatch(message -> message.message().contains("fare route candidate references unknown route id: A-B-rule-route")));
        assertTrue(service.draftRouteDescription(draft.draftId(), "A-B-rule-route").isPresent());
    }

    @Test
    void createsUpdatesAndDeletesDraftRouteCandidates() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route candidate edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> create = service.upsertRouteCandidate(
                draft.draftId(), "", "B-A-default", "B", "A", "A-B-rule-route", "DEFAULT",
                "B to A", "1-3", "3, 2, 1", "1", "3", "tfl_lu", "", "path:B-A", "", "MANUAL",
                "", "",
                NOW.plusSeconds(1)
        );

        assertTrue(create.accepted(), () -> create.messages().toString());
        AdminFareDataDraftRouteCandidate created = service.draftRouteCandidate(draft.draftId(), "B-A-default").orElseThrow();
        assertEquals(List.of(3, 2, 1), created.zoneSequence());
        assertEquals(1, created.lowZone().orElseThrow());
        assertEquals("MANUAL", created.source());

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> update = service.upsertRouteCandidate(
                draft.draftId(), "B-A-default", "B-A-manual", "B", "A", "A-B-rule-route", "DEFAULT",
                "Return route", "1, 2, 3", "", "", "", "tfl_lu", "special", "path:B-A-manual",
                "", "OPERATOR_TABLE", "", "", NOW.plusSeconds(2)
        );

        assertTrue(update.accepted(), () -> update.messages().toString());
        assertTrue(service.draftRouteCandidate(draft.draftId(), "B-A-default").isEmpty());
        AdminFareDataDraftRouteCandidate updated = service.draftRouteCandidate(draft.draftId(), "B-A-manual").orElseThrow();
        assertEquals(List.of("special"), updated.tariffAttributes());
        assertTrue(updated.lowZone().isEmpty());

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> delete =
                service.deleteRouteCandidate(draft.draftId(), "B-A-manual", NOW.plusSeconds(3));

        assertTrue(delete.accepted(), () -> delete.messages().toString());
        assertTrue(service.draftRouteCandidate(draft.draftId(), "B-A-manual").isEmpty());
    }

    @Test
    void createsAlternativeCandidateForExistingPairWithAtomicInitialEvidence() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Alternative candidate", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> missingEnRoute = service.upsertRouteCandidate(
                draft.draftId(), "", "A-B-alternative", "A", "B", "A-B-rule-route", "ALTERNATIVE",
                "Alternative route", "1-3", "1, 2, 3", "1", "3", "tfl_lu", "", "path:A-B-alt",
                "", "MANUAL", "A", "OSI", NOW.plusSeconds(1)
        );

        assertFalse(missingEnRoute.accepted());
        assertTrue(missingEnRoute.messages().stream()
                .anyMatch(message -> message.path().equals("enRouteStationIds")));
        assertEquals("", missingEnRoute.preservedFormValues().value("enRouteStationIds"));

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> missingEvidence = service.upsertRouteCandidate(
                draft.draftId(), "", "A-B-alternative", "A", "B", "A-B-rule-route", "ALTERNATIVE",
                "Alternative route", "1-3", "1, 2, 3", "1", "3", "tfl_lu", "", "path:A-B-alt",
                "A, B", "MANUAL", "", "", NOW.plusSeconds(2)
        );

        assertFalse(missingEvidence.accepted());
        assertTrue(missingEvidence.messages().stream()
                .anyMatch(message -> message.path().equals("initialEvidenceStationId")));
        assertTrue(missingEvidence.messages().stream()
                .anyMatch(message -> message.path().equals("initialEvidenceMethod")));
        assertEquals("ALTERNATIVE", missingEvidence.preservedFormValues().value("routingType"));

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> created = service.upsertRouteCandidate(
                draft.draftId(), "", "A-B-alternative", "A", "B", "A-B-rule-route", "ALTERNATIVE",
                "Alternative route", "1-3", "1, 2, 3", "1", "3", "tfl_lu", "", "path:A-B-alt",
                "A, B", "MANUAL", "A", "OSI", NOW.plusSeconds(3)
        );

        assertTrue(created.accepted(), () -> created.messages().toString());
        assertEquals(List.of("A", "B"), created.value().orElseThrow().enRouteStationIds());
        assertEquals(1, created.value().orElseThrow().evidenceRequirementGroupCount());
        AdminFareDataDraftRouteEvidenceGroup initialGroup = service.draftRouteEvidenceGroup(
                draft.draftId(), "A-B-alternative", 0
        ).orElseThrow();
        assertEquals("initial-evidence", initialGroup.groupId());
        assertEquals("A", initialGroup.requirements().get(0).stationId());
        assertEquals(List.of("OSI"), initialGroup.requirements().get(0).methods());
        assertEquals(2, service.draftRouteCandidates(draft.draftId()).size());
    }

    @Test
    void rejectsInvalidRouteCandidateWithPreservedValues() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRuleResolvedCandidate());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route candidate edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> result = service.upsertRouteCandidate(
                draft.draftId(), "old-candidate", "", "A", "B", "A-B-rule-route", "UNKNOWN",
                "Via <somewhere>", "3-1", "1, nope", "0", "-2", "unknown-scale", "one & two",
                "path:<bad>", "A, B", "UNKNOWN", "", "", NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("old-candidate", result.preservedFormValues().value("originalCandidateId"));
        assertEquals("Via <somewhere>", result.preservedFormValues().value("description"));
        assertEquals("1, nope", result.preservedFormValues().value("zoneSequence"));
        assertEquals("path:<bad>", result.preservedFormValues().value("pathSignature"));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("candidateId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("routingType")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("zones")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("zoneSequence")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("lowZone")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("source")));
    }

    @Test
    void preservesRouteCandidateEvidenceAndMjtOverridesDuringScalarEdit() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithNestedCandidateData());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route candidate edits", NOW);

        AdminFareDataDraftRouteCandidate before = service.draftRouteCandidate(draft.draftId(), "A-B-rule-resolved").orElseThrow();
        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> result = service.upsertRouteCandidate(
                draft.draftId(), before.candidateId(), before.candidateId(), before.originStationId(),
                before.destinationStationId(), before.routeId(), before.routingType(), "Updated description",
                before.zonesText(), before.zoneSequenceText(), before.lowZoneText(), before.highZoneText(),
                before.fareScaleId(), before.tariffAttributesText(), before.pathSignature(), before.enRouteStationIdsText(), before.source(),
                "", "",
                NOW.plusSeconds(1)
        );

        assertTrue(result.accepted(), () -> result.messages().toString());
        com.google.gson.JsonObject savedCandidate = service.draft(draft.draftId()).orElseThrow()
                .snapshotCopy().getAsJsonArray("fareRouteCandidates").get(0).getAsJsonObject();
        assertEquals("evidence-one", savedCandidate.getAsJsonArray("evidenceRequirementGroups")
                .get(0).getAsJsonObject().get("id").getAsString());
        assertEquals(7200, savedCandidate.getAsJsonObject("mjtOverrideSecondsByTimeCategory")
                .get("WEEKDAY_DAYTIME").getAsInt());
        AdminFareDataDraftRouteCandidate after = service.draftRouteCandidate(
                draft.draftId(), "A-B-rule-resolved"
        ).orElseThrow();
        assertEquals(1, after.evidenceRequirementGroupCount());
        assertEquals(1, after.mjtOverrideCount());
    }

    @Test
    void rejectsRouteCandidateRenameAndDeleteWhenRoutePricingReferencesIt() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithRoutePricingReference());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route candidate edits", NOW);
        AdminFareDataDraftRouteCandidate candidate = service.draftRouteCandidate(
                draft.draftId(), "A-B-rule-resolved"
        ).orElseThrow();

        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> rename = service.upsertRouteCandidate(
                draft.draftId(), candidate.candidateId(), "renamed-candidate", candidate.originStationId(),
                candidate.destinationStationId(), candidate.routeId(), candidate.routingType(), candidate.description(),
                candidate.zonesText(), candidate.zoneSequenceText(), candidate.lowZoneText(), candidate.highZoneText(),
                candidate.fareScaleId(), candidate.tariffAttributesText(), candidate.pathSignature(), candidate.enRouteStationIdsText(), candidate.source(),
                "", "",
                NOW.plusSeconds(1)
        );
        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> delete = service.deleteRouteCandidate(
                draft.draftId(), candidate.candidateId(), NOW.plusSeconds(2)
        );

        assertFalse(rename.accepted());
        assertFalse(delete.accepted());
        assertTrue(rename.messages().stream().anyMatch(message -> message.message().contains("route pricing references unknown candidate")));
        assertTrue(delete.messages().stream().anyMatch(message -> message.message().contains("route pricing references unknown candidate")));
        assertTrue(service.draftRouteCandidate(draft.draftId(), candidate.candidateId()).isPresent());
    }

    @Test
    void createsRenamesAndDeletesRouteEvidenceGroupsAndRequirements() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithNestedCandidateData());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route evidence edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> createGroup = service.createRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", "via-b", "B", true, false, true, false,
                NOW.plusSeconds(1)
        );
        assertTrue(createGroup.accepted(), () -> createGroup.messages().toString());
        assertEquals(List.of("OSI", "PINK_READER"), createGroup.value().orElseThrow().requirements().get(0).methods());

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> renameGroup = service.renameRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", 1, "via-b-renamed", NOW.plusSeconds(2)
        );
        assertTrue(renameGroup.accepted(), () -> renameGroup.messages().toString());
        assertEquals("via-b-renamed", service.draftRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", 1
        ).orElseThrow().groupId());

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> addRequirement =
                service.upsertRouteEvidenceRequirement(
                        draft.draftId(), "A-B-rule-resolved", 1, "", "", "A", false, true, false,
                        true, false, NOW.plusSeconds(3)
                );
        assertTrue(addRequirement.accepted(), () -> addRequirement.messages().toString());
        assertEquals("CONTINUATION_ENTRY_AS_OSI", addRequirement.value().orElseThrow().methods().get(0));

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> updateRequirement =
                service.upsertRouteEvidenceRequirement(
                        draft.draftId(), "A-B-rule-resolved", 1, "1", "1", "A", false, false, true,
                        false, false, NOW.plusSeconds(4)
                );
        assertTrue(updateRequirement.accepted(), () -> updateRequirement.messages().toString());
        assertFalse(updateRequirement.value().orElseThrow().required());
        assertFalse(updateRequirement.value().orElseThrow().pinkCountsForHigherFare());

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> deleteRequirement =
                service.deleteRouteEvidenceRequirement(
                        draft.draftId(), "A-B-rule-resolved", 1, 1, NOW.plusSeconds(5)
                );
        assertTrue(deleteRequirement.accepted(), () -> deleteRequirement.messages().toString());

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> deleteGroup = service.deleteRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", 1, NOW.plusSeconds(6)
        );
        assertTrue(deleteGroup.accepted(), () -> deleteGroup.messages().toString());
        assertEquals(1, service.draftRouteEvidenceGroups(draft.draftId(), "A-B-rule-resolved").size());
    }

    @Test
    void movesEditedRouteEvidenceRequirementBetweenGroupsWithoutOverwritingTarget() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithNestedCandidateData());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route evidence edits", NOW);
        assertTrue(service.createRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", "via-b", "B", true, false, false, false,
                NOW.plusSeconds(1)
        ).accepted());
        assertTrue(service.upsertRouteEvidenceRequirement(
                draft.draftId(), "A-B-rule-resolved", 1, "", "", "A", false, true, false,
                true, false, NOW.plusSeconds(2)
        ).accepted());

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> move =
                service.upsertRouteEvidenceRequirement(
                        draft.draftId(), "A-B-rule-resolved", 0, "1", "1", "A", false, false, true,
                        true, false, NOW.plusSeconds(3)
                );

        assertTrue(move.accepted(), () -> move.messages().toString());
        assertEquals(1, service.draftRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", 1
        ).orElseThrow().requirements().size());
        List<AdminFareDataDraftRouteEvidenceRequirement> targetRequirements = service.draftRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", 0
        ).orElseThrow().requirements();
        assertEquals(2, targetRequirements.size());
        assertEquals("A", targetRequirements.get(0).stationId());
        assertEquals(List.of("PINK_READER"), targetRequirements.get(1).methods());
    }

    @Test
    void rejectsInvalidRouteEvidenceGroupAndPreservesSubmission() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithNestedCandidateData());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route evidence edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> result = service.createRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", "group <one>", "", false, false, false, true,
                NOW.plusSeconds(1)
        );

        assertFalse(result.accepted());
        assertEquals("group <one>", result.preservedFormValues().value("groupId"));
        assertEquals("checked", result.preservedFormValues().checkedAttribute("groupPinkCountsForHigherFare", false));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("evidenceStationId")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("evidenceMethods")));
        assertTrue(result.messages().stream().anyMatch(message -> message.path().equals("groupPinkCountsForHigherFare")));
    }

    @Test
    void rejectsRemovalOfLastEffectiveEvidenceFromAlternativeCandidate() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithAlternativeEvidence());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route evidence edits", NOW);

        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> deleteRequirement =
                service.deleteRouteEvidenceRequirement(
                        draft.draftId(), "A-B-alternative", 0, 0, NOW.plusSeconds(1)
                );
        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> deleteGroup = service.deleteRouteEvidenceGroup(
                draft.draftId(), "A-B-alternative", 0, NOW.plusSeconds(2)
        );

        assertFalse(deleteRequirement.accepted());
        assertFalse(deleteGroup.accepted());
        assertTrue(deleteRequirement.messages().stream().anyMatch(message -> message.message().contains(
                "route evidence requirement group must contain at least one requirement"
        )));
        assertTrue(deleteGroup.messages().stream().anyMatch(message -> message.message().contains(
                "ALTERNATIVE candidate must specify at least one required evidence station"
        )));
        assertEquals(1, service.draftRouteEvidenceGroups(draft.draftId(), "A-B-alternative").size());
    }

    @Test
    void migratesLegacyEvidenceAndPreservesUnknownRequirementFields() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshotWithLegacyEvidence());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Route evidence edits", NOW);

        assertEquals("legacy-1", service.draftRouteEvidenceGroup(
                draft.draftId(), "A-B-rule-resolved", 0
        ).orElseThrow().groupId());
        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> update =
                service.upsertRouteEvidenceRequirement(
                        draft.draftId(), "A-B-rule-resolved", 0, "0", "0", "B", true, false, false,
                        true, false, NOW.plusSeconds(1)
                );

        assertTrue(update.accepted(), () -> update.messages().toString());
        com.google.gson.JsonObject candidate = service.draft(draft.draftId()).orElseThrow().snapshotCopy()
                .getAsJsonArray("fareRouteCandidates").get(0).getAsJsonObject();
        assertFalse(candidate.has("evidenceRequirements"));
        com.google.gson.JsonObject requirement = candidate.getAsJsonArray("evidenceRequirementGroups")
                .get(0).getAsJsonObject().getAsJsonArray("requirements").get(0).getAsJsonObject();
        assertEquals("keep", requirement.get("futureField").getAsString());
        assertEquals("B", requirement.get("station").getAsString());
    }

    @Test
    void editsServiceTransferAndPinkReaderNetworkDataWithReferenceChecks() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Network links", NOW);

        assertTrue(service.upsertServiceEdge(
                draft.draftId(), "A-B-extra", "A-lu", "B-lu", false, "lu",
                "1,2,3", "1,2,3", "5", "tfl_lu_allowed", true, NOW
        ).accepted());
        assertTrue(service.upsertTransferEdge(
                draft.draftId(), "A-transfer", "A interchange", "A-lu", "B-lu",
                false, false, "1", true, NOW
        ).accepted());
        assertTrue(service.upsertPinkReader(
                draft.draftId(), "A-pink", "A", "A", "A-transfer", true, NOW
        ).accepted());
        assertTrue(service.draftServiceEdges(draft.draftId()).stream().anyMatch(row -> row.edgeId().equals("A-B-extra")));
        assertTrue(service.draftTransferEdges(draft.draftId()).stream().anyMatch(row -> row.edgeId().equals("A-transfer")));
        assertTrue(service.draftPinkReaders(draft.draftId()).stream().anyMatch(row -> row.readerId().equals("A-pink")));

        assertFalse(service.upsertServiceEdge(
                draft.draftId(), "bad", "unknown", "B-lu", false, "lu",
                "1", "1", "1", "", true, NOW
        ).accepted());
        assertTrue(service.deleteNetworkLink(draft.draftId(), "pinkReaders", "A-pink", NOW).accepted());
        assertTrue(service.deleteNetworkLink(draft.draftId(), "transferEdges", "A-transfer", NOW).accepted());
        assertTrue(service.deleteNetworkLink(draft.draftId(), "serviceEdges", "A-B-extra", NOW).accepted());
    }

    @Test
    void editsOrdinaryAndDateOverrideCapApplicabilityRulesAtomically() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publishStrictAdminSubmission(adminSnapshot());
        AdminFareDataDraftService service = new AdminFareDataDraftService(fareDataDirectory, new RailwayClock());
        AdminFareDataDraft draft = service.createDraftFromSnapshot("2026-01-01", "Cap rules", NOW);

        assertTrue(service.upsertCapRule(
                draft.draftId(), "off_peak", "RAILWAY_DAY", true, "admin-weekday", "", "",
                "RAIL:CAP_HAS_ZONES, BUS:ANY, TRAM:ANY", "WEEKDAY_NON_PUBLIC_HOLIDAY",
                "09:30", "04:30_NEXT_DAY", "OFF_PEAK", "A", "", "configured rule", NOW
        ).accepted());
        assertTrue(service.upsertCapRule(
                draft.draftId(), "off_peak", "RAILWAY_DAY", true, "admin-special", "2026-12-31", "special day",
                "RAIL:CAP_HAS_ZONES", "ANY", "04:30", "04:30_NEXT_DAY", "ANY", "", "", "", NOW
        ).accepted());
        assertTrue(service.draftCapRules(draft.draftId()).stream().anyMatch(row -> row.ruleId().equals("admin-weekday")));
        assertTrue(service.draftCapRules(draft.draftId()).stream().anyMatch(row -> row.overrideDate().orElse("").equals("2026-12-31")));
        assertTrue(service.deleteCapConfiguration(draft.draftId(), "off_peak", "2026-12-31", "admin-special", false, NOW).accepted());
        assertTrue(service.deleteCapConfiguration(draft.draftId(), "off_peak", "", "admin-weekday", false, NOW).accepted());
    }

    private static String adminSnapshot() {
        com.google.gson.JsonObject object = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        object.remove("travelcardProducts");
        return object.toString();
    }

    private static String adminSnapshotWithLegacyStationCharges() {
        com.google.gson.JsonObject object = JsonParser.parseString(adminSnapshot()).getAsJsonObject();
        for (String arrayName : List.of("entryCharges", "noEntryExitCharges")) {
            for (com.google.gson.JsonElement element : object.getAsJsonArray(arrayName)) {
                com.google.gson.JsonObject row = element.getAsJsonObject();
                long amount = row.remove("chargePence").getAsLong();
                row.remove("thresholdPence");
                row.addProperty("amountPence", amount);
            }
        }
        return object.toString();
    }

    private static String adminSnapshotWithRuleResolvedCandidate() {
        com.google.gson.JsonObject object = JsonParser.parseString(adminSnapshot()).getAsJsonObject();

        com.google.gson.JsonObject route = new com.google.gson.JsonObject();
        route.addProperty("routeId", "A-B-rule-route");
        route.addProperty("operatorCode", "test");
        route.addProperty("description", "Rule-resolved route");
        route.addProperty("defaultRoute", true);
        com.google.gson.JsonArray routes = new com.google.gson.JsonArray();
        routes.add(route);
        object.add("routeDescriptions", routes);

        com.google.gson.JsonObject candidate = new com.google.gson.JsonObject();
        candidate.addProperty("id", "A-B-rule-resolved");
        candidate.addProperty("origin", "A");
        candidate.addProperty("destination", "B");
        candidate.addProperty("routeId", "A-B-rule-route");
        candidate.addProperty("routingType", "DEFAULT");
        candidate.addProperty("description", "Rule-resolved route");
        com.google.gson.JsonArray zones = new com.google.gson.JsonArray();
        zones.add(1);
        zones.add(2);
        zones.add(3);
        candidate.add("zones", zones);
        com.google.gson.JsonArray attributes = new com.google.gson.JsonArray();
        attributes.add("tfl_lu_allowed");
        candidate.add("tariffAttributes", attributes);
        candidate.addProperty("pathSignature", "catalogue:A-B-rule-resolved");
        candidate.addProperty("source", "OPERATOR_TABLE");
        com.google.gson.JsonArray candidates = new com.google.gson.JsonArray();
        candidates.add(candidate);
        object.add("fareRouteCandidates", candidates);
        return object.toString();
    }

    private static String adminSnapshotWithRoutePricingReference() {
        com.google.gson.JsonObject object = JsonParser.parseString(adminSnapshotWithRuleResolvedCandidate()).getAsJsonObject();

        com.google.gson.JsonArray zones = new com.google.gson.JsonArray();
        zones.add(1);
        zones.add(2);
        zones.add(3);
        com.google.gson.JsonObject pricing = new com.google.gson.JsonObject();
        pricing.addProperty("candidateId", "A-B-rule-resolved");
        pricing.addProperty("discount", "adult");
        pricing.addProperty("peakStatus", "OFF_PEAK");
        pricing.addProperty("pricingType", "FARE_TABLE_REFERENCE");
        pricing.addProperty("fareScale", "tfl_lu");
        pricing.add("zones", zones);
        pricing.addProperty("fareSource", "ROUTE_TABLE");
        com.google.gson.JsonArray pricingRows = new com.google.gson.JsonArray();
        pricingRows.add(pricing);
        object.add("routePricing", pricingRows);
        return object.toString();
    }

    private static String adminSnapshotWithNestedCandidateData() {
        com.google.gson.JsonObject object = JsonParser.parseString(adminSnapshotWithRuleResolvedCandidate()).getAsJsonObject();
        com.google.gson.JsonObject candidate = object.getAsJsonArray("fareRouteCandidates").get(0).getAsJsonObject();
        com.google.gson.JsonObject requirement = new com.google.gson.JsonObject();
        requirement.addProperty("station", "A");
        com.google.gson.JsonArray methods = new com.google.gson.JsonArray();
        methods.add("OSI");
        requirement.add("methods", methods);
        requirement.addProperty("required", true);
        requirement.addProperty("pinkCountsForHigherFare", false);
        com.google.gson.JsonArray requirements = new com.google.gson.JsonArray();
        requirements.add(requirement);
        com.google.gson.JsonObject group = new com.google.gson.JsonObject();
        group.addProperty("id", "evidence-one");
        group.add("requirements", requirements);
        com.google.gson.JsonArray groups = new com.google.gson.JsonArray();
        groups.add(group);
        candidate.add("evidenceRequirementGroups", groups);
        com.google.gson.JsonObject overrides = new com.google.gson.JsonObject();
        overrides.addProperty("WEEKDAY_DAYTIME", 7200);
        candidate.add("mjtOverrideSecondsByTimeCategory", overrides);
        return object.toString();
    }

    private static String adminSnapshotWithAlternativeEvidence() {
        com.google.gson.JsonObject object = JsonParser.parseString(adminSnapshotWithNestedCandidateData()).getAsJsonObject();
        com.google.gson.JsonObject alternative = object.getAsJsonArray("fareRouteCandidates")
                .get(0).getAsJsonObject().deepCopy();
        alternative.addProperty("id", "A-B-alternative");
        alternative.addProperty("routingType", "ALTERNATIVE");
        alternative.addProperty("description", "Alternative route");
        alternative.addProperty("pathSignature", "catalogue:A-B-alternative");
        com.google.gson.JsonArray enRouteStations = new com.google.gson.JsonArray();
        enRouteStations.add("A");
        enRouteStations.add("B");
        alternative.add("enRouteStations", enRouteStations);
        object.getAsJsonArray("fareRouteCandidates").add(alternative);
        return object.toString();
    }

    private static String adminSnapshotWithLegacyEvidence() {
        com.google.gson.JsonObject object = JsonParser.parseString(adminSnapshotWithRuleResolvedCandidate()).getAsJsonObject();
        com.google.gson.JsonObject candidate = object.getAsJsonArray("fareRouteCandidates").get(0).getAsJsonObject();
        candidate.remove("evidenceRequirementGroups");
        com.google.gson.JsonObject requirement = new com.google.gson.JsonObject();
        requirement.addProperty("station", "A");
        com.google.gson.JsonArray methods = new com.google.gson.JsonArray();
        methods.add("OSI");
        requirement.add("methods", methods);
        requirement.addProperty("required", true);
        requirement.addProperty("futureField", "keep");
        com.google.gson.JsonArray legacy = new com.google.gson.JsonArray();
        legacy.add(requirement);
        candidate.add("evidenceRequirements", legacy);
        return object.toString();
    }
}
