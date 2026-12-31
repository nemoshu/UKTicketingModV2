package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.PublicFarePrices;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.QueryResult;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminConfigurationBundleCodec;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicFareFinderInputService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareFinderService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareResult;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareTransition;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareTransitionKind;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletFareFinderRenderingTest {
    @Test
    void datedExampleShowsUnavailableForOmittedRailBZoneFiveRailcardFare(@TempDir Path directory) throws Exception {
        String bundle;
        try (var input = getClass().getResourceAsStream("/example-2026-11-02.json")) {
            bundle = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        var decoded = new AdminConfigurationBundleCodec().decode(bundle);
        assertTrue(decoded.accepted(), () -> decoded.messages().toString());
        var snapshot = decoded.value().orElseThrow().fareDataSnapshots().orElseThrow().get(0);
        assertEquals("2026-11-02", snapshot.get("validFrom").getAsString());
        assertEquals(429, snapshot.getAsJsonArray("fareTable").size());
        assertEquals(49, snapshot.getAsJsonArray("capLevels").size());
        assertEquals(2, snapshot.getAsJsonArray("busTramFares").size());

        // Exercise the missing combination on a test-only copy of the Zone 5 link.
        // Its normal Rail A attribute plus a Metro attribute selects Rail B.
        var edges = snapshot.getAsJsonObject("transportNetwork").getAsJsonArray("serviceEdges");
        for (var element : edges) {
            var edge = element.getAsJsonObject();
            if ("mtr-nr-national-rail-AIF-ARS".equals(edge.get("id").getAsString())) {
                edge.getAsJsonArray("tariffAttributes").add("v1_fare_scale_0");
            }
        }
        new JsonFareDataSnapshotStore(directory).publish(snapshot.toString());
        var finder = new PublicSingleFareFinderService(directory);
        var from = new StationId("ARS");
        var to = new StationId("AIF");
        var date = LocalDate.of(2026, 11, 2);
        var adult = finder.querySingleFare(from, to, date, DiscountEntitlement.ADULT)
                .resolvedResult().candidates().get(0);
        assertEquals("nr_t", adult.qualificationMetadata().get("resolvedFareScale"));
        assertEquals(Money.ofPence(270), adult.value().fare(PeakStatus.OFF_PEAK).orElseThrow());

        var railcard = finder.querySingleFare(from, to, date,
                new DiscountEntitlement("national_rail_railcard_and_gold_card"));
        assertTrue(railcard.resolvedResult().candidates().isEmpty());
        assertTrue(renderSingleFare(railcard).contains("No single fare was found for this journey."));
    }

    @Test
    void rendersSingleFareCandidatesAsPassengerRouteBlocksWithEscapedMetadata() throws Exception {
        String html = renderSingleFare(new QueryResult<>(List.of(new Candidate<>(
                new SingleFareValue(Map.of(
                        PeakStatus.PEAK, Money.ofPence(420),
                        PeakStatus.OFF_PEAK, Money.ofPence(310)
                )),
                Map.of(
                        "routingType", "ALTERNATIVE",
                        "routeDescription", "Via <Central>",
                        "qualificationRequirementGroups", "[P, Q];[R]",
                        "routeDemonstrationMethods", "[OSI]"
                )
        ))));

        assertTrue(html.contains("Alternative routing"));
        assertTrue(html.contains("Via &lt;Central&gt;"));
        assertTrue(html.contains("Peak"));
        assertTrue(html.contains("06:30 to 09:30"));
        assertTrue(html.contains("16:00 to 19:00, except public holidays."));
        assertTrue(html.contains("Evening journeys from outside Zone 1 into Zone 1 are off-peak."));
        assertTrue(html.contains("\u00a34.20"));
        assertTrue(html.contains("Off peak"));
        assertTrue(html.contains("\u00a33.10"));
        assertTrue(html.contains("one of P or Q and R"));
        assertTrue(html.contains("Qualification metadata"));
        assertTrue(html.contains("routeDemonstrationMethods"));
        assertFalse(html.contains("06:05-09:27"));
        assertFalse(html.contains("06:35-09:27"));
        assertFalse(html.contains("16:05-19:27"));
        assertFalse(html.contains("16:05-18:57"));
        assertFalse(html.contains("Via <Central>"));
    }

    @Test
    void rendersConfiguredStationNamesAcrossAlternativeAndRequiredEvidenceGroups() throws Exception {
        String html = renderSingleFare(new PublicSingleFareResult(new QueryResult<>(List.of(new Candidate<>(
                new SingleFareValue(Map.of(PeakStatus.OFF_PEAK, Money.ofPence(310))),
                Map.of(
                        "routingType", "ALTERNATIVE",
                        "qualificationRequirementGroups", "[P, Q];[R]"
                )
        ))), Map.of(), Map.of(
                new StationId("P"), "Paddington <Main>",
                new StationId("Q"), "Queen's Park",
                new StationId("R"), "Richmond & District"
        )));

        assertTrue(html.contains("one of Paddington &lt;Main&gt; or Queen&#x27;s Park and Richmond &amp; District"));
        assertTrue(html.contains("[P, Q];[R]"));
        assertFalse(html.contains("Paddington <Main>"));
        assertFalse(html.contains("Richmond & District"));
    }

    @Test
    void oneStationWithSeparatorsNamesOnlyThatStation() throws Exception {
        String html = renderSingleFare(new PublicSingleFareResult(new QueryResult<>(List.of(new Candidate<>(
                new SingleFareValue(Map.of(PeakStatus.OFF_PEAK, Money.ofPence(280))),
                Map.of("qualificationRequirementGroups", "json:[[\"P, West;[Q]\"]]")
        ))), Map.of(), Map.of(
                new StationId("P, West;[Q]"), "Main & West",
                new StationId("P"), "Other Platform",
                new StationId("West"), "West Cross"
        )));
        assertTrue(html.contains("through Main &amp; West."));
        assertFalse(html.contains("Other Platform"));
        assertFalse(html.contains("West Cross"));
    }

    @Test
    void fallsBackToStableStationIdentifierWhenDisplayNameIsMissing() throws Exception {
        String html = renderSingleFare(new PublicSingleFareResult(new QueryResult<>(List.of(new Candidate<>(
                new SingleFareValue(Map.of(PeakStatus.OFF_PEAK, Money.ofPence(310))),
                Map.of("qualificationRequirementGroups", "[KNOWN];[MISSING]")
        ))), Map.of(), Map.of(new StationId("KNOWN"), "Known station")));

        assertTrue(html.contains("Known station and MISSING"));
    }

    @Test
    void comparisonFormWorksWithoutScriptsAndLinksToEveryTravelcard() throws Exception {
        String template;
        try (var stream = getClass().getResourceAsStream(
                "/assets/uk-ticketing-mod/web/templates/fare-finder-caps-and-travelcards.html"
        )) {
            template = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }

        assertTrue(template.contains("action=\"/fare-finder/caps-and-travelcards\""));
        assertTrue(template.contains("name=\"lowZone\""));
        assertTrue(template.contains("name=\"highZone\""));
        assertTrue(template.contains("name=\"discount\""));
        assertTrue(template.contains("href=\"#all-travelcards\""));
        assertFalse(template.contains("<script"));
    }

    @Test
    void rendersCapPriceCandidatesWithIdentityAndApplicability() throws Exception {
        String html = renderCapPrices(List.of(new Candidate<>(
                Money.ofPence(860),
                Map.of(
                        "capIdentity", "all_day",
                        "applicabilityWindows", "internal-rule:04:30-04:30_NEXT_DAY",
                        "applicabilityDetails", """
                                [{"start":"09:27","end":"04:30","endNextDay":true,
                                  "journeys":["RAIL"],"farePeakStatuses":["OFF_PEAK"],
                                  "origins":["A <Central>"]},
                                 {"start":"04:30","end":"04:30","endNextDay":true,
                                  "journeys":["BUS","TRAM"],"farePeakStatuses":["ANY"],"origins":[]}]
                                """
                )
        )));

        assertTrue(html.contains("All-day cap"));
        assertFalse(html.contains("all_day"));
        assertTrue(html.contains("\u00a38.60"));
        assertTrue(html.contains("Journeys counted"));
        assertTrue(html.contains("off-peak rail journeys; 09:27 to 04:30 next day; starting at A &lt;Central&gt;"));
        assertTrue(html.contains("bus journeys, eligible tram journeys; throughout the railway day"));
        assertFalse(html.contains("internal-rule"));
    }

    @Test
    void rendersSingleFareTransitionValuesWithEffectiveDates() throws Exception {
        String html = renderSingleFare(new PublicSingleFareResult(new QueryResult<>(List.of(new Candidate<>(
                new SingleFareValue(Map.of(
                        PeakStatus.PEAK, Money.ofPence(420),
                        PeakStatus.OFF_PEAK, Money.ofPence(310)
                )),
                Map.of(
                        "candidateId", "A-B-default",
                        "routingType", "DEFAULT",
                        "routeDescription", "Direct route"
                )
        ))), Map.of("A-B-default", List.of(
                new PublicSingleFareTransition(
                        PublicSingleFareTransitionKind.FORTHCOMING,
                        LocalDate.parse("2026-09-01"),
                        new SingleFareValue(Map.of(
                                PeakStatus.PEAK, Money.ofPence(450),
                                PeakStatus.OFF_PEAK, Money.ofPence(330)
                        ))
                ),
                new PublicSingleFareTransition(
                        PublicSingleFareTransitionKind.PREVIOUS,
                        LocalDate.parse("2026-01-01"),
                        new SingleFareValue(Map.of(PeakStatus.OFF_PEAK, Money.ofPence(300)))
                )
        ))));

        assertTrue(html.contains("Transition fares"));
        assertTrue(html.contains("From 01/09/2026"));
        assertTrue(html.contains("Until 01/01/2026"));
        assertTrue(html.contains("Peak: \u00a34.50"));
        assertTrue(html.contains("Off peak: \u00a33.30"));
        assertTrue(html.contains("Off peak: \u00a33.00"));
    }

    @Test
    void rendersTravelcardPrices() throws Exception {
        String html = renderTravelcards(List.of(new TravelcardProductConfiguration(
                "z1_2_week",
                "Zones <1-2> weekly",
                ZoneSet.fromNumbers(1, 2),
                Money.ofPence(4520),
                7,
                true
        )));

        assertTrue(html.contains("Zones &lt;1-2&gt; weekly"));
        assertTrue(html.contains("\u00a345.20"));
        assertTrue(html.contains("Zones 1-2"));
        assertFalse(html.contains("[1, 2]"));
        assertTrue(html.contains("7 days"));
        assertFalse(html.contains("Zones <1-2> weekly"));
    }

    @Test
    void rendersEmptyCandidateSet() throws Exception {
        String html = renderSingleFare(new QueryResult<>(List.of()));

        assertTrue(html.contains("No single fare was found for this journey."));
    }

    @Test
    void rendersEscapedDiscoverableFareFinderOptionsAndPreservesSelection() throws Exception {
        String html = renderOptions(
                List.of(
                        new PublicFareFinderInputService.Option("A&1", "Alpha <Station> (Zone 1)"),
                        new PublicFareFinderInputService.Option("B", "Beta (Zone 2)")
                ),
                "A&1",
                "Select a station",
                "No stations"
        );

        assertTrue(html.contains("<option value=\"\" disabled>Select a station</option>"));
        assertTrue(html.contains("<option value=\"A&amp;1\" selected>Alpha &lt;Station&gt; (Zone 1)</option>"));
        assertFalse(html.contains("A&1"));
        assertFalse(html.contains("<Station>"));
    }

    @Test
    void rendersEmptyFareFinderOptionSetAsDisabledChoice() throws Exception {
        String html = renderOptions(List.of(), "", "Select a station", "No stations are available");

        assertTrue(html.contains("<option value=\"\" selected disabled>No stations are available</option>"));
    }

    @Test
    void preservesSelectedCustomerTravelcardProduct() throws Exception {
        String html = renderCustomerTravelcardOptions(List.of(
                new TravelcardProductConfiguration(
                        "z1_2_week", "Zones 1-2", ZoneSet.fromNumbers(1, 2), Money.ofPence(4520), 7, true
                ),
                new TravelcardProductConfiguration(
                        "z3_4_week", "Zones 3-4", ZoneSet.fromNumbers(3, 4), Money.ofPence(4520), 7, true
                )
        ), "z3_4_week");

        assertTrue(html.contains("<option value=\"z3_4_week\" selected>"));
        assertFalse(html.contains("<option value=\"z1_2_week\" selected>"));
    }

    @SuppressWarnings("unchecked")
    private static String renderSingleFare(QueryResult<SingleFareValue> result) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("singleFarePassengerResultsFragment", QueryResult.class);
        method.setAccessible(true);
        return (String) method.invoke(null, result);
    }

    private static String renderSingleFare(PublicSingleFareResult result) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("singleFarePassengerResultsFragment", PublicSingleFareResult.class);
        method.setAccessible(true);
        return (String) method.invoke(null, result);
    }

    @SuppressWarnings("unchecked")
    private static String renderCapPrices(List<Candidate<Money>> candidates) throws Exception {
        ZoneSet zones = ZoneSet.fromNumbers(1, 2);
        Method method = WebTicketingServlet.class.getDeclaredMethod("railCapPricesFragment", List.class, ZoneSet.class);
        method.setAccessible(true);
        return (String) method.invoke(null, candidates.stream().map(price -> new PublicFarePrices.RailCap(zones, price)).toList(), zones);
    }

    @SuppressWarnings("unchecked")
    private static String renderTravelcards(List<TravelcardProductConfiguration> products) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("publicTravelcardProductsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, products);
    }

    @SuppressWarnings("unchecked")
    private static String renderOptions(
            List<PublicFareFinderInputService.Option> options,
            String selectedValue,
            String prompt,
            String emptyLabel
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "publicFareFinderOptionsFragment", List.class, String.class, String.class, String.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, options, selectedValue, prompt, emptyLabel);
    }

    @SuppressWarnings("unchecked")
    private static String renderCustomerTravelcardOptions(
            List<TravelcardProductConfiguration> products,
            String selectedProductId
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "customerTravelcardProductOptionsFragment", List.class, String.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, products, selectedProductId);
    }
}
