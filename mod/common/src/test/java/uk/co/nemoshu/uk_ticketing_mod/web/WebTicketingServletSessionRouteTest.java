package uk.co.nemoshu.uk_ticketing_mod.web;

import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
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
import java.util.Optional;
import java.util.UUID;
import java.util.Map;
import java.util.TreeMap;
import java.util.HexFormat;
import java.security.MessageDigest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletSessionRouteTest {

    @TempDir
    Path folder;

    private Map<Path, String> storedFiles() throws Exception {
        Map<Path, String> files = new TreeMap<>();
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (var paths = Files.walk(folder)) {
            for (Path file : paths.filter(Files::isRegularFile).toList()) {
                files.put(folder.relativize(file), HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file))));
            }
        }
        return files;
    }

    @Test
    void accountAndCardErrorsPreserveOnlyNonSecretValuesAndLeaveStorageUnchanged() throws Exception {
        var world = new WorldTicketingDirectory(folder);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(FareDataFixtures.BASE_SNAPSHOT);
        var services = new WebTicketingServices(world);
        services.oysterCardRepository().save(FirmwareFixtures.card(new CardNumber("card-1"), 2500));
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now());
        String cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();
        var server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            String base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort() + "/admin/";
            var client = HttpClient.newHttpClient();
            String csrf = "_csrf=" + session.csrfToken();
            var before = storedFiles();
            for (String username : List.of("!", "root", "other")) {
                for (String password : List.of("t5Xy", "fresh-secret")) {
                    if (username.equals("other") && password.equals("fresh-secret")) continue;
                    var create = request(client, base + "accounts", cookie,
                            csrf + "&username=" + username + "&password=" + password);
                    assertEquals(400, create.statusCode());
                    assertFalse(create.body().contains(password));
                    assertTrue(create.body().contains("value=\"" + username + "\""));
                    assertEquals(username.equals("!"), create.body().contains("username must be"));
                    assertEquals(username.equals("root"), create.body().contains("already registered"));
                    assertEquals(password.length() < 8, create.body().contains("at least 8 characters"));
                    assertEquals(before, storedFiles());
                }
            }
            var reset = request(client, base + "accounts/" + account.adminId() + "/credentials", cookie,
                    csrf + "&password=t5Xy");
            assertEquals(400, reset.statusCode());
            assertFalse(reset.body().contains("t5Xy"));
            var copy = request(client, base + "fare-data/drafts", cookie,
                    csrf + "&baseSnapshotId=withdrawn&displayName=Retain");
            assertEquals(400, copy.statusCode());
            assertTrue(copy.body().contains("value=\"withdrawn\" selected"));
            assertTrue(copy.body().contains("value=\"Retain\""));
            String card = base + "cards/card-1/";
            for (String amount : List.of("3.999", "999999999999999999")) {
                var refund = request(client, card + "refund", cookie, csrf + "&amount=" + amount);
                assertEquals(400, refund.statusCode());
                assertTrue(refund.body().contains("value=\"" + amount + "\""));
                assertEquals(before, storedFiles());
            }
            for (int mask = 3; mask >= 1; mask--) {
                String choice = (mask & 1) == 0 ? "adult" : "unlisted";
                String date = (mask & 2) == 0 ? "2027-01-02" : "2027-02-30";
                var issue = request(client, card + "concession", cookie,
                        csrf + "&concessionClassId=" + choice + "&validFrom=" + date);
                assertEquals(400, issue.statusCode());
                assertEquals((mask & 1) != 0, issue.body().contains("Concession class is not available"));
                assertEquals((mask & 2) != 0, issue.body().contains("valid from date is invalid"));
                assertTrue(issue.body().contains("value=\"" + choice + "\" selected"));
                assertTrue(issue.body().contains("value=\"" + date + "\""));
                assertEquals(before, storedFiles());
            }
            assertEquals(303, request(client, base + "accounts", cookie,
                    csrf + "&username=other&password=fresh-secret").statusCode());
            assertEquals(303, request(client, card + "refund", cookie, csrf + "&amount=3.99").statusCode());
            assertEquals(303, request(client, card + "concession", cookie,
                    csrf + "&concessionClassId=adult&validFrom=2027-01-02").statusCode());
            assertEquals(2, services.adminBackOfficeService().card("card-1", Instant.now()).pendingFulInstructions().size());
        } finally {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void catalogueSubmissionsReportIndependentErrorsWithoutChangingStoredFiles() throws Exception {
        var world = new WorldTicketingDirectory(folder);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(FareDataFixtures.BASE_SNAPSHOT);
        var services = new WebTicketingServices(world);
        services.surfaceTransportAdminService().upsertTramStop("tram-a", "Tram A", true);
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now());
        String cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();
        var server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            String base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort() + "/admin/";
            var client = HttpClient.newHttpClient();
            String csrf = "_csrf=" + session.csrfToken();
            String longId = "x".repeat(257);
            record Field(String key, String good, String bad, String error) {}
            var validity = new Field("validityDays", "7", "0", "validity days must be positive");
            var forms = Map.of(
                    "travelcards", List.of(new Field("productId", "valid", longId, "at most 256"),
                            new Field("zones", "1,2", "16", "zone must be between 1 and 15"),
                            new Field("fare", "3.50", "3.999", "Amount must use pounds"), validity),
                    "concessions", List.of(new Field("concessionClassId", "special", longId, "at most 256"),
                            new Field("discountEntitlement", "adult", "unknown", "discount entitlement is not recognised"),
                            validity),
                    "gateline-linkages", List.of(new Field("linkageId", "link", longId, "at most 256"),
                            new Field("railStationId", "A", "old-rail", "rail station is not recognised"),
                            new Field("tramStopId", "tram-a", "old-tram", "Tram stop id is not recognised")),
                    "devices", List.of(new Field("configurationNumber", "device", "", "Configuration number is required"),
                            new Field("form", "ENTRY_BARRIER", "OLD_FORM", "device form is invalid"),
                            new Field("mode", "STANDARD_ENTRY", "OLD_MODE", "device mode is invalid")));
            for (var entry : forms.entrySet()) {
                var fields = entry.getValue();
                var before = storedFiles();
                for (int mask = (1 << fields.size()) - 1; mask >= 0; mask--) {
                    var body = new StringBuilder(csrf).append("&displayName=Test&stationId=A");
                    for (int i = 0; i < fields.size(); i++) {
                        Field field = fields.get(i);
                        body.append("&").append(field.key()).append("=").append(
                                (mask & (1 << i)) == 0 ? field.good() : field.bad());
                    }
                    var response = request(client, base + entry.getKey(), cookie, body.toString());
                    assertEquals(mask == 0 ? 303 : 400, response.statusCode(), entry.getKey());
                    if (mask == 0) break;
                    assertEquals(before, storedFiles());
                    for (int i = 0; i < fields.size(); i++) {
                        Field field = fields.get(i);
                        boolean invalid = (mask & (1 << i)) != 0;
                        assertEquals(invalid, response.body().contains(field.error()), entry.getKey() + " " + field.key());
                        if (invalid) {
                            String summary = response.body().split("data-error-summary", 2)[1].split("</ul>", 2)[0];
                            assertTrue(summary.contains(field.error()));
                            assertEquals(summary.indexOf(field.error()), summary.lastIndexOf(field.error()),
                                    entry.getKey() + " repeated " + field.key());
                        }
                        if (invalid && List.of("discountEntitlement", "railStationId", "tramStopId", "form", "mode")
                                .contains(field.key())) {
                            assertTrue(response.body().contains("value=\"" + field.bad() + "\" selected"), field.key());
                        }
                    }
                }
            }
            var before = storedFiles();
            for (String endpoint : List.of("bus-routes", "tram-stops")) {
                String key = endpoint.equals("bus-routes") ? "routeId" : "stopId";
                var invalidId = request(client, base + endpoint, cookie, csrf + "&" + key + "=" + longId + "!");
                assertEquals(400, invalidId.statusCode());
                assertTrue(invalidId.body().contains("at most 256"));
                assertTrue(invalidId.body().contains("must contain only letters"));
            }
            var badBus = request(client, base + "devices", cookie, csrf + "&form=BUS_READER&mode=BUS"
                    + "&configurationNumber=number&routeId=missing&stationId=ignored");
            assertEquals(400, badBus.statusCode());
            for (String problem : List.of("bus id must not be blank", "Bus route id is not recognised",
                    "driver session id must not be blank", "farewise journey id must not be blank")) {
                assertTrue(badBus.body().contains(problem), problem);
            }
            assertTrue(badBus.body().contains("value=\"missing\" selected"));
            assertFalse(badBus.body().contains("rail station is not recognised"));
            var incomplete = request(client, base + "travelcards", cookie,
                    csrf + "&productId=test&zones=1&fare=92233720368547759&validityDays=bad");
            assertEquals(400, incomplete.statusCode());
            assertTrue(incomplete.body().contains("two adjacent zones"));
            assertTrue(incomplete.body().contains("Amount is too large"));
            assertTrue(incomplete.body().contains("validity days must be a whole number"));
            String path = base + "gateline-linkages/link";
            String invalid = csrf + "&railStationId=old-rail&tramStopId=old-tram";
            var update = request(client, path, cookie, invalid);
            assertEquals(400, update.statusCode());
            assertTrue(update.body().contains("rail station is not recognised"));
            assertTrue(update.body().contains("Tram stop id is not recognised"));
            assertTrue(update.body().contains("value=\"old-rail\" selected"));
            assertTrue(update.body().contains("value=\"old-tram\" selected"));
            var duplicate = request(client, base + "gateline-linkages", cookie, invalid + "&linkageId=link");
            assertEquals(400, duplicate.statusCode());
            assertTrue(duplicate.body().contains("already configured"));
            assertTrue(duplicate.body().contains("rail station is not recognised"));
            assertTrue(duplicate.body().contains("Tram stop id is not recognised"));
            assertEquals(before, storedFiles());
            assertEquals(303, request(client, path, cookie, csrf + "&railStationId=A&tramStopId=tram-a").statusCode());
        } finally {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void fareTableReportsEveryIndependentErrorAndKeepsWithdrawnScaleForCorrection() throws Exception {
        var world = new WorldTicketingDirectory(folder);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(FareDataFixtures.BASE_SNAPSHOT);
        var services = new WebTicketingServices(world);
        var drafts = services.adminFareDataDraftService();
        var draft = drafts.createDraftFromSnapshot("2026-01-01", "Fare checks", Instant.now());
        String id = draft.draftId();
        String scale = drafts.draftFareScales(id).get(0).fareScaleId();
        assertTrue(drafts.upsertFareScale(id, "old", "Previous", "CURRENT_Z1_9", Instant.now()).accepted());
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now());
        String cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();
        var server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            String url = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort()
                    + "/admin/fare-data/drafts/" + id + "/fare-table";
            var client = HttpClient.newHttpClient();
            assertTrue(request(client, url, cookie, null).body().contains("value=\"old\""));
            assertTrue(drafts.deleteFareScale(id, "old", Instant.now()).accepted());
            var before = storedFiles();
            var controls = List.of("zones", "amount-pounds", "new-discount-id", "fare-scale", "peak-status");
            var conflict = request(client, url, cookie, "_csrf=" + session.csrfToken()
                    + "&zone=1&amountPounds=3.99&peakStatus=PEAK&fareScaleId=" + scale
                    + "&discountMode=new&discountSelection=adult&newDiscountId=" + "d".repeat(257));
            assertEquals(400, conflict.statusCode());
            assertTrue(conflict.body().contains("not both"));
            assertTrue(conflict.body().contains("at most 256"));
            assertEquals(before, storedFiles());
            for (int mask = 31; mask >= 0; mask--) {
                String discount = "d".repeat((mask & 4) == 0 ? 256 : 257);
                String selected = (mask & 8) == 0 ? scale : "old";
                String peak = (mask & 16) == 0 ? "PEAK" : "OTHER";
                String price = (mask & 2) == 0 ? "3.99" : "3.999";
                String form = "_csrf=" + session.csrfToken() + ((mask & 1) == 0 ? "&zone=1" : "")
                        + "&discountMode=new&newDiscountId=" + discount + "&fareScaleId=" + selected
                        + "&peakStatus=" + peak + "&amountPounds=" + price;
                var response = request(client, url, cookie, form);
                if (mask == 0) {
                    assertEquals(303, response.statusCode());
                    break;
                }
                assertEquals(400, response.statusCode());
                assertEquals(before, storedFiles());
                String html = response.body();
                for (int i = 0; i < controls.size(); i++) {
                    String control = controls.get(i);
                    assertEquals((mask & (1 << i)) != 0, html.contains("href=\"#fare-table-" + control + "\""),
                            mask + " " + control);
                }
                assertTrue(html.contains("value=\"" + selected + "\" selected"));
                assertTrue(html.contains("value=\"" + peak + "\" selected"));
                assertTrue(html.contains("value=\"" + discount + "\""));
                assertTrue(html.contains("value=\"" + price + "\""));
            }
        } finally {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void identifierRefusalsKeepAllFilesIncludingSessionAndSuccessfulRetryRenews() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(folder);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(FareDataFixtures.BASE_SNAPSHOT);
        var services = new WebTicketingServices(world);
        var draft = services.adminFareDataDraftService().createBlankDraft("Bounds", Instant.now());
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now().minusSeconds(60));
        String cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();
        String csrf = "_csrf=" + session.csrfToken();
        Server server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            String base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            String root = base + "/admin/fare-data/drafts/" + draft.draftId() + "/";
            HttpClient client = HttpClient.newHttpClient();
            var before = storedFiles();
            String cases = """
                    /admin/devices configurationNumber
                    /admin/travelcards productId
                    /admin/concessions concessionClassId
                    /admin/bus-routes routeId
                    /admin/tram-stops stopId
                    /admin/gateline-linkages linkageId
                    publish targetSnapshotId
                    stations stationId
                    station-groups groupId
                    network-nodes nodeId
                    osi-links osiId
                    fare-scales fareScaleId
                    fare-scale-rules ruleId
                    fare-table fareScaleId newDiscountId
                    station-pair-fares originStationId destinationStationId discount
                    route-descriptions routeId
                    route-candidates candidateId
                    route-pricing candidateId discount
                    cap-identities identityId
                    cap-levels capIdentityId discount
                    entry-charges stationId discount
                    no-entry-exit-charges stationId discount
                    surface-fares discount
                    mjt-overrides originStationId destinationStationId
                    mjt-extra-chunks originStationId destinationStationId
                    """;
            for (String line : cases.lines().toList()) {
                String[] fields = line.split(" ");
                String url = fields[0].startsWith("/") ? base + fields[0] : root + fields[0];
                for (int i = 1; i < fields.length; i++) {
                    String field = fields[i];
                    int limit = switch (field) {
                        case "configurationNumber" -> 32_767;
                        case "targetSnapshotId" -> 250;
                        default -> 256;
                    };
                    String extra = switch (fields[0]) {
                        case "fare-table" -> "&zone=1&amountPounds=1.23&peakStatus=PEAK&discountMode=new"
                                + (field.equals("newDiscountId") ? "&fareScaleId=scale" : "&newDiscountId=adult");
                        case "/admin/devices" -> "&form=ENTRY_BARRIER&mode=STANDARD_ENTRY&stationId=A";
                        case "/admin/travelcards" -> "&zones=1&fare=3.50&validityDays=7&displayName=Example";
                        case "/admin/concessions" -> "&discountEntitlement=adult&displayName=Example";
                        case "/admin/gateline-linkages" -> "&railStationId=A&tramStopId=B";
                        case "publish" -> "&validFrom=2026-12-31";
                        default -> "";
                    };
                    String form = csrf + "&" + field + "=" + "Z".repeat(limit + 1) + extra;
                    var result = request(client, url, cookie, form);
                    assertEquals(400, result.statusCode(), line);
                    assertTrue(result.body().contains("at most " + (limit == 32767 ? "32,767" : limit)), line);
                    assertEquals(before, storedFiles(), line + " " + field);
                }
            }
            String form = "&routeId=valid&displayName=Example&available=on";
            assertEquals(403, request(client, base + "/admin/bus-routes", cookie, form).statusCode());
            assertEquals(before, storedFiles());
            assertEquals(303, request(client, base + "/admin/bus-routes", cookie, csrf + form).statusCode());
            var current = services.sessionService().readValid(session.sessionId(), Instant.now()).orElseThrow();
            assertTrue(current.lastSeenAt().isAfter(session.lastSeenAt()));
        } finally {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void refusedRemovalsPreserveEveryFileAndSuccessfulRetryRenews() throws Exception {
        var world = new WorldTicketingDirectory(folder);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(FareDataFixtures.BASE_SNAPSHOT);
        var services = new WebTicketingServices(world);
        var catalogue = services.surfaceTransportAdminService();
        catalogue.upsertBusRoute("route-1", "Route 1", true);
        catalogue.upsertTramStop("tram-a", "Tram A", true);
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        Server server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        try {
            server.start();
            String base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort();
            HttpClient client = HttpClient.newHttpClient();
            String route = base + "/admin/bus-routes/route-1/delete";
            String stop = base + "/admin/tram-stops/tram-a/delete";
            String reader = base + "/admin/devices/bus-reader-1/delete";
            String link = base + "/admin/gateline-linkages/tram-link/delete";
            var session = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now().minusSeconds(60));
            String cookie = WebSessionService.COOKIE_NAME + "=" + session.sessionId();
            String csrf = "_csrf=" + session.csrfToken();

            // The dependencies appear after the administrator opens the confirmations.
            assertEquals(200, request(client, route, cookie, null).statusCode());
            assertEquals(200, request(client, stop, cookie, null).statusCode());
            var devices = services.validationDeviceConfigurationRepository();
            for (String suffix : List.of("1", "2")) {
                devices.upsert(new ValidationDeviceConfiguration(
                        "bus-reader-" + suffix, ValidationDeviceForm.BUS_READER, ValidationDeviceMode.BUS,
                        Optional.empty(), "Bus reader", true,
                        Optional.of(new BusJourneyContext("bus-" + suffix, new RouteId("route-1"), "driver", "journey"))));
                devices.upsert(new ValidationDeviceConfiguration(
                        "tram-reader-" + suffix, ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceMode.TRAM,
                        Optional.of(new StationId("tram-a")), "Tram reader", true, Optional.empty()));
            }
            services.gatelineAdminService().create("tram-link", "A", "tram-a", true);

            var before = storedFiles();
            String confirm = csrf + "&confirm=delete";
            var busRefusal = request(client, route, cookie, confirm);
            assertEquals(400, busRefusal.statusCode());
            assertTrue(busRefusal.body().contains("bus-reader-1"));
            assertTrue(busRefusal.body().contains("bus-reader-2"));
            assertFalse(busRefusal.body().contains("tram-reader-"));
            assertEquals(before, storedFiles());
            var tramRefusal = request(client, stop, cookie, confirm);
            assertEquals(400, tramRefusal.statusCode());
            assertTrue(tramRefusal.body().contains("tram-reader-1"));
            assertTrue(tramRefusal.body().contains("tram-reader-2"));
            assertTrue(tramRefusal.body().contains("tram-link"));
            assertFalse(tramRefusal.body().contains("bus-reader-"));
            assertEquals(before, storedFiles());
            for (String url : List.of(reader, link)) {
                assertEquals(400, request(client, url, cookie, csrf).statusCode());
                assertEquals(before, storedFiles(), url);
            }

            devices.delete("bus-reader-2");
            devices.delete("tram-reader-1");
            devices.delete("tram-reader-2");
            var remaining = storedFiles();
            var busRetry = request(client, route, cookie, confirm);
            assertEquals(400, busRetry.statusCode());
            assertTrue(busRetry.body().contains("Bus route is referenced by validation device bus-reader-1."));
            assertFalse(busRetry.body().contains("bus-reader-2"));
            assertEquals(remaining, storedFiles());
            var tramRetry = request(client, stop, cookie, confirm);
            assertEquals(400, tramRetry.statusCode());
            assertTrue(tramRetry.body().contains("Tram stop is referenced by gateline linkage tram-link."));
            assertFalse(tramRetry.body().contains("tram-reader-"));
            assertEquals(remaining, storedFiles());

            for (String url : List.of(reader, link, route, stop)) {
                // Isolate each successful POST from any session activity on the confirmation GET.
                assertEquals(200, request(client, url, cookie, null).statusCode());
                var retry = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now().minusSeconds(60));
                String retryCookie = WebSessionService.COOKIE_NAME + "=" + retry.sessionId();
                String retryForm = "_csrf=" + retry.csrfToken() + "&confirm=delete";
                assertEquals(303, request(client, url, retryCookie, retryForm).statusCode(), url);
                var renewed = services.sessionService().readValid(retry.sessionId(), Instant.now()).orElseThrow();
                assertTrue(renewed.lastSeenAt().isAfter(retry.lastSeenAt()), url);
            }
            assertTrue(catalogue.busRoutes().isEmpty());
            assertTrue(catalogue.tramStops().isEmpty());
            assertTrue(services.gatelineAdminService().linkages().isEmpty());
            assertTrue(devices.all().isEmpty());
        } finally {
            server.stop();
            server.destroy();
        }
    }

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
