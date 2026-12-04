package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.MaximumJourneyTimeQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.OsiLinkQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TimeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TicketMediumClass;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.CapLedger;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JournaledFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFirmwareStateRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFirmwareTransaction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Expected-value witnesses only. No agent or Minecraft process is used by these tests. */
final class RoundCTimeFixtureTest {
    static final String SHA256 = "94dc52999e2109f523440eb32ecb79889cf087f9c6bdd3511511740f8fd837f9";
    @TempDir
    Path root;

    private Harness open() throws Exception {
        var world = new WorldTicketingDirectory(root);
        var store = new JsonFareDataSnapshotStore(world.fareDataDirectory());
        if (store.catalogue().isEmpty()) {
            var entry = store.publishStrictAdminSubmission(RoundCTimeFixture.snapshotJson());
            assertEquals(SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(world.fareDataDirectory().resolve(entry.file())))));
        }
        var cards = new JsonOysterCardRepository(world.cardsDirectory());
        var ful = new JsonFulInstructionRepository(world.fulDirectory());
        var states = new JsonFirmwareStateRepository(world.firmwareDirectory());
        var taps = new JsonTapRecordRepository(world.tapRecordsDirectory());
        var finder = new DefaultFareFinderCore(world.fareDataDirectory());
        var transaction = new JsonFirmwareTransaction(JournaledFileStore.forRoot(root), cards, ful, states, taps);
        var firmware = new DefaultTicketValidationFirmware(cards, ful, states, taps, transaction, new DefaultOysterCore(), finder);
        return new Harness(cards, taps, finder, firmware);
    }

    @Test
    void fixturePublicationRefusesAnUnmarkedOrAlreadyUsedWorldBeforeChangingItsTariff() throws Exception {
        Path world = root.resolve("world");
        Files.createDirectories(world);
        assertThrows(java.io.IOException.class, () -> RoundCTimeFixture.main(new String[]{"publish", world.toString()}));
        Files.writeString(world.resolve("ROUND-C-TEST-ONLY"), "UKTM ROUND C DISPOSABLE WORLD ONLY\n");
        new JsonOysterCardRepository(world.resolve("cards")).save(FirmwareFixtures.card(new CardNumber("used"), 5000));
        assertThrows(IllegalArgumentException.class, () -> RoundCTimeFixture.main(new String[]{"publish", world.toString()}));
        assertFalse(Files.exists(world.resolve("fare-data")));
        assertThrows(IllegalArgumentException.class, () -> RoundCTimeFixture.main(new String[]{"export", world.toString()}));
    }

    @Test
    void frozenFixtureHasExactMjtsAndNoOsiBetweenTheTestStations() throws Exception {
        Harness h = open();
        for (String destination : List.of("MYE", "HAT", "MYI", "MDN")) {
            long seconds = destination.equals("MYE") ? 2400 : destination.equals("HAT") ? 600 : 3600;
            var mjt = h.finder.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(new StationId("MYE"),
                    new StationId(destination), LocalDate.of(2026, 11, 3))).candidates().get(0).value();
            for (TimeCategory category : TimeCategory.values()) {
                assertEquals(Duration.ofSeconds(seconds), mjt.duration(category).orElseThrow());
            }
        }
        assertTrue(h.finder.queryOsiLink(new OsiLinkQuery(new StationId("MYE"), new StationId("HAT"),
                LocalDate.of(2026, 11, 3))).candidates().isEmpty());
    }

    @Test
    void c1SameStationThresholdsAndTheOverThirtyMinuteFallbackAreWitnessed() throws Exception {
        Harness h = open();
        String[] times = {"11:00:00", "11:10:00", "11:20:00", "12:00:00"};
        long[] elapsed = {119, 120, 1800, 1801};
        for (int i = 0; i < elapsed.length; i++) {
            CardNumber card = h.fresh("C1-" + i);
            Instant entry = at("2026-11-03", times[i]);
            h.tap(card, DeviceClass.ENTRY_BARRIER, "MYE", entry);
            h.tap(card, DeviceClass.EXIT_BARRIER, "MYE", entry.plusSeconds(elapsed[i]));
            OysterTapAction action = h.taps.historyFor(card).get(0).oysterTapAction().orElseThrow();
            if (elapsed[i] > 1800) {
                assertEquals(4100, h.card(card).balance().pence());
                assertTrue(h.card(card).journeyState().isEmpty());
                assertEquals(OysterTapAction.INCOMPLETE_EXIT_CHARGE, action);
            } else {
                assertEquals(i == 0 ? 4500 : 4800, h.card(card).balance().pence());
                assertEquals(i == 0, h.card(card).journeyState().orElseThrow().active());
                assertEquals(OysterTapAction.SAME_STATION_EXIT, action);
            }
        }
    }

    @Test
    void c1RetainedDepositRefundIncludesFortyFiveMinutesButNotFortyFiveMinutesAndOneSecond() throws Exception {
        Harness h = open();
        for (int extra = 0; extra <= 1; extra++) {
            CardNumber card = h.fresh("C1-retained-" + extra);
            Instant entry = at("2026-11-03", extra == 0 ? "11:00:00" : "11:30:00");
            h.tap(card, DeviceClass.ENTRY_BARRIER, "MYE", entry);
            h.tap(card, DeviceClass.EXIT_BARRIER, "MYE", entry.plusSeconds(119));
            h.tap(card, DeviceClass.ENTRY_BARRIER, "HAT", entry.plusSeconds(119 + 2700 + extra));
            assertEquals(extra == 0 ? 4500 : 4000, h.card(card).balance().pence());
            assertEquals(new StationId("HAT"), h.card(card).journeyState().orElseThrow().origin());
            var movements = h.taps.historyFor(card).get(0).balanceMovements();
            assertEquals(extra == 0 ? List.of("SAME_STATION_REFUND", "ENTRY_CHARGE") : List.of("ENTRY_CHARGE"),
                    movements.stream().map(value -> value.reason()).toList());
        }
    }

    @Test
    void c1AtMjtIsNormalAndOneSecondAfterChargesTheNoEntryExitRoute() throws Exception {
        Harness h = open();
        for (int extra = 0; extra <= 1; extra++) {
            CardNumber card = h.fresh("C1-MJT-" + extra);
            Instant entry = at("2026-11-03", extra == 0 ? "13:00:00" : "13:20:00");
            h.tap(card, DeviceClass.ENTRY_BARRIER, "MYE", entry);
            var result = h.tap(card, DeviceClass.EXIT_BARRIER, "HAT", entry.plusSeconds(600 + extra));
            assertEquals(extra == 0 ? 4800 : 4100, h.card(card).balance().pence());
            assertEquals(extra == 0 ? "Exit £48.00 (£2.00)" : "Exit £41.00 (£4.00)", result.displayText().orElseThrow());
            assertEquals(extra == 0 ? OysterTapAction.TOUCH_OUT : OysterTapAction.INCOMPLETE_EXIT_CHARGE,
                    h.taps.historyFor(card).get(0).oysterTapAction().orElseThrow());
        }
    }

    @Test
    void c2IndependentRunningZonesSurfaceContributionsPeakAndOffPeakHeadroom() throws Exception {
        Harness h = open();
        CardNumber card = h.fresh("C2");
        h.rail(card, "MYI", at("2026-11-03", "10:00:00"), 300);
        h.spent(card, "all_day", 300, 2);
        h.spent(card, "off_peak", 300, 2);
        h.rail(card, "MDN", at("2026-11-03", "11:00:00"), 500);
        h.spent(card, "weekly", 800, 4);
        DeviceConfiguration bus = new DeviceConfiguration(new DeviceId("C2-bus"), DeviceClass.BUS_READER, Optional.empty(),
                Set.of(TicketMediumClass.OYSTER), Optional.of(new BusJourneyContext("C2-bus", new RouteId(RoundCTimeFixture.BUS_ROUTE), "TEST", "C2-journey")));
        h.interact(card, bus, at("2026-11-03", "12:30:00"));
        h.spent(card, "all_day", 975, 4);
        h.tap(card, DeviceClass.TRAM_READER, RoundCTimeFixture.TRAM_STOP, at("2026-11-03", "13:40:00"));
        for (String identity : List.of("all_day", "off_peak", "weekly")) {
            h.spent(card, identity, 1150, 4);
        }
        assertTrue(h.ledger(card, "bus_tram_daily").runningMaximumZone().isEmpty());
        assertEquals(350, h.ledger(card, "bus_tram_daily").spentTotal().pence());
        h.rail(card, "MDN", at("2026-11-03", "16:10:00"), 600);
        h.spent(card, "all_day", 1750, 4);
        h.spent(card, "off_peak", 1150, 4);
        h.spent(card, "weekly", 1750, 4);
        h.rail(card, "HAT", at("2026-11-03", "19:00:00"), 50);
        h.spent(card, "off_peak", 1200, 4);
        h.spent(card, "all_day", 1800, 4);
        h.spent(card, "weekly", 1800, 4);
        h.rail(card, "HAT", at("2026-11-03", "19:02:00"), 0);
        assertEquals(3200, h.card(card).balance().pence());
    }

    @Test
    void c3LedgersAreBuiltByTapsAndResetOnMondayButTheWeeklyCapSurvivesMidweek() throws Exception {
        Harness h = open();
        CardNumber card = h.fresh("C3");
        for (int i = 0; i < 3; i++) {
            h.rail(card, "HAT", at("2026-11-01", "12:00:00").plusSeconds(i * 120), 200);
        }
        h.spent(card, "all_day", 600, 1);
        h.spent(card, "off_peak", 600, 1);
        assertEquals(LocalDate.of(2026, 10, 26), h.ledger(card, "weekly").windowStart());
        h.railFor(card, "HAT", at("2026-11-02", "04:29:30"), 15, 0);
        assertEquals(LocalDate.of(2026, 11, 1), h.ledger(card, "all_day").windowStart());
        h.railFor(card, "HAT", at("2026-11-02", "04:30:00"), 15, 200);
        h.spent(card, "all_day", 200, 1);
        h.spent(card, "weekly", 200, 1);
        assertEquals(LocalDate.of(2026, 11, 2), h.ledger(card, "weekly").windowStart());
        assertEquals(0, h.ledger(card, "off_peak").spentTotal().pence());
        assertTrue(h.ledger(card, "off_peak").runningMaximumZone().isEmpty());
        for (int i = 0; i < 2; i++) {
            h.rail(card, "HAT", at("2026-11-02", "12:00:00").plusSeconds(i * 120), 200);
        }
        for (int i = 0; i < 3; i++) {
            h.rail(card, "HAT", at("2026-11-03", "12:00:00").plusSeconds(i * 120), i < 2 ? 200 : 0);
        }
        h.spent(card, "weekly", 1000, 1);
        h.spent(card, "all_day", 400, 1);
        h.railFor(card, "HAT", at("2026-11-04", "04:29:30"), 15, 0);
        assertEquals(LocalDate.of(2026, 11, 3), h.ledger(card, "all_day").windowStart());
        h.railFor(card, "HAT", at("2026-11-04", "04:30:00"), 15, 0);
        h.spent(card, "weekly", 1000, 1);
        h.spent(card, "all_day", 0, 1);
        assertEquals(LocalDate.of(2026, 11, 4), h.ledger(card, "all_day").windowStart());
        assertEquals(LocalDate.of(2026, 11, 2), h.ledger(card, "weekly").windowStart());
        assertEquals(3400, h.card(card).balance().pence());
    }

    @Test
    void supersedingStraddlingJourneyWitnessUsesOriginalTouchInDayAndWeek() throws Exception {
        Harness h = open();
        CardNumber card = h.fresh("window-key-witness-only");
        h.railFor(card, "HAT", at("2026-11-02", "04:29:50"), 20, 200);
        assertEquals(LocalDate.of(2026, 11, 1), h.ledger(card, "all_day").windowStart());
        assertEquals(LocalDate.of(2026, 10, 26), h.ledger(card, "weekly").windowStart());
        h.spent(card, "off_peak", 200, 1);
    }

    @Test
    void c3dCrossDaySettlementUsesSundayHeadroomAndSurvivesRepositoryReopening() throws Exception {
        Harness h = open();
        CardNumber card = h.fresh("C3d");
        h.rail(card, "HAT", at("2026-11-01", "12:00:00"), 200);
        h.rail(card, "HAT", at("2026-11-01", "12:02:00"), 200);
        DeviceConfiguration bus = new DeviceConfiguration(new DeviceId("C3d-bus"), DeviceClass.BUS_READER, Optional.empty(),
                Set.of(TicketMediumClass.OYSTER), Optional.of(new BusJourneyContext("C3d-bus", new RouteId(RoundCTimeFixture.BUS_ROUTE), "TEST", "C3d-journey")));
        h.interact(card, bus, at("2026-11-01", "13:30:00"));
        for (String identity : List.of("all_day", "off_peak", "weekly")) {
            h.spent(card, identity, 575, 1);
        }
        assertEquals(4425, h.card(card).balance().pence());
        h.tap(card, DeviceClass.ENTRY_BARRIER, "MYE", at("2026-11-02", "04:29:50"));
        assertEquals(3925, h.card(card).balance().pence());
        for (String identity : List.of("all_day", "off_peak", "weekly")) {
            h.spent(card, identity, 575, 1);
        }
        h = open();
        var exit = h.tap(card, DeviceClass.EXIT_BARRIER, "HAT", at("2026-11-02", "04:30:10"));
        assertEquals("Exit £44.00 (£0.25)", exit.displayText().orElseThrow());
        assertEquals(4400, h.card(card).balance().pence());
        for (String identity : List.of("all_day", "off_peak", "weekly")) {
            h.spent(card, identity, 600, 1);
        }
        assertEquals(175, h.ledger(card, "bus_tram_daily").spentTotal().pence());
        assertEquals(LocalDate.of(2026, 11, 1), h.ledger(card, "all_day").windowStart());
        assertEquals(LocalDate.of(2026, 11, 1), h.ledger(card, "off_peak").windowStart());
        assertEquals(LocalDate.of(2026, 10, 26), h.ledger(card, "weekly").windowStart());
        assertTrue(h.card(card).capLedgers().stream().noneMatch(ledger -> ledger.windowStart().equals(LocalDate.of(2026, 11, 2))));
        var assessment = h.taps.historyFor(card).get(0).fareAssessments().get(0);
        assertEquals(200, assessment.uncappedTotalFare().pence());
        assertEquals(25, assessment.committedFareAfter().pence());
        assertEquals(at("2026-11-02", "04:29:50"), assessment.journeyStartedAt());
        assertEquals(at("2026-11-02", "04:30:10"), assessment.assessedAt());
        h.railFor(card, "HAT", at("2026-11-02", "04:31:00"), 15, 200);
        h.spent(card, "all_day", 200, 1);
        h.spent(card, "weekly", 200, 1);
        assertEquals(LocalDate.of(2026, 11, 2), h.ledger(card, "weekly").windowStart());
        assertEquals(0, h.ledger(card, "off_peak").spentTotal().pence());
        assertEquals(4200, h.card(card).balance().pence());
    }

    private static Instant at(String date, String time) {
        return Instant.parse(date + "T" + time + "Z");
    }

    private record Harness(JsonOysterCardRepository cards, JsonTapRecordRepository taps,
                           DefaultFareFinderCore finder, DefaultTicketValidationFirmware firmware) {
        CardNumber fresh(String id) {
            var card = new CardNumber(id);
            cards.save(FirmwareFixtures.card(card, 5000));
            assertTrue(card(card).capLedgers().isEmpty());
            return card;
        }

        OysterCardState card(CardNumber card) { return cards.find(card).orElseThrow(); }

        CapLedger ledger(CardNumber card, String identity) {
            return card(card).capLedgers().stream().filter(value -> value.capIdentity().equals(new CapIdentity(identity))).findFirst().orElseThrow();
        }

        void spent(CardNumber card, String identity, long amount, int zone) {
            assertEquals(amount, ledger(card, identity).spentTotal().pence(), identity);
            assertEquals(zone, ledger(card, identity).runningMaximumZone().orElseThrow().number(), identity);
        }

        ValidationResult tap(CardNumber card, DeviceClass type, String station, Instant when) {
            return interact(card, FirmwareFixtures.device(type, type + "-" + station, station), when);
        }

        ValidationResult interact(CardNumber card, DeviceConfiguration device, Instant when) {
            var result = firmware.processInteraction(new ValidationInteraction(List.of(PresentedTicketingMedium.oyster(card)), device, when));
            assertEquals(0, result.resultCode(), card + " " + when + " " + result);
            System.out.println(card.value() + " " + when + " " + device.deviceClass() + " "
                    + result.displayText().orElse("") + " balance=" + card(card).balance().pence());
            return result;
        }

        void rail(CardNumber card, String destination, Instant entry, long charge) {
            railFor(card, destination, entry, 60, charge);
        }

        void railFor(CardNumber card, String destination, Instant entry, long seconds, long charge) {
            long balance = card(card).balance().pence();
            tap(card, DeviceClass.ENTRY_BARRIER, "MYE", entry);
            tap(card, DeviceClass.EXIT_BARRIER, destination, entry.plusSeconds(seconds));
            assertEquals(balance - charge, card(card).balance().pence());
            assertEquals(charge, taps.historyFor(card).get(0).fareAssessments().get(0).committedFareAfter().pence());
        }
    }
}
