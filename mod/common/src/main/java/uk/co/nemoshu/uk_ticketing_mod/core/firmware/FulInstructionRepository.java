package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;

import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface FulInstructionRepository {
    List<FulInstruction> pendingFor(CardNumber cardNumber, Instant interactionTime);

    void markApplied(CardNumber cardNumber, Set<FulInstructionId> instructionIds);

    void markFailed(CardNumber cardNumber, List<FulInstructionFailure> failures);

    List<FulInstructionFailure> failuresFor(CardNumber cardNumber);

    void expireBefore(Instant cutoff);
}
