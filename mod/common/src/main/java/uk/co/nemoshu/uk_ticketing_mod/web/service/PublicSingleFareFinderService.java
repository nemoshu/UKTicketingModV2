package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.QueryResult;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TravelcardContext;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.GatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class PublicSingleFareFinderService {
    private final Path fareDataDirectory;
    private final VirtualTramStations virtualTramStations;

    public PublicSingleFareFinderService(Path fareDataDirectory) {
        this(fareDataDirectory, VirtualTramStations.EMPTY);
    }

    public PublicSingleFareFinderService(
            Path fareDataDirectory,
            GatelineProcessingSettingsRepository gatelineSettings,
            JsonSurfaceTransportCatalogueRepository surfaceCatalogue
    ) {
        this(fareDataDirectory, new VirtualTramStations(gatelineSettings, surfaceCatalogue));
    }

    private PublicSingleFareFinderService(Path fareDataDirectory, VirtualTramStations virtualTramStations) {
        if (fareDataDirectory == null) {
            throw new IllegalArgumentException("fare data directory must not be null");
        }
        this.fareDataDirectory = fareDataDirectory;
        this.virtualTramStations = virtualTramStations;
    }

    public PublicSingleFareResult querySingleFare(
            StationId origin,
            StationId destination,
            LocalDate queryDate,
            DiscountEntitlement discountEntitlement
    ) {
        JsonFareDataRepository repository = new JsonFareDataRepository(fareDataDirectory);
        List<FareDataSnapshot> snapshots = repository.snapshots();
        Optional<FareDataSnapshot> resolvedSnapshot = repository.snapshotFor(queryDate);
        if (resolvedSnapshot.isEmpty()) {
            return new PublicSingleFareResult(new QueryResult<>(List.of()), Map.of(), Map.of());
        }

        FareDataSnapshot current = resolvedSnapshot.get();
        QueryResult<SingleFareValue> resolvedResult =
                querySnapshot(current, origin, destination, queryDate, discountEntitlement);
        Map<String, List<PublicSingleFareTransition>> transitions = new HashMap<>();
        if (!resolvedResult.candidates().isEmpty()) {
            if (current.validFrom().equals(queryDate)) {
                previousSnapshot(snapshots, current).ifPresent(previous -> addTransitions(
                        resolvedResult,
                        querySnapshot(previous, origin, destination, previous.validFrom(), discountEntitlement),
                        PublicSingleFareTransitionKind.PREVIOUS,
                        current.validFrom(),
                        transitions
                ));
            }
            snapshots.stream()
                    .filter(snapshot -> snapshot.validFrom().isAfter(queryDate))
                    .sorted(Comparator.comparing(FareDataSnapshot::validFrom)
                            .thenComparing(FareDataSnapshot::snapshotId))
                    .forEach(snapshot -> addTransitions(
                            resolvedResult,
                            querySnapshot(snapshot, origin, destination, snapshot.validFrom(), discountEntitlement),
                            PublicSingleFareTransitionKind.FORTHCOMING,
                            snapshot.validFrom(),
                            transitions
                    ));
        }
        Map<StationId, String> stationDisplayNames = new HashMap<>();
        current.stations().forEach(station -> stationDisplayNames.put(station.stationId(), station.name()));
        virtualTramStations.in(current).forEach(station -> stationDisplayNames.put(station.stationId(), station.name()));
        return new PublicSingleFareResult(resolvedResult, transitions, stationDisplayNames);
    }

    private QueryResult<SingleFareValue> querySnapshot(
            FareDataSnapshot snapshot,
            StationId origin,
            StationId destination,
            LocalDate date,
            DiscountEntitlement discountEntitlement
    ) {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(snapshot))).querySingleFare(new SingleFareQuery(
                virtualTramStations.pricingStation(snapshot, origin),
                virtualTramStations.pricingStation(snapshot, destination),
                date,
                discountEntitlement,
                TravelcardContext.NONE
        ));
    }

    private static void addTransitions(
            QueryResult<SingleFareValue> resolvedResult,
            QueryResult<SingleFareValue> transitionResult,
            PublicSingleFareTransitionKind kind,
            LocalDate transitionDate,
            Map<String, List<PublicSingleFareTransition>> transitions
    ) {
        Map<String, Candidate<SingleFareValue>> transitionCandidates = candidatesById(transitionResult);
        for (Candidate<SingleFareValue> candidate : resolvedResult.candidates()) {
            String candidateId = candidate.qualificationMetadata().get("candidateId");
            Candidate<SingleFareValue> transitionCandidate = transitionCandidates.get(candidateId);
            if (transitionCandidate != null) {
                transitions.computeIfAbsent(candidateId, ignored -> new ArrayList<>())
                        .add(new PublicSingleFareTransition(kind, transitionDate, transitionCandidate.value()));
            }
        }
    }

    private static Map<String, Candidate<SingleFareValue>> candidatesById(QueryResult<SingleFareValue> result) {
        Map<String, Candidate<SingleFareValue>> candidates = new HashMap<>();
        for (Candidate<SingleFareValue> candidate : result.candidates()) {
            String candidateId = candidate.qualificationMetadata().get("candidateId");
            if (candidateId != null && !candidateId.isBlank()) {
                candidates.putIfAbsent(candidateId, candidate);
            }
        }
        return candidates;
    }

    private static Optional<FareDataSnapshot> previousSnapshot(List<FareDataSnapshot> snapshots, FareDataSnapshot current) {
        FareDataSnapshot previous = null;
        for (FareDataSnapshot snapshot : snapshots) {
            if (snapshot.equals(current)) {
                return Optional.ofNullable(previous);
            }
            previous = snapshot;
        }
        return Optional.empty();
    }
}
