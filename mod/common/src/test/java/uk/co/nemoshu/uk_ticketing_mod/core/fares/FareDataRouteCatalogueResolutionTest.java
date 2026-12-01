package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FareDataRouteCatalogueResolutionTest {
    private static final LocalDate QUERY_DATE = LocalDate.of(2026, 6, 17);
    private static final DiscountEntitlement ADULT = DiscountEntitlement.ADULT;

    @Test
    void explicitRouteRowsSuppressGeneratedAlternativesAndExposeRouteMetadata() {
        QueryResult<SingleFareValue> result = core(catalogue(DEFAULT_CANDIDATE, DEFAULT_REFERENCE_PRICING))
                .querySingleFare(singleFare("A", "B"));

        assertEquals(1, result.candidates().size());
        assertTrue(result.candidates().stream().allMatch(candidate ->
                "DEFAULT".equals(candidate.qualificationMetadata().get(FareMetadata.ROUTING_TYPE))));
        Candidate<SingleFareValue> offPeak = candidate(result, "A-B-default", PeakStatus.OFF_PEAK);
        assertEquals(Money.ofPence(300), fare(offPeak, PeakStatus.OFF_PEAK));
        assertEquals(Money.ofPence(390), fare(offPeak, PeakStatus.PEAK));
        assertEquals("0", offPeak.qualificationMetadata().get("routeId"));
        assertEquals("Default route", offPeak.qualificationMetadata().get("routeDescription"));
        assertEquals("OPERATOR_TABLE", offPeak.qualificationMetadata().get("routeLabelSource"));
        assertEquals("ROUTE_TABLE", offPeak.qualificationMetadata().get(FareMetadata.FARE_SOURCE));
    }

    @Test
    void fareTableRoutePricingReferenceTracksReferencedFareTableAmount() {
        String snapshot = catalogue(DEFAULT_CANDIDATE, DEFAULT_REFERENCE_PRICING)
                .replace(
                        "{\"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 300}",
                        "{\"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"OFF_PEAK\", \"amountPence\": 305}"
                );

        QueryResult<SingleFareValue> result = core(snapshot).querySingleFare(singleFare("A", "B"));

        assertEquals(Money.ofPence(305), fare(candidate(result, "A-B-default", PeakStatus.OFF_PEAK), PeakStatus.OFF_PEAK));
    }

    @Test
    void fixedRoutePricingOverrideDisplacesFareTableAmountForHigherOsiAlternative() {
        QueryResult<SingleFareValue> result = core(catalogue(
                DEFAULT_CANDIDATE + "," + ALT_Q_OSI_CANDIDATE,
                DEFAULT_REFERENCE_PRICING + "," + fixedPricing("A-B-via-Q", "PEAK", 455, "OPERATOR_OVERRIDE")
        )).querySingleFare(singleFare("A", "B"));

        Candidate<SingleFareValue> candidate = candidate(result, "A-B-via-Q", PeakStatus.PEAK);
        assertEquals(Money.ofPence(455), fare(candidate, PeakStatus.PEAK));
        assertEquals("1135", candidate.qualificationMetadata().get("routeId"));
        assertEquals("Via Q", candidate.qualificationMetadata().get("routeDescription"));
        assertEquals("OPERATOR_OVERRIDE", candidate.qualificationMetadata().get(FareMetadata.FARE_SOURCE + ".PEAK"));
        assertTrue(candidate.qualificationMetadata().get("requiredStations").contains("Q"));
        assertTrue(candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("OSI"));
    }

    @Test
    void missingRoutePricingFallsBackToCandidateFareTableKey() {
        QueryResult<SingleFareValue> result = core(catalogue(DEFAULT_CANDIDATE, ""))
                .querySingleFare(singleFare("A", "B"));

        Candidate<SingleFareValue> peak = candidate(result, "A-B-default", PeakStatus.PEAK);
        Candidate<SingleFareValue> offPeak = candidate(result, "A-B-default", PeakStatus.OFF_PEAK);
        assertEquals(Money.ofPence(390), fare(peak, PeakStatus.PEAK));
        assertEquals(Money.ofPence(300), fare(offPeak, PeakStatus.OFF_PEAK));
        assertEquals("FARE_TABLE_FALLBACK", peak.qualificationMetadata().get(FareMetadata.FARE_SOURCE));
        assertEquals("FARE_TABLE_FALLBACK", offPeak.qualificationMetadata().get(FareMetadata.FARE_SOURCE));
    }

    @Test
    void missingRoutePricingStillSuppressesAffectedTupleWhenFareTableHasNoValue() {
        String missingPeakFareTableRow = catalogue(DEFAULT_CANDIDATE, "").replace(
                "{\"zones\": [1, 2, 3], \"fareScale\": \"tfl_lu\", \"discount\": \"adult\", \"peakStatus\": \"PEAK\", \"amountPence\": 390},",
                ""
        );

        QueryResult<SingleFareValue> result = core(missingPeakFareTableRow).querySingleFare(singleFare("A", "B"));

        assertFalse(hasCandidate(result, "A-B-default", PeakStatus.PEAK));
        assertTrue(hasCandidate(result, "A-B-default", PeakStatus.OFF_PEAK));
    }

    @Test
    void alternativeCandidateWithoutRequiredEvidenceIsRejectedAtSnapshotLoad() {
        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> core(catalogue(DEFAULT_CANDIDATE + "," + ALT_NO_EVIDENCE_CANDIDATE, DEFAULT_REFERENCE_PRICING))
        );

        assertTrue(exception.getMessage().contains("ALTERNATIVE candidate must specify at least one required evidence station"));
    }

    @Test
    void alternativeCandidateWithoutCompleteEnRouteStationsIsRejectedAtSnapshotLoad() {
        String missingRoute = ALT_P_PINK_CANDIDATE.replace(
                "\"enRouteStations\": [\"A\", \"P\", \"B\"],", ""
        );
        SnapshotValidationException missingException = assertThrows(
                SnapshotValidationException.class,
                () -> core(catalogue(DEFAULT_CANDIDATE + "," + missingRoute, DEFAULT_REFERENCE_PRICING))
        );
        assertTrue(missingException.getMessage().contains("en-route stations must include its origin and destination"));

        String missingEvidenceStation = ALT_P_PINK_CANDIDATE.replace(
                "\"enRouteStations\": [\"A\", \"P\", \"B\"]",
                "\"enRouteStations\": [\"A\", \"B\"]"
        );
        SnapshotValidationException evidenceException = assertThrows(
                SnapshotValidationException.class,
                () -> core(catalogue(DEFAULT_CANDIDATE + "," + missingEvidenceStation, DEFAULT_REFERENCE_PRICING))
        );
        assertTrue(evidenceException.getMessage().contains("evidence station must be en route: P"));
    }

    @Test
    void lowerPinkAlternativeCarriesFullEvidenceRequirement() {
        QueryResult<SingleFareValue> result = core(catalogue(
                DEFAULT_CANDIDATE + "," + ALT_P_PINK_CANDIDATE,
                DEFAULT_REFERENCE_PRICING + "," + fixedPricing("A-B-via-P", "OFF_PEAK", 280, "OPERATOR_OVERRIDE")
        )).querySingleFare(singleFare("A", "B"));

        Candidate<SingleFareValue> candidate = candidate(result, "A-B-via-P", PeakStatus.OFF_PEAK);
        assertEquals(Money.ofPence(280), fare(candidate, PeakStatus.OFF_PEAK));
        assertTrue(candidate.qualificationMetadata().get("requiredStations").contains("P"));
        assertTrue(candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("PINK_READER"));
        assertEquals("[A, B, P]", candidate.qualificationMetadata().get("enRouteStations"));
    }

    @Test
    void unpricedHigherPinkFallbackIsOmittedUntilCompliantPricingIsAdded() {
        String unpricedNationalRailAlternative = ALT_P_PINK_CANDIDATE
                .replace("\"fareScale\": \"tfl_lu\"", "\"fareScale\": \"nr_t\"")
                .replace("[\"tfl_lu_allowed\"]", "[\"nr_required\", \"tfl_lu_allowed\"]");

        QueryResult<SingleFareValue> result = core(catalogue(
                DEFAULT_CANDIDATE + "," + unpricedNationalRailAlternative,
                DEFAULT_REFERENCE_PRICING
        )).querySingleFare(singleFare("A", "B"));

        assertFalse(hasCandidate(result, "A-B-via-P", PeakStatus.PEAK));
        assertFalse(hasCandidate(result, "A-B-via-P", PeakStatus.OFF_PEAK));
    }

    @Test
    void equalPinkAlternativeIsSuppressedAndHigherPinkFareDataIsRejected() {
        QueryResult<SingleFareValue> equal = core(catalogue(
                DEFAULT_CANDIDATE + "," + ALT_P_PINK_CANDIDATE,
                DEFAULT_REFERENCE_PRICING + "," + fixedPricing("A-B-via-P", "OFF_PEAK", 300, "OPERATOR_OVERRIDE")
        )).querySingleFare(singleFare("A", "B"));
        assertFalse(hasCandidate(equal, "A-B-via-P", PeakStatus.OFF_PEAK));

        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> core(catalogue(
                        DEFAULT_CANDIDATE + "," + ALT_P_PINK_CANDIDATE,
                        DEFAULT_REFERENCE_PRICING + "," + fixedPricing("A-B-via-P", "PEAK", 455, "OPERATOR_OVERRIDE")
                ))
        );
        assertTrue(exception.getMessage().contains("pink-demonstrable route candidate A-B-via-P"));
    }

    @Test
    void mixedHigherAlternativeIsRejectedAsOnePinkDemonstrableRouting() {
        SnapshotValidationException exception = assertThrows(
                SnapshotValidationException.class,
                () -> core(catalogue(
                        DEFAULT_CANDIDATE + "," + ALT_PQ_MIXED_CANDIDATE,
                        DEFAULT_REFERENCE_PRICING + "," + fixedPricing("A-B-via-PQ", "PEAK", 455, "OPERATOR_OVERRIDE")
                ))
        );

        assertTrue(exception.getMessage().contains("pink-demonstrable route candidate A-B-via-PQ"));
    }

    @Test
    void disjunctiveEvidenceIsRepresentedByOneQualificationRequirementGroup() {
        QueryResult<SingleFareValue> result = core(catalogue(
                DEFAULT_CANDIDATE + "," + ALT_P_Q_OR_E_CANDIDATE,
                DEFAULT_REFERENCE_PRICING
                        + "," + fixedPricing("A-B-via-P-Q-or-E", "OFF_PEAK", 280, "OPERATOR_OVERRIDE")
        )).querySingleFare(singleFare("A", "B"));

        Candidate<SingleFareValue> viaQOrE = candidate(result, "A-B-via-P-Q-or-E", PeakStatus.OFF_PEAK);
        assertEquals("mixed", viaQOrE.qualificationMetadata().get("routeId"));
        assertEquals("Via P and Q or E", viaQOrE.qualificationMetadata().get("routeDescription"));
        assertTrue(viaQOrE.qualificationMetadata().get("qualificationRequirementGroups.OFF_PEAK").contains("[P]"));
        assertTrue(viaQOrE.qualificationMetadata().get("qualificationRequirementGroups.OFF_PEAK").contains("[E, Q]"));
    }

    @Test
    void generatedFallbackStillWorksWhenNoExplicitCandidatesExist() {
        QueryResult<SingleFareValue> result = core(FareDataFixtures.BASE_SNAPSHOT).querySingleFare(singleFare("A", "B"));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                "ALTERNATIVE".equals(candidate.qualificationMetadata().get(FareMetadata.ROUTING_TYPE))));
        assertTrue(result.candidates().stream().anyMatch(candidate ->
                candidate.qualificationMetadata().get("routeDemonstrationMethods").contains("PINK_READER")));
    }

    private static String catalogue(String candidates, String pricing) {
        return FareDataFixtures.BASE_SNAPSHOT.replace(
                "\"alternativeFares\": [",
                "\"routeDescriptions\": [\n"
                        + "                {\"routeId\": \"0\", \"description\": \"Default route\", \"operatorCode\": \"0\", \"defaultRoute\": true},\n"
                        + "                {\"routeId\": \"1135\", \"description\": \"Via Q\", \"operatorCode\": \"1135\", \"defaultRoute\": false},\n"
                        + "                {\"routeId\": \"pink\", \"description\": \"Via P\", \"operatorCode\": \"pink\", \"defaultRoute\": false},\n"
                        + "                {\"routeId\": \"mixed\", \"description\": \"Via P and Q\", \"operatorCode\": \"mixed\", \"defaultRoute\": false}\n"
                        + "              ],\n"
                        + "              \"fareRouteCandidates\": [" + candidates + "],\n"
                        + "              \"routePricing\": [" + pricing + "],\n"
                        + "              \"alternativeFares\": ["
        );
    }

    private static String referencePricing(String candidateId, String peakStatus, String fareScale) {
        return "{\"candidateId\": \"" + candidateId + "\", \"discount\": \"adult\", \"peakStatus\": \"" + peakStatus
                + "\", \"pricingType\": \"FARE_TABLE_REFERENCE\", \"fareScale\": \"" + fareScale
                + "\", \"zones\": [1, 2, 3], \"fareSource\": \"ROUTE_TABLE\"}";
    }

    private static String fixedPricing(String candidateId, String peakStatus, int amountPence, String source) {
        return "{\"candidateId\": \"" + candidateId + "\", \"discount\": \"adult\", \"peakStatus\": \"" + peakStatus
                + "\", \"pricingType\": \"FIXED_AMOUNT_OVERRIDE\", \"amountPence\": " + amountPence
                + ", \"fareSource\": \"" + source + "\"}";
    }

    private static Candidate<SingleFareValue> candidate(QueryResult<SingleFareValue> result, String routeCandidateId, PeakStatus peakStatus) {
        return result.candidates().stream()
                .filter(candidate -> routeCandidateId.equals(candidate.qualificationMetadata().get("routeCandidateId")))
                .filter(candidate -> candidate.value().fare(peakStatus).isPresent())
                .findFirst()
                .orElseThrow();
    }

    private static boolean hasCandidate(QueryResult<SingleFareValue> result, String routeCandidateId, PeakStatus peakStatus) {
        return result.candidates().stream()
                .anyMatch(candidate -> routeCandidateId.equals(candidate.qualificationMetadata().get("routeCandidateId"))
                        && candidate.value().fare(peakStatus).isPresent());
    }

    private static Money fare(Candidate<SingleFareValue> candidate, PeakStatus peakStatus) {
        return candidate.value().fare(peakStatus).orElseThrow();
    }

    private static DefaultFareFinderCore core(String snapshotJson) {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot(snapshotJson))));
    }

    private static SingleFareQuery singleFare(String origin, String destination) {
        return new SingleFareQuery(new StationId(origin), new StationId(destination), QUERY_DATE, ADULT, TravelcardContext.NONE);
    }

    private static final String DEFAULT_REFERENCE_PRICING = referencePricing("A-B-default", "PEAK", "tfl_lu")
            + "," + referencePricing("A-B-default", "OFF_PEAK", "tfl_lu");

    private static final String DEFAULT_CANDIDATE = """
            {
              "id": "A-B-default", "origin": "A", "destination": "B", "routeId": "0",
              "routingType": "DEFAULT", "description": "Default route",
              "zones": [1, 2, 3], "zoneSequence": [1, 2, 3], "lowZone": 1, "highZone": 3,
              "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"],
              "pathSignature": "catalogue:A-B-default", "evidenceRequirementGroups": [],
              "source": "OPERATOR_TABLE"
            }
            """;

    private static final String ALT_Q_OSI_CANDIDATE = """
            {
              "id": "A-B-via-Q", "origin": "A", "destination": "B", "routeId": "1135",
              "routingType": "ALTERNATIVE", "description": "Via Q",
              "zones": [1, 2, 3], "zoneSequence": [1, 2, 3], "lowZone": 1, "highZone": 3,
              "fareScale": "nr_t", "tariffAttributes": ["nr_required", "tfl_lu_allowed"],
              "pathSignature": "catalogue:A-B-via-Q",
              "enRouteStations": ["A", "Q", "B"],
              "evidenceRequirementGroups": [
                {"id": "via-q", "requirements": [{"station": "Q", "methods": ["OSI"], "required": true}]}
              ],
              "source": "OPERATOR_TABLE"
            }
            """;

    private static final String ALT_NO_EVIDENCE_CANDIDATE = """
            {
              "id": "A-B-no-evidence", "origin": "A", "destination": "B", "routeId": "1135",
              "routingType": "ALTERNATIVE", "description": "No evidence alternative",
              "zones": [1, 2, 3], "zoneSequence": [1, 2, 3], "lowZone": 1, "highZone": 3,
              "fareScale": "nr_t", "tariffAttributes": ["nr_required", "tfl_lu_allowed"],
              "pathSignature": "catalogue:A-B-no-evidence",
              "enRouteStations": ["A", "B"],
              "evidenceRequirementGroups": [],
              "source": "OPERATOR_TABLE"
            }
            """;

    private static final String ALT_P_PINK_CANDIDATE = """
            {
              "id": "A-B-via-P", "origin": "A", "destination": "B", "routeId": "pink",
              "routingType": "ALTERNATIVE", "description": "Via P",
              "zones": [1, 2, 3], "zoneSequence": [1, 2, 3], "lowZone": 1, "highZone": 3,
              "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"],
              "pathSignature": "catalogue:A-B-via-P",
              "enRouteStations": ["A", "P", "B"],
              "evidenceRequirementGroups": [
                {"id": "via-p", "requirements": [{"station": "P", "methods": ["PINK_READER"], "required": true}]}
              ],
              "source": "OPERATOR_TABLE"
            }
            """;

    private static final String ALT_P_Q_OR_E_CANDIDATE = """
            {
              "id": "A-B-via-P-Q-or-E", "origin": "A", "destination": "B", "routeId": "mixed",
              "routingType": "ALTERNATIVE", "description": "Via P and Q or E",
              "zones": [1, 2, 3], "zoneSequence": [1, 2, 3], "lowZone": 1, "highZone": 3,
              "fareScale": "tfl_lu", "tariffAttributes": ["tfl_lu_allowed"],
              "pathSignature": "catalogue:A-B-via-P-Q-or-E",
              "enRouteStations": ["A", "P", "Q", "E", "B"],
              "evidenceRequirementGroups": [
                {"id": "via-p", "requirements": [{"station": "P", "methods": ["PINK_READER"], "required": true}]},
                {"id": "via-q-or-e", "requirements": [
                  {"station": "Q", "methods": ["OSI"], "required": true},
                  {"station": "E", "methods": ["OSI"], "required": true}
                ]}
              ],
              "source": "OPERATOR_TABLE"
            }
            """;

    private static final String ALT_PQ_MIXED_CANDIDATE = """
            {
              "id": "A-B-via-PQ", "origin": "A", "destination": "B", "routeId": "mixed",
              "routingType": "ALTERNATIVE", "description": "Via P and Q",
              "zones": [1, 2, 3], "zoneSequence": [1, 2, 3], "lowZone": 1, "highZone": 3,
              "fareScale": "nr_t", "tariffAttributes": ["nr_required", "tfl_lu_allowed"],
              "pathSignature": "catalogue:A-B-via-PQ",
              "enRouteStations": ["A", "P", "Q", "B"],
              "evidenceRequirementGroups": [
                {"id": "via-p", "requirements": [{"station": "P", "methods": ["PINK_READER"], "required": true}]},
                {"id": "via-q", "requirements": [{"station": "Q", "methods": ["OSI"], "required": true}]}
              ],
              "source": "OPERATOR_TABLE"
            }
            """;
}
