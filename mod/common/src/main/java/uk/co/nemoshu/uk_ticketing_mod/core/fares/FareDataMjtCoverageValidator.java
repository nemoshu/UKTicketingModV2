package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

final class FareDataMjtCoverageValidator {
    private FareDataMjtCoverageValidator() {
    }

    static void validateAlternativeEnRouteCoverage(FareDataSnapshot snapshot) {
        MaximumJourneyTimeCalculator calculator = new MaximumJourneyTimeCalculator();
        RouteGenerator routeGenerator = new RouteGenerator();
        for (FareRouteCandidate candidate : snapshot.fareRouteCandidates()) {
            if (candidate.routingType() != RoutingType.ALTERNATIVE) {
                continue;
            }
            for (StationId station : candidate.enRouteStations().stream()
                    .filter(station -> !station.equals(candidate.origin()))
                    .sorted(Comparator.comparing(StationId::value))
                    .toList()) {
                Map<TimeCategory, Duration> durations = durations(
                        snapshot,
                        calculator,
                        routeGenerator,
                        candidate.origin(),
                        station
                );
                List<String> missingCategories = new ArrayList<>();
                for (TimeCategory category : TimeCategory.values()) {
                    if (!durations.containsKey(category)) {
                        missingCategories.add(category.name());
                    }
                }
                if (!missingCategories.isEmpty()) {
                    throw new SnapshotValidationException(
                            "alternative route candidate " + candidate.id()
                                    + " lacks maximum journey time coverage from "
                                    + candidate.origin().value() + " to " + station.value()
                                    + " for " + String.join(", ", missingCategories)
                    );
                }
            }
        }
    }

    private static Map<TimeCategory, Duration> durations(
            FareDataSnapshot snapshot,
            MaximumJourneyTimeCalculator calculator,
            RouteGenerator routeGenerator,
            StationId origin,
            StationId destination
    ) {
        List<FareRouteCandidate> explicitCandidates = snapshot.index().fareRouteCandidatesByPair().getOrDefault(
                new FareRoutePairKey(origin, destination),
                List.of()
        );
        if (!explicitCandidates.isEmpty()) {
            return calculator.calculateExplicit(snapshot, origin, destination, explicitCandidates);
        }
        return calculator.calculate(
                snapshot,
                origin,
                destination,
                routeGenerator.generate(snapshot, origin, destination)
        );
    }
}
