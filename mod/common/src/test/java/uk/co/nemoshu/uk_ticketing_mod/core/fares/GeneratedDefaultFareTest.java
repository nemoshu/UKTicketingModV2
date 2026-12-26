package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeneratedDefaultFareTest {
    private static final StationId A = new StationId("A");
    private static final StationId B = new StationId("B");
    private static final LocalDate DATE = LocalDate.of(2026, 6, 17);

    @Test
    void heavierCheaperPathSetsTheDefaultAndTheBoundsForAlternatives() {
        JsonObject data = parallelRoutes();
        var core = core(data);
        var fare = defaultFare(core, DiscountEntitlement.ADULT);
        assertEquals("S:A-B-lu", fare.qualificationMetadata().get("pathSignature"));
        assertEquals(Money.ofPence(300), fare.value().fare(PeakStatus.OFF_PEAK).orElseThrow());
        assertEquals(Money.ofPence(390), fare.value().fare(PeakStatus.PEAK).orElseThrow());

        // The pink-reader path weighs 7. It fits twice the chosen weight (4), but not twice 3.
        var routes = new RouteGenerator().generate(FareDataFixtures.snapshot(data.toString()), A, B);
        assertTrue(routes.stream().anyMatch(r -> r.pathSignature().contains("P-lu-to-nr")));
        assertTrue(routes.stream().noneMatch(r -> r.pathSignature().equals("S:A-B-nr")));
        var times = core.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(A, B, DATE));
        assertEquals(Duration.ofSeconds(6000), times.candidates().get(0).value()
                .duration(TimeCategory.WEEKDAY_DAYTIME).orElseThrow());
    }

    @Test
    void onlyComparePricesWithinTheWeightBoundOfTheLightestPathWithoutEvidence() {
        JsonObject data = parallelRoutes();
        var network = data.getAsJsonObject("transportNetwork");
        var lu = network.getAsJsonArray("serviceEdges").asList().stream()
                .map(edge -> edge.getAsJsonObject())
                .filter(edge -> edge.get("id").getAsString().equals("A-B-lu"))
                .findFirst().orElseThrow();

        // NR weighs 3. At ratio 2, a cheaper LU path is eligible up to and including 6.
        lu.addProperty("weight", 6);
        assertEquals("S:A-B-lu", defaultFare(core(data), DiscountEntitlement.ADULT)
                .qualificationMetadata().get("pathSignature"));
        for (int weight : List.of(7, 40, 400)) {
            lu.addProperty("weight", weight);
            var fare = defaultFare(core(data), DiscountEntitlement.ADULT);
            assertEquals("S:A-B-nr", fare.qualificationMetadata().get("pathSignature"));
            assertEquals(Money.ofPence(350), fare.value().fare(PeakStatus.OFF_PEAK).orElseThrow());
        }

        // The configured ratio 2.1 brings weight 7 back into range by rounding up 6.3.
        network.getAsJsonObject("routeGenerationPolicy").addProperty("maxWeightRatioToDefault", 2.1);
        lu.addProperty("weight", 7);
        assertEquals("S:A-B-lu", defaultFare(core(data), DiscountEntitlement.ADULT)
                .qualificationMetadata().get("pathSignature"));
    }

    @Test
    void representativeChoiceSurvivesReversedPeakAndDiscountPrices() {
        JsonObject data = parallelRoutes();
        row(data, 450).addProperty("amountPence", 100);
        var discounted = row(data, 300).deepCopy();
        discounted.addProperty("discount", "child");
        discounted.addProperty("amountPence", 170);
        var cheaper = discounted.deepCopy();
        cheaper.addProperty("fareScale", "nr_t");
        cheaper.addProperty("amountPence", 90);
        data.getAsJsonArray("fareTable").add(discounted);
        data.getAsJsonArray("fareTable").add(cheaper);

        var core = core(data);
        var adult = defaultFare(core, DiscountEntitlement.ADULT);
        var child = defaultFare(core, new DiscountEntitlement("child"));
        assertEquals(Money.ofPence(390), adult.value().fare(PeakStatus.PEAK).orElseThrow());
        assertEquals("S:A-B-lu", child.qualificationMetadata().get("pathSignature"));
        assertEquals(Money.ofPence(170), child.value().fare(PeakStatus.OFF_PEAK).orElseThrow());
        assertTrue(child.value().fare(PeakStatus.PEAK).isEmpty());
    }

    @Test
    void aPairOverrideOrEqualRepresentativeAmountsLeaveWeightInControl() {
        JsonObject data = parallelRoutes();
        data.add("stationPairFares", JsonParser.parseString(FareDataFixtures.withStationPairFare())
                .getAsJsonObject().get("stationPairFares"));
        var fare = defaultFare(core(data), DiscountEntitlement.ADULT);
        assertEquals("S:A-B-nr", fare.qualificationMetadata().get("pathSignature"));
        assertEquals(Money.ofPence(290), fare.value().fare(PeakStatus.OFF_PEAK).orElseThrow());

        data = parallelRoutes();
        row(data, 350).addProperty("amountPence", 300);
        assertEquals("S:A-B-nr", defaultFare(core(data), DiscountEntitlement.ADULT)
                .qualificationMetadata().get("pathSignature"));
    }

    @Test
    void determinedZeroBeatsMissingAndMissingOnBothFallsBackWithoutInventingAPrice() {
        JsonObject data = parallelRoutes();
        data.getAsJsonArray("fareTable").remove(row(data, 350));
        var lu = row(data, 300);
        lu.addProperty("amountPence", 0);
        var zero = defaultFare(core(data), DiscountEntitlement.ADULT);
        assertEquals(Money.ZERO, zero.value().fare(PeakStatus.OFF_PEAK).orElseThrow());

        data.getAsJsonArray("fareTable").remove(lu);
        var fallback = defaultFare(core(data), DiscountEntitlement.ADULT);
        assertEquals("S:A-B-nr", fallback.qualificationMetadata().get("pathSignature"));
        assertTrue(fallback.value().fare(PeakStatus.OFF_PEAK).isEmpty());
    }

    @Test
    void tiesUseTheSameSignatureInEitherEdgeOrder() {
        JsonObject data = parallelRoutes();
        row(data, 350).addProperty("amountPence", 300);
        var edges = data.getAsJsonObject("transportNetwork").getAsJsonArray("serviceEdges");
        edges.get(edges.size() - 1).getAsJsonObject().addProperty("weight", 4);
        assertEquals("S:A-B-lu", defaultFare(core(data), DiscountEntitlement.ADULT)
                .qualificationMetadata().get("pathSignature"));
        Collections.reverse(edges.asList());
        assertEquals("S:A-B-lu", defaultFare(core(data), DiscountEntitlement.ADULT)
                .qualificationMetadata().get("pathSignature"));
    }

    @Test
    void allPathsWithEvidenceStillUseTheLightestPath() {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var edges = data.getAsJsonObject("transportNetwork").getAsJsonArray("serviceEdges");
        edges.asList().removeIf(edge -> edge.getAsJsonObject().get("id").getAsString().equals("A-B-lu"));
        var routes = new RouteGenerator().generate(FareDataFixtures.snapshot(data.toString()), A, B);
        assertTrue(routes.size() >= 2);
        assertTrue(routes.stream().noneMatch(route -> route.routeDemonstrationStations().isEmpty()));
        var chosen = routes.stream().filter(route -> route.routingType() == RoutingType.DEFAULT).findFirst().orElseThrow();
        assertEquals(6, chosen.pathWeight());
        assertEquals(List.of("P-Q-osi"), chosen.osiLinksUsed());
    }

    @Test
    void sharedPathPrefixesKeepEvidenceAndEdgeOrderSeparate() {
        var snapshot = FareDataFixtures.snapshot(parallelRoutes().toString());
        var generator = new RouteGenerator();
        var routes = generator.generate(snapshot, A, B);
        assertEquals(List.of(
                "S:A-B-lu",
                "S:A-P-lu|O:P-Q-osi>Q-nr|S:Q-B-nr",
                "S:A-P-lu|T:P-lu-to-nr|S:P-B-nr",
                "S:A-P-lu|T:P-lu-to-nr|O:P-Q-osi>Q-nr|S:Q-B-nr"
        ), routes.stream().map(GeneratedRouteCandidate::pathSignature).toList());
        var pink = new StationId("P");
        var interchange = new StationId("Q");
        assertEquals(Map.of(), routes.get(0).routeDemonstrationMethodsByStation());
        assertEquals(Map.of(interchange, Set.of("OSI")), routes.get(1).routeDemonstrationMethodsByStation());
        assertEquals(Map.of(pink, Set.of("PINK_READER")), routes.get(2).routeDemonstrationMethodsByStation());
        assertEquals(Map.of(pink, Set.of("PINK_READER"), interchange, Set.of("OSI")),
                routes.get(3).routeDemonstrationMethodsByStation());
        assertEquals(List.of(A, pink, interchange, B), routes.get(3).pathStations());
        assertEquals(List.of("A-P-lu", "Q-B-nr"), routes.get(3).serviceEdgesUsed());
        assertEquals(8, routes.get(3).pathWeight());

        var reverse = generator.generate(snapshot, B, A);
        assertEquals(List.of(B, pink, A), reverse.get(1).pathStations());
        assertEquals(routes, generator.generate(snapshot, A, B));
    }

    private static JsonObject parallelRoutes() {
        var data = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var edges = data.getAsJsonObject("transportNetwork").getAsJsonArray("serviceEdges");
        edges.add(JsonParser.parseString("""
                {"id":"A-B-nr","fromNode":"A-lu","toNode":"B-nr","directional":false,
                 "serviceGroup":"nr","zonesTraversed":[1,2,3],"zoneSequence":[1,2,3],
                 "weight":3,"tariffAttributes":["nr_required","tfl_lu_allowed"],"inService":true}
                """));
        return data;
    }

    private static JsonObject row(JsonObject data, int pence) {
        for (var element : data.getAsJsonArray("fareTable")) {
            var row = element.getAsJsonObject();
            if (row.get("amountPence").getAsInt() == pence) {
                return row;
            }
        }
        throw new AssertionError("Missing fixture fare " + pence);
    }

    private static DefaultFareFinderCore core(JsonObject data) {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot(data.toString()))));
    }

    private static Candidate<SingleFareValue> defaultFare(DefaultFareFinderCore core, DiscountEntitlement discount) {
        var result = core.querySingleFare(new SingleFareQuery(A, B, DATE, discount, TravelcardContext.NONE));
        var defaults = result.candidates().stream()
                .filter(c -> "DEFAULT".equals(c.qualificationMetadata().get("routingType"))).toList();
        assertEquals(1, defaults.size());
        return defaults.get(0);
    }
}
