package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRouteCatalogueSummary;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SnapshotValidationException;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCustomerAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataSnapshotSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordCredential;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminBackOfficeServiceTest {
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");
    private static final Instant NOW = Instant.parse("2026-07-02T10:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void acceptsFullDeviceAndProductKeysWithoutReplacingThemOnALongerSubmission() {
        Fixture fixture = fixture();
        String number = "A".repeat(32_767);
        String id = "🚆".repeat(128);
        fixture.service.upsertValidationDeviceConfiguration(
                number, "ENTRY_BARRIER", "STANDARD_ENTRY", "A", "Entry", true, "", "", "", "");
        fixture.service.upsertTravelcardProduct(id, "Zones", "1-2", "45.20", "7", true);
        assertThrows(IllegalArgumentException.class, () -> fixture.service.upsertValidationDeviceConfiguration(
                number + "Z", "ENTRY_BARRIER", "STANDARD_ENTRY", "B", "Other", true, "", "", "", ""));
        assertThrows(IllegalArgumentException.class, () ->
                fixture.service.upsertTravelcardProduct(id + "Z", "Other", "1-2", "45.20", "7", true));
        assertEquals(1, fixture.service.validationDeviceConfigurations().size());
        assertEquals("Entry", fixture.validationDeviceConfigurationRepository.find(number).orElseThrow().displayLabel());
        assertEquals("Zones", fixture.service.travelcardProducts().get(0).displayName());
    }

    @Test
    void managesTravelcardProductCatalogue() {
        Fixture fixture = fixture();

        fixture.service.upsertTravelcardProduct("z1_2_week", "Zones 1-2 weekly", "1-2", "45.20", "7", true);
        fixture.service.upsertTravelcardProduct("z1_2_week", "Zones 1-2 weekly disabled", "1, 2", "45.30", "7", false);

        TravelcardProductConfiguration product = fixture.travelcardProductRepository.allProducts().get(0);
        assertEquals("Zones 1-2 weekly disabled", product.displayName());
        assertEquals(ZoneSet.fromNumbers(1, 2), product.zoneCoverage());
        assertEquals(Money.ofPence(4530), product.fare());
        assertFalse(product.available());

        fixture.service.deleteTravelcardProduct("z1_2_week");

        assertTrue(fixture.travelcardProductRepository.allProducts().isEmpty());
    }

    @Test
    void managesConcessionClassCatalogueAndProtectsAdultClass() {
        Fixture fixture = fixture();

        fixture.service.upsertConcessionClass("young", "Young Visitor", "young-visitor", "30", true);
        fixture.service.upsertConcessionClass("young", "Young Visitor disabled", "young-visitor", "", false);

        ConcessionClassConfiguration concessionClass = fixture.concessionClassRepository.allConfiguredClasses().get(0);
        assertEquals("Young Visitor disabled", concessionClass.displayName());
        assertEquals(new DiscountEntitlement("young-visitor"), concessionClass.discountEntitlement());
        assertTrue(concessionClass.validityDays().isEmpty());
        assertFalse(concessionClass.available());
        assertThrows(IllegalArgumentException.class, () -> fixture.service.deleteConcessionClass("adult"));

        fixture.service.deleteConcessionClass("young");

        assertTrue(fixture.concessionClassRepository.allConfiguredClasses().isEmpty());
    }

    @Test
    void managesValidationDeviceConfigurationsAndRejectsInvalidModes() {
        Fixture fixture = fixture();

        ValidationDeviceConfiguration configuration = fixture.service.upsertValidationDeviceConfiguration(
                "101",
                "ENTRY_BARRIER",
                "CONTINUATION_ENTRY",
                "A",
                "Entry A",
                true,
                "",
                "",
                "",
                ""
        );

        assertEquals(DeviceClass.CONTINUATION_ENTRY_BARRIER, configuration.effectiveDeviceClass());
        assertEquals("A", fixture.validationDeviceConfigurationRepository.find("101").orElseThrow().stationId().orElseThrow().value());

        assertThrows(IllegalArgumentException.class, () -> fixture.service.upsertValidationDeviceConfiguration(
                "101",
                "ENTRY_BARRIER",
                "TRAM",
                "A",
                "bad",
                true,
                "",
                "",
                "",
                ""
        ));

        fixture.service.deleteValidationDeviceConfiguration("101");

        assertTrue(fixture.validationDeviceConfigurationRepository.all().isEmpty());
    }

    @Test
    void validatesBusAndTramDeviceConfigurationsAgainstSurfaceTransportCatalogue() {
        Fixture fixture = fixture();
        fixture.surfaceTransportAdminService.upsertBusRoute("route-1", "Route 1", true);
        fixture.surfaceTransportAdminService.upsertTramStop("tram-a", "Tram A", true);

        ValidationDeviceConfiguration bus = fixture.service.upsertValidationDeviceConfiguration(
                "bus-reader",
                "BUS_READER",
                "BUS",
                "",
                "Bus reader",
                true,
                "bus-1",
                "route-1",
                "driver",
                "journey"
        );
        ValidationDeviceConfiguration tram = fixture.service.upsertValidationDeviceConfiguration(
                "tram-reader",
                "STANDALONE_VALIDATOR",
                "TRAM",
                "tram-a",
                "Tram reader",
                true,
                "",
                "",
                "",
                ""
        );

        assertEquals("bus-1", bus.busJourneyContext().orElseThrow().busId());
        assertEquals("tram-a", tram.stationId().orElseThrow().value());
        assertThrows(IllegalArgumentException.class, () -> fixture.service.upsertValidationDeviceConfiguration(
                "bad-bus",
                "BUS_READER",
                "BUS",
                "",
                "Bad bus",
                true,
                "bus-1",
                "unknown-route",
                "driver",
                "journey"
        ));
        assertThrows(IllegalArgumentException.class, () -> fixture.service.upsertValidationDeviceConfiguration(
                "bad-tram",
                "STANDALONE_VALIDATOR",
                "TRAM",
                "unknown-tram",
                "Bad tram",
                true,
                "",
                "",
                "",
                ""
        ));
    }

    @Test
    void cardAdminOperationsQueueRetainedInstructionsWithoutDirectCardMutation() {
        Fixture fixture = fixture();
        fixture.concessionClassRepository.upsert(new ConcessionClassConfiguration(
                "young",
                "Young Visitor",
                new DiscountEntitlement("young-visitor"),
                Optional.of(30),
                true
        ));

        fixture.service.enqueueRefund(CARD_NUMBER.value(), "£5.00", NOW);
        fixture.service.enqueueConcessionUpdate(CARD_NUMBER.value(), "young", "2026-07-02", NOW.plusSeconds(1));
        fixture.service.enqueueTermination(CARD_NUMBER.value(), NOW.plusSeconds(2));

        assertEquals(Money.ofPence(2500), fixture.cardRepository.find(CARD_NUMBER).orElseThrow().balance());
        assertFalse(fixture.cardRepository.find(CARD_NUMBER).orElseThrow().terminated());
        assertEquals(DiscountEntitlement.ADULT, fixture.cardRepository.find(CARD_NUMBER).orElseThrow().concessionEntitlement().discountEntitlement());

        List<FulInstruction> pending = fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(3));
        assertEquals(List.of(
                FulInstructionType.REFUND,
                FulInstructionType.CONCESSION_UPDATE,
                FulInstructionType.TERMINATION
        ), pending.stream().map(FulInstruction::type).toList());
        assertEquals(Money.ofPence(500), pending.get(0).amount().orElseThrow());
        assertEquals(new DiscountEntitlement("young-visitor"), pending.get(1).concession().orElseThrow().discountEntitlement());
        assertEquals(LocalDate.parse("2026-07-31"), pending.get(1).concession().orElseThrow().validUntil().orElseThrow());
    }

    @Test
    void adminHistoryDoesNotRequireCustomerAssociation() {
        Fixture fixture = fixture();

        assertEquals(CARD_NUMBER, fixture.service.card(CARD_NUMBER.value(), NOW).cardNumber());
        assertFalse(fixture.service.history(CARD_NUMBER.value(), Optional.empty(), NOW).periods().isEmpty());
    }

    @Test
    void browsesCustomerAccountsWithAssociatedCards() {
        Fixture fixture = fixture();
        fixture.customerRepository.upsert(customer("bob", true, Set.of(
                new CardNumber("z-card"),
                new CardNumber("a-card")
        )));
        fixture.customerRepository.upsert(customer("alice", false, Set.of()));

        List<AdminCustomerAccountSummary> accounts = fixture.service.customerAccounts();

        assertEquals(List.of("alice", "bob"), accounts.stream().map(AdminCustomerAccountSummary::username).toList());
        AdminCustomerAccountSummary bob = accounts.get(1);
        assertTrue(bob.disabled());
        assertEquals(List.of(new CardNumber("a-card"), new CardNumber("z-card")), bob.associatedCards());
    }

    @Test
    void publishesAndListsFareDataSnapshots() {
        Fixture fixture = fixture();

        fixture.service.publishFareDataSnapshot(adminSnapshot());

        List<AdminFareDataSnapshotSummary> snapshots = fixture.service.fareDataSnapshots(NOW);
        assertEquals(1, snapshots.size());
        assertEquals("2026-01-01", snapshots.get(0).snapshotId());
        assertEquals(LocalDate.parse("2026-01-01"), snapshots.get(0).validFrom());
        assertEquals("snapshots/2026-01-01.json", snapshots.get(0).file());
        assertTrue(snapshots.get(0).active());
    }

    @Test
    void exportsFareDataRouteCatalogue() {
        Fixture fixture = fixture();
        fixture.service.publishFareDataSnapshot(adminSnapshot());

        String export = fixture.service.exportFareDataRouteCatalogue("2026-01-01");

        assertTrue(export.contains("\"snapshotId\": \"2026-01-01\""));
        assertTrue(export.contains("\"fareRouteCandidateCount\": 0"));
        assertTrue(export.contains("generated fallback"));
    }

    @Test
    void previewsFareDataRouteCatalogueWithoutPublishing() {
        Fixture fixture = fixture();

        FareDataRouteCatalogueSummary summary = fixture.service.previewFareDataRouteCatalogue(adminSnapshot());

        assertEquals("2026-01-01", summary.snapshotId());
        assertEquals(0, summary.fareRouteCandidateCount());
        assertTrue(summary.warnings().stream().anyMatch(warning -> warning.contains("generated fallback")));
        assertTrue(fixture.service.fareDataSnapshots(NOW).isEmpty());
    }

    @Test
    void rejectsDeadSnapshotTravelcardProductsOnAdminSubmission() {
        Fixture fixture = fixture();

        assertThrows(SnapshotValidationException.class,
                () -> fixture.service.publishFareDataSnapshot(FareDataFixtures.BASE_SNAPSHOT));
    }

    @Test
    void releasedRefusalStaysUnknownAndDoesNotEnterJourneyHistory() throws IOException {
        var fixture = fixture();
        Path log = Files.createDirectories(directory.resolve("tap-records")).resolve("2026-06-17.jsonl");
        // Written by the released alpha.1 firmware when no applicable fare was available.
        try (var source = getClass().getResourceAsStream("/taps/alpha-1-refusal.jsonl")) {
            assertNotNull(source);
            Files.copy(source, log);
        }
        String original = Files.readString(log);
        var history = fixture.service.cardHistory(CARD_NUMBER.value(), Optional.of("eight-weeks"), NOW);
        assertEquals(1, history.refusals().size());
        var refusal = history.refusals().get(0);
        assertEquals("Unknown", refusal.reason());
        assertEquals("gate", refusal.device());
        assertEquals(75, refusal.code());
        assertTrue(history.journeys().items().isEmpty());
        assertTrue(history.journeys().dailyTotals().isEmpty());
        assertTrue(fixture.service.cardHistory(CARD_NUMBER.value(), Optional.of("recent"), NOW).refusals().isEmpty());
        assertEquals(original, Files.readString(log));
    }

    @Test
    void reconciliationKeepsSeparateTapsWithinTheSelectedPeriodOnly() {
        var fixture = fixture();
        var period = fixture.service.history(CARD_NUMBER.value(), Optional.of("recent"), NOW).selectedPeriod();
        var store = new FirmwareFixtures.InMemoryFirmwareStore();
        store.putCard(FirmwareFixtures.card(CARD_NUMBER, 2500));
        var firmware = new DefaultTicketValidationFirmware(store, store, store, store, store,
                new DefaultOysterCore(), FirmwareFixtures.fareFinder());
        var off = FirmwareFixtures.oysterDisabledDevice(DeviceClass.ENTRY_BARRIER, "gate", "A");
        var gate = new DeviceConfiguration(off.deviceId(), off.deviceClass(), off.stationId(),
                off.acceptedMediumClasses(), off.busJourneyContext(), "West gate");
        var taps = new JsonTapRecordRepository(directory.resolve("tap-records"));
        for (var time : List.of(period.startInclusive().minusSeconds(1), period.startInclusive(),
                period.startInclusive(), period.endExclusive().minusSeconds(1), period.endExclusive())) {
            firmware.processInteraction(new ValidationInteraction(
                    List.of(PresentedTicketingMedium.oyster(CARD_NUMBER)), gate, time));
        }
        store.tapRecords().forEach(taps::append);
        var history = fixture.service.cardHistory(CARD_NUMBER.value(), Optional.of("recent"), NOW);
        var rows = history.refusals();
        assertEquals(3, rows.size());
        assertEquals(period.endExclusive().minusSeconds(1), rows.get(0).time());
        assertEquals(period.startInclusive(), rows.get(2).time());
        assertEquals("West gate (gate)", rows.get(0).device());
        assertEquals("Device does not support this card", rows.get(0).reason());
        assertTrue(history.journeys().items().isEmpty());
        assertTrue(history.journeys().dailyTotals().isEmpty());
    }

    private Fixture fixture() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonWebCustomerAccountRepository customerRepository =
                new JsonWebCustomerAccountRepository(directory.resolve("web/customers.json"));
        JsonOysterCardRepository cardRepository = new JsonOysterCardRepository(directory.resolve("cards"));
        cardRepository.save(FirmwareFixtures.card(CARD_NUMBER, 2500));
        JsonFulInstructionRepository fulRepository = new JsonFulInstructionRepository(directory.resolve("ful"));
        JsonTravelcardProductRepository travelcardProductRepository =
                new JsonTravelcardProductRepository(directory.resolve("admin/travelcard-products.json"));
        JsonConcessionClassRepository concessionClassRepository =
                new JsonConcessionClassRepository(directory.resolve("admin/concession-classes.json"));
        JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository =
                new JsonValidationDeviceConfigurationRepository(directory.resolve("devices/configurations.json"));
        JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository =
                new JsonGatelineProcessingSettingsRepository(directory.resolve("gateline-linkages/config.json"));
        JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository =
                new JsonSurfaceTransportCatalogueRepository(directory.resolve("admin/surface-transport.json"));
        SurfaceTransportAdminService surfaceTransportAdminService = new SurfaceTransportAdminService(
                surfaceTransportCatalogueRepository,
                validationDeviceConfigurationRepository,
                gatelineProcessingSettingsRepository
        );
        AdminBackOfficeService service = new AdminBackOfficeService(
                customerRepository,
                fareDataDirectory,
                cardRepository,
                fulRepository,
                travelcardProductRepository,
                concessionClassRepository,
                validationDeviceConfigurationRepository,
                new JsonTapRecordRepository(directory.resolve("tap-records")),
                new JsonPomHistoryEventRepository(directory.resolve("pom-history-events")),
                new RailwayClock(),
                LocationDisplayNameResolver.raw(),
                surfaceTransportAdminService
        );
        return new Fixture(
                service,
                customerRepository,
                cardRepository,
                fulRepository,
                travelcardProductRepository,
                concessionClassRepository,
                validationDeviceConfigurationRepository,
                surfaceTransportAdminService
        );
    }

    private static WebCustomerAccount customer(String username, boolean disabled, Set<CardNumber> cards) {
        return new WebCustomerAccount(
                UUID.randomUUID(),
                username,
                new PasswordCredential("hash", "salt", "test", 1),
                cards,
                disabled,
                NOW
        );
    }

    private static String adminSnapshot() {
        com.google.gson.JsonObject object = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        object.remove("travelcardProducts");
        return object.toString();
    }

    private record Fixture(
            AdminBackOfficeService service,
            JsonWebCustomerAccountRepository customerRepository,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            SurfaceTransportAdminService surfaceTransportAdminService
    ) {
    }
}
