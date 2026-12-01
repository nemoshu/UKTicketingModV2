package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record DiscountEntitlement(String value) {
    public static final DiscountEntitlement ADULT = new DiscountEntitlement("adult");

    public DiscountEntitlement {
        value = IdentifierValue.requireNonBlank(value, "discount entitlement");
    }
}
