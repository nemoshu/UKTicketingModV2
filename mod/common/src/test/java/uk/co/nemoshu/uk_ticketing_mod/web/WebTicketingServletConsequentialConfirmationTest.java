package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.testing.ExampleFareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PrincipalType;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSession;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletConsequentialConfirmationTest {
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");

    @TempDir
    private Path directory;

    private WebTicketingServices services;
    private WebTicketingServlet servlet;
    private WebSession adminSession;

    @BeforeEach
    void setUp() {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory);
        world.ensure();
        services = new WebTicketingServices(world);
        WebAdminAccount admin = services.adminAccountManagementService()
                .createAdminAccount("root", "secretPassword123", Instant.now());
        adminSession = services.sessionService().create(PrincipalType.ADMIN, admin.adminId(), Instant.now());
        services.oysterCardRepository().save(FirmwareFixtures.card(CARD_NUMBER, 2500));
        servlet = new WebTicketingServlet(services);
    }

    @Test
    void homeAdministrationTileOpensAdminHomeForSignedInAdmin() throws Exception {
        CapturedResponse home = get("/", true);
        assertTrue(home.body().contains("href=\"/admin\""));

        CapturedResponse administration = get("/admin", true);
        assertEquals(HttpServletResponse.SC_OK, administration.status);
        assertTrue(administration.body().contains("root"));
        assertFalse(administration.body().contains("name=\"password\""));
    }

    @Test
    void homeAdministrationTileStillLeadsSignedOutAdminToLogin() throws Exception {
        CapturedResponse administration = get("/admin", false);

        assertEquals(HttpServletResponse.SC_SEE_OTHER, administration.status);
        assertEquals("/admin/login", administration.headers.get("Location"));
    }

    @Test
    void copiedFareDraftSuggestsUnusedPublishIdAndRendersSavedFareTableStatus() throws Exception {
        var drafts = services.adminFareDataDraftService();
        AdminFareDataDraft seed = drafts.createBlankDraft("Seed", Instant.parse("2026-10-19T10:00:00Z"));
        assertTrue(drafts.publishDraft(seed.draftId(), "seed-fares", "2026-10-19", Instant.now()).accepted());
        AdminFareDataDraft copy = drafts.createDraftFromSnapshot("seed-fares", "Fare change", Instant.now());

        CapturedResponse detail = get("/admin/fare-data/drafts/" + copy.draftId(), true);
        assertEquals(HttpServletResponse.SC_OK, detail.status);
        assertTrue(detail.body().contains("name=\"targetSnapshotId\" value=\"seed-fares-v2\""));

        CapturedResponse fareTable = new CapturedResponse();
        servlet.doGet(request("/admin/fare-data/drafts/" + copy.draftId() + "/fare-table",
                Map.of("saved", "1"), true), fareTable.proxy());
        assertEquals(HttpServletResponse.SC_OK, fareTable.status);
        assertTrue(fareTable.body().contains("Fare table entry saved to draft."));
        assertFalse(fareTable.body().contains("<summary>Advanced reference</summary>"));
    }

    @Test
    void exportChecksOmissionNoticeAndDraftShowsLegacyLinksNeedingRepair() throws Exception {
        var store = new JsonFareDataSnapshotStore(new WorldTicketingDirectory(directory).fareDataDirectory());
        var snapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        var link = snapshot.getAsJsonObject("transportNetwork").getAsJsonArray("osiLinks").get(0).getAsJsonObject();
        link.addProperty("id", "P<internal>");
        link.addProperty("toStation", "P");
        link.addProperty("routeDemonstrationEligible", false);
        snapshot.remove("travelcardProducts");
        store.publish(snapshot.toString());
        var draft = services.adminFareDataDraftService().createDraftFromSnapshot("2026-01-01", "Repair", Instant.now());
        var editor = get("/admin/fare-data/drafts/" + draft.draftId() + "/osi-links", true);
        assertTrue(editor.body().contains("Needs repair"));
        String route = "/admin/configuration/export";
        var notice = get(route, true);
        assertTrue(notice.body().contains("P&lt;internal&gt;</strong> at P in snapshot 2026-01-01"));
        assertTrue(notice.body().contains("/manual/#surface-admin-fare-data"));
        assertFalse(notice.body().contains("P<internal>"));
        assertFalse(notice.body().contains("passwordHash"));
        var check = Pattern.compile("name=\"omissionCheck\" value=\"([a-f0-9]+)\"").matcher(notice.body());
        assertTrue(check.find());
        var missing = post(route, Map.of("_csrf", adminSession.csrfToken(), "confirm", "export"));
        assertEquals(HttpServletResponse.SC_CONFLICT, missing.status);
        assertFalse(missing.headers.containsKey("Content-Disposition"));
        var confirmed = Map.of("_csrf", adminSession.csrfToken(), "confirm", "export", "omissionCheck", check.group(1));
        var download = post(route, confirmed);
        assertEquals(HttpServletResponse.SC_OK, download.status);
        assertEquivalentBundle(services.adminConfigurationBundleService().exportBundle(Instant.now()), download.body());
        snapshot.addProperty("snapshotId", "second");
        snapshot.addProperty("validFrom", "2027-01-01");
        store.publish(snapshot.toString());
        var stale = post(route, confirmed);
        assertEquals(HttpServletResponse.SC_CONFLICT, stale.status);
        assertTrue(stale.body().contains("in snapshot second"));
        assertFalse(stale.headers.containsKey("Content-Disposition"));
    }

    @Test
    void exportGetOnlyRendersWarningAndLegacyJsonPathOnlyRedirects() throws Exception {
        CapturedResponse legacy = get("/admin/configuration/export.json", false);
        CapturedResponse unauthenticated = get("/admin/configuration/export", false);
        CapturedResponse confirmation = get("/admin/configuration/export", true);

        assertEquals(HttpServletResponse.SC_SEE_OTHER, legacy.status);
        assertEquals("/admin/configuration/export", legacy.headers.get("Location"));
        assertEquals("", legacy.body());
        assertEquals(HttpServletResponse.SC_SEE_OTHER, unauthenticated.status);
        assertEquals("/admin/login", unauthenticated.headers.get("Location"));
        assertEquals(HttpServletResponse.SC_OK, confirmation.status);
        assertTrue(confirmation.body().contains("password hashes and salts"));
        assertTrue(confirmation.body().contains("full round-trip configuration bundle"));
        assertFalse(confirmation.body().contains("\"administratorAccounts\""));
    }

    @Test
    void directFareCorrectionKeepsTheZonesInARangeAndAnUnrecognisedMode() throws Exception {
        var store = new JsonFareDataSnapshotStore(new WorldTicketingDirectory(directory).fareDataDirectory());
        store.publish(FareDataFixtures.BASE_SNAPSHOT);
        var draft = services.adminFareDataDraftService().createDraftFromSnapshot("2026-01-01", "Fares", Instant.now());
        String path = "/admin/fare-data/drafts/" + draft.draftId() + "/fare-table";
        var result = post(path, Map.of("_csrf", adminSession.csrfToken(), "zones", "1-3",
                "discount", "adult", "amountPence", "wrong", "fareScaleId", "tfl_lu", "peakStatus", "PEAK"));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, result.status);
        for (int zone = 1; zone <= 15; zone++) {
            assertEquals(zone <= 3, result.body().contains("name=\"zone\" value=\"" + zone + "\" checked"));
        }
        var mode = post(path, Map.of("_csrf", adminSession.csrfToken(), "zone", "1",
                "discountMode", "old<mode", "amountPounds", "2.00", "fareScaleId", "tfl_lu", "peakStatus", "PEAK"));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, mode.status);
        assertTrue(mode.body().contains("old&lt;mode"));
    }

    @Test
    void reportsStaleOmissionsEvenWithoutConfirmationAndDoesNotDownload() throws Exception {
        var result = post("/admin/configuration/export", Map.of(
                "_csrf", adminSession.csrfToken(), "omissionCheck", "stale"
        ));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, result.status);
        assertTrue(result.body().contains("Confirm export"));
        assertTrue(result.body().contains("omitted interchanges has changed"));
        assertFalse(result.headers.containsKey("Content-Disposition"));
        assertFalse(result.body().contains("passwordHash"));
    }

    @Test
    void exportPostRequiresCsrfAndExactConfirmationWithoutChangingBundleContent() throws Exception {
        CapturedResponse badCsrf = post("/admin/configuration/export", Map.of(
                "_csrf", "wrong",
                "confirm", "export"
        ));
        CapturedResponse invalidConfirmation = post("/admin/configuration/export", Map.of(
                "_csrf", adminSession.csrfToken(),
                "confirm", "download"
        ));
        String expected = services.adminConfigurationBundleService().exportBundle(Instant.now());
        CapturedResponse confirmed = post("/admin/configuration/export", Map.of(
                "_csrf", adminSession.csrfToken(),
                "confirm", "export"
        ));

        assertEquals(HttpServletResponse.SC_FORBIDDEN, badCsrf.status);
        assertEquals("", badCsrf.body());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, invalidConfirmation.status);
        assertTrue(invalidConfirmation.body().contains("Confirm export"));
        assertFalse(invalidConfirmation.body().contains("\"administratorAccounts\""));
        assertEquals(HttpServletResponse.SC_OK, confirmed.status);
        assertEquals("application/json; charset=UTF-8", confirmed.contentType);
        assertEquals(
                "attachment; filename=\"uk-ticketing-configuration-bundle.json\"",
                confirmed.headers.get("Content-Disposition")
        );
        assertEquivalentBundle(expected, confirmed.body());
    }

    @Test
    void oversizeConfigurationImportReturnsFieldRecoveryAndPreservesDocument() throws Exception {
        String submitted = "{\"schemaVersion\":1,\"note\":\"keep me\"}";

        CapturedResponse response = post(
                "/admin/configuration/import",
                Map.of(
                        "_csrf", adminSession.csrfToken(),
                        "bundleJson", submitted
                ),
                WebTicketingServer.MAX_CONFIGURATION_IMPORT_FORM_SIZE_BYTES + 1L
        );

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, response.status);
        assertTrue(response.body().contains("exceeds the 4 MiB import limit"));
        assertTrue(response.body().contains("aria-invalid=\"true\""));
        assertTrue(response.body().contains("&quot;note&quot;"));
        assertTrue(response.body().contains("keep me"));
        assertFalse(response.body().contains("HTTP ERROR 400"));
        assertFalse(response.body().contains("Form is larger than max length"));
    }

    @Test
    void linksBundleAndSnapshotVersionDefectsToTheImportEditor() throws Exception {
        CapturedResponse response = post("/admin/configuration/import", Map.of(
                "_csrf", adminSession.csrfToken(), "action", "preview",
                "bundleJson", "{\"schemaVersion\":1.75,\"fareDataSnapshots\":[{\"schemaVersion\":4294967297}]}"
        ));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, response.status);
        String html = response.body();
        assertTrue(html.contains("bundle.schemaVersion"));
        assertTrue(html.contains("fareDataSnapshots[0].schemaVersion"));
        assertTrue(html.contains("href=\"#configuration-import-bundle-json\""));
        assertTrue(html.contains("aria-describedby=\"error-configuration-import-bundle-json\""));
        assertTrue(html.contains("id=\"error-configuration-import-bundle-json\""));
    }

    @Test
    void malformedImportReportsTheDefectWithoutReturningSubmittedText() throws Exception {
        for (String input : List.of(
                "{\"schemaVersion\":1,",
                "{\"passwordHash\":\"synthetic-hash\",",
                "{\"passwordHash\":\"synthetic-broken-credential"
        )) {
            CapturedResponse response = post("/admin/configuration/import", Map.of(
                    "_csrf", adminSession.csrfToken(), "action", "preview", "bundleJson", input
            ));

            assertEquals(HttpServletResponse.SC_BAD_REQUEST, response.status);
            assertTrue(response.body().contains("Configuration bundle JSON is malformed."));
            assertTrue(response.body().contains("data-configuration-import-edit"));
            assertTrue(response.body().contains("></textarea>"));
            assertFalse(response.body().contains("synthetic-"));
        }
    }

    @Test
    void nativeImportTargetsPreviewFrameAndKeepsRejectionsOutOfTheEditorPage() throws Exception {
        String path = "/admin/configuration/import";
        CapturedResponse edit = get(path, true);
        assertTrue(edit.body().contains("target=\"configuration-import-preview\""));
        assertTrue(edit.body().contains("name=\"configuration-import-preview\" title="));
        assertTrue(edit.body().contains("name=\"previewResponse\" value=\"embedded\""));

        CapturedResponse rejected = post(path, Map.of(
                "_csrf", adminSession.csrfToken(), "action", "preview", "previewResponse", "embedded",
                "bundleJson", "{\"schemaVersion\":1,\"passwordHash\":\"synthetic-broken-credential"
        ));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, rejected.status);
        assertTrue(rejected.body().contains("Configuration bundle JSON is malformed."));
        assertTrue(rejected.body().contains("Correct the document in the import editor"));
        assertFalse(rejected.body().contains("<textarea"));
        assertFalse(rejected.body().contains("synthetic-broken-credential"));

        CapturedResponse preview = post(path, Map.of(
                "_csrf", adminSession.csrfToken(), "action", "preview", "previewResponse", "embedded",
                "bundleJson", "{\"schemaVersion\":1}"
        ));
        assertEquals(HttpServletResponse.SC_OK, preview.status);
        assertTrue(preview.body().contains("target=\"_top\""));
        assertTrue(preview.body().contains("name=\"token\""));
        assertTrue(preview.body().contains("name=\"action\" value=\"confirm\""));
    }

    @Test
    void changedPolicyReturnsARedactedPendingDocumentButAUsedTokenDoesNot() throws Exception {
        var routes = services.surfaceTransportCatalogueRepository();
        var devices = services.validationDeviceConfigurationRepository();
        routes.replaceAll(List.of(new BusRouteConfiguration("route-1", "Route 1", true)), List.of());
        devices.upsert(new ValidationDeviceConfiguration(
                "bus-7", ValidationDeviceForm.BUS_READER, ValidationDeviceMode.BUS, Optional.empty(),
                "Bus 7", true,
                Optional.of(new BusJourneyContext("bus-7", new RouteId("route-1"), "driver", "journey"))
        ));
        JsonObject bundle = JsonParser.parseString(services.adminConfigurationBundleService()
                .exportBundle(Instant.now())).getAsJsonObject();
        bundle.remove("busRoutes");
        devices.replaceAll(List.of());
        JsonObject account = bundle.getAsJsonArray("administratorAccounts").get(0).getAsJsonObject();
        String hash = account.get("passwordHash").getAsString();
        String salt = account.get("passwordSalt").getAsString();

        CapturedResponse preview = post("/admin/configuration/import", Map.of(
                "_csrf", adminSession.csrfToken(), "action", "preview", "bundleJson", bundle.toString()
        ));
        assertEquals(HttpServletResponse.SC_OK, preview.status);
        assertTrue(devices.all().isEmpty());
        var token = Pattern.compile("name=\"token\" value=\"([^\"]+)\"").matcher(preview.body());
        assertTrue(token.find());

        routes.replaceAll(List.of(), List.of());
        Map<String, String> confirmation = Map.of(
                "_csrf", adminSession.csrfToken(), "action", "confirm", "token", token.group(1)
        );
        CapturedResponse rejected = post("/admin/configuration/import", confirmation);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, rejected.status);
        assertTrue(rejected.body().contains("references unknown bus route id"));
        assertTrue(rejected.body().contains("&quot;configurationNumber&quot;"));
        assertTrue(rejected.body().contains("bus-7"));
        assertTrue(rejected.body().contains("[redacted]"));
        assertFalse(rejected.body().contains(hash));
        assertFalse(rejected.body().contains(salt));
        assertTrue(devices.all().isEmpty());

        CapturedResponse used = post("/admin/configuration/import", confirmation);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, used.status);
        assertTrue(used.body().contains("confirmation has expired"));
        assertFalse(used.body().contains("bus-7"));
        assertFalse(used.body().contains(hash));
    }

    @Test
    void previewLeavesAbsentCataloguesAbsentUntilConfirmed() throws Exception {
        var world = new WorldTicketingDirectory(directory);
        var catalogues = List.of(world.travelcardProductsFile(), world.concessionClassesFile(),
                world.surfaceTransportCatalogueFile(), world.deviceConfigurationsFile());
        JsonObject bundle = new JsonObject();
        bundle.addProperty("schemaVersion", 1);
        for (String section : List.of("travelcardProducts", "concessionClasses", "busRoutes",
                "tramStops", "validationDevices")) {
            bundle.add(section, new JsonArray());
        }
        String path = "/admin/configuration/import";
        for (Path file : catalogues) {
            assertFalse(Files.exists(file), file.toString());
        }

        var confirmation = previewConfigurationImport(path, bundle.toString());
        for (Path file : catalogues) {
            assertFalse(Files.exists(file), file.toString());
        }

        CapturedResponse applied = post(path, confirmation);
        assertEquals(HttpServletResponse.SC_OK, applied.status);
        for (Path file : catalogues) {
            assertTrue(Files.isRegularFile(file), file.toString());
        }
    }

    @Test
    void interruptedImportExplainsPartialApplicationAndRequiresFreshPreview() throws Exception {
        var world = new WorldTicketingDirectory(directory);
        var snapshot = world.fareDataDirectory().resolve("snapshots/v1-migrated-example.json");
        var travelcards = world.travelcardProductsFile();
        JsonObject bundle = JsonParser.parseString(ExampleFareDataFixtures.bundleJson()).getAsJsonObject();
        bundle.add("travelcardProducts", new JsonArray());
        String path = "/admin/configuration/import";
        var confirmation = previewConfigurationImport(path, bundle.toString());
        assertFalse(Files.exists(snapshot));
        assertFalse(Files.exists(travelcards));
        Files.createDirectories(travelcards.getParent());
        Files.createDirectory(travelcards);

        CapturedResponse interrupted = post(path, confirmation);
        assertEquals(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, interrupted.status);
        assertTrue(interrupted.body().contains("Configuration import interrupted"));
        assertTrue(interrupted.body().contains("Some sections may already have changed."));
        assertTrue(interrupted.body().contains("Inspect the affected configuration"));
        assertTrue(interrupted.body().contains("href=\"/admin/configuration/import\">Start a fresh preview"));
        assertFalse(interrupted.body().contains("Configuration import applied."));
        assertFalse(interrupted.body().contains("failed to save Travelcard products"));
        assertFalse(interrupted.body().contains(confirmation.get("token")));
        assertTrue(Files.isRegularFile(snapshot));
        assertTrue(Files.isDirectory(travelcards));

        Files.delete(travelcards);
        CapturedResponse replayed = post(path, confirmation);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, replayed.status);
        assertTrue(replayed.body().contains("Preview the bundle again."));
        CapturedResponse recovered = post(path, previewConfigurationImport(path, bundle.toString()));
        assertEquals(HttpServletResponse.SC_OK, recovered.status);
        assertTrue(recovered.body().contains("Configuration import applied."));
        assertTrue(Files.isRegularFile(travelcards));
    }

    private Map<String, String> previewConfigurationImport(String path, String bundle) throws Exception {
        CapturedResponse preview = post(path, Map.of(
                "_csrf", adminSession.csrfToken(), "action", "preview", "bundleJson", bundle
        ));
        assertEquals(HttpServletResponse.SC_OK, preview.status);
        var token = Pattern.compile("name=\"token\" value=\"([^\"]+)\"").matcher(preview.body());
        assertTrue(token.find());
        return Map.of("_csrf", adminSession.csrfToken(), "action", "confirm", "token", token.group(1));
    }

    @Test
    void terminationQueuesOnlyAfterConfirmedPost() throws Exception {
        CapturedResponse summary = get("/admin/cards/card-1", true);
        CapturedResponse confirmation = get("/admin/cards/card-1/disable", true);

        assertTrue(summary.body().contains("href=\"/admin/cards/card-1/disable\""));
        assertFalse(summary.body().contains("method=\"post\" action=\"/admin/cards/card-1/disable\""));
        assertEquals(HttpServletResponse.SC_OK, confirmation.status);
        assertTrue(confirmation.body().contains("The card will be permanently disabled when next presented."));
        assertEquals(0, pendingTerminationCount());

        CapturedResponse badCsrf = post("/admin/cards/card-1/disable", Map.of(
                "_csrf", "wrong",
                "confirm", "disable"
        ));
        CapturedResponse invalidConfirmation = post("/admin/cards/card-1/disable", Map.of(
                "_csrf", adminSession.csrfToken(),
                "confirm", "terminate"
        ));

        assertEquals(HttpServletResponse.SC_FORBIDDEN, badCsrf.status);
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, invalidConfirmation.status);
        assertEquals(0, pendingTerminationCount());

        CapturedResponse confirmed = post("/admin/cards/card-1/disable", Map.of(
                "_csrf", adminSession.csrfToken(),
                "confirm", "disable"
        ));

        assertEquals(HttpServletResponse.SC_SEE_OTHER, confirmed.status);
        assertEquals("/admin/cards/card-1", confirmed.headers.get("Location"));
        assertEquals(1, pendingTerminationCount());
    }

    private int pendingTerminationCount() {
        return (int) services.fulInstructionRepository().pendingFor(CARD_NUMBER, Instant.now()).stream()
                .filter(instruction -> instruction.type() == FulInstructionType.TERMINATION)
                .count();
    }

    private CapturedResponse get(String path, boolean authenticated) throws Exception {
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request(path, Map.of(), authenticated), response.proxy());
        return response;
    }

    private CapturedResponse post(String path, Map<String, String> parameters) throws Exception {
        return post(path, parameters, -1L);
    }

    private CapturedResponse post(String path, Map<String, String> parameters, long contentLength) throws Exception {
        CapturedResponse response = new CapturedResponse();
        servlet.doPost(request(path, parameters, true, contentLength), response.proxy());
        return response;
    }

    private HttpServletRequest request(String path, Map<String, String> parameters, boolean authenticated) {
        return request(path, parameters, authenticated, -1L);
    }

    private HttpServletRequest request(
            String path,
            Map<String, String> parameters,
            boolean authenticated,
            long contentLength
    ) {
        Cookie[] cookies = authenticated
                ? new Cookie[]{new Cookie(WebSessionService.COOKIE_NAME, adminSession.sessionId())}
                : null;
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getPathInfo", "getServletPath" -> path;
                    case "getContextPath" -> "";
                    case "getParameter" -> parameters.get((String) arguments[0]);
                    case "getParameterMap" -> parameters.entrySet().stream().collect(
                            java.util.stream.Collectors.toMap(Map.Entry::getKey, entry -> new String[]{entry.getValue()})
                    );
                    case "getContentLengthLong" -> contentLength;
                    case "getCookies" -> cookies;
                    default -> defaultValue(method.getReturnType());
                }
        );
    }

    private static void assertEquivalentBundle(String expected, String actual) {
        JsonObject expectedObject = JsonParser.parseString(expected).getAsJsonObject();
        JsonObject actualObject = JsonParser.parseString(actual).getAsJsonObject();
        expectedObject.remove("exportedAt");
        actualObject.remove("exportedAt");
        assertEquals(expectedObject, actualObject);
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == char.class) {
            return '\0';
        }
        return 0;
    }

    private static final class CapturedResponse {
        private final StringWriter body = new StringWriter();
        private final PrintWriter writer = new PrintWriter(body);
        private final Map<String, String> headers = new HashMap<>();
        private int status = HttpServletResponse.SC_OK;
        private String contentType = "";

        private HttpServletResponse proxy() {
            return (HttpServletResponse) Proxy.newProxyInstance(
                    HttpServletResponse.class.getClassLoader(),
                    new Class<?>[]{HttpServletResponse.class},
                    (proxy, method, arguments) -> {
                        switch (method.getName()) {
                            case "getWriter" -> {
                                return writer;
                            }
                            case "setStatus" -> status = (int) arguments[0];
                            case "sendError" -> status = (int) arguments[0];
                            case "setContentType" -> contentType = (String) arguments[0];
                            case "setHeader", "addHeader" -> headers.put((String) arguments[0], (String) arguments[1]);
                            case "getStatus" -> {
                                return status;
                            }
                            case "getContentType" -> {
                                return contentType;
                            }
                            default -> {
                                return defaultValue(method.getReturnType());
                            }
                        }
                        return null;
                    }
            );
        }

        private String body() {
            writer.flush();
            return body.toString();
        }
    }
}
