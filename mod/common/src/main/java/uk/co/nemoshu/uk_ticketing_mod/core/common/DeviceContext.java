package uk.co.nemoshu.uk_ticketing_mod.core.common;

import java.util.Optional;

public record DeviceContext(
        DeviceId deviceId,
        DeviceClass deviceClass,
        Optional<StationId> stationId,
        Optional<TransportMode> mode
) {
    public DeviceContext {
        if (deviceId == null) {
            throw new IllegalArgumentException("device id must not be null");
        }
        if (deviceClass == null) {
            throw new IllegalArgumentException("device class must not be null");
        }
        stationId = stationId == null ? Optional.empty() : stationId;
        mode = mode == null ? Optional.empty() : mode;
    }
}
