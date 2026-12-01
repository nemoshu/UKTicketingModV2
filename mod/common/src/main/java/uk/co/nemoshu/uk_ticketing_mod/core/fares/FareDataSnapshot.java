package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record FareDataSnapshot(
        int schemaVersion,
        String snapshotId,
        LocalDate validFrom,
        List<FareScaleDefinition> fareScales,
        List<Station> stations,
        List<StationGroup> stationGroups,
        TransportNetwork transportNetwork,
        List<FareScaleRule> fareScaleRules,
        List<FareTableEntry> fareTable,
        List<StationPairFare> stationPairFares,
        List<RouteDescription> routeDescriptions,
        List<FareRouteCandidate> fareRouteCandidates,
        List<RoutePricing> routePricing,
        List<AlternativeFare> alternativeFares,
        List<EntryCharge> entryCharges,
        List<NoEntryExitCharge> noEntryExitCharges,
        MaximumJourneyTimePolicy maximumJourneyTimePolicy,
        List<MaximumJourneyTimeOverride> maximumJourneyTimeOverrides,
        List<CapIdentityDefinition> capIdentities,
        List<CapLevelEntry> capLevels,
        List<BusTramFareEntry> busTramFares,
        long hopperWindowSeconds,
        List<TravelcardProduct> travelcardProducts,
        uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet tramEligibleTravelcardZones,
        Set<LocalDate> publicHolidays,
        FareDataIndex index
) {
    public FareDataSnapshot {
        if (schemaVersion != 1) {
            throw new SnapshotValidationException("unsupported fare data schema version: " + schemaVersion);
        }
        if (snapshotId == null || snapshotId.isBlank() || validFrom == null) {
            throw new IllegalArgumentException("fare data snapshot id and validFrom must be present");
        }
        fareScales = fareScales == null ? List.of() : List.copyOf(fareScales);
        stations = stations == null ? List.of() : List.copyOf(stations);
        stationGroups = stationGroups == null ? List.of() : List.copyOf(stationGroups);
        transportNetwork = transportNetwork == null ? TransportNetwork.EMPTY : transportNetwork;
        fareScaleRules = fareScaleRules == null ? List.of() : List.copyOf(fareScaleRules);
        fareTable = fareTable == null ? List.of() : List.copyOf(fareTable);
        stationPairFares = stationPairFares == null ? List.of() : List.copyOf(stationPairFares);
        routeDescriptions = routeDescriptions == null ? List.of() : List.copyOf(routeDescriptions);
        fareRouteCandidates = fareRouteCandidates == null ? List.of() : List.copyOf(fareRouteCandidates);
        routePricing = routePricing == null ? List.of() : List.copyOf(routePricing);
        alternativeFares = alternativeFares == null ? List.of() : List.copyOf(alternativeFares);
        entryCharges = entryCharges == null ? List.of() : List.copyOf(entryCharges);
        noEntryExitCharges = noEntryExitCharges == null ? List.of() : List.copyOf(noEntryExitCharges);
        maximumJourneyTimePolicy = maximumJourneyTimePolicy == null ? MaximumJourneyTimePolicy.defaultPolicy() : maximumJourneyTimePolicy;
        maximumJourneyTimeOverrides = maximumJourneyTimeOverrides == null ? List.of() : List.copyOf(maximumJourneyTimeOverrides);
        capIdentities = capIdentities == null ? List.of() : List.copyOf(capIdentities);
        capLevels = capLevels == null ? List.of() : List.copyOf(capLevels);
        busTramFares = busTramFares == null ? List.of() : List.copyOf(busTramFares);
        if (hopperWindowSeconds < 0) {
            throw new SnapshotValidationException("hopper window must not be negative");
        }
        travelcardProducts = travelcardProducts == null ? List.of() : List.copyOf(travelcardProducts);
        tramEligibleTravelcardZones = tramEligibleTravelcardZones == null ? uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet.empty() : tramEligibleTravelcardZones;
        publicHolidays = publicHolidays == null ? Set.of() : Set.copyOf(publicHolidays);
        if (index == null) {
            index = FareDataIndex.build(
                    fareScales,
                    stations,
                    stationGroups,
                    transportNetwork,
                    fareScaleRules,
                    fareTable,
                    stationPairFares,
                    routeDescriptions,
                    fareRouteCandidates,
                    routePricing,
                    alternativeFares,
                    entryCharges,
                    noEntryExitCharges,
                    maximumJourneyTimeOverrides,
                    capIdentities,
                    capLevels,
                    busTramFares,
                    publicHolidays
            );
        }
    }

    public String version() {
        return snapshotId;
    }
}
