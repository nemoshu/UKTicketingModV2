package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FareScaleId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

record StationGroupId(String value) {
    StationGroupId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("station group id must not be blank");
        }
    }
}

record NetworkNodeId(String value) {
    NetworkNodeId {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("network node id must not be blank");
        }
    }
}

record FareScaleDefinition(FareScaleId id, String name, String family) {
    FareScaleDefinition {
        if (id == null || name == null || name.isBlank() || family == null || family.isBlank()) {
            throw new SnapshotValidationException("fare scale definition required fields must be present");
        }
    }
}

record StationGroup(StationGroupId id, String purpose, Set<StationId> stations) {
    StationGroup {
        if (id == null || purpose == null || purpose.isBlank()) {
            throw new SnapshotValidationException("station group required fields must be present");
        }
        stations = stations == null ? Set.of() : Set.copyOf(stations);
    }
}

record TransportNetwork(
        List<NetworkNode> nodes,
        List<ServiceEdge> serviceEdges,
        List<TransferEdge> transferEdges,
        List<OsiLink> osiLinks,
        List<PinkReaderLocation> pinkReaders,
        RouteGenerationPolicy routeGenerationPolicy
) {
    static final TransportNetwork EMPTY = new TransportNetwork(
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            RouteGenerationPolicy.defaultPolicy()
    );

    TransportNetwork {
        nodes = nodes == null ? List.of() : List.copyOf(nodes);
        serviceEdges = serviceEdges == null ? List.of() : List.copyOf(serviceEdges);
        transferEdges = transferEdges == null ? List.of() : List.copyOf(transferEdges);
        osiLinks = osiLinks == null ? List.of() : List.copyOf(osiLinks);
        pinkReaders = pinkReaders == null ? List.of() : List.copyOf(pinkReaders);
        routeGenerationPolicy = routeGenerationPolicy == null ? RouteGenerationPolicy.defaultPolicy() : routeGenerationPolicy;
    }
}

record NetworkNode(NetworkNodeId id, StationId station, String kind, boolean inService) {
    NetworkNode {
        if (id == null || station == null || kind == null || kind.isBlank()) {
            throw new SnapshotValidationException("network node required fields must be present");
        }
    }
}

record ServiceEdge(
        String id,
        NetworkNodeId fromNode,
        NetworkNodeId toNode,
        boolean directional,
        String serviceGroup,
        ZoneSet zonesTraversed,
        List<Zone> zoneSequence,
        int weight,
        Set<String> tariffAttributes,
        boolean inService
) {
    ServiceEdge {
        ModelValidation.requireId(id, "service edge id");
        if (fromNode == null || toNode == null || zonesTraversed == null || zonesTraversed.isEmpty()) {
            throw new SnapshotValidationException("service edge required fields must be present");
        }
        if (weight < 0) {
            throw new SnapshotValidationException("service edge weight must not be negative");
        }
        serviceGroup = serviceGroup == null ? "" : serviceGroup;
        zoneSequence = zoneSequence == null ? List.of() : List.copyOf(zoneSequence);
        tariffAttributes = tariffAttributes == null ? Set.of() : Set.copyOf(tariffAttributes);
    }
}

record TransferEdge(
        String id,
        String interchangeName,
        NetworkNodeId fromNode,
        NetworkNodeId toNode,
        boolean directional,
        boolean requiresTap,
        int weight,
        boolean inService
) {
    TransferEdge {
        ModelValidation.requireId(id, "transfer edge id");
        if (fromNode == null || toNode == null) {
            throw new SnapshotValidationException("transfer edge node ids must be present");
        }
        if (weight < 0) {
            throw new SnapshotValidationException("transfer edge weight must not be negative");
        }
        interchangeName = interchangeName == null ? "" : interchangeName;
    }
}

