package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.MinimumSingleFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.QueryResult;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TravelcardContext;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class OysterFareCalculator {
    Optional<SelectedFare> selectSingleFare(
            FareFinderCore fareFinder,
            JourneyState journey,
            StationId destination,
            LocalDate date,
            DiscountEntitlement discountEntitlement,
            TravelcardContext travelcardContext,
            PeakStatus peakStatus
    ) {
        QueryResult<SingleFareValue> result = fareFinder.querySingleFare(new SingleFareQuery(
                journey.origin(),
                destination,
                date,
                discountEntitlement,
                travelcardContext
        ));
        List<Candidate<SingleFareValue>> peakCandidates = result.candidates().stream()
                .filter(candidate -> candidate.value().fare(peakStatus).isPresent())
                .toList();
        if (peakCandidates.isEmpty()) {
            return Optional.empty();
        }

        Set<StationId> evidence = routeEvidence(journey);
        Optional<Candidate<SingleFareValue>> defaultCandidate = peakCandidates.stream()
                .filter(candidate -> "DEFAULT".equals(candidate.qualificationMetadata().get("routingType")))
                .min(singleFareCandidateComparator(peakStatus));
        List<Candidate<SingleFareValue>> conditionalCandidates = peakCandidates.stream()
                .filter(candidate -> !"DEFAULT".equals(candidate.qualificationMetadata().get("routingType")))
                .filter(candidate -> qualificationGroupsSatisfied(candidate, peakStatus, evidence))
                .filter(candidate -> routeEvidenceIsOnRoute(candidate, evidence))
                .toList();
        if (defaultCandidate.isEmpty()) {
            return conditionalCandidates.stream()
                    .min(singleFareCandidateComparator(peakStatus))
                    .map(candidate -> selectedFare(candidate, peakStatus));
        }

        Money defaultFare = defaultCandidate.get().value().fare(peakStatus).orElseThrow();
        List<Candidate<SingleFareValue>> higher = conditionalCandidates.stream()
                .filter(candidate -> candidate.value().fare(peakStatus).orElseThrow().compareTo(defaultFare) > 0)
                .toList();
        if (!higher.isEmpty()) {
            return higher.stream()
                    .min(singleFareCandidateComparator(peakStatus))
                    .map(candidate -> selectedFare(candidate, peakStatus));
        }

        return conditionalCandidates.stream()
                .filter(candidate -> candidate.value().fare(peakStatus).orElseThrow().compareTo(defaultFare) < 0)
                .min(singleFareCandidateComparator(peakStatus))
                .or(() -> defaultCandidate)
                .map(candidate -> selectedFare(candidate, peakStatus));
    }

    Optional<Candidate<Money>> minimumSingleFare(
            FareFinderCore fareFinder,
            StationId station,
            LocalDate date,
            DiscountEntitlement discountEntitlement,
            TravelcardContext travelcardContext,
            PeakStatus peakStatus
    ) {
        return selectByPeak(
                fareFinder.queryMinimumSingleFare(new MinimumSingleFareQuery(
                        station,
                        date,
                        discountEntitlement,
                        travelcardContext
                )),
                peakStatus
        );
    }

    Optional<SelectedFare> minimumSingleFareAsSelected(
            FareFinderCore fareFinder,
            StationId station,
            LocalDate date,
            DiscountEntitlement discountEntitlement,
            TravelcardContext travelcardContext,
            PeakStatus peakStatus
    ) {
        return minimumSingleFare(fareFinder, station, date, discountEntitlement, travelcardContext, peakStatus)
                .map(this::selectedFare);
    }

    private SelectedFare selectedFare(Candidate<Money> candidate) {
        return new SelectedFare(candidate.value(), runningMaximumZone(candidate),
                Boolean.parseBoolean(candidate.qualificationMetadata().get("outsideTravelcardCoverage")));
    }

    private SelectedFare selectedFare(Candidate<SingleFareValue> candidate, PeakStatus peakStatus) {
        String treatment = candidate.qualificationMetadata().getOrDefault(
                "travelcardTreatment." + peakStatus.name(),
                candidate.qualificationMetadata().getOrDefault("travelcardTreatment", "NONE")
        );
        return new SelectedFare(candidate.value().fare(peakStatus).orElseThrow(), runningMaximumZone(candidate),
                "ONE_EXTENSION".equals(treatment) || "MULTI_EXTENSION_MINIMUM".equals(treatment));
    }

    private Optional<Zone> runningMaximumZone(Candidate<?> candidate) {
        String zonesTraversed = candidate.qualificationMetadata().get("zonesTraversed");
        if (zonesTraversed != null) {
            return maximumZoneFromEncodedSet(zonesTraversed);
        }
        String zone = candidate.qualificationMetadata().get("zone");
        if (zone != null && !zone.isBlank()) {
            return Optional.of(new Zone(Integer.parseInt(zone)));
        }
        return Optional.empty();
    }

    private static Optional<Candidate<Money>> selectByPeak(QueryResult<Money> result, PeakStatus peakStatus) {
        return result.candidates().stream()
                .filter(candidate -> peakStatus.name().equals(candidate.qualificationMetadata().get("peakStatus")))
                .min(moneyCandidateComparator());
    }

    private static Comparator<Candidate<Money>> moneyCandidateComparator() {
        return Comparator
                .comparingLong((Candidate<Money> candidate) -> candidate.value().pence())
                .thenComparing(candidate -> candidate.qualificationMetadata().getOrDefault("candidateId", ""));
    }

    private static Comparator<Candidate<SingleFareValue>> singleFareCandidateComparator(PeakStatus peakStatus) {
        return Comparator
                .comparingLong((Candidate<SingleFareValue> candidate) -> candidate.value().fare(peakStatus).orElseThrow().pence())
                .thenComparing(candidate -> candidate.qualificationMetadata().getOrDefault("candidateId", ""));
    }

    private static Set<StationId> routeEvidence(JourneyState journey) {
        Set<StationId> evidence = new LinkedHashSet<>();
        for (RoutingTrace trace : journey.routingTraces()) {
            evidence.add(trace.demonstratedStation());
        }
        for (OsiHistoryEntry osiHistoryEntry : journey.osiHistory()) {
            evidence.addAll(osiHistoryEntry.demonstratedStations());
        }
        return Set.copyOf(evidence);
    }

    private static boolean qualificationGroupsSatisfied(
            Candidate<SingleFareValue> candidate,
            PeakStatus peakStatus,
            Set<StationId> evidence
    ) {
        List<Set<StationId>> groups = qualificationRequirementGroups(candidate, peakStatus);
        for (Set<StationId> group : groups) {
            if (group.stream().noneMatch(evidence::contains)) {
                return false;
            }
        }
        return true;
    }

    private static boolean routeEvidenceIsOnRoute(
            Candidate<SingleFareValue> candidate,
            Set<StationId> evidence
    ) {
        Set<StationId> enRouteStations = stationSet(
                candidate.qualificationMetadata().getOrDefault("enRouteStations", "[]")
        );
        return !enRouteStations.isEmpty() && enRouteStations.containsAll(evidence);
    }

    private static List<Set<StationId>> qualificationRequirementGroups(Candidate<SingleFareValue> candidate, PeakStatus peakStatus) {
        String encoded = candidate.qualificationMetadata().get("qualificationRequirementGroups." + peakStatus.name());
        if (encoded != null) {
            return stationGroups(encoded);
        }
        encoded = candidate.qualificationMetadata().get("qualificationRequirementGroups");
        if (encoded != null) {
            return stationGroups(encoded);
        }
        Set<StationId> legacy = stationSet(candidate.qualificationMetadata().getOrDefault("requiredStations", "[]"));
        return legacy.stream()
                .map(Set::of)
                .toList();
    }

    private static List<Set<StationId>> stationGroups(String encoded) {
        String trimmed = encoded == null ? "" : encoded.trim();
        if (trimmed.isEmpty() || "[]".equals(trimmed)) {
            return List.of();
        }
        return java.util.Arrays.stream(trimmed.split(";"))
                .map(OysterFareCalculator::stationSet)
                .filter(group -> !group.isEmpty())
                .toList();
    }

    private static Set<StationId> stationSet(String encoded) {
        String trimmed = encoded == null ? "" : encoded.trim();
        if (trimmed.length() < 2 || "[]".equals(trimmed)) {
            return Set.of();
        }
        String body = trimmed;
        if (body.startsWith("[") && body.endsWith("]")) {
            body = body.substring(1, body.length() - 1);
        }
        Set<StationId> result = new LinkedHashSet<>();
        for (String value : body.split(",")) {
            String station = value.trim();
            if (!station.isEmpty()) {
                result.add(new StationId(station));
            }
        }
        return Set.copyOf(result);
    }

    private static Optional<Zone> maximumZoneFromEncodedSet(String encoded) {
        String trimmed = encoded == null ? "" : encoded.trim();
        if (trimmed.length() < 2 || "[]".equals(trimmed)) {
            return Optional.empty();
        }
        String body = trimmed;
        if (body.startsWith("[") && body.endsWith("]")) {
            body = body.substring(1, body.length() - 1);
        }
        int maximum = 0;
        for (String value : body.split(",")) {
            String zone = value.trim();
            if (!zone.isEmpty()) {
                maximum = Math.max(maximum, Integer.parseInt(zone));
            }
        }
        return maximum == 0 ? Optional.empty() : Optional.of(new Zone(maximum));
    }
}

record SelectedFare(Money fare, Optional<Zone> runningMaximumZone, boolean outsideTravelcardCoverage) {
    SelectedFare {
        if (fare == null) {
            throw new IllegalArgumentException("selected fare must not be null");
        }
        runningMaximumZone = runningMaximumZone == null ? Optional.empty() : runningMaximumZone;
    }
}
