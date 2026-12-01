package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PomTravelcardBalanceTest {
    @Test
    void showsAllTravelcardsWhoseValidityHasNotEnded() {
        LocalDate today = LocalDate.of(2026, 10, 18);
        var expired = new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2), today.minusDays(7), today.minusDays(1));
        var endingToday = new TravelcardEntitlement(ZoneSet.fromNumbers(2, 3), today.minusDays(6), today);
        var future = new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2, 3), today.plusDays(1), today.plusDays(7));

        assertEquals(List.of("Zones 2-3 until 18/10/2026", "Zones 1-3 until 25/10/2026"),
                MinecraftPomService.currentTravelcardLabels(List.of(expired, endingToday, future), today));
    }

    @Test
    void refundBalanceMessageIncludesCurrentTravelcardButNotExpiredOne() {
        LocalDate today = LocalDate.of(2026, 10, 18);
        var expired = new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2), today.minusDays(7), today.minusDays(1));
        var current = new TravelcardEntitlement(ZoneSet.fromNumbers(2, 3), today.minusDays(1), today.plusDays(7));

        assertEquals("Refunded £2.50. Balance £47.50. Zones 2-3 until 25/10/2026.",
                MinecraftPomService.appendCurrentTravelcards(
                        "Refunded £2.50. Balance £47.50.", List.of(expired, current), today));
    }
}
