package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Instant;

public record RoutingTrace(StationId demonstratedStation, Instant tappedAt, String source) {
    public RoutingTrace {
        if (demonstratedStation == null || tappedAt == null || source == null || source.isBlank()) {
            throw new IllegalArgumentException("routing trace fields must not be null or blank");
        }
    }
}
