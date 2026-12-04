package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareAction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwarePresentationRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecordSource;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class JsonTicketingRepositoryTest {
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");
    private static final Instant TEN_AM = Instant.parse("2026-06-17T09:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void oysterCardRepositoryRoundTripsCardState() {
        JsonOysterCardRepository repository = new JsonOysterCardRepository(directory.resolve("cards"));

        repository.save(FirmwareFixtures.card(CARD_NUMBER, 5000));

        assertEquals(Money.ofPence(5000), repository.find(CARD_NUMBER).orElseThrow().balance());
    }

    @Test
    void journeyPersistsTheExitGatelineAndReadsOlderStateWithoutIt() {
        var station = new StationId("A");
        var device = new DeviceId("A-exit");
        var journey = new JourneyState(station, TEN_AM, JourneyStatus.CLOSED_REACTIVATABLE,
                Optional.of(station), Optional.of(TEN_AM.plusSeconds(120)),
                Money.ofPence(200), Money.ofPence(200), List.of(), List.of(), Optional.empty(),
                Optional.of("chain-1"), Optional.of(device));
        var gson = TicketingGson.create();
        var saved = gson.toJsonTree(journey).getAsJsonObject();
        assertEquals(journey, gson.fromJson(saved, JourneyState.class));

        saved.remove("priorTouchOutDeviceId");
        var olderJourney = gson.fromJson(saved, JourneyState.class);
        assertEquals(journey.priorTouchOutStation(), olderJourney.priorTouchOutStation());
        assertTrue(olderJourney.priorTouchOutDeviceId().isEmpty());
    }

    @Test
    void firmwareStateRepositoryRoundTripsLastPresentation() {
        JsonFirmwareStateRepository repository = new JsonFirmwareStateRepository(directory.resolve("firmware"));
        FirmwarePresentationRecord record = new FirmwarePresentationRecord(
                CARD_NUMBER,
                new DeviceId("device-1"),
                DeviceClass.ENTRY_BARRIER,
                Optional.of(new StationId("station-1")),
                Optional.empty(),
                TEN_AM,
                0,
                Optional.of(OysterTapAction.TOUCH_IN),
                FirmwareAction.DELEGATED,
                true
        );

        repository.saveLastSuccessfulPresentation(CARD_NUMBER, record);

        assertEquals(record, repository.lastSuccessfulPresentation(CARD_NUMBER).orElseThrow());
    }

    @Test
    void fulRepositoryFiltersAppliedInstructions() {
        JsonFulInstructionRepository repository = new JsonFulInstructionRepository(directory.resolve("ful"));
        FulInstructionId instructionId = new FulInstructionId("ful-1");
        repositoryTestInstructionFile(directory.resolve("ful/pending.json"), instructionId);

        assertEquals(1, repository.pendingFor(CARD_NUMBER, TEN_AM).size());

        repository.markApplied(CARD_NUMBER, Set.of(instructionId));

        assertTrue(repository.pendingFor(CARD_NUMBER, TEN_AM).isEmpty());
    }

    @Test
    void fulRepositoryMigratesAndRecordsTerminalFailure() {
        JsonFulInstructionRepository repository = new JsonFulInstructionRepository(directory.resolve("ful"));
        FulInstructionId instructionId = new FulInstructionId("ful-failed");
        repositoryTestInstructionFile(directory.resolve("ful/pending.json"), instructionId);
        FulInstruction instruction = repository.pendingFor(CARD_NUMBER, TEN_AM).get(0);
        FulInstructionFailure failure = new FulInstructionFailure(
                instruction,
                TEN_AM,
                FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS
        );

        repository.markFailed(CARD_NUMBER, List.of(failure));

        assertTrue(repository.pendingFor(CARD_NUMBER, TEN_AM.plusSeconds(1)).isEmpty());
        assertEquals(List.of(failure), repository.failuresFor(CARD_NUMBER));
    }

    @Test
    void fulRepositoryEnqueuesAndListsInstructionsForCard() {
        JsonFulInstructionRepository repository = new JsonFulInstructionRepository(directory.resolve("ful"));
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("ful-web-1"),
                CARD_NUMBER,
                FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(1000)),
                Optional.empty(),
                TEN_AM
        );
        ConcessionEntitlement concession = new ConcessionEntitlement(
                new DiscountEntitlement("16-plus"),
                Optional.of(LocalDate.parse("2026-12-31"))
        );
        FulInstruction concessionUpdate = new FulInstruction(
                new FulInstructionId("ful-web-concession"),
                CARD_NUMBER,
                FulInstructionType.CONCESSION_UPDATE,
                Optional.empty(),
                Optional.empty(),
                Optional.of(concession),
                TEN_AM.plusSeconds(1)
        );

        repository.enqueue(instruction);
        repository.enqueue(concessionUpdate);

        assertEquals(List.of(instruction, concessionUpdate), repository.allFor(CARD_NUMBER));
        assertEquals(List.of(instruction, concessionUpdate), repository.pendingFor(CARD_NUMBER, TEN_AM.plusSeconds(2)));
        assertEquals(concession, repository.allFor(CARD_NUMBER).get(1).concession().orElseThrow());
    }

    @Test
    void tapRepositoryAppendsRailwayDayJsonLines() throws Exception {
        JsonTapRecordRepository repository = new JsonTapRecordRepository(directory.resolve("tap-records"));
        repository.append(new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId("device-1"),
                DeviceClass.ENTRY_BARRIER,
                TEN_AM,
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.TOUCH_IN),
                Optional.of(new StationId("station-1")),
                Optional.empty(),
                List.of(),
                Optional.of(Money.ofPence(5000)),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        ));

        assertEquals(1, Files.list(directory.resolve("tap-records")).count());
        assertEquals(1, repository.recentFor(CARD_NUMBER, 8).size());
    }

    @Test
    void tapRepositoryReadsCardRangeChronologically() {
        JsonTapRecordRepository repository = new JsonTapRecordRepository(directory.resolve("tap-records"));
        repository.append(new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId("device-1"),
                DeviceClass.ENTRY_BARRIER,
                TEN_AM.minusSeconds(60),
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.TOUCH_IN),
                Optional.of(new StationId("station-1")),
                Optional.empty(),
                List.of(),
                Optional.of(Money.ofPence(5000)),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        ));
        repository.append(new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId("device-2"),
                DeviceClass.EXIT_BARRIER,
                TEN_AM.plusSeconds(60),
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.TOUCH_OUT),
                Optional.of(new StationId("station-2")),
                Optional.empty(),
                List.of(),
                Optional.of(Money.ofPence(3500)),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        ));

        List<FirmwareTapRecord> records = repository.between(CARD_NUMBER, TEN_AM.minusSeconds(120), TEN_AM.plusSeconds(120));

        assertEquals(List.of("device-1", "device-2"), records.stream().map(record -> record.deviceId().value()).toList());
        assertTrue(repository.between(CARD_NUMBER, TEN_AM.plusSeconds(120), TEN_AM.plusSeconds(240)).isEmpty());
    }

    @Test
    void pomHistoryEventRepositoryAppendsRailwayDayJsonLines() throws Exception {
        JsonPomHistoryEventRepository repository = new JsonPomHistoryEventRepository(directory.resolve("pom-history-events"));

        repository.append(PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM, Money.ofPence(500), new StationId("A")));

        assertEquals(1, Files.list(directory.resolve("pom-history-events")).count());
        assertEquals(1, repository.recentFor(CARD_NUMBER, 8).size());
    }

    @Test
    void pomHistoryEventRepositoryReadsCardRangeChronologically() {
        JsonPomHistoryEventRepository repository = new JsonPomHistoryEventRepository(directory.resolve("pom-history-events"));
        PomHistoryEvent topUp = PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM.minusSeconds(60), Money.ofPence(500), new StationId("A"));
        PomHistoryEvent refund = PomHistoryEvent.refund(CARD_NUMBER, TEN_AM.plusSeconds(60), Money.ofPence(200));
        repository.append(refund);
        repository.append(topUp);

        List<PomHistoryEvent> events = repository.between(CARD_NUMBER, TEN_AM.minusSeconds(120), TEN_AM.plusSeconds(120));

        assertEquals(List.of(topUp.eventId(), refund.eventId()), events.stream().map(PomHistoryEvent::eventId).toList());
        assertTrue(repository.between(CARD_NUMBER, TEN_AM.plusSeconds(120), TEN_AM.plusSeconds(240)).isEmpty());
    }

    @Test
    void travelcardProductRepositoryRoundTripsConfiguredProducts() {
        JsonTravelcardProductRepository repository = new JsonTravelcardProductRepository(directory.resolve("admin/travelcard-products.json"));

        assertTrue(repository.availableProducts().isEmpty());

        TravelcardProductConfiguration product = new TravelcardProductConfiguration(
                "z1_2_weekly",
                "Zones 1-2 weekly",
                ZoneSet.fromNumbers(1, 2),
                Money.ofPence(4520),
                7,
                true
        );
        repository.upsert(product);

        assertEquals(product, repository.findAvailable("z1_2_weekly").orElseThrow());
    }

    @Test
    void concessionClassRepositoryIncludesAdultAndRoundTripsConfiguredClasses() {
        JsonConcessionClassRepository repository = new JsonConcessionClassRepository(directory.resolve("admin/concession-classes.json"));

        assertEquals(List.of(ConcessionClassConfiguration.ADULT), repository.availableClasses());

        ConcessionClassConfiguration concessionClass = new ConcessionClassConfiguration(
                "child",
                "Child",
                new DiscountEntitlement("child"),
                Optional.empty(),
                true
        );
        repository.upsert(concessionClass);

        assertEquals(concessionClass, repository.findAvailable("child").orElseThrow());
        assertEquals(2, repository.availableClasses().size());
    }

    @Test
    void validationDeviceConfigurationRepositoryRoundTripsConfigurations() {
        JsonValidationDeviceConfigurationRepository repository = new JsonValidationDeviceConfigurationRepository(
                directory.resolve("devices/configurations.json")
        );
        ValidationDeviceConfiguration stationDevice = new ValidationDeviceConfiguration(
                "101",
                ValidationDeviceForm.ENTRY_BARRIER,
                ValidationDeviceMode.CONTINUATION_ENTRY,
                Optional.of(new StationId("A")),
                "Entry A",
                true,
                Optional.empty()
        );
        ValidationDeviceConfiguration busDevice = new ValidationDeviceConfiguration(
                "bus-7",
                ValidationDeviceForm.BUS_READER,
                ValidationDeviceMode.BUS,
                Optional.empty(),
                "Bus 7",
                true,
                Optional.of(new BusJourneyContext("bus-7", new RouteId("route-1"), "driver", "journey"))
        );

        repository.upsert(busDevice);
        repository.upsert(stationDevice);

        assertEquals(List.of("101", "bus-7"), repository.all().stream()
                .map(ValidationDeviceConfiguration::configurationNumber)
                .toList());
        assertEquals(DeviceClass.CONTINUATION_ENTRY_BARRIER, repository.find("101").orElseThrow().effectiveDeviceClass());
        assertEquals("bus-7", repository.find("bus-7").orElseThrow().busJourneyContext().orElseThrow().busId());

        repository.delete("101");

        assertTrue(repository.find("101").isEmpty());
    }

    @Test
    void gatelineSettingsRepositoryMissingFileReturnsEmptySettings() {
        JsonGatelineProcessingSettingsRepository repository = new JsonGatelineProcessingSettingsRepository(
                directory.resolve("gateline-linkages/config.json")
        );

        GatelineProcessingSettings settings = repository.load();

        assertTrue(settings.linkages().linkages().isEmpty());
        assertEquals(Duration.ZERO, settings.inGatelineExitAbsorptionWindow());
    }

    @Test
    void gatelineSettingsRepositoryRoundTripsSettings() {
        JsonGatelineProcessingSettingsRepository repository = new JsonGatelineProcessingSettingsRepository(
                directory.resolve("gateline-linkages/config.json")
        );
        GatelineProcessingSettings settings = new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(
                        new GatelineLinkage("wimbledon", new StationId("WIMBLEDON_RAIL"), new StationId("WIMBLEDON_TRAM"), true),
                        new GatelineLinkage("disabled", new StationId("A"), new StationId("B"), false)
                )),
                Duration.ofSeconds(90)
        );

        repository.save(settings);
        GatelineProcessingSettings loaded = repository.load();

        assertEquals(Duration.ofSeconds(90), loaded.inGatelineExitAbsorptionWindow());
        assertEquals(new StationId("WIMBLEDON_RAIL"), loaded.linkages().linkedRailStation(new StationId("WIMBLEDON_TRAM")).orElseThrow());
        assertTrue(loaded.linkages().linkedRailStation(new StationId("B")).isEmpty());
    }

    @Test
    void gatelineSettingsRepositoryFailsClosedForValidationWhenMalformed() {
        Path file = directory.resolve("gateline-linkages/config.json");
        JsonGatelineProcessingSettingsRepository repository = new JsonGatelineProcessingSettingsRepository(file);
        com.google.gson.JsonObject root = new com.google.gson.JsonObject();
        root.addProperty("schemaVersion", 1);
        root.addProperty("inGatelineExitAbsorptionWindowSeconds", 30);
        com.google.gson.JsonArray linkages = new com.google.gson.JsonArray();
        linkages.add(TicketingGson.create().toJsonTree(new GatelineLinkage(
                "one",
                new StationId("A"),
                new StationId("P"),
                true
        )));
        linkages.add(TicketingGson.create().toJsonTree(new GatelineLinkage(
                "two",
                new StationId("A"),
                new StationId("Q"),
                true
        )));
        root.add("linkages", linkages);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, TicketingGson.create().toJson(root));
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }

        assertThrows(IllegalStateException.class, repository::load);
        assertEquals(GatelineProcessingSettings.EMPTY, repository.loadForValidation());
    }

    private static void repositoryTestInstructionFile(Path file, FulInstructionId instructionId) {
        com.google.gson.JsonObject root = new com.google.gson.JsonObject();
        root.addProperty("schemaVersion", 1);
        com.google.gson.JsonArray instructions = new com.google.gson.JsonArray();
        instructions.add(TicketingGson.create().toJsonTree(new FulInstruction(
                instructionId,
                CARD_NUMBER,
                FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(1000)),
                Optional.empty(),
                TEN_AM.minusSeconds(60)
        )));
        root.add("instructions", instructions);
        root.add("applied", new com.google.gson.JsonObject());
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, TicketingGson.create().toJson(root));
        } catch (java.io.IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
