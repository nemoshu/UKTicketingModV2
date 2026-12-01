package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

public record Station(StationId stationId, String name, ZoneSet zones, String pomShortName) {
    public Station(StationId stationId, String name, ZoneSet zones) {
        this(stationId, name, zones, "");
    }

    public Station {
        if (stationId == null || name == null || name.isBlank() || zones == null) {
            throw new IllegalArgumentException("station fields must not be null or blank");
        }
        pomShortName = checkedPomShortName(pomShortName);
    }

    public static String checkedPomShortName(String value) {
        if (value != null && value.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("POM short name must contain no control characters.");
        }
        String name = value == null ? "" : value.strip();
        if (name.codePointCount(0, name.length()) > 15) {
            throw new IllegalArgumentException("POM short name must be at most 15 characters.");
        }
        return name;
    }
}
