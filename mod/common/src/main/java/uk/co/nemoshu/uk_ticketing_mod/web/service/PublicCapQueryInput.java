package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record PublicCapQueryInput(
        CapType capType,
        Optional<ZoneConfiguration> zoneConfiguration,
        String lowZoneValue,
        String highZoneValue
) {
    public enum CapType {
        RAIL,
        BUS_TRAM
    }

    public PublicCapQueryInput {
        if (capType == null || zoneConfiguration == null) {
            throw new IllegalArgumentException("cap query fields must not be null");
        }
        lowZoneValue = clean(lowZoneValue);
        highZoneValue = clean(highZoneValue);
    }

    public static PublicCapQueryInput parse(
            String capTypeValue,
            String lowZoneValue,
            String highZoneValue,
            String legacyZonesValue
    ) {
        if (capTypeValue == null) {
            return parseLegacy(legacyZonesValue);
        }
        CapType capType;
        try {
            capType = CapType.valueOf(clean(capTypeValue));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("cap type must be RAIL or BUS_TRAM");
        }
        if (capType == CapType.BUS_TRAM) {
            return new PublicCapQueryInput(capType, Optional.empty(), clean(lowZoneValue), clean(highZoneValue));
        }

        int lowZone = requireRailZone(lowZoneValue, "lowest zone");
        int highZone = requireRailZone(highZoneValue, "highest zone");
        if (highZone < lowZone) {
            throw new IllegalArgumentException("highest zone must not be lower than lowest zone");
        }
        return new PublicCapQueryInput(
                capType,
                Optional.of(new ZoneConfiguration(contiguousZones(lowZone, highZone))),
                Integer.toString(lowZone),
                Integer.toString(highZone)
        );
    }

    private static PublicCapQueryInput parseLegacy(String value) {
        String zones = clean(value);
        if (zones.isBlank()) {
            return new PublicCapQueryInput(CapType.BUS_TRAM, Optional.empty(), "1", "2");
        }
        ZoneSet parsed = parseLegacyZones(zones);
        List<Integer> numbers = parsed.numbers();
        return new PublicCapQueryInput(
                CapType.RAIL,
                Optional.of(new ZoneConfiguration(parsed)),
                Integer.toString(numbers.get(0)),
                Integer.toString(numbers.get(numbers.size() - 1))
        );
    }

    private static int requireRailZone(String value, String label) {
        String cleaned = clean(value);
        if (cleaned.isBlank()) {
            throw new IllegalArgumentException(label + " must be selected for a rail cap");
        }
        final int zone;
        try {
            zone = Integer.parseInt(cleaned);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(label + " must be an integer from 1 to 15");
        }
        if (zone < 1 || zone > 15) {
            throw new IllegalArgumentException(label + " must be from 1 to 15");
        }
        return zone;
    }

    private static ZoneSet contiguousZones(int lowZone, int highZone) {
        int[] zones = new int[highZone - lowZone + 1];
        for (int index = 0; index < zones.length; index++) {
            zones[index] = lowZone + index;
        }
        return ZoneSet.fromNumbers(zones);
    }

    private static ZoneSet parseLegacyZones(String value) {
        List<Integer> numbers = new ArrayList<>();
        for (String token : value.split("[,\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            if (token.contains("-")) {
                String[] bounds = token.split("-", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("zones must be a list such as 1-2 or 1,2");
                }
                int start = parseLegacyZone(bounds[0]);
                int end = parseLegacyZone(bounds[1]);
                if (end < start) {
                    throw new IllegalArgumentException("zone range must not descend");
                }
                for (int zone = start; zone <= end; zone++) {
                    numbers.add(zone);
                }
            } else {
                numbers.add(parseLegacyZone(token));
            }
        }
        if (numbers.isEmpty()) {
            throw new IllegalArgumentException("zones must be a list such as 1-2 or 1,2");
        }
        return ZoneSet.fromNumbers(numbers.stream().mapToInt(Integer::intValue).toArray());
    }

    private static int parseLegacyZone(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("zones must be a list such as 1-2 or 1,2");
        }
    }

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
