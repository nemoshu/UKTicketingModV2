package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.presentation.PassengerZoneRangeFormatter;

import java.util.List;

public final class PomZoneRangeFormatter {
    private PomZoneRangeFormatter() {
    }

    public static String format(List<Integer> zones) {
        if (zones == null || zones.isEmpty()) {
            throw new IllegalArgumentException("Travelcard zones must not be empty");
        }
        for (int index = 1; index < zones.size(); index++) {
            if (zones.get(index) != zones.get(index - 1) + 1) {
                throw new IllegalArgumentException("Travelcard zones must be contiguous");
            }
        }
        return PassengerZoneRangeFormatter.format(
                ZoneSet.fromNumbers(zones.stream().mapToInt(Integer::intValue).toArray()));
    }
}
