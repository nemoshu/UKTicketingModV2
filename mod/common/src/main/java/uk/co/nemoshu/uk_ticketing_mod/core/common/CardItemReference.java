package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record CardItemReference(CardNumber cardNumber) {
    public CardItemReference {
        if (cardNumber == null) {
            throw new IllegalArgumentException("card number must not be null");
        }
    }
}
