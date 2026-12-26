package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Duration;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

public final class MaximumJourneyTimeCalculator {
    Map<TimeCategory, Duration> calculate(
            FareDataSnapshot snapshot,
            StationId origin,
            StationId destination,
            List<GeneratedRouteCandidate> routes
    ) {
        MaximumJourneyTimePolicy policy = snapshot.maximumJourneyTimePolicy();
        Map<TimeCategory, MaximumJourneyTimeOverride> overrides = overridesByCategory(snapshot.index(), origin, destination);

        boolean beyondZoneNine = routes.stream().anyMatch(route -> route.zonesTraversed().maxNumber() > 9);
        int maxChunks = 0;
        for (GeneratedRouteCandidate route : routes) {
            maxChunks = Math.max(maxChunks, chunkCount(route));
        }
        if (maxChunks == 0 && overrides.isEmpty()) {
            return Map.of();
        }
        if (snapshot.index().stationsById().get(origin).zones().zones().size() > 1) {
            maxChunks += policy.dualZonedStationExtraChunks();
        }
        if (snapshot.index().stationsById().get(destination).zones().zones().size() > 1) {
            maxChunks += policy.dualZonedStationExtraChunks();
        }
        for (MaximumJourneyTimeExtraChunks extraChunks : policy.extraChunks()) {
            if (extraChunks.origin().equals(origin) && extraChunks.destination().equals(destination)) {
                maxChunks += extraChunks.chunks();
            }
        }

        Map<TimeCategory, Duration> result = new EnumMap<>(TimeCategory.class);
        if (!omitsDerivedBeyondZoneNineValues(policy, beyondZoneNine)) {
            result.putAll(durationsForChunks(policy, maxChunks));
        }
        for (MaximumJourneyTimeOverride override : overrides.values()) {
            result.put(override.timeCategory(), override.duration());
        }
        return result;
    }

    Map<TimeCategory, Duration> calculateExplicit(
            FareDataSnapshot snapshot,
            StationId origin,
            StationId destination,
            List<FareRouteCandidate> routes
    ) {
        MaximumJourneyTimePolicy policy = snapshot.maximumJourneyTimePolicy();
        Map<TimeCategory, MaximumJourneyTimeOverride> pairOverrides = overridesByCategory(snapshot.index(), origin, destination);
        if (routes.isEmpty() && pairOverrides.isEmpty()) {
            return Map.of();
        }

        int extraChunks = commonExtraChunks(snapshot, origin, destination);
        Map<TimeCategory, Duration> result = new EnumMap<>(TimeCategory.class);
        EnumSet<TimeCategory> incomplete = EnumSet.noneOf(TimeCategory.class);
        for (FareRouteCandidate route : routes) {
            boolean beyondZoneNine = route.zones().maxNumber() > 9;
            Map<TimeCategory, Duration> generatedDurations = Map.of();
            for (TimeCategory timeCategory : TimeCategory.values()) {
                if (pairOverrides.containsKey(timeCategory)) {
                    continue;
                }
                Duration duration = route.mjtOverrideByTimeCategory().get(timeCategory);
                if (duration == null) {
                    if (omitsDerivedBeyondZoneNineValues(policy, beyondZoneNine)) {
                        incomplete.add(timeCategory);
                        continue;
                    }
                    if (generatedDurations.isEmpty()) {
                        generatedDurations = durationsForChunks(policy, chunkCount(route) + extraChunks);
                    }
                    duration = generatedDurations.get(timeCategory);
                }
                result.merge(timeCategory, duration, MaximumJourneyTimeCalculator::longer);
            }
        }
        // A maximum over only the covered routes can close a valid journey too early.
        result.keySet().removeAll(incomplete);
        for (MaximumJourneyTimeOverride override : pairOverrides.values()) {
            result.put(override.timeCategory(), override.duration());
        }
        return result;
    }

    private static boolean omitsDerivedBeyondZoneNineValues(MaximumJourneyTimePolicy policy, boolean beyondZoneNine) {
        return beyondZoneNine && "EXPLICIT_OVERRIDE_REQUIRED".equals(policy.beyondZoneNineStrategy());
    }

    private static int chunkCount(GeneratedRouteCandidate route) {
        return route.zoneSequence().isEmpty() ? route.zonesTraversed().zones().size() : route.zoneSequence().size();
    }

    private static int chunkCount(FareRouteCandidate route) {
        return route.zoneSequence().isEmpty() ? route.zones().zones().size() : route.zoneSequence().size();
    }

    private static int commonExtraChunks(FareDataSnapshot snapshot, StationId origin, StationId destination) {
        MaximumJourneyTimePolicy policy = snapshot.maximumJourneyTimePolicy();
        int result = 0;
        if (snapshot.index().stationsById().get(origin).zones().zones().size() > 1) {
            result += policy.dualZonedStationExtraChunks();
        }
        if (snapshot.index().stationsById().get(destination).zones().zones().size() > 1) {
            result += policy.dualZonedStationExtraChunks();
        }
        for (MaximumJourneyTimeExtraChunks extraChunks : policy.extraChunks()) {
            if (extraChunks.origin().equals(origin) && extraChunks.destination().equals(destination)) {
                result += extraChunks.chunks();
            }
        }
        return result;
    }

    private static Map<TimeCategory, Duration> durationsForChunks(MaximumJourneyTimePolicy policy, int chunks) {
        long baseSeconds = Math.max(
                policy.minimumAllowanceSeconds(),
                chunks * policy.baseChunkSeconds() + policy.weekdayDaytimeBaseExtraSeconds()
        );
        Map<TimeCategory, Duration> result = new EnumMap<>(TimeCategory.class);
        result.put(TimeCategory.WEEKDAY_DAYTIME, Duration.ofSeconds(baseSeconds));
        result.put(TimeCategory.WEEKDAY_EVENING_SATURDAY, Duration.ofSeconds(roundUp(
                Math.round(baseSeconds * policy.weekdayEveningSaturdayMultiplier()),
                policy.roundUpToSeconds()
        )));
        result.put(TimeCategory.SUNDAY_PUBLIC_HOLIDAY, Duration.ofSeconds(roundUp(
                Math.round(baseSeconds * policy.sundayPublicHolidayMultiplier()),
                policy.roundUpToSeconds()
        )));
        return result;
    }

    private static Duration longer(Duration first, Duration second) {
        return first.compareTo(second) >= 0 ? first : second;
    }

    private static long roundUp(long value, long quantum) {
        long remainder = value % quantum;
        return remainder == 0 ? value : value + quantum - remainder;
    }

    private static Map<TimeCategory, MaximumJourneyTimeOverride> overridesByCategory(
            FareDataIndex index,
            StationId origin,
            StationId destination
    ) {
        Map<TimeCategory, MaximumJourneyTimeOverride> result = new EnumMap<>(TimeCategory.class);
        for (MaximumJourneyTimeOverride override : index.maximumJourneyTimeOverridesByPair().getOrDefault(
                FareDataIndex.pairKey(origin, destination),
                List.of()
        )) {
            result.put(override.timeCategory(), override);
        }
        return result;
    }
}
