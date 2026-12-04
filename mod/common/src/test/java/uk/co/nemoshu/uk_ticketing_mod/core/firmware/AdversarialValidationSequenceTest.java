package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.testing.ExampleFareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass.*;
import static uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction.*;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.device;

class AdversarialValidationSequenceTest {
    private static final DeviceConfiguration ENTRY = device(ENTRY_BARRIER, "A-entry", "A");
    private static final DeviceConfiguration EXIT = device(EXIT_BARRIER, "A-exit", "A");
    private static final DeviceConfiguration FIRST_GATE_ALTERNATE_ENTRY = device(ENTRY_BARRIER, "A-entry-alternate", "A");
    private static final DeviceConfiguration FIRST_GATE_ALTERNATE_EXIT = device(EXIT_BARRIER, "A-exit-alternate", "A");
    private static final DeviceConfiguration SECOND_GATE_ENTRY = device(ENTRY_BARRIER, "A-other-entry", "A");
    private static final DeviceConfiguration SECOND_GATE_EXIT = device(EXIT_BARRIER, "A-other-exit", "A");
    private static final DeviceConfiguration SECOND_GATE_ALTERNATE_ENTRY = device(ENTRY_BARRIER, "A-other-entry-alternate", "A");
    private static final DeviceConfiguration SECOND_GATE_ALTERNATE_EXIT = device(EXIT_BARRIER, "A-other-exit-alternate", "A");
    private static final DeviceConfiguration FIRST = device(STANDALONE_VALIDATOR, "A-first", "A");
    private static final DeviceConfiguration SECOND = device(STANDALONE_VALIDATOR, "A-second", "A");
    private static final DeviceConfiguration PINK = device(PINK_READER, "A-pink", "A");
    private static final DeviceConfiguration OTHER_PINK = device(PINK_READER, "A-other-pink", "A");
    private static final DeviceConfiguration CONTINUATION = device(CONTINUATION_EXIT_VALIDATOR, "P-continuation", "P");
    private static final Instant EXAMPLE_START = Instant.parse("2026-12-03T17:30:54.423Z");

