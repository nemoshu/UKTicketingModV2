package uk.co.nemoshu.uk_ticketing_mod.core.common;

final class IdentifierValue {
    private IdentifierValue() {
    }

    static String requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
