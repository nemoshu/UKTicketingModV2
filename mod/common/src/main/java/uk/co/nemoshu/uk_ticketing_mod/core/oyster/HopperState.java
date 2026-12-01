package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import java.time.Instant;
import java.util.Optional;

public record HopperState(
        Optional<Instant> lastChargedTapTime,
        boolean negativeBusTramDebt
) {
    public static final HopperState EMPTY = new HopperState(Optional.empty(), false);

    public HopperState {
        lastChargedTapTime = lastChargedTapTime == null ? Optional.empty() : lastChargedTapTime;
    }
}
