package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record DeviceId(String value) {
    public DeviceId {
        value = IdentifierValue.requireNonBlank(value, "device id");
    }
}
