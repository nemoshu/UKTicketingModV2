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
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PrincipalType;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSession;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;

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
