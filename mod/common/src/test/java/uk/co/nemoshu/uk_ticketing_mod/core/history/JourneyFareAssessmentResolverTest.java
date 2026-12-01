package uk.co.nemoshu.uk_ticketing_mod.core.history;

import uk.co.nemoshu.uk_ticketing_mod.core.common.*;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecordSource;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JourneyFareAssessmentResolverTest {
    private static final Instant START = Instant.parse("2026-06-17T09:00:00Z");

    @Test
    void latestOsiSettlementReplacesCapFlagButRetainsEarlierPaidExtension() {
        FirmwareTapRecord first = tap(60, List.of(assessment(TransportMode.RAIL, "chain", 60, 300, 0, 100, true)));
        FirmwareTapRecord last = tap(120, List.of(assessment(TransportMode.RAIL, "chain", 120, 400, 100, 400, false)));
        JourneyFareAssessmentResolver resolver = new JourneyFareAssessmentResolver(List.of(last, first));

        var attribution = resolver.forRecord(first, TransportMode.RAIL);
        assertFalse(attribution.capReducedCharge());
        assertTrue(attribution.travelcardExtensionCharged());
        assertEquals(Money.ofPence(100), attribution.outsideTravelcardCharge());
        assertEquals(last.fareAssessments().get(0), attribution.latest().orElseThrow());
    }

    @Test
    void committedFareFloorDoesNotErasePaidExtensionAndDuplicateRecordsDoNotDoubleIt() {
        FirmwareTapRecord first = tap(60, List.of(assessment(TransportMode.RAIL, "chain", 60, 300, 0, 100, true)));
        FirmwareTapRecord floor = tap(120, List.of(assessment(TransportMode.RAIL, "chain", 120, 100, 100, 100, false)));
        var attribution = new JourneyFareAssessmentResolver(List.of(first, first, floor))
                .forRecord(floor, TransportMode.RAIL);
        assertEquals(Money.ofPence(100), attribution.outsideTravelcardCharge());
        assertFalse(attribution.capReducedCharge());
    }

    @Test
    void tramReversalDoesNotEraseRailAssessmentInSameTransaction() {
        FirmwareTapRecord composite = tap(60, List.of(
                assessment(TransportMode.RAIL, "chain", 60, 300, 0, 100, true),
                assessment(TransportMode.TRAM, "surface", 60, 175, 0, 25, false)));
        FirmwareTapRecord reversal = new FirmwareTapRecord(Optional.of(new CardNumber("card")),
                new DeviceId("pink"), DeviceClass.PINK_READER, START.plusSeconds(120), 0,
                OutcomeCategory.ACCEPTED, Optional.of(OysterTapAction.ROUTE_TRACE), Optional.of(new StationId("A")),
                Optional.empty(), List.of(), Optional.empty(), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.empty(), List.of(new ReversalDetail(OysterTapAction.PRIOR_TRAM_TAP_REVERSED,
                composite.transactionId(), Optional.empty())), Optional.of(UUID.randomUUID()), List.of());
        var resolver = new JourneyFareAssessmentResolver(List.of(composite, reversal));
        assertTrue(resolver.forRecord(composite, TransportMode.RAIL).capReducedCharge());
        assertTrue(resolver.forRecord(composite, TransportMode.RAIL).travelcardExtensionCharged());
        assertFalse(resolver.forRecord(composite, TransportMode.TRAM).capReducedCharge());
        assertTrue(resolver.forRecord(composite, TransportMode.TRAM).latest().isEmpty());
    }

    @Test
    void reopenedDepositIsNotACapAssessment() {
        FirmwareTapRecord first = tap(60, List.of(assessment(TransportMode.RAIL, "chain", 60, 300, 0, 100, false)));
        FirmwareTapRecord entry = new FirmwareTapRecord(Optional.of(new CardNumber("card")),
                new DeviceId("entry"), DeviceClass.ENTRY_BARRIER, START.plusSeconds(90), 0,
                OutcomeCategory.ACCEPTED, Optional.of(OysterTapAction.OSI_REENTRY), Optional.of(new StationId("A")),
                Optional.empty(), List.of(), Optional.empty(), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.of("chain"), List.of(), Optional.of(UUID.randomUUID()), List.of());
        var resolver = new JourneyFareAssessmentResolver(List.of(first, entry));
        assertFalse(resolver.forRecord(entry, TransportMode.RAIL).capReducedCharge());
        assertTrue(resolver.forRecord(entry, TransportMode.RAIL).unsettled());
    }

    private static JourneyFareAssessment assessment(TransportMode mode, String chain, int seconds,
            long uncapped, long before, long after, boolean extension) {
        return JourneyFareAssessment.settled(mode, chain, START, START.plusSeconds(seconds),
                Money.ofPence(uncapped), Money.ofPence(before), Money.ofPence(after), extension);
    }

    private static FirmwareTapRecord tap(int seconds, List<JourneyFareAssessment> assessments) {
        return new FirmwareTapRecord(Optional.of(new CardNumber("card")), new DeviceId("exit"),
                DeviceClass.EXIT_BARRIER, START.plusSeconds(seconds), 0, OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.TOUCH_OUT), Optional.of(new StationId("A")), Optional.empty(),
                List.of(), Optional.empty(), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.of("chain"), List.of(), Optional.of(UUID.randomUUID()), assessments);
    }
}
