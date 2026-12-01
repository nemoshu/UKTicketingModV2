package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.testing.ExampleFareDataFixtures;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

final class ExamplePinkReaderRouteTest {
    @Test
    void configuredPinkReadersRecordRouteEvidenceOnTheirAuditedWitnesses() {
        FareDataSnapshot snapshot = ExampleFareDataFixtures.snapshot();
        var readers = JsonParser.parseString(ExampleFareDataFixtures.networkReportJson())
                .getAsJsonObject()
                .getAsJsonObject("pinkReaderAnalysis")
                .getAsJsonArray("installationShortlist");

        for (var element : readers) {
            JsonObject reader = element.getAsJsonObject();
            JsonObject witness = reader.getAsJsonObject("witness");
            String station = reader.get("station").getAsString();
            String transferEdge = reader.get("transferEdge").getAsString();
            var routes = new RouteGenerator().generate(
                    snapshot,
                    new StationId(witness.get("origin").getAsString()),
                    new StationId(witness.get("destination").getAsString())
            );

            assertTrue(routes.stream().anyMatch(route ->
                            route.transferEdgesUsed().contains(transferEdge)
                                    && route.routeDemonstrationStations().contains(new StationId(station))
                                    && route.routeDemonstrationMethods().contains("PINK_READER")
                                    && route.routeDemonstrationMethodsByStation()
                                    .getOrDefault(new StationId(station), java.util.Set.of())
                                    .contains("PINK_READER")),
                    () -> station + " pink reader was not recorded on " + routes);
        }
    }
}
