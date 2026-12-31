package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeSet;

public final class RouteGenerator {
    private static final int SEARCH_PATH_MULTIPLIER = 8;
    private static final int MAX_EDGE_REVISITS = 1;

    public List<GeneratedRouteCandidate> generate(FareDataSnapshot snapshot, StationId origin, StationId destination) {
        FareDataIndex index = snapshot.index();
        if (!index.stationsById().containsKey(origin) || !index.stationsById().containsKey(destination)) {
            return List.of();
        }

        List<NetworkNode> starts = nodesForStation(index, origin);
        Set<NetworkNodeId> targetNodeIds = new HashSet<>();
        for (NetworkNode node : nodesForStation(index, destination)) {
            targetNodeIds.add(node.id());
        }
        if (starts.isEmpty() || targetNodeIds.isEmpty()) {
            return List.of();
        }

        RouteGenerationPolicy policy = snapshot.transportNetwork().routeGenerationPolicy();
        List<PathState> found = new ArrayList<>();
        // Reuse each node's sorted edges only within this search and its snapshot.
        Map<NetworkNodeId, List<PathStep>> outgoing = new HashMap<>();
        PriorityQueue<SearchPath> queue = new PriorityQueue<>(Comparator
                .comparingInt(SearchPath::weight)
                .thenComparing(SearchPath::signature));
        for (NetworkNode start : starts) {
            queue.add(SearchPath.start(start));
        }

        int searchLimit = Math.max(1, policy.maxAlternatives() + 1) * SEARCH_PATH_MULTIPLIER;
        int expansionLimit = Math.max(32, searchLimit * Math.max(4, index.networkNodesById().size() + 1));
        int expansions = 0;
        while (!queue.isEmpty() && found.size() < searchLimit && expansions < expansionLimit) {
            SearchPath current = queue.poll();
            expansions++;
            if (targetNodeIds.contains(current.node().id()) && current.step() != null) {
                found.add(current.materialize());
                continue;
            }
            List<PathStep> steps = outgoing.computeIfAbsent(current.node().id(),
                    unused -> outgoingSteps(index, current.node()));
            for (PathStep step : steps) {
                if (current.edgeUseCount(step.token()) >= MAX_EDGE_REVISITS) {
                    continue;
                }
                if (current.nodeVisitCount(step.to().id()) > 1) {
                    continue;
                }
                queue.add(current.advance(step));
            }
        }

        if (found.isEmpty()) {
            return List.of();
        }

        found.sort(defaultPathComparator());
        PathState defaultPath = selectDefaultPath(found, policy, index, origin, destination);
        int defaultTransfers = defaultPath.transferEdgesUsed().size() + defaultPath.osiLinksUsed().size();
        List<GeneratedRouteCandidate> candidates = new ArrayList<>();
        candidates.add(toCandidate(origin, destination, RoutingType.DEFAULT, defaultPath, index));

        Set<String> retainedSignatures = new HashSet<>();
        retainedSignatures.add(defaultPath.signature());
        for (int i = 0; i < found.size() && candidates.size() <= policy.maxAlternatives(); i++) {
            PathState path = found.get(i);
            if (!retainedSignatures.add(path.signature())) {
                continue;
            }
            if (path.weight() > Math.ceil(defaultPath.weight() * policy.maxWeightRatioToDefault())) {
                continue;
            }
            int transfers = path.transferEdgesUsed().size() + path.osiLinksUsed().size();
            if (transfers > defaultTransfers + policy.maxAdditionalTransfers()) {
                continue;
            }
            if (path.osiLinksUsed().size() > policy.maxOsiLinks()) {
                continue;
            }
            if (policy.requireObservableEvidenceForAlternativeFare() && path.demonstrationStations().isEmpty()) {
                continue;
            }
            candidates.add(toCandidate(origin, destination, RoutingType.ALTERNATIVE, path, index));
        }

        candidates.sort(Comparator
                .comparing((GeneratedRouteCandidate candidate) -> candidate.routingType() != RoutingType.DEFAULT)
                .thenComparing(candidate -> candidate.routingType().ordinal())
                .thenComparing(candidate -> candidate.zonesTraversed().numbers().toString())
                .thenComparingInt(GeneratedRouteCandidate::pathWeight)
                .thenComparing(GeneratedRouteCandidate::pathSignature));
        return List.copyOf(candidates);
    }

