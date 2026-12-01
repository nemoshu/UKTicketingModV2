package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminFareDiscountOptionsTest {
    @Test
    void combinesAdultConfiguredDuplicateAndDraftOnlyEntitlements() {
        DiscountEntitlement railcard = new DiscountEntitlement("railcard");
        List<AdminFareDiscountOption> options = AdminFareDiscountOptions.build(
                List.of(
                        new ConcessionClassConfiguration("z", "Second", railcard, Optional.empty(), false),
                        new ConcessionClassConfiguration("a", "First", railcard, Optional.empty(), true)
                ),
                List.of(new AdminFareDataDraftFareTableEntry(
                        "row", ZoneSet.fromNumbers(1, 2), "scale",
                        "legacy", PeakStatus.OFF_PEAK, Money.ofPence(250)
                ))
        );

        assertEquals("adult", options.get(0).value());
        assertEquals(List.of("adult", "railcard", "legacy"), options.stream()
                .map(AdminFareDiscountOption::value).toList());
        assertTrue(options.get(1).label().contains("First, Second (unavailable for issue)"));
        assertEquals("Legacy draft value (legacy)", options.get(2).label());
    }
}
