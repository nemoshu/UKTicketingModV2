package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FareScaleId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

public final class DefaultFareFinderCore implements FareFinderCore {
    private final FareDataRepository repository;
    private final RouteGenerator routeGenerator;
    private final FareScaleResolver fareScaleResolver;
    private final TravelcardFareCalculator travelcardFareCalculator;
    private final MaximumJourneyTimeCalculator maximumJourneyTimeCalculator;
    private final CapApplicabilityResolver capApplicabilityResolver;

    public DefaultFareFinderCore(Path fareDataDirectory) {
        this(new ReloadingFareDataRepository(fareDataDirectory));
    }

    public DefaultFareFinderCore(FareDataRepository repository) {
        this(
                repository,
                new RouteGenerator(),
                new FareScaleResolver(),
                new TravelcardFareCalculator(),
                new MaximumJourneyTimeCalculator(),
                new CapApplicabilityResolver()
        );
    }

    DefaultFareFinderCore(
            FareDataRepository repository,
            RouteGenerator routeGenerator,
            FareScaleResolver fareScaleResolver,
            TravelcardFareCalculator travelcardFareCalculator,
            MaximumJourneyTimeCalculator maximumJourneyTimeCalculator,
            CapApplicabilityResolver capApplicabilityResolver
    ) {
        this.repository = repository;
        this.routeGenerator = routeGenerator;
        this.fareScaleResolver = fareScaleResolver;
        this.travelcardFareCalculator = travelcardFareCalculator;
        this.maximumJourneyTimeCalculator = maximumJourneyTimeCalculator;
        this.capApplicabilityResolver = capApplicabilityResolver;
    }

    @Override
    public Set<java.time.LocalDate> publicHolidays(java.time.LocalDate date) {
        return repository.snapshotFor(date).map(FareDataSnapshot::publicHolidays).orElse(Set.of());
    }

    @Override
    public Optional<ZoneSet> stationZones(StationId stationId, java.time.LocalDate date) {
        return repository.snapshotFor(date)
                .map(snapshot -> snapshot.index().stationsById().get(stationId))
                .map(Station::zones);
    }

    @Override
    public QueryResult<SingleFareValue> querySingleFare(SingleFareQuery query) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(query.date());
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataSnapshot fareData = snapshot.get();
        FareDataIndex index = fareData.index();
        List<FareRouteCandidate> explicitRoutes = index.fareRouteCandidatesByPair().getOrDefault(
                new FareRoutePairKey(query.origin(), query.destination()),
                List.of()
        );
        if (!explicitRoutes.isEmpty()) {
            return queryExplicitSingleFare(index, explicitRoutes, query);
        }

        List<GeneratedRouteCandidate> routes = routeGenerator.generate(fareData, query.origin(), query.destination());
        if (routes.isEmpty()) {
            return new QueryResult<>(List.of());
        }

