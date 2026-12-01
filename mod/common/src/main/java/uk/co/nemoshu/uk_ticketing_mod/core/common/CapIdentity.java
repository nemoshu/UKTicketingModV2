package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record CapIdentity(String value) {
    public CapIdentity {
        value = IdentifierValue.requireNonBlank(value, "cap identity");
    }
}
