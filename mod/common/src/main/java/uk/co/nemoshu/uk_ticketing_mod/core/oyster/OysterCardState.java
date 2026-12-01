package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public record OysterCardState(
        CardNumber cardNumber,
        UUID internalId,
        Money balance,
        boolean terminated,
        ConcessionEntitlement concessionEntitlement,
        List<TravelcardEntitlement> travelcards,
        Optional<JourneyState> journeyState,
        List<CapLedger> capLedgers,
        HopperState hopperState,
        Set<FulInstructionId> appliedFulInstructionIds,
        Optional<TapRecord> lastSuccessfulTap,
        Optional<OysterTransactionTrace> lastTransaction
) {
    public OysterCardState(
            CardNumber cardNumber,
            UUID internalId,
            Money balance,
            boolean terminated,
            ConcessionEntitlement concessionEntitlement,
            List<TravelcardEntitlement> travelcards,
            Optional<JourneyState> journeyState,
            List<CapLedger> capLedgers,
            HopperState hopperState,
            Set<FulInstructionId> appliedFulInstructionIds,
            Optional<TapRecord> lastSuccessfulTap
    ) {
        this(
                cardNumber,
                internalId,
                balance,
                terminated,
                concessionEntitlement,
                travelcards,
                journeyState,
                capLedgers,
                hopperState,
                appliedFulInstructionIds,
                lastSuccessfulTap,
                Optional.empty()
        );
    }

    public OysterCardState {
        if (cardNumber == null || internalId == null || balance == null || concessionEntitlement == null) {
            throw new IllegalArgumentException("Oyster card state required fields must not be null");
        }
        travelcards = travelcards == null ? List.of() : List.copyOf(travelcards);
        journeyState = journeyState == null ? Optional.empty() : journeyState;
        capLedgers = capLedgers == null ? List.of() : List.copyOf(capLedgers);
        hopperState = hopperState == null ? HopperState.EMPTY : hopperState;
        if (appliedFulInstructionIds == null || appliedFulInstructionIds.isEmpty()) {
            appliedFulInstructionIds = Set.of();
        } else {
            // Persist a stable order without changing the set's membership semantics.
            var sortedIds = new TreeSet<FulInstructionId>(Comparator.comparing(FulInstructionId::value));
            sortedIds.addAll(appliedFulInstructionIds);
            appliedFulInstructionIds = Collections.unmodifiableSet(sortedIds);
        }
        lastSuccessfulTap = lastSuccessfulTap == null ? Optional.empty() : lastSuccessfulTap;
        lastTransaction = lastTransaction == null ? Optional.empty() : lastTransaction;
    }
}
