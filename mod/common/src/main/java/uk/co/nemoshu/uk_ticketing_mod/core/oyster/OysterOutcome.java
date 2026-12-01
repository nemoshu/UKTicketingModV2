package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import java.util.List;
import java.util.Optional;

public record OysterOutcome(
        OutcomeCategory category,
        OysterFailureReason failureReason,
        OysterCardState cardState,
        List<BalanceMovement> balanceMovements,
        List<TapRecord> tapRecords,
        OysterTapAction tapAction,
        Optional<String> journeyChainId,
        List<ReversalDetail> reversalDetails,
        List<FulInstructionFailure> fulInstructionFailures,
        boolean emergencyFare,
        List<JourneyFareAssessment> fareAssessments
) {
    public OysterOutcome(
            OutcomeCategory category,
            OysterFailureReason failureReason,
            OysterCardState cardState,
            List<BalanceMovement> balanceMovements,
            List<TapRecord> tapRecords,
            OysterTapAction tapAction,
            Optional<String> journeyChainId,
            List<ReversalDetail> reversalDetails,
            List<FulInstructionFailure> fulInstructionFailures,
            boolean emergencyFare
    ) {
        this(category, failureReason, cardState, balanceMovements, tapRecords, tapAction,
                journeyChainId, reversalDetails, fulInstructionFailures, emergencyFare, List.of());
    }

    public OysterOutcome withFareAssessments(List<JourneyFareAssessment> assessments) {
        return new OysterOutcome(category, failureReason, cardState, balanceMovements, tapRecords,
                tapAction, journeyChainId, reversalDetails, fulInstructionFailures, emergencyFare, assessments);
    }

    public OysterOutcome(
            OutcomeCategory category,
            OysterFailureReason failureReason,
            OysterCardState cardState,
            List<BalanceMovement> balanceMovements,
            List<TapRecord> tapRecords,
            OysterTapAction tapAction,
            Optional<String> journeyChainId,
            List<ReversalDetail> reversalDetails,
            List<FulInstructionFailure> fulInstructionFailures
    ) {
        this(
                category,
                failureReason,
                cardState,
                balanceMovements,
                tapRecords,
                tapAction,
                journeyChainId,
                reversalDetails,
                fulInstructionFailures,
                false
        );
    }

    public OysterOutcome(
            OutcomeCategory category,
            OysterFailureReason failureReason,
            OysterCardState cardState,
            List<BalanceMovement> balanceMovements,
            List<TapRecord> tapRecords,
            OysterTapAction tapAction,
            Optional<String> journeyChainId,
            List<ReversalDetail> reversalDetails
    ) {
        this(
                category,
                failureReason,
                cardState,
                balanceMovements,
                tapRecords,
                tapAction,
                journeyChainId,
                reversalDetails,
                List.of(),
                false
        );
    }

    public OysterOutcome(
            OutcomeCategory category,
            OysterFailureReason failureReason,
            OysterCardState cardState,
            List<BalanceMovement> balanceMovements,
            List<TapRecord> tapRecords,
            OysterTapAction tapAction
    ) {
        this(
                category,
                failureReason,
                cardState,
                balanceMovements,
                tapRecords,
                tapAction,
                Optional.empty(),
                List.of(),
                List.of(),
                false
        );
    }

    public OysterOutcome(
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> balanceMovements,
            List<TapRecord> tapRecords
    ) {
        this(category, OysterFailureReason.NONE, cardState, balanceMovements, tapRecords, OysterTapAction.REJECTED);
    }

    public OysterOutcome {
        if (category == null || cardState == null) {
            throw new IllegalArgumentException("Oyster outcome category and card state must not be null");
        }
        failureReason = failureReason == null ? OysterFailureReason.NONE : failureReason;
        balanceMovements = balanceMovements == null ? List.of() : List.copyOf(balanceMovements);
        tapRecords = tapRecords == null ? List.of() : List.copyOf(tapRecords);
        tapAction = tapAction == null ? OysterTapAction.REJECTED : tapAction;
        journeyChainId = journeyChainId == null ? Optional.empty() : journeyChainId;
        reversalDetails = reversalDetails == null ? List.of() : List.copyOf(reversalDetails);
        fulInstructionFailures = fulInstructionFailures == null ? List.of() : List.copyOf(fulInstructionFailures);
        fareAssessments = fareAssessments == null ? List.of() : List.copyOf(fareAssessments);
        if (emergencyFare && category != OutcomeCategory.ACCEPTED) {
            throw new IllegalArgumentException("an emergency fare must be an accepted Oyster outcome");
        }
    }
}
