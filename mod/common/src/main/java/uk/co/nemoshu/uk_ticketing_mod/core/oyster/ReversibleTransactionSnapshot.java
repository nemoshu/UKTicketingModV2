package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;

import java.util.List;
import java.util.Optional;

public record ReversibleTransactionSnapshot(
        ReversibleTransactionType reversibleType,
        Optional<JourneyState> preTransactionJourneyState,
        Optional<JourneyState> postTransactionJourneyState,
        List<CapLedger> preTransactionCapLedgers,
        List<CapLedger> postTransactionCapLedgers,
        HopperState preTransactionHopperState,
        HopperState postTransactionHopperState,
        Money fareDebited,
        boolean flatFareCharged
) {
    public ReversibleTransactionSnapshot {
        if (reversibleType == null || preTransactionHopperState == null || postTransactionHopperState == null || fareDebited == null) {
            throw new IllegalArgumentException("reversible transaction snapshot required fields must not be null");
        }
        preTransactionJourneyState = preTransactionJourneyState == null ? Optional.empty() : preTransactionJourneyState;
        postTransactionJourneyState = postTransactionJourneyState == null ? Optional.empty() : postTransactionJourneyState;
        preTransactionCapLedgers = preTransactionCapLedgers == null ? List.of() : List.copyOf(preTransactionCapLedgers);
        postTransactionCapLedgers = postTransactionCapLedgers == null ? List.of() : List.copyOf(postTransactionCapLedgers);
    }
}
