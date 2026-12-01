package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

public record StationChargeValue(
        Map<PeakStatus, Money> chargesByPeakStatus,
        Map<PeakStatus, Money> thresholdsByPeakStatus
) {
    public StationChargeValue {
        if (chargesByPeakStatus == null || chargesByPeakStatus.isEmpty()) {
            throw new IllegalArgumentException("station charge value must contain at least one peak-status charge");
        }
        chargesByPeakStatus = copyMap(chargesByPeakStatus, "charge");
        thresholdsByPeakStatus = thresholdsByPeakStatus == null
                ? Map.of()
                : copyMap(thresholdsByPeakStatus, "threshold");
    }

    public Optional<Money> charge(PeakStatus peakStatus) {
        return Optional.ofNullable(chargesByPeakStatus.get(peakStatus));
    }

    public Optional<Money> threshold(PeakStatus peakStatus) {
        return Optional.ofNullable(thresholdsByPeakStatus.get(peakStatus));
    }

    private static Map<PeakStatus, Money> copyMap(Map<PeakStatus, Money> values, String label) {
        EnumMap<PeakStatus, Money> copy = new EnumMap<>(PeakStatus.class);
        for (Map.Entry<PeakStatus, Money> entry : values.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException("station charge " + label + " entries must not be null");
            }
            copy.put(entry.getKey(), entry.getValue());
        }
        return Map.copyOf(copy);
    }
}
