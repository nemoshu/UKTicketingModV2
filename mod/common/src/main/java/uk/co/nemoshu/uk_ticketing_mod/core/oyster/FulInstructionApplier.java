package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class FulInstructionApplier {
    public FulApplication apply(OysterCardState cardState, List<FulInstruction> instructions) {
        return apply(cardState, instructions, Instant.EPOCH);
    }

    public FulApplication apply(OysterCardState cardState, List<FulInstruction> instructions, Instant applicationTime) {
        List<BalanceMovement> movements = new ArrayList<>();
        List<FulInstructionFailure> failures = new ArrayList<>();
        Instant attemptedAt = applicationTime == null ? Instant.EPOCH : applicationTime;
        Money balance = cardState.balance();
        boolean terminated = cardState.terminated();
        ConcessionEntitlement concessionEntitlement = cardState.concessionEntitlement();
        List<TravelcardEntitlement> travelcards = new ArrayList<>(cardState.travelcards());
        Set<FulInstructionId> appliedInstructionIds = new LinkedHashSet<>(cardState.appliedFulInstructionIds());
        Set<FulInstructionId> handledInstructionIds = new LinkedHashSet<>(appliedInstructionIds);
        HopperState hopperState = cardState.hopperState();
        Optional<OysterTransactionTrace> lastTransaction = cardState.lastTransaction();

        for (FulInstruction instruction : instructions == null ? List.<FulInstruction>of() : instructions) {
            if (!instruction.cardNumber().equals(cardState.cardNumber())
                    || !handledInstructionIds.add(instruction.instructionId())) {
                continue;
            }
            List<BalanceMovement> instructionMovements = new ArrayList<>();
            try {
                switch (instruction.type()) {
                    case TOP_UP -> {
                        Money amount = positiveAmount(instruction);
                        balance = balance.plus(amount);
                        instructionMovements.add(new BalanceMovement(amount, "FUL_TOP_UP"));
                    }
                    case REFUND -> {
                        Money amount = positiveAmount(instruction);
                        balance = balance.plus(amount);
                        instructionMovements.add(new BalanceMovement(amount, "FUL_REFUND"));
                    }
                    case TERMINATION -> terminated = true;
                    case TRAVELCARD_LOAD -> {
                        TravelcardEntitlement travelcard = instruction.travelcard()
                                .orElseThrow(() -> new IllegalArgumentException("travelcard load instruction must carry a travelcard"));
                        List<TravelcardEntitlement> updatedTravelcards = new ArrayList<>(travelcards);
                        updatedTravelcards.add(travelcard);
                        requireContiguousTravelcards(updatedTravelcards);
                        travelcards = updatedTravelcards;
                    }
                    case CONCESSION_UPDATE -> concessionEntitlement = instruction.concession()
                            .orElseThrow(() -> new IllegalArgumentException("concession update instruction must carry a concession"));
                }
            } catch (IllegalArgumentException exception) {
                failures.add(new FulInstructionFailure(
                        instruction,
                        attemptedAt,
                        failureReason(instruction)
                ));
                continue;
            }
            movements.addAll(instructionMovements);
            appliedInstructionIds.add(instruction.instructionId());
            lastTransaction = Optional.of(OysterTransactionTrace.fulApplication(
                    instruction,
                    attemptedAt,
                    instructionMovements,
                    balance
            ));
        }

        if (!balance.isNegative() && hopperState.negativeBusTramDebt()) {
            hopperState = new HopperState(hopperState.lastChargedTapTime(), false);
        }

        return new FulApplication(new OysterCardState(
                cardState.cardNumber(),
                cardState.internalId(),
                balance,
                terminated,
                concessionEntitlement,
                travelcards,
                cardState.journeyState(),
                cardState.capLedgers(),
                hopperState,
                appliedInstructionIds,
                cardState.lastSuccessfulTap(),
                lastTransaction
        ), movements, failures);
    }

    private static Money positiveAmount(FulInstruction instruction) {
        Money amount = instruction.amount()
                .orElseThrow(() -> new IllegalArgumentException(instruction.type() + " instruction must carry an amount"));
        if (amount.compareTo(Money.ZERO) <= 0) {
            throw new IllegalArgumentException(instruction.type() + " instruction amount must be positive");
        }
        return amount;
    }

    private static void requireContiguousTravelcards(List<TravelcardEntitlement> travelcards) {
        Optional<ZoneSet> union = Optional.empty();
        for (TravelcardEntitlement travelcard : travelcards) {
            union = Optional.of(union.map(zoneSet -> zoneSet.union(travelcard.zoneCoverage()))
                    .orElse(travelcard.zoneCoverage()));
        }
        if (union.isPresent() && !union.get().isContiguous()) {
            throw new IllegalArgumentException("combined Travelcard zone coverage must be contiguous");
        }
    }

    private static FulInstructionFailureReason failureReason(FulInstruction instruction) {
        if (instruction.type() == FulInstructionType.TRAVELCARD_LOAD && instruction.travelcard().isPresent()) {
            return FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS;
        }
        return FulInstructionFailureReason.INVALID_INSTRUCTION;
    }
}

record FulApplication(
        OysterCardState cardState,
        List<BalanceMovement> balanceMovements,
        List<FulInstructionFailure> failures
) {
    FulApplication {
        balanceMovements = balanceMovements == null ? List.of() : List.copyOf(balanceMovements);
        failures = failures == null ? List.of() : List.copyOf(failures);
    }
}
