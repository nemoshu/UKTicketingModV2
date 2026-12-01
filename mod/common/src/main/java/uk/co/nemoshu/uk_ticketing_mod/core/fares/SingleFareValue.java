package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public record SingleFareValue(Map<PeakStatus, Money> faresByPeakStatus) {
    public SingleFareValue {
        if (faresByPeakStatus == null || faresByPeakStatus.isEmpty()) {
            throw new IllegalArgumentException("single fare value must contain at least one peak-status amount");
        }
        EnumMap<PeakStatus, Money> copy = new EnumMap<>(PeakStatus.class);
        for (Map.Entry<PeakStatus, Money> entry : faresByPeakStatus.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException("single fare value entries must not be null");
            }
            copy.put(entry.getKey(), entry.getValue());
        }
        faresByPeakStatus = Map.copyOf(copy);
    }

    public Optional<Money> fare(PeakStatus peakStatus) {
        return Optional.ofNullable(faresByPeakStatus.get(peakStatus));
    }
}
