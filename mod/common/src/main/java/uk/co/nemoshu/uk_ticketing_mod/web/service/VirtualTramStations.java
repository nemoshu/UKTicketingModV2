package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Station;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.GatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

final class VirtualTramStations {
    static final VirtualTramStations EMPTY = new VirtualTramStations(
            () -> GatelineLinkageSet.EMPTY, ignored -> Optional.empty());

    private final Supplier<GatelineLinkageSet> linkages;
    private final Function<StationId, Optional<TramStopConfiguration>> tramStops;

    VirtualTramStations(
            GatelineProcessingSettingsRepository settings,
            JsonSurfaceTransportCatalogueRepository catalogue
    ) {
        this(() -> settings.load().linkages(), stopId -> catalogue.findTramStop(stopId.value()));
    }

    private VirtualTramStations(
            Supplier<GatelineLinkageSet> linkages,
            Function<StationId, Optional<TramStopConfiguration>> tramStops
    ) {
        this.linkages = linkages;
        this.tramStops = tramStops;
    }

    StationId pricingStation(FareDataSnapshot snapshot, StationId stationId) {
        if (in(snapshot).stream().noneMatch(station -> station.stationId().equals(stationId))) {
            return stationId;
        }
        return linkages.get().linkedRailStation(stationId).orElse(stationId);
    }

    List<Station> in(FareDataSnapshot snapshot) {
        return linkages.get().linkages().stream()
                .filter(GatelineLinkage::enabled)
                .flatMap(linkage -> {
                    Optional<Station> rail = snapshot.stations().stream()
                            .filter(station -> station.stationId().equals(linkage.railStationId()))
                            .findFirst();
                    Optional<TramStopConfiguration> tram = tramStops.apply(linkage.tramStopId());
                    if (rail.isEmpty() || tram.isEmpty()) {
                        return java.util.stream.Stream.empty();
                    }
                    return java.util.stream.Stream.of(new Station(linkage.tramStopId(),
                            tram.get().displayName(), rail.get().zones()));
                })
                .toList();
    }
}
