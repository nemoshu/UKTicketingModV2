package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultFareFinderCoreTest {
    private static final LocalDate QUERY_DATE = LocalDate.of(2026, 6, 17);
    private static final DiscountEntitlement ADULT = DiscountEntitlement.ADULT;

    @TempDir
    Path tempDir;

    @Test
    void repositoryLoadsVersionedSnapshotsAndSelectsByDate() throws Exception {
        Path snapshots = tempDir.resolve("snapshots");
        Files.createDirectories(snapshots);
        Files.writeString(snapshots.resolve("2026-01-01.json"), FareDataFixtures.BASE_SNAPSHOT);
        Files.writeString(
                snapshots.resolve("2026-03-01.json"),
                FareDataFixtures.BASE_SNAPSHOT
                        .replace("\"snapshotId\": \"2026-01-01\"", "\"snapshotId\": \"2026-03-01\"")
                        .replace("\"validFrom\": \"2026-01-01\"", "\"validFrom\": \"2026-03-01\"")
                        .replace("\"amountPence\": 300", "\"amountPence\": 310")
        );
        Files.writeString(tempDir.resolve("index.json"), """
                {
                  "schemaVersion": 1,
                  "snapshots": [
                    {"snapshotId": "2026-01-01", "validFrom": "2026-01-01", "file": "snapshots/2026-01-01.json"},
                    {"snapshotId": "2026-03-01", "validFrom": "2026-03-01", "file": "snapshots/2026-03-01.json"}
                  ]
                }
                """);

        JsonFareDataRepository repository = new JsonFareDataRepository(tempDir);

        assertTrue(repository.snapshotFor(LocalDate.of(2025, 12, 31)).isEmpty());
        assertEquals("2026-01-01", repository.snapshotFor(LocalDate.of(2026, 2, 1)).orElseThrow().snapshotId());
        assertEquals("2026-03-01", repository.snapshotFor(LocalDate.of(2026, 3, 1)).orElseThrow().snapshotId());
    }

    @Test
    void rejectsMalformedSnapshotsDuplicateKeysAndBadReferences() {
        assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(FareDataFixtures.BASE_SNAPSHOT.replace("\"schemaVersion\": 1,", ""))
        );
        assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(FareDataFixtures.BASE_SNAPSHOT.replace(
                        "\"stationPairFares\": [],",
                        "\"stationPairFares\": ["
                                + "{\"origin\":\"A\",\"destination\":\"B\",\"discount\":\"adult\",\"peakStatus\":\"OFF_PEAK\",\"amountPence\":250},"
                                + "{\"origin\":\"A\",\"destination\":\"B\",\"discount\":\"adult\",\"peakStatus\":\"OFF_PEAK\",\"amountPence\":260}"
                                + "],"
                ))
        );
        assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(FareDataFixtures.BASE_SNAPSHOT.replace("\"station\": \"A\"", "\"station\": \"NO_SUCH_STATION\""))
        );
        assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(FareDataFixtures.BASE_SNAPSHOT.replace("\"amountPence\": 390", "\"amountPence\": -390"))
        );
    }

    @Test
    void invalidEnumValuesAreReportedAsSnapshotValidationFailures() {
        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(FareDataFixtures.BASE_SNAPSHOT.replace("\"capZoneCondition\": \"ANY\"", "\"capZoneCondition\": \"UNKNOWN\""))
        );

        assertTrue(exception.getMessage().contains("capZoneCondition"));
        assertTrue(exception.getMessage().contains("UNKNOWN"));
    }

    @Test
    void fareScalesIncludeCurrentPublicFamiliesAndResolveFromPathAttributes() {
        FareDataSnapshot snapshot = FareDataFixtures.snapshot();

        assertTrue(snapshot.index().fareScalesById().keySet().stream().anyMatch(id -> id.value().equals("tfl_eus")));
        assertTrue(snapshot.index().fareScalesById().keySet().stream().anyMatch(id -> id.value().equals("tfl_lu")));
        assertTrue(snapshot.index().fareScalesById().keySet().stream().anyMatch(id -> id.value().equals("tfl_ang")));
        assertTrue(snapshot.index().fareScalesById().keySet().stream().anyMatch(id -> id.value().equals("nr")));
        assertTrue(snapshot.index().fareScalesById().keySet().stream().anyMatch(id -> id.value().equals("nr_t")));

        QueryResult<SingleFareValue> result = core(snapshot).querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && "tfl_lu".equals(candidate.qualificationMetadata().get("resolvedFareScale"))));
        assertTrue(result.candidates().stream().anyMatch(candidate ->
                "ALTERNATIVE".equals(candidate.qualificationMetadata().get("routingType"))
                        && "nr_t".equals(candidate.qualificationMetadata().get("resolvedFareScale"))));
    }

    @Test
    void generatedRoutesUseServiceTransfersOsiAndPinkEvidenceButRespectReasonableness() {
        QueryResult<SingleFareValue> result = core().querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                candidate.qualificationMetadata().get("transferEdgesUsed").contains("P-lu-to-nr")
                        && candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("PINK_READER")
                        && candidate.qualificationMetadata().get("enRouteStations").contains("A")
                        && candidate.qualificationMetadata().get("enRouteStations").contains("P")
                        && candidate.qualificationMetadata().get("enRouteStations").contains("B")));
        assertTrue(result.candidates().stream().anyMatch(candidate ->
                candidate.qualificationMetadata().get("osiLinksUsed").contains("P-Q-osi")
                        && candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("OSI")));
        assertFalse(result.candidates().stream().anyMatch(candidate ->
                candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("ordinary transfer")));

        DefaultFareFinderCore restrictiveCore = core(FareDataFixtures.snapshot(FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"maxWeightRatioToDefault\": 2.0",
                "\"maxWeightRatioToDefault\": 1.1"
        )));
        QueryResult<SingleFareValue> restrictive = restrictiveCore.querySingleFare(singleFare("A", "B", TravelcardContext.NONE));
        assertFalse(restrictive.candidates().stream().anyMatch(candidate ->
                "ALTERNATIVE".equals(candidate.qualificationMetadata().get("routingType"))));
    }

    @Test
    void routeGeneratorMarksExactlyOneBenefitOfDoubtRouteAsDefault() {
        List<GeneratedRouteCandidate> routes = new RouteGenerator().generate(FareDataFixtures.snapshot(), station("A"), station("B"));
        List<GeneratedRouteCandidate> defaults = routes.stream()
                .filter(route -> route.routingType() == RoutingType.DEFAULT)
                .toList();

        assertEquals(1, defaults.size());
        assertEquals("S:A-B-lu", defaults.get(0).pathSignature());
        assertTrue(routes.stream().anyMatch(route ->
                route.routingType() == RoutingType.ALTERNATIVE
                        && route.pathSignature().contains("P-lu-to-nr")));
    }

    @Test
    void defaultRoutePrefersNoRouteDemonstrationEvenWhenObservableRouteIsFaster() {
        String slowerNoDemonstrationRoute = FareDataFixtures.BASE_SNAPSHOT.replaceFirst(
                "\"weight\": 4, \"tariffAttributes\": \\[\"tfl_lu_allowed\"\\], \"inService\": true",
                "\"weight\": 12, \"tariffAttributes\": [\"tfl_lu_allowed\"], \"inService\": true"
        );

        List<GeneratedRouteCandidate> routes = new RouteGenerator().generate(
                FareDataFixtures.snapshot(slowerNoDemonstrationRoute),
                station("A"),
                station("B")
        );
        GeneratedRouteCandidate defaultRoute = routes.stream()
                .filter(route -> route.routingType() == RoutingType.DEFAULT)
                .findFirst()
                .orElseThrow();

        assertEquals("S:A-B-lu", defaultRoute.pathSignature());
        assertEquals(12, defaultRoute.pathWeight());
        assertTrue(routes.stream().anyMatch(route ->
                route.routingType() == RoutingType.ALTERNATIVE
                        && route.pathWeight() < defaultRoute.pathWeight()
                        && !route.routeDemonstrationStations().isEmpty()));
    }

    @Test
    void optionalOsiWithParallelNoTouchTransferCannotBeRouteDemonstrationEvidence() {
        String invalid = FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"id\": \"P-Q-osi\", \"fromStation\": \"P\", \"toStation\": \"Q\"",
                "\"id\": \"P-P-osi\", \"fromStation\": \"P\", \"toStation\": \"P\""
        );

        assertThrows(SnapshotValidationException.class, () -> FareDataFixtures.snapshot(invalid));
    }

    @Test
    void unresolvedFareScaleFailsFastForGeneratedRoute() {
        String invalid = FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"permittedAttributes\": [\"tfl_lu_allowed\"]",
                "\"permittedAttributes\": []"
        );

        assertThrows(SnapshotValidationException.class, () -> core(FareDataFixtures.snapshot(invalid)).querySingleFare(singleFare("A", "B", TravelcardContext.NONE)));
    }

    @Test
    void singleFareUsesFareTableStationPairAndAlternativePrecedence() {
        QueryResult<SingleFareValue> tableResult = core().querySingleFare(singleFare("A", "B", TravelcardContext.NONE));
        assertTrue(tableResult.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(300))
                        && "FARE_TABLE".equals(candidate.qualificationMetadata().get("fareSource"))));

        QueryResult<SingleFareValue> stationPairResult = core(FareDataFixtures.snapshot(FareDataFixtures.withStationPairFare()))
                .querySingleFare(singleFare("A", "B", TravelcardContext.NONE));
        assertTrue(stationPairResult.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(290))
                        && "STATION_PAIR".equals(candidate.qualificationMetadata().get("fareSource.OFF_PEAK"))));

        assertTrue(tableResult.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(280))
                        && candidate.qualificationMetadata().get("requiredStations").contains("P")
                        && !candidate.qualificationMetadata().containsKey("requiredAnyStations")
                        && !candidate.qualificationMetadata().containsKey("requiredEvidenceMode")
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("fareSource"))));
        assertTrue(tableResult.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(330))
                        && candidate.qualificationMetadata().get("requiredStations").contains("Q")
                        && !candidate.qualificationMetadata().containsKey("requiredAnyStations")
                        && !candidate.qualificationMetadata().containsKey("requiredEvidenceMode")
                        && candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("OSI")));
    }

    @Test
    void alternativeFareRequiresEveryConfiguredStation() {
        QueryResult<SingleFareValue> result = core(FareDataFixtures.snapshot(FareDataFixtures.withLowerAlternativeRequiringPAndQ()))
                .querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(270))
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("fareSource.OFF_PEAK"))
                        && candidate.qualificationMetadata().get("requiredStations").contains("P")
                        && candidate.qualificationMetadata().get("requiredStations").contains("Q")
                        && !candidate.qualificationMetadata().containsKey("requiredAnyStations")));
    }

    @Test
    void alternativeFareDoesNotMatchPartialRouteDemonstration() {
        QueryResult<SingleFareValue> result = core(FareDataFixtures.snapshot(FareDataFixtures.withUnmatchedMultiStationAlternative()))
                .querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertFalse(result.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(270))
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("fareSource.OFF_PEAK"))));
    }

    @Test
    void pinkOnlyAlternativeAboveDefaultIsSuppressedButOsiHigherAlternativeIsReturned() {
        QueryResult<SingleFareValue> pinkHigher = core(FareDataFixtures.snapshot(FareDataFixtures.withPinkAlternativeAboveDefault()))
                .querySingleFare(singleFare("A", "B", TravelcardContext.NONE));
        assertFalse(pinkHigher.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(380))
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("fareSource.OFF_PEAK"))
                        && candidate.qualificationMetadata().get("requiredStations").contains("P")));

        QueryResult<SingleFareValue> result = core().querySingleFare(singleFare("A", "B", TravelcardContext.NONE));
        assertTrue(result.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(330))
                        && !candidate.qualificationMetadata().containsKey("requiredEvidenceMode")
                        && !candidate.qualificationMetadata().containsKey("requiredAnyStations")
                        && !candidate.qualificationMetadata().get("requiredStations").contains("P")
                        && candidate.qualificationMetadata().get("requiredStations").contains("Q")
                        && candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("OSI")));
    }

    @Test
    void higherAlternativeWithAnyPinkCapableGroupIsSuppressedAsOneRouting() {
        QueryResult<SingleFareValue> result = core(FareDataFixtures.snapshot(FareDataFixtures.withMixedPinkAndOsiHigherAlternative()))
                .querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertFalse(result.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(360))
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("fareSource.OFF_PEAK"))));
    }

    @Test
    void alternativeFareEqualToDefaultIsIgnoredBecauseItIsNotGenuinelyAlternative() {
        QueryResult<SingleFareValue> result = core(FareDataFixtures.snapshot(FareDataFixtures.withAlternativeEqualToDefault()))
                .querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(300))
                        && "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && "FARE_TABLE".equals(candidate.qualificationMetadata().get("fareSource"))));
        assertFalse(result.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(300))
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("fareSource"))
                        && candidate.qualificationMetadata().get("requiredStations").contains("P")));
    }

    @Test
    void missingFareRowsSuppressOnlyAffectedCandidatesAndOrderingIsDeterministic() {
        String missingPeak = FareDataFixtures.BASE_SNAPSHOT.replace(
                "{\"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"amountPence\": 390},",
                ""
        );
        QueryResult<SingleFareValue> result = core(FareDataFixtures.snapshot(missingPeak)).querySingleFare(singleFare("A", "B", TravelcardContext.NONE));

        assertTrue(result.candidates().stream().anyMatch(candidate -> hasFare(candidate, Money.ofPence(300))));
        assertFalse(result.candidates().stream().anyMatch(candidate ->
                "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && candidate.value().fare(PeakStatus.PEAK).isPresent()));

        QueryResult<SingleFareValue> second = core(FareDataFixtures.snapshot(missingPeak)).querySingleFare(singleFare("A", "B", TravelcardContext.NONE));
        assertEquals(result.candidates(), second.candidates());
    }

    @Test
    void pairOverrideSurvivesWithoutAPathAndSuppliesOnlyItsOwnCategory() {
        var snapshot = JsonParser.parseString(FareDataFixtures.withMjtOverride()).getAsJsonObject();
        snapshot.getAsJsonArray("stations").add(JsonParser.parseString("""
                {"id":"U","name":"Unconnected","zones":[2]}
                """));
        var override = snapshot.getAsJsonArray("maximumJourneyTimeOverrides").get(0).getAsJsonObject();
        override.addProperty("origin", "U");
        var finder = core(FareDataFixtures.snapshot(snapshot.toString()));

        var result = finder.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("U"), station("B"), QUERY_DATE));
        assertEquals(1, result.candidates().size());
        var candidate = result.candidates().get(0);
        assertEquals(java.util.Map.of(TimeCategory.WEEKDAY_DAYTIME, Duration.ofSeconds(5400)),
                candidate.value().durationsByTimeCategory());
        assertEquals("WEEKDAY_DAYTIME=PAIR_OVERRIDE", candidate.qualificationMetadata().get("sourcesByTimeCategory"));
        assertTrue(finder.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("B"), station("U"), QUERY_DATE))
                .candidates().isEmpty());
        assertTrue(finder.querySingleFare(singleFare("U", "B", TravelcardContext.NONE)).candidates().isEmpty());
    }

    @Test
    void shorterCandidateOverrideIsNotTheSourceOfTheLongerCalculatedAllowance() {
        var snapshot = JsonParser.parseString(twoRouteMjtCatalogue()).getAsJsonObject();
        var first = snapshot.getAsJsonArray("fareRouteCandidates").get(0).getAsJsonObject();
        first.add("mjtOverrideSecondsByTimeCategory", JsonParser.parseString("""
                {"WEEKDAY_DAYTIME":5100}
                """));
        var result = core(FareDataFixtures.snapshot(snapshot.toString()))
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("Q"), station("E"), QUERY_DATE));
        assertEquals(Duration.ofSeconds(6000), durationFor(result, TimeCategory.WEEKDAY_DAYTIME));
        assertTrue(result.candidates().get(0).qualificationMetadata().get("sourcesByTimeCategory")
                .contains("WEEKDAY_DAYTIME=CATALOGUE"));
    }

    @Test
    void maximumJourneyTimeUsesRouteZoneSequenceProfilesOverridesAndDualZones() {
        QueryResult<MaximumJourneyTimeValue> generated = core().queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("A"), station("B"), QUERY_DATE));
        assertEquals(1, generated.candidates().size());
        assertFalse(generated.candidates().get(0).qualificationMetadata().containsKey("timeCategory"));
        assertEquals(Duration.ofSeconds(6000), durationFor(generated, TimeCategory.WEEKDAY_DAYTIME));
        assertEquals(Duration.ofSeconds(6600), durationFor(generated, TimeCategory.WEEKDAY_EVENING_SATURDAY));
        assertEquals(Duration.ofSeconds(7200), durationFor(generated, TimeCategory.SUNDAY_PUBLIC_HOLIDAY));

        QueryResult<MaximumJourneyTimeValue> compressed = core(FareDataFixtures.snapshot(FareDataFixtures.withCompressedMjtProfile()))
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("A"), station("B"), QUERY_DATE));
        assertEquals(Duration.ofSeconds(540), durationFor(compressed, TimeCategory.WEEKDAY_DAYTIME));

        QueryResult<MaximumJourneyTimeValue> override = core(FareDataFixtures.snapshot(FareDataFixtures.withMjtOverride()))
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("A"), station("B"), QUERY_DATE));
        assertEquals(Duration.ofSeconds(5400), durationFor(override, TimeCategory.WEEKDAY_DAYTIME));

        QueryResult<MaximumJourneyTimeValue> dualZone = core().queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("X"), station("B"), QUERY_DATE));
        assertEquals(Duration.ofSeconds(6000), durationFor(dualZone, TimeCategory.WEEKDAY_DAYTIME));
    }

    @Test
    void maximumJourneyTimeUsesExplicitRouteCandidateOverridesWhenGraphHasNoPath() {
        String snapshot = explicitMjtCatalogue(
                """
                        {
                          "id": "Q-E-default", "origin": "Q", "destination": "E", "routeId": "q-e-default",
                          "routingType": "DEFAULT", "description": "Q to E default", "zones": [2, 3],
                          "zoneSequence": [2, 3], "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"],
                          "mjtOverrideSecondsByTimeCategory": {"WEEKDAY_DAYTIME": 5100}
                        }
                        """,
                fixedRoutePricing("Q-E-default", "OFF_PEAK", 250)
        );
        DefaultFareFinderCore core = core(FareDataFixtures.snapshot(snapshot));
        QueryResult<SingleFareValue> fare = core.querySingleFare(singleFare("Q", "E", TravelcardContext.NONE));
        assertTrue(fare.candidates().stream().anyMatch(candidate ->
                "Q-E-default".equals(candidate.qualificationMetadata().get("routeCandidateId"))));

        QueryResult<MaximumJourneyTimeValue> mjt = core.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("Q"), station("E"), QUERY_DATE));

        assertEquals(Duration.ofSeconds(5100), durationFor(mjt, TimeCategory.WEEKDAY_DAYTIME));
        assertTrue(mjt.candidates().get(0).qualificationMetadata()
                .get("sourcesByTimeCategory")
                .contains("WEEKDAY_DAYTIME=CANDIDATE_OVERRIDE"));
    }

    @Test
    void maximumJourneyTimeSelectsMostGenerousExplicitRouteAllowance() {
        String snapshot = twoRouteMjtCatalogue();

        QueryResult<MaximumJourneyTimeValue> mjt = core(FareDataFixtures.snapshot(snapshot))
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("Q"), station("E"), QUERY_DATE));

        assertEquals(Duration.ofSeconds(6000), durationFor(mjt, TimeCategory.WEEKDAY_DAYTIME));
        assertTrue(mjt.candidates().get(0).qualificationMetadata()
                .get("sourcesByTimeCategory")
                .contains("WEEKDAY_DAYTIME=CATALOGUE"));
    }

    @Test
    void missingDurationOnOneCatalogueRoutePreventsUsingAShorterSubset() {
        var snapshot = mixedZoneCatalogue();
        var query = new MaximumJourneyTimeQuery(station("Q"), station("E"), QUERY_DATE);
        assertTrue(core(FareDataFixtures.snapshot(snapshot.toString()))
                .queryMaximumJourneyTime(query).candidates().isEmpty());

        var routes = snapshot.getAsJsonArray("fareRouteCandidates");
        routes.add(routes.remove(0));
        assertTrue(core(FareDataFixtures.snapshot(snapshot.toString()))
                .queryMaximumJourneyTime(query).candidates().isEmpty());
    }

    @Test
    void mixedCatalogueRetainsOnlyCompleteCategoriesAndPairOverrides() {
        var snapshot = mixedZoneCatalogue();
        snapshot.getAsJsonArray("fareRouteCandidates").get(1).getAsJsonObject()
                .add("mjtOverrideSecondsByTimeCategory", JsonParser.parseString("""
                        {"WEEKDAY_DAYTIME":7500}
                        """));
        snapshot.getAsJsonArray("maximumJourneyTimeOverrides").add(JsonParser.parseString("""
                {"origin":"Q","destination":"E","timeCategory":"SUNDAY_PUBLIC_HOLIDAY",
                 "durationSeconds":8100,"reason":"pair allowance"}
                """));
        var result = core(FareDataFixtures.snapshot(snapshot.toString()))
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("Q"), station("E"), QUERY_DATE));
        assertEquals(1, result.candidates().size());
        var candidate = result.candidates().get(0);
        assertEquals(java.util.Map.of(
                TimeCategory.WEEKDAY_DAYTIME, Duration.ofSeconds(7500),
                TimeCategory.SUNDAY_PUBLIC_HOLIDAY, Duration.ofSeconds(8100)),
                candidate.value().durationsByTimeCategory());
        assertEquals("WEEKDAY_DAYTIME=CANDIDATE_OVERRIDE;SUNDAY_PUBLIC_HOLIDAY=PAIR_OVERRIDE",
                candidate.qualificationMetadata().get("sourcesByTimeCategory"));
    }

    private static com.google.gson.JsonObject mixedZoneCatalogue() {
        var snapshot = JsonParser.parseString(twoRouteMjtCatalogue()).getAsJsonObject();
        var alternative = snapshot.getAsJsonArray("fareRouteCandidates").get(1).getAsJsonObject();
        alternative.add("zones", JsonParser.parseString("[2,3,4,5,10]"));
        alternative.add("zoneSequence", JsonParser.parseString("[2,3,4,10,5]"));
        return snapshot;
    }

    @Test
    void maximumJourneyTimeBeyondZoneNineWithoutOverridesReturnsNoValue() {
        QueryResult<MaximumJourneyTimeValue> mjt = core()
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("A"), station("Z10"), QUERY_DATE));

        assertTrue(mjt.candidates().isEmpty());
    }

    @Test
    void explicitMaximumJourneyTimeBeyondZoneNineOmitsUncoveredCategories() {
        String snapshot = explicitMjtCatalogue(
                """
                        {
                          "id": "A-Z10-default", "origin": "A", "destination": "Z10", "routeId": "q-e-default",
                          "routingType": "DEFAULT", "description": "A to Z10 default", "zones": [1, 10],
                          "zoneSequence": [1, 10], "fareScale": "nr_t", "tariffAttributes": ["nr_required", "tfl_lu_allowed"],
                          "mjtOverrideSecondsByTimeCategory": {"WEEKDAY_DAYTIME": 5100}
                        }
                        """,
                fixedRoutePricing("A-Z10-default", "OFF_PEAK", 800)
        );

        QueryResult<MaximumJourneyTimeValue> mjt = core(FareDataFixtures.snapshot(snapshot))
                .queryMaximumJourneyTime(new MaximumJourneyTimeQuery(station("A"), station("Z10"), QUERY_DATE));

        assertEquals(Duration.ofSeconds(5100), durationFor(mjt, TimeCategory.WEEKDAY_DAYTIME));
        assertTrue(mjt.candidates().get(0).value().duration(TimeCategory.WEEKDAY_EVENING_SATURDAY).isEmpty());
        assertTrue(mjt.candidates().get(0).value().duration(TimeCategory.SUNDAY_PUBLIC_HOLIDAY).isEmpty());
        assertEquals(
                "WEEKDAY_DAYTIME=CANDIDATE_OVERRIDE",
                mjt.candidates().get(0).qualificationMetadata().get("sourcesByTimeCategory")
        );
    }

    @Test
    void osiLinksExposeWindowAndDemonstratedStations() {
        QueryResult<Duration> result = core().queryOsiLink(new OsiLinkQuery(station("P"), station("Q"), QUERY_DATE));

        assertEquals(Duration.ofSeconds(1200), result.candidates().get(0).value());
        assertEquals("P-Q-osi", result.candidates().get(0).qualificationMetadata().get("osiLinkId"));
        assertEquals("true", result.candidates().get(0).qualificationMetadata().get("routeDemonstrationEligible"));
        assertTrue(result.candidates().get(0).qualificationMetadata().get("demonstratesStations").contains("Q"));
        assertTrue(core().queryOsiLink(new OsiLinkQuery(station("Q"), station("P"), QUERY_DATE)).candidates().isEmpty());
    }

    @Test
    void sameStationOsiUsesOnlyTheConfiguredGatelinesAndDirections() {
        var snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var links = snapshot.getAsJsonObject("transportNetwork").getAsJsonArray("osiLinks");
        links.add(JsonParser.parseString("""
                {"id":"legacy","fromStation":"A","toStation":"A","directional":false,
                 "windowSeconds":600,"weight":1}
                """));
        links.add(JsonParser.parseString("""
                {"id":"one-way","fromStation":"A","toStation":"A","directional":true,
                 "fromDeviceIds":["first","first-other"],"toDeviceIds":["second"],"windowSeconds":900,"weight":1}
                """));
        links.add(JsonParser.parseString("""
                {"id":"two-way","fromStation":"A","toStation":"A","directional":false,
                 "fromDeviceIds":["second"],"toDeviceIds":["third","third-other"],"windowSeconds":1200,"weight":1}
                """));
        var finder = core(FareDataFixtures.snapshot(snapshot.toString()));
        var station = station("A");
        var first = Optional.of(new DeviceId("first"));
        var second = Optional.of(new DeviceId("second"));
        var third = Optional.of(new DeviceId("third"));

        assertEquals(1, finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, first, second)).candidates().size());
        assertTrue(finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, second, first)).candidates().isEmpty());
        assertEquals(1, finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, second, third)).candidates().size());
        assertEquals(1, finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, third, second)).candidates().size());
        assertTrue(finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, first, first)).candidates().isEmpty());
        var firstOther = Optional.of(new DeviceId("first-other"));
        assertTrue(finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, first, firstOther)).candidates().isEmpty());
        assertEquals(1, finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE, firstOther, second)).candidates().size());
        assertTrue(finder.queryOsiLink(new OsiLinkQuery(station, station, QUERY_DATE)).candidates().isEmpty());
    }

    @Test
    void entryAndNoEntryExitChargesAndThresholdsReturnPeakOffPeakAndTravelcardZeroing() {
        QueryResult<StationChargeValue> entry = core().queryEntryValues(new EntryChargeQuery(station("A"), QUERY_DATE, ADULT, TravelcardContext.NONE));
        assertEquals(1, entry.candidates().size());
        assertFalse(entry.candidates().get(0).qualificationMetadata().containsKey(FareMetadata.PEAK_STATUS));
        assertEquals(Money.ofPence(1030), chargeFor(entry, PeakStatus.PEAK));
        assertEquals(Money.ofPence(695), chargeFor(entry, PeakStatus.OFF_PEAK));
        assertEquals(Money.ofPence(240), thresholdFor(entry, PeakStatus.PEAK));
        assertEquals(Money.ofPence(200), thresholdFor(entry, PeakStatus.OFF_PEAK));

        QueryResult<StationChargeValue> noEntry = core().queryNoEntryExitValues(new NoEntryExitChargeQuery(station("A"), QUERY_DATE, ADULT, TravelcardContext.NONE));
        assertEquals(1, noEntry.candidates().size());
        assertEquals(Money.ofPence(930), chargeFor(noEntry, PeakStatus.PEAK));
        assertEquals(Money.ofPence(595), chargeFor(noEntry, PeakStatus.OFF_PEAK));
        assertTrue(noEntry.candidates().stream()
                .flatMap(candidate -> candidate.value().thresholdsByPeakStatus().values().stream())
                .allMatch(amount -> amount.equals(Money.ofPence(-200))));

        TravelcardContext covered = travelcard(1, 2);
        QueryResult<StationChargeValue> coveredEntry = core().queryEntryValues(new EntryChargeQuery(station("A"), QUERY_DATE, ADULT, covered));
        assertTrue(coveredEntry.candidates().stream()
                .flatMap(candidate -> candidate.value().chargesByPeakStatus().values().stream())
                .allMatch(amount -> amount.equals(Money.ZERO)));
        assertTrue(coveredEntry.candidates().stream()
                .flatMap(candidate -> candidate.value().thresholdsByPeakStatus().values().stream())
                .allMatch(amount -> amount.equals(Money.ZERO)));

        QueryResult<StationChargeValue> coveredNoEntry = core().queryNoEntryExitValues(
                new NoEntryExitChargeQuery(station("A"), QUERY_DATE, ADULT, covered)
        );
        assertTrue(coveredNoEntry.candidates().stream()
                .flatMap(candidate -> candidate.value().chargesByPeakStatus().values().stream())
                .allMatch(amount -> amount.equals(Money.ZERO)));
        assertTrue(coveredNoEntry.candidates().stream()
                .flatMap(candidate -> candidate.value().thresholdsByPeakStatus().values().stream())
                .allMatch(amount -> amount.equals(Money.ZERO)));
    }

    @Test
    void minimumSingleFareUsesLowestSingleZoneFareAndTravelcardCoverage() {
        QueryResult<Money> result = core().queryMinimumSingleFare(new MinimumSingleFareQuery(
                station("A"),
                QUERY_DATE,
                ADULT,
                TravelcardContext.NONE
        ));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                candidate.value().equals(Money.ofPence(200))
                        && "OFF_PEAK".equals(candidate.qualificationMetadata().get("peakStatus"))
                        && "tfl_lu".equals(candidate.qualificationMetadata().get("fareScale"))));
        assertTrue(result.candidates().stream().anyMatch(candidate ->
                candidate.value().equals(Money.ofPence(240))
                        && "PEAK".equals(candidate.qualificationMetadata().get("peakStatus"))
                        && "tfl_lu".equals(candidate.qualificationMetadata().get("fareScale"))));

        QueryResult<Money> covered = core().queryMinimumSingleFare(new MinimumSingleFareQuery(
                station("A"),
                QUERY_DATE,
                ADULT,
                travelcard(1, 2)
        ));
        assertTrue(covered.candidates().stream().allMatch(candidate -> candidate.value().equals(Money.ZERO)));
    }

    @Test
    void capLevelsReturnAccountingWindowsApplicabilityAndBusTramEligibility() {
        QueryResult<Money> allDay = core().queryCapLevel(new CapLevelQuery(
                new CapIdentity("all_day"),
                Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(1, 2))),
                QUERY_DATE,
                ADULT
        ));
        assertEquals(Money.ofPence(860), allDay.candidates().get(0).value());
        assertTrue(allDay.candidates().get(0).qualificationMetadata().get("eligibleJourneys").contains("BUS:ANY"));
        assertTrue(allDay.candidates().get(0).qualificationMetadata().get("eligibleJourneys").contains("TRAM:ANY"));

        QueryResult<Money> weekly = core().queryCapLevel(new CapLevelQuery(
                new CapIdentity("weekly"),
                Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(1, 2))),
                QUERY_DATE,
                ADULT
        ));
        assertTrue(weekly.candidates().get(0).qualificationMetadata().get("accountingWindow").contains("RAILWAY_WEEK"));

        QueryResult<Money> busTram = core().queryCapLevel(new CapLevelQuery(
                new CapIdentity("bus_tram_daily"),
                Optional.empty(),
                QUERY_DATE,
                ADULT
        ));
        assertEquals(Money.ofPence(525), busTram.candidates().get(0).value());
    }

    @Test
    void offPeakCapWindowsReflectWeekdayWeekendHolidayEarlyOriginAndDateOverrides() {
        QueryResult<Money> weekday = offPeakCap(LocalDate.of(2026, 6, 17));
        String weekdayWindows = weekday.candidates().get(0).qualificationMetadata().get("applicabilityWindows");
        assertTrue(weekdayWindows.contains("09:27"));
        assertTrue(weekdayWindows.contains("09:10"));
        var details = JsonParser.parseString(weekday.candidates().get(0)
                .qualificationMetadata().get("applicabilityDetails")).getAsJsonArray();
        assertTrue(details.size() >= 3);
        assertTrue(details.toString().contains("\"start\":\"09:27\""));
        assertTrue(details.toString().contains("\"journeys\":[\"RAIL\"]"));
        assertTrue(details.toString().contains("Station A"));

        QueryResult<Money> weekend = offPeakCap(LocalDate.of(2026, 6, 20));
        assertTrue(weekend.candidates().get(0).qualificationMetadata().get("applicabilityWindows").contains("04:30"));

        QueryResult<Money> publicHoliday = offPeakCap(LocalDate.of(2026, 12, 25));
        assertTrue(publicHoliday.candidates().get(0).qualificationMetadata().get("applicabilityWindows").contains("04:30"));

        QueryResult<Money> override = offPeakCap(LocalDate.of(2026, 12, 24));
        assertTrue(override.candidates().get(0).qualificationMetadata().get("applicabilityWindows").contains("special-day"));
    }

    @Test
    void busTramFlatFaresAndTravelcardTreatmentFollowModeRules() {
        QueryResult<BusTramFare> bus = core().queryBusTramFlatFare(new BusTramFareQuery(QUERY_DATE, ADULT, TransportMode.BUS, TravelcardContext.NONE));
        assertEquals(Money.ofPence(175), bus.candidates().get(0).value().fare());
        assertEquals(Duration.ofSeconds(3720), bus.candidates().get(0).value().hopperWindow());

        QueryResult<BusTramFare> coveredBus = core().queryBusTramFlatFare(new BusTramFareQuery(QUERY_DATE, ADULT, TransportMode.BUS, travelcard(1, 2)));
        assertEquals(Money.ZERO, coveredBus.candidates().get(0).value().fare());

        QueryResult<BusTramFare> tramNotCovered = core().queryBusTramFlatFare(new BusTramFareQuery(QUERY_DATE, ADULT, TransportMode.TRAM, travelcard(1, 2)));
        assertEquals(Money.ofPence(175), tramNotCovered.candidates().get(0).value().fare());

        QueryResult<BusTramFare> tramCovered = core().queryBusTramFlatFare(new BusTramFareQuery(QUERY_DATE, ADULT, TransportMode.TRAM, travelcard(3, 4)));
        assertEquals(Money.ZERO, tramCovered.candidates().get(0).value().fare());
    }

    @Test
    void travelcardSingleFareRulesCoverWholeJourneyOneExtensionAndTwoExtensionMinimum() {
        QueryResult<SingleFareValue> whollyCovered = core().querySingleFare(singleFare("A", "P", travelcard(1, 2)));
        assertTrue(whollyCovered.candidates().stream().anyMatch(candidate -> hasFare(candidate, Money.ZERO)));

        QueryResult<SingleFareValue> oneExtension = core().querySingleFare(singleFare("A", "B", travelcard(1, 2)));
        assertTrue(oneExtension.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(150))
                        && "ONE_EXTENSION".equals(candidate.qualificationMetadata().get("travelcardTreatment"))));

        QueryResult<SingleFareValue> twoExtension = core().querySingleFare(singleFare("A", "E", travelcard(2, 3, 4)));
        assertTrue(twoExtension.candidates().stream().anyMatch(candidate ->
                hasFare(candidate, Money.ofPence(410))
                        && "MULTI_EXTENSION_MINIMUM".equals(candidate.qualificationMetadata().get("travelcardTreatment"))));
    }

    @Test
    void jsonEncodeDecodeRoundTripForMinimalSnapshot() {
        FareDataSnapshot snapshot = FareDataFixtures.snapshot();
        FareDataSnapshot decoded = new FareDataJsonCodec().decode(new FareDataJsonCodec().encode(snapshot));

        assertEquals(snapshot.snapshotId(), decoded.snapshotId());
        assertEquals(snapshot.validFrom(), decoded.validFrom());
        assertEquals(snapshot.stations().size(), decoded.stations().size());
        assertNotNull(decoded.index());
    }

    private QueryResult<Money> offPeakCap(LocalDate date) {
        return core().queryCapLevel(new CapLevelQuery(
                new CapIdentity("off_peak"),
                Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(1, 2))),
                date,
                ADULT
        ));
    }

    private static DefaultFareFinderCore core() {
        return core(FareDataFixtures.snapshot());
    }

    private static DefaultFareFinderCore core(FareDataSnapshot snapshot) {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(snapshot)));
    }

    private static SingleFareQuery singleFare(String origin, String destination, TravelcardContext travelcardContext) {
        return new SingleFareQuery(station(origin), station(destination), QUERY_DATE, ADULT, travelcardContext);
    }

    private static StationId station(String value) {
        return new StationId(value);
    }

    private static TravelcardContext travelcard(int... zones) {
        return new TravelcardContext(List.of(new TravelcardEntitlement(
                ZoneSet.fromNumbers(zones),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31)
        )));
    }

    private static String twoRouteMjtCatalogue() {
        return explicitMjtCatalogue(
                """
                        {
                          "id": "Q-E-default", "origin": "Q", "destination": "E", "routeId": "q-e-default",
                          "routingType": "DEFAULT", "description": "Q to E default", "zones": [2, 3],
                          "zoneSequence": [2, 3], "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"]
                        },
                        {
                          "id": "Q-E-long", "origin": "Q", "destination": "E", "routeId": "q-e-long",
                          "routingType": "ALTERNATIVE", "description": "Q to E via P", "zones": [2, 3, 4, 5],
                          "zoneSequence": [2, 3, 4, 5], "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"],
                          "enRouteStations": ["Q", "P", "E"],
                          "evidenceRequirementGroups": [
                            {"id": "via-p", "requirements": [{"station": "P", "methods": ["PINK_READER"], "required": true}]}
                          ]
                        }
                        """,
                fixedRoutePricing("Q-E-default", "OFF_PEAK", 250)
        );
    }

    private static String explicitMjtCatalogue(String candidates, String pricing) {
        return FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"alternativeFares\": [",
                "\"routeDescriptions\": [\n"
                        + "                {\"routeId\": \"q-e-default\", \"description\": \"Q to E default\", \"operatorCode\": \"q-e-default\", \"defaultRoute\": true},\n"
                        + "                {\"routeId\": \"q-e-long\", \"description\": \"Q to E via P\", \"operatorCode\": \"q-e-long\", \"defaultRoute\": false}\n"
                        + "              ],\n"
                        + "              \"fareRouteCandidates\": [" + candidates + "],\n"
                        + "              \"routePricing\": [" + pricing + "],\n"
                        + "              \"alternativeFares\": ["
        );
    }

    private static String fixedRoutePricing(String candidateId, String peakStatus, int amountPence) {
        return "{\"candidateId\": \"" + candidateId + "\", \"discount\": \"adult\", \"peakStatus\": \"" + peakStatus
                + "\", \"pricingType\": \"FIXED_AMOUNT_OVERRIDE\", \"amountPence\": " + amountPence
                + ", \"fareSource\": \"TEST_ROUTE_TABLE\"}";
    }

    private static Duration durationFor(QueryResult<MaximumJourneyTimeValue> result, TimeCategory timeCategory) {
        return result.candidates().stream()
                .flatMap(candidate -> candidate.value().duration(timeCategory).stream())
                .findFirst()
                .orElseThrow();
    }

    private static Money chargeFor(QueryResult<StationChargeValue> result, PeakStatus peakStatus) {
        return result.candidates().stream()
                .flatMap(candidate -> candidate.value().charge(peakStatus).stream())
                .findFirst()
                .orElseThrow();
    }

    private static Money thresholdFor(QueryResult<StationChargeValue> result, PeakStatus peakStatus) {
        return result.candidates().stream()
                .flatMap(candidate -> candidate.value().threshold(peakStatus).stream())
                .findFirst()
                .orElseThrow();
    }

    private static boolean hasFare(Candidate<SingleFareValue> candidate, Money fare) {
        return candidate.value().faresByPeakStatus().containsValue(fare);
    }
}
