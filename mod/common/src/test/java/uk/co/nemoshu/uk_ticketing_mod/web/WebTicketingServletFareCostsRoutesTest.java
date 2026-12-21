package uk.co.nemoshu.uk_ticketing_mod.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletFareCostsRoutesTest {
    @TempDir Path directory;

    @Test
    void servesBothFareCostPagesAndRedirectsBothOldAddressesWithoutQueries() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory);
        LocalDate today = LocalDate.now(RailwayClock.LONDON);
        LocalDate nextDate = today.plusDays(7);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).replaceSnapshots(List.of(
                snapshot(today.minusDays(3), 910), snapshot(nextDate, 990)
        ));
        var products = new JsonTravelcardProductRepository(world.travelcardProductsFile());
        products.upsert(product("covering-week", "Covering weekly Travelcard", 4400, 7, 1, 2, 3));
        products.upsert(product("dearer-week", "Dearer weekly Travelcard", 4700, 7, 2, 3, 4));
        products.upsert(product("other-card", "Outer zones Travelcard", 7200, 7, 4, 5));
        products.upsert(new TravelcardProductConfiguration("not-sold", "Withdrawn product", ZoneSet.fromNumbers(2, 3),
                Money.ofPence(100), 7, false));

        Server server = new Server(0);
        ServletContextHandler context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        context.addServlet(new ServletHolder(new WebTicketingServlet(new WebTicketingServices(world))), "/*");
        server.setHandler(context);
        try {
            server.start();
            var client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
            String base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            var landing = get(client, base, "/fare-finder");
            assertEquals(200, landing.statusCode());
            assertTrue(landing.body().contains("<h1>Check travel costs</h1>"));
            assertTrue(landing.body().contains("href=\"/fare-finder/caps-and-travelcards\""));
            assertTrue(landing.body().contains("href=\"/fare-finder/bus-and-tram\""));

            for (String old : List.of("caps", "travelcards")) {
                var redirect = get(client, base, "/fare-finder/" + old + "?lowZone=9&discount=discard-me");
                assertEquals(303, redirect.statusCode(), old);
                assertEquals("/fare-finder/caps-and-travelcards", redirect.headers().firstValue("Location").orElseThrow());
            }

            var caps = get(client, base, "/fare-finder/caps-and-travelcards?lowZone=2&highZone=3&discount=adult");
            assertEquals(200, caps.statusCode());
            assertTrue(caps.body().contains("No exact match. Cheapest covering cap."));
            assertTrue(caps.body().contains("£9.10"));
            assertTrue(caps.body().contains("£9.90"));
            assertTrue(caps.body().contains("Prices from " + nextDate.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))));
            int allProducts = caps.body().indexOf("id=\"all-travelcards\"");
            assertTrue(allProducts >= 0);
            String comparison = caps.body().substring(0, allProducts);
            assertTrue(comparison.contains("Covering weekly Travelcard"));
            assertFalse(comparison.contains("Dearer weekly Travelcard"));
            assertTrue(caps.body().contains("Dearer weekly Travelcard"));
            assertTrue(caps.body().contains("Outer zones Travelcard"));
            assertFalse(caps.body().contains("Withdrawn product"));
            var exact = get(client, base, "/fare-finder/caps-and-travelcards?lowZone=1&highZone=2&discount=adult");
            assertEquals(200, exact.statusCode());
            assertTrue(exact.body().contains("£8.60"));

            var surface = get(client, base, "/fare-finder/bus-and-tram");
            assertEquals(200, surface.statusCode());
            assertTrue(surface.body().contains("<h1>Bus and tram fares</h1>"));
            assertTrue(surface.body().contains("£1.75"));
            assertTrue(surface.body().contains("£1.95"));
            assertTrue(surface.body().contains("£5.25"));
            assertFalse(surface.body().contains("unoffered-passenger"));
            assertFalse(surface.body().contains("£2.44"));
            assertFalse(surface.body().contains("£6.77"));
            assertTrue(surface.body().contains("62 minutes"));
            assertTrue(surface.body().contains("Rail fares are charged separately"));
            assertEquals(400, get(client, base, "/fare-finder/caps-and-travelcards?lowZone=3&highZone=2&discount=adult").statusCode());
            assertEquals(404, get(client, base, "/fare-finder/other").statusCode());
        } finally {
            server.stop();
            server.destroy();
        }
    }

    private static HttpResponse<String> get(HttpClient client, String base, String path)
            throws IOException, InterruptedException {
        return client.send(HttpRequest.newBuilder(URI.create(base + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static TravelcardProductConfiguration product(String id, String title, long price, int days, int... zones) {
        return new TravelcardProductConfiguration(id, title, ZoneSet.fromNumbers(zones), Money.ofPence(price), days, true);
    }

    private static JsonObject snapshot(LocalDate effective, int price) {
        JsonObject snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.remove("travelcardProducts");
        snapshot.addProperty("snapshotId", effective.toString());
        snapshot.addProperty("validFrom", effective.toString());
        snapshot.getAsJsonArray("busTramFares").get(1).getAsJsonObject().addProperty("amountPence", 195);
        snapshot.getAsJsonArray("busTramFares").add(JsonParser.parseString("""
                {"mode":"BUS","discount":"unoffered-passenger","amountPence":244}
                """));
        snapshot.getAsJsonArray("capLevels").add(JsonParser.parseString("""
                {"capIdentity":"bus_tram_daily","zones":[],"discount":"unoffered-passenger","amountPence":677}
                """));
        snapshot.getAsJsonArray("capLevels").add(JsonParser.parseString("""
                {"capIdentity":"all_day","zones":[1,2,3],"discount":"adult","amountPence":%d}
                """.formatted(price)));
        snapshot.getAsJsonArray("capLevels").add(JsonParser.parseString("""
                {"capIdentity":"all_day","zones":[1,2,3,4],"discount":"adult","amountPence":1600}
                """));
        return snapshot;
    }
}
