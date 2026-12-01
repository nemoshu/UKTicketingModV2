package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;

import java.time.Instant;
import java.util.Optional;

public record FulInstruction(
        FulInstructionId instructionId,
        CardNumber cardNumber,
        FulInstructionType type,
        Optional<Money> amount,
        Optional<TravelcardEntitlement> travelcard,
        Optional<ConcessionEntitlement> concession,
        Instant issuedAt
) {
    public FulInstruction(
            FulInstructionId instructionId,
            CardNumber cardNumber,
            FulInstructionType type,
            Optional<Money> amount,
            Optional<TravelcardEntitlement> travelcard,
            Instant issuedAt
    ) {
        this(instructionId, cardNumber, type, amount, travelcard, Optional.empty(), issuedAt);
    }

    public FulInstruction {
        if (instructionId == null || cardNumber == null || type == null || issuedAt == null) {
            throw new IllegalArgumentException("FUL instruction required fields must not be null");
        }
        amount = amount == null ? Optional.empty() : amount;
        travelcard = travelcard == null ? Optional.empty() : travelcard;
        concession = concession == null ? Optional.empty() : concession;
    }
}
