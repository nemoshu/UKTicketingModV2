package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record CardNumber(String value) {
    public CardNumber {
        value = IdentifierValue.requireNonBlank(value, "card number");
    }
}
