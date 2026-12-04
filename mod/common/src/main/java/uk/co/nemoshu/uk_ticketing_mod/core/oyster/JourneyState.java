package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public record JourneyState(
        StationId origin,
        Instant originalTouchInTime,
        JourneyStatus status,
        Optional<StationId> priorTouchOutStation,
        Optional<Instant> priorTouchOutTime,
        Money deposit,
        Money committedFare,
        List<RoutingTrace> routingTraces,
        List<OsiHistoryEntry> osiHistory,
        Optional<SameStationExit> sameStationExit,
        Optional<String> journeyChainId,
        Optional<DeviceId> priorTouchOutDeviceId
) {
    public JourneyState(
            StationId origin,
            Instant originalTouchInTime,
            JourneyStatus status,
            Optional<StationId> priorTouchOutStation,
            Optional<Instant> priorTouchOutTime,
            Money deposit,
            Money committedFare,
            List<RoutingTrace> routingTraces,
            List<OsiHistoryEntry> osiHistory,
            Optional<SameStationExit> sameStationExit
    ) {
        this(
                origin,
                originalTouchInTime,
                status,
                priorTouchOutStation,
                priorTouchOutTime,
                deposit,
                committedFare,
                routingTraces,
                osiHistory,
                sameStationExit,
                Optional.empty()
        );
    }

    public JourneyState(
            StationId origin,
            Instant originalTouchInTime,
            JourneyStatus status,
            Optional<StationId> priorTouchOutStation,
            Optional<Instant> priorTouchOutTime,
            Money deposit,
            Money committedFare,
            List<RoutingTrace> routingTraces,
            List<OsiHistoryEntry> osiHistory,
            Optional<SameStationExit> sameStationExit,
            Optional<String> journeyChainId
    ) {
        this(origin, originalTouchInTime, status, priorTouchOutStation, priorTouchOutTime, deposit,
                committedFare, routingTraces, osiHistory, sameStationExit, journeyChainId, Optional.empty());
    }

    public JourneyState {
        if (origin == null || originalTouchInTime == null || status == null || deposit == null || committedFare == null) {
            throw new IllegalArgumentException("journey state required fields must not be null");
        }
        priorTouchOutStation = priorTouchOutStation == null ? Optional.empty() : priorTouchOutStation;
        priorTouchOutTime = priorTouchOutTime == null ? Optional.empty() : priorTouchOutTime;
        routingTraces = routingTraces == null ? List.of() : List.copyOf(routingTraces);
        osiHistory = osiHistory == null ? List.of() : List.copyOf(osiHistory);
        sameStationExit = sameStationExit == null ? Optional.empty() : sameStationExit;
        journeyChainId = journeyChainId == null ? Optional.empty() : journeyChainId;
        priorTouchOutDeviceId = priorTouchOutDeviceId == null ? Optional.empty() : priorTouchOutDeviceId;
    }

    public boolean active() {
        return status == JourneyStatus.ACTIVE;
    }
}
