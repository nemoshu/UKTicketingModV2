package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;
import static org.junit.jupiter.api.Assertions.assertEquals;

final class OysterFrontEndDisplayTest {
    private final OysterFrontEndDisplay display = new OysterFrontEndDisplay();

    @Test
    void coveredExitOmitsAmountsEvenWhenTheJourneyHasAnExtensionCharge() {
        var card = FirmwareFixtures.card(CARD_1, 780, List.of(travelcard()));
        var outcome = new OysterOutcome(OutcomeCategory.ACCEPTED, OysterFailureReason.NONE, card,
                List.of(), List.of(), OysterTapAction.TOUCH_OUT, Optional.empty(), List.of(), List.of(), false,
                List.of(JourneyFareAssessment.settled(TransportMode.RAIL, "journey", TEN_AM.minusSeconds(600),
                        TEN_AM, Money.ofPence(220), Money.ZERO, Money.ofPence(220), true)));

        assertEquals("Exit", display.accepted(
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-P", "P"), card, outcome,
                TEN_AM, FirmwareFixtures.fareFinder(), GatelineProcessingSettings.EMPTY));
    }

    @Test
    void linkedTramStopUsesRailZoneForTravelcardDisplayCoverage() {
        var card = FirmwareFixtures.card(CARD_1, 825, List.of(travelcard()));
        var outcome = new OysterOutcome(OutcomeCategory.ACCEPTED, OysterFailureReason.NONE, card,
                List.of(), List.of(), OysterTapAction.BUS_TRAM_TOUCH, Optional.empty(), List.of(), List.of(), false,
                List.of(JourneyFareAssessment.settled(TransportMode.TRAM, "journey", TEN_AM,
                        TEN_AM, Money.ofPence(175), Money.ZERO, Money.ofPence(175), false)));
        GatelineProcessingSettings settings = new GatelineProcessingSettings(new GatelineLinkageSet(List.of(
                new GatelineLinkage("link", new StationId("P"), new StationId("TRAM-P"), true))), Duration.ZERO);

        assertEquals("Board Tram", display.accepted(
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-P", "TRAM-P"), card, outcome,
                TEN_AM, FirmwareFixtures.fareFinder(), settings));
    }

    @Test
    void pinkRoutingTraceKeepsInterchangeLabelUnderTravelcardCoverage() {
        var card = FirmwareFixtures.card(CARD_1, 825, List.of(travelcard()));
        var outcome = new OysterOutcome(OutcomeCategory.ACCEPTED, OysterFailureReason.NONE, card,
                List.of(), List.of(), OysterTapAction.ROUTE_TRACE, Optional.empty(), List.of(), List.of(), false,
                List.of());

        assertEquals("Enter Interchange", display.accepted(
                FirmwareFixtures.device(DeviceClass.PINK_READER, "pink-P", "P"), card, outcome,
                TEN_AM, FirmwareFixtures.fareFinder(), GatelineProcessingSettings.EMPTY));
    }

    private static TravelcardEntitlement travelcard() {
        return new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2),
                LocalDate.parse("2026-06-17"), LocalDate.parse("2026-06-23"));
    }
}
