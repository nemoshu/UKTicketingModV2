package uk.co.nemoshu.uk_ticketing_mod.web;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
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

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DraftIdentifierRoutesTest {
    @TempDir Path directory;
    private final HttpClient client = HttpClient.newHttpClient();
    private String base;
    private String cookie;

    @Test
    void generatedLinksKeepTheirStationAndMissingTargetsLeaveTheSessionAlone() throws Exception {
        var ids = List.of("TP", " TP ", " TP", "TP ", "TP+West", "TP West", "50%", "TP%2C West",
                "TP, West", "南", "P;West", "P[West]", "P|West");
        var world = new WorldTicketingDirectory(directory);
        var snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.remove("travelcardProducts");
        for (int index = 0; index < ids.size(); index++) {
            var station = new JsonObject();
            station.addProperty("id", ids.get(index));
            station.addProperty("name", "Example-" + index + "-station");
            station.add("zones", JsonParser.parseString("[2]"));
            snapshot.getAsJsonArray("stations").add(station);
        }
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(snapshot.toString());
        var services = new WebTicketingServices(world);
        var now = Instant.now();
        var admin = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", now);
        var session = services.sessionService().create(PrincipalType.ADMIN, admin.adminId(), now.minusSeconds(60));
        cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();
        var drafts = services.adminFareDataDraftService();
        var draft = drafts.createDraftFromSnapshot(snapshot.get("snapshotId").getAsString(), "Check", now);
        var server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            String collection = "/admin/fare-data/drafts/" + draft.draftId() + "/stations";
            String list = get(collection, 200);
            var before = files();
            for (String id : List.of("%20", "missing", "TP%2520West")) {
                for (String suffix : List.of("", "/delete")) {
                    get(collection + "/" + id + suffix, 404);
                    assertTrue(before.equals(files()), "Stored data changed for " + id + suffix);
                }
            }
            for (int index = 0; index < ids.size(); index++) {
                String id = ids.get(index);
                String path = collection + "/" + URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20");
                for (String suffix : List.of("", "/delete")) {
                    assertTrue(list.contains("href=\"" + path + suffix + "\""), path);
                    String html = get(path + suffix, 200);
                    String name = "Example-" + index + "-station";
                    assertTrue(html.contains(suffix.isEmpty() ? "value=\"" + name + "\"" : name), path + suffix);
                }
                String updated = "Changed-" + index;
                String form = "_csrf=" + session.csrfToken() + "&zones=2&displayName=" + updated
                        + "&stationId=" + URLEncoder.encode(id, StandardCharsets.UTF_8);
                var save = HttpRequest.newBuilder(URI.create(base + collection)).header("Cookie", cookie)
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .POST(HttpRequest.BodyPublishers.ofString(form)).build();
                int status = client.send(save, HttpResponse.BodyHandlers.discarding()).statusCode();
                assertTrue(status == 302 || status == 303, path);
            }
            for (int index = 0; index < ids.size(); index++) {
                assertEquals("Changed-" + index,
                        drafts.draftStation(draft.draftId(), ids.get(index)).orElseThrow().displayName());
            }
        } finally {
            server.stop();
            server.destroy();
        }
    }

    private String get(String path, int expected) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path)).header("Cookie", cookie).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(expected, response.statusCode(), path);
        return response.body();
    }

    private Map<Path, String> files() throws IOException {
        Map<Path, String> files = new TreeMap<>();
        try (var paths = Files.walk(directory)) {
            for (var file : paths.filter(Files::isRegularFile).toList()) {
                files.put(file, Base64.getEncoder().encodeToString(Files.readAllBytes(file)));
            }
        }
        return files;
    }
}
