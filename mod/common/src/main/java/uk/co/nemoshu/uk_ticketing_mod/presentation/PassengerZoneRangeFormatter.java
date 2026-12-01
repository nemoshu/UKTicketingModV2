package uk.co.nemoshu.uk_ticketing_mod.presentation;

import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.ArrayList;
import java.util.List;

public final class PassengerZoneRangeFormatter {
    private PassengerZoneRangeFormatter() {
    }

    public static String format(ZoneSet zones) {
        if (zones == null || zones.isEmpty()) {
            throw new IllegalArgumentException("Passenger zones must not be empty");
        }
        List<Integer> numbers = zones.numbers();
        List<String> ranges = new ArrayList<>();
        int start = numbers.get(0);
        int end = start;
        for (int zone : numbers.subList(1, numbers.size())) {
            if (zone == end + 1) {
                end = zone;
            } else {
                ranges.add(range(start, end));
                start = end = zone;
            }
        }
        ranges.add(range(start, end));
        String coverage = ranges.size() == 1 ? ranges.get(0)
                : String.join(", ", ranges.subList(0, ranges.size() - 1))
                        + " and " + ranges.get(ranges.size() - 1);
        return (numbers.size() == 1 ? "Zone " : "Zones ") + coverage;
    }

    private static String range(int start, int end) {
        return start == end ? Integer.toString(start) : start + "-" + end;
    }
}
