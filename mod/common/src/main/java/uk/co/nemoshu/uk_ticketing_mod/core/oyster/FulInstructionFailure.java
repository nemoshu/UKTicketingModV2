package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import java.time.Instant;

public record FulInstructionFailure(
        FulInstruction instruction,
        Instant failedAt,
        FulInstructionFailureReason reason
) {
    public FulInstructionFailure {
        if (instruction == null || failedAt == null || reason == null) {
            throw new IllegalArgumentException("FUL failure fields must not be null");
        }
    }
}
