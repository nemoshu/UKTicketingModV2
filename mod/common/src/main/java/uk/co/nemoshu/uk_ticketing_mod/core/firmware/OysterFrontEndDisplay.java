package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.BusTramFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TravelcardContext;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

final class OysterFrontEndDisplay {
    private final RailwayClock clock = new RailwayClock();

    static boolean applies(DeviceConfiguration device) {
        return device.deviceClass() != DeviceClass.BUS_READER && device.deviceClass() != DeviceClass.POM;
    }

    String rejected(DeviceConfiguration device, int resultCode, boolean insufficientBalance) {
        String heading = "Seek assistance " + resultCode;
        if (insufficientBalance) {
            return heading + "\nPlease Top Up";
        }
        if (resultCode == OysterResultCodeMapper.DOUBLE_EXIT
                || resultCode == OysterResultCodeMapper.DOUBLE_ENTRY) {
            return heading + "\nCard Already Used";
        }
        return heading;
    }

    String fastPath(
            DeviceConfiguration device,
            OysterCardState card,
            Instant at,
            FareFinderCore fareFinder,
            GatelineProcessingSettings settings
    ) {
        Instant journeyStart = card.journeyState().filter(JourneyState::active)
                .map(JourneyState::originalTouchInTime).orElse(at);
        if (covered(device, card, at, journeyStart, fareFinder, settings) || device.deviceClass() == DeviceClass.PINK_READER) {
            return "Enter";
        }
        return "Enter " + pounds(card.balance());
    }

    String accepted(
            DeviceConfiguration device,
            OysterCardState before,
            OysterOutcome outcome,
            Instant at,
            FareFinderCore fareFinder,
            GatelineProcessingSettings settings
    ) {
        OysterTapAction action = outcome.tapAction();
        Instant journeyStart = switch (action) {
            case TOUCH_IN, OSI_REENTRY, ROUTE_TRACE, TOUCH_OUT, CONTINUATION_EXIT, SAME_STATION_EXIT ->
                    outcome.cardState().journeyState().map(JourneyState::originalTouchInTime).orElse(at);
            default -> at;
        };
        boolean covered = covered(device, outcome.cardState(), at, journeyStart, fareFinder, settings);
        if (device.deviceClass() == DeviceClass.TRAM_READER) {
            return covered ? "Board Tram" : "Board Tram " + pounds(outcome.cardState().balance())
                    + " (" + pounds(journeyCharge(before, outcome, TransportMode.TRAM)) + ")";
        }
        if (action == OysterTapAction.ROUTE_TRACE && device.deviceClass() == DeviceClass.PINK_READER) {
            return "Enter Interchange";
        }
        if (action == OysterTapAction.TOUCH_IN || action == OysterTapAction.OSI_REENTRY
                || action == OysterTapAction.ROUTE_TRACE) {
            if (covered) {
                return "Enter";
            }
            Money fulAdjustment = outcome.balanceMovements().stream()
                    .filter(movement -> movement.reason().startsWith("FUL_"))
                    .map(BalanceMovement::amount)
                    .reduce(Money.ZERO, Money::plus);
            return "Enter " + pounds(before.balance().plus(fulAdjustment));
        }
        if (covered) {
            return "Exit";
        }
        return "Exit " + pounds(outcome.cardState().balance())
                + " (" + pounds(journeyCharge(before, outcome, TransportMode.RAIL)) + ")";
    }

    private Money journeyCharge(OysterCardState before, OysterOutcome outcome, TransportMode mode) {
        Optional<JourneyFareAssessment> assessment = outcome.fareAssessments().stream()
                .filter(value -> value.component() == mode)
                .reduce((first, last) -> last);
        if (assessment.isPresent()) {
            return assessment.get().committedFareAfter();
        }
        if (outcome.tapAction() == OysterTapAction.INCOMPLETE_EXIT_CHARGE) {
            return outcome.balanceMovements().stream()
                    .filter(movement -> movement.reason().equals("NO_ENTRY_EXIT_CHARGE"))
                    .map(movement -> Money.ZERO.minus(movement.amount()))
                    .findFirst().orElse(Money.ZERO);
        }
        if (outcome.tapAction() == OysterTapAction.IN_GATELINE_EXIT_ABSORBED) {
            return before.lastTransaction()
                    .flatMap(transaction -> transaction.reversibleSnapshot())
                    .map(snapshot -> snapshot.fareDebited())
                    .orElse(Money.ZERO);
        }
        return Money.ZERO;
    }

    private boolean covered(
            DeviceConfiguration device,
            OysterCardState card,
            Instant at,
            Instant journeyStart,
            FareFinderCore fareFinder,
            GatelineProcessingSettings settings
    ) {
        LocalDate date = clock.railwayDate(at);
        TravelcardContext travelcards = new TravelcardContext(card.travelcards(), Optional.of(journeyStart));
        List<TravelcardEntitlement> active = travelcards.activeOn(date);
        if (active.isEmpty()) {
            return false;
        }
        Optional<StationId> station = device.stationId().map(id -> device.deviceClass() == DeviceClass.TRAM_READER
                ? settings.linkages().linkedRailStation(id).orElse(id) : id);
        if (station.isPresent()) {
            var zones = fareFinder.stationZones(station.get(), date);
            if (zones.isPresent()) {
                return active.stream().anyMatch(travelcard -> travelcard.zoneCoverage().intersects(zones.get()));
            }
        }
        if (device.deviceClass() != DeviceClass.TRAM_READER) {
            return false;
        }
        return fareFinder.queryBusTramFlatFare(new BusTramFareQuery(date, DiscountEntitlement.ADULT,
                TransportMode.TRAM, travelcards)).candidates().stream()
                .anyMatch(candidate -> candidate.value().travelcardCovered());
    }

    private static String pounds(Money amount) {
        BigDecimal pounds = BigDecimal.valueOf(amount.pence(), 2);
        return (pounds.signum() < 0 ? "-£" : "£") + pounds.abs().toPlainString();
    }
}