record OsiLink(
        String id,
        StationId fromStation,
        StationId toStation,
        boolean directional,
        long windowSeconds,
        int weight,
        boolean routeDemonstrationEligible,
        Set<StationId> demonstratesStations,
        boolean inService,
        Set<DeviceId> fromDeviceIds,
        Set<DeviceId> toDeviceIds
) {
    OsiLink {
        ModelValidation.requireId(id, "OSI link id");
        if (fromStation == null || toStation == null) {
            throw new SnapshotValidationException("OSI station ids must be present");
        }
        if (windowSeconds < 0 || weight < 0) {
            throw new SnapshotValidationException("OSI windows and weights must not be negative");
        }
        fromDeviceIds = Set.copyOf(fromDeviceIds);
        toDeviceIds = Set.copyOf(toDeviceIds);
        if (fromDeviceIds.isEmpty() != toDeviceIds.isEmpty()) {
            throw new SnapshotValidationException("OSI gateline device groups must be supplied as a pair");
        }
        if (!fromDeviceIds.isEmpty() && !fromStation.equals(toStation)) {
            throw new SnapshotValidationException("OSI gateline device groups are only used within one station");
        }
        if (!Collections.disjoint(fromDeviceIds, toDeviceIds)) {
            throw new SnapshotValidationException("OSI gateline device groups must not share a device id");
        }
        demonstratesStations = demonstratesStations == null ? Set.of() : Set.copyOf(demonstratesStations);
    }
}

record PinkReaderLocation(
        String id,
        StationId station,
        StationId demonstratesStation,
        Set<String> onTransferEdges,
        boolean inService
) {
    PinkReaderLocation {
        ModelValidation.requireId(id, "pink reader id");
        if (station == null || demonstratesStation == null) {
            throw new SnapshotValidationException("pink reader station ids must be present");
        }
        onTransferEdges = onTransferEdges == null ? Set.of() : Set.copyOf(onTransferEdges);
    }
}

record RouteGenerationPolicy(
        String defaultPathStrategy,
        String alternativePathStrategy,
        String reasonablenessStrategy,
        int maxAlternatives,
        double maxWeightRatioToDefault,
        int maxAdditionalTransfers,
        int maxOsiLinks,
        boolean requireObservableEvidenceForAlternativeFare,
        boolean collapseEquivalentFareCandidates
) {
    static RouteGenerationPolicy defaultPolicy() {
        return new RouteGenerationPolicy(
                "LOWEST_WEIGHT",
                "BOUNDED_K_SHORTEST",
                "CONFIGURED_BOUNDS",
                8,
                1.75,
                3,
                2,
                true,
                true
        );
    }

    RouteGenerationPolicy {
        defaultPathStrategy = defaultPathStrategy == null ? "LOWEST_WEIGHT" : defaultPathStrategy;
        alternativePathStrategy = alternativePathStrategy == null ? "BOUNDED_K_SHORTEST" : alternativePathStrategy;
        reasonablenessStrategy = reasonablenessStrategy == null ? "CONFIGURED_BOUNDS" : reasonablenessStrategy;
        if (maxAlternatives < 0 || maxWeightRatioToDefault < 1.0 || maxAdditionalTransfers < 0 || maxOsiLinks < 0) {
            throw new SnapshotValidationException("route generation policy contains invalid bounds");
        }
    }
}

enum RoutingType {
    DEFAULT,
    ALTERNATIVE
}

