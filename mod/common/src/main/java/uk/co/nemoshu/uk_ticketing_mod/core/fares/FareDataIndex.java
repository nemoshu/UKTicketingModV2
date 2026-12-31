package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FareScaleId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FareDataIndex {
    private final Map<FareScaleId, FareScaleDefinition> fareScalesById;
    private final Map<StationId, Station> stationsById;
    private final Map<StationGroupId, StationGroup> stationGroupsById;
    private final Map<FareTableKey, Money> fareTableByKey;
    private final Map<StationPairFareKey, Money> stationPairFaresByKey;
    private final Map<RouteId, RouteDescription> routeDescriptionsById;
    private final Map<FareRoutePairKey, List<FareRouteCandidate>> fareRouteCandidatesByPair;
    private final Map<String, FareRouteCandidate> fareRouteCandidatesById;
    private final Map<RouteId, List<FareRouteCandidate>> fareRouteCandidatesByRouteId;
    private final Map<RoutePricingKey, RoutePricing> routePricingByKey;
    private final Map<AlternativeFareKey, Money> alternativeFaresByKey;
    private final List<AlternativeFare> alternativeFares;
    private final Map<EntryChargeKey, Money> entryChargesByKey;
    private final Map<EntryChargeKey, Money> entryThresholdsByKey;
    private final Map<EntryChargeKey, Money> noEntryExitChargesByKey;
    private final Map<EntryChargeKey, Money> noEntryExitThresholdsByKey;
    private final Map<FareRoutePairKey, List<MaximumJourneyTimeOverride>> maximumJourneyTimeOverridesByPair;
    private final Map<CapIdentity, CapIdentityDefinition> capIdentitiesById;
    private final Map<CapLevelKey, Money> capLevelsByKey;
    private final Map<BusTramFareKey, Money> busTramFaresByKey;
    private final Map<NetworkNodeId, NetworkNode> networkNodesById;
    private final Map<NetworkNodeId, List<ServiceEdge>> serviceEdgesByNode;
    private final Map<NetworkNodeId, List<TransferEdge>> transferEdgesByNode;
    private final Map<StationId, List<OsiLink>> osiLinksByStation;
    private final Map<String, List<PinkReaderLocation>> pinkReadersByTransferEdge;
    private final List<FareScaleRule> fareScaleRulesByPriority;
    private final Set<LocalDate> publicHolidays;

    private FareDataIndex(
            Map<FareScaleId, FareScaleDefinition> fareScalesById,
            Map<StationId, Station> stationsById,
            Map<StationGroupId, StationGroup> stationGroupsById,
            Map<FareTableKey, Money> fareTableByKey,
            Map<StationPairFareKey, Money> stationPairFaresByKey,
            Map<RouteId, RouteDescription> routeDescriptionsById,
            Map<FareRoutePairKey, List<FareRouteCandidate>> fareRouteCandidatesByPair,
            Map<String, FareRouteCandidate> fareRouteCandidatesById,
            Map<RouteId, List<FareRouteCandidate>> fareRouteCandidatesByRouteId,
            Map<RoutePricingKey, RoutePricing> routePricingByKey,
            Map<AlternativeFareKey, Money> alternativeFaresByKey,
            List<AlternativeFare> alternativeFares,
            Map<EntryChargeKey, Money> entryChargesByKey,
            Map<EntryChargeKey, Money> entryThresholdsByKey,
            Map<EntryChargeKey, Money> noEntryExitChargesByKey,
            Map<EntryChargeKey, Money> noEntryExitThresholdsByKey,
            Map<FareRoutePairKey, List<MaximumJourneyTimeOverride>> maximumJourneyTimeOverridesByPair,
            Map<CapIdentity, CapIdentityDefinition> capIdentitiesById,
            Map<CapLevelKey, Money> capLevelsByKey,
            Map<BusTramFareKey, Money> busTramFaresByKey,
            Map<NetworkNodeId, NetworkNode> networkNodesById,
            Map<NetworkNodeId, List<ServiceEdge>> serviceEdgesByNode,
            Map<NetworkNodeId, List<TransferEdge>> transferEdgesByNode,
            Map<StationId, List<OsiLink>> osiLinksByStation,
            Map<String, List<PinkReaderLocation>> pinkReadersByTransferEdge,
            List<FareScaleRule> fareScaleRulesByPriority,
            Set<LocalDate> publicHolidays
    ) {
        this.fareScalesById = Map.copyOf(fareScalesById);
        this.stationsById = Map.copyOf(stationsById);
        this.stationGroupsById = Map.copyOf(stationGroupsById);
        this.fareTableByKey = Map.copyOf(fareTableByKey);
        this.stationPairFaresByKey = Map.copyOf(stationPairFaresByKey);
        this.routeDescriptionsById = Map.copyOf(routeDescriptionsById);
        this.fareRouteCandidatesByPair = copyListMap(fareRouteCandidatesByPair);
        this.fareRouteCandidatesById = Map.copyOf(fareRouteCandidatesById);
        this.fareRouteCandidatesByRouteId = copyListMap(fareRouteCandidatesByRouteId);
        this.routePricingByKey = Map.copyOf(routePricingByKey);
        this.alternativeFaresByKey = Map.copyOf(alternativeFaresByKey);
        this.alternativeFares = List.copyOf(alternativeFares);
        this.entryChargesByKey = Map.copyOf(entryChargesByKey);
        this.entryThresholdsByKey = Map.copyOf(entryThresholdsByKey);
        this.noEntryExitChargesByKey = Map.copyOf(noEntryExitChargesByKey);
        this.noEntryExitThresholdsByKey = Map.copyOf(noEntryExitThresholdsByKey);
        this.maximumJourneyTimeOverridesByPair = copyListMap(maximumJourneyTimeOverridesByPair);
        this.capIdentitiesById = Map.copyOf(capIdentitiesById);
        this.capLevelsByKey = Map.copyOf(capLevelsByKey);
        this.busTramFaresByKey = Map.copyOf(busTramFaresByKey);
        this.networkNodesById = Map.copyOf(networkNodesById);
        this.serviceEdgesByNode = copyListMap(serviceEdgesByNode);
        this.transferEdgesByNode = copyListMap(transferEdgesByNode);
        this.osiLinksByStation = copyListMap(osiLinksByStation);
        this.pinkReadersByTransferEdge = copyListMap(pinkReadersByTransferEdge);
        this.fareScaleRulesByPriority = List.copyOf(fareScaleRulesByPriority);
        this.publicHolidays = Set.copyOf(publicHolidays);
    }

    static FareDataIndex build(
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
            List<MaximumJourneyTimeOverride> maximumJourneyTimeOverrides,
            List<CapIdentityDefinition> capIdentities,
            List<CapLevelEntry> capLevels,
            List<BusTramFareEntry> busTramFares,
            Set<LocalDate> publicHolidays
    ) {
        Map<FareScaleId, FareScaleDefinition> fareScalesById = uniqueMap(fareScales, FareScaleDefinition::id, "fare scale");
        Map<StationId, Station> stationsById = uniqueMap(stations, Station::stationId, "station");
        Map<StationGroupId, StationGroup> stationGroupsById = uniqueMap(stationGroups, StationGroup::id, "station group");
        validateStationGroups(stationGroups, stationsById);

        Map<NetworkNodeId, NetworkNode> networkNodesById = uniqueMap(transportNetwork.nodes(), NetworkNode::id, "network node");
        validateTransportNetwork(transportNetwork, networkNodesById, stationsById);
        validateOsiDemonstrationEligibility(transportNetwork, networkNodesById);

        Map<FareTableKey, Money> fareTableByKey = new LinkedHashMap<>();
        for (FareTableEntry entry : fareTable) {
            requireKnownFareScale(entry.fareScale(), fareScalesById);
            putUnique(fareTableByKey, new FareTableKey(entry.zones(), entry.fareScale(), entry.discount(), entry.peakStatus()), entry.amount(), "fare table key");
        }

        Map<StationPairFareKey, Money> stationPairFaresByKey = new LinkedHashMap<>();
        for (StationPairFare fare : stationPairFares) {
            requireKnownStation(fare.origin(), stationsById);
            requireKnownStation(fare.destination(), stationsById);
            putUnique(stationPairFaresByKey, new StationPairFareKey(fare.origin(), fare.destination(), fare.discount(), fare.peakStatus()), fare.amount(), "station-pair fare key");
        }

        List<FareScaleRule> fareScaleRulesByPriority = new ArrayList<>(fareScaleRules);
        for (FareScaleRule rule : fareScaleRulesByPriority) {
            requireKnownFareScale(rule.fareScale(), fareScalesById);
        }
        fareScaleRulesByPriority.sort(Comparator.comparingInt(FareScaleRule::priority).thenComparing(FareScaleRule::id));

        Map<RouteId, RouteDescription> routeDescriptionsById = uniqueMap(routeDescriptions, RouteDescription::routeId, "route description");
        RouteCandidateIndexes routeCandidateIndexes = indexFareRouteCandidates(
                fareRouteCandidates,
                routeDescriptionsById,
                stationsById,
                fareScalesById
        );
        Map<RoutePricingKey, RoutePricing> routePricingByKey = indexRoutePricing(
                routePricing,
                routeCandidateIndexes.byId(),
                fareScalesById,
                fareTableByKey
        );
        validatePinkReaderFareCeiling(
                routeCandidateIndexes.byPair(),
                routePricingByKey,
                fareTableByKey,
                fareScaleRulesByPriority
        );

        Map<AlternativeFareKey, Money> alternativeFaresByKey = new LinkedHashMap<>();
        for (AlternativeFare fare : alternativeFares) {
            requireKnownStation(fare.origin(), stationsById);
            requireKnownStation(fare.destination(), stationsById);
            for (StationId requiredStation : fare.requiredStations()) {
                requireKnownStation(requiredStation, stationsById);
            }
            putUnique(
                    alternativeFaresByKey,
                    new AlternativeFareKey(fare.origin(), fare.destination(), fare.requiredStations(), fare.discount(), fare.peakStatus()),
                    fare.amount(),
                    "alternative fare key"
            );
        }

        Map<EntryChargeKey, Money> entryChargesByKey = new LinkedHashMap<>();
        Map<EntryChargeKey, Money> entryThresholdsByKey = new LinkedHashMap<>();
        for (EntryCharge charge : entryCharges) {
            requireKnownStation(charge.station(), stationsById);
            EntryChargeKey key = new EntryChargeKey(charge.station(), charge.discount(), charge.peakStatus());
            putUnique(entryChargesByKey, key, charge.charge(), "entry charge key");
            putUnique(entryThresholdsByKey, key, charge.threshold(), "entry threshold key");
        }

        Map<EntryChargeKey, Money> noEntryExitChargesByKey = new LinkedHashMap<>();
        Map<EntryChargeKey, Money> noEntryExitThresholdsByKey = new LinkedHashMap<>();
        for (NoEntryExitCharge charge : noEntryExitCharges) {
            requireKnownStation(charge.station(), stationsById);
            EntryChargeKey key = new EntryChargeKey(charge.station(), charge.discount(), charge.peakStatus());
            putUnique(noEntryExitChargesByKey, key, charge.charge(), "no-entry exit charge key");
            putUnique(noEntryExitThresholdsByKey, key, charge.threshold(), "no-entry exit threshold key");
        }

        validateExplicitCandidateFareScaleResolution(fareRouteCandidates, fareScaleRulesByPriority);

        Map<FareRoutePairKey, List<MaximumJourneyTimeOverride>> maximumJourneyTimeOverridesByPair = new HashMap<>();
        Set<OverrideKey> maximumJourneyTimeOverrideKeys = new HashSet<>();
        for (MaximumJourneyTimeOverride override : maximumJourneyTimeOverrides) {
            requireKnownStation(override.origin(), stationsById);
            requireKnownStation(override.destination(), stationsById);
            var key = new FareRoutePairKey(override.origin(), override.destination());
            var fullKey = new OverrideKey(key, override.timeCategory());
            if (!maximumJourneyTimeOverrideKeys.add(fullKey)) {
                throw new SnapshotValidationException("duplicate maximum journey time override key: " + fullKey);
            }
            maximumJourneyTimeOverridesByPair.computeIfAbsent(key, unused -> new ArrayList<>()).add(override);
        }

        Map<CapIdentity, CapIdentityDefinition> capIdentitiesById = uniqueMap(capIdentities, CapIdentityDefinition::id, "cap identity");
        validateCapIdentities(capIdentities, stationsById, stationGroupsById);
        Map<CapLevelKey, Money> capLevelsByKey = new LinkedHashMap<>();
        for (CapLevelEntry level : capLevels) {
            CapIdentityDefinition definition = capIdentitiesById.get(level.capIdentity());
            if (definition == null) {
                throw new SnapshotValidationException("cap level references unknown cap identity: " + level.capIdentity().value());
            }
            if (definition.zonal() && level.zones().isEmpty()) {
                throw new SnapshotValidationException("zonal cap level must contain zones");
            }
            if (!definition.zonal() && !level.zones().isEmpty()) {
                throw new SnapshotValidationException("non-zonal cap level must use an empty zone set");
            }
            putUnique(capLevelsByKey, new CapLevelKey(level.capIdentity(), level.zones(), level.discount()), level.amount(), "cap level key");
        }

        Map<BusTramFareKey, Money> busTramFaresByKey = new LinkedHashMap<>();
        for (BusTramFareEntry entry : busTramFares) {
            putUnique(busTramFaresByKey, new BusTramFareKey(entry.mode(), entry.discount()), entry.amount(), "bus/tram fare key");
        }

        return new FareDataIndex(
                fareScalesById,
                stationsById,
                stationGroupsById,
                fareTableByKey,
                stationPairFaresByKey,
                routeDescriptionsById,
                routeCandidateIndexes.byPair(),
                routeCandidateIndexes.byId(),
                routeCandidateIndexes.byRouteId(),
                routePricingByKey,
                alternativeFaresByKey,
                alternativeFares,
                entryChargesByKey,
                entryThresholdsByKey,
                noEntryExitChargesByKey,
                noEntryExitThresholdsByKey,
                maximumJourneyTimeOverridesByPair,
                capIdentitiesById,
                capLevelsByKey,
                busTramFaresByKey,
                networkNodesById,
                indexServiceEdges(transportNetwork),
                indexTransferEdges(transportNetwork),
                indexOsiLinks(transportNetwork),
                indexPinkReaders(transportNetwork),
                fareScaleRulesByPriority,
                publicHolidays
        );
    }

    public Map<FareScaleId, FareScaleDefinition> fareScalesById() {
        return fareScalesById;
    }

    public Map<StationId, Station> stationsById() {
        return stationsById;
    }

    Map<StationGroupId, StationGroup> stationGroupsById() {
        return stationGroupsById;
    }

    Map<FareTableKey, Money> fareTableByKey() {
        return fareTableByKey;
    }

    Map<StationPairFareKey, Money> stationPairFaresByKey() {
        return stationPairFaresByKey;
    }

    Map<RouteId, RouteDescription> routeDescriptionsById() {
        return routeDescriptionsById;
    }

    Map<FareRoutePairKey, List<FareRouteCandidate>> fareRouteCandidatesByPair() {
        return fareRouteCandidatesByPair;
    }

    Map<String, FareRouteCandidate> fareRouteCandidatesById() {
        return fareRouteCandidatesById;
    }

    Map<RouteId, List<FareRouteCandidate>> fareRouteCandidatesByRouteId() {
        return fareRouteCandidatesByRouteId;
    }

    Map<RoutePricingKey, RoutePricing> routePricingByKey() {
        return routePricingByKey;
    }

    List<AlternativeFare> alternativeFares() {
        return alternativeFares;
    }

    Map<EntryChargeKey, Money> entryChargesByKey() {
        return entryChargesByKey;
    }

    Map<EntryChargeKey, Money> entryThresholdsByKey() {
        return entryThresholdsByKey;
    }

    Map<EntryChargeKey, Money> noEntryExitChargesByKey() {
        return noEntryExitChargesByKey;
    }

    Map<EntryChargeKey, Money> noEntryExitThresholdsByKey() {
        return noEntryExitThresholdsByKey;
    }

    Map<FareRoutePairKey, List<MaximumJourneyTimeOverride>> maximumJourneyTimeOverridesByPair() {
        return maximumJourneyTimeOverridesByPair;
    }

    Map<CapIdentity, CapIdentityDefinition> capIdentitiesById() {
        return capIdentitiesById;
    }

    Map<CapLevelKey, Money> capLevelsByKey() {
        return capLevelsByKey;
    }

    Map<BusTramFareKey, Money> busTramFaresByKey() {
        return busTramFaresByKey;
    }

    Map<NetworkNodeId, NetworkNode> networkNodesById() {
        return networkNodesById;
    }

    Map<NetworkNodeId, List<ServiceEdge>> serviceEdgesByNode() {
        return serviceEdgesByNode;
    }

    Map<NetworkNodeId, List<TransferEdge>> transferEdgesByNode() {
        return transferEdgesByNode;
    }

    Map<StationId, List<OsiLink>> osiLinksByStation() {
        return osiLinksByStation;
    }

    Map<String, List<PinkReaderLocation>> pinkReadersByTransferEdge() {
        return pinkReadersByTransferEdge;
    }

    List<FareScaleRule> fareScaleRulesByPriority() {
        return fareScaleRulesByPriority;
    }

    Set<LocalDate> publicHolidays() {
        return publicHolidays;
    }

    private record OverrideKey(FareRoutePairKey pair, TimeCategory category) {
    }

    private static <K, V> Map<K, V> uniqueMap(List<V> values, java.util.function.Function<V, K> keyExtractor, String label) {
        Map<K, V> result = new LinkedHashMap<>();
        for (V value : values) {
            putUnique(result, keyExtractor.apply(value), value, label);
        }
        return result;
    }

    private static <K, V> void putUnique(Map<K, V> map, K key, V value, String label) {
        if (key == null) {
            throw new SnapshotValidationException(label + " key must not be null");
        }
        if (map.putIfAbsent(key, value) != null) {
            throw new SnapshotValidationException("duplicate " + label + ": " + key);
        }
    }

    private static void requireKnownStation(StationId stationId, Map<StationId, Station> stationsById) {
        if (!stationsById.containsKey(stationId)) {
            throw new SnapshotValidationException("unknown station: " + stationId.value());
        }
    }

    private static void requireKnownFareScale(FareScaleId fareScaleId, Map<FareScaleId, FareScaleDefinition> fareScalesById) {
        if (!fareScalesById.containsKey(fareScaleId)) {
            throw new SnapshotValidationException("unknown fare scale: " + fareScaleId.value());
        }
    }

    private static void validateExplicitCandidateFareScaleResolution(
            List<FareRouteCandidate> candidates,
            List<FareScaleRule> fareScaleRulesByPriority
    ) {
        for (FareRouteCandidate candidate : candidates) {
            if (candidate.fareScale() != null) {
                continue;
            }
            FareScaleResolver.resolveRules(
                    fareScaleRulesByPriority,
                    candidate.tariffAttributes(),
                    "candidate " + candidate.id() + " (" + candidate.pathSignature() + ")"
            );
        }
    }

    private static RouteCandidateIndexes indexFareRouteCandidates(
            List<FareRouteCandidate> candidates,
            Map<RouteId, RouteDescription> routeDescriptionsById,
            Map<StationId, Station> stationsById,
            Map<FareScaleId, FareScaleDefinition> fareScalesById
    ) {
        Map<FareRoutePairKey, List<FareRouteCandidate>> byPair = new LinkedHashMap<>();
        Map<String, FareRouteCandidate> byId = new LinkedHashMap<>();
        Map<RouteId, List<FareRouteCandidate>> byRouteId = new LinkedHashMap<>();
        for (FareRouteCandidate candidate : candidates) {
            requireKnownStation(candidate.origin(), stationsById);
            requireKnownStation(candidate.destination(), stationsById);
            if (!routeDescriptionsById.isEmpty() && !routeDescriptionsById.containsKey(candidate.routeId())) {
                throw new SnapshotValidationException("fare route candidate references unknown route id: " + candidate.routeId().value());
            }
            if (candidate.fareScale() != null) {
                requireKnownFareScale(candidate.fareScale(), fareScalesById);
            }
            for (RouteEvidenceRequirementGroup group : candidate.evidenceRequirementGroups()) {
                for (RouteEvidenceRequirement requirement : group.requirements()) {
                    requireKnownStation(requirement.station(), stationsById);
                }
            }
            putUnique(byId, candidate.id(), candidate, "fare route candidate id");
            byPair.computeIfAbsent(new FareRoutePairKey(candidate.origin(), candidate.destination()), unused -> new ArrayList<>()).add(candidate);
            byRouteId.computeIfAbsent(candidate.routeId(), unused -> new ArrayList<>()).add(candidate);
        }
        validateSingleDefaultCandidateByPair(byPair);
        return new RouteCandidateIndexes(byPair, byId, byRouteId);
    }

    private static void validateSingleDefaultCandidateByPair(Map<FareRoutePairKey, List<FareRouteCandidate>> byPair) {
        for (Map.Entry<FareRoutePairKey, List<FareRouteCandidate>> entry : byPair.entrySet()) {
            long defaultCount = entry.getValue().stream()
                    .filter(candidate -> candidate.routingType() == RoutingType.DEFAULT)
                    .count();
            if (defaultCount != 1) {
                FareRoutePairKey pair = entry.getKey();
                throw new SnapshotValidationException(
                        "explicit fare route candidates require exactly one default for pair: "
                                + pair.origin().value() + "->" + pair.destination().value()
                );
            }
        }
    }

    private static Map<RoutePricingKey, RoutePricing> indexRoutePricing(
            List<RoutePricing> routePricing,
            Map<String, FareRouteCandidate> candidatesById,
            Map<FareScaleId, FareScaleDefinition> fareScalesById,
            Map<FareTableKey, Money> fareTableByKey
    ) {
        Map<RoutePricingKey, RoutePricing> result = new LinkedHashMap<>();
        for (RoutePricing pricing : routePricing) {
            FareRouteCandidate candidate = candidatesById.get(pricing.candidateId());
            if (candidate == null) {
                throw new SnapshotValidationException("route pricing references unknown candidate: " + pricing.candidateId());
            }
            if (pricing.fareScale() != null) {
                requireKnownFareScale(pricing.fareScale(), fareScalesById);
            }
            if (pricing.pricingType() == RoutePricingType.FARE_TABLE_REFERENCE && pricing.fareTableEntryId().isBlank()) {
                FareTableKey fareTableKey = new FareTableKey(pricing.zones(), pricing.fareScale(), pricing.discount(), pricing.peakStatus());
                if (!fareTableByKey.containsKey(fareTableKey)) {
                    throw new SnapshotValidationException("route pricing references missing fare table key for candidate: " + pricing.candidateId());
                }
            }
            putUnique(
                    result,
                    new RoutePricingKey(pricing.candidateId(), pricing.discount(), pricing.peakStatus()),
                    pricing,
                    "route pricing key"
            );
        }
        return result;
    }

    private static void validatePinkReaderFareCeiling(
            Map<FareRoutePairKey, List<FareRouteCandidate>> candidatesByPair,
            Map<RoutePricingKey, RoutePricing> routePricingByKey,
            Map<FareTableKey, Money> fareTableByKey,
            List<FareScaleRule> fareScaleRulesByPriority
    ) {
        for (List<FareRouteCandidate> candidates : candidatesByPair.values()) {
            FareRouteCandidate defaultCandidate = candidates.stream()
                    .filter(candidate -> candidate.routingType() == RoutingType.DEFAULT)
                    .findFirst()
                    .orElseThrow();
            for (FareRouteCandidate candidate : candidates) {
                if (candidate.routingType() != RoutingType.ALTERNATIVE || !isPinkDemonstrable(candidate)) {
                    continue;
                }
                for (Map.Entry<RoutePricingKey, RoutePricing> entry : routePricingByKey.entrySet()) {
                    RoutePricingKey key = entry.getKey();
                    if (!key.candidateId().equals(candidate.id())) {
                        continue;
                    }
                    Money alternativeFare = configuredRouteFare(
                            candidate, key.discount(), key.peakStatus(), routePricingByKey, fareTableByKey,
                            fareScaleRulesByPriority
                    );
                    Money defaultFare = configuredRouteFare(
                            defaultCandidate, key.discount(), key.peakStatus(), routePricingByKey, fareTableByKey,
                            fareScaleRulesByPriority
                    );
                    if (defaultFare == null || alternativeFare.compareTo(defaultFare) > 0) {
                        throw new SnapshotValidationException(
                                "pink-demonstrable route candidate " + candidate.id()
                                        + " exceeds or lacks the default fare for " + key.discount().value()
                                        + " " + key.peakStatus()
                        );
                    }
                }
            }
        }
    }

    private static boolean isPinkDemonstrable(FareRouteCandidate candidate) {
        return candidate.evidenceRequirementGroups().stream()
                .flatMap(group -> group.requirements().stream())
                .anyMatch(requirement -> requirement.required()
                        && requirement.methods().contains(RouteEvidenceMethod.PINK_READER));
    }

    private static Money configuredRouteFare(
            FareRouteCandidate candidate,
            DiscountEntitlement discount,
            PeakStatus peakStatus,
            Map<RoutePricingKey, RoutePricing> routePricingByKey,
            Map<FareTableKey, Money> fareTableByKey,
            List<FareScaleRule> fareScaleRulesByPriority
    ) {
        RoutePricing pricing = routePricingByKey.get(new RoutePricingKey(candidate.id(), discount, peakStatus));
        if (pricing != null) {
            if (pricing.pricingType() == RoutePricingType.FIXED_AMOUNT_OVERRIDE) {
                return pricing.amount();
            }
            return fareTableByKey.get(new FareTableKey(
                    pricing.zones(), pricing.fareScale(), discount, peakStatus
            ));
        }
        FareScaleId fareScale = candidate.fareScale();
        if (fareScale == null) {
            fareScale = FareScaleResolver.resolveRules(
                    fareScaleRulesByPriority,
                    candidate.tariffAttributes(),
                    candidate.pathSignature()
            ).fareScale();
        }
        return fareTableByKey.get(new FareTableKey(candidate.zones(), fareScale, discount, peakStatus));
    }

    private static void validateStationGroups(List<StationGroup> stationGroups, Map<StationId, Station> stationsById) {
        for (StationGroup group : stationGroups) {
            for (StationId station : group.stations()) {
                requireKnownStation(station, stationsById);
            }
        }
    }

    private static void validateTransportNetwork(
            TransportNetwork network,
            Map<NetworkNodeId, NetworkNode> networkNodesById,
            Map<StationId, Station> stationsById
    ) {
        Set<String> serviceEdgeIds = new HashSet<>();
        for (NetworkNode node : network.nodes()) {
            requireKnownStation(node.station(), stationsById);
        }
        for (ServiceEdge edge : network.serviceEdges()) {
            if (!serviceEdgeIds.add(edge.id())) {
                throw new SnapshotValidationException("duplicate service edge id: " + edge.id());
            }
            requireKnownNode(edge.fromNode(), networkNodesById);
            requireKnownNode(edge.toNode(), networkNodesById);
        }
        Set<String> transferEdgeIds = new HashSet<>();
        for (TransferEdge edge : network.transferEdges()) {
            if (!transferEdgeIds.add(edge.id())) {
                throw new SnapshotValidationException("duplicate transfer edge id: " + edge.id());
            }
            requireKnownNode(edge.fromNode(), networkNodesById);
            requireKnownNode(edge.toNode(), networkNodesById);
        }
        for (OsiLink link : network.osiLinks()) {
            requireKnownStation(link.fromStation(), stationsById);
            requireKnownStation(link.toStation(), stationsById);
            for (StationId demonstratedStation : link.demonstratesStations()) {
                requireKnownStation(demonstratedStation, stationsById);
            }
        }
        for (PinkReaderLocation pinkReader : network.pinkReaders()) {
            requireKnownStation(pinkReader.station(), stationsById);
            requireKnownStation(pinkReader.demonstratesStation(), stationsById);
            for (String transferEdgeId : pinkReader.onTransferEdges()) {
                if (!transferEdgeIds.contains(transferEdgeId)) {
                    throw new SnapshotValidationException("pink reader references unknown transfer edge: " + transferEdgeId);
                }
            }
        }
    }

    private static void requireKnownNode(NetworkNodeId nodeId, Map<NetworkNodeId, NetworkNode> networkNodesById) {
        if (!networkNodesById.containsKey(nodeId)) {
            throw new SnapshotValidationException("unknown network node: " + nodeId.value());
        }
    }

    private static void validateOsiDemonstrationEligibility(
            TransportNetwork network,
            Map<NetworkNodeId, NetworkNode> networkNodesById
    ) {
        for (OsiLink osiLink : network.osiLinks()) {
            if (!osiLink.routeDemonstrationEligible()) {
                continue;
            }
            for (TransferEdge transferEdge : network.transferEdges()) {
                if (!transferEdge.inService() || transferEdge.requiresTap()) {
                    continue;
                }
                StationId transferFrom = networkNodesById.get(transferEdge.fromNode()).station();
                StationId transferTo = networkNodesById.get(transferEdge.toNode()).station();
                boolean sameDirection = transferFrom.equals(osiLink.fromStation()) && transferTo.equals(osiLink.toStation());
                boolean reverseDirection = transferFrom.equals(osiLink.toStation()) && transferTo.equals(osiLink.fromStation());
                if (sameDirection || reverseDirection) {
                    throw new SnapshotValidationException("route-demonstration OSI has parallel no-touch transfer edge: " + osiLink.id());
                }
            }
        }
    }

    private static void validateCapIdentities(
            List<CapIdentityDefinition> capIdentities,
            Map<StationId, Station> stationsById,
            Map<StationGroupId, StationGroup> stationGroupsById
    ) {
        for (CapIdentityDefinition definition : capIdentities) {
            validateCapRules(definition.applicabilityRules(), stationsById, stationGroupsById);
            for (CapDateOverride override : definition.dateOverrides()) {
                validateCapRules(override.applicabilityRules(), stationsById, stationGroupsById);
            }
        }
    }

    private static void validateCapRules(
            List<CapApplicabilityRule> rules,
            Map<StationId, Station> stationsById,
            Map<StationGroupId, StationGroup> stationGroupsById
    ) {
        Set<String> ruleIds = new HashSet<>();
        for (CapApplicabilityRule rule : rules) {
            if (!ruleIds.add(rule.id())) {
                throw new SnapshotValidationException("duplicate cap applicability rule id: " + rule.id());
            }
            CapApplicabilityResolver.parseRailwayTime(rule.startRailwayTime());
            CapApplicabilityResolver.parseRailwayTime(rule.endRailwayTime());
            for (StationId stationId : rule.originStations()) {
                requireKnownStation(stationId, stationsById);
            }
            for (StationGroupId stationGroupId : rule.originStationGroups()) {
                if (!stationGroupsById.containsKey(stationGroupId)) {
                    throw new SnapshotValidationException("unknown station group in cap rule: " + stationGroupId.value());
                }
            }
        }
    }

    private static Map<NetworkNodeId, List<ServiceEdge>> indexServiceEdges(TransportNetwork network) {
        Map<NetworkNodeId, List<ServiceEdge>> result = new HashMap<>();
        for (ServiceEdge edge : network.serviceEdges()) {
            if (!edge.inService()) {
                continue;
            }
            result.computeIfAbsent(edge.fromNode(), unused -> new ArrayList<>()).add(edge);
            if (!edge.directional()) {
                result.computeIfAbsent(edge.toNode(), unused -> new ArrayList<>()).add(edge);
            }
        }
        return result;
    }

    private static Map<NetworkNodeId, List<TransferEdge>> indexTransferEdges(TransportNetwork network) {
        Map<NetworkNodeId, List<TransferEdge>> result = new HashMap<>();
        for (TransferEdge edge : network.transferEdges()) {
            if (!edge.inService()) {
                continue;
            }
            result.computeIfAbsent(edge.fromNode(), unused -> new ArrayList<>()).add(edge);
            if (!edge.directional()) {
                result.computeIfAbsent(edge.toNode(), unused -> new ArrayList<>()).add(edge);
            }
        }
        return result;
    }

    private static Map<StationId, List<OsiLink>> indexOsiLinks(TransportNetwork network) {
        Map<StationId, List<OsiLink>> result = new HashMap<>();
        for (OsiLink link : network.osiLinks()) {
            if (!link.inService()) {
                continue;
            }
            result.computeIfAbsent(link.fromStation(), unused -> new ArrayList<>()).add(link);
            if (!link.directional() && !link.fromStation().equals(link.toStation())) {
                result.computeIfAbsent(link.toStation(), unused -> new ArrayList<>()).add(link);
            }
        }
        return result;
    }

    private static Map<String, List<PinkReaderLocation>> indexPinkReaders(TransportNetwork network) {
        Map<String, List<PinkReaderLocation>> result = new HashMap<>();
        for (PinkReaderLocation pinkReader : network.pinkReaders()) {
            if (!pinkReader.inService()) {
                continue;
            }
            for (String transferEdgeId : pinkReader.onTransferEdges()) {
                result.computeIfAbsent(transferEdgeId, unused -> new ArrayList<>()).add(pinkReader);
            }
        }
        return result;
    }

    private static <K, V> Map<K, List<V>> copyListMap(Map<K, List<V>> input) {
        Map<K, List<V>> result = new HashMap<>();
        for (Map.Entry<K, List<V>> entry : input.entrySet()) {
            result.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return Map.copyOf(result);
    }

    private record RouteCandidateIndexes(
            Map<FareRoutePairKey, List<FareRouteCandidate>> byPair,
            Map<String, FareRouteCandidate> byId,
            Map<RouteId, List<FareRouteCandidate>> byRouteId
    ) {
    }
}
