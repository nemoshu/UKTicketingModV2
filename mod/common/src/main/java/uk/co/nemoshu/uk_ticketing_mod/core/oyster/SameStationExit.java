package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Instant;

public record SameStationExit(
        StationId station,
        Instant touchInTime,
        Instant touchOutTime,
        Money retainedDeposit
) {
    public SameStationExit {
        if (station == null || touchInTime == null || touchOutTime == null || retainedDeposit == null) {
            throw new IllegalArgumentException("same-station exit fields must not be null");
        }
    }
}
