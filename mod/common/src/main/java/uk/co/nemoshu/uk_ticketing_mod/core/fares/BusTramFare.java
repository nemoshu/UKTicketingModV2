package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;

import java.time.Duration;

public record BusTramFare(Money fare, Duration hopperWindow, boolean travelcardCovered) {
    public BusTramFare {
        if (fare == null || hopperWindow == null) {
            throw new IllegalArgumentException("bus/tram fare and hopper window must not be null");
        }
    }
}
