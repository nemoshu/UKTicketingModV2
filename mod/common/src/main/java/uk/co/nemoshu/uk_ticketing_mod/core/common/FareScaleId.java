package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record FareScaleId(String value) {
    public FareScaleId {
        value = IdentifierValue.requireNonBlank(value, "fare scale id");
    }
}
