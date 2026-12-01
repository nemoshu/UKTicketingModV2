package uk.co.nemoshu.uk_ticketing_mod.core.history;

import uk.co.nemoshu.uk_ticketing_mod.core.common.*;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.*;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.*;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomJourneyHistoryProjector;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.*;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class HistoryFareAttributionIntegrationTest {
    @TempDir Path directory;
    private final BackOfficeJourneyHistoryProjector web = new BackOfficeJourneyHistoryProjector(new RailwayClock());
    private final PomJourneyHistoryProjector pom = new PomJourneyHistoryProjector(
            LocationDisplayNameResolver.raw());

    @Test
    void persistedRailCapAttributionAgreesAcrossBothDisplaysAndDailyTotal() {
        for (long alreadySpent : new long[]{370, 500, 590}) {
            Harness run = new Harness(initial(List.of(new CapLedger(new CapIdentity("off_peak"),
                    LocalDate.of(2026, 6, 17), Money.ofPence(alreadySpent), Optional.of(new Zone(2)))), List.of()));
            run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
            run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "P"), TEN_AM.plusSeconds(1200));
            List<FirmwareTapRecord> records = persisted(run);
            long charged = 590 - alreadySpent;
            BackOfficeHistoryItem journey = web.project(List.of(), records).get(0);
            assertEquals(Optional.of(Money.ofPence(charged)), journey.journeyCharge());
            assertEquals(alreadySpent > 370, journey.capReducedCharge());
            assertEquals(journey.capReducedCharge(), pom.project(List.of(), records).get(0).capReducedCharge());
            assertEquals(Money.ofPence(charged), view(web.project(List.of(), records)).dailyTotals().get(LocalDate.of(2026, 6, 17)));
            assertEquals(Money.ofPence(5000 - charged), run.store.find(CARD_1).orElseThrow().balance());
        }
    }

    @Test
    void extensionAndFreeControlsUseDecisionEvidenceNotZeroAmounts() {
        Harness extension = new Harness(initial(List.of(), List.of(travelcard(1, 2))));
        extension.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        extension.tap(device(DeviceClass.EXIT_BARRIER, "exit", "B"), TEN_AM.plusSeconds(1200));
        BackOfficeHistoryItem outside = web.project(List.of(), persisted(extension)).get(0);
        assertTrue(outside.travelcardExtensionCharged());
        assertFalse(outside.capReducedCharge());
        assertEquals(Optional.of(Money.ofPence(150)), outside.journeyCharge());

        Harness covered = new Harness(initial(List.of(), List.of(travelcard(1, 2))));
        covered.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        covered.tap(device(DeviceClass.EXIT_BARRIER, "exit", "P"), TEN_AM.plusSeconds(1200));
        BackOfficeHistoryItem free = web.project(List.of(), persisted(covered)).get(0);
        assertFalse(free.capReducedCharge());
        assertFalse(free.travelcardExtensionCharged());
        assertEquals(Optional.of(Money.ZERO), free.journeyCharge());

        Harness hopper = new Harness(initial(List.of(), List.of()));
        hopper.tap(bus("one", "one"), TEN_AM);
        hopper.tap(bus("two", "two"), TEN_AM.plusSeconds(600));
        List<FirmwareTapRecord> hopperRecords = persisted(hopper);
        assertTrue(pom.project(List.of(), hopperRecords).stream().noneMatch(PomHistoryRow::capReducedCharge));
        assertEquals(Money.ofPence(175), view(web.project(List.of(), hopperRecords)).dailyTotals().get(LocalDate.of(2026, 6, 17)));
    }

    @Test
    void compositeCountsRailAndTramOnceAndSurvivesJson() {
        Harness run = new Harness(initial(List.of(), List.of()), linked());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.PINK_READER, "pink", "Q"), TEN_AM.plusSeconds(300));
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(600));
        List<FirmwareTapRecord> records = persisted(run);
        List<BackOfficeHistoryItem> items = web.project(List.of(), records);
        assertEquals(2, items.size());
        assertEquals(Money.ofPence(395), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
        List<PomHistoryRow> rows = pom.project(List.of(), records);
        assertEquals(2, rows.size());
        assertTrue(rows.stream().anyMatch(row -> row.chargeDisplay().equals("£2.20")));
        assertTrue(rows.stream().anyMatch(row -> row.chargeDisplay().equals("£1.75")));
    }

    @Test
    void reversalDoesNotTransferRefundIntoNewJourneyOrDoubleCountOriginal() {
        Harness run = new Harness(initial(List.of(), List.of()), new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(new GatelineLinkage("A-P",
                        new StationId("A"), new StationId("P"), true))), Duration.ZERO));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(60));
        List<BackOfficeHistoryItem> items = web.project(List.of(), persisted(run));
        assertEquals(Money.ofPence(175), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
        BackOfficeHistoryItem cancellation = items.stream()
                .filter(item -> item.action().startsWith("Previous touch in cancelled")).findFirst().orElseThrow();
        assertEquals("Previous touch in cancelled, P tram stop", cancellation.action());
        assertEquals("+£6.95", cancellation.chargeDisplay());
        assertEquals("£50.00", cancellation.balanceDisplay());
        assertTrue(cancellation.journeyCharge().isEmpty());
        assertTrue(items.get(0).action().startsWith("Entered "));
        assertEquals("£1.75", items.get(0).chargeDisplay());
        assertTrue(items.stream().anyMatch(item -> item.action().equals("Touch in, A") && item.journeyCharge().isEmpty()));
        assertTrue(items.stream().noneMatch(item -> item.action().contains("[No touch-out]")));
        assertTrue(items.stream().anyMatch(item -> item.journeyCharge().equals(Optional.of(Money.ofPence(175)))));
    }

    @Test
    void sameStationRefundClosesPreviousJourneyInsteadOfReducingFreshEntryCharge() {
        Harness run = new Harness(initial(List.of(), List.of()));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "A"), TEN_AM.plusSeconds(60));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "fresh", "A"), TEN_AM.plusSeconds(600));
        List<BackOfficeHistoryItem> items = web.project(List.of(), persisted(run));
        assertEquals(2, items.size());
        assertEquals(Optional.of(Money.ofPence(695)), items.get(0).journeyCharge());
        assertEquals(Optional.of(Money.ZERO), items.get(1).journeyCharge());
        assertEquals(Money.ofPence(695), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
    }

    @Test
    void tramCancellationIsASeparateCreditBeforeTheNewRailDeposit() {
        Harness run = new Harness(initial(List.of(), List.of()), new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(new GatelineLinkage("A-P",
                        new StationId("A"), new StationId("P"), true))), Duration.ZERO));
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM);
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(60));
        List<BackOfficeHistoryItem> items = web.project(List.of(), persisted(run));
        var cancelled = items.stream().filter(item -> item.action().startsWith("Previous touch in cancelled"))
                .findFirst().orElseThrow();
        assertEquals("Previous touch in cancelled, A", cancelled.action());
        assertEquals("+£1.75", cancelled.chargeDisplay());
        assertEquals("£50.00", cancelled.balanceDisplay());
        assertTrue(cancelled.journeyCharge().isEmpty());
        assertEquals(Money.ofPence(695), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
        var entry = items.stream().filter(BackOfficeHistoryItem::framed).findFirst().orElseThrow();
        assertEquals("£6.95", entry.details().get(0).chargeDisplay());
        assertEquals("£43.05", entry.balanceDisplay());
    }

    @Test
    void sameStationRefundCrossingRailwayDayStaysWithEarlierJourney() {
        Instant boundary = Instant.parse("2026-06-17T03:30:00Z"); // 04:30 in London summer time
        Harness run = new Harness(initial(List.of(), List.of()));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), boundary.minusSeconds(120));
        run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "A"), boundary.minusSeconds(60));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "fresh", "A"), boundary.plusSeconds(300));

        List<FirmwareTapRecord> records = persisted(run);
        assertTrue(records.stream().flatMap(record -> record.balanceMovements().stream())
                .anyMatch(movement -> movement.reason().equals("SAME_STATION_REFUND")));
        List<BackOfficeHistoryItem> items = web.project(List.of(), records);
        BackOfficeHistoryPeriod period = new BackOfficeHistoryPeriod("both", "Both days",
                boundary.minusSeconds(86_400), boundary.plusSeconds(86_400));
        var totals = BackOfficeHistoryView.fromCompleteHistory(List.of(period), period, items).dailyTotals();
        assertEquals(2, items.size());
        assertEquals(Money.ZERO, totals.get(LocalDate.of(2026, 6, 16)));
        assertEquals(Money.ofPence(695), totals.get(LocalDate.of(2026, 6, 17)));
    }

    @Test
    void dailyTotalExcludesStandaloneAndCollectedCreditsAndKeepsFreeJourneyDay() {
        Harness run = new Harness(initial(List.of(), List.of(travelcard(1, 2))));
        run.store.addInstruction(new FulInstruction(new FulInstructionId("top-up"), CARD_1,
                FulInstructionType.TOP_UP, Optional.of(Money.ofPence(500)), Optional.empty(), TEN_AM));
        run.tap(bus("one", "one"), TEN_AM);
        List<PomHistoryEvent> events = List.of(PomHistoryEvent.topUp(CARD_1, TEN_AM.plusSeconds(1),
                Money.ofPence(500), Optional.of(Money.ofPence(6000)), new StationId("A")));
        List<BackOfficeHistoryItem> items = web.project(events, persisted(run));
        assertEquals(Money.ZERO, view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
        assertTrue(view(web.project(events, List.of())).dailyTotals().isEmpty());
    }

    private List<FirmwareTapRecord> persisted(Harness run) {
        JsonTapRecordRepository repository = new JsonTapRecordRepository(directory.resolve(UUID.randomUUID().toString()));
        run.store.tapRecords().forEach(repository::append);
        return repository.historyFor(CARD_1);
    }

    private static BackOfficeHistoryView view(List<BackOfficeHistoryItem> items) {
        BackOfficeHistoryPeriod period = new BackOfficeHistoryPeriod("test", "Test",
                TEN_AM.minusSeconds(3600), TEN_AM.plusSeconds(24 * 3600));
        return BackOfficeHistoryView.fromCompleteHistory(List.of(period), period, items);
    }

    private static OysterCardState initial(List<CapLedger> ledgers, List<TravelcardEntitlement> travelcards) {
        OysterCardState card = FirmwareFixtures.card(CARD_1, 5000, travelcards);
        return new OysterCardState(card.cardNumber(), card.internalId(), card.balance(), false,
                card.concessionEntitlement(), card.travelcards(), card.journeyState(), ledgers, card.hopperState(),
                card.appliedFulInstructionIds(), card.lastSuccessfulTap());
    }

    private static TravelcardEntitlement travelcard(int... zones) {
        return new TravelcardEntitlement(ZoneSet.fromNumbers(zones), LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
    }

    private static GatelineProcessingSettings linked() {
        return new GatelineProcessingSettings(new GatelineLinkageSet(List.of(new GatelineLinkage("P-P",
                new StationId("P"), new StationId("P"), true))), Duration.ZERO);
    }

    private static final class Harness {
        private final InMemoryFirmwareStore store = new InMemoryFirmwareStore();
        private final DefaultTicketValidationFirmware firmware;

        Harness(OysterCardState initial) {
            store.putCard(initial);
            firmware = new DefaultTicketValidationFirmware(store, store, store, store, store,
                    new DefaultOysterCore(), fareFinder());
        }

        Harness(OysterCardState initial, GatelineProcessingSettings settings) {
            store.putCard(initial);
            firmware = new DefaultTicketValidationFirmware(store, store, store, store, store,
                    new DefaultOysterCore(), fareFinder(), () -> settings);
        }

        void tap(DeviceConfiguration device, Instant time) {
            assertEquals(0, firmware.processInteraction(new ValidationInteraction(
                    List.of(PresentedTicketingMedium.oyster(CARD_1)), device, time)).resultCode());
        }
    }
}