    private static PathState selectDefaultPath(
            List<PathState> found,
            RouteGenerationPolicy policy,
            FareDataIndex index,
            StationId origin,
            StationId destination
    ) {
        // The stored LOWEST_WEIGHT strategy uses weight to bound representative-fare
        // selection and to break ties. Existing snapshots keep their strategy name.
        if (!"LOWEST_WEIGHT".equals(policy.defaultPathStrategy())) {
            throw new SnapshotValidationException("unsupported default path strategy: " + policy.defaultPathStrategy());
        }
        // Paths without route evidence come first, already sorted in tie-break order.
        PathState best = found.get(0);
        if (found.size() == 1 || !found.get(1).demonstrationStations().isEmpty()) {
            return best;
        }

        // Compare standard adult off-peak fares without a Travelcard for every passenger.
        // A station-pair price displaces every table row equally, so graph order wins.
        if (index.stationPairFaresByKey().containsKey(
                new StationPairFareKey(origin, destination, DiscountEntitlement.ADULT, PeakStatus.OFF_PEAK))) {
            return best;
        }
        double weightLimit = Math.ceil(best.weight() * policy.maxWeightRatioToDefault());
        Money lowest = null;
        for (PathState path : found) {
            if (!path.demonstrationStations().isEmpty() || path.weight() > weightLimit) {
                break;
            }
            // A link between gatelines can supply journey timing without any fare-bearing leg.
            if (path.serviceEdgesUsed().isEmpty()) {
                continue;
            }
            FareScaleResolution scale = FareScaleResolver.resolveRules(
                    index.fareScaleRulesByPriority(), path.tariffAttributes(), path.signature());
            Money amount = index.fareTableByKey().get(new FareTableKey(
                    path.zonesTraversed(), scale.fareScale(), DiscountEntitlement.ADULT, PeakStatus.OFF_PEAK));
            if (amount != null && (lowest == null || amount.compareTo(lowest) < 0)) {
                best = path;
                lowest = amount;
            }
        }
        return best;
    }

    private static Comparator<PathState> defaultPathComparator() {
        return Comparator
                .comparing((PathState path) -> !path.demonstrationStations().isEmpty())
                .thenComparingInt(PathState::weight)
                .thenComparingInt(path -> path.osiLinksUsed().size())
                .thenComparingInt(path -> path.transferEdgesUsed().size())
                .thenComparing(PathState::signature);
    }

    private static List<NetworkNode> nodesForStation(FareDataIndex index, StationId stationId) {
        List<NetworkNode> result = new ArrayList<>();
        for (NetworkNode node : index.networkNodesById().values()) {
            if (node.inService() && node.station().equals(stationId)) {
                result.add(node);
            }
        }
        result.sort(Comparator.comparing(node -> node.id().value()));
        return result;
    }

    private static List<PathStep> outgoingSteps(FareDataIndex index, NetworkNode from) {
        List<PathStep> result = new ArrayList<>();
        for (ServiceEdge edge : index.serviceEdgesByNode().getOrDefault(from.id(), List.of())) {
            NetworkNodeId toId = edge.fromNode().equals(from.id()) ? edge.toNode() : edge.fromNode();
            if (edge.directional() && !edge.fromNode().equals(from.id())) {
                continue;
            }
            NetworkNode to = index.networkNodesById().get(toId);
            result.add(PathStep.service(edge, to));
        }
        for (TransferEdge edge : index.transferEdgesByNode().getOrDefault(from.id(), List.of())) {
            NetworkNodeId toId = edge.fromNode().equals(from.id()) ? edge.toNode() : edge.fromNode();
            if (edge.directional() && !edge.fromNode().equals(from.id())) {
                continue;
            }
            NetworkNode to = index.networkNodesById().get(toId);
            result.add(PathStep.transfer(edge, to, index.pinkReadersByTransferEdge().getOrDefault(edge.id(), List.of())));
        }
        for (OsiLink link : index.osiLinksByStation().getOrDefault(from.station(), List.of())) {
            StationId targetStation;
            if (link.fromStation().equals(from.station())) {
                targetStation = link.toStation();
            } else if (!link.directional() && link.toStation().equals(from.station())) {
                targetStation = link.fromStation();
            } else {
                continue;
            }
            for (NetworkNode targetNode : nodesForStation(index, targetStation)) {
                result.add(PathStep.osi(link, targetNode));
            }
        }
        result.sort(Comparator.comparing(PathStep::token));
        return result;
    }

