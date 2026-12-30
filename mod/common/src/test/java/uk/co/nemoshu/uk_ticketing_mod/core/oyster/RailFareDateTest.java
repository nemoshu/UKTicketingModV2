package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import com.google.gson.JsonParser;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RailFareDateTest {
    private static final LocalDate MONDAY = LocalDate.of(2026, 6, 22);
    private static final Instant CHANGE = MONDAY.atTime(4, 30).atZone(RailwayClock.LONDON).toInstant();

    @ParameterizedTest
    @CsvSource({
            // Destination, concession through Sunday, entry seconds from 04:30, exit seconds, fare in pence
            "B, false, -600,   0, 300",
            "A, false, -600,   0, 200",
            "B, true,  -600,   0, 250",
            "A, true,  -600,   0, 150",
            "B, true,     0, 600, 370",
            "A, true,     0, 600, 240"
    })
    void singleAndMinimumUseOriginalRailwayDateForTariffAndConcession(
            String destination, boolean concession, int start, int end, int expectedPence
    ) {
        var entitlement = concession
                ? new ConcessionEntitlement(new DiscountEntitlement("trial"), Optional.of(MONDAY.minusDays(1)))
                : ConcessionEntitlement.ADULT;
        var card = new OysterCardState(new CardNumber("card-1"), new UUID(0, 1), Money.ofPence(5000), false,
                entitlement, List.of(), Optional.empty(), List.of(), HopperState.EMPTY, Set.of(), Optional.empty());
        var fares = new DefaultFareFinderCore(new JsonFareDataRepository(List.of(tariff(false), tariff(true))));
        var core = new DefaultOysterCore();
        var entry = core.process(new OysterInteractionQuery(card, device(DeviceClass.ENTRY_BARRIER, "A"),
                CHANGE.plusSeconds(start), List.of(), fares));
        assertEquals(OysterTapAction.TOUCH_IN, entry.tapAction());
        var exit = core.process(new OysterInteractionQuery(entry.cardState(), device(DeviceClass.EXIT_BARRIER, destination),
                CHANGE.plusSeconds(end), List.of(), fares));

        assertEquals(destination.equals("A") ? OysterTapAction.SAME_STATION_EXIT : OysterTapAction.TOUCH_OUT,
                exit.tapAction());
        assertEquals(Money.ofPence(expectedPence), exit.fareAssessments().get(0).uncappedTotalFare());
        assertEquals(Money.ofPence(5000 - expectedPence), exit.cardState().balance());
    }

    private static DeviceContext device(DeviceClass type, String station) {
        return new DeviceContext(new DeviceId(type.name()), type, Optional.of(new StationId(station)),
                Optional.of(TransportMode.RAIL));
    }

    private static FareDataSnapshot tariff(boolean monday) {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        if (monday) {
            data.addProperty("snapshotId", "monday");
            data.addProperty("validFrom", MONDAY.toString());
        }
        for (String key : List.of("entryCharges", "fareTable")) {
            var rows = data.getAsJsonArray(key);
            for (var element : rows.deepCopy()) {
                var row = element.getAsJsonObject();
                row.addProperty("discount", "trial");
                if (key.equals("fareTable")) {
                    row.addProperty("amountPence", row.get("amountPence").getAsInt() - 50);
                }
                rows.add(row);
            }
        }
        if (monday) {
            for (var element : data.getAsJsonArray("fareTable")) {
                var row = element.getAsJsonObject();
                int increase = row.getAsJsonArray("zones").size() == 1 ? 40 : 70;
                row.addProperty("amountPence", row.get("amountPence").getAsInt() + increase);
            }
        }
        return FareDataFixtures.snapshot(data.toString());
    }
}
