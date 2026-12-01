package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;

import java.time.Instant;

public record ChargingQuery(Object mediumState, DeviceContext deviceContext, Instant interactionTime) {
    public ChargingQuery {
        if (mediumState == null || deviceContext == null || interactionTime == null) {
            throw new IllegalArgumentException("charging query fields must not be null");
        }
    }
}
