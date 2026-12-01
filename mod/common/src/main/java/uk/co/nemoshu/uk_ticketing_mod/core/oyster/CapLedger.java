package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;

import java.time.LocalDate;
import java.util.Optional;

public record CapLedger(
        CapIdentity capIdentity,
        LocalDate windowStart,
        Money spentTotal,
        Optional<Zone> runningMaximumZone
) {
    public CapLedger {
        if (capIdentity == null || windowStart == null || spentTotal == null) {
            throw new IllegalArgumentException("cap ledger required fields must not be null");
        }
        runningMaximumZone = runningMaximumZone == null ? Optional.empty() : runningMaximumZone;
    }
}
