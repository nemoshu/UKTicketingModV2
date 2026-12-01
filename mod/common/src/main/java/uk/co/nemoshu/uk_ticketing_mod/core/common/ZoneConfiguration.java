package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record ZoneConfiguration(ZoneSet zones) {
    public ZoneConfiguration {
        if (zones == null || zones.isEmpty()) {
            throw new IllegalArgumentException("zone configuration must contain at least one zone");
        }
    }
}
