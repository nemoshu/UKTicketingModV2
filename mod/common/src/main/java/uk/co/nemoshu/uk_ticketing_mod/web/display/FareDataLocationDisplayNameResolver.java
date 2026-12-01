package uk.co.nemoshu.uk_ticketing_mod.web.display;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.ReloadingFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Station;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.function.Function;

public final class FareDataLocationDisplayNameResolver implements LocationDisplayNameResolver {
    private final FareDataRepository fareDataRepository;
    private final RailwayClock clock;
    private final Function<StationId, Optional<String>> tramStopNameLookup;

    public FareDataLocationDisplayNameResolver(Path fareDataDirectory, RailwayClock clock) {
        this(new ReloadingFareDataRepository(fareDataDirectory), clock);
    }

    public FareDataLocationDisplayNameResolver(
            Path fareDataDirectory,
            RailwayClock clock,
            Function<StationId, Optional<String>> tramStopNameLookup
    ) {
        this(new ReloadingFareDataRepository(fareDataDirectory), clock, tramStopNameLookup);
    }

    public FareDataLocationDisplayNameResolver(FareDataRepository fareDataRepository, RailwayClock clock) {
        this(fareDataRepository, clock, ignored -> Optional.empty());
    }

    public FareDataLocationDisplayNameResolver(
            FareDataRepository fareDataRepository,
            RailwayClock clock,
            Function<StationId, Optional<String>> tramStopNameLookup
    ) {
        if (fareDataRepository == null || clock == null || tramStopNameLookup == null) {
            throw new IllegalArgumentException("location display resolver dependencies must not be null");
        }
        this.fareDataRepository = fareDataRepository;
        this.clock = clock;
        this.tramStopNameLookup = tramStopNameLookup;
    }

    @Override
    public String stationName(StationId stationId, Instant at, DisplaySurface surface) {
        if (stationId == null) {
            return "";
        }
        if (surface == DisplaySurface.POM) {
            return tramStopNameLookup.apply(stationId)
                    .or(() -> fareDataRepository.snapshotFor(clock.railwayDate(at))
                    .flatMap(snapshot -> snapshot.stations().stream()
                            .filter(station -> station.stationId().equals(stationId))
                            .findFirst())
                    .map(Station::pomShortName)
                    .filter(name -> !name.isBlank()))
                    .orElse("Unknown station");
        }
        String name = tramStopNameLookup.apply(stationId)
                .or(() -> fareDataRepository.snapshotFor(clock.railwayDate(at))
                        .flatMap(snapshot -> snapshot.stations().stream()
                        .filter(station -> station.stationId().equals(stationId))
                        .findFirst()
                        .map(Station::name)))
                .orElse(surface == DisplaySurface.POM ? "Unknown station" : stationId.value());
        return name;
    }

    @Override
    public String tramStopName(StationId stationId, Instant at, DisplaySurface surface) {
        if (stationId == null) {
            return "";
        }
        return stripTramStopSuffix(tramStopNameLookup.apply(stationId)
                .orElseGet(() -> stationName(stationId, at, surface)));
    }

    static String stripStationSuffix(String name) {
        return stripAnySuffix(name, " Station");
    }

    static String stripTramStopSuffix(String name) {
        return stripAnySuffix(name, " Tram Stop", " tram stop");
    }

    private static String stripAnySuffix(String name, String... suffixes) {
        String result = name == null ? "" : name;
        for (String suffix : suffixes) {
            if (result.endsWith(suffix)) {
                return result.substring(0, result.length() - suffix.length());
            }
        }
        return result;
    }
}
