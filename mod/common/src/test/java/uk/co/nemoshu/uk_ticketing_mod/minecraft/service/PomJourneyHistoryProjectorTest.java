package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecordSource;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.testing.ExampleFareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.display.DisplaySurface;
import uk.co.nemoshu.uk_ticketing_mod.web.display.FareDataLocationDisplayNameResolver;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PomJourneyHistoryProjectorTest {
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");
    private static final Instant TEN_AM = Instant.parse("2026-06-17T09:00:00Z");

    private final PomJourneyHistoryProjector projector = new PomJourneyHistoryProjector(LocationDisplayNameResolver.raw());

    @Test
    void projectsTopUpRefundBusAndHidesRouteDemonstrations() {
        List<PomHistoryRow> rows = projector.project(List.of(
                PomHistoryEvent.topUp(
                        CARD_NUMBER,
                        TEN_AM.plusSeconds(120),
                        Money.ofPence(500),
                        Optional.of(Money.ofPence(1325)), new StationId("A")
                ),
                PomHistoryEvent.refund(
                        CARD_NUMBER,
                        TEN_AM.plusSeconds(60),
                        Money.ofPence(250),
                        Optional.of(Money.ofPence(1075))
                ),
                new PomHistoryEvent(
                        UUID.randomUUID(),
                        CARD_NUMBER,
                        TEN_AM,
                        PomHistoryEventType.BUS_OR_TRAM_TOUCH,
                        Optional.of(new DeviceId("bus-reader-1")),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.of("Bus route 19"),
                        Optional.of(Money.ofPence(-175)),
                        Optional.of(Money.ofPence(825)),
                        Optional.empty(),
                        false,
                        false,
                        Optional.empty()
                ),
                new PomHistoryEvent(
                        UUID.randomUUID(),
                        CARD_NUMBER,
                        TEN_AM.plusSeconds(5),
                        PomHistoryEventType.ROUTE_DEMONSTRATION,
                        Optional.of(new DeviceId("pink-1")),
                        Optional.of(new StationId("zone-2")),
                        Optional.empty(),
                        Optional.of("Pink reader"),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty(),
                        false,
                        true,
                        Optional.of("pink")
                )
        ), List.of());

        assertEquals(3, rows.size());
        assertEquals(new PomHistoryRow("Wed 17 Jun", "10:02", "Pay As You Go", "+£5.00", "£13.25"), rows.get(0));
        assertEquals(new PomHistoryRow("Wed 17 Jun", "10:01", "Pay As You Go", "+£2.50", "£10.75"), rows.get(1));
        assertEquals(new PomHistoryRow("Wed 17 Jun", "10:00", "Bus route 19", "£1.75", "£8.25"), rows.get(2));
    }

    @Test
    void omitsDateAndTimeOnlyWhenTheRowAboveIsInTheSameMinute() {
        List<PomHistoryRow> rows = projector.project(List.of(
                PomHistoryEvent.topUp(
                        CARD_NUMBER,
                        TEN_AM.plusSeconds(40),
                        Money.ofPence(500),
                        Optional.of(Money.ofPence(1500)), new StationId("A")
                ),
                PomHistoryEvent.refund(
                        CARD_NUMBER,
                        TEN_AM.plusSeconds(20),
                        Money.ofPence(250),
                        Optional.of(Money.ofPence(1250))
                )
        ), List.of());

        assertEquals(new PomHistoryRow("Wed 17 Jun", "10:00", "Pay As You Go", "+£5.00", "£15.00"), rows.get(0));
        assertEquals(new PomHistoryRow("", "", "Pay As You Go", "+£2.50", "£12.50"), rows.get(1));
    }

    @Test
    void projectsRailTouchInAndTouchOutIntoV1JourneyRow() {
        FirmwareTapRecord touchOut = tapRecord(
                new DeviceId("out"),
                DeviceClass.EXIT_BARRIER,
                TEN_AM.plusSeconds(600),
                OysterTapAction.TOUCH_OUT,
                Optional.of(new StationId("destination")),
                List.of(new BalanceMovement(Money.ofPence(70), "ADJUST")),
                Money.ofPence(770)
        );
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("in"),
                DeviceClass.ENTRY_BARRIER,
                TEN_AM,
                OysterTapAction.TOUCH_IN,
                Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")),
                Money.ofPence(700)
        );

        List<PomHistoryRow> rows = projector.project(List.of(), List.of(touchOut, touchIn));

        assertEquals(List.of(new PomHistoryRow("Wed 17 Jun", "10:10", "origin to destination", "£2.30", "£7.70")), rows);
    }

    @Test
    void showsPublishedStationNamesForJourneyHistory() {
        var namedProjector = new PomJourneyHistoryProjector(new FareDataLocationDisplayNameResolver(
                new JsonFareDataRepository(List.of(ExampleFareDataFixtures.snapshot())), new RailwayClock()));
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("entry-gms"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("GMS")),
                List.of(new BalanceMovement(Money.ofPence(-1030), "ENTRY_CHARGE")), Money.ofPence(3970));
        FirmwareTapRecord touchOut = tapRecord(
                new DeviceId("exit-bsd"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("BSDUND")),
                List.of(new BalanceMovement(Money.ofPence(740), "RAIL_FARE_ADJUSTMENT")), Money.ofPence(4710));

        List<PomHistoryRow> rows = namedProjector.project(List.of(), List.of(touchIn, touchOut));

        assertEquals("Gravel Mine LU to Brookside LU", rows.get(0).action());
        assertEquals("£2.90", rows.get(0).chargeDisplay());
    }

    @Test
    void doesNotExposeDeviceIdsWhenAnEventHasNoLocation() {
        PomHistoryEvent event = new PomHistoryEvent(
                UUID.randomUUID(), CARD_NUMBER, TEN_AM, PomHistoryEventType.BUS_OR_TRAM_TOUCH,
                Optional.of(new DeviceId("private-reader-42")), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.of(Money.ofPence(-175)), Optional.of(Money.ofPence(825)),
                Optional.empty(), false, false, Optional.empty());

        assertEquals("Bus or tram journey", projector.project(List.of(event), List.of()).get(0).action());
    }

    @Test
    void pomJourneyCanIdentifyATramStopEndpointAlongsideAFarewiseShortName() {
        var resolver = new FareDataLocationDisplayNameResolver(
                new JsonFareDataRepository(List.of(ExampleFareDataFixtures.snapshot())), new RailwayClock(),
                id -> id.value().equals("TRAM-SYNTHETIC") ? Optional.of("Synthetic Quay Tram Stop") : Optional.empty());
        var namedProjector = new PomJourneyHistoryProjector(resolver);
        var touchIn = tapRecord(new DeviceId("synthetic-entry"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("GMS")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")), Money.ofPence(700));
        var touchOut = tapRecord(new DeviceId("synthetic-linked-exit"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("TRAM-SYNTHETIC")),
                List.of(new BalanceMovement(Money.ofPence(70), "RAIL_FARE_ADJUSTMENT")), Money.ofPence(770));

        var row = namedProjector.project(List.of(), List.of(touchIn, touchOut)).get(0);
        assertEquals("Gravel Mine LU to Synthetic Quay Tram Stop", row.action());
        assertEquals("£2.30", row.chargeDisplay());
        assertEquals("£7.70", row.balanceDisplay());
    }

    @Test
    void namesAnUnrecordedJourneyEndpoint() {
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")), Money.ofPence(700));

        assertEquals("origin to [No touch-out]", projector.project(List.of(), List.of(touchIn)).get(0).action());
    }

    @Test
    void preservesTheCompleteOriginAndDestinationForClientPresentation() {
        String origin = "oakfield-national-rail-platforms";
        String destination = "riverside-underground-interchange";
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("in"),
                DeviceClass.ENTRY_BARRIER,
                TEN_AM,
                OysterTapAction.TOUCH_IN,
                Optional.of(new StationId(origin)),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")),
                Money.ofPence(700)
        );
        FirmwareTapRecord touchOut = tapRecord(
                new DeviceId("out"),
                DeviceClass.EXIT_BARRIER,
                TEN_AM.plusSeconds(600),
                OysterTapAction.TOUCH_OUT,
                Optional.of(new StationId(destination)),
                List.of(new BalanceMovement(Money.ofPence(70), "RAIL_FARE_ADJUSTMENT")),
                Money.ofPence(770)
        );

        List<PomHistoryRow> rows = projector.project(List.of(), List.of(touchIn, touchOut));

        assertEquals(origin + " to " + destination, rows.get(0).action());
    }

    @Test
    void projectsOsiJourneyAsOriginAnchoredSegmentCloseRows() {
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("in"),
                DeviceClass.ENTRY_BARRIER,
                TEN_AM,
                OysterTapAction.TOUCH_IN,
                Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")),
                Money.ofPence(700)
        );
        FirmwareTapRecord osiClosingTouchOut = tapRecord(
                new DeviceId("interchange-exit"),
                DeviceClass.EXIT_BARRIER,
                TEN_AM.plusSeconds(600),
                OysterTapAction.TOUCH_OUT,
                Optional.of(new StationId("interchange")),
                List.of(new BalanceMovement(Money.ofPence(100), "RAIL_FARE_ADJUSTMENT")),
                Money.ofPence(800)
        );
        FirmwareTapRecord osiReentry = tapRecord(
                new DeviceId("interchange-entry"),
                DeviceClass.ENTRY_BARRIER,
                TEN_AM.plusSeconds(660),
                OysterTapAction.OSI_REENTRY,
                Optional.of(new StationId("osi-entry")),
                List.of(new BalanceMovement(Money.ofPence(-150), "OSI_REENTRY_ADJUSTMENT")),
                Money.ofPence(650)
        );
        FirmwareTapRecord finalTouchOut = tapRecord(
                new DeviceId("final-exit"),
                DeviceClass.EXIT_BARRIER,
                TEN_AM.plusSeconds(1200),
                OysterTapAction.TOUCH_OUT,
                Optional.of(new StationId("destination")),
                List.of(new BalanceMovement(Money.ofPence(50), "RAIL_FARE_ADJUSTMENT")),
                Money.ofPence(700)
        );

        List<PomHistoryRow> rows = projector.project(List.of(), List.of(finalTouchOut, osiReentry, osiClosingTouchOut, touchIn));

        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:20", "origin to destination", "£3.00", "£7.00"),
                new PomHistoryRow("", "", "origin to interchange", "£0.00", "£10.00")
        ), rows);
    }

    @Test
    void continuationExitsShowTheWholeJourneyChargeOnlyOnTheLatestRow() {
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-695), "ENTRY_CHARGE")),
                Money.ofPence(4305)
        );
        FirmwareTapRecord firstExit = tapRecord(
                new DeviceId("first-exit"), DeviceClass.STANDALONE_VALIDATOR, TEN_AM.plusSeconds(600),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("interchange")),
                List.of(new BalanceMovement(Money.ofPence(465), "RAIL_FARE_ADJUSTMENT")),
                Money.ofPence(4770)
        );
        FirmwareTapRecord secondExit = tapRecord(
                new DeviceId("second-exit"), DeviceClass.STANDALONE_VALIDATOR, TEN_AM.plusSeconds(1200),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("destination")),
                List.of(), Money.ofPence(4770)
        );
        FirmwareTapRecord nextTouchIn = tapRecord(
                new DeviceId("next-entry"), DeviceClass.STANDALONE_VALIDATOR, TEN_AM.plusSeconds(1800),
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("next-origin")),
                List.of(new BalanceMovement(Money.ofPence(-695), "ENTRY_CHARGE")),
                Money.ofPence(4075)
        );

        List<PomHistoryRow> rows = projector.project(
                List.of(), List.of(nextTouchIn, secondExit, firstExit, touchIn));

        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:30", "next-origin to [No touch-out]", "£6.95", "£40.75", false, true),
                new PomHistoryRow("Wed 17 Jun", "10:20", "origin to destination", "£2.30", "£47.70"),
                new PomHistoryRow("", "", "origin to interchange", "£0.00", "£50.00")
        ), rows);
    }

    @Test
    void showsAnOpenRowAfterOsiReentryWithNoLaterExit() {
        FirmwareTapRecord touchIn = tapRecord(
                new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")),
                Money.ofPence(700)
        );
        FirmwareTapRecord exit = tapRecord(
                new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("interchange")),
                List.of(new BalanceMovement(Money.ofPence(100), "RAIL_FARE_ADJUSTMENT")),
                Money.ofPence(800)
        );
        FirmwareTapRecord reentry = tapRecord(
                new DeviceId("osi"), DeviceClass.ENTRY_BARRIER, TEN_AM.plusSeconds(660),
                OysterTapAction.OSI_REENTRY, Optional.of(new StationId("other-side")),
                List.of(new BalanceMovement(Money.ofPence(-150), "OSI_REENTRY_ADJUSTMENT")),
                Money.ofPence(650)
        );

        List<PomHistoryRow> rows = projector.project(List.of(), List.of(touchIn, exit, reentry));

        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:11", "origin to [No touch-out]", "£3.50", "£6.50", false, true),
                new PomHistoryRow("", "", "origin to interchange", "£0.00", "£10.00")
        ), rows);
    }

    @Test
    void rendersTramRowsWithTheOperatorLabel() {
        FirmwareTapRecord tramTap = tapRecord(
                new DeviceId("tram-reader"),
                DeviceClass.TRAM_READER,
                TEN_AM,
                OysterTapAction.BUS_TRAM_TOUCH,
                Optional.of(new StationId("ignored-tram-stop")),
                List.of(new BalanceMovement(Money.ofPence(-175), "TRAM_FARE")),
                Money.ofPence(825)
        );

        List<PomHistoryRow> rows = projector.project(List.of(), List.of(tramTap));

        assertEquals(List.of(new PomHistoryRow("Wed 17 Jun", "10:00", "No. TRAM Tram", "£1.75", "£8.25")), rows);
    }

    @Test
    void limitsRowsToEightNewestVisibleRows() {
        List<PomHistoryEvent> events = IntStream.range(0, 9)
                .mapToObj(index -> PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM.plusSeconds(index), Money.ofPence(500 + index), new StationId("A")))
                .toList();

        List<PomHistoryRow> rows = projector.project(events, List.of());

        assertEquals(8, rows.size());
        assertEquals("+£5.08", rows.get(0).chargeDisplay());
        assertEquals("+£5.01", rows.get(7).chargeDisplay());
    }

    @Test
    void absorbedExitIsDistinctFromACoveredEntryAtTheSameStation() {
        var station = new StationId("A");
        var balance = Money.ofPence(4825);
        var exit = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM,
                OysterTapAction.IN_GATELINE_EXIT_ABSORBED, Optional.of(station), List.of(), balance);
        var entry = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(station), List.of(), balance);
        var active = new uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyState(station, TEN_AM,
                uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyStatus.ACTIVE, Optional.empty(), Optional.empty(),
                Money.ZERO, Money.ZERO, List.of(), List.of(), Optional.empty());
        var machine = new PomJourneyHistoryProjector((id, time, surface) ->
                surface == DisplaySurface.POM ? "Ash" : "Ash Station");

        assertEquals(List.of(new PomHistoryRow("Wed 17 Jun", "10:00", "Touch out, Ash", "£0.00", "£48.25")),
                machine.project(List.of(), List.of(exit)));
        assertEquals(List.of(new PomHistoryRow("Wed 17 Jun", "10:00", "Ash", "£0.00", "£48.25")),
                machine.project(List.of(), List.of(entry), Optional.of(active)));
    }

    @Test
    void absorbedExitKeepsItsPlaceBetweenTiedDirectCreditAndEarlierTramTouch() {
        var balance = Money.ofPence(5000);
        var tram = tapRecord(new DeviceId("tram"), DeviceClass.TRAM_READER, TEN_AM,
                OysterTapAction.BUS_TRAM_TOUCH, Optional.of(new StationId("Market")), List.of(), balance);
        var exit = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM,
                OysterTapAction.IN_GATELINE_EXIT_ABSORBED, Optional.of(new StationId("Ash")), List.of(), balance);
        var credit = PomHistoryEvent.refund(CARD_NUMBER, TEN_AM, Money.ofPence(100), Optional.of(Money.ofPence(5100)));

        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:00", "Pay As You Go", "+£1.00", "£51.00"),
                new PomHistoryRow("", "", "Touch out, Ash", "£0.00", "£50.00"),
                new PomHistoryRow("", "", "No. TRAM Tram", "£0.00", "£50.00")
        ), projector.project(List.of(credit), List.of(tram, exit)));
    }

    @Test
    void activeJourneyShowsOriginOnlyButAnOlderUnfinishedJourneyStaysIncomplete() {
        FirmwareTapRecord older = tapRecord(new DeviceId("old"), DeviceClass.ENTRY_BARRIER, TEN_AM.minusSeconds(3600),
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("older")), List.of(), Money.ofPence(1000));
        FirmwareTapRecord current = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")), List.of(), Money.ofPence(1000));
        var active = new uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyState(new StationId("origin"), TEN_AM,
                uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyStatus.ACTIVE, Optional.empty(), Optional.empty(),
                Money.ZERO, Money.ZERO, List.of(), List.of(), Optional.empty());
        List<PomHistoryRow> rows = projector.project(List.of(), List.of(older, current), Optional.of(active));
        assertEquals("origin", rows.get(0).action());
        assertEquals(false, rows.get(0).incomplete());
        assertEquals("older to [No touch-out]", rows.get(1).action());
        assertEquals(true, rows.get(1).incomplete());
        assertEquals(true, projector.project(List.of(), List.of(current)).get(0).incomplete());
        var legacy = new PomHistoryEvent(UUID.randomUUID(), CARD_NUMBER, TEN_AM, PomHistoryEventType.RAIL_TOUCH_IN,
                Optional.empty(), Optional.of(new StationId("origin")), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.of(Money.ofPence(1000)), Optional.empty(), false, false, Optional.empty());
        var activeLegacy = projector.project(List.of(legacy), List.of(), Optional.of(active)).get(0);
        assertEquals("origin", activeLegacy.action());
        assertEquals(false, activeLegacy.incomplete());
    }

    @Test
    void missingTouchInIsExplicitlyMarkedIncomplete() {
        var out = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM,
                OysterTapAction.INCOMPLETE_EXIT_CHARGE, Optional.of(new StationId("destination")),
                List.of(new BalanceMovement(Money.ofPence(-300), "INCOMPLETE")), Money.ofPence(700));
        var row = projector.project(List.of(), List.of(out)).get(0);
        assertEquals("[No touch-in] to destination", row.action());
        assertEquals(true, row.incomplete());
    }

    @Test
    void busUsesTheConfiguredRouteWithoutExposingReaderOrDriverIdentifiers() {
        var bus = new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("private-reader"), DeviceClass.BUS_READER,
                TEN_AM, 0, OutcomeCategory.ACCEPTED, Optional.of(OysterTapAction.BUS_TRAM_TOUCH), Optional.empty(),
                Optional.of(new uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext("private-bus",
                        new uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId("N19"), "private-driver", "private-session")),
                List.of(new BalanceMovement(Money.ofPence(-175), "BUS_FARE")), Optional.of(Money.ofPence(825)),
                Optional.empty(), FirmwareTapRecordSource.DELEGATED);
        assertEquals("Bus journey, route N19", projector.project(List.of(), List.of(bus)).get(0).action());
    }

    @Test
    void journeySubrowsStayTogetherEvenWhenATopUpOccurredBetweenParts() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY")), Money.ofPence(700));
        var first = tapRecord(new DeviceId("first"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("interchange")), List.of(), Money.ofPence(700));
        var last = tapRecord(new DeviceId("last"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(1200),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("destination")), List.of(), Money.ofPence(1200));
        var topUp = PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM.plusSeconds(900), Money.ofPence(500),
                Optional.of(Money.ofPence(1200)), new StationId("origin"));
        var rows = projector.project(List.of(topUp), List.of(in, first, last));
        assertEquals(List.of("origin to destination", "origin to interchange", "Pay As You Go"),
                rows.stream().map(PomHistoryRow::action).toList());
        assertEquals("", rows.get(1).date());
        assertEquals("", rows.get(1).time());
        assertEquals("£0.00", rows.get(1).chargeDisplay());
        assertEquals("£10.00", rows.get(1).balanceDisplay());
        assertEquals("10:15", rows.get(2).time());
    }

    @Test
    void separateCreditKeepsItsTimeWhenOnlyAnUndatedJourneyPartSharesItsMinute() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY")), Money.ofPence(700));
        var first = tapRecord(new DeviceId("first"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("interchange")), List.of(), Money.ofPence(700));
        var last = tapRecord(new DeviceId("last"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(1200),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("destination")), List.of(), Money.ofPence(1200));
        for (int second : List.of(0, 1, 30, 59)) {
            Instant time = TEN_AM.plusSeconds(600 + second);
            var balance = Optional.of(Money.ofPence(1200));
            var topUp = PomHistoryEvent.topUp(CARD_NUMBER, time, Money.ofPence(500), balance, new StationId("interchange"));
            var refund = PomHistoryEvent.refund(CARD_NUMBER, time, Money.ofPence(500), balance);
            for (var credit : List.of(topUp, refund)) {
                var rows = projector.project(List.of(credit), List.of(in, first, last));
                assertEquals("10:20", rows.get(0).time());
                assertEquals("", rows.get(1).date());
                assertEquals("", rows.get(1).time());
                assertEquals(new PomHistoryRow("Wed 17 Jun", "10:10", "Pay As You Go", "+£5.00", "£12.00"), rows.get(2));
            }
        }
    }

    @Test
    void creditInTheSameMinuteAsTheDatedJourneyAboveStillOmitsItsTime() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("origin")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY")), Money.ofPence(700));
        var out = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(640),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("destination")), List.of(), Money.ofPence(1200));
        var topUp = PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM.plusSeconds(620), Money.ofPence(500),
                Optional.of(Money.ofPence(1200)), new StationId("destination"));
        var rows = projector.project(List.of(topUp), List.of(in, out));
        assertEquals("10:10", rows.get(0).time());
        assertEquals(new PomHistoryRow("", "", "Pay As You Go", "+£5.00", "£12.00"), rows.get(1));
    }

    @Test
    void separatesMultipleCreditsAtEntryFromTheJourneyAndShowsSuccessiveBalances() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("A")),
                List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP"),
                        new BalanceMovement(Money.ofPence(200), "FUL_REFUND"),
                        new BalanceMovement(Money.ofPence(-695), "ENTRY_CHARGE")), Money.ofPence(5005));
        var out = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(1200),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("P")),
                List.of(new BalanceMovement(Money.ofPence(475), "RAIL_FARE_ADJUSTMENT")), Money.ofPence(5480));
        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:20", "A to P", "£2.20", "£54.80"),
                new PomHistoryRow("Wed 17 Jun", "10:00", "Pay As You Go, A", "+£2.00", "£57.00"),
                new PomHistoryRow("", "", "Pay As You Go, A", "+£5.00", "£55.00")
        ), projector.project(List.of(), List.of(out, in)));
    }

    @Test
    void creditAtFinalExitDoesNotBreakTheJourneyGroupOrTurnFreeTravelIntoACredit() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("A")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")), Money.ofPence(700));
        var via = tapRecord(new DeviceId("via"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("B")), List.of(), Money.ofPence(700));
        var out = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(1200),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("P")),
                List.of(new BalanceMovement(Money.ofPence(500), "FUL_REFUND"),
                        new BalanceMovement(Money.ofPence(300), "RAIL_FARE_ADJUSTMENT")), Money.ofPence(1500));
        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:20", "A to P", "£0.00", "£15.00"),
                new PomHistoryRow("", "", "A to B", "£0.00", "£10.00"),
                new PomHistoryRow("", "", "Pay As You Go, P", "+£5.00", "£12.00")
        ), projector.project(List.of(), List.of(in, via, out)));
    }

    @Test
    void creditAtInterchangeUsesItsOwnMinuteAndLeavesTheFareOnTheLastPart() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("A")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")), Money.ofPence(700));
        var via = tapRecord(new DeviceId("via"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(600),
                OysterTapAction.CONTINUATION_EXIT, Optional.of(new StationId("B")),
                List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP")), Money.ofPence(1200));
        var out = tapRecord(new DeviceId("out"), DeviceClass.EXIT_BARRIER, TEN_AM.plusSeconds(1200),
                OysterTapAction.TOUCH_OUT, Optional.of(new StationId("P")), List.of(), Money.ofPence(1200));
        assertEquals(List.of(
                new PomHistoryRow("Wed 17 Jun", "10:20", "A to P", "£3.00", "£12.00"),
                new PomHistoryRow("", "", "A to B", "£0.00", "£10.00"),
                new PomHistoryRow("Wed 17 Jun", "10:10", "Pay As You Go, B", "+£5.00", "£12.00")
        ), projector.project(List.of(), List.of(in, via, out)));
    }

    @Test
    void creditSurvivesRefusedTravelAndTheRefusalHasNoFare() {
        var refused = new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("in"), DeviceClass.ENTRY_BARRIER,
                TEN_AM, 11, OutcomeCategory.INSUFFICIENT_BALANCE, Optional.of(OysterTapAction.REJECTED),
                Optional.of(new StationId("A")), Optional.empty(),
                List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP")),
                Optional.of(Money.ofPence(50)), Optional.empty(), FirmwareTapRecordSource.DELEGATED);
        var rows = projector.project(List.of(), List.of(refused));
        assertEquals(List.of(new PomHistoryRow("Wed 17 Jun", "10:00", "Pay As You Go, A", "+£5.00", "£0.50")), rows);
    }

    @Test
    void combinedRailAndTramPresentationShowsOneCreditAtItsOriginalBalance() {
        var in = tapRecord(new DeviceId("in"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.TOUCH_IN, Optional.of(new StationId("A")),
                List.of(new BalanceMovement(Money.ofPence(-300), "ENTRY_CHARGE")), Money.ofPence(700));
        var combined = tapRecord(new DeviceId("reader"), DeviceClass.TRAM_READER, TEN_AM.plusSeconds(600),
                OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH, Optional.of(new StationId("P")),
                List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP"),
                        new BalanceMovement(Money.ofPence(80), "RAIL_FARE_ADJUSTMENT"),
                        new BalanceMovement(Money.ofPence(-175), "TRAM_FARE")), Money.ofPence(1105));
        var rows = projector.project(List.of(), List.of(in, combined));
        assertEquals(3, rows.size());
        assertEquals(List.of("A to P", "No. TRAM Tram", "Pay As You Go, P"),
                rows.stream().map(PomHistoryRow::action).sorted().toList());
        assertEquals(List.of("£2.20"), rows.stream().filter(row -> row.action().equals("A to P"))
                .map(PomHistoryRow::chargeDisplay).toList());
        assertEquals(new PomHistoryRow("", "", "Pay As You Go, P", "+£5.00", "£12.00"), rows.get(2));
    }

    @Test
    void keepsOnlyEightNewestCreditsAndDoesNotInventAnExtraInteractionForLoadOnly() {
        var movements = IntStream.range(0, 9)
                .mapToObj(i -> new BalanceMovement(Money.ofPence(100), "FUL_TOP_UP")).toList();
        var load = tapRecord(new DeviceId("reader"), DeviceClass.ENTRY_BARRIER, TEN_AM,
                OysterTapAction.FUL_ONLY, Optional.of(new StationId("A")), movements, Money.ofPence(900));
        var rows = projector.project(List.of(), List.of(load));
        assertEquals(8, rows.size());
        assertEquals(new PomHistoryRow("Wed 17 Jun", "10:00", "Pay As You Go, A", "+£1.00", "£9.00"), rows.get(0));
        assertEquals(new PomHistoryRow("", "", "Pay As You Go, A", "+£1.00", "£2.00"), rows.get(7));
    }

    @Test
    void aPinkReaderCreditIsVisibleEvenThoughTheRouteTraceIsHidden() {
        var trace = tapRecord(new DeviceId("reader"), DeviceClass.PINK_READER, TEN_AM,
                OysterTapAction.ROUTE_TRACE, Optional.of(new StationId("P")),
                List.of(new BalanceMovement(Money.ofPence(700), "FUL_REFUND")), Money.ofPence(800));
        assertEquals(List.of(new PomHistoryRow("Wed 17 Jun", "10:00", "Pay As You Go, P", "+£7.00", "£8.00")),
                projector.project(List.of(), List.of(trace)));
    }

    @Test
    void omitsRefusedRepeatEvenWithoutATapAction() {
        var repeat = new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("internal"),
                DeviceClass.ENTRY_BARRIER, TEN_AM, 21, OutcomeCategory.REPEATED_PRESENTATION, Optional.empty(),
                Optional.of(new StationId("A")), Optional.empty(), List.of(), Optional.of(Money.ofPence(4305)),
                Optional.empty(), FirmwareTapRecordSource.FIRMWARE_REPEAT_RULE);

        assertEquals(List.of(), projector.project(List.of(), List.of(repeat)));
    }

    @Test
    void refusedPresentationsDoNotDisplaceAnyOfTheEightLatestEntries() {
        var additions = IntStream.range(0, 9)
                .mapToObj(i -> PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM.plusSeconds(i * 60L),
                        Money.ofPence(500 + i), new StationId("A")))
                .toList();
        var refusals = IntStream.range(0, 10)
                .mapToObj(i -> new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("in"),
                        DeviceClass.ENTRY_BARRIER, TEN_AM.plusSeconds(600 + i), 36,
                        OutcomeCategory.INSUFFICIENT_BALANCE, Optional.of(OysterTapAction.REJECTED),
                        Optional.of(new StationId("A")), Optional.empty(), List.of(), Optional.of(Money.ZERO),
                        Optional.empty(), FirmwareTapRecordSource.DELEGATED))
                .toList();

        var rows = projector.project(additions, refusals);
        assertEquals(8, rows.size());
        assertEquals(projector.project(additions, List.of()), rows);
    }

    @Test
    void missingTapActionAloneDoesNotIdentifyARefusal() {
        var accepted = new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("internal"),
                DeviceClass.ENTRY_BARRIER, TEN_AM, 0, OutcomeCategory.ACCEPTED, Optional.empty(),
                Optional.of(new StationId("A")), Optional.empty(), List.of(), Optional.of(Money.ofPence(4305)),
                Optional.empty(), FirmwareTapRecordSource.DELEGATED);

        assertEquals("A", projector.project(List.of(), List.of(accepted)).get(0).action());
    }

    private static FirmwareTapRecord tapRecord(
            DeviceId deviceId,
            DeviceClass deviceClass,
            Instant time,
            OysterTapAction action,
            Optional<StationId> stationId,
            List<BalanceMovement> movements,
            Money resultingBalance
    ) {
        return new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                deviceId,
                deviceClass,
                time,
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(action),
                stationId,
                Optional.empty(),
                movements,
                Optional.of(resultingBalance),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        );
    }
}
