package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record FulInstructionId(String value) {
    public FulInstructionId {
        value = IdentifierValue.requireNonBlank(value, "FUL instruction id");
    }
}