        Map<PeakStatus, Money> defaultFareByPeak = defaultFareByPeak(index, singleDefaultRoute(routes), query);
        List<Candidate<SingleFareValue>> candidates = new ArrayList<>();
        for (GeneratedRouteCandidate route : routes) {
            FareScaleResolution fareScaleResolution = fareScaleResolver.resolve(index, route);
            Map<PeakStatus, Money> faresByPeakStatus = new EnumMap<>(PeakStatus.class);
            Map<PeakStatus, FareResolution> resolutionsByPeakStatus = new EnumMap<>(PeakStatus.class);
            Map<PeakStatus, String> travelcardTreatmentByPeakStatus = new EnumMap<>(PeakStatus.class);
            for (PeakStatus peakStatus : List.of(PeakStatus.PEAK, PeakStatus.OFF_PEAK)) {
                Optional<FareResolution> resolvedFare = resolveRouteFare(index, route, fareScaleResolution, query, peakStatus, defaultFareByPeak);
                if (resolvedFare.isEmpty()) {
                    continue;
                }
                TravelcardFareCalculator.TravelcardApplication travelcardApplication = travelcardFareCalculator.applySingleFare(
                        index,
                        route,
                        fareScaleResolution,
                        resolvedFare.get().amount(),
                        query,
                        peakStatus
                );
                if (travelcardApplication.fare().isEmpty()) {
                    continue;
                }
                faresByPeakStatus.put(peakStatus, travelcardApplication.fare().get());
                resolutionsByPeakStatus.put(peakStatus, resolvedFare.get());
                travelcardTreatmentByPeakStatus.put(peakStatus, travelcardApplication.treatment());
            }
            if (!faresByPeakStatus.isEmpty()) {
                Map<String, String> metadata = routeMetadata(route, fareScaleResolution);
                metadata.put("candidateId", route.pathSignature());
                putSingleFareMetadata(metadata, faresByPeakStatus, resolutionsByPeakStatus, travelcardTreatmentByPeakStatus);
                candidates.add(new Candidate<>(new SingleFareValue(faresByPeakStatus), metadata));
            }
        }
        candidates.sort(singleFareCandidateComparator());
        return new QueryResult<>(candidates);
    }

    private QueryResult<SingleFareValue> queryExplicitSingleFare(
            FareDataIndex index,
            List<FareRouteCandidate> routes,
            SingleFareQuery query
    ) {
        Map<PeakStatus, Money> defaultFareByPeak = defaultFareByPeak(index, singleDefaultExplicitRoute(routes), query);
        List<Candidate<SingleFareValue>> candidates = new ArrayList<>();
        for (FareRouteCandidate route : routes) {
            FareScaleResolution fareScaleResolution = fareScaleResolver.resolve(index, route);
            Map<PeakStatus, Money> faresByPeakStatus = new EnumMap<>(PeakStatus.class);
            Map<PeakStatus, FareResolution> resolutionsByPeakStatus = new EnumMap<>(PeakStatus.class);
            Map<PeakStatus, String> travelcardTreatmentByPeakStatus = new EnumMap<>(PeakStatus.class);
            for (PeakStatus peakStatus : List.of(PeakStatus.PEAK, PeakStatus.OFF_PEAK)) {
                Optional<FareResolution> resolvedFare = resolveExplicitRouteFare(index, route, fareScaleResolution, query, peakStatus, defaultFareByPeak);
                if (resolvedFare.isEmpty()) {
                    continue;
                }
                TravelcardFareCalculator.TravelcardApplication travelcardApplication = travelcardFareCalculator.applySingleFare(
                        index,
                        route,
                        fareScaleResolution,
                        resolvedFare.get().amount(),
                        query,
                        peakStatus
                );
                if (travelcardApplication.fare().isEmpty()) {
                    continue;
                }
                faresByPeakStatus.put(peakStatus, travelcardApplication.fare().get());
                resolutionsByPeakStatus.put(peakStatus, resolvedFare.get());
                travelcardTreatmentByPeakStatus.put(peakStatus, travelcardApplication.treatment());
            }
            if (!faresByPeakStatus.isEmpty()) {
                Map<String, String> metadata = routeMetadata(route, fareScaleResolution);
                metadata.put("candidateId", route.id());
                metadata.put("routeCandidateId", route.id());
                putSingleFareMetadata(metadata, faresByPeakStatus, resolutionsByPeakStatus, travelcardTreatmentByPeakStatus);
                candidates.add(new Candidate<>(new SingleFareValue(faresByPeakStatus), metadata));
            }
        }
        candidates.sort(singleFareCandidateComparator());
        return new QueryResult<>(candidates);
    }

    @Override
    public QueryResult<Money> queryMinimumSingleFare(MinimumSingleFareQuery query) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(query.date());
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataSnapshot fareData = snapshot.get();
        Station station = fareData.index().stationsById().get(query.stationId());
        if (station == null) {
            return new QueryResult<>(List.of());
        }

        ZoneSet activeCoverage = travelcardFareCalculator.activeCoverage(query.travelcardContext(), query.date());
        List<Candidate<Money>> candidates = new ArrayList<>();
        for (PeakStatus peakStatus : PeakStatus.values()) {
            if (station.zones().intersects(activeCoverage)) {
                Map<String, String> metadata = new HashMap<>();
                metadata.put("candidateId", FareMetadata.component(query.stationId().value()) + "|" + peakStatus + "|TRAVELCARD");
                metadata.put(FareMetadata.PEAK_STATUS, peakStatus.name());
                metadata.put(FareMetadata.TRAVELCARD_TREATMENT, "WHOLLY_COVERED");
                candidates.add(new Candidate<>(Money.ZERO, metadata));
                continue;
            }

            for (Zone zone : station.zones().zones()) {
                ZoneSet singleZone = ZoneSet.of(zone);
                for (FareTableEntry entry : fareData.fareTable()) {
                    if (!entry.zones().equals(singleZone)
                            || !entry.discount().equals(query.discountEntitlement())
                            || entry.peakStatus() != peakStatus) {
                        continue;
                    }
                    Map<String, String> metadata = new HashMap<>();
                    metadata.put("candidateId", FareMetadata.component(query.stationId().value()) + "|" + peakStatus + "|" + zone.number() + "|" + FareMetadata.component(entry.fareScale().value()));
                    metadata.put(FareMetadata.PEAK_STATUS, peakStatus.name());
                    metadata.put("zone", Integer.toString(zone.number()));
                    metadata.put("fareScale", entry.fareScale().value());
                    metadata.put(FareMetadata.TRAVELCARD_TREATMENT, "NONE");
                    metadata.put("outsideTravelcardCoverage", Boolean.toString(!activeCoverage.isEmpty()));
                    candidates.add(new Candidate<>(entry.amount(), metadata));
                }
            }
        }
        candidates.sort(moneyCandidateComparator());
        return new QueryResult<>(candidates);
    }

    @Override
    public QueryResult<MaximumJourneyTimeValue> queryMaximumJourneyTime(MaximumJourneyTimeQuery query) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(query.date());
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataSnapshot fareData = snapshot.get();
        FareDataIndex index = fareData.index();
        Map<TimeCategory, MaximumJourneyTimeOverride> overrides = overridesByCategory(fareData.index(), query.origin(), query.destination());
        List<FareRouteCandidate> explicitRoutes = index.fareRouteCandidatesByPair().getOrDefault(
                new FareRoutePairKey(query.origin(), query.destination()),
                List.of()
        );
        Map<TimeCategory, Duration> durations;
        Map<TimeCategory, String> sources;
        if (explicitRoutes.isEmpty()) {
            List<GeneratedRouteCandidate> routes = routeGenerator.generate(fareData, query.origin(), query.destination());
            if (routes.isEmpty()) {
                // The pair can have a supplied allowance, but there is no basis for deriving other categories.
                durations = new EnumMap<>(TimeCategory.class);
                for (MaximumJourneyTimeOverride override : overrides.values()) {
                    durations.put(override.timeCategory(), override.duration());
                }
            } else {
                durations = maximumJourneyTimeCalculator.calculate(fareData, query.origin(), query.destination(), routes);
            }
            sources = generatedMjtSources(overrides);
        } else {
            durations = maximumJourneyTimeCalculator.calculateExplicit(fareData, query.origin(), query.destination(), explicitRoutes);
            sources = explicitMjtSources(overrides, explicitRoutes, durations);
        }
        Map<TimeCategory, Duration> values = new EnumMap<>(TimeCategory.class);
        for (TimeCategory timeCategory : TimeCategory.values()) {
            Duration duration = durations.get(timeCategory);
            if (duration == null) {
                continue;
            }
            values.put(timeCategory, duration);
        }
        if (values.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        Map<String, String> metadata = new HashMap<>();
        metadata.put("candidateId", FareMetadata.component(query.origin().value()) + "|" + FareMetadata.component(query.destination().value()));
        metadata.put("origin", query.origin().value());
        metadata.put("destination", query.destination().value());
        metadata.put("sourcesByTimeCategory", timeCategoryMap(filterByReturnedDurations(sources, values)));
        metadata.put("durationSecondsByTimeCategory", durationMap(values));
        return new QueryResult<>(List.of(new Candidate<>(new MaximumJourneyTimeValue(values), metadata)));
    }

    @Override
    public QueryResult<Duration> queryOsiLink(OsiLinkQuery query) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(query.date());
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataIndex index = snapshot.get().index();
        List<Candidate<Duration>> candidates = new ArrayList<>();
        for (OsiLink link : index.osiLinksByStation().getOrDefault(query.fromStation(), List.of())) {
            if (!link.inService()) {
                continue;
            }
            boolean forward = link.fromStation().equals(query.fromStation()) && link.toStation().equals(query.toStation());
            boolean reverse = !link.directional() && link.toStation().equals(query.fromStation()) && link.fromStation().equals(query.toStation());
            if (query.fromStation().equals(query.toStation())) {
                forward = forward
                        && query.fromDeviceId().filter(link.fromDeviceIds()::contains).isPresent()
                        && query.toDeviceId().filter(link.toDeviceIds()::contains).isPresent();
                reverse = reverse
                        && query.fromDeviceId().filter(link.toDeviceIds()::contains).isPresent()
                        && query.toDeviceId().filter(link.fromDeviceIds()::contains).isPresent();
            }
            if (!forward && !reverse) {
                continue;
            }
            Map<String, String> metadata = new HashMap<>();
            metadata.put("candidateId", link.id());
            metadata.put("osiLinkId", link.id());
            metadata.put("routeDemonstrationEligible", Boolean.toString(link.routeDemonstrationEligible()));
            metadata.put("demonstratesStations", StationEvidence.encodeStations(link.demonstratesStations()));
            candidates.add(new Candidate<>(Duration.ofSeconds(link.windowSeconds()), metadata));
        }
        candidates.sort(Comparator
                .comparingLong((Candidate<Duration> candidate) -> candidate.value().toSeconds())
                .thenComparing(candidate -> candidate.qualificationMetadata().get("osiLinkId")));
        return new QueryResult<>(candidates);
    }

    @Override
    public QueryResult<StationChargeValue> queryEntryValues(EntryChargeQuery query) {
        return queryStationCharge(query.stationId(), query.date(), query.discountEntitlement(), query.travelcardContext(), false);
    }

    @Override
    public QueryResult<StationChargeValue> queryNoEntryExitValues(NoEntryExitChargeQuery query) {
        return queryStationCharge(query.stationId(), query.date(), query.discountEntitlement(), query.travelcardContext(), true);
    }

    @Override
    public QueryResult<Money> queryCapLevel(CapLevelQuery query) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(query.date());
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataSnapshot fareData = snapshot.get();
        FareDataIndex index = fareData.index();
        CapIdentityDefinition definition = index.capIdentitiesById().get(query.capIdentity());
        if (definition == null) {
            return new QueryResult<>(List.of());
        }
        ZoneSet zones = query.zoneConfiguration().map(ZoneConfiguration::zones).orElse(ZoneSet.empty());
        if (definition.zonal() && zones.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        if (!definition.zonal() && !zones.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        Money amount = index.capLevelsByKey().get(new CapLevelKey(query.capIdentity(), zones, query.discountEntitlement()));
        if (amount == null) {
            return new QueryResult<>(List.of());
        }
        List<CapApplicabilityWindow> windows = capApplicabilityResolver.resolve(definition, zones, query.date(), index.publicHolidays());
        if (windows.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        Map<String, String> metadata = new HashMap<>();
        metadata.put("candidateId", FareMetadata.component(query.capIdentity().value()) + "|" + zones.numbers());
        metadata.put("capIdentity", query.capIdentity().value());
        metadata.put("accountingWindow", definition.accountingWindow().name());
        metadata.put("zonal", Boolean.toString(definition.zonal()));
        metadata.put("zones", zones.numbers().toString());
        metadata.put("applicabilityWindows", capWindows(windows));
        metadata.put("applicabilityDetails", capApplicabilityDetails(windows, index));
        metadata.put(CapRuleIdentifiers.ENCODING_KEY, CapRuleIdentifiers.ENCODING);
        metadata.put("applicabilityRules", capApplicabilityRules(windows, index));
        metadata.put("eligibleJourneys", eligibleJourneys(windows));
        return new QueryResult<>(List.of(new Candidate<>(amount, metadata)));
    }

    @Override
    public QueryResult<BusTramFare> queryBusTramFlatFare(BusTramFareQuery query) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(query.date());
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataSnapshot fareData = snapshot.get();
        ZoneSet activeCoverage = travelcardFareCalculator.activeCoverage(query.travelcardContext(), query.date());
        Money amount;
        String treatment;
        if (query.mode() == TransportMode.BUS && !activeCoverage.isEmpty()) {
            amount = Money.ZERO;
            treatment = "WHOLLY_COVERED";
        } else if (query.mode() == TransportMode.TRAM && activeCoverage.intersects(fareData.tramEligibleTravelcardZones())) {
            amount = Money.ZERO;
            treatment = "WHOLLY_COVERED";
        } else {
            amount = fareData.index().busTramFaresByKey().get(new BusTramFareKey(query.mode(), query.discountEntitlement()));
            treatment = "NONE";
        }
        if (amount == null) {
            return new QueryResult<>(List.of());
        }
        Map<String, String> metadata = new HashMap<>();
        metadata.put("candidateId", query.mode().name());
        metadata.put("mode", query.mode().name());
        metadata.put(FareMetadata.TRAVELCARD_TREATMENT, treatment);
        metadata.put("outsideTravelcardCoverage", Boolean.toString(
                query.mode() == TransportMode.TRAM && !activeCoverage.isEmpty()
                        && !activeCoverage.intersects(fareData.tramEligibleTravelcardZones())));
        return new QueryResult<>(List.of(new Candidate<>(
                new BusTramFare(
                        amount,
                        Duration.ofSeconds(fareData.hopperWindowSeconds()),
                        "WHOLLY_COVERED".equals(treatment)
                ),
                metadata
        )));
    }

    private QueryResult<StationChargeValue> queryStationCharge(
            StationId stationId,
            java.time.LocalDate date,
            uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement discountEntitlement,
            TravelcardContext travelcardContext,
            boolean noEntryExit
    ) {
        Optional<FareDataSnapshot> snapshot = repository.snapshotFor(date);
        if (snapshot.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        FareDataSnapshot fareData = snapshot.get();
        Station station = fareData.index().stationsById().get(stationId);
        if (station == null) {
            return new QueryResult<>(List.of());
        }
        ZoneSet activeCoverage = travelcardFareCalculator.activeCoverage(travelcardContext, date);
        Map<PeakStatus, Money> charges = new EnumMap<>(PeakStatus.class);
        Map<PeakStatus, Money> thresholds = new EnumMap<>(PeakStatus.class);
        Map<PeakStatus, String> treatments = new EnumMap<>(PeakStatus.class);
        for (PeakStatus peakStatus : List.of(PeakStatus.PEAK, PeakStatus.OFF_PEAK)) {
            Money charge;
            Money threshold;
            String treatment;
            if (station.zones().intersects(activeCoverage)) {
                charge = Money.ZERO;
                threshold = Money.ZERO;
                treatment = "WHOLLY_COVERED";
            } else {
                EntryChargeKey key = new EntryChargeKey(stationId, discountEntitlement, peakStatus);
                if (noEntryExit) {
                    charge = fareData.index().noEntryExitChargesByKey().get(key);
                    threshold = fareData.index().noEntryExitThresholdsByKey().get(key);
                } else {
                    charge = fareData.index().entryChargesByKey().get(key);
                    threshold = fareData.index().entryThresholdsByKey().get(key);
                }
                treatment = "NONE";
            }
            if (charge == null) {
                continue;
            }
            charges.put(peakStatus, charge);
            if (threshold != null) {
                thresholds.put(peakStatus, threshold);
            }
            treatments.put(peakStatus, treatment);
        }
        if (charges.isEmpty()) {
            return new QueryResult<>(List.of());
        }
        String chargeKind = noEntryExit ? "NO_ENTRY_EXIT_VALUES" : "ENTRY_VALUES";
        Map<String, String> metadata = new HashMap<>();
        metadata.put("candidateId", FareMetadata.component(stationId.value()) + "|" + chargeKind);
        metadata.put("stationId", stationId.value());
        metadata.put("chargeKind", chargeKind);
        metadata.put(FareMetadata.TRAVELCARD_TREATMENT, peakStatusStringMap(treatments));
        metadata.put("chargePenceByPeakStatus", fareValues(charges));
        metadata.put("thresholdPenceByPeakStatus", fareValues(thresholds));
        return new QueryResult<>(List.of(new Candidate<>(new StationChargeValue(charges, thresholds), metadata)));
    }

    private Map<PeakStatus, Money> defaultFareByPeak(FareDataIndex index, GeneratedRouteCandidate defaultRoute, SingleFareQuery query) {
        Map<PeakStatus, Money> result = new EnumMap<>(PeakStatus.class);
        FareScaleResolution fareScaleResolution = fareScaleResolver.resolve(index, defaultRoute);
        for (PeakStatus peakStatus : PeakStatus.values()) {
            Optional<FareResolution> fare = resolveDefaultFare(index, defaultRoute, fareScaleResolution, query, peakStatus);
            fare.ifPresent(resolution -> result.put(peakStatus, resolution.amount()));
        }
        return result;
    }

    private Map<PeakStatus, Money> defaultFareByPeak(FareDataIndex index, FareRouteCandidate defaultRoute, SingleFareQuery query) {
        Map<PeakStatus, Money> result = new EnumMap<>(PeakStatus.class);
        FareScaleResolution fareScaleResolution = fareScaleResolver.resolve(index, defaultRoute);
        for (PeakStatus peakStatus : PeakStatus.values()) {
            Optional<FareResolution> fare = resolveRoutePricingFare(index, defaultRoute, fareScaleResolution, query, peakStatus);
            fare.ifPresent(resolution -> result.put(peakStatus, resolution.amount()));
        }
        return result;
    }

    private static GeneratedRouteCandidate singleDefaultRoute(List<GeneratedRouteCandidate> routes) {
        GeneratedRouteCandidate defaultRoute = null;
        for (GeneratedRouteCandidate route : routes) {
            if (route.routingType() != RoutingType.DEFAULT) {
                continue;
            }
            if (defaultRoute != null) {
                throw new SnapshotValidationException("route generation produced more than one default route");
            }
            defaultRoute = route;
        }
        if (defaultRoute == null) {
            throw new SnapshotValidationException("route generation produced no default route");
        }
        return defaultRoute;
    }

    private static FareRouteCandidate singleDefaultExplicitRoute(List<FareRouteCandidate> routes) {
        FareRouteCandidate defaultRoute = null;
        for (FareRouteCandidate route : routes) {
            if (route.routingType() != RoutingType.DEFAULT) {
                continue;
            }
            if (defaultRoute != null) {
                throw new SnapshotValidationException("explicit fare route catalogue contains more than one default route");
            }
            defaultRoute = route;
        }
        if (defaultRoute == null) {
            throw new SnapshotValidationException("explicit fare route catalogue contains no default route");
        }
        return defaultRoute;
    }

    private Optional<FareResolution> resolveExplicitRouteFare(
            FareDataIndex index,
            FareRouteCandidate route,
            FareScaleResolution fareScaleResolution,
            SingleFareQuery query,
            PeakStatus peakStatus,
            Map<PeakStatus, Money> defaultFareByPeak
    ) {
        Optional<FareResolution> pricedFare = resolveRoutePricingFare(index, route, fareScaleResolution, query, peakStatus);
        if (pricedFare.isEmpty() || route.routingType() == RoutingType.DEFAULT) {
            return pricedFare;
        }
        return evidenceAdjustedExplicitAlternativeResolution(
                route,
                pricedFare.get().amount(),
                pricedFare.get().source(),
                defaultFareByPeak.get(peakStatus)
        );
    }

    private Optional<FareResolution> resolveRoutePricingFare(
            FareDataIndex index,
            FareRouteCandidate route,
            FareScaleResolution fareScaleResolution,
            SingleFareQuery query,
            PeakStatus peakStatus
    ) {
        RoutePricing pricing = index.routePricingByKey().get(new RoutePricingKey(route.id(), query.discountEntitlement(), peakStatus));
        if (pricing == null) {
            return fareTableResolution(
                    index,
                    route.zones(),
                    fareScaleResolution.fareScale(),
                    query.discountEntitlement(),
                    peakStatus,
                    "FARE_TABLE_FALLBACK"
            );
        }
        String source = pricing.fareSource().isBlank() ? pricing.pricingType().name() : pricing.fareSource();
        if (pricing.pricingType() == RoutePricingType.FIXED_AMOUNT_OVERRIDE) {
            return Optional.of(new FareResolution(pricing.amount(), source, List.of()));
        }
        return fareTableResolution(
                index,
                pricing.zones().isEmpty() ? route.zones() : pricing.zones(),
                pricing.fareScale() == null ? fareScaleResolution.fareScale() : pricing.fareScale(),
                query.discountEntitlement(),
                peakStatus,
                source
        );
    }

    private static Optional<FareResolution> fareTableResolution(
            FareDataIndex index,
            ZoneSet zones,
            FareScaleId fareScale,
            DiscountEntitlement discount,
            PeakStatus peakStatus,
            String source
    ) {
        Money tableFare = index.fareTableByKey().get(new FareTableKey(zones, fareScale, discount, peakStatus));
        return tableFare == null ? Optional.empty() : Optional.of(new FareResolution(tableFare, source, List.of()));
    }

    private Optional<FareResolution> resolveRouteFare(
            FareDataIndex index,
            GeneratedRouteCandidate route,
            FareScaleResolution fareScaleResolution,
            SingleFareQuery query,
            PeakStatus peakStatus,
            Map<PeakStatus, Money> defaultFareByPeak
    ) {
        Optional<FareResolution> defaultResolution = resolveDefaultFare(index, route, fareScaleResolution, query, peakStatus);
        if (route.routingType() == RoutingType.DEFAULT) {
            return defaultResolution;
        }

        Money defaultFare = defaultFareByPeak.get(peakStatus);
        for (AlternativeFare alternativeFare : matchingAlternativeFares(index, route, query, peakStatus)) {
            Optional<FareResolution> resolution = evidenceAdjustedAlternativeResolution(
                    route,
                    alternativeFare.amount(),
                    "ALTERNATIVE",
                    alternativeFare.requiredStations(),
                    defaultFare
            );
            if (resolution.isPresent()) {
                return resolution;
            }
        }
        if (defaultResolution.isPresent()) {
            return evidenceAdjustedAlternativeResolution(
                    route,
                    defaultResolution.get().amount(),
                    defaultResolution.get().source(),
                    route.routeDemonstrationStations(),
                    defaultFare
            );
        }
        return defaultResolution;
    }

    private Optional<FareResolution> resolveDefaultFare(
            FareDataIndex index,
            GeneratedRouteCandidate route,
            FareScaleResolution fareScaleResolution,
            SingleFareQuery query,
            PeakStatus peakStatus
    ) {
        Money stationPairFare = index.stationPairFaresByKey().get(new StationPairFareKey(
                query.origin(),
                query.destination(),
                query.discountEntitlement(),
                peakStatus
        ));
        if (stationPairFare != null) {
            return Optional.of(new FareResolution(stationPairFare, "STATION_PAIR", List.of()));
        }
        Money tableFare = index.fareTableByKey().get(new FareTableKey(
                route.zonesTraversed(),
                fareScaleResolution.fareScale(),
                query.discountEntitlement(),
                peakStatus
        ));
        return tableFare == null ? Optional.empty() : Optional.of(new FareResolution(tableFare, "FARE_TABLE", List.of()));
    }

    private List<AlternativeFare> matchingAlternativeFares(
            FareDataIndex index,
            GeneratedRouteCandidate route,
            SingleFareQuery query,
            PeakStatus peakStatus
    ) {
        List<AlternativeFare> result = new ArrayList<>();
        for (AlternativeFare alternativeFare : index.alternativeFares()) {
            if (!alternativeFare.origin().equals(query.origin())
                    || !alternativeFare.destination().equals(query.destination())
                    || !alternativeFare.discount().equals(query.discountEntitlement())
                    || alternativeFare.peakStatus() != peakStatus) {
                continue;
            }
            if (route.routeDemonstrationStations().containsAll(alternativeFare.requiredStations())) {
                result.add(alternativeFare);
            }
        }
        result.sort(Comparator.comparing(AlternativeFare::id));
        return result;
    }

    private static Optional<FareResolution> evidenceAdjustedAlternativeResolution(
            GeneratedRouteCandidate route,
            Money amount,
            String source,
            Set<StationId> differentiators,
            Money defaultFare
    ) {
        List<RouteEvidenceRequirementGroup> groups = singletonEvidenceGroups(route, differentiators);
        if (groups.isEmpty()) {
            return Optional.empty();
        }
        if (containsPinkEvidence(groups) && (defaultFare == null || amount.compareTo(defaultFare) > 0)) {
            return Optional.empty();
        }
        if (defaultFare == null) {
            return Optional.of(new FareResolution(amount, source, groups));
        }
        int comparison = amount.compareTo(defaultFare);
        if (comparison == 0) {
            return Optional.empty();
        }
        if (comparison < 0) {
            return Optional.of(new FareResolution(amount, source, groups));
        }
        return Optional.of(new FareResolution(amount, source, groups));
    }

    private static Optional<FareResolution> evidenceAdjustedExplicitAlternativeResolution(
            FareRouteCandidate route,
            Money amount,
            String source,
            Money defaultFare
    ) {
        List<RouteEvidenceRequirementGroup> groups = requiredEvidenceGroups(route);
        if (groups.isEmpty()) {
            return Optional.empty();
        }
        if (containsPinkEvidence(groups) && (defaultFare == null || amount.compareTo(defaultFare) > 0)) {
            return Optional.empty();
        }
        if (defaultFare == null) {
            return Optional.of(new FareResolution(amount, source, groups));
        }
        int comparison = amount.compareTo(defaultFare);
        if (comparison == 0) {
            return Optional.empty();
        }
        if (comparison < 0) {
            return Optional.of(new FareResolution(amount, source, groups));
        }
        return Optional.of(new FareResolution(amount, source, groups));
    }

    private static Map<String, String> routeMetadata(GeneratedRouteCandidate route, FareScaleResolution fareScaleResolution) {
        Map<String, String> metadata = new HashMap<>();
        metadata.put(FareMetadata.ROUTING_TYPE, route.routingType().name());
        metadata.put("pathSignature", route.pathSignature());
        metadata.put("zonesTraversed", route.zonesTraversed().numbers().toString());
        metadata.put("zoneSequence", route.zoneSequence().stream().map(zone -> Integer.toString(zone.number())).toList().toString());
        metadata.put("resolvedFareScale", fareScaleResolution.fareScale().value());
        metadata.put("fareScaleRuleId", fareScaleResolution.ruleId());
        metadata.put("serviceEdgesUsed", StationEvidence.encodeIds(route.serviceEdgesUsed()));
        metadata.put("transferEdgesUsed", StationEvidence.encodeIds(route.transferEdgesUsed()));
        metadata.put("osiLinksUsed", StationEvidence.encodeIds(route.osiLinksUsed()));
        metadata.put("enRouteStations", StationEvidence.encodeStations(Set.copyOf(route.pathStations())));
        metadata.put("routeDemonstrationStations", StationEvidence.encodeStations(route.routeDemonstrationStations()));
        metadata.put("routeDemonstrationMethods", route.routeDemonstrationMethods().toString());
        metadata.put("pathWeight", Integer.toString(route.pathWeight()));
        return metadata;
    }

    private static Map<String, String> routeMetadata(
            FareRouteCandidate route,
            FareScaleResolution fareScaleResolution
    ) {
        Map<String, String> metadata = new HashMap<>();
        metadata.put(FareMetadata.ROUTING_TYPE, route.routingType().name());
        metadata.put("routeId", route.routeId().value());
        metadata.put("routeDescription", route.description());
        metadata.put("routeLabelSource", route.source().name());
        metadata.put("pathSignature", route.pathSignature());
        metadata.put("zonesTraversed", route.zones().numbers().toString());
        metadata.put("zoneSequence", route.zoneSequence().stream().map(zone -> Integer.toString(zone.number())).toList().toString());
        metadata.put("resolvedFareScale", fareScaleResolution.fareScale().value());
        metadata.put("fareScaleRuleId", fareScaleResolution.ruleId());
        metadata.put("tariffAttributes", StationEvidence.encodeIds(route.tariffAttributes().stream().sorted().toList()));
        metadata.put("enRouteStations", StationEvidence.encodeStations(route.enRouteStations()));
        metadata.put("configuredQualificationRequirementGroups", evidenceGroups(requiredEvidenceGroups(route)));
        return metadata;
    }

    private static void putSingleFareMetadata(
            Map<String, String> metadata,
            Map<PeakStatus, Money> faresByPeakStatus,
            Map<PeakStatus, FareResolution> resolutionsByPeakStatus,
            Map<PeakStatus, String> travelcardTreatmentByPeakStatus
    ) {
        metadata.put("fareValues", fareValues(faresByPeakStatus));
        metadata.put(FareMetadata.FARE_SOURCE, commonValue(resolutionsByPeakStatus, FareResolution::source)
                .orElseGet(() -> fareSourcesByPeakStatus(resolutionsByPeakStatus)));
        metadata.put(FareMetadata.TRAVELCARD_TREATMENT, commonValue(travelcardTreatmentByPeakStatus)
                .orElseGet(() -> peakStatusStringMap(travelcardTreatmentByPeakStatus)));
        metadata.put("requiredStations", StationEvidence.encodeStations(stationsInGroups(allGroups(resolutionsByPeakStatus))));
        metadata.put("qualificationRequirementGroups", evidenceGroups(allGroups(resolutionsByPeakStatus)));
        metadata.put("routeDemonstrationStations", StationEvidence.encodeStations(stationsInGroups(allGroups(resolutionsByPeakStatus))));
        metadata.put("routeDemonstrationMethods", evidenceMethods(allGroups(resolutionsByPeakStatus)));
        metadata.put("routeDemonstrationMethodsByStation", evidenceMethodsByStation(allGroups(resolutionsByPeakStatus)));
        for (PeakStatus peakStatus : PeakStatus.values()) {
            FareResolution resolution = resolutionsByPeakStatus.get(peakStatus);
            if (resolution == null) {
                continue;
            }
            metadata.put(FareMetadata.FARE_SOURCE + "." + peakStatus.name(), resolution.source());
            metadata.put(FareMetadata.TRAVELCARD_TREATMENT + "." + peakStatus.name(), travelcardTreatmentByPeakStatus.get(peakStatus));
            metadata.put("qualificationRequirementGroups." + peakStatus.name(), evidenceGroups(resolution.qualificationRequirementGroups()));
            metadata.put("routeDemonstrationMethods." + peakStatus.name(), evidenceMethods(resolution.qualificationRequirementGroups()));
            metadata.put("routeDemonstrationMethodsByStation." + peakStatus.name(), evidenceMethodsByStation(resolution.qualificationRequirementGroups()));
        }
    }

    private static List<RouteEvidenceRequirementGroup> requiredEvidenceGroups(FareRouteCandidate route) {
        List<RouteEvidenceRequirementGroup> result = new ArrayList<>();
        for (RouteEvidenceRequirementGroup group : route.evidenceRequirementGroups()) {
            List<RouteEvidenceRequirement> requirements = group.requirements().stream()
                    .filter(RouteEvidenceRequirement::required)
                    .toList();
            if (!requirements.isEmpty()) {
                result.add(new RouteEvidenceRequirementGroup(group.id(), requirements));
            }
        }
        return List.copyOf(result);
    }

    private static List<RouteEvidenceRequirementGroup> singletonEvidenceGroups(GeneratedRouteCandidate route, Set<StationId> stations) {
        List<RouteEvidenceRequirementGroup> groups = new ArrayList<>();
        for (StationId station : sortedStations(stations)) {
            Set<RouteEvidenceMethod> methods = generatedEvidenceMethods(route, station);
            if (methods.isEmpty()) {
                continue;
            }
            groups.add(new RouteEvidenceRequirementGroup(
                    station.value(),
                    List.of(new RouteEvidenceRequirement(station, methods, true, false))
            ));
        }
        return List.copyOf(groups);
    }

    private static Set<RouteEvidenceMethod> generatedEvidenceMethods(GeneratedRouteCandidate route, StationId station) {
        Set<RouteEvidenceMethod> result = new HashSet<>();
        for (String method : route.routeDemonstrationMethodsByStation().getOrDefault(station, Set.of())) {
            result.add(RouteEvidenceMethod.valueOf(method));
        }
        return Set.copyOf(result);
    }

    private static boolean containsPinkEvidence(List<RouteEvidenceRequirementGroup> groups) {
        for (RouteEvidenceRequirementGroup group : groups) {
            for (RouteEvidenceRequirement requirement : group.requirements()) {
                if (requirement.required() && requirement.methods().contains(RouteEvidenceMethod.PINK_READER)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<RouteEvidenceRequirementGroup> allGroups(Map<PeakStatus, FareResolution> resolutionsByPeakStatus) {
        Map<EvidenceGroupKey, RouteEvidenceRequirementGroup> result = new java.util.LinkedHashMap<>();
        for (PeakStatus peakStatus : PeakStatus.values()) {
            FareResolution resolution = resolutionsByPeakStatus.get(peakStatus);
            if (resolution == null) {
                continue;
            }
            for (RouteEvidenceRequirementGroup group : resolution.qualificationRequirementGroups()) {
                result.putIfAbsent(evidenceGroupKey(group), group);
            }
        }
        return List.copyOf(result.values());
    }

    private record EvidenceGroupKey(String id, Set<StationId> stations, String methods) {
    }

    private static EvidenceGroupKey evidenceGroupKey(RouteEvidenceRequirementGroup group) {
        return new EvidenceGroupKey(group.id(), stationsInGroup(group), evidenceMethods(List.of(group)));
    }

    private static Set<StationId> stationsInGroups(List<RouteEvidenceRequirementGroup> groups) {
        Set<StationId> result = new HashSet<>();
        for (RouteEvidenceRequirementGroup group : groups) {
            result.addAll(stationsInGroup(group));
        }
        return Set.copyOf(result);
    }

    private static Set<StationId> stationsInGroup(RouteEvidenceRequirementGroup group) {
        Set<StationId> result = new HashSet<>();
        for (RouteEvidenceRequirement requirement : group.requirements()) {
            if (requirement.required()) {
                result.add(requirement.station());
            }
        }
        return Set.copyOf(result);
    }

    private static String evidenceGroups(List<RouteEvidenceRequirementGroup> groups) {
        return StationEvidence.encodeGroups(groups.stream().map(DefaultFareFinderCore::stationsInGroup).toList());
    }

    private static String evidenceMethods(List<RouteEvidenceRequirementGroup> groups) {
        TreeSet<String> result = new TreeSet<>();
        for (RouteEvidenceRequirementGroup group : groups) {
            for (RouteEvidenceRequirement requirement : group.requirements()) {
                for (RouteEvidenceMethod method : requirement.methods()) {
                    result.add(method.name());
                }
            }
        }
        return result.toString();
    }

    private static String evidenceMethodsByStation(List<RouteEvidenceRequirementGroup> groups) {
        Map<String, Set<String>> values = new java.util.TreeMap<>();
        for (RouteEvidenceRequirementGroup group : groups) {
            for (RouteEvidenceRequirement requirement : group.requirements()) {
                Set<String> methods = new TreeSet<>();
                for (RouteEvidenceMethod method : requirement.methods()) {
                    methods.add(method.name());
                }
                values.computeIfAbsent(requirement.station().value(), ignored -> new TreeSet<>()).addAll(methods);
            }
        }
        if (values.keySet().stream().anyMatch(id -> StationEvidence.needsQuoting(id) || id.contains("="))) {
            JsonObject byStation = new JsonObject();
            values.forEach((station, methods) -> {
                JsonArray list = new JsonArray();
                methods.forEach(list::add);
                byStation.add(station, list);
            });
            return byStation.toString();
        }
        return values.toString();
    }

    private static String fareValues(Map<PeakStatus, Money> faresByPeakStatus) {
        Map<PeakStatus, String> values = new EnumMap<>(PeakStatus.class);
        for (Map.Entry<PeakStatus, Money> entry : faresByPeakStatus.entrySet()) {
            values.put(entry.getKey(), Long.toString(entry.getValue().pence()));
        }
        return peakStatusStringMap(values);
    }

    private static String fareSourcesByPeakStatus(Map<PeakStatus, FareResolution> resolutionsByPeakStatus) {
        Map<PeakStatus, String> values = new EnumMap<>(PeakStatus.class);
        for (Map.Entry<PeakStatus, FareResolution> entry : resolutionsByPeakStatus.entrySet()) {
            values.put(entry.getKey(), entry.getValue().source());
        }
        return peakStatusStringMap(values);
    }

    private static <T> Optional<String> commonValue(Map<PeakStatus, T> values) {
        return commonValue(values, Object::toString);
    }

    private static <T> Optional<String> commonValue(Map<PeakStatus, T> values, java.util.function.Function<T, String> formatter) {
        String common = null;
        for (PeakStatus peakStatus : PeakStatus.values()) {
            T value = values.get(peakStatus);
            if (value == null) {
                continue;
            }
            String formatted = formatter.apply(value);
            if (common == null) {
                common = formatted;
            } else if (!common.equals(formatted)) {
                return Optional.empty();
            }
        }
        return Optional.ofNullable(common);
    }

    private static String peakStatusStringMap(Map<PeakStatus, String> values) {
        List<String> result = new ArrayList<>();
        for (PeakStatus peakStatus : PeakStatus.values()) {
            String value = values.get(peakStatus);
            if (value != null) {
                result.add(peakStatus.name() + "=" + value);
            }
        }
        return String.join(";", result);
    }

    private static String durationMap(Map<TimeCategory, Duration> durationsByTimeCategory) {
        Map<TimeCategory, String> values = new EnumMap<>(TimeCategory.class);
        for (Map.Entry<TimeCategory, Duration> entry : durationsByTimeCategory.entrySet()) {
            values.put(entry.getKey(), Long.toString(entry.getValue().toSeconds()));
        }
        return timeCategoryMap(values);
    }

    private static Map<TimeCategory, String> generatedMjtSources(Map<TimeCategory, MaximumJourneyTimeOverride> overrides) {
        Map<TimeCategory, String> result = new EnumMap<>(TimeCategory.class);
        for (TimeCategory timeCategory : TimeCategory.values()) {
            result.put(timeCategory, overrides.containsKey(timeCategory) ? "PAIR_OVERRIDE" : "GENERATED");
        }
        return result;
    }

    private static Map<TimeCategory, String> explicitMjtSources(
            Map<TimeCategory, MaximumJourneyTimeOverride> pairOverrides,
            List<FareRouteCandidate> routes,
            Map<TimeCategory, Duration> durations
    ) {
        Map<TimeCategory, String> result = new EnumMap<>(TimeCategory.class);
        for (TimeCategory timeCategory : TimeCategory.values()) {
            if (pairOverrides.containsKey(timeCategory)) {
                result.put(timeCategory, "PAIR_OVERRIDE");
            } else if (durations.containsKey(timeCategory) && routes.stream().anyMatch(route ->
                    durations.get(timeCategory).equals(route.mjtOverrideByTimeCategory().get(timeCategory)))) {
                result.put(timeCategory, "CANDIDATE_OVERRIDE");
            } else {
                result.put(timeCategory, "CATALOGUE");
            }
        }
        return result;
    }

    private static Map<TimeCategory, String> filterByReturnedDurations(
            Map<TimeCategory, String> sources,
            Map<TimeCategory, Duration> durations
    ) {
        Map<TimeCategory, String> result = new EnumMap<>(TimeCategory.class);
        for (TimeCategory timeCategory : durations.keySet()) {
            String source = sources.get(timeCategory);
            if (source != null) {
                result.put(timeCategory, source);
            }
        }
        return result;
    }

    private static String timeCategoryMap(Map<TimeCategory, String> values) {
        List<String> result = new ArrayList<>();
        for (TimeCategory timeCategory : TimeCategory.values()) {
            String value = values.get(timeCategory);
            if (value != null) {
                result.add(timeCategory.name() + "=" + value);
            }
        }
        return String.join(";", result);
    }

    private static Comparator<Candidate<SingleFareValue>> singleFareCandidateComparator() {
        return Comparator
                .comparingLong((Candidate<SingleFareValue> candidate) -> minimumFare(candidate.value()))
                .thenComparing(candidate -> !"DEFAULT".equals(candidate.qualificationMetadata().get(FareMetadata.ROUTING_TYPE)))
                .thenComparing(candidate -> candidate.qualificationMetadata().getOrDefault("candidateId", ""));
    }

    private static long minimumFare(SingleFareValue value) {
        return value.faresByPeakStatus().values().stream()
                .mapToLong(Money::pence)
                .min()
                .orElse(Long.MAX_VALUE);
    }

    private static Comparator<Candidate<Money>> moneyCandidateComparator() {
        return Comparator
                .comparingLong((Candidate<Money> candidate) -> candidate.value().pence())
                .thenComparing(candidate -> peakSort(candidate.qualificationMetadata().get(FareMetadata.PEAK_STATUS)))
                .thenComparing(candidate -> !"DEFAULT".equals(candidate.qualificationMetadata().get(FareMetadata.ROUTING_TYPE)))
                .thenComparing(candidate -> candidate.qualificationMetadata().getOrDefault("candidateId", ""));
    }

    private static int peakSort(String peakStatus) {
        return "PEAK".equals(peakStatus) ? 0 : 1;
    }

    private static List<StationId> sortedStations(Set<StationId> stations) {
        return stations.stream()
                .sorted(Comparator.comparing(StationId::value))
                .toList();
    }

    private static String capWindows(List<CapApplicabilityWindow> windows) {
        List<String> values = new ArrayList<>();
        for (CapApplicabilityWindow window : windows) {
            values.add(window.ruleId() + ":" + window.startRailwayTime() + "-" + window.endRailwayTime()
                    + ":" + window.eligibleJourneys());
        }
        return values.toString();
    }

    private static String capApplicabilityDetails(List<CapApplicabilityWindow> windows, FareDataIndex index) {
        JsonArray details = new JsonArray();
        for (CapApplicabilityWindow window : windows) {
            JsonObject detail = new JsonObject();
            detail.addProperty("start", window.startRailwayTime().toString());
            detail.addProperty("end", window.endRailwayTime().toString());
            detail.addProperty("endNextDay", !window.endRailwayTime().isAfter(window.startRailwayTime()));
            JsonArray journeys = new JsonArray();
            window.eligibleJourneys().stream().map(value -> value.kind().name()).distinct().sorted()
                    .forEach(journeys::add);
            detail.add("journeys", journeys);
            JsonArray peakStatuses = new JsonArray();
            window.farePeakStatuses().stream().sorted().forEach(peakStatuses::add);
            detail.add("farePeakStatuses", peakStatuses);
            JsonArray origins = new JsonArray();
            for (String stationId : capOriginIds(window, index)) {
                Station station = index.stationsById().get(new StationId(stationId));
                origins.add(station == null ? stationId : station.name());
            }
            detail.add("origins", origins);
            details.add(detail);
        }
        return details.toString();
    }

    private static String capApplicabilityRules(List<CapApplicabilityWindow> windows, FareDataIndex index) {
        List<String> values = new ArrayList<>();
        for (CapApplicabilityWindow window : windows) {
            values.add(CapRuleIdentifiers.encode(window.ruleId())
                    + "|" + window.startRailwayTime()
                    + "|" + window.endRailwayTime()
                    + "|" + sortedValues(window.farePeakStatuses())
                    + "|" + capJourneyKinds(window.eligibleJourneys())
                    + "|" + capOrigins(window, index));
        }
        return String.join(";", values);
    }

    private static String capJourneyKinds(List<CapJourneyApplicability> eligibleJourneys) {
        TreeSet<String> values = new TreeSet<>();
        for (CapJourneyApplicability journey : eligibleJourneys) {
            values.add(journey.kind().name());
        }
        return String.join(",", values);
    }

    private static String capOrigins(CapApplicabilityWindow window, FareDataIndex index) {
        TreeSet<String> values = capOriginIds(window, index);
        return values.isEmpty() ? "*" : values.stream().map(CapRuleIdentifiers::encode).collect(Collectors.joining(","));
    }

    private static TreeSet<String> capOriginIds(CapApplicabilityWindow window, FareDataIndex index) {
        TreeSet<String> values = new TreeSet<>();
        for (StationId station : window.originStations()) {
            values.add(station.value());
        }
        for (StationGroupId stationGroupId : window.originStationGroups()) {
            StationGroup stationGroup = index.stationGroupsById().get(stationGroupId);
            if (stationGroup == null) {
                continue;
            }
            for (StationId station : stationGroup.stations()) {
                values.add(station.value());
            }
        }
        return values;
    }

    private static String sortedValues(Set<String> values) {
        return String.join(",", new TreeSet<>(values));
    }

    private static String eligibleJourneys(List<CapApplicabilityWindow> windows) {
        TreeSet<String> values = new TreeSet<>();
        for (CapApplicabilityWindow window : windows) {
            for (CapJourneyApplicability journey : window.eligibleJourneys()) {
                values.add(journey.kind().name() + ":" + journey.capZoneCondition().name());
            }
        }
        return values.toString();
    }

    private static Map<TimeCategory, MaximumJourneyTimeOverride> overridesByCategory(
            FareDataIndex index,
            StationId origin,
            StationId destination
    ) {
        Map<TimeCategory, MaximumJourneyTimeOverride> result = new EnumMap<>(TimeCategory.class);
        for (MaximumJourneyTimeOverride override : index.maximumJourneyTimeOverridesByPair().getOrDefault(
                new FareRoutePairKey(origin, destination),
                List.of()
        )) {
            result.put(override.timeCategory(), override);
        }
        return result;
    }

    private record FareResolution(Money amount, String source, List<RouteEvidenceRequirementGroup> qualificationRequirementGroups) {
        private FareResolution {
            qualificationRequirementGroups = qualificationRequirementGroups == null ? List.of() : List.copyOf(qualificationRequirementGroups);
        }
    }
}
