package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecordSource;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.web.display.DisplaySurface;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BackOfficeJourneyHistoryProjectorTest {
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");
    private static final Instant TEN_AM = Instant.parse("2026-06-17T09:00:00Z");

    @Test
    void framesRailJourneyAndPreservesRouteDemonstrationDetails() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(OysterTapAction.TOUCH_IN, "entry", "A", TEN_AM, Money.ofPence(-300), Money.ofPence(4700)),
                tap(OysterTapAction.ROUTE_TRACE, "pink", "P", TEN_AM.plusSeconds(120), Money.ZERO, Money.ofPence(4700)),
                tap(OysterTapAction.OSI_REENTRY, "osi", "C", TEN_AM.plusSeconds(240), Money.ZERO, Money.ofPence(4700)),
                tap(OysterTapAction.TOUCH_OUT, "exit", "B", TEN_AM.plusSeconds(600), Money.ofPence(-120), Money.ofPence(4580))
        ));

        assertEquals(1, items.size());
        BackOfficeHistoryItem frame = items.get(0);
        assertEquals("A to B", frame.action());
        assertTrue(frame.framed());
        assertEquals(4, frame.details().size());
        assertEquals(List.of("Touch out, B", "Touch in, C", "Touched pink card reader, P", "Touch in, A"),
                frame.details().stream().map(BackOfficeHistoryDetail::action).toList());
        assertTrue(frame.details().stream().anyMatch(detail -> detail.action().equals("Touch in, C")));
        assertEquals("£4.20", frame.chargeDisplay());
        assertEquals("10:00 - 10:10", frame.timeDisplay());
    }

    @Test
    void includesPomEventsAsStandaloneRows() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(
                List.of(PomHistoryEvent.topUp(CARD_NUMBER, TEN_AM, Money.ofPence(500), Optional.of(Money.ofPence(5500)), new StationId("A"))),
                List.of()
        );

        assertEquals(1, items.size());
        assertEquals("Topped up, A", items.get(0).action());
        assertEquals("+£5.00", items.get(0).chargeDisplay());
        assertEquals("£55.00", items.get(0).balanceDisplay());
    }

    @Test
    void separatesCollectedTopUpFromTheJourneyFare() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(
                        DeviceClass.ENTRY_BARRIER,
                        OysterTapAction.TOUCH_IN,
                        "entry",
                        "A",
                        TEN_AM,
                        List.of(
                                new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP"),
                                new BalanceMovement(Money.ofPence(-250), "ENTRY_CHARGE")
                        ),
                        Money.ofPence(2250)
                ),
                tap(OysterTapAction.TOUCH_OUT, "exit", "B", TEN_AM.plusSeconds(120), Money.ZERO, Money.ofPence(2250))
        ));

        assertEquals(2, items.size());
        assertEquals("A to B", items.get(0).action());
        assertEquals("£2.50", items.get(0).chargeDisplay());
        assertEquals("£22.50", items.get(0).balanceDisplay());
        assertEquals("£2.50", items.get(0).details().get(1).chargeDisplay());
        assertEquals("Topped-up on touch in, A", items.get(1).action());
        assertEquals("+£5.00", items.get(1).chargeDisplay());
        assertEquals("£25.00", items.get(1).balanceDisplay());
    }

    @Test
    void includesFulOnlyTopUpAsAHistoryEvent() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(
                        DeviceClass.STANDALONE_VALIDATOR,
                        OysterTapAction.FUL_ONLY,
                        "reader",
                        "A",
                        TEN_AM,
                        List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP")),
                        Money.ofPence(2500)
                )
        ));

        assertEquals(1, items.size());
        assertEquals("Topped-up on touch in, A", items.get(0).action());
        assertEquals("+£5.00", items.get(0).chargeDisplay());
        assertEquals("£25.00", items.get(0).balanceDisplay());
    }

    @Test
    void incompleteJourneyUsesTheOperatorWordingAndUnknownEndTime() {
        var item = new BackOfficeJourneyHistoryProjector(new RailwayClock()).project(List.of(), List.of(
                tap(OysterTapAction.TOUCH_IN, "entry", "A", TEN_AM, Money.ofPence(-695), Money.ofPence(4305)))).get(0);
        assertEquals("A to [No touch-out]", item.action());
        assertEquals("10:00 - ????", item.timeDisplay());
        assertEquals("Wednesday, 17 June 2026", item.dateLabel());
        assertEquals("£6.95", item.chargeDisplay());
    }

    @Test
    void collectedCreditsUseHelplineAndTouchInLabelsWithoutInventingAStation() {
        var projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());
        FirmwareTapRecord bus = new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("private-device-id"),
                DeviceClass.BUS_READER, TEN_AM, 0, OutcomeCategory.ACCEPTED, Optional.of(OysterTapAction.FUL_ONLY),
                Optional.empty(), Optional.empty(), List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP"),
                        new BalanceMovement(Money.ofPence(200), "FUL_REFUND")),
                Optional.of(Money.ofPence(1700)), Optional.empty(), FirmwareTapRecordSource.DELEGATED);
        List<BackOfficeHistoryItem> unknown = projector.project(List.of(), List.of(bus));
        assertEquals(List.of("Nautilus helpline refund", "Topped-up on touch in"),
                unknown.stream().map(BackOfficeHistoryItem::action).toList());
        assertEquals(List.of("£17.00", "£15.00"), unknown.stream().map(BackOfficeHistoryItem::balanceDisplay).toList());
        var known = projector.project(List.of(), List.of(tap(DeviceClass.STANDALONE_VALIDATOR,
                OysterTapAction.FUL_ONLY, "gate", "A", TEN_AM,
                List.of(new BalanceMovement(Money.ofPence(200), "FUL_REFUND")), Money.ofPence(1700)))).get(0);
        assertEquals("Nautilus helpline refund, A", known.action());
        assertEquals("+£2.00", known.chargeDisplay());
        assertTrue(known.journeyCharge().isEmpty());
    }

    @Test
    void refusedTravelKeepsCreditsLastAppliedFirstWithTheirOwnBalances() {
        var projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());
        var refused = new FirmwareTapRecord(Optional.of(CARD_NUMBER), new DeviceId("gate"),
                DeviceClass.ENTRY_BARRIER, TEN_AM, 36, OutcomeCategory.INSUFFICIENT_BALANCE,
                Optional.of(OysterTapAction.REJECTED), Optional.of(new StationId("A")), Optional.empty(),
                List.of(new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP"),
                        new BalanceMovement(Money.ofPence(250), "FUL_REFUND")),
                Optional.of(Money.ofPence(50)), Optional.empty(), FirmwareTapRecordSource.DELEGATED);

        var items = projector.project(List.of(), List.of(refused));

        assertEquals(List.of("Nautilus helpline refund, A", "Topped-up on touch in, A"),
                items.stream().map(BackOfficeHistoryItem::action).toList());
        assertEquals(List.of("+£2.50", "+£5.00"), items.stream().map(BackOfficeHistoryItem::chargeDisplay).toList());
        assertEquals(List.of("£0.50", "-£2.00"), items.stream().map(BackOfficeHistoryItem::balanceDisplay).toList());
        assertTrue(items.stream().allMatch(item -> item.occurredAt().equals(TEN_AM)
                && item.journeyCharge().isEmpty() && item.details().isEmpty()));
    }

    @Test
    void collectedRefundThenTopUpAtExitRetainTheirBalancesBeforeFareAdjustment() {
        var projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());
        var entry = tap(OysterTapAction.TOUCH_IN, "entry", "A", TEN_AM,
                Money.ofPence(-695), Money.ofPence(4305));
        var exit = tap(DeviceClass.EXIT_BARRIER, OysterTapAction.TOUCH_OUT, "exit", "P", TEN_AM.plusSeconds(1200),
                List.of(new BalanceMovement(Money.ofPence(250), "FUL_REFUND"),
                        new BalanceMovement(Money.ofPence(500), "FUL_TOP_UP"),
                        new BalanceMovement(Money.ofPence(475), "RAIL_FARE_ADJUSTMENT")), Money.ofPence(5530));

        var items = projector.project(List.of(), List.of(entry, exit));

        assertEquals(List.of("A to P", "Topped-up on touch in, P", "Nautilus helpline refund, P"),
                items.stream().map(BackOfficeHistoryItem::action).toList());
        assertEquals(List.of("£2.20", "+£5.00", "+£2.50"),
                items.stream().map(BackOfficeHistoryItem::chargeDisplay).toList());
        assertEquals(List.of("£55.30", "£50.55", "£45.55"),
                items.stream().map(BackOfficeHistoryItem::balanceDisplay).toList());
    }

    @Test
    void explicitContactCentreEventsUseHelplineWordingButAutomatedRefundStaysAutomated() {
        PomHistoryEvent base = PomHistoryEvent.refund(CARD_NUMBER, TEN_AM, Money.ofPence(200));
        PomHistoryEvent contact = new PomHistoryEvent(base.eventId(), CARD_NUMBER, TEN_AM, base.eventType(),
                base.deviceId(), Optional.of(new StationId("A")), Optional.empty(), Optional.of("Contact Centre Refund"),
                base.charge(), base.resultingBalance(), base.journeyChainId(), false, false, Optional.empty());
        var projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());
        assertEquals("Nautilus helpline refund, A", projector.project(List.of(contact), List.of()).get(0).action());
        assertEquals("Automated Refund", projector.project(List.of(base), List.of()).get(0).action());
    }

    @Test
    void rendersIncompleteExitAsStandaloneNoTouchInRow() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(OysterTapAction.INCOMPLETE_EXIT_CHARGE, "exit", "B", TEN_AM, Money.ofPence(-900), Money.ofPence(4100))
        ));

        assertEquals(1, items.size());
        assertEquals("[No Touch In] to B", items.get(0).action());
        assertTrue(items.get(0).details().isEmpty());
    }

    @Test
    void suppressesRejectedAndFulOnlyTapRecords() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(OysterTapAction.REJECTED, "entry", "A", TEN_AM, Money.ZERO, Money.ofPence(5000)),
                tap(OysterTapAction.FUL_ONLY, "entry", "A", TEN_AM.plusSeconds(1), Money.ZERO, Money.ofPence(5000))
        ));

        assertTrue(items.isEmpty());
    }

    @Test
    void rendersBusAndTramLabels() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                busTap(),
                tap(DeviceClass.TRAM_READER, OysterTapAction.BUS_TRAM_TOUCH, "tram", "Wimbledon", TEN_AM.plusSeconds(60), Money.ofPence(-175), Money.ofPence(4650))
        ));

        assertEquals("Entered Wimbledon tram stop", items.get(0).action());
        assertEquals("Bus journey, route 312", items.get(1).action());
    }

    @Test
    void rendersGatelineRailOutAndTramTouchAsTwoCustomerRows() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(OysterTapAction.TOUCH_IN, "entry", "A", TEN_AM.minusSeconds(600), Money.ofPence(-695), Money.ofPence(305)),
                tap(
                        DeviceClass.TRAM_READER,
                        OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH,
                        "tram",
                        "Wimbledon",
                        TEN_AM,
                        List.of(
                                new BalanceMovement(Money.ofPence(475), "RAIL_FARE_ADJUSTMENT"),
                                new BalanceMovement(Money.ofPence(-175), "TRAM_FARE")
                        ),
                        Money.ofPence(605)
                )
        ));

        assertEquals(2, items.size());
        BackOfficeHistoryItem rail = items.stream().filter(BackOfficeHistoryItem::framed).findFirst().orElseThrow();
        BackOfficeHistoryItem tram = items.stream().filter(item -> !item.framed()).findFirst().orElseThrow();
        assertEquals("A to Wimbledon", rail.action());
        assertEquals("£2.20", rail.chargeDisplay());
        assertEquals(Optional.of(Money.ofPence(220)), rail.journeyCharge());
        assertEquals("£7.80", rail.balanceDisplay());
        assertEquals("Entered Wimbledon tram stop", tram.action());
        assertEquals("£1.75", tram.chargeDisplay());
        assertEquals("£6.05", tram.balanceDisplay());
    }

    @Test
    void linkedTramHistoryNamesTheVirtualTramStop() {
        LocationDisplayNameResolver names = new LocationDisplayNameResolver() {
            @Override
            public String stationName(StationId id, Instant at, DisplaySurface surface) {
                return id.value().equals("TRAM-CYE") ? "Canyon East Tram Stop" : id.value();
            }

            @Override
            public String tramStopName(StationId id, Instant at, DisplaySurface surface) {
                return id.value().equals("TRAM-CYE") ? "Canyon East" : id.value();
            }
        };
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(
                new RailwayClock(), names, DisplaySurface.CUSTOMER_WEBVIEW);
        JourneyFareAssessment railAssessment = JourneyFareAssessment.settled(
                TransportMode.RAIL, "journey-1", TEN_AM.minusSeconds(600), TEN_AM,
                Money.ofPence(220), Money.ZERO, Money.ofPence(220), false,
                Optional.of(new StationId("TRAM-CYE")));
        FirmwareTapRecord combined = new FirmwareTapRecord(
                Optional.of(CARD_NUMBER), new DeviceId("tram"), DeviceClass.TRAM_READER,
                TEN_AM, 0, OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH),
                Optional.of(new StationId("TRAM-CYE")), Optional.empty(),
                List.of(new BalanceMovement(Money.ofPence(475), "RAIL_FARE_ADJUSTMENT"),
                        new BalanceMovement(Money.ofPence(-175), "TRAM_FARE")),
                Optional.of(Money.ofPence(605)), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.of("journey-1"), List.of(), Optional.empty(), List.of(railAssessment));

        FirmwareTapRecord entry = new FirmwareTapRecord(
                Optional.of(CARD_NUMBER), new DeviceId("entry"), DeviceClass.ENTRY_BARRIER,
                TEN_AM.minusSeconds(600), 0, OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.TOUCH_IN), Optional.of(new StationId("A")), Optional.empty(),
                List.of(new BalanceMovement(Money.ofPence(-695), "ENTRY_CHARGE")),
                Optional.of(Money.ofPence(305)), Optional.empty(), FirmwareTapRecordSource.DELEGATED,
                Optional.of("journey-1"), List.of(), Optional.empty(), List.of());
        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(entry, combined));

        assertEquals("A to Canyon East Tram Stop", items.stream()
                .filter(BackOfficeHistoryItem::framed).findFirst().orElseThrow().action());
        assertEquals("Entered Canyon East tram stop", items.stream()
                .filter(item -> !item.framed()).findFirst().orElseThrow().action());
    }

    @Test
    void rendersAbsorbedInGatelineExitAsZeroChargeTouchOut() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());

        List<BackOfficeHistoryItem> items = projector.project(List.of(), List.of(
                tap(DeviceClass.EXIT_BARRIER, OysterTapAction.IN_GATELINE_EXIT_ABSORBED, "exit", "Wimbledon", TEN_AM, Money.ZERO, Money.ofPence(605))
        ));

        assertEquals(1, items.size());
        assertEquals("Touch out, Wimbledon", items.get(0).action());
        assertEquals("£0.00", items.get(0).chargeDisplay());
        assertEquals("£6.05", items.get(0).balanceDisplay());
    }

    @Test
    void crossingRailwayBoundaryKeepsOriginDayAndActualInteractionDates() {
        BackOfficeJourneyHistoryProjector projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());
        Instant entry = Instant.parse("2026-06-17T03:25:00Z");
        Instant exit = Instant.parse("2026-06-17T03:40:00Z");
        BackOfficeHistoryItem item = projector.project(List.of(), List.of(
                tap(OysterTapAction.TOUCH_IN, "entry", "A", entry, Money.ofPence(-695), Money.ofPence(305)),
                tap(OysterTapAction.TOUCH_OUT, "exit", "B", exit, Money.ofPence(475), Money.ofPence(780))
        )).get(0);
        assertEquals(java.time.LocalDate.of(2026, 6, 16), item.railwayDate());
        assertEquals(Optional.of(Money.ofPence(220)), item.journeyCharge());
        assertEquals(List.of(entry, exit), item.interactionTimes());
        assertEquals("Wednesday, 17 June 2026 04:40", item.details().get(0).timeDisplay());
    }

    @Test
    void interchangeReentryReopensTheJourneyUntilTheNextExit() {
        var projector = new BackOfficeJourneyHistoryProjector(new RailwayClock());
        var entry = railTap(OysterTapAction.TOUCH_IN, "A", 0, -695, 305);
        var intermediate = railTap(OysterTapAction.TOUCH_OUT, "P", 10, 475, 780);
        var reentry = railTap(OysterTapAction.OSI_REENTRY, "Q", 20, -475, 305);
        var exit = railTap(OysterTapAction.TOUCH_OUT, "B", 30, 365, 670);

        var reopened = projector.project(List.of(), List.of(reentry, intermediate, entry));
        assertEquals(1, reopened.size());
        var journey = reopened.get(0);
        assertEquals("A to [No touch-out]", journey.action());
        assertEquals("10:00 - ????", journey.timeDisplay());
        assertEquals("£6.95", journey.chargeDisplay());
        assertEquals("£3.05", journey.balanceDisplay());
        assertEquals(List.of("Touch in, Q", "Touch out, P", "Touch in, A"),
                journey.details().stream().map(BackOfficeHistoryDetail::action).toList());

        var completed = projector.project(List.of(), List.of(exit, reentry, intermediate, entry));
        assertEquals(1, completed.size());
        assertEquals("A to B", completed.get(0).action());
        assertEquals("10:00 - 10:30", completed.get(0).timeDisplay());
        assertEquals("£3.30", completed.get(0).chargeDisplay());
        assertEquals("£6.70", completed.get(0).balanceDisplay());
        assertEquals(journey.details(), completed.get(0).details().subList(1, 4));
    }

    private static FirmwareTapRecord railTap(OysterTapAction action, String station, int minutes, int change, int balance) {
        return new FirmwareTapRecord(
                Optional.of(CARD_NUMBER), new DeviceId("reader-" + station), DeviceClass.STANDALONE_VALIDATOR,
                TEN_AM.plusSeconds(minutes * 60L), 0, OutcomeCategory.ACCEPTED, Optional.of(action),
                Optional.of(new StationId(station)), Optional.empty(),
                List.of(new BalanceMovement(Money.ofPence(change), action.name())), Optional.of(Money.ofPence(balance)),
                Optional.empty(), FirmwareTapRecordSource.DELEGATED, Optional.of("linked-journey"), List.of()
        );
    }

    private static FirmwareTapRecord tap(
            OysterTapAction action,
            String deviceId,
            String stationId,
            Instant time,
            Money movement,
            Money balance
    ) {
        return new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId(deviceId),
                DeviceClass.STANDALONE_VALIDATOR,
                time,
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(action),
                Optional.of(new StationId(stationId)),
                Optional.empty(),
                movement.equals(Money.ZERO) ? List.of() : List.of(new BalanceMovement(movement, action.name())),
                Optional.of(balance),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        );
    }

    private static FirmwareTapRecord tap(
            DeviceClass deviceClass,
            OysterTapAction action,
            String deviceId,
            String stationId,
            Instant time,
            Money movement,
            Money balance
    ) {
        return new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId(deviceId),
                deviceClass,
                time,
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(action),
                Optional.of(new StationId(stationId)),
                Optional.empty(),
                movement.equals(Money.ZERO) ? List.of() : List.of(new BalanceMovement(movement, action.name())),
                Optional.of(balance),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        );
    }

    private static FirmwareTapRecord tap(
            DeviceClass deviceClass,
            OysterTapAction action,
            String deviceId,
            String stationId,
            Instant time,
            List<BalanceMovement> movements,
            Money balance
    ) {
        return new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId(deviceId),
                deviceClass,
                time,
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(action),
                Optional.of(new StationId(stationId)),
                Optional.empty(),
                movements,
                Optional.of(balance),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        );
    }

    private static FirmwareTapRecord busTap() {
        return new FirmwareTapRecord(
                Optional.of(CARD_NUMBER),
                new DeviceId("bus-reader"),
                DeviceClass.BUS_READER,
                TEN_AM,
                0,
                OutcomeCategory.ACCEPTED,
                Optional.of(OysterTapAction.BUS_TRAM_TOUCH),
                Optional.empty(),
                Optional.of(new BusJourneyContext("bus-1", new RouteId("312"), "driver-1", "journey-1")),
                List.of(new BalanceMovement(Money.ofPence(-175), "BUS")),
                Optional.of(Money.ofPence(4825)),
                Optional.empty(),
                FirmwareTapRecordSource.DELEGATED
        );
    }
}
