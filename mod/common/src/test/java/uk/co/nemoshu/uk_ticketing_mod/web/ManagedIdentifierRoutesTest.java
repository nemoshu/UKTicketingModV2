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
