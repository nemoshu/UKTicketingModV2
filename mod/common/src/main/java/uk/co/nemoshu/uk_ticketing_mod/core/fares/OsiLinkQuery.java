package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;
import java.util.Optional;

public record OsiLinkQuery(
        StationId fromStation,
        StationId toStation,
        LocalDate date,
        Optional<DeviceId> fromDeviceId,
        Optional<DeviceId> toDeviceId
) {
    public OsiLinkQuery(StationId fromStation, StationId toStation, LocalDate date) {
        this(fromStation, toStation, date, Optional.empty(), Optional.empty());
    }

    public OsiLinkQuery {
        if (fromStation == null || toStation == null || date == null) {
            throw new IllegalArgumentException("OSI link query fields must not be null");
        }
        fromDeviceId = fromDeviceId == null ? Optional.empty() : fromDeviceId;
        toDeviceId = toDeviceId == null ? Optional.empty() : toDeviceId;
    }
}
