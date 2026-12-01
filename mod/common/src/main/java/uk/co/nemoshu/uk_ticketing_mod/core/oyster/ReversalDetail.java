package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.util.Optional;
import java.util.UUID;

public record ReversalDetail(
        OysterTapAction reversalAction,
        Optional<UUID> reversedTransactionId,
        Optional<StationId> displayStation
) {
    public ReversalDetail {
        if (reversalAction == null) {
            throw new IllegalArgumentException("reversal action must not be null");
        }
        reversedTransactionId = reversedTransactionId == null ? Optional.empty() : reversedTransactionId;
        displayStation = displayStation == null ? Optional.empty() : displayStation;
    }
}
