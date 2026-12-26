package uk.co.nemoshu.uk_ticketing_mod.web;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PrincipalType;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

final class WebTicketingServletSessionRouteTest {

    @TempDir
    Path folder;

    @Test
    void unlistedRoutesCannotRenewOrDeleteSessions() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(folder);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(FareDataFixtures.BASE_SNAPSHOT);
        var services = new WebTicketingServices(world);
        var drafts = services.adminFareDataDraftService();
        String id = drafts.createDraftFromSnapshot("2026-01-01", "July fares", Instant.now()).draftId();
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now().minusSeconds(60));
        String cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();

        Server server = new Server(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            String base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            HttpClient client = HttpClient.newHttpClient();
            String draft = "/admin/fare-data/drafts/" + id;
            String evidence = draft + "/route-candidates/example/evidence";
            Path record;
            try (var files = Files.list(world.webSessionsDirectory())) {
                record = files.findFirst().orElseThrow();
            }
            byte[] before = Files.readAllBytes(record);
            for (String route : List.of(draft + "/unlisted", draft + "/publish",
                    draft + "/stations/one/other", draft + "/network-links/item", draft + "/fare-scale-rules",
                    draft + "/stations/%20", "/admin/fare-data/drafts/", "/admin/travelcards/delete",
                    evidence + "/groups/-1", evidence + "/groups",
                    "/admin/cards/example/unlisted", "/admin/cards/a/b/history")) {
                assertEquals(404, request(client, base + route, cookie, null).statusCode(), route);
                assertArrayEquals(before, Files.readAllBytes(record), route);
            }
            assertEquals(404, request(client, base + evidence + "/groups/1", cookie, "").statusCode());
            assertArrayEquals(before, Files.readAllBytes(record));
            assertEquals(404, request(client, base + draft + "/unlisted", "", null).statusCode());
            assertArrayEquals(before, Files.readAllBytes(record));

            assertEquals(200, request(client, base + draft, cookie, null).statusCode());
            assertFalse(Arrays.equals(before, Files.readAllBytes(record)));

            var expired = services.sessionService().create(PrincipalType.CUSTOMER, UUID.randomUUID(),
                    Instant.now().minusSeconds(86400));
            String oldCookie = WebSessionService.COOKIE_NAME + "=" + expired.sessionId();
            assertEquals(404, request(client, base + "/customer/cards/a/b/history", oldCookie, null).statusCode());
            assertEquals(404, request(client, base + "/customer/cards/a/b/top-up", oldCookie, "").statusCode());
            try (var files = Files.list(world.webSessionsDirectory())) {
                assertEquals(2, files.count());
            }
        } finally {
            server.stop();
            server.destroy();
        }
    }

    private static HttpResponse<String> request(HttpClient client, String url, String cookie, String form)
            throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url));
        if (!cookie.isEmpty()) {
            request.header("Cookie", cookie);
        }
        if (form != null) {
            request.header("Content-Type", "application/x-www-form-urlencoded");
            request.POST(HttpRequest.BodyPublishers.ofString(form));
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
