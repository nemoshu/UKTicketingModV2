package uk.co.nemoshu.uk_ticketing_mod.core.common;

public record Zone(int number) implements Comparable<Zone> {
    public Zone {
        if (number < 1 || number > 15) {
            throw new IllegalArgumentException("zone must be between 1 and 15");
        }
    }

    @Override
    public int compareTo(Zone other) {
        return Integer.compare(number, other.number);
    }
}