record GeneratedRouteCandidate(
        StationId origin,
        StationId destination,
        RoutingType routingType,
        String pathSignature,
        List<StationId> pathStations,
        List<String> serviceEdgesUsed,
        List<String> transferEdgesUsed,
        List<String> osiLinksUsed,
        ZoneSet zonesTraversed,
        List<Zone> zoneSequence,
        Set<String> tariffAttributes,
        Set<StationId> routeDemonstrationStations,
        Set<String> routeDemonstrationMethods,
        Map<StationId, Set<String>> routeDemonstrationMethodsByStation,
        int pathWeight
) {
    GeneratedRouteCandidate {
        if (origin == null || destination == null || routingType == null || pathSignature == null || pathSignature.isBlank()) {
            throw new SnapshotValidationException("generated route candidate required fields must be present");
        }
        pathStations = pathStations == null ? List.of() : List.copyOf(pathStations);
        serviceEdgesUsed = serviceEdgesUsed == null ? List.of() : List.copyOf(serviceEdgesUsed);
        transferEdgesUsed = transferEdgesUsed == null ? List.of() : List.copyOf(transferEdgesUsed);
        osiLinksUsed = osiLinksUsed == null ? List.of() : List.copyOf(osiLinksUsed);
        zonesTraversed = zonesTraversed == null ? ZoneSet.empty() : zonesTraversed;
        zoneSequence = zoneSequence == null ? List.of() : List.copyOf(zoneSequence);
        tariffAttributes = tariffAttributes == null ? Set.of() : Set.copyOf(tariffAttributes);
        routeDemonstrationStations = routeDemonstrationStations == null ? Set.of() : Set.copyOf(routeDemonstrationStations);
        routeDemonstrationMethods = routeDemonstrationMethods == null ? Set.of() : Set.copyOf(routeDemonstrationMethods);
        routeDemonstrationMethodsByStation = routeDemonstrationMethodsByStation == null
                ? Map.of()
                : Map.copyOf(routeDemonstrationMethodsByStation);
    }
}

record FareScaleRule(
        String id,
        FareScaleId fareScale,
        int priority,
        Set<String> requiredAnyAttributes,
        Set<String> requiredAllAttributes,
        Set<String> permittedAttributes
) {
    FareScaleRule {
        ModelValidation.requireId(id, "fare scale rule id");
        if (fareScale == null) {
            throw new SnapshotValidationException("fare scale rule fare scale must be present");
        }
        requiredAnyAttributes = requiredAnyAttributes == null ? Set.of() : Set.copyOf(requiredAnyAttributes);
        requiredAllAttributes = requiredAllAttributes == null ? Set.of() : Set.copyOf(requiredAllAttributes);
        permittedAttributes = permittedAttributes == null ? Set.of() : Set.copyOf(permittedAttributes);
    }
}

record FareScaleResolution(FareScaleId fareScale, String ruleId) {
}

record FareTableEntry(ZoneSet zones, FareScaleId fareScale, DiscountEntitlement discount, PeakStatus peakStatus, Money amount) {
    FareTableEntry {
        if (zones == null || zones.isEmpty() || fareScale == null || discount == null || peakStatus == null || amount == null || amount.isNegative()) {
            throw new SnapshotValidationException("fare table entry is invalid");
        }
    }
}

record StationPairFare(String id, StationId origin, StationId destination, DiscountEntitlement discount, PeakStatus peakStatus, Money amount) {
    StationPairFare {
        if (origin == null || destination == null || discount == null || peakStatus == null || amount == null || amount.isNegative()) {
            throw new SnapshotValidationException("station-pair fare is invalid");
        }
        id = id == null || id.isBlank() ? origin.value() + "-" + destination.value() : id;
    }
}

record RouteDescription(RouteId routeId, String operatorCode, String description, boolean defaultRoute, Integer displayPriority) {
    RouteDescription {
        if (routeId == null) {
            throw new SnapshotValidationException("route description id must be present");
        }
        operatorCode = operatorCode == null ? "" : operatorCode;
        description = description == null || description.isBlank() ? routeId.value() : description;
        if (displayPriority != null && displayPriority < 0) {
            throw new SnapshotValidationException("route description display priority must not be negative");
        }
    }
}

enum RouteCatalogueSource {
    OPERATOR_TABLE,
    GENERATED,
    MANUAL
}

enum RouteEvidenceMethod {
    OSI,
    CONTINUATION_ENTRY_AS_OSI,
    PINK_READER
}

