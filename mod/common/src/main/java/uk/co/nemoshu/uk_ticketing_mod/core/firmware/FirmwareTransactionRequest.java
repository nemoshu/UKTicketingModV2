package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;

import java.util.List;
import java.util.Optional;
import java.util.Set;

public record FirmwareTransactionRequest(
        Optional<CardNumber> cardNumber,
        Optional<OysterCardState> cardState,
        Set<FulInstructionId> newlyAppliedFulInstructionIds,
        Optional<FirmwarePresentationRecord> lastSuccessfulPresentation,
        Optional<FirmwareTapRecord> tapRecord,
        List<FulInstructionFailure> newlyFailedFulInstructions
) {
    public FirmwareTransactionRequest(
            Optional<CardNumber> cardNumber,
            Optional<OysterCardState> cardState,
            Set<FulInstructionId> newlyAppliedFulInstructionIds,
            Optional<FirmwarePresentationRecord> lastSuccessfulPresentation,
            Optional<FirmwareTapRecord> tapRecord
    ) {
        this(
                cardNumber,
                cardState,
                newlyAppliedFulInstructionIds,
                lastSuccessfulPresentation,
                tapRecord,
                List.of()
        );
    }

    public FirmwareTransactionRequest {
        cardNumber = cardNumber == null ? Optional.empty() : cardNumber;
        cardState = cardState == null ? Optional.empty() : cardState;
        newlyAppliedFulInstructionIds = newlyAppliedFulInstructionIds == null ? Set.of() : Set.copyOf(newlyAppliedFulInstructionIds);
        lastSuccessfulPresentation = lastSuccessfulPresentation == null ? Optional.empty() : lastSuccessfulPresentation;
        tapRecord = tapRecord == null ? Optional.empty() : tapRecord;
        newlyFailedFulInstructions = newlyFailedFulInstructions == null ? List.of() : List.copyOf(newlyFailedFulInstructions);
        if ((!newlyAppliedFulInstructionIds.isEmpty() || !newlyFailedFulInstructions.isEmpty()) && cardNumber.isEmpty()) {
            throw new IllegalArgumentException("FUL lifecycle writes require a card number");
        }
    }

    public boolean empty() {
        return cardState.isEmpty()
                && newlyAppliedFulInstructionIds.isEmpty()
                && newlyFailedFulInstructions.isEmpty()
                && lastSuccessfulPresentation.isEmpty()
                && tapRecord.isEmpty();
    }
}
