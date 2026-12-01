package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public record MaximumJourneyTimeValue(Map<TimeCategory, Duration> durationsByTimeCategory) {
    public MaximumJourneyTimeValue {
        if (durationsByTimeCategory == null || durationsByTimeCategory.isEmpty()) {
            throw new IllegalArgumentException("maximum journey time value must contain at least one time-category duration");
        }
        EnumMap<TimeCategory, Duration> copy = new EnumMap<>(TimeCategory.class);
        for (Map.Entry<TimeCategory, Duration> entry : durationsByTimeCategory.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null || entry.getValue().isNegative()) {
                throw new IllegalArgumentException("maximum journey time value entries must be present and non-negative");
            }
            copy.put(entry.getKey(), entry.getValue());
        }
        durationsByTimeCategory = Map.copyOf(copy);
    }

    public Optional<Duration> duration(TimeCategory timeCategory) {
        return Optional.ofNullable(durationsByTimeCategory.get(timeCategory));
    }
}