record RouteEvidenceRequirement(
        StationId station,
        Set<RouteEvidenceMethod> methods,
        boolean required,
        boolean pinkCountsForHigherFare
) {
    RouteEvidenceRequirement {
        if (station == null || methods == null || methods.isEmpty()) {
            throw new SnapshotValidationException("route evidence requirement must name a station and method");
        }
        if (pinkCountsForHigherFare) {
            throw new SnapshotValidationException("pink reader evidence cannot qualify a higher alternative fare");
        }
        methods = Set.copyOf(methods);
    }
}

record RouteEvidenceRequirementGroup(String id, List<RouteEvidenceRequirement> requirements) {
    RouteEvidenceRequirementGroup {
        id = id == null ? "" : id;
        if (requirements == null || requirements.isEmpty()) {
            throw new SnapshotValidationException("route evidence requirement group must contain at least one requirement");
        }
        requirements = List.copyOf(requirements);
        if (requirements.stream().noneMatch(RouteEvidenceRequirement::required)) {
            throw new SnapshotValidationException("route evidence requirement group must contain at least one required station");
        }
    }
}

record FareRouteCandidate(
        String id,
        StationId origin,
        StationId destination,
        RouteId routeId,
        RoutingType routingType,
        String description,
        ZoneSet zones,
        List<Zone> zoneSequence,
        Integer lowZone,
        Integer highZone,
        FareScaleId fareScale,
        Set<String> tariffAttributes,
        String pathSignature,
        Set<StationId> enRouteStations,
        List<RouteEvidenceRequirementGroup> evidenceRequirementGroups,
        Map<TimeCategory, Duration> mjtOverrideByTimeCategory,
        RouteCatalogueSource source
) {
    FareRouteCandidate {
        ModelValidation.requireId(id, "fare route candidate id");
        if (origin == null || destination == null || routeId == null || routingType == null || zones == null || zones.isEmpty()) {
            throw new SnapshotValidationException("fare route candidate required fields must be present");
        }
        description = description == null || description.isBlank() ? routeId.value() : description;
        zoneSequence = zoneSequence == null ? List.of() : List.copyOf(zoneSequence);
        if (lowZone != null && lowZone <= 0) {
            throw new SnapshotValidationException("fare route candidate low zone must be positive");
        }
        if (highZone != null && highZone <= 0) {
            throw new SnapshotValidationException("fare route candidate high zone must be positive");
        }
        if (lowZone != null && highZone != null && lowZone > highZone) {
            throw new SnapshotValidationException("fare route candidate low zone must not exceed high zone");
        }
        tariffAttributes = tariffAttributes == null ? Set.of() : Set.copyOf(tariffAttributes);
        pathSignature = pathSignature == null || pathSignature.isBlank() ? "catalogue:" + id : pathSignature;
        enRouteStations = enRouteStations == null ? Set.of() : Set.copyOf(enRouteStations);
        evidenceRequirementGroups = evidenceRequirementGroups == null ? List.of() : List.copyOf(evidenceRequirementGroups);
        if (routingType == RoutingType.ALTERNATIVE && evidenceRequirementGroups.isEmpty()) {
            throw new SnapshotValidationException("ALTERNATIVE candidate must specify at least one required evidence station");
        }
        if (routingType == RoutingType.ALTERNATIVE
                && (!enRouteStations.contains(origin) || !enRouteStations.contains(destination))) {
            throw new SnapshotValidationException("ALTERNATIVE candidate en-route stations must include its origin and destination");
        }
        if (routingType == RoutingType.ALTERNATIVE) {
            for (RouteEvidenceRequirementGroup group : evidenceRequirementGroups) {
                for (RouteEvidenceRequirement requirement : group.requirements()) {
                    if (!enRouteStations.contains(requirement.station())) {
                        throw new SnapshotValidationException(
                                "fare route candidate evidence station must be en route: " + requirement.station().value()
                        );
                    }
                }
            }
        }
        mjtOverrideByTimeCategory = mjtOverrideByTimeCategory == null ? Map.of() : Map.copyOf(mjtOverrideByTimeCategory);
        source = source == null ? RouteCatalogueSource.OPERATOR_TABLE : source;
    }

    List<RouteEvidenceRequirement> evidenceRequirements() {
        return evidenceRequirementGroups.stream()
                .flatMap(group -> group.requirements().stream())
                .toList();
    }
}

