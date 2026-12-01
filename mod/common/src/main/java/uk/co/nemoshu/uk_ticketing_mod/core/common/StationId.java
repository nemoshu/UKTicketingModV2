package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record StationId(String value) {
    public StationId {
        value = IdentifierValue.requireNonBlank(value, "station id");
    }
}
