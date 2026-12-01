package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record GatelineLinkageSet(List<GatelineLinkage> linkages) {
    public static final GatelineLinkageSet EMPTY = new GatelineLinkageSet(List.of());

    public GatelineLinkageSet {
        linkages = linkages == null ? List.of() : List.copyOf(linkages);
        Map<StationId, String> railMembership = new LinkedHashMap<>();
        Map<StationId, String> tramMembership = new LinkedHashMap<>();
        for (GatelineLinkage linkage : linkages) {
            if (!linkage.enabled()) {
                continue;
            }
            String priorRail = railMembership.putIfAbsent(linkage.railStationId(), linkage.linkageId());
            if (priorRail != null) {
                throw new IllegalArgumentException("rail station appears in multiple enabled gateline linkages: " + linkage.railStationId().value());
            }
            String priorTram = tramMembership.putIfAbsent(linkage.tramStopId(), linkage.linkageId());
            if (priorTram != null) {
                throw new IllegalArgumentException("tram stop appears in multiple enabled gateline linkages: " + linkage.tramStopId().value());
            }
        }
    }

    public Optional<StationId> linkedRailStation(StationId tramStop) {
        return linkages.stream()
                .filter(GatelineLinkage::enabled)
                .filter(linkage -> linkage.tramStopId().equals(tramStop))
                .map(GatelineLinkage::railStationId)
                .findFirst();
    }

    public Optional<StationId> linkedTramStop(StationId railStation) {
        return linkages.stream()
                .filter(GatelineLinkage::enabled)
                .filter(linkage -> linkage.railStationId().equals(railStation))
                .map(GatelineLinkage::tramStopId)
                .findFirst();
    }
}