enum RoutePricingType {
    FARE_TABLE_REFERENCE,
    FIXED_AMOUNT_OVERRIDE
}

record RoutePricing(
        String candidateId,
        DiscountEntitlement discount,
        PeakStatus peakStatus,
        RoutePricingType pricingType,
        FareScaleId fareScale,
        ZoneSet zones,
        String fareTableEntryId,
        Money amount,
        String fareSource
) {
    RoutePricing {
        ModelValidation.requireId(candidateId, "route pricing candidate id");
        if (discount == null || peakStatus == null || pricingType == null) {
            throw new SnapshotValidationException("route pricing required fields must be present");
        }
        zones = zones == null ? ZoneSet.empty() : zones;
        fareTableEntryId = fareTableEntryId == null ? "" : fareTableEntryId;
        fareSource = fareSource == null ? "" : fareSource;
        if (!fareTableEntryId.isBlank()) {
            throw new SnapshotValidationException("fareTableEntryId is not yet supported; use canonical (fareScale, zones, discount, peakStatus) reference");
        }
        if (pricingType == RoutePricingType.FIXED_AMOUNT_OVERRIDE) {
            if (amount == null || amount.isNegative()) {
                throw new SnapshotValidationException("fixed route pricing requires a non-negative amount");
            }
        } else if (fareScale == null || zones.isEmpty()) {
            throw new SnapshotValidationException("fare-table route pricing requires a fare table id or canonical fare table key");
        }
    }
}

record AlternativeFare(
        String id,
        StationId origin,
        StationId destination,
        Set<StationId> requiredStations,
        DiscountEntitlement discount,
        PeakStatus peakStatus,
        Money amount
) {
    AlternativeFare {
        ModelValidation.requireId(id, "alternative fare id");
        if (origin == null || destination == null || requiredStations == null || requiredStations.isEmpty()
                || discount == null || peakStatus == null || amount == null || amount.isNegative()) {
            throw new SnapshotValidationException("alternative fare is invalid");
        }
        requiredStations = Set.copyOf(requiredStations);
    }
}

record EntryCharge(StationId station, DiscountEntitlement discount, PeakStatus peakStatus, Money charge, Money threshold) {
    EntryCharge {
        if (station == null || discount == null || peakStatus == null || charge == null || charge.isNegative() || threshold == null) {
            throw new SnapshotValidationException("entry charge is invalid");
        }
    }
}

record NoEntryExitCharge(StationId station, DiscountEntitlement discount, PeakStatus peakStatus, Money charge, Money threshold) {
    NoEntryExitCharge {
        if (station == null || discount == null || peakStatus == null || charge == null || charge.isNegative() || threshold == null) {
            throw new SnapshotValidationException("no-entry exit charge is invalid");
        }
    }
}

