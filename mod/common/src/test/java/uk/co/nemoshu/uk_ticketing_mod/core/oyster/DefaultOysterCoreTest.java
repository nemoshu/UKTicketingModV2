package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.MaximumJourneyTimeQuery;
import uk.co.nemoshu.uk_ticketing_mod.testing.ExampleFareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultOysterCoreTest {
    private static final Instant EIGHT_AM = ZonedDateTime.of(2026, 6, 17, 8, 0, 0, 0, RailwayClock.LONDON).toInstant();
    private static final Instant TEN_AM = ZonedDateTime.of(2026, 6, 17, 10, 0, 0, 0, RailwayClock.LONDON).toInstant();
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");

    private final DefaultOysterCore oysterCore = new DefaultOysterCore();

    @ParameterizedTest
    @CsvSource({
            "2026-03-29T02:45, 6600",
            "2026-10-25T02:15, 6600",
            "2026-06-19T18:59:59, 6000",
            "2026-06-19T19:00, 6600",
            "2026-06-21T01:00, 6600",
            "2026-06-22T01:00, 7200",
            "2026-06-23T01:00, 6600",
            "2026-06-23T04:29:59, 6600",
            "2026-06-23T04:30, 6000",
            "2026-12-25T10:00, 7200",
            "2026-12-26T01:00, 7200",
            "2026-12-26T04:30, 6600"
    })
    void maximumJourneyTimeUsesRailwayDayAtExit(String localExit, int allowance) {
        Instant exit = londonTime(localExit);
        FareFinderCore finder = fareFinder(FareDataFixtures.snapshot(withBStationCharges()));
        for (int duration : new int[]{allowance, allowance + 1}) {
            OysterOutcome entry = oysterCore.process(query(card(5000), device(DeviceClass.ENTRY_BARRIER, "A"),
                    exit.minusSeconds(duration), finder));
            assertEquals(OysterTapAction.TOUCH_IN, entry.tapAction());
            OysterOutcome result = oysterCore.process(query(entry.cardState(),
                    device(DeviceClass.EXIT_BARRIER, "B"), exit, finder));
            assertEquals(duration == allowance ? OysterTapAction.TOUCH_OUT : OysterTapAction.INCOMPLETE_EXIT_CHARGE,
                    result.tapAction());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "2026-12-24T08:00, A, B, 1030, 390",
            "2026-12-25T08:00, A, B, 695, 300",
            "2026-12-26T08:00, A, B, 695, 300",
            "2026-06-18T08:00, B, A, 1030, 390",
            "2026-06-18T14:00, B, A, 695, 300",
            "2026-06-18T17:00, B, A, 1030, 300",
            "2026-06-18T17:00, A, B, 1030, 390",
            "2026-06-18T16:00, A, B, 695, 300",
            "2026-06-18T18:55, A, B, 1030, 390"
    })
    void railPeakStatusDistinguishesDepositFromThroughFare(
            String localEntry, String origin, String destination, int deposit, int fare
    ) {
        Instant at = londonTime(localEntry);
        FareFinderCore finder = fareFinder(FareDataFixtures.snapshot(withBStationCharges()));
        OysterOutcome entry = oysterCore.process(query(card(5000), device(DeviceClass.ENTRY_BARRIER, origin),
                at, finder));
        assertEquals(Money.ofPence(5000 - deposit), entry.cardState().balance());
        OysterOutcome result = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, destination),
                at.plusSeconds(900), finder));
        assertEquals(OysterTapAction.TOUCH_OUT, result.tapAction());
        assertEquals(Money.ofPence(5000 - fare), result.cardState().balance());
    }

    @ParameterizedTest
    @CsvSource({
            "false, true, 300",
            "true, false, 390",
            "true, true, 390"
    })
    void zoneOneExceptionRequiresAnOriginOutsideZoneOne(boolean dualOrigin, boolean dualDestination, int fare) {
        var data = JsonParser.parseString(withBStationCharges()).getAsJsonObject();
        for (var station : data.getAsJsonArray("stations")) {
            var id = station.getAsJsonObject().get("id").getAsString();
            if ((dualOrigin && id.equals("B")) || (dualDestination && id.equals("A"))) {
                station.getAsJsonObject().add("zones", JsonParser.parseString("[1,2]"));
            }
        }
        FareFinderCore finder = fareFinder(FareDataFixtures.snapshot(data.toString()));
        Instant at = londonTime("2026-06-17T17:00");
        var entry = oysterCore.process(query(card(5000), device(DeviceClass.ENTRY_BARRIER, "B"), at, finder));
        var exit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "A"),
                at.plusSeconds(900), finder));
        assertEquals(OysterTapAction.TOUCH_OUT, exit.tapAction());
        assertEquals(Money.ofPence(5000 - fare), exit.cardState().balance());
    }

    @Test
    void eveningIntoZoneOneAppliesTheSameStatusToFareAndCap() {
        var data = JsonParser.parseString(withBStationCharges()).getAsJsonObject();
        data.getAsJsonArray("capLevels").add(JsonParser.parseString("""
                {"capIdentity":"off_peak","zones":[1,2,3],"discount":"adult","amountPence":590}
                """));
        FareFinderCore finder = fareFinder(FareDataFixtures.snapshot(data.toString()));
        Instant at = londonTime("2026-06-17T17:00");
        OysterCardState initial = card(2000, List.of(capLedger("off_peak", 580, Optional.of(new Zone(2)))));
        OysterOutcome entry = oysterCore.process(query(initial, device(DeviceClass.ENTRY_BARRIER, "B"), at, finder));
        OysterOutcome exit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "A"),
                at.plusSeconds(900), finder));
        assertEquals(Money.ofPence(300), exit.fareAssessments().get(0).uncappedTotalFare());
        assertEquals(Money.ofPence(1990), exit.cardState().balance());
        assertEquals(Money.ofPence(590), ledger(exit.cardState(), "off_peak").spentTotal());
        assertEquals(Optional.of(new Zone(3)), ledger(exit.cardState(), "off_peak").runningMaximumZone());

        OysterOutcome reverseEntry = oysterCore.process(query(initial, device(DeviceClass.ENTRY_BARRIER, "A"), at, finder));
        OysterOutcome reverseExit = oysterCore.process(query(reverseEntry.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                at.plusSeconds(900), finder));
        assertEquals(Money.ofPence(1610), reverseExit.cardState().balance());
        assertEquals(ledger(initial, "off_peak"), ledger(reverseExit.cardState(), "off_peak"));
    }

    @Test
    void holidayThresholdAndNoEntryExitFollowTheEffectiveSnapshot() {
        var original = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        original.add("publicHolidays", new JsonArray());
        var later = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        later.addProperty("snapshotId", "2026-12-25");
        later.addProperty("validFrom", "2026-12-25");
        var finder = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(
                FareDataFixtures.snapshot(original.toString()), FareDataFixtures.snapshot(later.toString()))));
        Instant at = londonTime("2026-12-25T08:00");
        var entry = device(DeviceClass.ENTRY_BARRIER, "A");
        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE,
                oysterCore.process(query(card(200), entry, at.minus(Duration.ofDays(1)), finder)).category());
        assertEquals(OysterTapAction.TOUCH_IN, oysterCore.process(query(card(200), entry, at, finder)).tapAction());
        var exit = oysterCore.process(query(card(1000), device(DeviceClass.EXIT_BARRIER, "A"), at, finder));
        assertEquals(OysterTapAction.INCOMPLETE_EXIT_CHARGE, exit.tapAction());
        assertEquals(Money.ofPence(405), exit.cardState().balance());
    }

    @ParameterizedTest
    @CsvSource({
            "2026-06-17T00:00, false",
            "2026-06-17T00:01, true",
            "2026-06-17T02:00, true",
            "2026-06-18T04:29, true",
            "2026-06-18T04:30, false"
    })
    void travelcardBoundariesApplyToNewJourneysAndExitsWithoutAnEntry(String localTime, boolean covered) {
        OysterCardState card = card(1000, List.of(), List.of(oneDayTravelcard()));
        FareFinderCore finder = fareFinder();
        Instant at = londonTime(localTime);
        DeviceContext[] devices = {
                device(DeviceClass.ENTRY_BARRIER, "A"),
                device(DeviceClass.EXIT_BARRIER, "A"),
                bus(),
                tram()
        };
        long[] payAsYouGoBalances = {305, 405, 825, 825};
        for (int i = 0; i < devices.length; i++) {
            OysterOutcome result = oysterCore.process(query(card, devices[i], at, finder));
            assertEquals(OutcomeCategory.ACCEPTED, result.category());
            assertEquals(Money.ofPence(covered ? 1000 : payAsYouGoBalances[i]),
                    result.cardState().balance(), devices[i].deviceClass().name());
        }
    }

    @ParameterizedTest
    @CsvSource({
            "2026-06-16T23:50, 2026-06-17T00:20, 780",
            "2026-06-18T04:29, 2026-06-18T04:50, 1000"
    })
    void railTouchOutUsesOriginalTouchInAcrossValidityBoundaries(String from, String to, long expectedBalance) {
        FareFinderCore finder = fareFinder();
        OysterOutcome entry = oysterCore.process(query(card(1000, List.of(), List.of(oneDayTravelcard())),
                device(DeviceClass.ENTRY_BARRIER, "A"), londonTime(from), finder));
        OysterOutcome exit = oysterCore.process(query(entry.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"), londonTime(to), finder));

        assertEquals(OutcomeCategory.ACCEPTED, entry.category());
        assertEquals(OysterTapAction.TOUCH_OUT, exit.tapAction());
        assertEquals(Money.ofPence(expectedBalance), exit.cardState().balance());
    }

    @Test
    void outOfStationInterchangeKeepsOriginalTravelcardValidityAfterCutoff() {
        FareFinderCore finder = fareFinder(FareDataFixtures.snapshot(withQEntryCharges()));
        OysterOutcome entry = oysterCore.process(query(card(1000, List.of(), List.of(oneDayTravelcard())),
                device(DeviceClass.ENTRY_BARRIER, "A"), londonTime("2026-06-18T04:20"), finder));
        OysterOutcome firstExit = oysterCore.process(query(entry.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"), londonTime("2026-06-18T04:28"), finder));
        OysterOutcome reentry = oysterCore.process(query(firstExit.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"), londonTime("2026-06-18T04:35"), finder));
        OysterOutcome finalExit = oysterCore.process(query(reentry.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"), londonTime("2026-06-18T04:50"), finder));

        assertEquals(Money.ofPence(1000), firstExit.cardState().balance());
        assertEquals(OysterTapAction.OSI_REENTRY, reentry.tapAction());
        assertEquals(entry.cardState().journeyState().orElseThrow().originalTouchInTime(),
                reentry.cardState().journeyState().orElseThrow().originalTouchInTime());
        assertEquals(Money.ofPence(1000), reentry.cardState().balance());
        assertEquals(OysterTapAction.TOUCH_OUT, finalExit.tapAction());
        assertEquals(Money.ofPence(1000), finalExit.cardState().balance());
    }

    @Test
    void ordinaryRailTouchInAndTouchOutUseDepositInvariant() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, touchIn.category());
        assertEquals(Money.ofPence(305), touchIn.cardState().balance());
        assertEquals(Money.ofPence(-695), touchIn.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(695), touchIn.cardState().journeyState().orElseThrow().deposit());

        OysterOutcome touchOut = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, touchOut.category());
        assertEquals(Money.ofPence(700), touchOut.cardState().balance());
        assertEquals(Money.ofPence(395), touchOut.balanceMovements().get(0).amount());
        JourneyState journey = touchOut.cardState().journeyState().orElseThrow();
        assertEquals(JourneyStatus.CLOSED_REACTIVATABLE, journey.status());
        assertEquals(Money.ofPence(300), journey.deposit());
        assertEquals(Money.ofPence(300), journey.committedFare());
    }

    @Test
    void completedJourneyDoesNotRequireMjtForAnUnrelatedFreshEntryNextDay() {
        FareFinderCore fares = fareFinder();
        OysterOutcome firstEntry = oysterCore.process(query(
                card(2000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fares));
        OysterOutcome firstExit = oysterCore.process(query(
                firstEntry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(20 * 60), fares));

        OysterOutcome nextEntry = oysterCore.process(query(
                firstExit.cardState(), device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM.plusSeconds(24 * 60 * 60), fares));

        assertEquals(OutcomeCategory.ACCEPTED, nextEntry.category());
        assertEquals(OysterTapAction.TOUCH_IN, nextEntry.tapAction());
        assertEquals(Money.ofPence(-695), nextEntry.balanceMovements().get(0).amount());
        assertFalse(nextEntry.cardState().journeyState().orElseThrow().journeyChainId()
                .equals(firstExit.cardState().journeyState().orElseThrow().journeyChainId()));
    }

    @Test
    void railTouchInAuthorityUsesEntryThresholdRatherThanEntryCharge() {
        OysterOutcome accepted = oysterCore.process(query(card(200), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, accepted.category());
        assertEquals(OysterTapAction.TOUCH_IN, accepted.tapAction());
        assertEquals(Money.ofPence(-495), accepted.cardState().balance());
        assertEquals(Money.ofPence(-695), accepted.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(695), accepted.cardState().journeyState().orElseThrow().deposit());

        OysterOutcome rejected = oysterCore.process(query(card(199), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, rejected.category());
        assertEquals(OysterFailureReason.INSUFFICIENT_ENTRY_BALANCE, rejected.failureReason());
        assertEquals(OysterTapAction.REJECTED, rejected.tapAction());
        assertEquals(Money.ofPence(199), rejected.cardState().balance());
        assertTrue(rejected.balanceMovements().isEmpty());
    }

    @Test
    void travelcardDoesNotBypassRailEntryBalanceThreshold() {
        OysterCardState travelcardCard = card(-25, List.of(), List.of(travelcard(1, 2)));

        OysterOutcome rejected = oysterCore.process(query(
                travelcardCard,
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder()
        ));

        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, rejected.category());
        assertEquals(OysterFailureReason.INSUFFICIENT_ENTRY_BALANCE, rejected.failureReason());
        assertEquals(OysterTapAction.REJECTED, rejected.tapAction());
        assertEquals(travelcardCard, rejected.cardState());
        assertTrue(rejected.balanceMovements().isEmpty());
    }

    @Test
    void continuationExitSetsDepositToFarePaidForLaterExit() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome continuationExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.CONTINUATION_EXIT_VALIDATOR, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder()
        ));

        assertEquals(Money.ofPence(780), continuationExit.cardState().balance());
        JourneyState activeJourney = continuationExit.cardState().journeyState().orElseThrow();
        assertEquals(JourneyStatus.ACTIVE, activeJourney.status());
        assertEquals(Money.ofPence(220), activeJourney.deposit());
        assertEquals(Money.ofPence(220), activeJourney.committedFare());

        OysterOutcome finalExit = oysterCore.process(query(
                continuationExit.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder()
        ));

        assertEquals(Money.ofPence(700), finalExit.cardState().balance());
        assertEquals(Money.ofPence(-80), finalExit.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(300), finalExit.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void osiReentryUsesPreReentryDepositLessNewDepositAndCanSelectHigherAlternative() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withQEntryCharges()));
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder));
        OysterOutcome touchOutAtP = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder
        ));

        assertEquals(Money.ofPence(780), touchOutAtP.cardState().balance());
        OysterOutcome osiReentryAtQ = oysterCore.process(query(
                touchOutAtP.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, osiReentryAtQ.category());
        assertEquals(Money.ofPence(305), osiReentryAtQ.cardState().balance());
        assertEquals(Money.ofPence(-475), osiReentryAtQ.balanceMovements().get(0).amount());
        JourneyState reactivated = osiReentryAtQ.cardState().journeyState().orElseThrow();
        assertEquals(Money.ofPence(695), reactivated.deposit());
        assertEquals(Money.ofPence(220), reactivated.committedFare());
        assertTrue(reactivated.osiHistory().get(0).demonstratedStations().contains(station("Q")));

        OysterOutcome finalExit = oysterCore.process(query(
                osiReentryAtQ.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(30 * 60),
                fareFinder
        ));

        assertEquals(Money.ofPence(670), finalExit.cardState().balance());
        assertEquals(Money.ofPence(365), finalExit.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(330), finalExit.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void repeatedOsiReentryProjectsToExistingEntryDepositWithoutFurtherCharge() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withQEntryCharges()));
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder));
        OysterOutcome touchOutAtP = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder
        ));
        OysterOutcome firstOsiReentryAtQ = oysterCore.process(query(
                touchOutAtP.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(15 * 60),
                fareFinder
        ));

        OysterOutcome repeatedOsiReentryAtQ = oysterCore.process(query(
                firstOsiReentryAtQ.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(18 * 60),
                fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, repeatedOsiReentryAtQ.category());
        assertEquals(OysterTapAction.OSI_REENTRY, repeatedOsiReentryAtQ.tapAction());
        assertEquals(firstOsiReentryAtQ.cardState().balance(), repeatedOsiReentryAtQ.cardState().balance());
        assertTrue(repeatedOsiReentryAtQ.balanceMovements().isEmpty());
        JourneyState journey = repeatedOsiReentryAtQ.cardState().journeyState().orElseThrow();
        assertEquals(JourneyStatus.ACTIVE, journey.status());
        assertEquals(Money.ofPence(695), journey.deposit());
        assertEquals(Optional.of(station("P")), journey.priorTouchOutStation());
        assertEquals(2, journey.osiHistory().size());
    }

    @Test
    void busTouchBreaksReactivatableRailJourneyBeforeLaterOsiPartnerTap() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withQEntryCharges()));
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder));
        OysterOutcome touchOutAtP = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder
        ));
        OysterOutcome busTouch = oysterCore.process(query(
                touchOutAtP.cardState(),
                bus(),
                TEN_AM.plusSeconds(12 * 60),
                fareFinder
        ));

        OysterOutcome laterTapAtQ = oysterCore.process(query(
                busTouch.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(15 * 60),
                fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, laterTapAtQ.category());
        assertEquals(OysterTapAction.TOUCH_IN, laterTapAtQ.tapAction());
        assertEquals(Money.ofPence(-90), laterTapAtQ.cardState().balance());
        assertEquals(List.of("ENTRY_CHARGE"), movementReasons(laterTapAtQ));
        assertTrue(laterTapAtQ.cardState().journeyState().orElseThrow().osiHistory().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"'P, West', 280", "P, 300", "West, 300"})
    void onlyTheWholeDemonstratedStationQualifies(String trace, int expected) {
        var input = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT.replace("\"P\"", "\"P, West\""))
                .getAsJsonObject();
        input.remove("travelcardProducts");
        input.getAsJsonArray("stations").add(JsonParser.parseString("{\"id\":\"P\",\"name\":\"Other\",\"zones\":[2]}"));
        input.getAsJsonArray("stations").add(JsonParser.parseString("{\"id\":\"West\",\"name\":\"West Cross\",\"zones\":[2]}"));
        var fares = fareFinder(new FareDataJsonCodec().decodeStrictAdminSubmission(input));
        var entry = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fares));
        var pink = oysterCore.process(query(entry.cardState(), device(DeviceClass.PINK_READER, trace),
                TEN_AM.plusSeconds(600), fares));
        var exit = oysterCore.process(query(pink.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(1200), fares));
        assertEquals(OysterTapAction.ROUTE_TRACE, pink.tapAction());
        assertEquals(Money.ofPence(expected), exit.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(1000 - expected), exit.cardState().balance());
    }

    @Test
    void pinkReaderRouteTraceSelectsLowerAlternativeFare() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome pinkTrace = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.PINK_READER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder()
        ));
        OysterOutcome touchOut = oysterCore.process(query(
                pinkTrace.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, pinkTrace.category());
        assertEquals(OysterTapAction.ROUTE_TRACE, pinkTrace.tapAction());
        assertEquals(Money.ofPence(720), touchOut.cardState().balance());
        assertEquals(Money.ofPence(280), touchOut.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void continuationEntryTraceSelectsTheSameAlternativeFareAsRouteDemonstration() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome continuationEntryTrace = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.CONTINUATION_ENTRY_BARRIER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder()
        ));
        OysterOutcome touchOut = oysterCore.process(query(
                continuationEntryTrace.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder()
        ));

        assertEquals(OysterTapAction.ROUTE_TRACE, continuationEntryTrace.tapAction());
        assertEquals(Money.ofPence(720), touchOut.cardState().balance());
        assertEquals(Money.ofPence(280), touchOut.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void onRouteExtraEvidencePreservesAlternativeWhileOffRouteEvidenceForcesDefault() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withExplicitEnRouteAlternative()));

        OysterOutcome onRouteTouchIn = oysterCore.process(query(
                card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder
        ));
        OysterOutcome requiredTrace = oysterCore.process(query(
                onRouteTouchIn.cardState(), device(DeviceClass.PINK_READER, "P"),
                TEN_AM.plusSeconds(5 * 60), fareFinder
        ));
        OysterOutcome onRouteExtraTrace = oysterCore.process(query(
                requiredTrace.cardState(), device(DeviceClass.PINK_READER, "Q"),
                TEN_AM.plusSeconds(10 * 60), fareFinder
        ));
        OysterOutcome onRouteExit = oysterCore.process(query(
                onRouteExtraTrace.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60), fareFinder
        ));

        OysterOutcome offRouteTouchIn = oysterCore.process(query(
                card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder
        ));
        OysterOutcome offRouteRequiredTrace = oysterCore.process(query(
                offRouteTouchIn.cardState(), device(DeviceClass.PINK_READER, "P"),
                TEN_AM.plusSeconds(5 * 60), fareFinder
        ));
        OysterOutcome offRouteExtraTrace = oysterCore.process(query(
                offRouteRequiredTrace.cardState(), device(DeviceClass.PINK_READER, "X"),
                TEN_AM.plusSeconds(10 * 60), fareFinder
        ));
        OysterOutcome offRouteExit = oysterCore.process(query(
                offRouteExtraTrace.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60), fareFinder
        ));

        assertEquals(Money.ofPence(720), onRouteExit.cardState().balance());
        assertEquals(Money.ofPence(280), onRouteExit.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(700), offRouteExit.cardState().balance());
        assertEquals(Money.ofPence(300), offRouteExit.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void scheduleCase19RecordsPinkTracesWithoutPartialPairMjt() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(
                FareDataFixtures.withScheduleCase19AlternativeWithoutPartialMjts()
        ));
        assertTrue(fareFinder.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(
                station("A"), station("C"), LocalDate.of(2026, 6, 17)
        )).candidates().isEmpty());
        assertTrue(fareFinder.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(
                station("A"), station("W"), LocalDate.of(2026, 6, 17)
        )).candidates().isEmpty());

        OysterOutcome onRouteTouchIn = oysterCore.process(query(
                card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder
        ));
        OysterOutcome requiredTrace = oysterCore.process(query(
                onRouteTouchIn.cardState(), device(DeviceClass.PINK_READER, "C"),
                TEN_AM.plusSeconds(5 * 60), fareFinder
        ));
        OysterOutcome onRouteExtraTrace = oysterCore.process(query(
                requiredTrace.cardState(), device(DeviceClass.PINK_READER, "W"),
                TEN_AM.plusSeconds(10 * 60), fareFinder
        ));
        OysterOutcome onRouteExit = oysterCore.process(query(
                onRouteExtraTrace.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60), fareFinder
        ));

        OysterOutcome offRouteTouchIn = oysterCore.process(query(
                card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder
        ));
        OysterOutcome offRouteRequiredTrace = oysterCore.process(query(
                offRouteTouchIn.cardState(), device(DeviceClass.PINK_READER, "C"),
                TEN_AM.plusSeconds(5 * 60), fareFinder
        ));
        OysterOutcome offRouteExtraTrace = oysterCore.process(query(
                offRouteRequiredTrace.cardState(), device(DeviceClass.PINK_READER, "X"),
                TEN_AM.plusSeconds(10 * 60), fareFinder
        ));
        OysterOutcome offRouteExit = oysterCore.process(query(
                offRouteExtraTrace.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60), fareFinder
        ));

        assertEquals(OysterTapAction.ROUTE_TRACE, requiredTrace.tapAction());
        assertEquals(OysterTapAction.ROUTE_TRACE, onRouteExtraTrace.tapAction());
        assertEquals(Money.ofPence(720), onRouteExit.cardState().balance());
        assertEquals(Money.ofPence(280), onRouteExit.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(OysterTapAction.ROUTE_TRACE, offRouteRequiredTrace.tapAction());
        assertEquals(OysterTapAction.ROUTE_TRACE, offRouteExtraTrace.tapAction());
        assertEquals(Money.ofPence(700), offRouteExit.cardState().balance());
        assertEquals(Money.ofPence(300), offRouteExit.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void activeContinuationEntryRecordsTraceWithoutPartialPairMjt() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(
                FareDataFixtures.withScheduleCase19AlternativeWithoutPartialMjts()
        ));
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder
        ));

        OysterOutcome trace = oysterCore.process(query(
                touchIn.cardState(), device(DeviceClass.CONTINUATION_ENTRY_BARRIER, "C"),
                TEN_AM.plusSeconds(5 * 60), fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, trace.category());
        assertEquals(OysterTapAction.ROUTE_TRACE, trace.tapAction());
        assertEquals(List.of(station("C")), trace.cardState().journeyState().orElseThrow().routingTraces().stream()
                .map(RoutingTrace::demonstratedStation)
                .toList());
    }

    @Test
    void multiStationAlternativeRequiresEveryDemonstratedStation() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withOnlyLowerAlternativeRequiringPAndQ()));

        OysterOutcome partialTouchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder));
        OysterOutcome partialTrace = oysterCore.process(query(
                partialTouchIn.cardState(),
                device(DeviceClass.PINK_READER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder
        ));
        OysterOutcome partialExit = oysterCore.process(query(
                partialTrace.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder
        ));

        OysterOutcome fullTouchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder));
        OysterOutcome pTrace = oysterCore.process(query(
                fullTouchIn.cardState(),
                device(DeviceClass.PINK_READER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder
        ));
        OysterOutcome qTrace = oysterCore.process(query(
                pTrace.cardState(),
                device(DeviceClass.CONTINUATION_ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(15 * 60),
                fareFinder
        ));
        OysterOutcome fullExit = oysterCore.process(query(
                qTrace.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder
        ));

        assertEquals(Money.ofPence(700), partialExit.cardState().balance());
        assertEquals(Money.ofPence(300), partialExit.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(730), fullExit.cardState().balance());
        assertEquals(Money.ofPence(270), fullExit.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void sameStationContinuationRefundsRetainedDepositBeforeFreshTouchIn() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome sameStationExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(60),
                fareFinder()
        ));

        assertEquals(Money.ofPence(305), sameStationExit.cardState().balance());
        assertTrue(sameStationExit.cardState().journeyState().orElseThrow().sameStationExit().isPresent());

        OysterOutcome freshTouchIn = oysterCore.process(query(
                sameStationExit.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder()
        ));

        assertEquals(Money.ofPence(305), freshTouchIn.cardState().balance());
        assertEquals(Money.ofPence(695), freshTouchIn.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(-695), freshTouchIn.balanceMovements().get(1).amount());
        assertTrue(freshTouchIn.cardState().journeyState().orElseThrow().sameStationExit().isEmpty());
    }

    @Test
    void sameStationContinuationCanReactivateThroughQualifyingOsi() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withZoneTwoMinimumAndPqEntryCharges()));
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "P"), TEN_AM, fareFinder));
        OysterOutcome sameStationExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(60),
                fareFinder
        ));
        OysterOutcome osiReentry = oysterCore.process(query(
                sameStationExit.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, osiReentry.category());
        assertEquals(OysterTapAction.OSI_REENTRY, osiReentry.tapAction());
        assertEquals(Money.ofPence(305), osiReentry.cardState().balance());
        JourneyState journey = osiReentry.cardState().journeyState().orElseThrow();
        assertEquals(JourneyStatus.ACTIVE, journey.status());
        assertTrue(journey.sameStationExit().isEmpty());
        assertTrue(journey.osiHistory().get(0).demonstratedStations().contains(station("Q")));
    }

    @Test
    void sameStationContinuationAfterFortyFiveMinutesKeepsRetainedDepositAsFinalFare() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome sameStationExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(60),
                fareFinder()
        ));
        OysterOutcome freshTouchIn = oysterCore.process(query(
                sameStationExit.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM.plusSeconds(47 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, freshTouchIn.category());
        assertEquals(Money.ofPence(-390), freshTouchIn.cardState().balance());
        assertEquals(1, freshTouchIn.balanceMovements().size());
        assertEquals(Money.ofPence(-695), freshTouchIn.balanceMovements().get(0).amount());
        assertTrue(freshTouchIn.cardState().journeyState().orElseThrow().sameStationExit().isEmpty());
    }

    @Test
    void sameStationExitBetweenTwoAndThirtyMinutesChargesMinimumSingleFare() {
        OysterOutcome touchIn = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome sameStationExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, sameStationExit.category());
        assertEquals(OysterTapAction.SAME_STATION_EXIT, sameStationExit.tapAction());
        assertEquals(Money.ofPence(800), sameStationExit.cardState().balance());
        assertEquals(Money.ofPence(495), sameStationExit.balanceMovements().get(0).amount());
        JourneyState journey = sameStationExit.cardState().journeyState().orElseThrow();
        assertEquals(JourneyStatus.CLOSED_REACTIVATABLE, journey.status());
        assertEquals(Money.ofPence(200), journey.deposit());
        assertEquals(Money.ofPence(200), journey.committedFare());
    }

    @Test
    void earlySameStationExitDoesNotTurnTheDepositIntoACarriedFare() {
        FareFinderCore fareFinder = ExampleFareDataFixtures.fareFinder();
        DeviceContext station = device(DeviceClass.STANDALONE_VALIDATOR, "ACB");
        Instant start = Instant.parse("2026-12-03T17:37:47.514Z");
        Instant finalExit = Instant.parse("2026-12-03T17:41:46.060Z");
        OysterOutcome touchIn = oysterCore.process(query(card(1500), station, start, fareFinder));
        assertEquals(OutcomeCategory.ACCEPTED, touchIn.category());
        assertEquals(Money.ofPence(1030), touchIn.cardState().journeyState().orElseThrow().deposit());

        OysterOutcome earlyExit = oysterCore.process(query(touchIn.cardState(), station, start.plusSeconds(20), fareFinder));
        assertEquals(OysterTapAction.SAME_STATION_EXIT, earlyExit.tapAction());
        assertTrue(earlyExit.balanceMovements().isEmpty());
        JourneyState retained = earlyExit.cardState().journeyState().orElseThrow();
        assertTrue(retained.active());
        assertEquals(Money.ofPence(1030), retained.deposit());
        assertEquals(Money.ZERO, retained.committedFare());

        OysterOutcome settled = oysterCore.process(query(earlyExit.cardState(), station, finalExit, fareFinder));
        assertEquals(OysterTapAction.SAME_STATION_EXIT, settled.tapAction());
        assertEquals(JourneyStatus.CLOSED_REACTIVATABLE, settled.cardState().journeyState().orElseThrow().status());
        assertEquals(Money.ofPence(210), settled.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(820), settled.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(1290), settled.cardState().balance());
    }

    @Test
    void fulTopUpIsAppliedOnceBeforeDeviceProcessing() {
        FulInstruction topUp = new FulInstruction(
                new FulInstructionId("ful-1"),
                CARD_NUMBER,
                FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(500)),
                Optional.empty(),
                TEN_AM
        );
        OysterOutcome first = oysterCore.process(query(card(100), bus(), TEN_AM, List.of(topUp), fareFinder()));
        OysterOutcome second = oysterCore.process(query(first.cardState(), bus(), TEN_AM.plusSeconds(60), List.of(topUp), fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, first.category());
        assertEquals(Money.ofPence(425), first.cardState().balance());
        assertEquals(Money.ofPence(500), first.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(-175), first.balanceMovements().get(1).amount());
        assertEquals(Money.ofPence(425), second.cardState().balance());
        assertTrue(second.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-1")));
    }

    @Test
    void fulRefundTravelcardLoadAndTerminationMutateCardStateBeforeRejection() {
        TravelcardEntitlement travelcard = travelcard(1, 2);
        ConcessionEntitlement concession = new ConcessionEntitlement(
                new DiscountEntitlement("16-plus"),
                Optional.of(LocalDate.parse("2026-12-31"))
        );
        FulInstruction refund = new FulInstruction(
                new FulInstructionId("ful-refund"),
                CARD_NUMBER,
                FulInstructionType.REFUND,
                Optional.of(Money.ofPence(50)),
                Optional.empty(),
                TEN_AM
        );
        FulInstruction loadTravelcard = new FulInstruction(
                new FulInstructionId("ful-travelcard"),
                CARD_NUMBER,
                FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(),
                Optional.of(travelcard),
                TEN_AM
        );
        FulInstruction concessionUpdate = new FulInstruction(
                new FulInstructionId("ful-concession"),
                CARD_NUMBER,
                FulInstructionType.CONCESSION_UPDATE,
                Optional.empty(),
                Optional.empty(),
                Optional.of(concession),
                TEN_AM
        );
        FulInstruction termination = new FulInstruction(
                new FulInstructionId("ful-termination"),
                CARD_NUMBER,
                FulInstructionType.TERMINATION,
                Optional.empty(),
                Optional.empty(),
                TEN_AM
        );

        OysterOutcome outcome = oysterCore.process(query(
                card(100),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                List.of(refund, loadTravelcard, concessionUpdate, termination),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.CARD_DISABLED, outcome.category());
        assertEquals(OysterFailureReason.CARD_DISABLED, outcome.failureReason());
        assertEquals(Money.ofPence(150), outcome.cardState().balance());
        assertTrue(outcome.cardState().terminated());
        assertEquals(concession, outcome.cardState().concessionEntitlement());
        assertTrue(outcome.cardState().travelcards().contains(travelcard));
        assertTrue(outcome.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-refund")));
        assertTrue(outcome.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-travelcard")));
        assertTrue(outcome.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-concession")));
        assertTrue(outcome.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-termination")));
    }

    @Test
    void failedFulInstructionDoesNotAbortValidationDeviceProcessing() {
        FulInstruction disjointTravelcard = new FulInstruction(
                new FulInstructionId("ful-disjoint"),
                CARD_NUMBER,
                FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(),
                Optional.of(travelcard(4, 5)),
                TEN_AM
        );

        OysterOutcome outcome = oysterCore.process(query(
                card(1000, List.of(), List.of(travelcard(1, 2))),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                List.of(disjointTravelcard),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, outcome.category());
        assertEquals(OysterTapAction.TOUCH_IN, outcome.tapAction());
        assertEquals(Money.ofPence(1000), outcome.cardState().balance());
        assertEquals(List.of(travelcard(1, 2)), outcome.cardState().travelcards());
        assertFalse(outcome.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-disjoint")));
        assertEquals(1, outcome.fulInstructionFailures().size());
        FulInstructionFailure failure = outcome.fulInstructionFailures().get(0);
        assertEquals(disjointTravelcard, failure.instruction());
        assertEquals(TEN_AM, failure.failedAt());
        assertEquals(FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS, failure.reason());
    }

    @Test
    void pomInteractionsAreOutsideOysterCore() {
        assertThrows(
                IllegalArgumentException.class,
                () -> oysterCore.process(query(card(1000), pom(), TEN_AM, fareFinder()))
        );
    }

    @Test
    void busHopperChargesOnlyFirstTapInWindowAndNegativeBalanceLocksOutNextBusTap() {
        OysterOutcome firstBus = oysterCore.process(query(card(500), bus(), TEN_AM, fareFinder()));
        OysterOutcome hopperBus = oysterCore.process(query(firstBus.cardState(), bus(), TEN_AM.plusSeconds(30 * 60), fareFinder()));

        assertEquals(Money.ofPence(325), firstBus.cardState().balance());
        assertEquals(Money.ofPence(-175), firstBus.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(325), hopperBus.cardState().balance());
        assertTrue(hopperBus.balanceMovements().isEmpty());
        assertFalse(firstBus.fareAssessments().get(0).capReducedCharge());
        assertFalse(hopperBus.fareAssessments().get(0).capReducedCharge());
        assertEquals(Money.ZERO, hopperBus.fareAssessments().get(0).uncappedTotalFare());

        OysterOutcome negativeBus = oysterCore.process(query(card(100), bus(), TEN_AM, fareFinder()));
        OysterOutcome lockedOut = oysterCore.process(query(negativeBus.cardState(), bus(), TEN_AM.plusSeconds(2 * 60 * 60), fareFinder()));

        assertEquals(Money.ofPence(-75), negativeBus.cardState().balance());
        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, lockedOut.category());
        assertTrue(negativeBus.emergencyFare());
    }

    @Test
    void negativeRailBalanceAllowsOneBusEmergencyFareBeforeBusTramDebtLockout() {
        OysterOutcome emergencyFare = oysterCore.process(query(card(-25), bus(), TEN_AM, fareFinder()));
        OysterOutcome lockedOut = oysterCore.process(query(
                emergencyFare.cardState(),
                bus(),
                TEN_AM.plusSeconds(2 * 60 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, emergencyFare.category());
        assertEquals(Money.ofPence(-200), emergencyFare.cardState().balance());
        assertEquals(Money.ofPence(-175), emergencyFare.balanceMovements().get(0).amount());
        assertTrue(emergencyFare.cardState().hopperState().negativeBusTramDebt());
        assertTrue(emergencyFare.emergencyFare());
        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, lockedOut.category());
        assertEquals(OysterFailureReason.NEGATIVE_BUS_TRAM_LOCKOUT, lockedOut.failureReason());
    }

    @Test
    void emergencyFareDebtRejectsAFreeHopperContinuation() {
        OysterOutcome emergencyFare = oysterCore.process(query(card(-25), bus(), TEN_AM, fareFinder()));
        OysterOutcome lockedOut = oysterCore.process(query(
                emergencyFare.cardState(),
                bus(),
                TEN_AM.plusSeconds(30 * 60),
                fareFinder()
        ));

        assertTrue(emergencyFare.emergencyFare());
        assertTrue(emergencyFare.cardState().hopperState().negativeBusTramDebt());
        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, lockedOut.category());
        assertEquals(OysterFailureReason.NEGATIVE_BUS_TRAM_LOCKOUT, lockedOut.failureReason());
        assertEquals(emergencyFare.cardState(), lockedOut.cardState());
        assertTrue(lockedOut.balanceMovements().isEmpty());
    }

    @Test
    void activeTravelcardAllowsBusAndEligibleTramWithNegativeRailBalance() {
        OysterCardState travelcardCard = card(-75, List.of(), List.of(travelcard(3, 4)));

        OysterOutcome bus = oysterCore.process(query(travelcardCard, bus(), TEN_AM, fareFinder()));
        OysterOutcome tram = oysterCore.process(query(travelcardCard, tram(), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, bus.category());
        assertEquals(Money.ofPence(-75), bus.cardState().balance());
        assertTrue(bus.balanceMovements().isEmpty());
        assertFalse(bus.cardState().hopperState().negativeBusTramDebt());
        assertFalse(bus.emergencyFare());
        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(Money.ofPence(-75), tram.cardState().balance());
        assertTrue(tram.balanceMovements().isEmpty());
        assertFalse(tram.cardState().hopperState().negativeBusTramDebt());
        assertFalse(bus.fareAssessments().get(0).capReducedCharge());
        assertFalse(tram.fareAssessments().get(0).capReducedCharge());
        assertFalse(tram.emergencyFare());
    }

    @Test
    void activeTravelcardBypassesButPreservesPreExistingBusTramDebt() {
        OysterCardState indebtedTravelcard = withHopperState(
                card(-75, List.of(), List.of(travelcard(3, 4))),
                new HopperState(Optional.of(TEN_AM.minusSeconds(2 * 60 * 60)), true)
        );

        OysterOutcome bus = oysterCore.process(query(indebtedTravelcard, bus(), TEN_AM, fareFinder()));
        OysterOutcome tram = oysterCore.process(query(indebtedTravelcard, tram(), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, bus.category());
        assertEquals(Money.ofPence(-75), bus.cardState().balance());
        assertTrue(bus.balanceMovements().isEmpty());
        assertTrue(bus.cardState().hopperState().negativeBusTramDebt());
        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(Money.ofPence(-75), tram.cardState().balance());
        assertTrue(tram.balanceMovements().isEmpty());
        assertTrue(tram.cardState().hopperState().negativeBusTramDebt());
    }

    @Test
    void zeroChargePaygHopperTapAtNegativeBalanceStillCreatesBusTramDebt() {
        OysterCardState negativePaygCard = withHopperState(
                card(-75),
                new HopperState(Optional.of(TEN_AM.minusSeconds(30 * 60)), false)
        );

        OysterOutcome hopperTap = oysterCore.process(query(negativePaygCard, bus(), TEN_AM, fareFinder()));
        OysterOutcome lockedOut = oysterCore.process(query(
                hopperTap.cardState(),
                bus(),
                TEN_AM.plusSeconds(2 * 60 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, hopperTap.category());
        assertEquals(Money.ofPence(-75), hopperTap.cardState().balance());
        assertTrue(hopperTap.balanceMovements().isEmpty());
        assertTrue(hopperTap.cardState().hopperState().negativeBusTramDebt());
        assertTrue(hopperTap.emergencyFare());
        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, lockedOut.category());
        assertEquals(OysterFailureReason.NEGATIVE_BUS_TRAM_LOCKOUT, lockedOut.failureReason());
    }

    @Test
    void zeroChargePaygHopperTapAtLowPositiveBalanceIsNotAnEmergencyFare() {
        OysterCardState lowPositivePaygCard = withHopperState(
                card(50),
                new HopperState(Optional.of(TEN_AM.minusSeconds(30 * 60)), false)
        );

        OysterOutcome hopperTap = oysterCore.process(query(lowPositivePaygCard, bus(), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, hopperTap.category());
        assertEquals(Money.ofPence(50), hopperTap.cardState().balance());
        assertTrue(hopperTap.balanceMovements().isEmpty());
        assertFalse(hopperTap.cardState().hopperState().negativeBusTramDebt());
        assertFalse(hopperTap.emergencyFare());
    }

    @Test
    void configuredZeroPaygFareAtNegativeBalanceIsNotATravelcardCarveOut() {
        FareFinderCore zeroPaygFareFinder = fareFinder(FareDataFixtures.snapshot(
                FareDataFixtures.BASE_SNAPSHOT.replace(
                        "{\"mode\": \"BUS\", \"discount\": \"adult\", \"amountPence\": 175}",
                        "{\"mode\": \"BUS\", \"discount\": \"adult\", \"amountPence\": 0}"
                )
        ));

        OysterOutcome emergencyFare = oysterCore.process(query(card(-75), bus(), TEN_AM, zeroPaygFareFinder));
        OysterOutcome lockedOut = oysterCore.process(query(
                emergencyFare.cardState(),
                bus(),
                TEN_AM.plusSeconds(2 * 60 * 60),
                zeroPaygFareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, emergencyFare.category());
        assertEquals(Money.ofPence(-75), emergencyFare.cardState().balance());
        assertTrue(emergencyFare.balanceMovements().isEmpty());
        assertTrue(emergencyFare.cardState().hopperState().negativeBusTramDebt());
        assertTrue(emergencyFare.emergencyFare());
        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, lockedOut.category());
        assertEquals(OysterFailureReason.NEGATIVE_BUS_TRAM_LOCKOUT, lockedOut.failureReason());
    }

    @ParameterizedTest
    @CsvSource({
            "BUS,  off_peak, time,   04:24:59",
            "TRAM, off_peak, time,   04:24:59",
            "BUS,  off_peak, time,   04:25:00",
            "TRAM, off_peak, time,   04:25:00",
            "BUS,  all_day,  origin, 04:29:59",
            "TRAM, all_day,  origin, 04:29:59",
            "BUS,  all_day,  peak,   04:25:00",
            "TRAM, all_day,  peak,   04:25:00",
            "BUS,  all_day,  rail,   04:25:00",
            "TRAM, all_day,  rail,   04:25:00"
    })
    void busAndTramUseExhaustedCapsRegardlessOfRailQualifications(
            TransportMode mode, String cap, String condition, String time
    ) {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        data.remove("travelcardProducts");
        data.add("capLevels", JsonParser.parseString("""
                [{"capIdentity":"%s","zones":[1,2],"discount":"adult","amountPence":100}]
                """.formatted(cap)));
        for (var element : data.getAsJsonArray("capIdentities")) {
            var identity = element.getAsJsonObject();
            if (!identity.get("id").getAsString().equals(cap)) {
                continue;
            }
            for (var item : identity.getAsJsonArray("applicabilityRules")) {
                var rule = item.getAsJsonObject();
                switch (condition) {
                    case "time" -> {
                        if (rule.get("id").getAsString().equals("off-peak-bus-tram-all-day")) {
                            rule.addProperty("endRailwayTime", "04:25_NEXT_DAY");
                        }
                    }
                    case "origin" -> {
                        data.getAsJsonArray("stations").add(JsonParser.parseString("""
                                {"id":"A, West","name":"Station A, West","zones":[2]}
                                """));
                        rule.add("originStations", JsonParser.parseString("[\"A, West\"]"));
                    }
                    case "peak" -> rule.add("farePeakStatuses", JsonParser.parseString("[\"PEAK\"]"));
                    case "rail" -> rule.add("eligibleJourneys", JsonParser.parseString("""
                            [{"kind":"RAIL","capZoneCondition":"CAP_HAS_ZONES"}]
                            """));
                    default -> throw new AssertionError(condition);
                }
            }
        }
        var fares = fareFinder(new FareDataJsonCodec().decodeStrictAdminSubmission(data));
        var exhausted = capLedger(cap, 100, Optional.of(new Zone(2)));
        var result = oysterCore.process(query(card(5000, List.of(exhausted)), mode == TransportMode.BUS ? bus() : tram(),
                londonTime("2026-06-18T" + time), fares));

        assertEquals(OutcomeCategory.ACCEPTED, result.category());
        assertEquals(Money.ofPence(5000), result.cardState().balance());
        assertEquals(exhausted, ledger(result.cardState(), cap));
        var assessment = result.fareAssessments().get(0);
        assertEquals(mode, assessment.component());
        assertEquals(Money.ofPence(175), assessment.uncappedTotalFare());
        assertEquals(Money.ZERO, assessment.committedFareAfter());
        assertTrue(assessment.capReducedCharge());
    }

    @ParameterizedTest
    @EnumSource(value = TransportMode.class, names = {"BUS", "TRAM"})
    void absentCapLevelDoesNotMakeBusOrTramFree(TransportMode mode) {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        data.remove("travelcardProducts");
        data.add("capLevels", new JsonArray());
        var fares = fareFinder(new FareDataJsonCodec().decodeStrictAdminSubmission(data));
        var existing = capLedger("all_day", 100, Optional.of(new Zone(2)));
        var result = oysterCore.process(query(card(5000, List.of(existing)), mode == TransportMode.BUS ? bus() : tram(),
                TEN_AM, fares));

        assertEquals(OutcomeCategory.ACCEPTED, result.category());
        assertEquals(Money.ofPence(4825), result.cardState().balance());
        assertFalse(result.fareAssessments().get(0).capReducedCharge());
    }

    @Test
    void tramFareIsLimitedByBusTramDailyCapAndContributesToZonalLedgers() {
        OysterCardState cappedCard = card(1000, List.of(capLedger("bus_tram_daily", 500, Optional.empty())));
        OysterOutcome tram = oysterCore.process(query(cappedCard, tram(), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.BUS_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(975), tram.cardState().balance());
        assertEquals(Money.ofPence(-25), tram.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(525), ledger(tram.cardState(), "bus_tram_daily").spentTotal());
        assertEquals(Money.ofPence(25), ledger(tram.cardState(), "off_peak").spentTotal());
        assertTrue(ledger(tram.cardState(), "off_peak").runningMaximumZone().isEmpty());
        JourneyFareAssessment assessment = tram.fareAssessments().get(0);
        assertTrue(assessment.capReducedCharge());
        assertEquals(TransportMode.TRAM, assessment.component());
        assertEquals(Money.ofPence(175), assessment.uncappedTotalFare());
        assertEquals(Money.ofPence(25), assessment.committedFareAfter());
        assertEquals(tram.cardState().lastTransaction().orElseThrow().transactionId().toString(), assessment.journeyChainId());
    }

    @Test
    void linkedTramAfterImmediateRailEntryReversesEntryAndChargesTram() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        OysterOutcome tram = oysterCore.process(query(
                touchIn.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(60),
                fareFinder(),
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.BUS_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(825), tram.cardState().balance());
        assertTrue(tram.cardState().journeyState().isEmpty());
        assertEquals(List.of("RAIL_ENTRY_REVERSAL", "TRAM_FARE"), movementReasons(tram));
        assertEquals(1, tram.fareAssessments().size());
        assertEquals(TransportMode.TRAM, tram.fareAssessments().get(0).component());
        assertEquals(OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED, tram.reversalDetails().get(0).reversalAction());
        assertEquals(OysterTapAction.BUS_TRAM_TOUCH, tram.cardState().lastTransaction().orElseThrow().tapAction().orElseThrow());
    }

    @Test
    void fulApplicationBlocksImmediateRailEntryReversalAtLinkedTram() {
        GatelineProcessingSettings settings = gatelineSettings("P", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        FulInstruction topUp = new FulInstruction(
                new FulInstructionId("ful-gateline"),
                CARD_NUMBER,
                FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(500)),
                Optional.empty(),
                TEN_AM.plusSeconds(30)
        );

        OysterOutcome tram = oysterCore.process(query(
                touchIn.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(60),
                List.of(topUp),
                fareFinder(),
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(1105), tram.cardState().balance());
        assertTrue(tram.reversalDetails().isEmpty());
        assertEquals(List.of("FUL_TOP_UP", "RAIL_FARE_ADJUSTMENT", "TRAM_FARE"), movementReasons(tram));
        assertTrue(tram.cardState().appliedFulInstructionIds().contains(new FulInstructionId("ful-gateline")));
        assertEquals(List.of(TransportMode.RAIL, TransportMode.TRAM),
                tram.fareAssessments().stream().map(JourneyFareAssessment::component).toList());
        assertEquals(touchIn.journeyChainId().orElseThrow(), tram.fareAssessments().get(0).journeyChainId());
    }

    @Test
    void linkedTramWithActiveRailJourneyTouchesOutThenChargesTram() {
        GatelineProcessingSettings settings = gatelineSettings("P", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        OysterOutcome trace = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.PINK_READER, "Q"),
                TEN_AM.plusSeconds(5 * 60),
                fareFinder(),
                settings
        ));

        OysterOutcome tram = oysterCore.process(query(
                trace.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder(),
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(605), tram.cardState().balance());
        assertTrue(tram.cardState().journeyState().isEmpty());
        assertEquals(List.of("RAIL_FARE_ADJUSTMENT", "TRAM_FARE"), movementReasons(tram));
        assertEquals(List.of(TransportMode.RAIL, TransportMode.TRAM),
                tram.fareAssessments().stream().map(JourneyFareAssessment::component).toList());
        assertEquals(Money.ofPence(220), tram.fareAssessments().get(0).committedFareAfter());
        assertEquals(Money.ofPence(175), tram.fareAssessments().get(1).committedFareAfter());
    }

    @Test
    void linkedTramPricesAtRailStationAndRecordsItsVirtualStopIdentity() {
        GatelineProcessingSettings settings = gatelineSettings("P", "TRAM-P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder(), settings));
        OysterOutcome trace = oysterCore.process(query(
                touchIn.cardState(), device(DeviceClass.PINK_READER, "Q"),
                TEN_AM.plusSeconds(5 * 60), fareFinder(), settings));

        OysterOutcome tram = oysterCore.process(query(
                trace.cardState(), tram("TRAM-P"), TEN_AM.plusSeconds(10 * 60),
                fareFinder(), settings));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(605), tram.cardState().balance());
        assertEquals(List.of(TransportMode.RAIL, TransportMode.TRAM),
                tram.fareAssessments().stream().map(JourneyFareAssessment::component).toList());
        assertEquals(Optional.of(new StationId("TRAM-P")), tram.fareAssessments().get(0).settledAtStation());
    }

    @Test
    void failedTramComponentStillRetainsTheRailSettlementEvidence() {
        GatelineProcessingSettings settings = gatelineSettings("P", "P");
        var data = com.google.gson.JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        data.getAsJsonArray("busTramFares").remove(1);
        FareFinderCore noTramFare = fareFinder(FareDataFixtures.snapshot(data.toString()));
        OysterOutcome entry = oysterCore.process(query(card(1000), device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM, fareFinder(), settings));
        OysterOutcome trace = oysterCore.process(query(entry.cardState(), device(DeviceClass.PINK_READER, "Q"),
                TEN_AM.plusSeconds(300), fareFinder(), settings));
        OysterOutcome result = oysterCore.process(query(trace.cardState(), tram("P"),
                TEN_AM.plusSeconds(600), noTramFare, settings));

        assertEquals(OutcomeCategory.UNSUPPORTED, result.category());
        assertEquals(OysterFailureReason.FARE_DATA_UNSUPPORTED, result.failureReason());
        assertEquals(Money.ofPence(780), result.cardState().balance());
        assertEquals(1, result.fareAssessments().size());
        assertEquals(TransportMode.RAIL, result.fareAssessments().get(0).component());
        assertEquals(Money.ofPence(220), result.fareAssessments().get(0).committedFareAfter());
    }

    @Test
    void railExtensionAndMinimumFareRetainOutsideTravelcardEvidence() {
        OysterOutcome entry = oysterCore.process(query(card(1000, List.of(), List.of(travelcard(1, 2))),
                device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome exit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(1200), fareFinder()));
        assertEquals(OutcomeCategory.ACCEPTED, exit.category());
        assertEquals(Money.ofPence(150), exit.fareAssessments().get(0).outsideTravelcardCharge());

        OysterOutcome outsideEntry = oysterCore.process(query(card(1000, List.of(), List.of(travelcard(3, 4))),
                device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome sameStationExit = oysterCore.process(query(outsideEntry.cardState(), device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(600), fareFinder()));
        assertEquals(OutcomeCategory.ACCEPTED, sameStationExit.category());
        JourneyFareAssessment minimum = sameStationExit.fareAssessments().get(0);
        assertTrue(minimum.outsideTravelcardCharge().compareTo(Money.ZERO) > 0);
        assertEquals(minimum.committedFareAfter(), minimum.outsideTravelcardCharge());
    }

    @Test
    void uncoveredTramRecordsPositiveExtensionButHopperDoesNot() {
        OysterOutcome tram = oysterCore.process(query(card(1000, List.of(), List.of(travelcard(1, 2))),
                tram(), TEN_AM, fareFinder()));
        assertEquals(Money.ofPence(175), tram.fareAssessments().get(0).outsideTravelcardCharge());
        OysterOutcome hopper = oysterCore.process(query(tram.cardState(), tram(), TEN_AM.plusSeconds(600), fareFinder()));
        assertEquals(Money.ZERO, hopper.fareAssessments().get(0).outsideTravelcardCharge());
        assertFalse(hopper.fareAssessments().get(0).capReducedCharge());
    }

    @Test
    void linkedTramAfterOsiReentryStillTouchesOutRailJourneyThenChargesTram() {
        GatelineProcessingSettings settings = gatelineSettings("P", "P");
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withQEntryCharges()));
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder,
                settings
        ));
        OysterOutcome touchOutAtP = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder,
                settings
        ));
        OysterOutcome osiReentryAtQ = oysterCore.process(query(
                touchOutAtP.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "Q"),
                TEN_AM.plusSeconds(15 * 60),
                fareFinder,
                settings
        ));

        OysterOutcome tram = oysterCore.process(query(
                osiReentryAtQ.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder,
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(605), tram.cardState().balance());
        assertTrue(tram.cardState().journeyState().isEmpty());
        assertEquals(List.of("RAIL_FARE_ADJUSTMENT", "TRAM_FARE"), movementReasons(tram));
    }

    @Test
    void linkedTramAfterContinuationExitFallsBackToOrdinaryTramProcessing() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        OysterOutcome continuationExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.CONTINUATION_EXIT_VALIDATOR, "P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder(),
                settings
        ));

        OysterOutcome tram = oysterCore.process(query(
                continuationExit.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(11 * 60),
                fareFinder(),
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.BUS_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(605), tram.cardState().balance());
        assertTrue(tram.cardState().journeyState().isEmpty());
        assertEquals(List.of("TRAM_FARE"), movementReasons(tram));
    }

    @Test
    void linkedTramWithSameStationRetainedDepositFallsBackToOrdinaryTramProcessing() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        OysterOutcome sameStationRetention = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(60),
                fareFinder(),
                settings
        ));

        OysterOutcome tram = oysterCore.process(query(
                sameStationRetention.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(2 * 60),
                fareFinder(),
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, tram.category());
        assertEquals(OysterTapAction.BUS_TRAM_TOUCH, tram.tapAction());
        assertEquals(Money.ofPence(130), tram.cardState().balance());
        assertTrue(tram.cardState().journeyState().isEmpty());
        assertEquals(List.of("TRAM_FARE"), movementReasons(tram));
    }

    @Test
    void linkedPinkAfterImmediateTramTouchReversesTramAndTouchesIn() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P");
        OysterOutcome tram = oysterCore.process(query(
                card(1000),
                tram("P"),
                TEN_AM,
                fareFinder(),
                settings
        ));

        OysterOutcome pink = oysterCore.process(query(
                tram.cardState(),
                device(DeviceClass.PINK_READER, "A"),
                TEN_AM.plusSeconds(60),
                fareFinder(),
                settings
        ));

        assertEquals(OutcomeCategory.ACCEPTED, pink.category());
        assertEquals(OysterTapAction.TOUCH_IN, pink.tapAction());
        assertEquals(Money.ofPence(305), pink.cardState().balance());
        assertEquals(station("A"), pink.cardState().journeyState().orElseThrow().origin());
        assertEquals(List.of("TRAM_TOUCH_REVERSAL", "ENTRY_CHARGE"), movementReasons(pink));
        assertEquals(OysterTapAction.PRIOR_TRAM_TAP_REVERSED, pink.reversalDetails().get(0).reversalAction());
    }

    @Test
    void linkedPinkCanReversePriorCombinedRailOutAndTramTouch() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        OysterOutcome trace = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.PINK_READER, "Q"),
                TEN_AM.plusSeconds(5 * 60),
                fareFinder(),
                settings
        ));
        OysterOutcome combined = oysterCore.process(query(
                trace.cardState(),
                tram("P"),
                TEN_AM.plusSeconds(10 * 60),
                fareFinder(),
                settings
        ));

        OysterOutcome pink = oysterCore.process(query(
                combined.cardState(),
                device(DeviceClass.PINK_READER, "A"),
                TEN_AM.plusSeconds(11 * 60),
                fareFinder(),
                settings
        ));

        assertEquals(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH, combined.tapAction());
        assertEquals(OutcomeCategory.ACCEPTED, pink.category());
        assertEquals(OysterTapAction.TOUCH_IN, pink.tapAction());
        assertEquals(Money.ofPence(105), pink.cardState().balance());
        assertEquals(List.of("TRAM_TOUCH_REVERSAL", "ENTRY_CHARGE"), movementReasons(pink));
        assertEquals(OysterTapAction.PRIOR_TRAM_TAP_REVERSED, pink.reversalDetails().get(0).reversalAction());
    }

    @Test
    void inGatelineExitAbsorptionAfterOtherTramTouchIsSingleUse() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P", Duration.ofMinutes(10));
        OysterOutcome tram = oysterCore.process(query(
                card(100),
                tram("Q"),
                TEN_AM,
                fareFinder(),
                settings
        ));

        OysterOutcome firstExit = oysterCore.process(query(
                tram.cardState(),
                device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(5 * 60),
                fareFinder(),
                settings
        ));
        OysterOutcome secondExit = oysterCore.process(query(
                firstExit.cardState(),
                device(DeviceClass.EXIT_BARRIER, "A"),
                TEN_AM.plusSeconds(6 * 60),
                fareFinder(),
                settings
        ));

        assertEquals(OysterTapAction.IN_GATELINE_EXIT_ABSORBED, firstExit.tapAction());
        assertEquals(Money.ofPence(-75), firstExit.cardState().balance());
        assertTrue(firstExit.balanceMovements().isEmpty());
        assertEquals(OysterTapAction.INCOMPLETE_EXIT_CHARGE, secondExit.tapAction());
        assertEquals(Money.ofPence(-670), secondExit.cardState().balance());
    }

    @Test
    void legacyLastSuccessfulTapDoesNotTriggerLinkedRailEntryReversal() {
        GatelineProcessingSettings settings = gatelineSettings("A", "P");
        OysterOutcome touchIn = oysterCore.process(query(
                card(1000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder(),
                settings
        ));
        OysterCardState legacyOnly = new OysterCardState(
                touchIn.cardState().cardNumber(),
                touchIn.cardState().internalId(),
                touchIn.cardState().balance(),
                touchIn.cardState().terminated(),
                touchIn.cardState().concessionEntitlement(),
                touchIn.cardState().travelcards(),
                Optional.empty(),
                touchIn.cardState().capLedgers(),
                touchIn.cardState().hopperState(),
                touchIn.cardState().appliedFulInstructionIds(),
                touchIn.cardState().lastSuccessfulTap(),
                Optional.empty()
        );

        OysterOutcome tram = oysterCore.process(query(
                legacyOnly,
                tram("P"),
                TEN_AM.plusSeconds(60),
                fareFinder(),
                settings
        ));

        assertEquals(Money.ofPence(130), tram.cardState().balance());
        assertTrue(tram.reversalDetails().isEmpty());
        assertEquals(List.of("TRAM_FARE"), movementReasons(tram));
    }

    @Test
    void railFareIsLimitedByExistingCapHeadroom() {
        OysterCardState cappedCard = card(1000, List.of(capLedger("off_peak", 500, Optional.of(new Zone(2)))));
        OysterOutcome touchIn = oysterCore.process(query(cappedCard, device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder()));
        OysterOutcome touchOut = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(20 * 60),
                fareFinder()
        ));

        assertEquals(OutcomeCategory.ACCEPTED, touchOut.category());
        assertEquals(OysterTapAction.TOUCH_OUT, touchOut.tapAction());
        assertEquals(Money.ofPence(910), touchOut.cardState().balance());
        assertEquals(Money.ofPence(605), touchOut.balanceMovements().get(0).amount());
        assertEquals(Money.ofPence(90), touchOut.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(590), ledger(touchOut.cardState(), "off_peak").spentTotal());
        assertTrue(touchIn.fareAssessments().isEmpty());
        JourneyFareAssessment assessment = touchOut.fareAssessments().get(0);
        assertTrue(assessment.capReducedCharge());
        assertEquals(Money.ofPence(220), assessment.uncappedTotalFare());
        assertEquals(Money.ofPence(90), assessment.committedFareAfter());
        assertEquals(touchIn.journeyChainId().orElseThrow(), assessment.journeyChainId());
        assertEquals(TEN_AM, assessment.journeyStartedAt());
    }

    @ParameterizedTest
    @CsvSource({
            "Morning | Rail, A, A, true",
            "First;Second, A, A, true",
            "Morning, 'A, West', 'A, West', true",
            "Morning, 'A, West', A, false",
            "Morning, 'A, West', West, false",
            "Morning, 'A|West;南', 'A|West;南', true",
            "Morning, *, A, false",
            "Morning, *, *, true",
            "Morning, 'A,B', A%2CB, false",
            "Morning, A%2CB, 'A,B', false",
            "Morning, ' A ', A, false",
            "Morning, ' A ', ' A ', true"
    })
    void capRulesMatchWholeIdentifiers(String ruleId, String restriction, String origin, boolean eligible) {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        data.remove("travelcardProducts");
        data.add("capLevels", JsonParser.parseString("""
                [{"capIdentity":"all_day","zones":[1,2],"discount":"adult","amountPence":100}]
                """));
        for (String station : List.of(restriction, origin).stream().distinct().toList()) {
            if (!station.equals("A")) {
                var row = JsonParser.parseString("{\"zones\":[2]}").getAsJsonObject();
                row.addProperty("id", station);
                row.addProperty("name", "Station " + station);
                data.getAsJsonArray("stations").add(row);
            }
        }
        for (var element : data.getAsJsonArray("capIdentities")) {
            var identity = element.getAsJsonObject();
            if (identity.get("id").getAsString().equals("all_day")) {
                var rule = identity.getAsJsonArray("applicabilityRules").get(0).getAsJsonObject();
                rule.addProperty("id", ruleId);
                var origins = new JsonArray();
                origins.add(restriction);
                rule.add("originStations", origins);
            }
        }
        var fares = fareFinder(new FareDataJsonCodec().decodeStrictAdminSubmission(data));
        var result = new OysterCapCalculator().apply(fares, card(5000), TEN_AM, DiscountEntitlement.ADULT,
                TransportMode.RAIL, PeakStatus.OFF_PEAK, Optional.of(new StationId(origin)),
                Money.ZERO, Money.ofPence(390), Optional.of(new Zone(2)));
        assertEquals(Money.ofPence(eligible ? 100 : 390), result.incrementalCharge());
        assertEquals(eligible ? 1 : 0, result.capLedgers().size());
        if (eligible) {
            assertEquals(Money.ofPence(100), result.capLedgers().get(0).spentTotal());
        }
    }

    @Test
    void offPeakFareStartingBeforeTheCapWindowDoesNotJoinItWhenClosingAfter0927() {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        data.getAsJsonArray("maximumJourneyTimeOverrides").add(JsonParser.parseString("""
                {"origin":"A","destination":"P","timeCategory":"WEEKDAY_DAYTIME",
                 "durationSeconds":14400,"reason":"TEST ONLY isolate off-peak cap start from fare peak status"}
                """));
        FareFinderCore fares = fareFinder(FareDataFixtures.snapshot(data.toString()));
        Instant earlyStart = ZonedDateTime.of(2026, 6, 17, 6, 20, 0, 0, RailwayClock.LONDON).toInstant();
        Instant end = ZonedDateTime.of(2026, 6, 17, 9, 28, 0, 0, RailwayClock.LONDON).toInstant();
        OysterCardState initial = card(2000, List.of(capLedger("off_peak", 580, Optional.of(new Zone(2)))));
        OysterOutcome entry = oysterCore.process(query(initial, device(DeviceClass.ENTRY_BARRIER, "A"), earlyStart, fares));
        OysterOutcome exit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"), end, fares));
        assertEquals(OutcomeCategory.ACCEPTED, exit.category());
        assertEquals(Money.ofPence(1780), exit.cardState().balance());
        assertEquals(Money.ofPence(220), exit.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(580), ledger(exit.cardState(), "off_peak").spentTotal());
        assertEquals(Money.ofPence(220), ledger(exit.cardState(), "all_day").spentTotal());
        OysterOutcome laterEntry = oysterCore.process(query(initial, device(DeviceClass.ENTRY_BARRIER, "A"), end, fares));
        OysterOutcome laterExit = oysterCore.process(query(laterEntry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"), end.plusSeconds(1200), fares));
        assertEquals(Money.ofPence(1990), laterExit.cardState().balance());
        assertEquals(Money.ofPence(590), ledger(laterExit.cardState(), "off_peak").spentTotal());
    }

    @Test
    void capCeilingAndCalendarComeFromOriginalRailwayDateNotTheClosingDate() {
        var nextDay = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        nextDay.addProperty("snapshotId", "TEST-ONLY-next-day-caps");
        nextDay.addProperty("validFrom", "2026-06-18");
        for (var level : nextDay.getAsJsonArray("capLevels")) {
            if (level.getAsJsonObject().get("capIdentity").getAsString().equals("off_peak")) {
                level.getAsJsonObject().addProperty("amountPence", 700);
            }
        }
        FareFinderCore fares = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(
                FareDataFixtures.snapshot(), FareDataFixtures.snapshot(nextDay.toString()))));
        Instant start = ZonedDateTime.of(2026, 6, 18, 4, 29, 50, 0, RailwayClock.LONDON).toInstant();
        OysterOutcome entry = oysterCore.process(query(card(2000, List.of(capLedger("off_peak", 580, Optional.of(new Zone(2))))),
                device(DeviceClass.ENTRY_BARRIER, "A"), start, fares));
        OysterOutcome exit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"), start.plusSeconds(20), fares));
        assertEquals(OutcomeCategory.ACCEPTED, exit.category());
        assertEquals(Money.ofPence(1990), exit.cardState().balance());
        assertEquals(Money.ofPence(590), ledger(exit.cardState(), "off_peak").spentTotal());
        assertEquals(LocalDate.of(2026, 6, 17), ledger(exit.cardState(), "off_peak").windowStart());
    }

    @Test
    void previousWeekHeadroomStillBindsWhenASundayJourneyClosesOnMonday() {
        Instant start = Instant.parse("2026-11-02T04:29:50Z");
        var weekly = new CapLedger(new CapIdentity("weekly"), LocalDate.of(2026, 10, 26), Money.ofPence(4290), Optional.of(new Zone(2)));
        FareFinderCore fares = fareFinder();
        OysterOutcome entry = oysterCore.process(query(card(2000, List.of(weekly)), device(DeviceClass.ENTRY_BARRIER, "A"), start, fares));
        OysterOutcome exit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"), start.plusSeconds(20), fares));
        assertEquals(OutcomeCategory.ACCEPTED, exit.category());
        assertEquals(Money.ofPence(1990), exit.cardState().balance());
        assertEquals(Money.ofPence(4300), ledger(exit.cardState(), "weekly").spentTotal());
        assertEquals(LocalDate.of(2026, 10, 26), ledger(exit.cardState(), "weekly").windowStart());
        assertEquals(LocalDate.of(2026, 11, 1), ledger(exit.cardState(), "all_day").windowStart());
        assertEquals(Money.ofPence(10), ledger(exit.cardState(), "all_day").spentTotal());
        OysterOutcome mondayEntry = oysterCore.process(query(exit.cardState(), device(DeviceClass.ENTRY_BARRIER, "A"), start.plusSeconds(70), fares));
        OysterOutcome mondayExit = oysterCore.process(query(mondayEntry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"), start.plusSeconds(90), fares));
        assertEquals(Money.ofPence(1770), mondayExit.cardState().balance());
        assertEquals(Money.ofPence(220), ledger(mondayExit.cardState(), "weekly").spentTotal());
        assertEquals(LocalDate.of(2026, 11, 2), ledger(mondayExit.cardState(), "weekly").windowStart());
    }

    @Test
    void osiReentryAfterMondayBoundaryKeepsOriginalSundayCapHeadroom() {
        var data = JsonParser.parseString(withQEntryCharges()).getAsJsonObject();
        for (var value : data.getAsJsonArray("capLevels").asList().stream().toList()) {
            if (value.getAsJsonObject().getAsJsonArray("zones").size() == 2) {
                var extra = value.getAsJsonObject().deepCopy();
                JsonArray zones = new JsonArray();
                for (int zone : new int[]{1, 2, 3}) {
                    zones.add(zone);
                }
                extra.add("zones", zones);
                data.getAsJsonArray("capLevels").add(extra);
            }
        }
        FareFinderCore fares = fareFinder(FareDataFixtures.snapshot(data.toString()));
        Instant start = Instant.parse("2026-11-02T04:15:00Z");
        var oldCap = new CapLedger(new CapIdentity("off_peak"), LocalDate.of(2026, 11, 1), Money.ofPence(500), Optional.of(new Zone(2)));
        OysterOutcome entry = oysterCore.process(query(card(2000, List.of(oldCap)), device(DeviceClass.ENTRY_BARRIER, "A"), start, fares));
        OysterOutcome firstExit = oysterCore.process(query(entry.cardState(), device(DeviceClass.EXIT_BARRIER, "P"), start.plusSeconds(600), fares));
        assertEquals(Money.ofPence(1910), firstExit.cardState().balance());
        OysterOutcome reentry = oysterCore.process(query(firstExit.cardState(), device(DeviceClass.ENTRY_BARRIER, "Q"), start.plusSeconds(1200), fares));
        assertEquals(OysterTapAction.OSI_REENTRY, reentry.tapAction());
        OysterOutcome exit = oysterCore.process(query(reentry.cardState(), device(DeviceClass.EXIT_BARRIER, "B"), start.plusSeconds(1800), fares));
        assertEquals(OutcomeCategory.ACCEPTED, exit.category());
        assertEquals(Money.ofPence(1910), exit.cardState().balance());
        assertEquals(start, exit.cardState().journeyState().orElseThrow().originalTouchInTime());
        assertEquals(Money.ofPence(590), ledger(exit.cardState(), "off_peak").spentTotal());
        assertEquals(LocalDate.of(2026, 11, 1), ledger(exit.cardState(), "all_day").windowStart());
        assertEquals(LocalDate.of(2026, 11, 1), ledger(exit.cardState(), "off_peak").windowStart());
        assertEquals(LocalDate.of(2026, 10, 26), ledger(exit.cardState(), "weekly").windowStart());
        assertEquals(Money.ofPence(90), exit.cardState().journeyState().orElseThrow().committedFare());
    }

    @Test
    void peakRailFareUsesAllDayCapButDoesNotContributeToOffPeakCap() {
        OysterCardState cappedCard = card(1000, List.of(
                capLedger("all_day", 800, Optional.of(new Zone(2))),
                capLedger("off_peak", 580, Optional.of(new Zone(2)))
        ));
        OysterOutcome touchIn = oysterCore.process(query(cappedCard, device(DeviceClass.ENTRY_BARRIER, "A"), EIGHT_AM, fareFinder()));
        OysterOutcome touchOut = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                EIGHT_AM.plusSeconds(20 * 60),
                fareFinder()
        ));

        assertEquals(Money.ofPence(940), touchOut.cardState().balance());
        assertEquals(Money.ofPence(60), touchOut.cardState().journeyState().orElseThrow().committedFare());
        assertEquals(Money.ofPence(860), ledger(touchOut.cardState(), "all_day").spentTotal());
        assertEquals(Money.ofPence(580), ledger(touchOut.cardState(), "off_peak").spentTotal());
    }

    @Test
    void busSpendContributesToZonalCapsOnceRailJourneyEstablishesZoneContext() {
        OysterCardState cardState = card(1000, List.of(capLedger("off_peak", 500, Optional.empty())));
        OysterOutcome bus = oysterCore.process(query(cardState, bus(), TEN_AM, fareFinder()));

        assertEquals(Money.ofPence(825), bus.cardState().balance());
        CapLedger offPeakAfterBus = ledger(bus.cardState(), "off_peak");
        assertEquals(Money.ofPence(675), offPeakAfterBus.spentTotal());
        assertTrue(offPeakAfterBus.runningMaximumZone().isEmpty());

        OysterOutcome touchIn = oysterCore.process(query(
                bus.cardState(),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM.plusSeconds(70 * 60),
                fareFinder()
        ));
        OysterOutcome touchOut = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "P"),
                TEN_AM.plusSeconds(90 * 60),
                fareFinder()
        ));

        assertEquals(Money.ofPence(825), touchOut.cardState().balance());
        assertEquals(Money.ofPence(695), touchOut.balanceMovements().get(0).amount());
        assertEquals(Money.ZERO, touchOut.cardState().journeyState().orElseThrow().committedFare());
        CapLedger offPeakAfterRail = ledger(touchOut.cardState(), "off_peak");
        assertEquals(Money.ofPence(675), offPeakAfterRail.spentTotal());
        assertEquals(Optional.of(new Zone(2)), offPeakAfterRail.runningMaximumZone());
    }

    @Test
    void maximumJourneyTimeExpiryClosesPriorJourneyAndProcessesIncompleteExit() {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withBStationCharges()));
        OysterOutcome touchIn = oysterCore.process(query(card(2000), device(DeviceClass.ENTRY_BARRIER, "A"), TEN_AM, fareFinder));
        OysterOutcome expiredExit = oysterCore.process(query(
                touchIn.cardState(),
                device(DeviceClass.EXIT_BARRIER, "B"),
                TEN_AM.plusSeconds(7000),
                fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, expiredExit.category());
        assertEquals(OysterTapAction.INCOMPLETE_EXIT_CHARGE, expiredExit.tapAction());
        assertEquals(Money.ofPence(710), expiredExit.cardState().balance());
        assertTrue(expiredExit.cardState().journeyState().isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = DeviceClass.class, names = {
            "STANDALONE_VALIDATOR",
            "PINK_READER",
            "CONTINUATION_ENTRY_BARRIER",
            "CONTINUATION_EXIT_VALIDATOR"
    })
    void maximumJourneyTimeExpiryProcessesTouchInCapableDeviceWithoutPriorJourney(DeviceClass deviceClass) {
        FareFinderCore fareFinder = fareFinder(FareDataFixtures.snapshot(withBStationCharges()));
        OysterOutcome originalTouchIn = oysterCore.process(query(
                card(2000),
                device(DeviceClass.ENTRY_BARRIER, "A"),
                TEN_AM,
                fareFinder
        ));

        OysterOutcome expiredTap = oysterCore.process(query(
                originalTouchIn.cardState(),
                device(deviceClass, "B"),
                TEN_AM.plusSeconds(7000),
                fareFinder
        ));

        assertEquals(OutcomeCategory.ACCEPTED, expiredTap.category());
        assertEquals(OysterTapAction.TOUCH_IN, expiredTap.tapAction());
        assertEquals(Money.ofPence(610), expiredTap.cardState().balance());
        assertEquals(List.of("ENTRY_CHARGE"), movementReasons(expiredTap));
        JourneyState freshJourney = expiredTap.cardState().journeyState().orElseThrow();
        assertEquals(station("B"), freshJourney.origin());
        assertEquals(TEN_AM.plusSeconds(7000), freshJourney.originalTouchInTime());
        assertTrue(freshJourney.routingTraces().isEmpty());
    }

    @Test
    void incompleteExitUsesExitThresholdRatherThanExitCharge() {
        OysterOutcome accepted = oysterCore.process(query(card(-200), device(DeviceClass.EXIT_BARRIER, "A"), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.ACCEPTED, accepted.category());
        assertEquals(OysterTapAction.INCOMPLETE_EXIT_CHARGE, accepted.tapAction());
        assertEquals(Money.ofPence(-795), accepted.cardState().balance());
        assertEquals(Money.ofPence(-595), accepted.balanceMovements().get(0).amount());

        OysterOutcome exit = oysterCore.process(query(card(-201), device(DeviceClass.EXIT_BARRIER, "A"), TEN_AM, fareFinder()));

        assertEquals(OutcomeCategory.INSUFFICIENT_BALANCE, exit.category());
        assertEquals(OysterFailureReason.INSUFFICIENT_EXIT_BALANCE, exit.failureReason());
        assertEquals(Money.ofPence(-201), exit.cardState().balance());
        assertTrue(exit.balanceMovements().isEmpty());
    }

    private static OysterInteractionQuery query(
            OysterCardState cardState,
            DeviceContext deviceContext,
            Instant tapTime,
            FareFinderCore fareFinder
    ) {
        return query(cardState, deviceContext, tapTime, List.of(), fareFinder);
    }

    private static OysterInteractionQuery query(
            OysterCardState cardState,
            DeviceContext deviceContext,
            Instant tapTime,
            FareFinderCore fareFinder,
            GatelineProcessingSettings settings
    ) {
        return query(cardState, deviceContext, tapTime, List.of(), fareFinder, settings);
    }

    private static OysterInteractionQuery query(
            OysterCardState cardState,
            DeviceContext deviceContext,
            Instant tapTime,
            List<FulInstruction> instructions,
            FareFinderCore fareFinder
    ) {
        return new OysterInteractionQuery(cardState, deviceContext, tapTime, instructions, fareFinder);
    }

    private static OysterInteractionQuery query(
            OysterCardState cardState,
            DeviceContext deviceContext,
            Instant tapTime,
            List<FulInstruction> instructions,
            FareFinderCore fareFinder,
            GatelineProcessingSettings settings
    ) {
        return new OysterInteractionQuery(cardState, deviceContext, tapTime, instructions, fareFinder, settings);
    }

    private static OysterCardState card(long balancePence) {
        return card(balancePence, List.of());
    }

    private static OysterCardState card(long balancePence, List<CapLedger> capLedgers) {
        return card(balancePence, capLedgers, List.of());
    }

    private static OysterCardState card(long balancePence, List<CapLedger> capLedgers, List<TravelcardEntitlement> travelcards) {
        return new OysterCardState(
                CARD_NUMBER,
                UUID.fromString("00000000-0000-0000-0000-000000000001"),
                Money.ofPence(balancePence),
                false,
                ConcessionEntitlement.ADULT,
                travelcards,
                Optional.empty(),
                capLedgers,
                HopperState.EMPTY,
                Set.of(),
                Optional.empty()
        );
    }

    private static OysterCardState withHopperState(OysterCardState cardState, HopperState hopperState) {
        return new OysterCardState(
                cardState.cardNumber(),
                cardState.internalId(),
                cardState.balance(),
                cardState.terminated(),
                cardState.concessionEntitlement(),
                cardState.travelcards(),
                cardState.journeyState(),
                cardState.capLedgers(),
                hopperState,
                cardState.appliedFulInstructionIds(),
                cardState.lastSuccessfulTap(),
                cardState.lastTransaction()
        );
    }

    private static CapLedger capLedger(String capIdentity, long spentPence, Optional<Zone> runningMaximumZone) {
        return new CapLedger(new CapIdentity(capIdentity), LocalDate.of(2026, 6, 17), Money.ofPence(spentPence), runningMaximumZone);
    }

    private static CapLedger ledger(OysterCardState cardState, String capIdentity) {
        CapIdentity identity = new CapIdentity(capIdentity);
        return cardState.capLedgers().stream()
                .filter(ledger -> ledger.capIdentity().equals(identity))
                .findFirst()
                .orElseThrow();
    }

    private static DeviceContext device(DeviceClass deviceClass, String station) {
        return new DeviceContext(
                new DeviceId(deviceClass.name() + "-" + station),
                deviceClass,
                Optional.of(station(station)),
                Optional.of(TransportMode.RAIL)
        );
    }

    private static DeviceContext bus() {
        return new DeviceContext(new DeviceId("bus-1"), DeviceClass.BUS_READER, Optional.empty(), Optional.of(TransportMode.BUS));
    }

    private static DeviceContext tram() {
        return new DeviceContext(new DeviceId("tram-1"), DeviceClass.TRAM_READER, Optional.empty(), Optional.of(TransportMode.TRAM));
    }

    private static DeviceContext tram(String station) {
        return new DeviceContext(
                new DeviceId("tram-" + station),
                DeviceClass.TRAM_READER,
                Optional.of(station(station)),
                Optional.of(TransportMode.TRAM)
        );
    }

    private static DeviceContext pom() {
        return new DeviceContext(new DeviceId("pom-1"), DeviceClass.POM, Optional.empty(), Optional.empty());
    }

    private static FareFinderCore fareFinder() {
        return fareFinder(FareDataFixtures.snapshot());
    }

    private static FareFinderCore fareFinder(FareDataSnapshot snapshot) {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(snapshot)));
    }

    private static StationId station(String value) {
        return new StationId(value);
    }

    private static Instant londonTime(String text) {
        return LocalDateTime.parse(text).atZone(RailwayClock.LONDON).toInstant();
    }

    private static TravelcardEntitlement oneDayTravelcard() {
        LocalDate date = LocalDate.of(2026, 6, 17);
        return new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2, 3, 4), date, date);
    }

    private static TravelcardEntitlement travelcard(int... zones) {
        return new TravelcardEntitlement(
                ZoneSet.fromNumbers(zones),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
        );
    }

    private static GatelineProcessingSettings gatelineSettings(String railStation, String tramStop) {
        return gatelineSettings(railStation, tramStop, Duration.ZERO);
    }

    private static GatelineProcessingSettings gatelineSettings(String railStation, String tramStop, Duration absorptionWindow) {
        return new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(new GatelineLinkage(
                        railStation + "-" + tramStop,
                        station(railStation),
                        station(tramStop),
                        true
                ))),
                absorptionWindow
        );
    }

    private static List<String> movementReasons(OysterOutcome outcome) {
        return outcome.balanceMovements().stream()
                .map(BalanceMovement::reason)
                .toList();
    }

    private static String withQEntryCharges() {
        return FareDataFixtures.BASE_SNAPSHOT.replace(
                "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200}",
                "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200},\n"
                        + "            {\"station\": \"Q\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"chargePence\": 1030, \"thresholdPence\": 240},\n"
                        + "            {\"station\": \"Q\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200}"
        );
    }

    private static String withZoneTwoMinimumAndPqEntryCharges() {
        return FareDataFixtures.BASE_SNAPSHOT
                .replace(
                        "{\"zones\": [1, 2], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"amountPence\": 260}",
                        "{\"zones\": [2], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"amountPence\": 240},\n"
                                + "                {\"zones\": [2], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 200},\n"
                                + "                {\"zones\": [1, 2], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"amountPence\": 260}"
                )
                .replace(
                        "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200}",
                        "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200},\n"
                                + "            {\"station\": \"P\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"chargePence\": 1030, \"thresholdPence\": 240},\n"
                                + "            {\"station\": \"P\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200},\n"
                                + "            {\"station\": \"Q\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"chargePence\": 1030, \"thresholdPence\": 240},\n"
                                + "            {\"station\": \"Q\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200}"
                );
    }

    private static String withBStationCharges() {
        return FareDataFixtures.BASE_SNAPSHOT
                .replace(
                        "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200}",
                        "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200},\n"
                                + "            {\"station\": \"B\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"chargePence\": 1030, \"thresholdPence\": 240},\n"
                                + "            {\"station\": \"B\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 695, \"thresholdPence\": 200}"
                )
                .replace(
                        "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 595, \"thresholdPence\": -200}",
                        "{\"station\": \"A\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 595, \"thresholdPence\": -200},\n"
                                + "            {\"station\": \"B\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"chargePence\": 930, \"thresholdPence\": -200},\n"
                                + "            {\"station\": \"B\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"chargePence\": 595, \"thresholdPence\": -200}"
                );
    }

    private static String withOnlyLowerAlternativeRequiringPAndQ() {
        return FareDataFixtures.withLowerAlternativeRequiringPAndQ()
                .replace(
                        "{\"id\": \"A-B-via-Q-osi\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"Q\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 330}",
                        "{\"id\": \"A-B-via-E\", \"origin\": \"A\", \"destination\": \"B\", \"requiredStations\": [\"E\"], \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 330}"
                )
                .replace(
                        "{\"zones\": [1, 2, 3], \"fareScale\": \"nr_t\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 350}",
                        "{\"zones\": [1, 2, 3], \"fareScale\": \"nr_t\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 300}"
                );
    }

    private static String withExplicitEnRouteAlternative() {
        return FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"alternativeFares\": [",
                "\"routeDescriptions\": [\n"
                        + "  {\"routeId\": \"default\", \"description\": \"Default route\", \"defaultRoute\": true},\n"
                        + "  {\"routeId\": \"via-p\", \"description\": \"Via P\", \"defaultRoute\": false}\n"
                        + "],\n"
                        + "\"fareRouteCandidates\": [\n"
                        + "  {\"id\": \"A-B-default\", \"origin\": \"A\", \"destination\": \"B\", \"routeId\": \"default\", "
                        + "\"routingType\": \"DEFAULT\", \"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\"},\n"
                        + "  {\"id\": \"A-B-via-P\", \"origin\": \"A\", \"destination\": \"B\", \"routeId\": \"via-p\", "
                        + "\"routingType\": \"ALTERNATIVE\", \"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\", "
                        + "\"enRouteStations\": [\"A\", \"P\", \"Q\", \"B\"], "
                        + "\"evidenceRequirementGroups\": [{\"id\": \"via-p\", \"requirements\": ["
                        + "{\"station\": \"P\", \"methods\": [\"PINK_READER\"], \"required\": true}]}]}\n"
                        + "],\n"
                        + "\"routePricing\": ["
                        + "{\"candidateId\": \"A-B-via-P\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", "
                        + "\"pricingType\": \"FIXED_AMOUNT_OVERRIDE\", \"amountPence\": 280}],\n"
                        + "\"alternativeFares\": ["
        );
    }

}
