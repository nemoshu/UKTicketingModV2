package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.BusTramFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.CapLevelQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TravelcardContext;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundle;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminConfigurationBundleCodec;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ExampleFareDataTest {
    private static final LocalDate QUERY_DATE = LocalDate.parse("2025-02-01");
    private static final DiscountEntitlement ADULT = new DiscountEntitlement("adult");
    private static final DiscountEntitlement RAILCARD =
            new DiscountEntitlement("national_rail_railcard_and_gold_card");

    @Test
    void checkedInExampleIsAnImportReadyFareDataOnlyBundle() {
        AdminSubmissionResult<AdminConfigurationBundle> decoded =
                new AdminConfigurationBundleCodec().decode(ExampleFareDataFixtures.bundleJson());

        assertTrue(decoded.accepted(), () -> decoded.messages().toString());
        AdminConfigurationBundle bundle = decoded.value().orElseThrow();
        assertTrue(bundle.administratorAccounts().isEmpty());
        assertTrue(bundle.travelcardProducts().isEmpty());
        assertTrue(bundle.concessionClasses().isEmpty());
        assertTrue(bundle.busRoutes().isEmpty());
        assertTrue(bundle.tramStops().isEmpty());
        assertTrue(bundle.validationDevices().isEmpty());
        assertTrue(bundle.gatelineSettings().isEmpty());
        assertEquals(1, bundle.fareDataSnapshots().orElseThrow().size());

        JsonObject snapshot = JsonParser.parseString(ExampleFareDataFixtures.bundleJson())
                .getAsJsonObject()
                .getAsJsonArray("fareDataSnapshots")
                .get(0)
                .getAsJsonObject();
        JsonObject network = snapshot.getAsJsonObject("transportNetwork");
        assertEquals(157, snapshot.getAsJsonArray("stations").size());
        assertTrue(ExampleFareDataFixtures.snapshot().stations().stream()
                .allMatch(station -> !station.pomShortName().isBlank()
                        && station.pomShortName().codePointCount(0, station.pomShortName().length()) <= 15));
        assertEquals(157, ExampleFareDataFixtures.snapshot().stations().stream()
                .map(uk.co.nemoshu.uk_ticketing_mod.core.fares.Station::pomShortName).distinct().count());
        assertEquals(222, network.getAsJsonArray("nodes").size());
        assertEquals(242, network.getAsJsonArray("serviceEdges").size());
        assertEquals(81, network.getAsJsonArray("transferEdges").size());
        assertEquals(17, network.getAsJsonArray("osiLinks").size());
        assertEquals(4, network.getAsJsonArray("pinkReaders").size());
        assertTrue(network.getAsJsonArray("pinkReaders").asList().stream()
                .map(element -> element.getAsJsonObject())
                .allMatch(reader -> reader.get("id").getAsString().equals("pink-" + reader.get("station").getAsString())
                        && reader.get("station").getAsString()
                        .equals(reader.get("demonstratesStation").getAsString())
                        && reader.getAsJsonArray("onTransferEdges").size() == 1));
        assertTrue(snapshot.getAsJsonArray("stations").asList().stream()
                .map(element -> element.getAsJsonObject().get("id").getAsString())
                .allMatch(id -> id.matches("[A-Z0-9]+")));

        JsonObject report = JsonParser.parseString(ExampleFareDataFixtures.networkReportJson()).getAsJsonObject();
        assertEquals(14, report.getAsJsonArray("retainedV1StationAliases").size());
        assertEquals(41, report.getAsJsonArray("generatedStations").size());
        assertEquals(4, report.getAsJsonArray("splitFarewiseStations").size());
        assertEquals(23, report.getAsJsonObject("pinkReaderAnalysis")
                .getAsJsonArray("recommendations").size());
        assertEquals(4, report.getAsJsonObject("pinkReaderAnalysis")
                .getAsJsonArray("installationShortlist").size());
        assertEquals(4, report.getAsJsonObject("pinkReaderAnalysis")
                .getAsJsonArray("installedReaders").size());
        assertTrue(report.getAsJsonObject("pinkReaderAnalysis")
                .getAsJsonArray("shortlistAvoidingPathConflicts").isEmpty());
        assertEquals(17, report.getAsJsonObject("mandatoryOsiHigherFareAnalysis")
                .get("auditedLinks").getAsInt());
        assertEquals(8, report.getAsJsonObject("mandatoryOsiHigherFareAnalysis")
                .getAsJsonArray("linksWithHigherFares").size());
        assertEquals(34, report.getAsJsonObject("mandatoryOsiHigherFareAnalysis")
                .get("findingCount").getAsInt());
        assertTrue(report.getAsJsonArray("generatedStations").asList().stream()
                .map(element -> element.getAsJsonObject())
                .anyMatch(station -> station.get("name").getAsString().equals("West Glacialedge")
                        && station.getAsJsonArray("zones").toString().equals("[2,3]")
                        && station.get("assignedFareScale").getAsString().equals("tfl_lu_nr")));
        var hPlatformEdges = network.getAsJsonArray("serviceEdges").asList().stream()
                .map(element -> element.getAsJsonObject())
                .filter(edge -> edge.get("id").getAsString().matches(".*(?:ICCH|NNVH|NXSH|OCCH).*"))
                .toList();
        assertEquals(10, hPlatformEdges.size());
        assertTrue(hPlatformEdges.stream().allMatch(edge -> edge.getAsJsonArray("tariffAttributes").toString()
                .equals("[\"v1_fare_scale_2\"]")));
    }

    @Test
    void migratedTariffsDriveRepresentativeRailBusAndCapQueries() {
        DefaultFareFinderCore fareFinder = ExampleFareDataFixtures.fareFinder();

        var rail = fareFinder.querySingleFare(new SingleFareQuery(
                new StationId("ACG"),
                new StationId("PNE"),
                QUERY_DATE,
                ADULT,
                TravelcardContext.NONE
        ));
        assertTrue(rail.candidates().stream().anyMatch(candidate ->
                "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && candidate.value().fare(PeakStatus.PEAK).orElseThrow().equals(Money.ofPence(290))
                        && candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow().equals(Money.ofPence(280))));

        var railcard = fareFinder.querySingleFare(new SingleFareQuery(
                new StationId("ACG"),
                new StationId("PNE"),
                QUERY_DATE,
                RAILCARD,
                TravelcardContext.NONE
        ));
        assertTrue(railcard.candidates().stream().anyMatch(candidate ->
                candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow().equals(Money.ofPence(185))));

        var nationalRail = fareFinder.querySingleFare(new SingleFareQuery(
                new StationId("AIF"),
                new StationId("MBT"),
                QUERY_DATE,
                ADULT,
                TravelcardContext.NONE
        ));
        assertTrue(nationalRail.candidates().stream().anyMatch(candidate ->
                "nr".equals(candidate.qualificationMetadata().get("resolvedFareScale"))
                        && candidate.value().fare(PeakStatus.PEAK).orElseThrow().equals(Money.ofPence(400))
                        && candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow().equals(Money.ofPence(320))));

        var hPlatformOsiJourney = fareFinder.querySingleFare(new SingleFareQuery(
                new StationId("NXSH"),
                new StationId("END"),
                QUERY_DATE,
                ADULT,
                TravelcardContext.NONE
        ));
        assertTrue(hPlatformOsiJourney.candidates().stream().anyMatch(candidate ->
                candidate.qualificationMetadata().getOrDefault("osiLinksUsed", "")
                        .contains("planned-ICCH-to-ICC")
                        && "ALTERNATIVE".equals(candidate.qualificationMetadata().get("routingType"))
                        && "nr".equals(candidate.qualificationMetadata().get("resolvedFareScale"))
                        && candidate.value().fare(PeakStatus.PEAK).orElseThrow().equals(Money.ofPence(460))
                        && candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow().equals(Money.ofPence(370))),
                () -> hPlatformOsiJourney.candidates().toString());
        assertTrue(hPlatformOsiJourney.candidates().stream().anyMatch(candidate ->
                "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && "[]".equals(candidate.qualificationMetadata().get("osiLinksUsed"))
                        && "nr".equals(candidate.qualificationMetadata().get("resolvedFareScale"))
                        && candidate.value().fare(PeakStatus.PEAK).orElseThrow().equals(Money.ofPence(390))
                        && candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow().equals(Money.ofPence(320))),
                () -> hPlatformOsiJourney.candidates().toString());

        var optionalOsi = fareFinder.querySingleFare(new SingleFareQuery(
                new StationId("PNE"),
                new StationId("PNW"),
                QUERY_DATE,
                ADULT,
                TravelcardContext.NONE
        ));
        assertTrue(optionalOsi.candidates().stream().anyMatch(candidate ->
                "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && "[]".equals(candidate.qualificationMetadata().get("osiLinksUsed"))));

        var bus = fareFinder.queryBusTramFlatFare(new BusTramFareQuery(
                QUERY_DATE,
                ADULT,
                TransportMode.BUS,
                TravelcardContext.NONE
        ));
        assertEquals(Money.ofPence(175), bus.candidates().get(0).value().fare());
        assertEquals(Duration.ofSeconds(3720), bus.candidates().get(0).value().hopperWindow());

        var cap = fareFinder.queryCapLevel(new CapLevelQuery(
                new CapIdentity("off_peak"),
                Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(1, 2))),
                QUERY_DATE,
                ADULT
        ));
        assertEquals(Money.ofPence(850), cap.candidates().get(0).value());
    }

    @Test
    void hullsandsNativeOsiHasADemonstrableRouteWithoutPlannedLinks() {
        DefaultFareFinderCore fareFinder = ExampleFareDataFixtures.fareFinder();
        var result = fareFinder.querySingleFare(new SingleFareQuery(
                new StationId("CWU"), new StationId("FHM"), QUERY_DATE, ADULT, TravelcardContext.NONE));

        assertTrue(result.candidates().stream().anyMatch(candidate ->
                "[v1-HSD-1A-to-HSDUND-1]".equals(candidate.qualificationMetadata().get("osiLinksUsed"))
                        && "[OSI]".equals(candidate.qualificationMetadata().get("routeDemonstrationMethods"))),
                () -> result.candidates().toString());
    }

    @Test
    void configuredPinkReaderWitnessFaresRemainAvailable() {
        DefaultFareFinderCore fareFinder = ExampleFareDataFixtures.fareFinder();
        var readers = JsonParser.parseString(ExampleFareDataFixtures.networkReportJson())
                .getAsJsonObject()
                .getAsJsonObject("pinkReaderAnalysis")
                .getAsJsonArray("installationShortlist");

        for (var element : readers) {
            JsonObject reader = element.getAsJsonObject();
            JsonObject witness = reader.getAsJsonObject("witness");
            JsonObject demonstrated = witness.getAsJsonObject("demonstratedPath");
            String station = reader.get("station").getAsString();
            var result = fareFinder.querySingleFare(new SingleFareQuery(
                    new StationId(witness.get("origin").getAsString()),
                    new StationId(witness.get("destination").getAsString()),
                    QUERY_DATE,
                    ADULT,
                    TravelcardContext.NONE
            ));

            assertTrue(result.candidates().stream().anyMatch(candidate ->
                            candidate.value().fare(PeakStatus.PEAK).orElseThrow()
                                    .equals(Money.ofPence(demonstrated.getAsJsonObject("adultAmountPence")
                                            .get("PEAK").getAsInt()))
                                    && candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow()
                                    .equals(Money.ofPence(demonstrated.getAsJsonObject("adultAmountPence")
                                            .get("OFF_PEAK").getAsInt()))),
                    () -> station + " pink reader: " + result.candidates());
        }
    }

    @Test
    void reportedHigherMandatoryOsiFaresAreExposedByFareFinder() {
        DefaultFareFinderCore fareFinder = ExampleFareDataFixtures.fareFinder();
        var findings = JsonParser.parseString(ExampleFareDataFixtures.networkReportJson())
                .getAsJsonObject()
                .getAsJsonObject("mandatoryOsiHigherFareAnalysis")
                .getAsJsonArray("findings");

        for (var element : findings) {
            JsonObject finding = element.getAsJsonObject();
            String osiLink = finding.get("osiLink").getAsString();
            String origin = finding.get("origin").getAsString();
            String destination = finding.get("destination").getAsString();
            var result = fareFinder.querySingleFare(new SingleFareQuery(
                    new StationId(origin),
                    new StationId(destination),
                    QUERY_DATE,
                    ADULT,
                    TravelcardContext.NONE
            ));
            var adultComparisons = finding.getAsJsonArray("higherFares").asList().stream()
                    .map(row -> row.getAsJsonObject())
                    .filter(fare -> fare.get("discount").getAsString().equals("adult"))
                    .toList();
            assertTrue(!adultComparisons.isEmpty(), () -> osiLink + " has no adult comparison");
            for (JsonObject comparison : adultComparisons) {
                PeakStatus peakStatus = PeakStatus.valueOf(comparison.get("peakStatus").getAsString());
                Money alternativeFare = Money.ofPence(comparison.get("alternativeAmountPence").getAsInt());
                Money reported = Money.ofPence(comparison.get("defaultAmountPence").getAsInt());
                var defaultRoute = result.candidates().stream()
                        .filter(candidate -> "DEFAULT".equals(candidate.qualificationMetadata().get("routingType")))
                        .findFirst().orElseThrow();
                Money actual = defaultRoute.value().fare(peakStatus).orElseThrow();

                // The migration report compares shortest paths. In both directions the
                // longer zone 2 path has a cheaper adult off-peak price and needs no proof.
                if (peakStatus == PeakStatus.OFF_PEAK && ((origin.equals("MSP") && destination.equals("SLS"))
                        || (origin.equals("SLS") && destination.equals("MSP")))) {
                    assertEquals(Money.ofPence(230), reported);
                    assertEquals("[2]", defaultRoute.qualificationMetadata().get("zonesTraversed"));
                    assertEquals("[]", defaultRoute.qualificationMetadata().get("routeDemonstrationStations"));
                    assertEquals(Money.ofPence(200), actual);
                } else {
                    assertEquals(reported, actual, () -> osiLink + " " + peakStatus + " default");
                }
                assertTrue(alternativeFare.compareTo(actual) > 0);
                assertTrue(result.candidates().stream().anyMatch(candidate ->
                                "ALTERNATIVE".equals(candidate.qualificationMetadata().get("routingType"))
                                        && candidate.qualificationMetadata().getOrDefault("osiLinksUsed", "")
                                        .contains(osiLink)
                                        && candidate.value().fare(peakStatus).orElseThrow().equals(alternativeFare)),
                        () -> osiLink + " " + peakStatus + " alternative: " + result.candidates());
            }
        }
    }
}