    @Test
    void rapidRepeatAtOneValidatorKeepsTheOriginalWindows() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        for (int millis = 500; millis < 15000; millis += 500) {
            sequence.rejection(FIRST, millis, 21);
        }
        sequence.placebo(FIRST, 15000, "Enter £43.05");
        sequence.placebo(FIRST, 119999, "Enter £43.05");
        sequence.action(FIRST, 120000, SAME_STATION_EXIT);
        assertEquals(4800, sequence.balance());
    }

    @Test
    void alternatingValidatorsDoNotRenewThePlaceboWindow() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        sequence.placebo(SECOND, 600, "Enter £43.05");
        sequence.placebo(FIRST, 15000, "Enter £43.05");
        sequence.placebo(SECOND, 119999, "Enter £43.05");
        sequence.action(SECOND, 120000, SAME_STATION_EXIT);
        assertFalse(sequence.journey().active());
    }

    @Test
    void alternatingAfterTouchOutStartsExactlyOneFreshJourney() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        String initial = sequence.chain();
        sequence.action(SECOND, 120000, SAME_STATION_EXIT);
        sequence.action(FIRST, 120500, TOUCH_IN);
        assertNotEquals(initial, sequence.chain());
        String replacement = sequence.chain();
        sequence.placebo(SECOND, 121000, "Enter £41.05");
        sequence.placebo(FIRST, 135500, "Enter £41.05");
        assertEquals(replacement, sequence.chain());
    }

    @Test
    void alternatingBarriersRefundAndRedebitTheDepositOncePerCycle() {
        var sequence = new Sequence();
        sequence.action(ENTRY, 0, TOUCH_IN);
        for (int cycle = 0; cycle < 8; cycle++) {
            long exitMillis = 20000L * (cycle + 1);
            sequence.action(EXIT, exitMillis, SAME_STATION_EXIT);
            String initial = sequence.chain();
            var entry = sequence.action(ENTRY, exitMillis + 1000, TOUCH_IN);
            assertEquals(List.of(695L, -695L),
                    entry.balanceMovements().stream().map(m -> m.amount().pence()).toList());
            assertNotEquals(initial, sequence.chain());
            assertEquals(4305, sequence.balance());
        }
    }

    @Test
    void entryBarrierSpamRejectsEveryRepeatInsideFiveMinutes() {
        var sequence = new Sequence();
        sequence.action(ENTRY, 0, TOUCH_IN);
        sequence.rejection(ENTRY, 500, 21);
        sequence.rejection(ENTRY, 299999, 21);
    }

    @Test
    void exitBarrierSpamRejectsEveryRepeatInsideFiveMinutes() {
        var sequence = new Sequence();
        sequence.action(ENTRY, 0, TOUCH_IN);
        sequence.action(EXIT, 120000, SAME_STATION_EXIT);
        sequence.rejection(EXIT, 120500, 22);
        sequence.rejection(EXIT, 419999, 22);
    }

    @Test
    void crossStationOsiPingPongKeepsTheOriginalChain() {
        var sequence = new Sequence(ExampleFareDataFixtures.fareFinder(), EXAMPLE_START, 5000);
        var origin = device(ENTRY_BARRIER, "GHV-entry", "GHV");
        var first = device(STANDALONE_VALIDATOR, "ACB-validator", "ACB");
        var second = device(STANDALONE_VALIDATOR, "ACBUND-validator", "ACBUND");
        sequence.action(origin, 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(first, 280000, TOUCH_OUT);
        sequence.action(second, 385000, OSI_REENTRY);
        sequence.action(second, 505000, TOUCH_OUT);
        sequence.action(first, 506000, OSI_REENTRY);
        assertEquals(chain, sequence.chain());
        assertEquals(EXAMPLE_START, sequence.journey().originalTouchInTime());
        assertEquals(2, sequence.journey().osiHistory().size());
    }

    @Test
    void lowBalanceRejectionsLeaveThePartnerReentryAvailable() {
        var sequence = new Sequence(ExampleFareDataFixtures.fareFinder(), EXAMPLE_START, 240);
        sequence.action(device(ENTRY_BARRIER, "GHV-entry", "GHV"), 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(device(STANDALONE_VALIDATOR, "ACB-first", "ACB"), 280000, TOUCH_OUT);
        var rejected = device(STANDALONE_VALIDATOR, "ACB-second", "ACB");
        sequence.rejection(rejected, 285000, 36);
        sequence.rejection(rejected, 285500, 36);
        sequence.action(device(STANDALONE_VALIDATOR, "ACBUND-validator", "ACBUND"), 385000, OSI_REENTRY);
        assertEquals(chain, sequence.chain());
    }

    @Test
    void pinkReaderSpammingUsesTheShortDisplayAndDoesNotWrite() {
        var sequence = new Sequence();
        sequence.action(PINK, 0, TOUCH_IN);
        sequence.rejection(PINK, 500, 21);
        sequence.placebo(OTHER_PINK, 1000, "Enter");
        sequence.placebo(PINK, 15000, "Enter");
        sequence.action(OTHER_PINK, 120000, ROUTE_TRACE);
    }

    @Test
    void aPendingTopUpIsAppliedOnceDespiteRepeatsAndPlacebos() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        var id = sequence.queueTopUp(1000, 500);
        sequence.rejection(FIRST, 1500, 21);
        sequence.placebo(SECOND, 2200, "Enter £43.05");
        assertTrue(sequence.store.appliedInstructionIds(CARD_1).isEmpty());
        sequence.action(SECOND, 120000, SAME_STATION_EXIT);
        assertEquals(Set.of(id), sequence.store.appliedInstructionIds(CARD_1));
        sequence.action(FIRST, 120500, TOUCH_IN);
        assertEquals(1, sequence.topUpCount());
    }

    @Test
    void twoValidatorsAtTheSameTimestampAreObservedInSerialOrder() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        sequence.placebo(SECOND, 0, "Enter £43.05");
        assertEquals(1, sequence.store.tapRecords().size());
    }

    @Test
    void sameStationExitBarrierAppliesTheThirtyMinuteCutoffWithoutAnExplicitMaximum() {
        var sequence = new Sequence();
        sequence.action(ENTRY, 0, TOUCH_IN);
        var late = sequence.action(EXIT, 1800001, INCOMPLETE_EXIT_CHARGE);
        assertEquals(List.of(-595L),
                late.balanceMovements().stream().map(m -> m.amount().pence()).toList());
        assertEquals(3710, sequence.balance());
        assertTrue(sequence.state().journeyState().isEmpty());
    }

    @Test
    void sameStationValidatorStartsAFreshJourneyAfterThirtyMinutesWithoutAnExplicitMaximum() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        String originalChain = sequence.chain();
        var late = sequence.action(SECOND, 1800001, TOUCH_IN);
        assertEquals(List.of("ENTRY_CHARGE"), late.balanceMovements().stream().map(m -> m.reason()).toList());
        assertEquals(3610, sequence.balance());
        assertNotEquals(originalChain, sequence.chain());
        assertEquals(TEN_AM.plusMillis(1800001), sequence.journey().originalTouchInTime());
    }

    @Test
    void entryBarrierAtTheOriginStartsAFreshJourneyAfterThirtyMinutesWithoutAnExplicitMaximum() {
        var sequence = new Sequence();
        sequence.action(ENTRY, 0, TOUCH_IN);
        String originalChain = sequence.chain();
        var freshEntry = sequence.action(FIRST_GATE_ALTERNATE_ENTRY, 1860000, TOUCH_IN);
        assertEquals(List.of("ENTRY_CHARGE"), freshEntry.balanceMovements().stream().map(m -> m.reason()).toList());
        assertEquals(3610, sequence.balance());
        assertNotEquals(originalChain, sequence.chain());
        assertEquals(TEN_AM.plusSeconds(31 * 60), sequence.journey().originalTouchInTime());
    }

    @Test
    void sameStationExitAtExactlyThirtyMinutesStillSettlesTheMinimumFare() {
        var sequence = new Sequence();
        sequence.action(FIRST, 0, TOUCH_IN);
        sequence.action(SECOND, 1800000, SAME_STATION_EXIT);
        assertEquals(4800, sequence.balance());
        assertFalse(sequence.journey().active());
    }

    @Test
    void rejectedFreshEntryClosesTheLiveJourneyAtItsDeposit() {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 200);
        sequence.action(ENTRY, 0, TOUCH_IN);
        assertTrue(sequence.journey().active());
        assertEquals(-495, sequence.balance());

        assertEquals(36, sequence.tap(FIRST_GATE_ALTERNATE_ENTRY, 300000).resultCode());
        assertEquals(-495, sequence.balance());
        assertTrue(sequence.state().journeyState().isEmpty());
        assertTrue(sequence.store.tapRecords().get(1).balanceMovements().isEmpty());
    }

    @Test
    void rejectedFreshEntryKeepsTheRetainedDepositRefund() {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        input.getAsJsonArray("entryCharges").add(JsonParser.parseString("""
                {"station":"B","discount":"adult","peakStatus":"OFF_PEAK","chargePence":695,"thresholdPence":240}
                """));
        var finder = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot(input.toString()))));
        var sequence = new Sequence(finder, TEN_AM, 200);
        sequence.action(ENTRY, 0, TOUCH_IN);
        sequence.action(EXIT, 60000, SAME_STATION_EXIT);
        assertTrue(sequence.journey().sameStationExit().isPresent());
        assertEquals(-495, sequence.balance());

        var entryAtB = device(ENTRY_BARRIER, "B-entry", "B");
        assertEquals(36, sequence.tap(entryAtB, 1200000).resultCode());
        assertEquals(200, sequence.balance());
        assertTrue(sequence.state().journeyState().isEmpty());
        var rejected = sequence.store.tapRecords().get(2);
        assertEquals(List.of("SAME_STATION_REFUND"), rejected.balanceMovements().stream().map(m -> m.reason()).toList());
        assertEquals(Money.ofPence(695), rejected.balanceMovements().get(0).amount());
    }

    @Test
    void rejectedExitAfterSameStationCutoffKeepsTheDepositAndClosesTheJourney() {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 200);
        sequence.action(ENTRY, 0, TOUCH_IN);
        assertEquals(36, sequence.tap(EXIT, 1800001).resultCode());
        assertEquals(-495, sequence.balance());
        assertTrue(sequence.state().journeyState().isEmpty());
        assertTrue(sequence.store.tapRecords().get(1).balanceMovements().isEmpty());
    }

    @Test
    void rejectedEntryRecordsTheAppliedTopUpAndDoesNotApplyItAgain() {
        var sequence = new Sequence(FirmwareFixtures.fareFinder(), TEN_AM, 0);
        var id = sequence.queueTopUp(0, 100);
        assertEquals(36, sequence.tap(ENTRY, 0).resultCode());
        var rejected = sequence.store.tapRecords().get(0);
        assertEquals(1, rejected.balanceMovements().size());
        assertEquals("FUL_TOP_UP", rejected.balanceMovements().get(0).reason());
        assertEquals(Money.ofPence(100), rejected.balanceMovements().get(0).amount());
        assertEquals(Optional.of(Money.ofPence(100)), rejected.resultingBalance());
        assertEquals(Set.of(id), sequence.store.appliedInstructionIds(CARD_1));
        assertTrue(sequence.state().journeyState().isEmpty());
        sequence.rejection(ENTRY, 1000, 36);
        assertEquals(1, sequence.topUpCount());
    }

    @Test
    void continuationExitAtTheOriginSettlesTheMinimumFareAndKeepsTheOriginalJourney() {
        var sequence = new Sequence();
        var atOrigin = device(CONTINUATION_EXIT_VALIDATOR, "A-continuation", "A");
        sequence.action(ENTRY, 0, TOUCH_IN);
        String chain = sequence.chain();
        for (long elapsed = 120000; elapsed <= 150000; elapsed += 15000) {
            sequence.action(atOrigin, elapsed, CONTINUATION_EXIT);
            assertEquals(4800, sequence.balance());
            assertTrue(sequence.journey().active());
            assertEquals(TEN_AM, sequence.journey().originalTouchInTime());
            assertEquals(chain, sequence.chain());
        }
    }

    @Test
    void reentryAtADifferentDeviceInTheExitGatelineStartsAFreshJourney() {
        assertFreshEntryAfterShortExit(FIRST_GATE_ALTERNATE_ENTRY);
    }

    @Test
    void reentryAtAnUnpairedGatelineUsesAFreshJourneyEvenWithASelfPair() {
        assertFreshEntryAfterShortExit(device(ENTRY_BARRIER, "A-unpaired", "A"));
    }

    private static void assertFreshEntryAfterShortExit(DeviceConfiguration reentryDevice) {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 5000);
        sequence.action(ENTRY, 0, TOUCH_IN);
        String priorChain = sequence.chain();
        sequence.action(EXIT, 30000, SAME_STATION_EXIT);
        var reentry = sequence.action(reentryDevice, 31000, TOUCH_IN);
        assertEquals(List.of("SAME_STATION_REFUND", "ENTRY_CHARGE"),
                reentry.balanceMovements().stream().map(m -> m.reason()).toList());
        assertEquals(4305, sequence.balance());
        assertEquals(TEN_AM.plusSeconds(31), sequence.journey().originalTouchInTime());
        assertNotEquals(priorChain, sequence.chain());
    }

    @Test
    void repeatedContinuationExitsAtAPartnerDoNotAccumulateAFare() {
        var sequence = new Sequence();
        sequence.action(ENTRY, 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(CONTINUATION, 30000, CONTINUATION_EXIT);
        long settled = sequence.balance();
        for (long elapsed = 45000; elapsed <= 120000; elapsed += 15000) {
            sequence.rejection(CONTINUATION, elapsed - 14500, 21);
            sequence.action(CONTINUATION, elapsed, CONTINUATION_EXIT);
            assertEquals(settled, sequence.balance());
            assertEquals(chain, sequence.chain());
            assertTrue(sequence.journey().active());
        }
    }

    @Test
    void sameStationOsiReentriesDoNotRenewTheSameStationExitTimer() {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 5000);
        sequence.action(ENTRY, 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(EXIT, 30000, SAME_STATION_EXIT);
        sequence.action(SECOND_GATE_ENTRY, 31000, OSI_REENTRY);
        sequence.action(SECOND_GATE_EXIT, 119000, SAME_STATION_EXIT);
        sequence.action(FIRST_GATE_ALTERNATE_ENTRY, 119500, OSI_REENTRY);
        sequence.action(FIRST_GATE_ALTERNATE_EXIT, 120000, SAME_STATION_EXIT);
        assertEquals(4800, sequence.balance());
        assertEquals(chain, sequence.chain());
        assertFalse(sequence.journey().active());
    }

    @Test
    void barrierReentryAfterMinimumFareAdjustsTheDepositInBothDirectionsWithoutAnExplicitMaximum() {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 5000);
        sequence.action(ENTRY, 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(FIRST_GATE_ALTERNATE_EXIT, 180000, SAME_STATION_EXIT);
        assertEquals(4800, sequence.balance());
        assertFalse(sequence.journey().active());
        assertOsiDepositAdjustment(sequence.action(SECOND_GATE_ALTERNATE_ENTRY, 240000, OSI_REENTRY));

        sequence.action(SECOND_GATE_ALTERNATE_EXIT, 250000, SAME_STATION_EXIT);
        assertEquals(4800, sequence.balance());
        assertOsiDepositAdjustment(sequence.action(FIRST_GATE_ALTERNATE_ENTRY, 260000, OSI_REENTRY));
        assertEquals(4305, sequence.balance());
        assertEquals(chain, sequence.chain());
        assertEquals(TEN_AM, sequence.journey().originalTouchInTime());
        assertTrue(sequence.journey().active());
    }

    @Test
    void validatorReentryAfterMinimumFareAdjustsTheDepositWithoutAnExplicitMaximum() {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 5000);
        sequence.action(FIRST, 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(FIRST, 180000, SAME_STATION_EXIT);
        assertEquals(4800, sequence.balance());
        assertFalse(sequence.journey().active());

        assertOsiDepositAdjustment(sequence.action(SECOND, 240000, OSI_REENTRY));
        assertEquals(4305, sequence.balance());
        assertEquals(chain, sequence.chain());
        assertEquals(TEN_AM, sequence.journey().originalTouchInTime());
        assertTrue(sequence.journey().active());
    }

    @Test
    void sameValidatorAfterACrossStationExitStartsAFreshJourney() {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        input.getAsJsonObject("transportNetwork").getAsJsonArray("osiLinks").add(JsonParser.parseString("""
                {"id":"P-pair","fromStation":"P","toStation":"P","directional":false,
                 "fromDeviceIds":["P-first"],"toDeviceIds":["P-second"],"windowSeconds":1200,"weight":1}
                """));
        input.getAsJsonArray("entryCharges").add(JsonParser.parseString("""
                {"station":"P","discount":"adult","peakStatus":"OFF_PEAK","chargePence":695,"thresholdPence":200}
                """));
        var finder = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot(input.toString()))));
        var sequence = new Sequence(finder, TEN_AM, 5000);
        var validator = device(STANDALONE_VALIDATOR, "P-first", "P");
        sequence.action(ENTRY, 0, TOUCH_IN);
        String chain = sequence.chain();
        sequence.action(validator, 180000, TOUCH_OUT);
        assertEquals(4780, sequence.balance());

        var reentry = sequence.action(validator, 240000, TOUCH_IN);
        assertEquals(List.of("ENTRY_CHARGE"), reentry.balanceMovements().stream().map(m -> m.reason()).toList());
        assertEquals(4085, sequence.balance());
        assertNotEquals(chain, sequence.chain());
        assertEquals(TEN_AM.plusMillis(240000), sequence.journey().originalTouchInTime());
    }

    private static void assertOsiDepositAdjustment(FirmwareTapRecord reentry) {
        assertEquals(1, reentry.balanceMovements().size());
        var movement = reentry.balanceMovements().get(0);
        assertEquals("OSI_REENTRY_ADJUSTMENT", movement.reason());
        assertEquals(Money.ofPence(200 - 695), movement.amount());
    }

    @Test
    void selfPairReentryStartsAPlaceboWindowAcrossValidatorGatelines() {
        var sequence = new Sequence(sameStationFareFinder(), TEN_AM, 5000);
        sequence.action(FIRST, 0, TOUCH_IN);
        sequence.placebo(SECOND, 119999, "Enter £43.05");
        sequence.action(FIRST, 120000, SAME_STATION_EXIT);
        sequence.action(SECOND, 121000, OSI_REENTRY);
        sequence.placebo(FIRST, 121500, "Enter £43.05");
        sequence.placebo(SECOND, 136000, "Enter £43.05");
    }

    @Test
    void transactionFailureLeavesStateAndTopUpAvailableForRetry() {
        var sequence = new Sequence(FirmwareFixtures.fareFinder(), TEN_AM, 500);
        var id = sequence.queueTopUp(0, 500);
        sequence.store.failNextCommit();
        assertEquals(94, sequence.tap(ENTRY, 0).resultCode());
        assertTrue(sequence.store.tapRecords().isEmpty());
        assertTrue(sequence.store.appliedInstructionIds(CARD_1).isEmpty());
        sequence.action(ENTRY, 500, TOUCH_IN);
        assertEquals(Set.of(id), sequence.store.appliedInstructionIds(CARD_1));
        assertEquals(1, sequence.topUpCount());
    }

    @ParameterizedTest(name = "seed {0}")
    @ValueSource(longs = {3, 7, 29, 76, 209, 998, 20261101, 20261102, 20261103, 20261201, 20261203, 20261204})
    void seededSequencesReconcileEveryRecordedBalance(long seed) {
        var random = new Random(seed);
        long[] openingBalances = {0, 200, 5000, 10000};
        long openingBalance = openingBalances[random.nextInt(openingBalances.length)];
        boolean migratedNetwork = seed % 3 == 0;
        var sequence = migratedNetwork
                ? new Sequence(ExampleFareDataFixtures.fareFinder(), EXAMPLE_START, openingBalance)
                : new Sequence(sameStationFareFinder(), TEN_AM, openingBalance);
        var devices = migratedNetwork
                ? List.of(device(ENTRY_BARRIER, "GHV-entry", "GHV"),
                        device(STANDALONE_VALIDATOR, "ACB-first", "ACB"),
                        device(STANDALONE_VALIDATOR, "ACB-second", "ACB"),
                        device(STANDALONE_VALIDATOR, "ACBUND-validator", "ACBUND"),
                        device(CONTINUATION_EXIT_VALIDATOR, "ACB-continuation", "ACB"))
                : List.of(ENTRY, EXIT, FIRST, SECOND, PINK, OTHER_PINK, CONTINUATION);
        long[] gaps = {0, 200, 500, 14999, 15000, 119999, 120000, 299999, 300000, 1800000, 3000000};
        if (seed % 2 == 0) {
            sequence.queueTopUp(17000, 500);
        }

        long at = 0;
        for (int step = 0; step < 96; step++) {
            at += gaps[random.nextInt(gaps.length)];
            var selected = devices.get(random.nextInt(devices.size()));
            try {
                sequence.tap(selected, at);
                assertEquals(sequence.store.appliedInstructionIds(CARD_1).size(), sequence.topUpCount());
            } catch (AssertionError e) {
                throw new AssertionError("seed " + seed + ", step " + step + ", elapsed " + at
                        + " ms, device " + selected.deviceId(), e);
            }
        }
    }

    @ParameterizedTest(name = "original seed {0}")
    @ValueSource(longs = {3, 7, 29, 76, 209, 998, 20261103, 20261204})
    void originalSeedsCloseActiveJourneysOnRejectedFreshEntry(long seed) {
        var sequence = new Sequence(sameStationFareFinder(false), TEN_AM, 5000);
        var devices = List.of(ENTRY, EXIT, FIRST, SECOND, PINK, OTHER_PINK, CONTINUATION);
        long[] gaps = {200, 500, 14999, 15000, 119999, 120000, 299999, 300000, 1800000, 3000000};
        var random = new Random(seed);
        long at = 0;
        for (int step = 0; step < 64; step++) {
            at += gaps[random.nextInt(gaps.length)];
            var selected = devices.get(random.nextInt(devices.size()));
            var before = sequence.state();
            var time = TEN_AM.plusMillis(at);
            var liveAtStation = before.journeyState()
                    .filter(JourneyState::active)
                    .filter(j -> selected.stationId().filter(j.origin()::equals).isPresent())
                    .filter(j -> Duration.between(j.originalTouchInTime(), time).compareTo(Duration.ofMinutes(30)) <= 0);
            var result = sequence.tap(selected, at);
            if (result.resultCode() == 36 && selected.deviceClass() == ENTRY_BARRIER && liveAtStation.isPresent()) {
                assertTrue(sequence.state().journeyState().isEmpty(), "seed " + seed + ", step " + step + ", time " + time);
            }
        }
    }

    private static FareFinderCore sameStationFareFinder() {
        return sameStationFareFinder(true);
    }

    private static FareFinderCore sameStationFareFinder(boolean specifyGatelines) {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var network = input.getAsJsonObject("transportNetwork");
        var selfPair = JsonParser.parseString("""
                {"id":"self-pair","fromStation":"A","toStation":"A","directional":false,
                 "windowSeconds":1200,"weight":1,"inService":true}
                """).getAsJsonObject();
        network.getAsJsonArray("osiLinks").add(selfPair);
        if (specifyGatelines) {
            selfPair.add("fromDeviceIds", JsonParser.parseString("""
                    ["A-entry","A-entry-alternate","A-exit","A-exit-alternate"]
                    """));
            selfPair.add("toDeviceIds", JsonParser.parseString("""
                    ["A-other-entry","A-other-entry-alternate","A-other-exit","A-other-exit-alternate"]
                    """));
            network.getAsJsonArray("osiLinks").add(JsonParser.parseString("""
                    {"id":"validator-pair","fromStation":"A","toStation":"A","directional":false,
                     "fromDeviceIds":["A-first"],"toDeviceIds":["A-second"],
                     "windowSeconds":1200,"weight":1,"inService":true}
                    """));
        }
        if (!specifyGatelines) {
            input.getAsJsonArray("maximumJourneyTimeOverrides").add(JsonParser.parseString("""
                    {"origin":"A","destination":"A","timeCategory":"WEEKDAY_DAYTIME",
                     "durationSeconds":2400,"reason":"original seed fixture"}
                    """));
        }
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot(input.toString()))));
    }

    private static final class Sequence {
        private final FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
        private final Instant start;
        private final DefaultTicketValidationFirmware firmware;

        Sequence() {
            this(FirmwareFixtures.fareFinder(), TEN_AM, 5000);
        }

        Sequence(FareFinderCore finder, Instant start, long balance) {
            this.start = start;
            store.putCard(FirmwareFixtures.card(CARD_1, balance));
            firmware = new DefaultTicketValidationFirmware(store, store, store, store, store, new DefaultOysterCore(), finder);
        }

        ValidationResult tap(DeviceConfiguration device, long elapsed) {
            var before = state();
            var presentation = store.lastSuccessfulPresentation(CARD_1);
            int count = store.tapRecords().size();
            var time = start.plusMillis(elapsed);
            var result = firmware.processInteraction(new ValidationInteraction(
                    List.of(PresentedTicketingMedium.oyster(CARD_1)), device, time));
            var records = store.tapRecords();
            int added = records.size() - count;
            assertTrue(added == 0 || added == 1, "at most one tap record");
            if (added == 0 || result.resultCode() == OysterResultCodeMapper.DOUBLE_ENTRY
                    || result.resultCode() == OysterResultCodeMapper.DOUBLE_EXIT) {
                assertEquals(before, state(), "code " + result.resultCode()
                        + " with " + added + " tap record(s) at " + time
                        + " must leave the card unchanged");
                assertEquals(presentation, store.lastSuccessfulPresentation(CARD_1), "successful anchor must remain unchanged");
            }
            if (added == 1) {
                var record = records.get(count);
                assertEquals(result.resultCode(), record.resultCode());
                assertEquals(device.deviceId(), record.deviceId());
                assertEquals(time, record.interactionTime());
                long movement = record.balanceMovements().stream().mapToLong(m -> m.amount().pence()).sum();
                assertEquals(before.balance().pence() + movement, balance(), "balance must reconcile");
                assertEquals(Optional.of(state().balance()), record.resultingBalance());
            }
            return result;
        }

        FirmwareTapRecord action(DeviceConfiguration device, long elapsed, OysterTapAction expected) {
            int records = store.tapRecords().size();
            assertEquals(0, tap(device, elapsed).resultCode(), "tap at " + elapsed + " ms");
            assertEquals(records + 1, store.tapRecords().size());
            var record = store.tapRecords().get(records);
            assertEquals(Optional.of(expected), record.oysterTapAction(), "tap at " + elapsed + " ms");
            return record;
        }

        void rejection(DeviceConfiguration device, long elapsed, int code) {
            var before = state();
            var lastSuccessful = store.lastSuccessfulPresentation(CARD_1);
            int records = store.tapRecords().size();
            assertEquals(code, tap(device, elapsed).resultCode(), "tap at " + elapsed + " ms");
            assertEquals(records + 1, store.tapRecords().size());
            assertEquals(before, state());
            assertEquals(lastSuccessful, store.lastSuccessfulPresentation(CARD_1));
        }

        void placebo(DeviceConfiguration device, long elapsed, String text) {
            int records = store.tapRecords().size();
            var result = tap(device, elapsed);
            assertEquals(0, result.resultCode(), "tap at " + elapsed + " ms");
            assertEquals(Optional.of(text), result.displayText());
            assertEquals(records, store.tapRecords().size());
        }

        OysterCardState state() {
            return store.find(CARD_1).orElseThrow();
        }

        JourneyState journey() {
            return state().journeyState().orElseThrow();
        }

        String chain() {
            return journey().journeyChainId().orElseThrow();
        }

        long balance() {
            return state().balance().pence();
        }

        FulInstructionId queueTopUp(long availableAt, long pence) {
            var id = new FulInstructionId("sequence-top-up");
            store.addInstruction(new FulInstruction(id, CARD_1, FulInstructionType.TOP_UP,
                    Optional.of(Money.ofPence(pence)), Optional.empty(), start.plusMillis(availableAt)));
            return id;
        }

        long topUpCount() {
            return store.tapRecords().stream().flatMap(record -> record.balanceMovements().stream())
                    .filter(movement -> movement.reason().equals("FUL_TOP_UP")).count();
        }
    }
}
