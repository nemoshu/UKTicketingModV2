package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record RouteId(String value) {
    public RouteId {
        value = IdentifierValue.requireNonBlank(value, "route id");
    }
}
