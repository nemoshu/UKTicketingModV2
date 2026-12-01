package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.CapLevelQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.OsiLinkQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Expected-value witness for #286 A3, not an independent live-server restart observation. */
final class RoundAPersistenceFixtureWitnessTest {
    private static final LocalDate TARIFF_DATE = LocalDate.of(2026, 10, 30);
    private static final LocalDate DAY = LocalDate.of(2026, 10, 31);
    private static final Instant START = Instant.parse("2026-10-31T14:00:00Z");
    private static final String TARIFF_SHA256 = "9b7f2d1c95dda052f37b6745e58de552b4aebb86926c64c06f15bba658250572";

    @TempDir
    Path directory;

    private WorldTicketingDirectory publish() throws Exception {
        var world = new WorldTicketingDirectory(directory);
        var entry = new JsonFareDataSnapshotStore(world.fareDataDirectory())
                .publishStrictAdminSubmission(AudienceTaskFixture.historicalSnapshotJson(TARIFF_DATE));
        byte[] tariff = Files.readAllBytes(world.fareDataDirectory().resolve(entry.file()));
        assertEquals(TARIFF_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(tariff)));
        return world;
    }

    private Harness open(WorldTicketingDirectory world) {
        var cards = new JsonOysterCardRepository(world.cardsDirectory());
        var ful = new JsonFulInstructionRepository(world.fulDirectory());
        var states = new JsonFirmwareStateRepository(world.firmwareDirectory());
        var taps = new JsonTapRecordRepository(world.tapRecordsDirectory());
        var transaction = new JsonFirmwareTransaction(JournaledFileStore.forRoot(world.root()), cards, ful, states, taps);
        var firmware = new DefaultTicketValidationFirmware(cards, ful, states, taps, transaction,
                new DefaultOysterCore(), new DefaultFareFinderCore(world.fareDataDirectory()));
        return new Harness(cards, ful, taps, firmware);
    }

    @Test
    void exactTariffHasZoneOneCapsAndNoHatToMyeOsi() throws Exception {
        var world = publish();
        var finder = new DefaultFareFinderCore(world.fareDataDirectory());
        for (String identity : List.of("all_day", "off_peak")) {
            var levels = finder.queryCapLevel(new CapLevelQuery(new CapIdentity(identity),
                    Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(1))), DAY, DiscountEntitlement.ADULT));
            assertTrue(!levels.candidates().isEmpty());
            assertTrue(levels.candidates().stream().allMatch(candidate -> candidate.value().equals(Money.ofPence(850))));
        }
        assertTrue(finder.queryOsiLink(new OsiLinkQuery(new StationId("HAT"), new StationId("MYE"), DAY))
                .candidates().isEmpty());
    }

    @Test
    void pendingTopUpSurvivesRepositoryReopenCollectsOnceAndUsesTopUpInclusiveOpeningDisplay() throws Exception {
        var world = publish();
        Harness h = open(world);
        CardNumber card = new CardNumber("A3-T-witness");
        h.cards.save(FirmwareFixtures.card(card, 5000));
        var instruction = new FulInstruction(new FulInstructionId("A3-ten-pound-top-up"), card,
                FulInstructionType.TOP_UP, Optional.of(Money.ofPence(1000)), Optional.empty(), START.minusSeconds(60));
        h.ful.enqueue(instruction);
        byte[] pending = Files.readAllBytes(world.fulDirectory().resolve("pending.json"));
        h = open(world);
        assertArrayEquals(pending, Files.readAllBytes(world.fulDirectory().resolve("pending.json")));
        assertEquals(List.of(instruction), h.ful.pendingFor(card, START));
        assertEquals(5000, h.balance(card));
        assertEquals("Enter £60.00", h.tap(card, DeviceClass.ENTRY_BARRIER, START).displayText().orElseThrow());
        assertEquals(5305, h.balance(card));
        assertTrue(h.ful.pendingFor(card, START.plusSeconds(1)).isEmpty());
        assertEquals("Exit £57.20 (£2.80)", h.tap(card, DeviceClass.EXIT_BARRIER, START.plusSeconds(60))
                .displayText().orElseThrow());
        assertEquals(5720, h.balance(card));
        h = open(world);
        assertEquals("Enter £57.20", h.tap(card, DeviceClass.ENTRY_BARRIER, START.plusSeconds(120))
                .displayText().orElseThrow());
        assertEquals(5025, h.balance(card));
        assertTrue(h.ful.pendingFor(card, START.plusSeconds(121)).isEmpty());
        assertEquals(1, h.taps.historyFor(card).stream().flatMap(tap -> tap.balanceMovements().stream())
                .filter(movement -> movement.reason().equals("FUL_TOP_UP")).count());
    }

    @Test
    void alternatingSixtySecondTapsRetainDailySpendAcrossReopenAndChargeTenPenceThenZero() throws Exception {
        var world = publish();
        Harness h = open(world);
        CardNumber card = new CardNumber("A3-C-witness");
        h.cards.save(FirmwareFixtures.card(card, 5000));
        long[] charges = {280, 280, 280, 10, 0};
        long[] spend = {280, 560, 840, 850, 850};
        long[] balances = {4720, 4440, 4160, 4150, 4150};
        for (int journey = 0; journey < charges.length; journey++) {
            if (journey == 3) {
                var before = h.cards.find(card).orElseThrow();
                h = open(world);
                assertEquals(before, h.cards.find(card).orElseThrow());
            }
            Instant entry = START.plusSeconds(journey * 120L);
            h.tap(card, DeviceClass.ENTRY_BARRIER, entry);
            assertEquals((journey == 0 ? 5000 : balances[journey - 1]) - 695, h.balance(card));
            var exit = h.tap(card, DeviceClass.EXIT_BARRIER, entry.plusSeconds(60));
            assertEquals(balances[journey], h.balance(card));
            var latest = h.taps.historyFor(card).get(0);
            assertEquals(OysterTapAction.TOUCH_OUT, latest.oysterTapAction().orElseThrow());
            var assessment = latest.fareAssessments().get(0);
            assertEquals(280, assessment.uncappedTotalFare().pence());
            assertEquals(charges[journey], assessment.committedFareAfter().pence());
            assertEquals(journey >= 3, assessment.capReducedCharge());
            assertEquals(START.plusSeconds(journey * 120L), assessment.journeyStartedAt());
            for (String identity : List.of("all_day", "off_peak")) {
                var ledger = h.cards.find(card).orElseThrow().capLedgers().stream()
                        .filter(value -> value.capIdentity().equals(new CapIdentity(identity))).findFirst().orElseThrow();
                assertEquals(spend[journey], ledger.spentTotal().pence());
                assertEquals(DAY, ledger.windowStart());
                assertEquals(1, ledger.runningMaximumZone().orElseThrow().number());
            }
            System.out.println("A3-C journey " + (journey + 1) + ": " + exit.displayText().orElseThrow());
        }
        assertEquals(10, h.taps.historyFor(card).size());
        assertTrue(h.taps.historyFor(card).stream().allMatch(tap -> tap.resultCode() == 0));
    }

    private record Harness(JsonOysterCardRepository cards, JsonFulInstructionRepository ful,
                           JsonTapRecordRepository taps, DefaultTicketValidationFirmware firmware) {
        long balance(CardNumber card) {
            return cards.find(card).orElseThrow().balance().pence();
        }

        ValidationResult tap(CardNumber card, DeviceClass type, Instant when) {
            String station = type == DeviceClass.ENTRY_BARRIER ? "MYE" : "HAT";
            var result = firmware.processInteraction(new ValidationInteraction(
                    List.of(PresentedTicketingMedium.oyster(card)),
                    FirmwareFixtures.device(type, station + "-witness", station), when));
            assertEquals(0, result.resultCode());
            System.out.println(card.value() + " " + type + " " + result.displayText().orElseThrow()
                    + "; balance=" + balance(card));
            return result;
        }
    }
}
