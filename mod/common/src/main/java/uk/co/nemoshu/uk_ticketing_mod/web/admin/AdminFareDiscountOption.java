package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDiscountOption(String value, String label) {
    public AdminFareDiscountOption {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("discount option value must not be blank");
        }
        if (label == null || label.isBlank()) {
            label = value;
        }
    }
}
