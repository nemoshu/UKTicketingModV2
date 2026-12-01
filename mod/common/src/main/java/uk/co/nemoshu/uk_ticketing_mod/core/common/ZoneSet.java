package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class ZoneSet {
    private final SortedSet<Zone> zones;

    private ZoneSet(SortedSet<Zone> zones) {
        this.zones = Collections.unmodifiableSortedSet(new TreeSet<>(zones));
    }

    public static ZoneSet of(Zone... zones) {
        Objects.requireNonNull(zones, "zones");
        TreeSet<Zone> values = new TreeSet<>(Arrays.asList(zones));
        return new ZoneSet(values);
    }

    public static ZoneSet fromNumbers(int... zoneNumbers) {
        Objects.requireNonNull(zoneNumbers, "zoneNumbers");
        TreeSet<Zone> values = new TreeSet<>();
        for (int zoneNumber : zoneNumbers) {
            values.add(new Zone(zoneNumber));
        }
        return new ZoneSet(values);
    }

    public static ZoneSet fromZones(Iterable<Zone> zones) {
        Objects.requireNonNull(zones, "zones");
        TreeSet<Zone> values = new TreeSet<>();
        for (Zone zone : zones) {
            values.add(Objects.requireNonNull(zone, "zone"));
        }
        return new ZoneSet(values);
    }

    public static ZoneSet empty() {
        return new ZoneSet(new TreeSet<>());
    }

    public SortedSet<Zone> zones() {
        return zones;
    }

    public boolean isEmpty() {
        return zones.isEmpty();
    }

    public boolean contains(Zone zone) {
        return zones.contains(zone);
    }

    public boolean containsAll(ZoneSet other) {
        return zones.containsAll(other.zones);
    }

    public boolean intersects(ZoneSet other) {
        for (Zone zone : other.zones) {
            if (zones.contains(zone)) {
                return true;
            }
        }
        return false;
    }

    public ZoneSet union(ZoneSet other) {
        TreeSet<Zone> values = new TreeSet<>(zones);
        values.addAll(other.zones);
        return new ZoneSet(values);
    }

    public ZoneSet minus(ZoneSet other) {
        TreeSet<Zone> values = new TreeSet<>(zones);
        values.removeAll(other.zones);
        return new ZoneSet(values);
    }

    public List<Integer> numbers() {
        return zones.stream().map(Zone::number).collect(Collectors.toUnmodifiableList());
    }

    public int maxNumber() {
        if (zones.isEmpty()) {
            return 0;
        }
        return zones.last().number();
    }

    public boolean isContiguous() {
        if (zones.size() < 2) {
            return true;
        }

        Iterator<Zone> iterator = zones.iterator();
        int previous = iterator.next().number();
        while (iterator.hasNext()) {
            int current = iterator.next().number();
            if (current != previous + 1) {
                return false;
            }
            previous = current;
        }
        return true;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ZoneSet zoneSet && zones.equals(zoneSet.zones);
    }

    @Override
    public int hashCode() {
        return zones.hashCode();
    }

    @Override
    public String toString() {
        return zones.toString();
    }
}
