package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundleImportPreview;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordCredential;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordHasher;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminConfigurationBundleServiceTest {
    private static final Instant NOW = Instant.parse("2026-07-06T10:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void previewReportsIndependentPolicyAndDocumentErrorsWithoutAssumingMissingRows() {
        Fixture target = fixture("independent");
        UUID admin = UUID.randomUUID();
        target.validationDeviceConfigurationRepository().upsert(new ValidationDeviceConfiguration(
                "bus-7", ValidationDeviceForm.BUS_READER, ValidationDeviceMode.BUS, Optional.empty(),
                "Bus 7", true,
                Optional.of(new BusJourneyContext("bus-7", new RouteId("route-1"), "driver", "journey"))
        ));
        String document = """
                {"schemaVersion":99, "unexpected":true, "exportedAt":"wrong",
                 "administratorAccounts":[], "busRoutes":[]}
                """;
        var result = target.bundleService().previewImport(document, admin, NOW);
        assertFalse(result.accepted());
        assertEquals(List.of("bundle.unexpected", "bundle.schemaVersion", "bundle.exportedAt",
                        "administratorAccounts", "validationDevices"),
                result.messages().stream().map(AdminValidationMessage::path).toList());
        assertTrue(result.preservedFormValues().value("bundleJson").contains("unexpected"));

        var incomplete = target.bundleService().previewImport(document.replace("[]", "[null]"), admin, NOW);
        String errors = messages(incomplete.messages());
        assertTrue(errors.contains("administratorAccounts[0]"), errors);
        assertTrue(errors.contains("busRoutes[0]"), errors);
        assertFalse(errors.contains("remove the current administrator"), errors);
        assertFalse(errors.contains("unknown bus route"), errors);
    }

    @Test
    void checksComponentsIndividuallyAndReportsSnapshotAndNestedRowPositionsTogether() {
        JsonObject snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.remove("travelcardProducts");
        snapshot.addProperty("snapshotId", "a".repeat(251));
        String valid = "駅".repeat(256);
        JsonObject row = new JsonObject();
        row.addProperty("origin", valid);
        row.addProperty("destination", valid + "x");
        row.addProperty("discount", "🚆".repeat(128) + "x");
        var rows = new com.google.gson.JsonArray();
        rows.add(row);
        snapshot.add("stationPairFares", rows);
        var bundle = JsonParser.parseString("{\"schemaVersion\":1,\"fareDataSnapshots\":[]}").getAsJsonObject();
        bundle.getAsJsonArray("fareDataSnapshots").add(snapshot);
        var result = new AdminConfigurationBundleCodec().decode(bundle.toString());
        assertFalse(result.accepted());
        assertEquals(List.of("fareDataSnapshots[0].snapshotId", "fareDataSnapshots[0].stationPairFares[0].destination",
                        "fareDataSnapshots[0].stationPairFares[0].discount"),
                result.messages().stream().map(AdminValidationMessage::path)
                        .filter(path -> path.startsWith("fareDataSnapshots[0].")).toList());
    }

    @Test
    void reportsEachOverlongKeyAtItsSuppliedRowAndLeavesOmittedLegacyRecordsAlone() {
        Fixture target = fixture("lengths");
        UUID admin = target.accountManagementService().createAdminAccount("root", "secretPassword123", NOW).adminId();
        String legacy = "A".repeat(32_768);
        target.validationDeviceConfigurationRepository().upsert(new ValidationDeviceConfiguration(
                legacy, ValidationDeviceForm.ENTRY_BARRIER, ValidationDeviceMode.STANDARD_ENTRY,
                Optional.of(new StationId("A")), "Gate", true, Optional.empty()));
        String before = target.bundleService().exportBundle(NOW);
        JsonObject document = JsonParser.parseString(before).getAsJsonObject();
        document.remove("administratorAccounts");
        JsonObject route = new JsonObject();
        route.addProperty("routeId", "r".repeat(256));
        route.addProperty("displayName", "Long route");
        route.addProperty("available", true);
        document.getAsJsonArray("busRoutes").add(route.deepCopy());
        route.addProperty("routeId", "r".repeat(257));
        document.getAsJsonArray("busRoutes").add(route);
        var rejected = target.bundleService().previewImport(document.toString(), admin, NOW);
        assertFalse(rejected.accepted());
        assertEquals(List.of("validationDevices[0].configurationNumber", "busRoutes[1].routeId"),
                rejected.messages().stream().map(AdminValidationMessage::path).toList());
        assertEquals(before, target.bundleService().exportBundle(NOW));
        document.remove("validationDevices");
        document.getAsJsonArray("busRoutes").remove(1);
        var retry = target.bundleService().previewImport(document.toString(), admin, NOW);
        assertTrue(retry.accepted(), retry.messages().toString());
        assertTrue(target.validationDeviceConfigurationRepository().find(legacy).isPresent());
    }

    @Test
    void exportsPreviewsAndAppliesImplementedConfigurationSections() {
        Fixture source = fixture("source");
        WebAdminAccount current = source.accountManagementService().createAdminAccount("root", "secretPassword123", NOW);
        source.fareDataSnapshotStore().publish(FareDataFixtures.BASE_SNAPSHOT);
        source.travelcardProductRepository().upsert(new TravelcardProductConfiguration(
                "z1_2_weekly",
                "Zones 1-2 weekly",
                ZoneSet.fromNumbers(1, 2),
                Money.ofPence(4520),
                7,
                true
        ));
        source.concessionClassRepository().upsert(new ConcessionClassConfiguration(
                "young",
                "Young Visitor",
                new DiscountEntitlement("young-visitor"),
                Optional.of(30),
                true
        ));
        source.surfaceTransportCatalogueRepository().replaceAll(
                List.of(new BusRouteConfiguration(
                        "route-1",
                        "Route 1",
                        true
                )),
                List.of(new TramStopConfiguration(
                        "WIMBLEDON_TRAM",
                        "Wimbledon Tram",
                        true
                ))
        );
        source.validationDeviceConfigurationRepository().upsert(new ValidationDeviceConfiguration(
                "bus-7",
                ValidationDeviceForm.BUS_READER,
                ValidationDeviceMode.BUS,
                Optional.empty(),
                "Bus 7",
                true,
                Optional.of(new BusJourneyContext("bus-7", new RouteId("route-1"), "driver", "journey"))
        ));
        source.gatelineProcessingSettingsRepository().save(new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(new GatelineLinkage(
                        "wimbledon",
                        new StationId("WIMBLEDON_RAIL"),
                        new StationId("WIMBLEDON_TRAM"),
                        true
                ))),
                Duration.ofSeconds(90)
        ));

        String exported = source.bundleService().exportBundle(NOW);

        assertTrue(exported.contains("\"passwordHash\""));
        assertFalse(exported.contains("secretPassword123"));
        JsonObject exportedRoot = JsonParser.parseString(exported).getAsJsonObject();
        assertFalse(exportedRoot.getAsJsonArray("fareDataSnapshots").get(0).getAsJsonObject().has("travelcardProducts"));

        Fixture target = fixture("target");
        target.travelcardProductRepository().upsert(new TravelcardProductConfiguration(
                "stale",
                "Stale",
                ZoneSet.fromNumbers(3, 4),
                Money.ofPence(100),
                7,
                true
        ));

        AdminSubmissionResult<AdminConfigurationBundleImportPreview> preview =
                target.bundleService().previewImport(exported, current.adminId(), NOW);
        assertTrue(preview.accepted(), () -> messages(preview.messages()));

        var applied = target.bundleService().applyImport(
                preview.value().orElseThrow().token(),
                current.adminId(),
                NOW.plusSeconds(1)
        );

        assertTrue(applied.accepted(), () -> messages(applied.messages()));
        assertTrue(target.authService().loginAdmin("root", "secretPassword123").isPresent());
        assertEquals(List.of("root"), target.adminAccountRepository().all().stream().map(WebAdminAccount::username).toList());
        assertEquals(List.of("2026-01-01"), target.fareDataSnapshotStore().catalogue().stream().map(entry -> entry.snapshotId()).toList());
        assertEquals(List.of("z1_2_weekly"), target.travelcardProductRepository().allProducts().stream().map(TravelcardProductConfiguration::id).toList());
        assertEquals(List.of("young"), target.concessionClassRepository().allConfiguredClasses().stream().map(ConcessionClassConfiguration::id).toList());
        assertEquals(List.of("route-1"), target.surfaceTransportCatalogueRepository().busRoutes().stream().map(BusRouteConfiguration::routeId).toList());
        assertEquals(List.of("WIMBLEDON_TRAM"), target.surfaceTransportCatalogueRepository().tramStops().stream().map(TramStopConfiguration::stopId).toList());
        assertEquals(List.of("bus-7"), target.validationDeviceConfigurationRepository().all().stream().map(ValidationDeviceConfiguration::configurationNumber).toList());
        assertEquals(Duration.ofSeconds(90), target.gatelineProcessingSettingsRepository().load().inGatelineExitAbsorptionWindow());
        assertTrue(applied.value().orElseThrow().changes().stream().anyMatch(change ->
                change.sectionName().equals("Travelcard products")
                        && change.removals() == 1
                        && change.removalIds().equals(List.of("stale"))));
    }

    @Test
    void rejectsConfirmationAtAndAfterExpiryWithoutChangingConfiguration() {
        Instant expiresAt = NOW.plus(Duration.ofMinutes(15));

        assertConfirmationAt(expiresAt.minusNanos(1), true, List.of());
        assertConfirmationAt(expiresAt, false, List.of("stale"));
        assertConfirmationAt(expiresAt.plusNanos(1), false, List.of("stale"));
    }

    private void assertConfirmationAt(Instant confirmationTime, boolean accepted, List<String> expectedProducts) {
        Fixture fixture = fixture("deadline-" + confirmationTime.getNano());
        fixture.travelcardProductRepository().upsert(new TravelcardProductConfiguration(
                "stale", "Stale", ZoneSet.fromNumbers(1, 2), Money.ofPence(100), 7, true
        ));
        UUID adminId = UUID.fromString("00000000-0000-0000-0000-000000000071");
        String bundle = """
                {"schemaVersion": 1, "travelcardProducts": []}
                """;

        var preview = fixture.bundleService().previewImport(bundle, adminId, NOW);
        assertTrue(preview.accepted(), () -> messages(preview.messages()));
        var result = fixture.bundleService().applyImport(preview.value().orElseThrow().token(), adminId, confirmationTime);

        assertEquals(accepted, result.accepted(), confirmationTime.toString());
        assertEquals(expectedProducts,
                fixture.travelcardProductRepository().allProducts().stream().map(TravelcardProductConfiguration::id).toList(),
                confirmationTime.toString());
    }

    @Test
    void shortNamesSurviveExportImportAndInvalidImportDoesNotReplaceTarget() {
        Fixture source = fixture("short-source");
        var admin = source.accountManagementService().createAdminAccount("root", "secretPassword123", NOW);
        JsonObject snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.getAsJsonArray("stations").get(0).getAsJsonObject().addProperty("pomShortName", "A & B LU");
        source.fareDataSnapshotStore().publish(snapshot.toString());
        String exported = source.bundleService().exportBundle(NOW);
        Fixture target = fixture("short-target");
        var preview = target.bundleService().previewImport(exported, admin.adminId(), NOW);
        assertTrue(preview.accepted(), () -> messages(preview.messages()));
        assertTrue(target.bundleService().applyImport(preview.value().orElseThrow().token(), admin.adminId(), NOW).accepted());
        var imported = target.fareDataSnapshotStore().snapshotFor(java.time.LocalDate.of(2026, 7, 6)).orElseThrow();
        assertEquals("A & B LU", imported.stations().get(0).pomShortName());
        assertEquals(snapshot.getAsJsonArray("stations").get(0).getAsJsonObject().get("name").getAsString(),
                imported.stations().get(0).name());
        String before = target.bundleService().exportBundle(NOW);
        var invalid = JsonParser.parseString(exported).getAsJsonObject();
        invalid.getAsJsonArray("fareDataSnapshots").get(0).getAsJsonObject()
                .getAsJsonArray("stations").get(0).getAsJsonObject().addProperty("pomShortName", "ABCDEFGHIJKLMNOP");
        assertFalse(target.bundleService().previewImport(invalid.toString(), admin.adminId(), NOW).accepted());
        assertEquals(before, target.bundleService().exportBundle(NOW));
    }

    @Test
    void rejectsInexactBundleAndSnapshotVersionsTogetherAndAllowsCorrection() {
        Fixture fixture = fixture("versions");
        UUID admin = fixture.accountManagementService().createAdminAccount("root", "secretPassword123", NOW).adminId();
        JsonObject snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.remove("travelcardProducts");
        JsonObject bundle = JsonParser.parseString("{\"fareDataSnapshots\":[]}").getAsJsonObject();
        bundle.getAsJsonArray("fareDataSnapshots").add(snapshot);

        for (String text : List.of("1.75", "1.000000000000000001", "4294967297", "-4294967295", "[1]", "true", "\"1.0\"")) {
            bundle.add("schemaVersion", JsonParser.parseString(text));
            snapshot.add("schemaVersion", JsonParser.parseString(text));
            var result = fixture.bundleService().previewImport(bundle.toString(), admin, NOW);
            assertFalse(result.accepted(), text);
            assertEquals(List.of("bundle.schemaVersion", "fareDataSnapshots[0].schemaVersion"),
                    result.messages().stream().map(AdminValidationMessage::path).toList(), text);
            assertEquals(bundle, JsonParser.parseString(result.preservedFormValues().value("bundleJson")));
            assertTrue(fixture.fareDataSnapshotStore().catalogue().isEmpty());
        }

        for (String text : List.of("1", "1.0", "1e0", "\"1\"")) {
            bundle.add("schemaVersion", JsonParser.parseString(text));
            snapshot.add("schemaVersion", JsonParser.parseString(text));
            var result = fixture.bundleService().previewImport(bundle.toString(), admin, NOW);
            assertTrue(result.accepted(), () -> messages(result.messages()));
        }
    }

    @Test
    void rejectsUnknownFieldsAndDeadSnapshotTravelcardProductsWithoutEchoingCredentials() {
        Fixture fixture = fixture("invalid");
        UUID adminId = UUID.fromString("00000000-0000-0000-0000-000000000071");
        String invalid = """
                {
                  "schemaVersion": 1,
                  "unexpectedRoot": true,
                  "administratorAccounts": [
                    {
                      "adminId": "%s",
                      "username": "root",
                      "passwordHash": "submitted-hash",
                      "passwordSalt": "submitted-salt",
                      "passwordAlgorithm": "PBKDF2WithHmacSHA256",
                      "passwordIterations": 1000,
                      "disabled": false,
                      "createdAt": "2026-07-06T10:00:00Z"
                    }
                  ],
                  "fareDataSnapshots": [
                    %s
                  ]
                }
                """.formatted(adminId, FareDataFixtures.BASE_SNAPSHOT);

        AdminSubmissionResult<AdminConfigurationBundleImportPreview> result =
                fixture.bundleService().previewImport(invalid, adminId, NOW);

        assertFalse(result.accepted());
        String messages = messages(result.messages());
        assertTrue(messages.contains("unexpectedRoot"));
        assertTrue(messages.contains("travelcardProducts"));
        String preserved = result.preservedFormValues().value("bundleJson");
        assertFalse(preserved.contains("submitted-hash"));
        assertFalse(preserved.contains("submitted-salt"));
        assertTrue(preserved.contains("[redacted]"));

        JsonObject corrected = JsonParser.parseString(preserved).getAsJsonObject();
        corrected.remove("unexpectedRoot");
        corrected.getAsJsonArray("fareDataSnapshots")
                .get(0)
                .getAsJsonObject()
                .remove("travelcardProducts");
        AdminSubmissionResult<AdminConfigurationBundleImportPreview> redactedResult =
                fixture.bundleService().previewImport(corrected.toString(), adminId, NOW.plusSeconds(1));

        assertFalse(redactedResult.accepted());
        String redactedMessages = messages(redactedResult.messages());
        assertTrue(redactedMessages.contains("redacted for display"));
        assertFalse(redactedMessages.contains("NumberFormatException"));
    }

    @Test
    void rejectsAdministratorAccountImportThatWouldRemoveCurrentAdministrator() {
        Fixture fixture = fixture("lockout");
        WebAdminAccount current = fixture.accountManagementService().createAdminAccount("current", "secretPassword123", NOW);
        UUID otherAdminId = UUID.fromString("00000000-0000-0000-0000-000000000072");
        String bundle = """
                {
                  "schemaVersion": 1,
                  "administratorAccounts": [
                    {
                      "adminId": "%s",
                      "username": "other",
                      "passwordHash": "hash",
                      "passwordSalt": "salt",
                      "passwordAlgorithm": "PBKDF2WithHmacSHA256",
                      "passwordIterations": 1000,
                      "disabled": false,
                      "createdAt": "2026-07-06T10:00:00Z"
                    }
                  ]
                }
                """.formatted(otherAdminId);

        AdminSubmissionResult<AdminConfigurationBundleImportPreview> result =
                fixture.bundleService().previewImport(bundle, current.adminId(), NOW);

        assertFalse(result.accepted());
        assertTrue(messages(result.messages()).contains("remove the current administrator"));
        assertTrue(fixture.authService().loginAdmin("current", "secretPassword123").isPresent());
    }

    private static JsonObject interchangeSnapshot(boolean grouped) {
        JsonObject snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var links = snapshot.getAsJsonObject("transportNetwork").getAsJsonArray("osiLinks");
        var link = links.get(0).getAsJsonObject().deepCopy();
        link.addProperty("id", "P-internal");
        link.addProperty("toStation", "P");
        link.addProperty("routeDemonstrationEligible", false);
        snapshot.remove("travelcardProducts");
        if (grouped) {
            link.add("fromDeviceIds", JsonParser.parseString("[\"exit_barrier-0-64-0\"]"));
            link.add("toDeviceIds", JsonParser.parseString("[\"entry_barrier-5-64-0\"]"));
        }
        links.add(link);
        return snapshot;
    }

    private static JsonObject interchangeBundle(JsonObject snapshot) {
        JsonObject bundle = JsonParser.parseString("{\"schemaVersion\":1,\"fareDataSnapshots\":[]}").getAsJsonObject();
        bundle.getAsJsonArray("fareDataSnapshots").add(snapshot);
        return bundle;
    }

    @Test
    void exportLeavesLegacySelfLinkInStoreAndResubmitsOtherLinks() throws Exception {
        Fixture source = fixture("legacy");
        var admin = source.accountManagementService().createAdminAccount("root", "secretPassword123", NOW);
        JsonObject snapshot = interchangeSnapshot(false);
        source.fareDataSnapshotStore().publish(snapshot.toString());
        var path = directory.resolve("legacy/fare-data/snapshots/2026-01-01.json");
        String original = java.nio.file.Files.readString(path);
        assertTrue(original.contains("P-internal"));
        var service = source.bundleService();
        assertEquals(List.of(new AdminConfigurationBundleService.OmittedInterchange("2026-01-01", "P-internal", "P")),
                service.exportOmissions());
        String document = service.exportBundle(NOW);
        assertTrue(document.contains("P-Q-osi"));
        assertFalse(document.contains("P-internal"));
        Fixture target = fixture("restore");
        var preview = target.bundleService().previewImport(document, admin.adminId(), NOW);
        assertTrue(preview.accepted(), messages(preview.messages()));
        assertTrue(target.bundleService().applyImport(preview.value().orElseThrow().token(), admin.adminId(), NOW).accepted());
        assertEquals(document, target.bundleService().exportBundle(NOW));
        var rejected = service.previewImport(interchangeBundle(snapshot).toString(), admin.adminId(), NOW);
        assertFalse(rejected.accepted());
        assertTrue(messages(rejected.messages()).contains("osiLinks[1]"));
        assertEquals(original, java.nio.file.Files.readString(path));
    }

    @Test
    void interchangeImportChecksEachDeviceAndRechecksRetainedNumbersBeforeWriting() {
        Fixture target = fixture("check");
        var service = target.bundleService();
        UUID admin = UUID.randomUUID();
        JsonObject snapshot = interchangeSnapshot(true);
        var link = snapshot.getAsJsonObject("transportNetwork").getAsJsonArray("osiLinks").get(1).getAsJsonObject();
        link.add("fromDeviceIds", JsonParser.parseString("[\"bad\",[\"exit_barrier-0-64-0\"]]"));
        link.add("toDeviceIds", JsonParser.parseString("[\"entry_barrier-05-64-0\"]"));
        var invalid = interchangeBundle(snapshot);
        invalid.addProperty("unexpected", 1);
        var malformed = service.previewImport(invalid.toString(), admin, NOW);
        assertFalse(malformed.accepted());
        assertTrue(messages(malformed.messages()).contains("bundle.unexpected"));
        for (String field : List.of("fromDeviceIds[0]", "fromDeviceIds[1]", "toDeviceIds[0]")) {
            assertTrue(messages(malformed.messages()).contains("osiLinks[1]." + field), messages(malformed.messages()));
        }
        JsonObject bundle = interchangeBundle(interchangeSnapshot(true));
        var good = service.previewImport(bundle.toString(), admin, NOW);
        assertTrue(good.accepted(), messages(good.messages()));
        target.validationDeviceConfigurationRepository().upsert(new ValidationDeviceConfiguration(
                "exit_barrier-0-64-0", ValidationDeviceForm.EXIT_BARRIER, ValidationDeviceMode.STANDARD_EXIT,
                Optional.of(new StationId("P")), "Exit", true, Optional.empty()));
        var changed = service.applyImport(good.value().orElseThrow().token(), admin, NOW);
        assertFalse(changed.accepted());
        assertTrue(messages(changed.messages()).contains("managed configuration number"));
        assertFalse(service.previewImport(bundle.toString(), admin, NOW).accepted());
        assertTrue(target.fareDataSnapshotStore().catalogue().isEmpty());
        var devices = JsonParser.parseString(service.exportBundle(NOW)).getAsJsonObject().get("validationDevices");
        bundle.add("validationDevices", devices);
        var fresh = fixture("fresh");
        assertFalse(fresh.bundleService().previewImport(bundle.toString(), admin, NOW).accepted());
        bundle.add("validationDevices", JsonParser.parseString("[]"));
        var replacement = service.previewImport(bundle.toString(), admin, NOW);
        assertTrue(replacement.accepted(), messages(replacement.messages()));
        assertTrue(service.applyImport(replacement.value().orElseThrow().token(), admin, NOW).accepted());
        assertTrue(service.exportOmissions().isEmpty());
        assertTrue(service.exportBundle(NOW).contains("P-internal"));
    }

    private Fixture fixture(String name) {
        Path root = directory.resolve(name);
        JsonWebAdminAccountRepository adminAccountRepository =
                new JsonWebAdminAccountRepository(root.resolve("web/admins.json"));
        PasswordHasher passwordHasher = new PasswordHasher();
        AdminAccountManagementService accountManagementService =
                new AdminAccountManagementService(adminAccountRepository, passwordHasher);
        WebAuthService authService = new WebAuthService(
                adminAccountRepository,
                new JsonWebCustomerAccountRepository(root.resolve("web/customers.json")),
                passwordHasher
        );
        JsonTravelcardProductRepository travelcardProductRepository =
                new JsonTravelcardProductRepository(root.resolve("admin/travelcard-products.json"));
        JsonConcessionClassRepository concessionClassRepository =
                new JsonConcessionClassRepository(root.resolve("admin/concession-classes.json"));
        JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository =
                new JsonSurfaceTransportCatalogueRepository(root.resolve("admin/surface-transport.json"));
        JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository =
                new JsonValidationDeviceConfigurationRepository(root.resolve("devices/configurations.json"));
        JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository =
                new JsonGatelineProcessingSettingsRepository(root.resolve("gateline-linkages/config.json"));
        Path fareDataDirectory = root.resolve("fare-data");
        AdminConfigurationBundleService bundleService = new AdminConfigurationBundleService(
                adminAccountRepository,
                fareDataDirectory,
                travelcardProductRepository,
                concessionClassRepository,
                surfaceTransportCatalogueRepository,
                validationDeviceConfigurationRepository,
                gatelineProcessingSettingsRepository
        );
        return new Fixture(
                adminAccountRepository,
                accountManagementService,
                authService,
                new JsonFareDataSnapshotStore(fareDataDirectory),
                travelcardProductRepository,
                concessionClassRepository,
                surfaceTransportCatalogueRepository,
                validationDeviceConfigurationRepository,
                gatelineProcessingSettingsRepository,
                bundleService
        );
    }

    private static String messages(List<AdminValidationMessage> messages) {
        return messages.stream()
                .map(message -> message.path() + ": " + message.message())
                .reduce("", (left, right) -> left + "\n" + right);
    }

    private record Fixture(
            JsonWebAdminAccountRepository adminAccountRepository,
            AdminAccountManagementService accountManagementService,
            WebAuthService authService,
            JsonFareDataSnapshotStore fareDataSnapshotStore,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository,
            AdminConfigurationBundleService bundleService
    ) {
    }
}