record MaximumJourneyTimePolicy(
        String profile,
        long baseChunkSeconds,
        long weekdayDaytimeBaseExtraSeconds,
        double weekdayEveningSaturdayMultiplier,
        double sundayPublicHolidayMultiplier,
        long roundUpToSeconds,
        int dualZonedStationExtraChunks,
        boolean useHighestReasonableRouteChunkCount,
        boolean zonesOneToNineUseZonalChunks,
        String beyondZoneNineStrategy,
        long minimumAllowanceSeconds,
        List<MaximumJourneyTimeExtraChunks> extraChunks
) {
    static MaximumJourneyTimePolicy defaultPolicy() {
        return new MaximumJourneyTimePolicy(
                "REAL_WORLD_LIKE",
                600,
                3600,
                1.1,
                1.2,
                300,
                1,
                true,
                true,
                "EXPLICIT_OVERRIDE_REQUIRED",
                4200,
                List.of()
        );
    }

    MaximumJourneyTimePolicy {
        if (baseChunkSeconds <= 0 || weekdayDaytimeBaseExtraSeconds < 0 || weekdayEveningSaturdayMultiplier < 1.0
                || sundayPublicHolidayMultiplier < 1.0 || roundUpToSeconds <= 0 || dualZonedStationExtraChunks < 0
                || minimumAllowanceSeconds < 0) {
            throw new SnapshotValidationException("maximum journey time policy contains invalid values");
        }
        profile = profile == null || profile.isBlank() ? "REAL_WORLD_LIKE" : profile;
        beyondZoneNineStrategy = beyondZoneNineStrategy == null || beyondZoneNineStrategy.isBlank()
                ? "EXPLICIT_OVERRIDE_REQUIRED"
                : beyondZoneNineStrategy;
        extraChunks = extraChunks == null ? List.of() : List.copyOf(extraChunks);
    }
}

record MaximumJourneyTimeExtraChunks(StationId origin, StationId destination, int chunks, String reason) {
    MaximumJourneyTimeExtraChunks {
        if (origin == null || destination == null || chunks < 0) {
            throw new SnapshotValidationException("maximum journey time extra chunks are invalid");
        }
        reason = reason == null ? "" : reason;
    }
}

record MaximumJourneyTimeOverride(StationId origin, StationId destination, TimeCategory timeCategory, Duration duration, String reason) {
    MaximumJourneyTimeOverride {
        if (origin == null || destination == null || timeCategory == null || duration == null || duration.isNegative()) {
            throw new SnapshotValidationException("maximum journey time override is invalid");
        }
        reason = reason == null ? "" : reason;
    }
}

enum AccountingWindow {
    RAILWAY_DAY,
    RAILWAY_WEEK
}

enum JourneyKind {
    RAIL,
    BUS,
    TRAM
}

enum CapZoneCondition {
    ANY,
    CAP_HAS_ZONES
}

record CapIdentityDefinition(
        CapIdentity id,
        AccountingWindow accountingWindow,
        boolean zonal,
        List<CapApplicabilityRule> applicabilityRules,
        List<CapDateOverride> dateOverrides
) {
    CapIdentityDefinition {
        if (id == null || accountingWindow == null || applicabilityRules == null || applicabilityRules.isEmpty()) {
            throw new SnapshotValidationException("cap identity definition is invalid");
        }
        applicabilityRules = List.copyOf(applicabilityRules);
        dateOverrides = dateOverrides == null ? List.of() : List.copyOf(dateOverrides);
    }
}

record CapDateOverride(LocalDate date, String reason, List<CapApplicabilityRule> applicabilityRules) {
    CapDateOverride {
        if (date == null || applicabilityRules == null || applicabilityRules.isEmpty()) {
            throw new SnapshotValidationException("cap date override is invalid");
        }
        reason = reason == null ? "" : reason;
        applicabilityRules = List.copyOf(applicabilityRules);
    }
}

record CapApplicabilityRule(
        String id,
        List<CapJourneyApplicability> eligibleJourneys,
        Set<String> calendarSelectors,
        String startRailwayTime,
        String endRailwayTime,
        Set<String> farePeakStatuses,
        Set<StationId> originStations,
        Set<StationGroupId> originStationGroups,
        String reason
) {
    CapApplicabilityRule {
        ModelValidation.requireId(id, "cap applicability rule id");
        if (eligibleJourneys == null || eligibleJourneys.isEmpty() || calendarSelectors == null || calendarSelectors.isEmpty()
                || startRailwayTime == null || endRailwayTime == null || farePeakStatuses == null || farePeakStatuses.isEmpty()) {
            throw new SnapshotValidationException("cap applicability rule is invalid");
        }
        eligibleJourneys = List.copyOf(eligibleJourneys);
        calendarSelectors = Set.copyOf(calendarSelectors);
        farePeakStatuses = Set.copyOf(farePeakStatuses);
        originStations = originStations == null ? Set.of() : Set.copyOf(originStations);
        originStationGroups = originStationGroups == null ? Set.of() : Set.copyOf(originStationGroups);
        reason = reason == null ? "" : reason;
    }
}

