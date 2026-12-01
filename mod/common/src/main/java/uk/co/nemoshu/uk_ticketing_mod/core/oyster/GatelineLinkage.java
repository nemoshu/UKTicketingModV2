package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

public record GatelineLinkage(
        String linkageId,
        StationId railStationId,
        StationId tramStopId,
        boolean enabled
) {
    public GatelineLinkage {
        if (linkageId == null || linkageId.isBlank() || railStationId == null || tramStopId == null) {
            throw new IllegalArgumentException("gateline linkage requires id, rail station, and tram stop");
        }
    }
}
