package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PomZoneRangeFormatterTest {
    @Test
    void formatsContiguousTravelcardZonesForEveryPomStage() {
        var product = new TravelcardProductConfiguration("weekly-14", "Weekly Travelcard",
                ZoneSet.fromNumbers(1, 2, 3, 4), Money.ofPence(4250), 7, true);

        assertEquals("Zones 1-4", PomZoneRangeFormatter.format(product.zoneCoverage().numbers()));
        assertEquals("£42.50, Zones 1-4, 7 days",
                MinecraftPomService.travelcardProductOptions(List.of(product)).get(0).details());
        assertEquals("Zones 1-4", PomZoneRangeFormatter.format(product.entitlementStarting(
                LocalDate.of(2026, 10, 22)).zoneCoverage().numbers()));
    }

    @Test
    void rejectsNoncontiguousZonesInsteadOfDisplayingAMisleadingRange() {
        assertThrows(IllegalArgumentException.class, () -> PomZoneRangeFormatter.format(List.of(1, 3)));
    }
}
