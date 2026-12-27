package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.util.Optional;
import java.util.Set;

public record DeviceConfiguration(
        DeviceId deviceId,
        DeviceClass deviceClass,
        Optional<StationId> stationId,
        Set<TicketMediumClass> acceptedMediumClasses,
        Optional<BusJourneyContext> busJourneyContext,
        String displayLabel
) {
    public DeviceConfiguration(DeviceId deviceId, DeviceClass deviceClass, Optional<StationId> stationId,
                               Set<TicketMediumClass> acceptedMediumClasses, Optional<BusJourneyContext> busJourneyContext) {
        this(deviceId, deviceClass, stationId, acceptedMediumClasses, busJourneyContext, "");
    }

    public DeviceConfiguration {
        if (deviceId == null || deviceClass == null) {
            throw new IllegalArgumentException("device configuration required fields must not be null");
        }
        displayLabel = displayLabel == null ? "" : displayLabel.strip();
        stationId = stationId == null ? Optional.empty() : stationId;
        acceptedMediumClasses = acceptedMediumClasses == null ? Set.of() : Set.copyOf(acceptedMediumClasses);
        busJourneyContext = busJourneyContext == null ? Optional.empty() : busJourneyContext;
    }

    public DeviceConfiguration(DeviceId deviceId, DeviceClass deviceClass, Optional<StationId> stationId) {
        this(deviceId, deviceClass, stationId, Set.of(TicketMediumClass.OYSTER), Optional.empty());
    }
}
