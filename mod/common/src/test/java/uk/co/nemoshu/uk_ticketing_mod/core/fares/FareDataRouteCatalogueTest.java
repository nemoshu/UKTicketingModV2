package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FareDataRouteCatalogueTest {
    private static final DiscountEntitlement ADULT = DiscountEntitlement.ADULT;

    @Test
    void oldSnapshotsContinueToLoadWithoutRouteCatalogue() {
        FareDataSnapshot snapshot = FareDataFixtures.snapshot();

        assertTrue(snapshot.routeDescriptions().isEmpty());
        assertTrue(snapshot.fareRouteCandidates().isEmpty());
        assertTrue(snapshot.routePricing().isEmpty());
        assertTrue(snapshot.index().routeDescriptionsById().isEmpty());
        assertTrue(snapshot.index().fareRouteCandidatesByPair().isEmpty());
        assertTrue(snapshot.index().fareRouteCandidatesById().isEmpty());
        assertTrue(snapshot.index().routePricingByKey().isEmpty());
    }

    @Test
    void explicitRouteCandidatesDecodeAndIndexByPairCandidateRouteAndPricing() {
        FareDataSnapshot snapshot = FareDataFixtures.snapshot(withExplicitRouteCatalogue());
        FareDataIndex index = snapshot.index();

        RouteDescription routeDescription = index.routeDescriptionsById().get(new RouteId("1135"));
        assertEquals("Via P and Q", routeDescription.description());
        assertEquals("1135", routeDescription.operatorCode());

        List<FareRouteCandidate> pairCandidates = index.fareRouteCandidatesByPair().get(new FareRoutePairKey(station("A"), station("B")));
        assertEquals(2, pairCandidates.size());

        FareRouteCandidate defaultCandidate = index.fareRouteCandidatesById().get("A-B-default");
        assertEquals(new RouteId("0"), defaultCandidate.routeId());
        assertEquals(RoutingType.DEFAULT, defaultCandidate.routingType());
        assertEquals("Default route", defaultCandidate.description());
        assertEquals(ZoneSet.fromNumbers(1, 2, 3), defaultCandidate.zones());
        assertEquals(List.of(new Zone(1), new Zone(2), new Zone(3)), defaultCandidate.zoneSequence());
        assertEquals(Duration.ofSeconds(5400), defaultCandidate.mjtOverrideByTimeCategory().get(TimeCategory.WEEKDAY_DAYTIME));

        FareRouteCandidate alternative = index.fareRouteCandidatesById().get("A-B-via-Q");
        assertEquals(new RouteId("1135"), alternative.routeId());
        assertEquals("Via P and Q", alternative.description());
        assertEquals(RouteCatalogueSource.OPERATOR_TABLE, alternative.source());
        assertEquals(2, alternative.evidenceRequirementGroups().size());
        assertEquals("via-p", alternative.evidenceRequirementGroups().get(0).id());
        assertEquals("via-q-or-e", alternative.evidenceRequirementGroups().get(1).id());
        assertEquals(station("P"), alternative.evidenceRequirementGroups().get(0).requirements().get(0).station());
        assertEquals(station("Q"), alternative.evidenceRequirementGroups().get(1).requirements().get(0).station());
        assertEquals(station("E"), alternative.evidenceRequirementGroups().get(1).requirements().get(1).station());
        assertEquals(Set.of(station("A"), station("P"), station("Q"), station("E"), station("B")), alternative.enRouteStations());
        assertEquals(Set.of(RouteEvidenceMethod.PINK_READER), alternative.evidenceRequirementGroups().get(0).requirements().get(0).methods());
        assertEquals(Set.of(RouteEvidenceMethod.OSI), alternative.evidenceRequirementGroups().get(1).requirements().get(0).methods());
        assertEquals(Set.of(RouteEvidenceMethod.OSI), alternative.evidenceRequirementGroups().get(1).requirements().get(1).methods());
        assertEquals(List.of(alternative), index.fareRouteCandidatesByRouteId().get(new RouteId("1135")));

        RoutePricing referencePricing = index.routePricingByKey().get(new RoutePricingKey("A-B-via-Q", ADULT, PeakStatus.OFF_PEAK));
        assertEquals(RoutePricingType.FARE_TABLE_REFERENCE, referencePricing.pricingType());
        assertEquals(ZoneSet.fromNumbers(1, 2, 3), referencePricing.zones());
        assertEquals("ROUTE_TABLE", referencePricing.fareSource());

        RoutePricing fixedOverride = index.routePricingByKey().get(new RoutePricingKey("A-B-via-Q", ADULT, PeakStatus.PEAK));
        assertEquals(RoutePricingType.FIXED_AMOUNT_OVERRIDE, fixedOverride.pricingType());
        assertEquals(Money.ofPence(355), fixedOverride.amount());
        assertEquals("OPERATOR_OVERRIDE", fixedOverride.fareSource());
    }

    @Test
    void duplicateExplicitDefaultCandidatesForAnOrderedPairAreRejected() {
        String invalid = withExplicitRouteCatalogue()
                .replace("\"routingType\": \"ALTERNATIVE\"", "\"routingType\": \"DEFAULT\"");

        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(invalid)
        );

        assertTrue(exception.getMessage().contains("exactly one default"));
        assertTrue(exception.getMessage().contains("A->B"));
    }

    @Test
    void fareTableEntryIdRoutePricingIsRejectedUntilFareTableRowsHaveStableIds() {
        String invalid = withExplicitRouteCatalogue().replace(
                "{\"candidateId\": \"A-B-via-Q\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"pricingType\": \"FARE_TABLE_REFERENCE\", \"fareScale\": \"tfl_lu\", \"zones\": [1, 2, 3], \"fareSource\": \"ROUTE_TABLE\"}",
                "{\"candidateId\": \"A-B-via-Q\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"pricingType\": \"FARE_TABLE_REFERENCE\", \"fareTableEntryId\": \"row-1135\", \"fareSource\": \"ROUTE_TABLE\"}"
        );

        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> FareDataFixtures.snapshot(invalid)
        );

        assertTrue(exception.getMessage().contains("fareTableEntryId is not yet supported"));
        assertTrue(exception.getMessage().contains("canonical (fareScale, zones, discount, peakStatus) reference"));
    }

    @Test
    void legacyFlatInformationalEvidenceRowsAreDroppedDuringGroupConversion() {
        FareDataSnapshot snapshot = FareDataFixtures.snapshot(withLegacyFlatEvidenceRequirements());

        FareRouteCandidate alternative = snapshot.index().fareRouteCandidatesById().get("A-B-via-Q");
        assertEquals(1, alternative.evidenceRequirementGroups().size());
        assertEquals("legacy-1", alternative.evidenceRequirementGroups().get(0).id());
        assertEquals(1, alternative.evidenceRequirementGroups().get(0).requirements().size());
        assertEquals(station("P"), alternative.evidenceRequirementGroups().get(0).requirements().get(0).station());
    }

    private static String withExplicitRouteCatalogue() {
        return FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"alternativeFares\": [",
                "\"routeDescriptions\": [\n"
                        + "                {\"routeId\": \"0\", \"description\": \"Default route\", \"operatorCode\": \"0\", \"defaultRoute\": true},\n"
                        + "                {\"routeId\": \"1135\", \"description\": \"Via P and Q\", \"operatorCode\": \"1135\", \"defaultRoute\": false, \"displayPriority\": 10}\n"
                        + "              ],\n"
                        + "              \"fareRouteCandidates\": [\n"
                        + "                {\n"
                        + "                  \"id\": \"A-B-default\", \"origin\": \"A\", \"destination\": \"B\", \"routeId\": \"0\",\n"
                        + "                  \"routingType\": \"DEFAULT\", \"description\": \"Default route\",\n"
                        + "                  \"zones\": [1, 2, 3], \"zoneSequence\": [1, 2, 3], \"lowZone\": 1, \"highZone\": 3,\n"
                        + "                  \"fareScale\": \"tfl_lu\", \"tariffAttributes\": [\"tfl_lu_allowed\"],\n"
                        + "                  \"pathSignature\": \"catalogue:A-B-default\", \"evidenceRequirementGroups\": [],\n"
                        + "                  \"mjtOverrideSecondsByTimeCategory\": {\"WEEKDAY_DAYTIME\": 5400},\n"
                        + "                  \"source\": \"OPERATOR_TABLE\"\n"
                        + "                },\n"
                        + "                {\n"
                        + "                  \"id\": \"A-B-via-Q\", \"origin\": \"A\", \"destination\": \"B\", \"routeId\": \"1135\",\n"
                        + "                  \"routingType\": \"ALTERNATIVE\", \"description\": \"Via P and Q\",\n"
                        + "                  \"zones\": [1, 2, 3], \"zoneSequence\": [1, 2, 3], \"lowZone\": 1, \"highZone\": 3,\n"
                        + "                  \"fareScale\": \"nr_t\", \"tariffAttributes\": [\"nr_required\", \"tfl_lu_allowed\"],\n"
                        + "                  \"pathSignature\": \"catalogue:A-B-via-Q\",\n"
                        + "                  \"enRouteStations\": [\"A\", \"P\", \"Q\", \"E\", \"B\"],\n"
                        + "                  \"evidenceRequirementGroups\": [\n"
                        + "                    {\"id\": \"via-p\", \"requirements\": [{\"station\": \"P\", \"methods\": [\"PINK_READER\"], \"required\": true}]},\n"
                        + "                    {\"id\": \"via-q-or-e\", \"requirements\": [\n"
                        + "                      {\"station\": \"Q\", \"methods\": [\"OSI\"], \"required\": true},\n"
                        + "                      {\"station\": \"E\", \"methods\": [\"OSI\"], \"required\": true}\n"
                        + "                    ]}\n"
                        + "                  ],\n"
                        + "                  \"source\": \"OPERATOR_TABLE\"\n"
                        + "                }\n"
                        + "              ],\n"
                        + "              \"routePricing\": [\n"
                        + "                {\"candidateId\": \"A-B-default\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"pricingType\": \"FARE_TABLE_REFERENCE\", \"fareScale\": \"tfl_lu\", \"zones\": [1, 2, 3], \"fareSource\": \"ROUTE_TABLE\"},\n"
                        + "                {\"candidateId\": \"A-B-via-Q\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"pricingType\": \"FARE_TABLE_REFERENCE\", \"fareScale\": \"tfl_lu\", \"zones\": [1, 2, 3], \"fareSource\": \"ROUTE_TABLE\"},\n"
                        + "                {\"candidateId\": \"A-B-via-Q\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"pricingType\": \"FIXED_AMOUNT_OVERRIDE\", \"amountPence\": 355, \"fareSource\": \"OPERATOR_OVERRIDE\"}\n"
                        + "              ],\n"
                        + "              \"alternativeFares\": ["
        );
    }

    private static String withLegacyFlatEvidenceRequirements() {
        return withExplicitRouteCatalogue().replace(
                "                  \"evidenceRequirementGroups\": [\n"
                        + "                    {\"id\": \"via-p\", \"requirements\": [{\"station\": \"P\", \"methods\": [\"PINK_READER\"], \"required\": true}]},\n"
                        + "                    {\"id\": \"via-q-or-e\", \"requirements\": [\n"
                        + "                      {\"station\": \"Q\", \"methods\": [\"OSI\"], \"required\": true},\n"
                        + "                      {\"station\": \"E\", \"methods\": [\"OSI\"], \"required\": true}\n"
                        + "                    ]}\n"
                        + "                  ],\n",
                "                  \"evidenceRequirements\": [\n"
                        + "                    {\"station\": \"P\", \"methods\": [\"PINK_READER\"], \"required\": true},\n"
                        + "                    {\"station\": \"Q\", \"methods\": [\"OSI\"], \"required\": false}\n"
                        + "                  ],\n"
        );
    }

    private static StationId station(String value) {
        return new StationId(value);
    }
}