    private static GeneratedRouteCandidate toCandidate(
            StationId origin,
            StationId destination,
            RoutingType routingType,
            PathState path,
            FareDataIndex index
    ) {
        List<StationId> pathStations = new ArrayList<>();
        StationId previous = null;
        for (NetworkNodeId nodeId : path.nodesVisited()) {
            NetworkNode node = index.networkNodesById().get(nodeId);
            if (node != null && !node.station().equals(previous)) {
                pathStations.add(node.station());
                previous = node.station();
            }
        }
        return new GeneratedRouteCandidate(
                origin,
                destination,
                routingType,
                path.signature(),
                pathStations,
                path.serviceEdgesUsed(),
                path.transferEdgesUsed(),
                path.osiLinksUsed(),
                path.zonesTraversed(),
                path.zoneSequence(),
                path.tariffAttributes(),
                path.demonstrationStations(),
                path.demonstrationMethods(),
                path.demonstrationMethodsByStation(),
                path.weight()
        );
    }

    private record PathStep(
            NetworkNode to,
            String token,
            int weight,
            ServiceEdge serviceEdge,
            TransferEdge transferEdge,
            OsiLink osiLink,
            List<PinkReaderLocation> pinkReaders
    ) {
        static PathStep service(ServiceEdge edge, NetworkNode to) {
            return new PathStep(to, "S:" + FareMetadata.component(edge.id()), edge.weight(), edge, null, null, List.of());
        }

        static PathStep transfer(TransferEdge edge, NetworkNode to, List<PinkReaderLocation> pinkReaders) {
            return new PathStep(to, "T:" + FareMetadata.component(edge.id()), edge.weight(), null, edge, null, pinkReaders);
        }

        static PathStep osi(OsiLink link, NetworkNode to) {
            return new PathStep(to, "O:" + FareMetadata.component(link.id()) + ">" + FareMetadata.component(to.id().value()),
                    link.weight(), null, null, link, List.of());
        }
    }

    // The queue needs only the ordering keys and the chain for revisit checks.
    // Build zones, tariff attributes and evidence in travel order once a path reaches its target.
    private record SearchPath(NetworkNode node, SearchPath previous, PathStep step, int weight, String signature) {
        static SearchPath start(NetworkNode node) {
            return new SearchPath(node, null, null, 0, "");
        }

        SearchPath advance(PathStep next) {
            return new SearchPath(next.to(), this, next, weight + next.weight(),
                    step == null ? next.token() : signature + "|" + next.token());
        }

        int edgeUseCount(String token) {
            int count = 0;
            for (SearchPath f = this; f.step != null; f = f.previous) {
                if (f.step.token().equals(token)) {
                    count++;
                }
            }
            return count;
        }

        int nodeVisitCount(NetworkNodeId id) {
            int count = 0;
            for (SearchPath f = this; f != null; f = f.previous) {
                if (f.node.id().equals(id)) {
                    count++;
                }
            }
            return count;
        }

        PathState materialize() {
            ArrayDeque<PathStep> path = new ArrayDeque<>();
            SearchPath start = this;
            while (start.step != null) {
                path.push(start.step);
                start = start.previous;
            }
            PathState result = PathState.start(start.node);
            for (PathStep edge : path) {
                result = result.advance(edge);
            }
            return result;
        }
    }