record CapJourneyApplicability(JourneyKind kind, CapZoneCondition capZoneCondition) {
    CapJourneyApplicability {
        if (kind == null || capZoneCondition == null) {
            throw new SnapshotValidationException("cap journey applicability is invalid");
        }
    }
}

record CapApplicabilityWindow(
        String ruleId,
        List<CapJourneyApplicability> eligibleJourneys,
        LocalDate railwayDate,
        LocalTime startRailwayTime,
        LocalTime endRailwayTime,
        Set<String> farePeakStatuses,
        Set<StationId> originStations,
        Set<StationGroupId> originStationGroups,
        String reason
) {
}

record CapLevelEntry(CapIdentity capIdentity, ZoneSet zones, DiscountEntitlement discount, Money amount) {
    CapLevelEntry {
        if (capIdentity == null || zones == null || discount == null || amount == null || amount.isNegative()) {
            throw new SnapshotValidationException("cap level entry is invalid");
        }
    }
}

record BusTramFareEntry(TransportMode mode, DiscountEntitlement discount, Money amount) {
    BusTramFareEntry {
        if ((mode != TransportMode.BUS && mode != TransportMode.TRAM) || discount == null || amount == null || amount.isNegative()) {
            throw new SnapshotValidationException("bus/tram fare entry is invalid");
        }
    }
}

record TravelcardProduct(String id, ZoneSet zones, int validityDays, boolean available) {
    TravelcardProduct {
        ModelValidation.requireId(id, "travelcard product id");
        if (zones == null || zones.isEmpty() || !zones.isContiguous() || validityDays <= 0) {
            throw new SnapshotValidationException("travelcard product is invalid");
        }
    }
}

record FareTableKey(ZoneSet zones, FareScaleId fareScale, DiscountEntitlement discount, PeakStatus peakStatus) {
}

record StationPairFareKey(StationId origin, StationId destination, DiscountEntitlement discount, PeakStatus peakStatus) {
}

record FareRoutePairKey(StationId origin, StationId destination) {
}

record RoutePricingKey(String candidateId, DiscountEntitlement discount, PeakStatus peakStatus) {
}

record AlternativeFareKey(StationId origin, StationId destination, Set<StationId> requiredStations, DiscountEntitlement discount, PeakStatus peakStatus) {
    AlternativeFareKey {
        requiredStations = Set.copyOf(requiredStations);
    }
}

record EntryChargeKey(StationId station, DiscountEntitlement discount, PeakStatus peakStatus) {
}

record CapLevelKey(CapIdentity capIdentity, ZoneSet zones, DiscountEntitlement discount) {
}

record BusTramFareKey(TransportMode mode, DiscountEntitlement discount) {
}

final class FareMetadata {
    static final String PEAK_STATUS = "peakStatus";
    static final String ROUTING_TYPE = "routingType";
    static final String FARE_SOURCE = "fareSource";
    static final String TRAVELCARD_TREATMENT = "travelcardTreatment";

    /** Preserve the boundaries between generated path steps and between the two parts of an OSI step. */
    static String component(String id) {
        return id.replace("%", "%25").replace("|", "%7C").replace(">", "%3E");
    }

    private FareMetadata() {
    }
}

final class ModelValidation {
    private ModelValidation() {
    }

    static void requireId(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new SnapshotValidationException(name + " must not be blank");
        }
    }
}
