package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.ReloadingFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Station;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.GatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PublicFareFinderInputService {
    private final FareDataRepository fareDataRepository;
    private final JsonConcessionClassRepository concessionClassRepository;
    private final VirtualTramStations virtualTramStations;

    public PublicFareFinderInputService(
            Path fareDataDirectory,
            JsonConcessionClassRepository concessionClassRepository
    ) {
        this(new ReloadingFareDataRepository(fareDataDirectory), concessionClassRepository, VirtualTramStations.EMPTY);
    }

    public PublicFareFinderInputService(
            Path fareDataDirectory,
            JsonConcessionClassRepository concessionClassRepository,
            GatelineProcessingSettingsRepository gatelineSettings,
            JsonSurfaceTransportCatalogueRepository surfaceCatalogue
    ) {
        this(new ReloadingFareDataRepository(fareDataDirectory), concessionClassRepository,
                new VirtualTramStations(gatelineSettings, surfaceCatalogue));
    }

    PublicFareFinderInputService(
            FareDataRepository fareDataRepository,
            JsonConcessionClassRepository concessionClassRepository
    ) {
        this(fareDataRepository, concessionClassRepository, VirtualTramStations.EMPTY);
    }

    PublicFareFinderInputService(
            FareDataRepository fareDataRepository,
            JsonConcessionClassRepository concessionClassRepository,
            VirtualTramStations virtualTramStations
    ) {
        if (fareDataRepository == null || concessionClassRepository == null || virtualTramStations == null) {
            throw new IllegalArgumentException("fare finder input repositories must not be null");
        }
        this.fareDataRepository = fareDataRepository;
        this.concessionClassRepository = concessionClassRepository;
        this.virtualTramStations = virtualTramStations;
    }

    public Inputs inputs(LocalDate date) {
        if (date == null) {
            throw new IllegalArgumentException("fare finder input date must not be null");
        }
        List<Option> stations = fareDataRepository.snapshotFor(date)
                .map(snapshot -> {
                    Map<StationId, Station> available = new LinkedHashMap<>();
                    snapshot.stations().forEach(station -> available.put(station.stationId(), station));
                    virtualTramStations.in(snapshot).forEach(station -> available.put(station.stationId(), station));
                    return available.values().stream()
                        .sorted(Comparator.comparing(Station::name, String.CASE_INSENSITIVE_ORDER)
                                .thenComparing(station -> station.stationId().value()))
                        .map(station -> new Option(station.stationId().value(), stationLabel(station)))
                        .toList();
                })
                .orElseGet(List::of);

        Map<String, Option> discounts = new LinkedHashMap<>();
        List<ConcessionClassConfiguration> concessionClasses = new ArrayList<>(
                concessionClassRepository.availableClasses()
        );
        concessionClasses.sort(Comparator
                .comparing((ConcessionClassConfiguration value) -> !value.discountEntitlement().equals(DiscountEntitlement.ADULT))
                .thenComparing(ConcessionClassConfiguration::displayName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(ConcessionClassConfiguration::id));
        for (ConcessionClassConfiguration concessionClass : concessionClasses) {
            String entitlement = concessionClass.discountEntitlement().value();
            discounts.putIfAbsent(entitlement, new Option(entitlement, concessionClass.displayName()));
        }
        return new Inputs(stations, List.copyOf(discounts.values()));
    }

    private static String stationLabel(Station station) {
        List<Integer> zones = station.zones().numbers();
        String prefix = zones.size() == 1 ? "Zone " : "Zones ";
        return station.name() + " (" + prefix + zones.stream()
                .map(String::valueOf)
                .collect(java.util.stream.Collectors.joining(", ")) + ")";
    }

    public record Option(String value, String label) {
        public Option {
            if (value == null || value.isBlank() || label == null || label.isBlank()) {
                throw new IllegalArgumentException("fare finder option fields must not be blank");
            }
        }
    }

    public record Inputs(List<Option> stationOptions, List<Option> discountOptions) {
        public Inputs {
            stationOptions = stationOptions == null ? List.of() : List.copyOf(stationOptions);
            discountOptions = discountOptions == null ? List.of() : List.copyOf(discountOptions);
        }

        public StationId requireStation(String value, String role) {
            String normalised = value == null ? "" : value.trim();
            String stationRole = role == null || role.isBlank() ? "station" : role.trim();
            if (normalised.isBlank()) {
                throw new IllegalArgumentException("Select " + article(stationRole) + " " + stationRole + " station.");
            }
            return stationOptions.stream()
                    .filter(option -> option.value().equals(normalised))
                    .findFirst()
                    .map(option -> new StationId(option.value()))
                    .orElseThrow(() -> new IllegalArgumentException(
                            "The selected " + stationRole + " station is not recognised."
                    ));
        }

        public DiscountEntitlement requireDiscount(String value) {
            String normalised = value == null || value.isBlank()
                    ? DiscountEntitlement.ADULT.value()
                    : value.trim();
            return discountOptions.stream()
                    .filter(option -> option.value().equals(normalised))
                    .findFirst()
                    .map(option -> new DiscountEntitlement(option.value()))
                    .orElseThrow(() -> new IllegalArgumentException(
                            "The selected passenger type is not recognised."
                    ));
        }

        private static String article(String value) {
            return value.matches("(?i)^[aeiou].*") ? "an" : "a";
        }
    }
}
