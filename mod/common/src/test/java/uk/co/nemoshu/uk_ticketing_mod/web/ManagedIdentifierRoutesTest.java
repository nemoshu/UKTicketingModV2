package uk.co.nemoshu.uk_ticketing_mod.web;

import com.google.gson.JsonParser;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import org.eclipse.jetty.servlet.ServletContextHandler;
import org.eclipse.jetty.servlet.ServletHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PrincipalType;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSession;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.JsonAdminFareDataDraftRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ManagedIdentifierRoutesTest {
    @TempDir Path directory;
    private final HttpClient client = HttpClient.newHttpClient();
    private Server server;
    private String base;
    private WebTicketingServices services;
    private WebSession admin;

    @BeforeEach
    void start() throws Exception {
        var world = new WorldTicketingDirectory(directory);
        var snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.remove("travelcardProducts");
        snapshot.getAsJsonArray("stations").add(JsonParser.parseString("""
                {"id":" P ","name":"Other platform","zones":[2]}
                """));
        var table = snapshot.getAsJsonArray("fareTable");
        var discounted = table.get(0).getAsJsonObject().deepCopy();
        discounted.addProperty("discount", " adult ");
        table.add(discounted);
        new JsonFareDataSnapshotStore(world.fareDataDirectory()).publish(snapshot.toString());
        services = new WebTicketingServices(world);
        var account = services.adminAccountManagementService().createAdminAccount("root", "test-passphrase", Instant.now());
        admin = services.sessionService().create(PrincipalType.ADMIN, account.adminId(), Instant.now());
        server = WebTicketingServer.createServer(new InetSocketAddress("127.0.0.1", 0));
        var context = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        WebTicketingServer.configureFormHandling(context);
        context.addServlet(new ServletHolder(new WebTicketingServlet(services)), "/*");
        server.setHandler(context);
        server.start();
        base = "http://127.0.0.1:" + ((ServerConnector) server.getConnectors()[0]).getLocalPort();
    }

    @AfterEach
    void stop() throws Exception {
        if (server != null) {
            server.stop();
            server.destroy();
        }
    }

    @Test
    void deviceAndLinkKeepThePublishedStationThroughRejectionAndUpdate() throws Exception {
        services.surfaceTransportAdminService().upsertTramStop("T", "Stop", true);
        String fields = "configurationNumber=Gate&form=ENTRY_BARRIER&mode=STANDARD_ENTRY&stationId=";
        post(admin, "/admin/devices", fields + "+P+", 303);
        post(admin, "/admin/devices", fields + "+P", 400);
        String links = "/admin/gateline-linkages";
        post(admin, links, "linkageId=L&railStationId=P&tramStopId=T", 303);
        post(admin, links, "linkageId=+L+&railStationId=+P+&tramStopId=T", 303);
        String retry = post(admin, links + "/%20L%20", "railStationId=+P+&tramStopId=gone", 400);
        assertTrue(retry.contains("value=\" P \" selected"));
        assertFalse(retry.contains("value=\"P\" selected"));
        post(admin, links + "/%20L%20", "railStationId=+P+&tramStopId=T&enabled=on", 303);

        var reopened = new WebTicketingServices(new WorldTicketingDirectory(directory));
        var gate = reopened.validationDeviceConfigurationRepository().find("Gate").orElseThrow();
        assertEquals(" P ", gate.stationId().orElseThrow().value());
        var saved = reopened.gatelineAdminService().find(" L ").orElseThrow();
        assertEquals(" P ", saved.railStationId().value());
        assertTrue(saved.enabled());
        assertEquals("P", reopened.gatelineAdminService().find("L").orElseThrow().railStationId().value());
    }

    @Test
    void paddedRouteCannotRemoveAnUnpaddedDeviceOrSurfaceRecord() throws Exception {
        var surface = services.surfaceTransportAdminService();
        surface.upsertBusRoute("R", "Bus", true);
        surface.upsertTramStop("T", "Tram", true);
        post(admin, "/admin/devices", "configurationNumber=Gate&form=ENTRY_BARRIER&mode=STANDARD_ENTRY&stationId=P", 303);
        post(admin, "/admin/devices/%20Gate/delete", "confirm=delete", 404);
        post(admin, "/admin/bus-routes/R%20/delete", "confirm=delete", 404);
        post(admin, "/admin/tram-stops/%20T%20/delete", "confirm=delete", 404);
        assertTrue(services.validationDeviceConfigurationRepository().find("Gate").isPresent());
        assertTrue(services.surfaceTransportCatalogueRepository().findTramStop("T").isPresent());
        assertTrue(services.surfaceTransportCatalogueRepository().findBusRoute("R").isPresent());
    }

    @Test
    void removalUsesTheProductAndClassFromTheConfirmation() throws Exception {
        createProducts();
        String classes = "/admin/concessions";
        post(admin, classes, "concessionClassId=C&displayName=First&discountEntitlement=adult", 303);
        post(admin, classes, "concessionClassId=+C+&displayName=Second&discountEntitlement=+adult+", 303);
        var repository = services.concessionClassRepository();
        assertTrue(repository.allConfiguredClasses().stream().anyMatch(c ->
                c.id().equals(" C ") && c.discountEntitlement().value().equals(" adult ")));
        post(admin, classes + "/%20C%20/delete", "confirm=delete", 303);
        post(admin, "/admin/travelcards/%20W%20/delete", "confirm=delete", 303);
        var classesLeft = repository.allConfiguredClasses();
        assertEquals(1, classesLeft.size());
        assertEquals("C", classesLeft.get(0).id());
        var products = services.travelcardProductRepository().allProducts();
        assertEquals(1, products.size());
        assertEquals("W", products.get(0).id());
    }

    @Test
    void customerGetsOnlyTheSelectedProduct() throws Exception {
        createProducts();
        var customer = services.authService().registerCustomer("holder", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.CUSTOMER, customer.customerId(), Instant.now());
        var number = new CardNumber("example-card");
        services.oysterCardRepository().save(FirmwareFixtures.card(number, 2500));
        services.customerBackOfficeService().associateCard(customer.customerId(), number.value());
        String path = "/customer/cards/example-card/travelcards";
        String retry = post(session, path, "productId=+W+&startDate=invalid", 400);
        assertTrue(retry.contains("value=\" W \" selected"));
        LocalDate start = LocalDate.now(RailwayClock.LONDON).plusDays(1);
        post(session, path, "productId=+W+&startDate=" + start, 303);
        var pending = services.fulInstructionRepository().pendingFor(number, Instant.now());
        assertEquals(1, pending.size());
        assertEquals(start.plusDays(6), pending.get(0).travelcard().orElseThrow().validUntil());
    }

    @Test
    void cardSummaryHistoryAndInstructionsUseTheNamedCardEvenOnRetry() throws Exception {
        var plain = new CardNumber("1234567890");
        var padded = new CardNumber(" 1234567890 ");
        var cards = services.oysterCardRepository();
        cards.save(FirmwareFixtures.card(plain, 2500));
        String path = "/admin/cards/%201234567890%20";
        assertEquals(path, get(admin, "/admin/cards?cardNumber=+1234567890+", 303)
                .headers().firstValue("Location").orElseThrow());
        get(admin, path, 404);
        get(admin, path + "/history", 404);
        get(admin, path + "/disable", 404);
        post(admin, path + "/refund", "amount=1.23", 404);
        assertTrue(services.fulInstructionRepository().pendingFor(plain, Instant.now()).isEmpty());

        cards.save(FirmwareFixtures.card(padded, 4200));
        assertTrue(get(admin, path, 200).body().contains("42.00"));
        assertTrue(get(admin, path + "/history", 200).body().contains(path + "/history"));
        assertTrue(get(admin, path + "/disable", 200).body().contains(path + "/disable"));
        assertTrue(post(admin, path + "/refund", "amount=invalid", 400).contains("42.00"));
        assertTrue(post(admin, path + "/concession", "validFrom=invalid", 400).contains("42.00"));
        post(admin, path + "/refund", "amount=1.23", 303);
        post(admin, path + "/concession", "concessionClassId=adult&validFrom=2026-12-31", 303);
        post(admin, path + "/disable", "confirm=disable", 303);
        var pending = services.fulInstructionRepository();
        assertEquals(3, pending.pendingFor(padded, Instant.now()).size());
        assertTrue(pending.pendingFor(plain, Instant.now()).isEmpty());
    }

    @Test
    void customerAssociationKeepsTheNumberAndEncodesLinksAndFormsOnce() throws Exception {
        var customer = services.authService().registerCustomer("owner", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.CUSTOMER, customer.customerId(), Instant.now());
        var cards = services.oysterCardRepository();
        cards.save(FirmwareFixtures.card(new CardNumber("C%2B+"), 2500));
        cards.save(FirmwareFixtures.card(new CardNumber(" C%2B+ "), 4200));
        post(session, "/customer/cards/associate", "cardNumber=+C%252B%2B+", 303);
        String path = "/customer/cards/%20C%252B%2B%20";
        assertTrue(get(session, "/customer/cards", 200).body().contains(path));
        String summary = get(session, path, 200).body();
        assertTrue(summary.contains("42.00"));
        for (String suffix : new String[]{"/top-up", "/travelcards", "/history"}) {
            assertTrue(summary.contains(path + suffix));
            assertTrue(get(session, path + suffix, 200).body().contains("action=\"" + path + suffix + "\""));
        }
    }

    @Test
    void actionWordsCanBeWholeCardNumbers() throws Exception {
        var customer = services.authService().registerCustomer("reader", "test-passphrase", Instant.now());
        var holder = services.sessionService().create(PrincipalType.CUSTOMER, customer.customerId(), Instant.now());
        for (String key : new String[]{"history", "disable", "top-up", "travelcards", "associate"}) {
            services.oysterCardRepository().save(FirmwareFixtures.card(new CardNumber(key), 4200));
            services.customerBackOfficeService().associateCard(customer.customerId(), key);
            String adminPath = "/admin/cards/" + key;
            String customerPath = "/customer/cards/" + key;
            assertTrue(get(admin, adminPath, 200).body().contains("42.00"));
            assertTrue(get(holder, customerPath, 200).body().contains("42.00"));
            get(admin, adminPath + "/history", 200);
            get(admin, adminPath + "/disable", 200);
            get(holder, customerPath + "/history", 200);
            get(holder, customerPath + "/top-up", 200);
            get(holder, customerPath + "/travelcards", 200);
        }
    }

    @Test
    void linkageEditsAreDistinctFromRemovalAndWindowSettings() throws Exception {
        services.surfaceTransportAdminService().upsertTramStop("T", "Stop", true);
        var links = services.gatelineAdminService();
        String basePath = "/admin/gateline-linkages/";
        String settings = basePath + "settings";
        post(admin, settings, "absorptionWindowSeconds=90", 303);
        for (String key : new String[]{"delete", "settings"}) {
            links.create(key, "P", "T", false);
            String path = basePath + key;
            assertTrue(get(admin, path + "/edit", 200).body().contains("action=\"" + path + "\""));
            post(admin, path, "railStationId=Q&tramStopId=T", 303);
            assertEquals("Q", links.find(key).orElseThrow().railStationId().value());
            assertEquals(90, links.settings().inGatelineExitAbsorptionWindow().toSeconds());
        }
        post(admin, settings, "railStationId=P&tramStopId=T&absorptionWindowSeconds=120", 400);
        assertEquals(90, links.settings().inGatelineExitAbsorptionWindow().toSeconds());
        assertEquals("Q", links.find("settings").orElseThrow().railStationId().value());
        post(admin, settings, "absorptionWindowSeconds=120", 303);
        assertEquals(120, links.settings().inGatelineExitAbsorptionWindow().toSeconds());
        assertEquals("Q", links.find("settings").orElseThrow().railStationId().value());
        post(admin, basePath + "delete/delete", "", 400);
        assertTrue(links.find("delete").isPresent());
        post(admin, basePath + "delete/delete", "confirm=delete", 303);
        assertTrue(links.find("delete").isEmpty());
        assertTrue(links.find("settings").isPresent());
    }

    @Test
    void generatedLinksKeepPunctuationAndItsLiteralNeighboursSeparate() throws Exception {
        services.surfaceTransportAdminService().upsertTramStop("T", "Stop", true);
        var links = services.gatelineAdminService();
        String root = "/admin/gateline-linkages";
        var keys = List.of("A/B", ".", "..", "~QS9C", "~x", "A%2FB", "delete", "settings");
        for (String key : keys) links.create(key, "P", "T", false);
        String list = get(admin, root, 200).body();
        for (String key : keys) {
            String part = switch (key) {
                case "A%2FB" -> "A%252FB";
                case "delete", "settings" -> key;
                default -> encoded(key);
            };
            String path = root + "/" + part;
            for (String suffix : List.of("/edit", "/delete")) {
                assertTrue(list.contains("href=\"" + path + suffix + "\""), path + suffix);
                String html = get(admin, path + suffix, 200).body();
                assertTrue(html.contains(key), key);
                assertForm(html, suffix.equals("/edit") ? path : path + suffix,
                        part.startsWith("~") ? List.of(part) : List.of());
            }
            String marker = part.startsWith("~") ? "&_segment=" + part : "";
            post(admin, path, "railStationId=Q&tramStopId=T" + marker, 303);
            assertEquals("Q", links.find(key).orElseThrow().railStationId().value());
            post(admin, path, "railStationId=P&tramStopId=T" + marker, 303);
        }
        for (String key : List.of("delete", "settings")) {
            String path = root + "/" + encoded(key);
            post(admin, path, "railStationId=Q&tramStopId=T&_segment=" + encoded(key), 303);
            assertEquals("Q", links.find(key).orElseThrow().railStationId().value());
        }
    }

    @Test
    void oldLinkageFormsCannotChangeTheNewTargetEvenAfterTheLiteralNeighbourGoes() throws Exception {
        services.surfaceTransportAdminService().upsertTramStop("T", "Stop", true);
        var links = services.gatelineAdminService();
        String root = "/admin/gateline-linkages/";
        links.create("A/B", "P", "T", false);
        links.create("~QS9C", "Q", "T", false);
        // The earlier list percent-encoded the leading tilde and supplied no separate segment field.
        String old = root + "%7EQS9C";
        String edit = "railStationId=Q&tramStopId=T";
        for (boolean present : List.of(true, false)) {
            assertEquals(present, links.find("~QS9C").isPresent());
            var before = storedFiles();
            for (String fields : List.of("", "&_segment=~QQ", "&_segment=~QS9C&_segment=~QS9C")) {
                String retry = post(admin, old, edit + "&enabled=on" + fields, 400);
                assertTrue(retry.contains("earlier address"));
                assertTrue(retry.contains("value=\"A/B\" disabled"));
                assertTrue(retry.contains("value=\"Q\" selected"));
                assertTrue(retry.contains("value=\"T\" selected"));
                assertTrue(retry.contains("name=\"enabled\" checked"));
                assertForm(retry, root + "~QS9C", List.of("~QS9C"));
                assertTrue(before.equals(storedFiles()), "A refused request changed stored data");
                String removal = post(admin, old + "/delete", "confirm=delete" + fields, 400);
                assertTrue(removal.contains("earlier address"));
                assertTrue(removal.contains("A/B"));
                assertTrue(removal.contains("href=\"" + root + "~QS9C/delete\""));
                assertFalse(removal.contains("name=\"confirm\""));
                assertTrue(before.equals(storedFiles()), "A refused request changed stored data");
            }
            if (present) {
                String literal = encoded("~QS9C");
                post(admin, root + literal + "/delete", "confirm=delete&_segment=" + literal, 303);
            }
        }
        assertEquals("P", links.find("A/B").orElseThrow().railStationId().value());
        post(admin, root + "~QS9C/delete", "confirm=delete&_segment=~QS9C", 303);
        assertTrue(links.find("A/B").isEmpty());
        var after = storedFiles();
        post(admin, old + "/delete", "confirm=delete", 400);
        assertTrue(after.equals(storedFiles()), "A refused request changed stored data");
    }

    @Test
    void oldCustomerFormDoesNotQueueAnInstructionOrRenewTheSession() throws Exception {
        var customer = services.authService().registerCustomer("reader", "test-passphrase", Instant.now());
        var session = services.sessionService().create(PrincipalType.CUSTOMER, customer.customerId(), Instant.now());
        for (String key : List.of("A/B", "~QS9C")) {
            services.oysterCardRepository().save(FirmwareFixtures.card(new CardNumber(key), 2500));
            services.customerBackOfficeService().associateCard(customer.customerId(), key);
            String root = "/customer/cards/" + encoded(key);
            assertTrue(get(session, "/customer/cards", 200).body().contains(root));
            for (String suffix : List.of("/history", "/top-up", "/travelcards")) {
                String action = root + suffix;
                assertForm(get(session, action, 200).body(), action, List.of(encoded(key)));
            }
        }
        String action = "/customer/cards/~QS9C/top-up";
        var before = storedFiles();
        String amount = "amountPence=" + services.customerBackOfficeService().topUpOptions().get(0).pence();
        String retry = post(session, "/customer/cards/%7EQS9C/top-up", amount + "&password=discard-me", 400);
        assertTrue(before.equals(storedFiles()), "A refused request changed stored data");
        assertTrue(retry.contains("earlier address"));
        assertTrue(retry.contains("A/B"));
        assertFalse(retry.contains("discard-me"));
        assertForm(retry, action, List.of("~QS9C"));
        post(session, action, amount + "&_segment=~QS9C", 303);
        var queue = services.fulInstructionRepository();
        assertEquals(1, queue.pendingFor(new CardNumber("A/B"), Instant.now()).size());
        assertTrue(queue.pendingFor(new CardNumber("~QS9C"), Instant.now()).isEmpty());
    }

    @Test
    void malformedOrBlankSegmentsLeaveEveryRecordAndSessionUntouched() throws Exception {
        var before = storedFiles();
        // Empty, invalid alphabet, padding, non-zero unused bits, invalid UTF-8, blank.
        for (String part : List.of("~", "~!", "~QQ==", "~QR", "~_w", "~IA")) {
            String path = "/admin/gateline-linkages/" + part;
            get(admin, path + "/edit", 404);
            assertTrue(before.equals(storedFiles()), "A refused request changed stored data");
            post(admin, path + "/delete", "confirm=delete", 404);
            assertTrue(before.equals(storedFiles()), "A refused request changed stored data");
        }
    }

    @Test
    void draftAndStationRequireBothMarkersInRouteOrder() throws Exception {
        var snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        snapshot.remove("travelcardProducts");
        snapshot.getAsJsonArray("stations").add(JsonParser.parseString("""
                {"id":"A/B","name":"South platform","zones":[2]}
                """));
        snapshot.getAsJsonArray("stations").add(JsonParser.parseString("""
                {"id":"~QS9C","name":"North platform","zones":[2]}
                """));
        var now = Instant.now();
        var world = new WorldTicketingDirectory(directory);
        var repository = new JsonAdminFareDataDraftRepository(world.fareDataDirectory().resolve("drafts"));
        repository.save(new AdminFareDataDraft(".", "Summer", Optional.empty(), snapshot, now, now));
        String draft = "/admin/fare-data/drafts/~Lg";
        assertTrue(get(admin, "/admin/fare-data", 200).body().contains("href=\"" + draft + "\""));
        String editor = get(admin, draft, 200).body();
        assertForm(editor, draft + "/publish", List.of("~Lg"));
        var original = storedFiles();
        String publish = post(admin, draft + "/publish", "targetSnapshotId=Summer%26test&validFrom=2027-01-01", 400);
        assertTrue(publish.contains("Summer&amp;test"));
        assertTrue(publish.contains("2027-01-01"));
        assertForm(publish, draft + "/publish", List.of("~Lg"));
        for (String action : List.of("network-links", "cap-identities")) {
            String field = action.equals("network-links") ? "delete" : "deleteRule";
            String retry = post(admin, draft + "/" + action, "confirmed=on&" + field + "=on", 400);
            assertTrue(retry.contains("href=\"" + draft + "/" + action + "\""));
            assertFalse(retry.contains("name=\"confirmed\""));
        }
        assertTrue(original.equals(storedFiles()), "A refused request changed stored data");
        String list = draft + "/stations";
        String delete = list + "/~QS9C/delete";
        assertTrue(get(admin, list, 200).body().contains("href=\"" + delete + "\""));
        String confirmation = get(admin, delete, 200).body();
        assertTrue(confirmation.contains("South platform"));
        assertForm(confirmation, delete, List.of("~Lg", "~QS9C"));
        var before = storedFiles();
        for (String fields : List.of("", "&_segment=~Lg", "&_segment=~QS9C&_segment=~Lg",
                "&_segment=~Lg&_segment=~QQ", "&_segment=~Lg&_segment=~QS9C&_segment=~Lg")) {
            post(admin, delete, "confirm=delete" + fields, 400);
            assertTrue(before.equals(storedFiles()), "A refused request changed stored data");
        }
        post(admin, delete, "confirm=delete&_segment=~Lg&_segment=~QS9C", 303);
        var drafts = new WebTicketingServices(world).adminFareDataDraftService();
        assertTrue(drafts.draftStation(".", "A/B").isEmpty());
        assertTrue(drafts.draftStation(".", "~QS9C").isPresent());
    }

    private static String encoded(String id) {
        return "~" + Base64.getUrlEncoder().withoutPadding().encodeToString(id.getBytes(StandardCharsets.UTF_8));
    }

    private static void assertForm(String html, String action, List<String> expected) {
        int start = html.indexOf("action=\"" + action + "\"");
        assertTrue(start >= 0, action);
        var fields = Pattern.compile("name=\"_segment\" value=\"([^\"]*)\"")
                .matcher(html.substring(start, html.indexOf("</form>", start)));
        assertEquals(expected, fields.results().map(match -> match.group(1)).toList(), action);
    }

    private Map<Path, String> storedFiles() throws IOException {
        Map<Path, String> result = new TreeMap<>();
        try (var paths = Files.walk(directory)) {
            for (var file : paths.filter(Files::isRegularFile).toList()) {
                result.put(directory.relativize(file), Base64.getEncoder().encodeToString(Files.readAllBytes(file)));
            }
        }
        return result;
    }

    private HttpResponse<String> get(WebSession session, String path, int status) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Cookie", WebSessionService.COOKIE_NAME + "=" + session.sessionId()).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), path);
        return response;
    }

    private void createProducts() throws Exception {
        post(admin, "/admin/travelcards", "productId=W&zones=1-2&fare=1.50&validityDays=1&available=on", 303);
        post(admin, "/admin/travelcards", "productId=+W+&zones=1-3&fare=2.50&validityDays=7&available=on", 303);
    }

    private String post(WebSession session, String path, String fields, int status) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Cookie", WebSessionService.COOKIE_NAME + "=" + session.sessionId())
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString("_csrf=" + session.csrfToken() + "&" + fields)).build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), path);
        return response.body();
    }
}
