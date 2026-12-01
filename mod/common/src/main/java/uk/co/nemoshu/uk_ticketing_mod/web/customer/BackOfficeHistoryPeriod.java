package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import java.time.Instant;

public record BackOfficeHistoryPeriod(
        String periodId,
        String label,
        Instant startInclusive,
        Instant endExclusive
) {
    public BackOfficeHistoryPeriod {
        if (periodId == null || periodId.isBlank() || label == null || label.isBlank()
                || startInclusive == null || endExclusive == null || !startInclusive.isBefore(endExclusive)) {
            throw new IllegalArgumentException("history period must have id, label, and an increasing range");
        }
    }
}