    private record PathState(
            NetworkNode node,
            List<NetworkNodeId> nodesVisited,
            List<String> edgeTokens,
            List<String> serviceEdgesUsed,
            List<String> transferEdgesUsed,
            List<String> osiLinksUsed,
            ZoneSet zonesTraversed,
            List<Zone> zoneSequence,
            Set<String> tariffAttributes,
            Set<StationId> demonstrationStations,
            Set<String> demonstrationMethods,
            Map<StationId, Set<String>> demonstrationMethodsByStation,
            int weight
    ) {
        static PathState start(NetworkNode node) {
            return new PathState(
                    node,
                    List.of(node.id()),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    ZoneSet.empty(),
                    List.of(),
                    Set.of(),
                    Set.of(),
                    Set.of(),
                    Map.of(),
                    0
            );
        }

        PathState advance(PathStep step) {
            List<NetworkNodeId> nextNodes = new ArrayList<>(nodesVisited);
            nextNodes.add(step.to().id());

            List<String> nextTokens = new ArrayList<>(edgeTokens);
            nextTokens.add(step.token());

            List<String> nextServiceEdges = new ArrayList<>(serviceEdgesUsed);
            List<String> nextTransferEdges = new ArrayList<>(transferEdgesUsed);
            List<String> nextOsiLinks = new ArrayList<>(osiLinksUsed);
            ZoneSet nextZones = zonesTraversed;
            List<Zone> nextZoneSequence = new ArrayList<>(zoneSequence);
            Set<String> nextTariffAttributes = new TreeSet<>(tariffAttributes);
            Set<StationId> nextDemonstrationStations = new HashSet<>(demonstrationStations);
            Set<String> nextDemonstrationMethods = new TreeSet<>(demonstrationMethods);
            Map<StationId, Set<String>> nextMethodsByStation = mutableMethods(demonstrationMethodsByStation);

            if (step.serviceEdge() != null) {
                nextServiceEdges.add(step.serviceEdge().id());
                nextZones = nextZones.union(step.serviceEdge().zonesTraversed());
                nextZoneSequence.addAll(step.serviceEdge().zoneSequence());
                nextTariffAttributes.addAll(step.serviceEdge().tariffAttributes());
            }
            if (step.transferEdge() != null) {
                nextTransferEdges.add(step.transferEdge().id());
                for (PinkReaderLocation pinkReader : step.pinkReaders()) {
                    nextDemonstrationStations.add(pinkReader.demonstratesStation());
                    nextDemonstrationMethods.add("PINK_READER");
                    nextMethodsByStation.computeIfAbsent(pinkReader.demonstratesStation(), unused -> new TreeSet<>()).add("PINK_READER");
                }
            }
            if (step.osiLink() != null) {
                nextOsiLinks.add(step.osiLink().id());
                if (step.osiLink().routeDemonstrationEligible()) {
                    for (StationId station : step.osiLink().demonstratesStations()) {
                        nextDemonstrationStations.add(station);
                        nextDemonstrationMethods.add("OSI");
                        nextMethodsByStation.computeIfAbsent(station, unused -> new TreeSet<>()).add("OSI");
                    }
                }
            }

            return new PathState(
                    step.to(),
                    List.copyOf(nextNodes),
                    List.copyOf(nextTokens),
                    List.copyOf(nextServiceEdges),
                    List.copyOf(nextTransferEdges),
                    List.copyOf(nextOsiLinks),
                    nextZones,
                    List.copyOf(nextZoneSequence),
                    Set.copyOf(nextTariffAttributes),
                    Set.copyOf(nextDemonstrationStations),
                    Set.copyOf(nextDemonstrationMethods),
                    freezeMethods(nextMethodsByStation),
                    weight + step.weight()
            );
        }

        String signature() {
            return String.join("|", edgeTokens);
        }

        private static Map<StationId, Set<String>> mutableMethods(Map<StationId, Set<String>> input) {
            Map<StationId, Set<String>> result = new HashMap<>();
            for (Map.Entry<StationId, Set<String>> entry : input.entrySet()) {
                result.put(entry.getKey(), new TreeSet<>(entry.getValue()));
            }
            return result;
        }

        private static Map<StationId, Set<String>> freezeMethods(Map<StationId, Set<String>> input) {
            Map<StationId, Set<String>> result = new HashMap<>();
            for (Map.Entry<StationId, Set<String>> entry : input.entrySet()) {
                result.put(entry.getKey(), Set.copyOf(entry.getValue()));
            }
            return Map.copyOf(result);
        }
    }
}
