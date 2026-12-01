package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;

import java.util.List;

public record CustomerCardSummary(
        OysterCardState cardState,
        List<FulInstruction> pendingFulInstructions,
        List<FulInstructionFailure> failedFulInstructions
) {
    public CustomerCardSummary {
        if (cardState == null) {
            throw new IllegalArgumentException("card state must not be null");
        }
        pendingFulInstructions = pendingFulInstructions == null ? List.of() : List.copyOf(pendingFulInstructions);
        failedFulInstructions = failedFulInstructions == null ? List.of() : List.copyOf(failedFulInstructions);
    }

    public CardNumber cardNumber() {
        return cardState.cardNumber();
    }
}
