package uk.co.nemoshu.uk_ticketing_mod.core.history;

import com.google.gson.JsonParser;
import uk.co.nemoshu.uk_ticketing_mod.core.common.*;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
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
        var tram = items.stream().filter(item -> item.action().equals("Entered P tram stop"))
                .findFirst().orElseThrow();
        assertEquals("£1.75", tram.chargeDisplay());
        assertEquals("£48.25", tram.balanceDisplay());
        assertEquals(Optional.of(Money.ZERO), tram.journeyCharge());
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
    void freeRailEntryCancelledByATramAtTheSameInstantKeepsBothBalances() {
        Harness run = new Harness(initial(List.of(), List.of(travelcard(1, 2))), linkedAtOrigin());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM);

        var items = web.project(List.of(), persisted(run));
        assertEquals(List.of("Entered P tram stop", "Previous touch in cancelled, P tram stop", "Touch in, A"),
                items.stream().map(BackOfficeHistoryItem::action).toList());
        assertEquals(List.of("£1.75", "£0.00", "£0.00"),
                items.stream().map(BackOfficeHistoryItem::chargeDisplay).toList());
        assertEquals(List.of("£48.25", "£50.00", "£50.00"),
                items.stream().map(BackOfficeHistoryItem::balanceDisplay).toList());
        assertEquals(Money.ofPence(175), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
    }

    @Test
    void tiedCombinedTapAndReversalShowTheLastAppliedEntryFirst() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        Instant tied = TEN_AM.plusSeconds(600);
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.PINK_READER, "trace", "Q"), TEN_AM.plusSeconds(300));
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), tied);
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), tied);

        var items = web.project(List.of(), persisted(run));
        assertEquals(List.of("A to [No touch-out]", "Previous touch in cancelled, A",
                "Entered P tram stop", "A to P"), items.stream().map(BackOfficeHistoryItem::action).toList());
        assertEquals(List.of("£6.95", "+£1.75", "£1.75", "£2.00"),
                items.stream().map(BackOfficeHistoryItem::chargeDisplay).toList());
        assertEquals(List.of("£41.05", "£48.00", "£46.25", "£48.00"),
                items.stream().map(BackOfficeHistoryItem::balanceDisplay).toList());
        assertEquals(3, items.get(3).details().size());
        assertEquals(Money.ofPence(895), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
    }

    @Test
    void cancelledFreeTramShowsTheUnchangedBalanceBeforeTheNewDeposit() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(bus("bus", "route"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(300));
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(600));

        var items = web.project(List.of(), persisted(run));
        assertEquals(4, items.size());
        assertEquals("£41.30", items.get(0).balanceDisplay());
        assertEquals("Previous touch in cancelled, A", items.get(1).action());
        assertEquals("£0.00", items.get(1).chargeDisplay());
        assertEquals("£48.25", items.get(1).balanceDisplay());
        assertTrue(items.get(1).journeyCharge().isEmpty());
        assertEquals("£48.25", items.get(2).balanceDisplay());
    }

    @Test
    void refusedFreshEntryKeepsTheZeroCancellationButNoRefusalRow() {
        Harness run = new Harness(FirmwareFixtures.card(CARD_1, 374, List.of()), linkedAtOrigin());
        run.tap(bus("bus", "route"), TEN_AM);
        Instant tied = TEN_AM.plusSeconds(300);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), tied);
        assertEquals(36, run.present(device(DeviceClass.CONTINUATION_EXIT_VALIDATOR, "exit", "A"), tied));

        var items = web.project(List.of(), persisted(run));
        assertEquals(List.of("Previous touch in cancelled, A", "Entered P tram stop", "Bus journey, route route-1"),
                items.stream().map(BackOfficeHistoryItem::action).toList());
        assertEquals(List.of("£0.00", "£0.00", "£1.75"),
                items.stream().map(BackOfficeHistoryItem::chargeDisplay).toList());
        assertTrue(items.stream().allMatch(item -> item.balanceDisplay().equals("£1.99")));
        assertEquals(Money.ofPence(175), view(items).dailyTotals().get(LocalDate.of(2026, 6, 17)));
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

    @Test
    void freshEntrySeparatesTheCreditReturnedDepositAndNewDebit() {
        Harness run = new Harness(initial(List.of(), List.of()));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "A"), TEN_AM.plusSeconds(60));
        addFivePounds(run);
        run.tap(device(DeviceClass.ENTRY_BARRIER, "fresh", "A"), TEN_AM.plusSeconds(120));

        assertMachine(run, List.of("A", "Pay As You Go, A", "A to A"),
                List.of("£6.95", "+£5.00", "£0.00"), List.of("£48.05", "£48.05", "£55.00"),
                List.of("10:02", "", "10:01"));
    }

    @Test
    void freshJourneySettlesAtItsOwnFareAfterReturningThePreviousDeposit() {
        Harness run = new Harness(initial(List.of(), List.of()));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "A"), TEN_AM.plusSeconds(60));
        run.tap(device(DeviceClass.ENTRY_BARRIER, "fresh", "A"), TEN_AM.plusSeconds(120));
        run.tap(device(DeviceClass.PINK_READER, "trace", "Q"), TEN_AM.plusSeconds(180));
        run.tap(device(DeviceClass.EXIT_BARRIER, "destination", "P"), TEN_AM.plusSeconds(240));

        assertMachine(run, List.of("A to P", "A to A"), List.of("£2.20", "£0.00"),
                List.of("£47.80", "£50.00"), List.of("10:04", "10:01"));
    }

    @Test
    void linkedTramReplacesTheEntryChargeWithoutAnIncompleteRailJourney() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(300));

        assertMachine(run, List.of("No. TRAM Tram", "A"), List.of("£1.75", "£0.00"),
                List.of("£48.25", "£50.00"), List.of("10:05", ""));
    }

    @Test
    void linkedRailExitIncludesTheReversedTramInTheSameJourney() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM);
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(60));
        run.tap(device(DeviceClass.PINK_READER, "trace", "Q"), TEN_AM.plusSeconds(120));
        run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "P"), TEN_AM.plusSeconds(180));

        assertMachine(run, List.of("A to P", "No. TRAM Tram"), List.of("£2.20", "£0.00"),
                List.of("£47.80", "£50.00"), List.of("10:03", ""));
    }

    @Test
    void linkedFreeTramUsesTheReversalReferenceEvenWithoutAMoneyMovement() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(bus("bus", "route"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(300));
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(600));

        assertMachine(run, List.of("A", "No. TRAM Tram", "Bus journey, route route-1"),
                List.of("£6.95", "£0.00", "£1.75"), List.of("£41.30", "£48.25", "£48.25"),
                List.of("10:10", "", "10:00"));
    }

    @Test
    void collectedCreditBetweenTramAndRailLeavesTheJourneysSeparate() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM);
        addFivePounds(run);
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(300));

        assertMachine(run, List.of("A", "Pay As You Go, A", "No. TRAM Tram"),
                List.of("£6.95", "+£5.00", "£1.75"), List.of("£46.30", "£53.25", "£48.25"),
                List.of("10:05", "", "10:00"));
    }

    @Test
    void tiedNewEntryPrecedesTheFreeTramPartItReversed() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(bus("bus", "route"), TEN_AM);
        Instant tied = TEN_AM.plusSeconds(300);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), tied);
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), tied);

        assertMachine(run, List.of("A", "No. TRAM Tram", "Bus journey, route route-1"),
                List.of("£6.95", "£0.00", "£1.75"), List.of("£41.30", "£48.25", "£48.25"),
                List.of("10:05", "", "10:00"));
    }

    @Test
    void tiedJourneyAndSevenCreditsDisplaceBothPartsOfThePreviousTap() {
        for (long gap : List.of(0L, 1L, 1_000_000_000L)) {
            Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
            Instant tied = TEN_AM.plusSeconds(600);
            run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
            run.tap(device(DeviceClass.PINK_READER, "trace", "Q"), TEN_AM.plusSeconds(300));
            run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), tied);
            for (int i = 0; i < 7; i++) {
                run.store.addInstruction(new FulInstruction(new FulInstructionId("add-" + i), CARD_1,
                        FulInstructionType.TOP_UP, Optional.of(Money.ofPence(100)), Optional.empty(), tied.minusSeconds(7 - i)));
            }
            run.tap(device(DeviceClass.PINK_READER, "pink", "A"), tied.plusNanos(gap));

            var rows = pom.project(List.of(), persisted(run), run.store.find(CARD_1).orElseThrow().journeyState());
            assertEquals(8, rows.size());
            assertEquals("A", rows.get(0).action());
            assertEquals("£6.95", rows.get(0).chargeDisplay());
            assertTrue(rows.subList(1, 8).stream().allMatch(row ->
                    row.action().equals("Pay As You Go, A") && row.chargeDisplay().equals("+£1.00")));
            assertEquals(List.of("£46.30", "£53.25", "£52.25", "£51.25", "£50.25", "£49.25", "£48.25", "£47.25"),
                    rows.stream().map(PomHistoryRow::balanceDisplay).toList());
        }
    }

    @Test
    void tiedRailReversalKeepsTheNewTramChargeAboveTheEarlierRailPart() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM);

        assertMachine(run, List.of("No. TRAM Tram", "A"), List.of("£1.75", "£0.00"),
                List.of("£48.25", "£50.00"), List.of("10:00", ""));
    }

    @Test
    void combinedExitShowsTheTramFareAboveTheIntactEarlierRailGroup() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(300));
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(600));
        run.tap(device(DeviceClass.TRAM_READER, "combined", "P"), TEN_AM.plusSeconds(900));

        assertMachine(run, List.of("No. TRAM Tram", "A to P", "No. TRAM Tram", "A"),
                List.of("£1.75", "£2.00", "£0.00", "£0.00"),
                List.of("£46.25", "£48.00", "£50.00", "£50.00"),
                List.of("10:15", "", "", ""));
    }

    @Test
    void successiveReversalsKeepTheTwoPartsOfACombinedTouchInDifferentJourneys() {
        Harness run = new Harness(initial(List.of(), List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(300));
        run.tap(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(600));
        run.tap(device(DeviceClass.TRAM_READER, "combined", "P"), TEN_AM.plusSeconds(900));
        run.tap(device(DeviceClass.PINK_READER, "next", "A"), TEN_AM.plusSeconds(1200));

        assertMachine(run, List.of("A", "No. TRAM Tram", "A to P", "No. TRAM Tram", "A"),
                List.of("£6.95", "£0.00", "£2.00", "£0.00", "£0.00"),
                List.of("£41.05", "£48.00", "£48.00", "£50.00", "£50.00"),
                List.of("10:20", "", "10:15", "", ""));
    }

    private static void addFivePounds(Harness run) {
        run.store.addInstruction(new FulInstruction(new FulInstructionId("credit"), CARD_1,
                FulInstructionType.TOP_UP, Optional.of(Money.ofPence(500)), Optional.empty(), TEN_AM.plusSeconds(90)));
    }

    private void assertMachine(Harness run, List<String> actions, List<String> charges,
                               List<String> balances, List<String> times) {
        var rows = pom.project(List.of(), persisted(run), run.store.find(CARD_1).orElseThrow().journeyState());
        assertEquals(actions, rows.stream().map(PomHistoryRow::action).toList());
        assertEquals(charges, rows.stream().map(PomHistoryRow::chargeDisplay).toList());
        assertEquals(balances, rows.stream().map(PomHistoryRow::balanceDisplay).toList());
        assertEquals(times, rows.stream().map(PomHistoryRow::time).toList());
        assertFalse(rows.stream().anyMatch(PomHistoryRow::incomplete));
    }

    @Test
    void refusedReentryReturnsTheDepositToTheEarlierSameStationJourney() {
        Harness run = afterSameStationExit();
        assertEquals(36, run.present(device(DeviceClass.ENTRY_BARRIER, "next", "B"), TEN_AM.plusSeconds(1200)));
        assertOnlySettledJourney(run, "SAME_STATION_REFUND", "A to A", "£0.00", "£2.00");
    }

    @Test
    void topUpBeforeTheRefundKeepsItsOwnBalanceOnRefusedReentry() {
        Harness run = afterSameStationExit();
        run.store.addInstruction(new FulInstruction(new FulInstructionId("credit"), CARD_1,
                FulInstructionType.TOP_UP, Optional.of(Money.ofPence(20)), Optional.empty(), TEN_AM.plusSeconds(90)));
        assertEquals(36, run.present(device(DeviceClass.ENTRY_BARRIER, "next", "B"), TEN_AM.plusSeconds(1200)));

        var rows = pom.project(List.of(), persisted(run));
        assertEquals(List.of("Pay As You Go, B", "A to A"),
                rows.stream().map(PomHistoryRow::action).toList());
        assertEquals(List.of("+£0.20", "£0.00"), rows.stream().map(PomHistoryRow::chargeDisplay).toList());
        assertEquals(List.of("-£4.75", "£2.20"), rows.stream().map(PomHistoryRow::balanceDisplay).toList());
    }

    private static Harness afterSameStationExit() {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        input.getAsJsonArray("entryCharges").add(JsonParser.parseString("""
                {"station":"B","discount":"adult","peakStatus":"OFF_PEAK","chargePence":695,"thresholdPence":240}
                """));
        Harness run = new Harness(FirmwareFixtures.card(CARD_1, 200, List.of()), linked(), input.toString());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.EXIT_BARRIER, "exit", "A"), TEN_AM.plusSeconds(60));
        return run;
    }

    @Test
    void refusedRailEntryReversesTheLinkedTramCharge() {
        Harness run = new Harness(FirmwareFixtures.card(CARD_1, 199, List.of()), linkedAtOrigin());
        run.tap(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM);
        assertEquals(36, run.present(device(DeviceClass.PINK_READER, "pink", "A"), TEN_AM.plusSeconds(60)));
        assertOnlySettledJourney(run, "TRAM_TOUCH_REVERSAL", "No. TRAM Tram", "£0.00", "£1.99");
    }

    @Test
    void refusedTramReversesOnlyTheLinkedRailEntry() {
        Harness run = withoutTramFare(linkedAtOrigin());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        assertNotEquals(0, run.present(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(60)));
        assertOnlySettledJourney(run, "RAIL_ENTRY_REVERSAL", "A to [No touch-out]", "£0.00", "£50.00");
    }

    @Test
    void refusedTramStillClosesTheRailJourneyAndKeepsItsFare() {
        Harness run = withoutTramFare(linked());
        run.tap(device(DeviceClass.ENTRY_BARRIER, "entry", "A"), TEN_AM);
        run.tap(device(DeviceClass.PINK_READER, "pink", "Q"), TEN_AM.plusSeconds(300));
        assertNotEquals(0, run.present(device(DeviceClass.TRAM_READER, "tram", "P"), TEN_AM.plusSeconds(600)));
        assertOnlySettledJourney(run, "RAIL_FARE_ADJUSTMENT", "A to P", "£2.20", "£47.80");
    }

    private static Harness withoutTramFare(GatelineProcessingSettings settings) {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        input.getAsJsonArray("busTramFares").remove(1);
        return new Harness(initial(List.of(), List.of()), settings, input.toString());
    }

    private static GatelineProcessingSettings linkedAtOrigin() {
        return new GatelineProcessingSettings(new GatelineLinkageSet(List.of(new GatelineLinkage("A-P",
                new StationId("A"), new StationId("P"), true))), Duration.ZERO);
    }

    private void assertOnlySettledJourney(Harness run, String movement, String previous,
                                               String fare, String balance) {
        var records = persisted(run);
        var rejected = records.stream().filter(record -> record.resultCode() != 0).findFirst().orElseThrow();
        assertEquals(List.of(movement), rejected.balanceMovements().stream().map(BalanceMovement::reason).toList());
        var rows = pom.project(List.of(), records);
        assertEquals(List.of(previous), rows.stream().map(PomHistoryRow::action).toList());
        assertEquals(List.of(fare), rows.stream().map(PomHistoryRow::chargeDisplay).toList());
        assertEquals(List.of(balance), rows.stream().map(PomHistoryRow::balanceDisplay).toList());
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

        Harness(OysterCardState initial, GatelineProcessingSettings settings, String snapshot) {
            store.putCard(initial);
            var finder = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot(snapshot))));
            firmware = new DefaultTicketValidationFirmware(store, store, store, store, store,
                    new DefaultOysterCore(), finder, () -> settings);
        }

        void tap(DeviceConfiguration device, Instant time) {
            assertEquals(0, present(device, time));
        }

        int present(DeviceConfiguration device, Instant time) {
            return firmware.processInteraction(new ValidationInteraction(
                    List.of(PresentedTicketingMedium.oyster(CARD_1)), device, time)).resultCode();
        }
    }
}
