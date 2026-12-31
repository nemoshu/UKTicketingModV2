package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRouteCatalogueSummary;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshotCatalogueEntry;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.PublicFarePrices;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.QueryResult;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SnapshotValidationException;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.StationEvidence;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomMoneyFormatter;
import uk.co.nemoshu.uk_ticketing_mod.presentation.PassengerZoneRangeFormatter;
import uk.co.nemoshu.uk_ticketing_mod.presentation.UkDateDisplay;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminBundleSectionChange;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCardHistory;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCardSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundleApplyResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundleImportPreview;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCustomerAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftBusTramFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapIdentityOption;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapLevel;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapRule;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScale;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScaleRule;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareTableEntry;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftMjtExtraChunks;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftMjtOverride;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftMjtPolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftNetworkNode;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftServiceEdge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftTransferEdge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftPinkReader;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftOsiLink;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftPublicHoliday;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteCandidate;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteDescription;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceRequirement;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteGenerationPolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRoutePricing;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStation;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationCharge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminIdentifierList;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationPairFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSurfaceFarePolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataSnapshotSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDiscountOption;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDiscountOptions;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFieldErrorIndex;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminMoneyInput;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.ValidationDeviceFieldApplicability;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PrincipalType;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSession;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryDetail;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryItem;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryPeriod;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryView;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.CustomerCardSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminFareDataDraftService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicCapQueryInput;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicFareFinderInputService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminConfigurationBundleService.OmittedInterchange;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminPublishedFareDataReferences;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareResult;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareTransition;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareTransitionKind;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.UUID;

public final class WebTicketingServlet extends HttpServlet {
    private static final System.Logger LOGGER = System.getLogger(WebTicketingServlet.class.getName());
    private static final String STATIC_ROOT = "/assets/uk-ticketing-mod/web/static/";
    private static final String MANUAL_ROOT = "/assets/uk-ticketing-mod/web/manual/";
    private static final String CAPS_AND_TRAVELCARDS = "/fare-finder/caps-and-travelcards";
    private static final String BLANK_FARE_DATA_BASE = ":blank-baseline";
    private static final Map<String, String> DEVICE_FIELD_IDS = Map.ofEntries(
            Map.entry("configurationNumber", "device-configuration-number"),
            Map.entry("form", "device-form"),
            Map.entry("mode", "device-mode"),
            Map.entry("displayLabel", "device-display-label"),
            Map.entry("stationId", "device-station-id"),
            Map.entry("busId", "device-bus-id"),
            Map.entry("routeId", "device-route-id"),
            Map.entry("driverSessionId", "device-driver-session-id"),
            Map.entry("farewiseJourneyId", "device-farewise-journey-id"),
            Map.entry("acceptsOyster", "device-accepts-oyster")
    );
    private static final Map<String, String> STATION_GROUP_FIELD_IDS = Map.of(
            "groupId", "station-group-id",
            "purpose", "station-group-purpose",
            "stationIds", "station-group-station-ids"
    );
    private enum StationChargeEditor {
        ENTRY(
                "entry-charges", "Entry Charges", "Configured entry charges",
                "Create or update entry charge", "Save entry charge", "Entry charge"
        ),
        NO_ENTRY_EXIT(
                "no-entry-exit-charges", "No-entry/exit Charges", "Configured no-entry/exit charges",
                "Create or update no-entry/exit charge", "Save no-entry/exit charge", "No-entry/exit charge"
        );

        private final String collectionPath;
        private final String heading;
        private final String listHeading;
        private final String formHeading;
        private final String saveLabel;
        private final String itemLabel;

        StationChargeEditor(
                String collectionPath,
                String heading,
                String listHeading,
                String formHeading,
                String saveLabel,
                String itemLabel
        ) {
            this.collectionPath = collectionPath;
            this.heading = heading;
            this.listHeading = listHeading;
            this.formHeading = formHeading;
            this.saveLabel = saveLabel;
            this.itemLabel = itemLabel;
        }
    }

    private final WebTicketingServices services;
    private final HtmlTemplateRenderer templates = new HtmlTemplateRenderer();

    public WebTicketingServlet(WebTicketingServices services) {
        this.services = services;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = path(request);
        if (!RouteSegments.valid(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        switch (path) {
            case "/" -> render(response, "home.html", Map.of("message", ""));
            case "/manual" -> redirect(request, response, "/manual/");
            case "/manual/" -> manualResource("index.html", response);
            case "/fare-finder" -> fareFinderHome(response, "");
            case "/fare-finder/single" -> singleFareFinder(request, response, "");
            case CAPS_AND_TRAVELCARDS -> capsAndTravelcards(request, response);
            case "/fare-finder/bus-and-tram" -> busAndTramFares(response);
            case "/fare-finder/caps", "/fare-finder/travelcards" -> redirect(request, response, CAPS_AND_TRAVELCARDS);
            case "/customer/login" -> render(response, "customer-login.html", Map.of("message", ""));
            case "/customer/register" -> customerRegistration(response, "", List.of());
            case "/customer" -> customerHome(request, response);
            case "/customer/cards" -> customerCards(request, response, "");
            case "/admin/login" -> adminLogin(request, response, "");
            case "/admin" -> adminHome(request, response);
            case "/admin/accounts" -> adminAccounts(request, response, "");
            case "/admin/accounts/new" -> adminAccountNew(request, response, "", List.of(), AdminFormValues.empty());
            case "/admin/fare-data" -> adminFareData(request, response, "");
            case "/admin/configuration/export" -> adminConfigurationExportConfirmation(request, response, "");
            case "/admin/configuration/export.json" -> redirect(request, response, "/admin/configuration/export");
            case "/admin/configuration/import" -> adminConfigurationImport(request, response, "", List.of(), AdminFormValues.empty());
            case "/admin/travelcards" -> adminTravelcards(request, response, "");
            case "/admin/concessions" -> adminConcessions(request, response, "");
            case "/admin/bus-routes" -> adminBusRoutes(request, response, "");
            case "/admin/tram-stops" -> adminTramStops(request, response, "");
            case "/admin/devices" -> adminDevices(request, response, "");
            case "/admin/customers" -> adminCustomers(request, response);
            case "/admin/cards" -> adminCards(request, response, "");
            case "/admin/gateline-linkages" -> adminGatelineLinkages(request, response, "");
            default -> {
                if (path.startsWith("/static/")) {
                    staticResource(request, response);
                } else if (path.equals("/manual/style.css")) {
                    manualResource("style.css", response);
                } else if (path.equals("/manual/manual.js")) {
                    manualResource("manual.js", response);
                } else if (path.startsWith("/customer/cards/")) {
                    customerCardGet(request, response, path);
                } else if (path.startsWith("/admin/travelcards/")) {
                    adminTravelcardGet(request, response, path);
                } else if (path.startsWith("/admin/concessions/")) {
                    adminConcessionGet(request, response, path);
                } else if (path.startsWith("/admin/bus-routes/")) {
                    adminBusRouteGet(request, response, path);
                } else if (path.startsWith("/admin/tram-stops/")) {
                    adminTramStopGet(request, response, path);
                } else if (path.startsWith("/admin/devices/")) {
                    adminDeviceGet(request, response, path);
                } else if (path.startsWith("/admin/accounts/")) {
                    adminAccountGet(request, response, path);
                } else if (path.startsWith("/admin/fare-data/")) {
                    DeferredSessionRequest lookup = new DeferredSessionRequest(request);
                    adminFareDataGet(lookup, response, path);
                    lookup.renewOnSuccess(response, services);
                } else if (path.startsWith("/admin/cards/")) {
                    adminCardGet(request, response, path);
                } else if (path.startsWith("/admin/gateline-linkages/")) {
                    adminGatelineLinkageGet(request, response, path);
                } else {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                }
            }
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String path = path(request);
        if (!RouteSegments.valid(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        // A refusal must preserve the session, including when re-rendering the form
        // requires a second account lookup.
        if (deferSessionRenewal(path) || path.startsWith("/customer/cards/") && path.contains("/~")) {
            DeferredSessionRequest submission = new DeferredSessionRequest(request);
            dispatchPost(submission, response, path);
            submission.renewOnSuccess(response, services);
            return;
        }
        dispatchPost(request, response, path);
    }

    private static boolean deferSessionRenewal(String path) {
        return path.startsWith("/admin/") && !path.equals("/admin/login") && !path.equals("/admin/logout");
    }

    private static final class DeferredSessionRequest extends HttpServletRequestWrapper {
        private WebSession authenticated;

        private DeferredSessionRequest(HttpServletRequest request) {
            super(request);
        }

        private void renewOnSuccess(HttpServletResponse response, WebTicketingServices services) {
            if (authenticated != null && response.getStatus() < 400) {
                services.sessionService().renewIfCurrent(authenticated, Instant.now());
            }
        }
    }

    private void dispatchPost(HttpServletRequest request, HttpServletResponse response, String path)
            throws ServletException, IOException {
        switch (path) {
            case "/customer/register" -> registerCustomer(request, response);
            case "/customer/login" -> loginCustomer(request, response);
            case "/customer/logout" -> logout(request, response, PrincipalType.CUSTOMER, "/customer/login");
            case "/customer/cards/associate" -> associateCustomerCard(request, response);
            case "/admin/login" -> loginAdmin(request, response);
            case "/admin/logout" -> logout(request, response, PrincipalType.ADMIN, "/admin/login");
            case "/admin/accounts" -> postAdminAccount(request, response);
            case "/admin/fare-data/drafts" -> postAdminFareDataDraft(request, response);
            case "/admin/configuration/export" -> postAdminConfigurationExport(request, response);
            case "/admin/configuration/import" -> postAdminConfigurationImport(request, response);
            case "/admin/travelcards" -> postAdminTravelcard(request, response);
            case "/admin/concessions" -> postAdminConcession(request, response);
            case "/admin/bus-routes" -> postAdminBusRoute(request, response);
            case "/admin/tram-stops" -> postAdminTramStop(request, response);
            case "/admin/devices" -> postAdminDevice(request, response);
            case "/admin/gateline-linkages" -> postAdminGatelineLinkage(request, response);
            case "/admin/gateline-linkages/settings" -> postAdminGatelineSettings(request, response, path);
            default -> {
                if (path.startsWith("/customer/cards/")) {
                    customerCardPost(request, response, path);
                } else if (path.startsWith("/admin/travelcards/")) {
                    adminTravelcardPost(request, response, path);
                } else if (path.startsWith("/admin/concessions/")) {
                    adminConcessionPost(request, response, path);
                } else if (path.startsWith("/admin/bus-routes/")) {
                    adminBusRoutePost(request, response, path);
                } else if (path.startsWith("/admin/tram-stops/")) {
                    adminTramStopPost(request, response, path);
                } else if (path.startsWith("/admin/devices/")) {
                    adminDevicePost(request, response, path);
                } else if (path.startsWith("/admin/accounts/")) {
                    adminAccountPost(request, response, path);
                } else if (path.startsWith("/admin/fare-data/")) {
                    adminFareDataPost(request, response, path);
                } else if (path.startsWith("/admin/cards/")) {
                    adminCardPost(request, response, path);
                } else if (path.startsWith("/admin/gateline-linkages/")) {
                    adminGatelineLinkagePost(request, response, path);
                } else {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                }
            }
        }
    }

    private void registerCustomer(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String username = param(request, "username");
        String password = param(request, "password");
        String passwordConfirmation = param(request, "passwordConfirmation");
        String passwordMessage = registrationPasswordMessage(password, passwordConfirmation);
        if (!passwordMessage.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            customerRegistration(response, username, List.of(
                    AdminValidationMessage.error("password", "Does not match the confirmation."),
                    AdminValidationMessage.error("passwordConfirmation", "Does not match the password.")
            ));
            return;
        }
        try {
            WebCustomerAccount account = services.authService().registerCustomer(
                    username,
                    password,
                    Instant.now()
            );
            WebSession session = services.sessionService().create(PrincipalType.CUSTOMER, account.customerId(), Instant.now());
            setSessionCookie(response, session.sessionId());
            redirect(request, response, "/customer");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            customerRegistration(response, username, List.of(
                    AdminValidationMessage.error("username", exception.getMessage())
            ));
        }
    }

    private void customerRegistration(
            HttpServletResponse response,
            String username,
            List<AdminValidationMessage> messages
    ) throws IOException {
        String[] fields = {"username", "password", "passwordConfirmation"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "customer-register", fields);
        Map<String, String> trustedValues = new LinkedHashMap<>(trustedWithFieldErrors(Map.of(), errors, fields));
        trustedValues.put("usernameAttributes", errors.attributesFor("username", "username-help"));
        trustedValues.put("passwordAttributes", errors.attributesFor("password", "password-help"));
        renderHtml(response, "customer-register.html", Map.of(
                "message", "",
                "username", username
        ), Map.copyOf(trustedValues));
    }

    static String registrationPasswordMessage(String password, String confirmation) {
        return password != null && password.equals(confirmation) ? "" : "Passwords do not match.";
    }

    private void loginCustomer(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<WebCustomerAccount> account = services.authService().loginCustomer(
                param(request, "username"),
                param(request, "password")
        );
        if (account.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            render(response, "customer-login.html", Map.of("message", "The username or password is not recognised."));
            return;
        }
        WebSession session = services.sessionService().create(PrincipalType.CUSTOMER, account.get().customerId(), Instant.now());
        setSessionCookie(response, session.sessionId());
        redirect(request, response, "/customer");
    }

    private void loginAdmin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<WebAdminAccount> account = services.authService().loginAdmin(
                param(request, "username"),
                param(request, "password")
        );
        if (account.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            adminLogin(request, response, "The admin username or password is not recognised.");
            return;
        }
        WebSession session = services.sessionService().create(PrincipalType.ADMIN, account.get().adminId(), Instant.now());
        setSessionCookie(response, session.sessionId());
        redirect(request, response, "/admin");
    }

    private void fareFinderHome(HttpServletResponse response, String message) throws IOException {
        render(response, "fare-finder.html", Map.of("message", message));
    }

    private void singleFareFinder(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        LocalDate queryDate = LocalDate.now(RailwayClock.LONDON);
        PublicFareFinderInputService.Inputs inputs = services.publicFareFinderInputService().inputs(queryDate);
        String result = "";
        if (request.getQueryString() != null) {
            try {
                PublicSingleFareResult queryResult = services.publicSingleFareFinderService().querySingleFare(
                        inputs.requireStation(identifierParam(request, "origin"), "origin"),
                        inputs.requireStation(identifierParam(request, "destination"), "destination"),
                        queryDate,
                        inputs.requireDiscount(identifierParam(request, "discount"))
                );
                result = singleFarePassengerResultsFragment(queryResult);
            } catch (IllegalArgumentException exception) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                message = exception.getMessage();
            }
        }
        renderHtml(response, "fare-finder-single.html", Map.of(
                "message", message
        ), Map.of(
                "originOptions", publicFareFinderOptionsFragment(
                        inputs.stationOptions(), identifierParam(request, "origin"), "Select an origin station",
                        "No stations are currently available"
                ),
                "destinationOptions", publicFareFinderOptionsFragment(
                        inputs.stationOptions(), identifierParam(request, "destination"), "Select a destination station",
                        "No stations are currently available"
                ),
                "discountOptions", publicFareFinderOptionsFragment(
                        inputs.discountOptions(), discountText(request), null,
                        "No passenger types are currently available"
                ),
                "results", result
        ));
    }

    private void capsAndTravelcards(HttpServletRequest request, HttpServletResponse response) throws IOException {
        LocalDate date = LocalDate.now(RailwayClock.LONDON);
        var inputs = services.publicFareFinderInputService().inputs(date);
        List<TravelcardProductConfiguration> products = services.customerBackOfficeService().availableTravelcardProducts();
        String message = "";
        String caps = "";
        String matchingProducts = "";
        String lowZone = defaultValue(param(request, "lowZone"), "1");
        String highZone = defaultValue(param(request, "highZone"), "2");
        if (request.getQueryString() != null) {
            try {
                var selection = PublicCapQueryInput.parse("RAIL", request.getParameter("lowZone"),
                        request.getParameter("highZone"), null);
                DiscountEntitlement passenger = inputs.requireDiscount(identifierParam(request, "discount"));
                ZoneSet zones = selection.zoneConfiguration().orElseThrow().zones();
                caps = datedRailCapsFragment(services.publicFarePrices().railCaps(date, passenger, zones), date, zones);
                matchingProducts = matchingTravelcardProductsFragment(products, zones);
            } catch (IllegalArgumentException exception) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                message = exception.getMessage();
            }
        }
        renderHtml(response, "fare-finder-caps-and-travelcards.html", Map.of("message", message), Map.of(
                "lowZoneOptions", publicZoneOptionsFragment(lowZone),
                "highZoneOptions", publicZoneOptionsFragment(highZone),
                "discountOptions", publicFareFinderOptionsFragment(
                        inputs.discountOptions(), discountText(request), null, "No passenger types are currently available"),
                "capResults", caps,
                "travelcardResults", matchingProducts,
                "allProducts", publicTravelcardProductsFragment(products)
        ));
    }

    private void busAndTramFares(HttpServletResponse response) throws IOException {
        LocalDate date = LocalDate.now(RailwayClock.LONDON);
        var passengers = services.publicFareFinderInputService().inputs(date).discountOptions();
        PublicFarePrices.SurfacePrices prices = services.publicFarePrices().surfacePrices(date);
        String hopper = prices.hopperWindow()
                .map(window -> window.isZero() ? "There is no Hopper time allowance for these fares."
                        : "Further bus and tram journeys are free within " + hopperDuration(window)
                        + " of the last charged bus or tram journey.")
                .orElse("No Hopper allowance is currently published.");
        renderHtml(response, "fare-finder-bus-and-tram.html", Map.of(
                "date", UkDateDisplay.date(date),
                "hopper", hopper
        ), Map.of("prices", surfacePricesFragment(prices, passengers)));
    }

    private void logout(
            HttpServletRequest request,
            HttpServletResponse response,
            PrincipalType principalType,
            String target
    ) throws IOException {
        Optional<WebSession> session = session(request, principalType);
        if (session.isEmpty() || !csrfValid(request, session.get())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        services.sessionService().delete(session.get().sessionId());
        clearSessionCookie(response);
        redirect(request, response, target);
    }

    private void customerHome(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        render(response, "customer-home.html", Map.of(
                "username", context.get().account().username(),
                "csrf", context.get().session().csrfToken()
        ));
    }

    private void customerCards(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        customerCards(request, response, message, "", List.of());
    }

    private void customerCards(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            String cardNumber,
            List<AdminValidationMessage> messages
    ) throws IOException {
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        List<CardNumber> cards = services.customerBackOfficeService().associatedCards(context.get().account().customerId());
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(
                messages,
                "customer-card-association",
                "cardNumber"
        );
        renderHtml(response, "customer-cards.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "cardNumber", cardNumber
        ), trustedWithFieldErrors(Map.of(
                "cards", cardsFragment(cards)
        ), errors, "cardNumber"));
    }

    private void associateCustomerCard(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String cardNumber = identifierParam(request, "cardNumber");
        try {
            services.customerBackOfficeService().associateCard(
                    context.get().account().customerId(),
                    cardNumber
            );
            redirect(request, response, "/customer/cards");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            customerCards(request, response, "", cardNumber, List.of(
                    AdminValidationMessage.error("cardNumber", exception.getMessage())
            ));
        }
    }

    private void customerCardGet(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (cardNumber(path).isPresent()) {
            customerCardSummary(request, response, path, customerQueueMessage(param(request, "queued")));
            return;
        }
        if (path.endsWith("/history")) {
            customerHistory(request, response, path.substring(0, path.length() - "/history".length()));
            return;
        }
        if (path.endsWith("/top-up")) {
            customerTopUp(request, response, path.substring(0, path.length() - "/top-up".length()), "");
            return;
        }
        if (path.endsWith("/travelcards")) {
            customerTravelcards(request, response, path.substring(0, path.length() - "/travelcards".length()), "");
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void customerCardPost(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (path.endsWith("/top-up")) {
            postCustomerTopUp(request, response, path.substring(0, path.length() - "/top-up".length()));
            return;
        }
        if (path.endsWith("/travelcards")) {
            postCustomerTravelcard(request, response, path.substring(0, path.length() - "/travelcards".length()));
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void customerCardSummary(
            HttpServletRequest request,
            HttpServletResponse response,
            String cardPath,
            String message
    ) throws IOException {
        Optional<CardNumber> cardNumber = cardNumber(cardPath);
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        try {
            CustomerCardSummary summary = services.customerBackOfficeService().summary(
                    context.get().account().customerId(),
                    cardNumber.get(),
                    Instant.now()
            );
            renderHtml(response, "customer-card.html", Map.of(
                    "cardNumber", AdminIdentifierList.label(cardNumber.get().value()),
                    "cardUrlPart", urlPart(cardNumber.get().value()),
                    "message", message,
                    "balance", PomMoneyFormatter.pounds(summary.cardState().balance()),
                    "status", summary.cardState().terminated() ? "Terminated" : "Active",
                    "concession", concession(summary.cardState().concessionEntitlement())
            ), Map.of(
                    "travelcards", travelcardsFragment(summary.cardState().travelcards()),
                    "pendingFul", pendingFulFragment(summary.pendingFulInstructions(), false),
                    "failedFul", failedFulFragment(summary.failedFulInstructions(), false)
            ));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, exception.getMessage());
        }
    }

    private void customerTopUp(
            HttpServletRequest request,
            HttpServletResponse response,
            String cardPath,
            String message
    ) throws IOException {
        Optional<CardNumber> cardNumber = cardNumber(cardPath);
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        try {
            services.customerBackOfficeService().summary(context.get().account().customerId(), cardNumber.get(), Instant.now());
            renderHtml(response, "customer-top-up.html", Map.of(
                    "cardNumber", AdminIdentifierList.label(cardNumber.get().value()),
                    "cardUrlPart", urlPart(cardNumber.get().value()),
                    "csrf", context.get().session().csrfToken(),
                    "message", message
            ), Map.of(
                    "topUpOptions", topUpOptionsFragment()
            ));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, exception.getMessage());
        }
    }

    private void postCustomerTopUp(HttpServletRequest request, HttpServletResponse response, String cardPath) throws IOException {
        Optional<CardNumber> cardNumber = cardNumber(cardPath);
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            Money amount = Money.ofPence(Long.parseLong(param(request, "amountPence")));
            services.customerBackOfficeService().enqueueTopUp(
                    context.get().account().customerId(),
                    cardNumber.get(),
                    amount,
                    Instant.now()
            );
            redirect(request, response, "/customer/cards/" + urlPart(cardNumber.get().value()) + "?queued=top-up");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            customerTopUp(request, response, cardPath, exception.getMessage());
        }
    }

    private void customerTravelcards(
            HttpServletRequest request,
            HttpServletResponse response,
            String cardPath,
            String message
    ) throws IOException {
        Optional<CardNumber> cardNumber = cardNumber(cardPath);
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        try {
            services.customerBackOfficeService().summary(context.get().account().customerId(), cardNumber.get(), Instant.now());
            String submittedStartDate = param(request, "startDate");
            renderHtml(response, "customer-travelcards.html", Map.of(
                    "cardNumber", AdminIdentifierList.label(cardNumber.get().value()),
                    "cardUrlPart", urlPart(cardNumber.get().value()),
                    "csrf", context.get().session().csrfToken(),
                    "message", message,
                    "startDate", submittedStartDate.isBlank()
                            ? LocalDate.now(RailwayClock.LONDON).toString()
                            : submittedStartDate
            ), Map.of(
                    "productOptions", travelcardProductOptionsFragment(identifierParam(request, "productId"))
            ));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, exception.getMessage());
        }
    }

    private void postCustomerTravelcard(HttpServletRequest request, HttpServletResponse response, String cardPath) throws IOException {
        Optional<CardNumber> cardNumber = cardNumber(cardPath);
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            LocalDate startDate;
            try {
                startDate = LocalDate.parse(param(request, "startDate"));
            } catch (DateTimeParseException exception) {
                throw new IllegalArgumentException("Start date is invalid.");
            }
            services.customerBackOfficeService().enqueueTravelcard(
                    context.get().account().customerId(),
                    cardNumber.get(),
                    identifierParam(request, "productId"),
                    startDate,
                    Instant.now()
            );
            redirect(request, response, "/customer/cards/" + urlPart(cardNumber.get().value()) + "?queued=travelcard");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            customerTravelcards(request, response, cardPath, exception.getMessage());
        }
    }

    private void customerHistory(HttpServletRequest request, HttpServletResponse response, String cardPath) throws IOException {
        Optional<CardNumber> cardNumber = cardNumber(cardPath);
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<CustomerContext> context = customerContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Instant historyNow = Instant.now();
        Optional<String> selectedPeriod = Optional.ofNullable(request.getParameter("period"))
                .filter(period -> period.equals("recent") || period.startsWith("week-"))
                .or(() -> Optional.of("recent"));
        boolean customSubmitted = "custom".equals(request.getParameter("period"))
                && request.getParameter("from") != null && request.getParameter("until") != null;
        try {
            BackOfficeHistoryView history = services.customerBackOfficeService().history(
                    context.get().account().customerId(),
                    cardNumber.get(),
                    selectedPeriod,
                    historyNow
            );
            if (history.selectedPeriod().periodId().equals("eight-weeks")) {
                history = services.customerBackOfficeService().history(context.get().account().customerId(),
                        cardNumber.get(), Optional.of("recent"), historyNow);
            }
            String message = "";
            if ("custom".equals(request.getParameter("period"))) {
                try {
                    history = services.customerBackOfficeService().history(
                            context.get().account().customerId(), cardNumber.get(), Optional.of("custom"),
                            Optional.of(LocalDate.parse(param(request, "from"))),
                            Optional.of(LocalDate.parse(param(request, "until"))), historyNow);
                } catch (java.time.format.DateTimeParseException exception) {
                    message = "Choose valid start and end dates.";
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                } catch (IllegalArgumentException exception) {
                    message = exception.getMessage();
                    response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                }
            }
            BackOfficeHistoryPeriod available = history.periods().stream()
                    .filter(period -> period.periodId().equals("eight-weeks")).findFirst().orElseThrow();
            renderHtml(response, "customer-history.html", Map.of(
                    "cardNumber", AdminIdentifierList.label(cardNumber.get().value()),
                    "cardUrlPart", urlPart(cardNumber.get().value()),
                    "message", message,
                    "fromDate", request.getParameter("from") == null
                            ? historyDate(history.selectedPeriod().startInclusive()) : param(request, "from"),
                    "untilDate", request.getParameter("until") == null
                            ? historyDate(history.selectedPeriod().endExclusive().minusNanos(1)) : param(request, "until"),
                    "minDate", historyDate(available.startInclusive()),
                    "maxDate", historyDate(available.endExclusive().minusNanos(1))
            ), Map.of(
                    "periodOptions", customerPeriodOptionsFragment(history, customSubmitted),
                    "historyRows", message.isEmpty() ? historyRowsFragment(history) : ""
            ));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, exception.getMessage());
        }
    }

    private void adminLogin(HttpServletRequest request, HttpServletResponse response, String message) throws IOException {
        String bootstrap = services.authService().hasAnyAdmin()
                ? ""
                : "No admin account exists. Create one with /ukticketing web-admin add <username> <password>.";
        render(response, "admin-login.html", Map.of(
                "message", message,
                "bootstrap", bootstrap
        ));
    }

    private void adminHome(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        render(response, "admin-home.html", Map.of(
                "username", context.get().account().username(),
                "csrf", context.get().session().csrfToken()
        ));
    }

    private void adminAccounts(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminAccounts(request, response, message, List.of());
    }

    private void adminAccounts(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        renderHtml(response, "admin-accounts.html", Map.of(
                "message", message
        ), Map.of(
                "accounts", adminAccountsFragment(services.adminAccountManagementService()
                        .adminAccounts(context.get().account().adminId())),
                "defects", adminDefectsFragment(messages)
        ));
    }

    private void adminAccountNew(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String[] fields = {"username", "password"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "admin-account-new", fields);
        renderHtml(response, "admin-account-new.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "username", formValues.value("username")
        ), trustedWithFieldErrors(Map.of(), errors, fields));
    }

    private void postAdminAccount(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String username = param(request, "username");
        String password = param(request, "password");
        AdminFormValues formValues = AdminFormValues.submittedBuilder().value("username", username).build();
        var errors = services.adminAccountManagementService().checkNewAccount(username, password);
        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminAccountNew(request, response, "", errors, formValues);
            return;
        }
        try {
            WebAdminAccount account = services.adminAccountManagementService()
                    .createAdminAccount(username, password, Instant.now());
            redirect(request, response, "/admin/accounts/" + urlPart(account.adminId().toString()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminAccountNew(request, response, "", List.of(adminAccountValidationError(exception)), formValues);
        }
    }

    private void adminAccountGet(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (path.endsWith("/disable")) {
            adminAccountDisableGet(request, response, path);
            return;
        }
        if (path.endsWith("/enable")) {
            adminAccountEnableGet(request, response, path);
            return;
        }
        Optional<String> adminId = pathId(path, "/admin/accounts/", "");
        if (adminId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<AdminAccountSummary> account = accountOrNotFound(response, adminId.get(), context.get());
        if (account.isEmpty()) {
            return;
        }
        renderAdminAccountDetail(response, context.get(), account.get(), "", List.of());
    }

    private void adminAccountPost(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (path.endsWith("/credentials")) {
            postAdminAccountCredentials(request, response, path);
            return;
        }
        if (path.endsWith("/disable")) {
            postAdminAccountDisable(request, response, path);
            return;
        }
        if (path.endsWith("/enable")) {
            postAdminAccountEnable(request, response, path);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void postAdminAccountCredentials(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> adminId = pathId(path, "/admin/accounts/", "/credentials");
        if (adminId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminAccountSummary> account = accountOrNotFound(response, adminId.get(), context.get());
        if (account.isEmpty()) {
            return;
        }
        String password = param(request, "password");
        if (password.isBlank()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminAccountDetail(response, context.get(), account.get(), "",
                    List.of(AdminValidationMessage.error("password", "New password is required.")));
            return;
        }
        try {
            services.adminAccountManagementService().resetCredentials(adminId.get(), password);
            redirect(request, response, "/admin/accounts/" + urlPart(adminId.get()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminAccountDetail(response, context.get(), account.get(), "", List.of(adminAccountValidationError(exception)));
        }
    }

    private void adminAccountDisableGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> adminId = pathId(path, "/admin/accounts/", "/disable");
        if (adminId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<AdminAccountSummary> account = accountOrNotFound(response, adminId.get(), context.get());
        if (account.isEmpty()) {
            return;
        }
        if (account.get().current()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminAccountDetail(response, context.get(), account.get(), "", List.of(AdminValidationMessage.error(
                    "disable",
                    "The currently authenticated administrator account cannot be disabled."
            )));
            return;
        }
        renderAdminActionConfirmation(
                response,
                context.get(),
                "Disable Administrator Account",
                "Administrator account",
                account.get().username(),
                "This prevents sign-in for account " + account.get().adminId() + ".",
                "/admin/accounts/" + urlPart(account.get().adminId().toString()) + "/disable",
                "/admin/accounts/" + urlPart(account.get().adminId().toString()),
                "disable",
                "Disable account",
                "danger",
                "danger-panel",
                ""
        );
    }

    private void adminAccountEnableGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> adminId = pathId(path, "/admin/accounts/", "/enable");
        if (adminId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<AdminAccountSummary> account = accountOrNotFound(response, adminId.get(), context.get());
        if (account.isEmpty()) {
            return;
        }
        renderAdminActionConfirmation(
                response,
                context.get(),
                "Re-enable Administrator Account",
                "Administrator account",
                account.get().username(),
                "This allows sign-in for account " + account.get().adminId() + ".",
                "/admin/accounts/" + urlPart(account.get().adminId().toString()) + "/enable",
                "/admin/accounts/" + urlPart(account.get().adminId().toString()),
                "enable",
                "Re-enable account",
                "",
                "",
                ""
        );
    }

    private void postAdminAccountDisable(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> adminId = pathId(path, "/admin/accounts/", "/disable");
        if (adminId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminAccountSummary> account = accountOrNotFound(response, adminId.get(), context.get());
        if (account.isEmpty()) {
            return;
        }
        if (!actionConfirmed(request, "disable")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminAccountDisableGet(request, response, path);
            return;
        }
        try {
            services.adminAccountManagementService().disableAdminAccount(adminId.get(), context.get().account().adminId());
            redirect(request, response, "/admin/accounts/" + urlPart(adminId.get()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminAccountDetail(response, context.get(), account.get(), "", List.of(adminAccountValidationError(exception)));
        }
    }

    private void postAdminAccountEnable(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> adminId = pathId(path, "/admin/accounts/", "/enable");
        if (adminId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminAccountSummary> account = accountOrNotFound(response, adminId.get(), context.get());
        if (account.isEmpty()) {
            return;
        }
        if (!actionConfirmed(request, "enable")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminAccountEnableGet(request, response, path);
            return;
        }
        try {
            services.adminAccountManagementService().enableAdminAccount(adminId.get());
            redirect(request, response, "/admin/accounts/" + urlPart(adminId.get()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminAccountDetail(response, context.get(), account.get(), "", List.of(adminAccountValidationError(exception)));
        }
    }

    private void renderAdminAccountDetail(
            HttpServletResponse response,
            AdminContext context,
            AdminAccountSummary account,
            String message,
            List<AdminValidationMessage> messages
    ) throws IOException {
        String[] fields = {"password"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "admin-account", fields);
        renderHtml(response, "admin-account.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "adminId", account.adminId().toString(),
                "adminUrlPart", urlPart(account.adminId().toString()),
                "username", account.username(),
                "status", account.disabled() ? "Disabled" : "Active",
                "createdAt", UkDateDisplay.dateTime(account.createdAt())
        ), trustedWithFieldErrors(Map.of(
                "statusAction", adminAccountStatusActionFragment(account)
        ), errors, fields));
    }

    private Optional<AdminAccountSummary> accountOrNotFound(
            HttpServletResponse response,
            String adminId,
            AdminContext context
    ) throws IOException {
        try {
            return Optional.of(services.adminAccountManagementService().account(adminId, context.account().adminId()));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
            return Optional.empty();
        }
    }

    private void adminTravelcards(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminTravelcards(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminTravelcards(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String[] fields = {"productId", "displayName", "zones", "fare", "validityDays", "available"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "travelcard", fields);
        renderHtml(response, "admin-travelcards.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "productId", formValues.value("productId"),
                "displayName", formValues.value("displayName"),
                "zones", formValues.value("zones"),
                "fare", formValues.value("fare"),
                "validityDays", formValues.value("validityDays"),
                "availableChecked", formValues.checkedAttribute("available", true)
        ), trustedWithFieldErrors(Map.of(
                "products", adminTravelcardProductsFragment(services.adminBackOfficeService().travelcardProducts())
        ), errors, fields));
    }

    private void adminFareData(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminFareData(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminFareData(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        List<AdminFareDataSnapshotSummary> snapshots = services.adminBackOfficeService().fareDataSnapshots(Instant.now());
        String[] fields = {"displayName", "baseSnapshotId"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "fare-data-draft", fields);
        renderHtml(response, "admin-fare-data.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "displayName", formValues.value("displayName")
        ), trustedWithFieldErrors(Map.of(
                "snapshots", adminFareDataSnapshotsFragment(snapshots),
                "drafts", adminFareDataDraftsFragment(services.adminFareDataDraftService().draftSummaries()),
                "snapshotOptions", adminFareDataSnapshotOptionsFragment(
                        snapshots, formValues.value("baseSnapshotId")
                )
        ), errors, fields));
    }

    private void postAdminFareDataDraft(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = AdminFormValues.submittedBuilder()
                .value("displayName", param(request, "displayName"))
                .value("baseSnapshotId", identifierParam(request, "baseSnapshotId"))
                .build();
        try {
            String baseSnapshotId = identifierParam(request, "baseSnapshotId");
            AdminFareDataDraft draft = BLANK_FARE_DATA_BASE.equals(baseSnapshotId)
                    ? services.adminFareDataDraftService().createBlankDraft(param(request, "displayName"), Instant.now())
                    : services.adminFareDataDraftService().createDraftFromSnapshot(
                            baseSnapshotId,
                            param(request, "displayName"),
                            Instant.now()
                    );
            redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draft.draftId()));
        } catch (IllegalArgumentException | SnapshotValidationException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminFareData(
                    request,
                    response,
                    "",
                    List.of(AdminValidationMessage.error("baseSnapshotId", exception.getMessage())),
                    formValues
            );
        }
    }

    private void adminConfigurationExportConfirmation(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        renderExportConfirmation(response, context.get(), message, services.adminConfigurationBundleService().exportOmissions());
    }

    private void renderExportConfirmation(
            HttpServletResponse response, AdminContext context, String message, List<OmittedInterchange> omitted
    ) throws IOException {
        renderHtml(response, "admin-configuration-export-confirm.html", Map.of(
                "csrf", context.session().csrfToken(),
                "omissionCheck", omissionCheck(omitted),
                "message", message
        ), Map.of("omissionNotice", omissionNotice(omitted)));
    }

    private static String omissionCheck(List<OmittedInterchange> omitted) {
        if (omitted.isEmpty()) {
            return "";
        }
        try {
            byte[] bytes = new com.google.gson.Gson().toJson(omitted).getBytes(StandardCharsets.UTF_8);
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static String omissionNotice(List<OmittedInterchange> omitted) {
        if (omitted.isEmpty()) {
            return "";
        }
        StringBuilder notice = new StringBuilder("""
                <section class="panel danger-panel export-omissions">
                <h2>Interchanges omitted from this download</h2>
                <p>These links cannot match a journey because they have no gateline devices.
                They remain in the saved world. Restoring this download will leave them out.</p><ul>
                """);
        for (var link : omitted) {
            notice.append("<li>Link <strong>").append(HtmlTemplateRenderer.escape(link.id()))
                    .append("</strong> at ").append(HtmlTemplateRenderer.escape(link.station()))
                    .append(" in snapshot ").append(HtmlTemplateRenderer.escape(link.snapshot())).append("</li>");
        }
        return notice.append("""
                </ul><p>To repair a link, follow “Check interchanges when upgrading from alpha.1” in the
                <a href="/manual/#surface-admin-fare-data">Fare data guide</a>.</p></section>
                """).toString();
    }

    private void postAdminConfigurationExport(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String reviewed = param(request, "omissionCheck");
        String changed = "The list of omitted interchanges has changed. Review the export and confirm again.";
        if (!actionConfirmed(request, "export")) {
            List<OmittedInterchange> omitted = services.adminConfigurationBundleService().exportOmissions();
            String message = "Confirm export to download the full configuration bundle.";
            if (!omissionCheck(omitted).equals(reviewed)) {
                message += " " + changed;
            }
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderExportConfirmation(response, context.get(), message, omitted);
            return;
        }
        Optional<String> export = services.adminConfigurationBundleService().exportBundle(
                Instant.now(), omitted -> omissionCheck(omitted).equals(reviewed));
        if (export.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_CONFLICT);
            adminConfigurationExportConfirmation(request, response, changed);
            return;
        }
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"uk-ticketing-configuration-bundle.json\"");
        response.getWriter().write(export.orElseThrow());
    }

    private void adminConfigurationImport(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String[] fields = {"bundleJson"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "configuration-import", fields);
        renderHtml(response, "admin-configuration-import.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "contextPath", request.getContextPath(),
                "message", message,
                "bundleJson", formValues.value("bundleJson")
        ), trustedWithFieldErrors(Map.of(), errors, fields));
    }

    private void postAdminConfigurationImport(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if ("confirm".equals(param(request, "action"))) {
            AdminSubmissionResult<AdminConfigurationBundleApplyResult> result;
            try {
                result = services.adminConfigurationBundleService().applyImport(
                        param(request, "token"),
                        context.get().account().adminId(),
                        Instant.now()
                );
            } catch (IllegalStateException | SnapshotValidationException failure) {
                if (!(failure.getCause() instanceof IOException)) {
                    throw failure;
                }
                LOGGER.log(System.Logger.Level.WARNING, "Storage failure during configuration import", failure);
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                render(response, "admin-configuration-import-interrupted.html",
                        Map.of("contextPath", request.getContextPath()));
                return;
            }
            if (!result.accepted()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                adminConfigurationImport(request, response, "", result.messages(), result.preservedFormValues());
                return;
            }
            adminFareData(request, response, "Configuration import applied.");
            return;
        }

        boolean embedded = "embedded".equals(param(request, "previewResponse"));
        String bundleJson = param(request, "bundleJson");
        if (configurationImportFormTooLarge(request, bundleJson)) {
            renderRejectedConfigurationPreview(
                    request, response, embedded,
                    List.of(AdminValidationMessage.error(
                            "bundleJson",
                            "Configuration bundle submission exceeds the 4 MiB import limit. Reduce the document and resubmit."
                    )),
                    embedded ? AdminFormValues.empty()
                            : services.adminConfigurationBundleService().preservedImportFormValues(bundleJson)
            );
            return;
        }
        AdminSubmissionResult<AdminConfigurationBundleImportPreview> result = services.adminConfigurationBundleService().previewImport(
                bundleJson,
                context.get().account().adminId(),
                Instant.now()
        );
        if (!result.accepted()) {
            renderRejectedConfigurationPreview(
                    request, response, embedded, result.messages(), result.preservedFormValues()
            );
            return;
        }
        renderHtml(response, "admin-configuration-import-confirm.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "contextPath", request.getContextPath(),
                "confirmTarget", embedded ? "_top" : "_self",
                "token", result.value().orElseThrow().token()
        ), Map.of(
                "changes", adminBundleChangesFragment(result.value().orElseThrow().changes())
        ));
    }

    private void renderRejectedConfigurationPreview(
            HttpServletRequest request,
            HttpServletResponse response,
            boolean embedded,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        if (embedded) {
            AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, Map.of());
            renderHtml(response, "admin-configuration-import-rejected.html",
                    Map.of("contextPath", request.getContextPath()),
                    Map.of("defects", errors.summaryFragment()));
            return;
        }
        // Every document path is corrected in the same textarea. Retain the path in the linked message.
        List<AdminValidationMessage> editorErrors = messages.stream()
                .map(error -> error.path().equals("bundleJson") ? error : new AdminValidationMessage(
                        "bundleJson", error.severity(), error.path() + " — " + error.message(), Optional.empty()))
                .toList();
        adminConfigurationImport(request, response, "", editorErrors, formValues);
    }

    private static boolean configurationImportFormTooLarge(
            HttpServletRequest request,
            String bundleJson
    ) {
        long contentLength = request.getContentLengthLong();
        return contentLength > WebTicketingServer.MAX_CONFIGURATION_IMPORT_FORM_SIZE_BYTES
                || bundleJson.getBytes(StandardCharsets.UTF_8).length
                > WebTicketingServer.MAX_CONFIGURATION_IMPORT_FORM_SIZE_BYTES;
    }

    // Looking up a session can renew or remove it. Match the GET route before doing either.
    private static boolean isFareDataGet(String path) {
        if (pathId(path, "/admin/fare-data/", "/route-catalogue.json").isPresent()
                || pathId(path, "/admin/fare-data/snapshots/", "/withdraw").isPresent()) {
            return true;
        }
        String prefix = "/admin/fare-data/drafts/";
        if (!path.startsWith(prefix)) {
            return false;
        }
        String[] parts = path.substring(prefix.length()).split("/", -1);
        if (parts.length == 1) {
            return pathId(path, prefix, "").isPresent();
        }
        Optional<DraftRouteEvidenceEditorPath> evidence = draftRouteEvidenceEditorPath(path);
        if (evidence.isPresent()) {
            DraftRouteEvidenceEditorPath editor = evidence.get();
            return editor.tail().isEmpty()
                    || routeEvidenceGroupPath(editor, "").isPresent()
                    || routeEvidenceRequirementPath(editor, "").isPresent()
                    || isEvidenceDeletion(editor);
        }
        // Web Routes §3(9)–(11). A collection, an editor and a deletion can allow different methods.
        boolean collection = parts.length == 2;
        boolean deletion = parts.length == 4 && parts[3].equals("delete");
        if (!collection && !deletion && parts.length != 3) {
            return false;
        }
        boolean supported = switch (parts[1]) {
            case "stations", "station-groups", "network-nodes", "osi-links", "fare-scales",
                    "fare-table", "station-pair-fares", "route-descriptions", "route-candidates",
                    "route-pricing", "cap-levels", "entry-charges", "no-entry-exit-charges", "surface-fares" -> true;
            case "preview", "mjt-policy", "route-generation-policy", "network-links", "cap-identities" -> collection;
            case "fare-scale-rules" -> !collection;
            case "public-holidays", "mjt-overrides", "mjt-extra-chunks" -> collection || deletion;
            default -> false;
        };
        if (!supported) {
            return false;
        }
        if (collection) {
            return pathId(path, prefix, "/" + parts[1]).isPresent();
        }
        return draftEditorItemPath(path, "/" + parts[1] + "/", deletion ? "/delete" : "").isPresent();
    }

    private static boolean isEvidenceDeletion(DraftRouteEvidenceEditorPath editor) {
        return routeEvidenceGroupPath(editor, "/delete").isPresent()
                || routeEvidenceRequirementPath(editor, "/delete").isPresent();
    }

    private void adminFareDataGet(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        if (!isFareDataGet(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<String> capIdentitiesDraftId = pathId(path, "/admin/fare-data/drafts/", "/cap-identities");
        if (capIdentitiesDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(capIdentitiesDraftId.get());
            if (draft.isEmpty()) { response.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
            renderAdminFareDataDraftCapIdentities(response, context.get(), draft.get(), List.of(), AdminFormValues.empty());
            return;
        }
        Optional<String> networkLinksDraftId = pathId(path, "/admin/fare-data/drafts/", "/network-links");
        if (networkLinksDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(networkLinksDraftId.get());
            if (draft.isEmpty()) { response.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
            renderAdminFareDataDraftNetworkLinks(response, context.get(), draft.get(), List.of(), AdminFormValues.empty());
            return;
        }
        Optional<String> previewDraftId = pathId(path, "/admin/fare-data/drafts/", "/preview");
        if (previewDraftId.isPresent()) {
            renderAdminFareDataDraftPreview(request, response, context.get(), previewDraftId.get());
            return;
        }
        Optional<DraftRouteEvidenceEditorPath> routeEvidencePath = draftRouteEvidenceEditorPath(path);
        if (routeEvidencePath.isPresent()) {
            adminFareDataDraftRouteEvidenceGet(response, context.get(), routeEvidencePath.get());
            return;
        }
        Optional<DraftRoutePricingPath> deleteRoutePricingPath = draftRoutePricingPath(path, "/delete");
        if (deleteRoutePricingPath.isPresent()) {
            adminFareDataDraftRoutePricingDeleteGet(response, context.get(), deleteRoutePricingPath.get());
            return;
        }
        Optional<DraftRoutePricingPath> editRoutePricingPath = draftRoutePricingPath(path, "");
        if (editRoutePricingPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService()
                    .draft(editRoutePricingPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftRoutePricing> row = services.adminFareDataDraftService()
                    .draftRoutePricing(editRoutePricingPath.get().draftId(), editRoutePricingPath.get().rowKey());
            if (row.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRoutePricing(
                    response, context.get(), draft.get(), "", List.of(), routePricingFormValues(row.get())
            );
            return;
        }
        Optional<String> routePricingDraftId = draftRoutePricingPath(path);
        if (routePricingDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(routePricingDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRoutePricing(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftRouteCandidatePath> deleteRouteCandidatePath = draftRouteCandidatePath(path, "/delete");
        if (deleteRouteCandidatePath.isPresent()) {
            adminFareDataDraftRouteCandidateDeleteGet(response, context.get(), deleteRouteCandidatePath.get());
            return;
        }
        Optional<DraftRouteCandidatePath> editRouteCandidatePath = draftRouteCandidatePath(path, "");
        if (editRouteCandidatePath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editRouteCandidatePath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftRouteCandidate> candidate = services.adminFareDataDraftService()
                    .draftRouteCandidate(editRouteCandidatePath.get().draftId(), editRouteCandidatePath.get().candidateId());
            if (candidate.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteCandidates(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    routeCandidateFormValues(candidate.get())
            );
            return;
        }
        Optional<String> routeCandidatesDraftId = draftRouteCandidatesPath(path);
        if (routeCandidatesDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(routeCandidatesDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteCandidates(response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        Optional<DraftRouteDescriptionPath> deleteRouteDescriptionPath = draftRouteDescriptionPath(path, "/delete");
        if (deleteRouteDescriptionPath.isPresent()) {
            adminFareDataDraftRouteDescriptionDeleteGet(response, context.get(), deleteRouteDescriptionPath.get());
            return;
        }
        Optional<DraftRouteDescriptionPath> editRouteDescriptionPath = draftRouteDescriptionPath(path, "");
        if (editRouteDescriptionPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editRouteDescriptionPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftRouteDescription> route = services.adminFareDataDraftService()
                    .draftRouteDescription(editRouteDescriptionPath.get().draftId(), editRouteDescriptionPath.get().routeId());
            if (route.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteDescriptions(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    routeDescriptionFormValues(route.get())
            );
            return;
        }
        Optional<String> routeDescriptionsDraftId = draftRouteDescriptionsPath(path);
        if (routeDescriptionsDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(routeDescriptionsDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteDescriptions(response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        for (StationChargeEditor editor : StationChargeEditor.values()) {
            Optional<DraftStationChargePath> deleteChargePath = draftStationChargePath(path, editor, "/delete");
            if (deleteChargePath.isPresent()) {
                adminFareDataDraftStationChargeDeleteGet(response, context.get(), deleteChargePath.get(), editor);
                return;
            }
            Optional<DraftStationChargePath> editChargePath = draftStationChargePath(path, editor, "");
            if (editChargePath.isPresent()) {
                adminFareDataDraftStationChargeEditGet(response, context.get(), editChargePath.get(), editor);
                return;
            }
            Optional<String> stationChargesDraftId = draftStationChargesPath(path, editor);
            if (stationChargesDraftId.isPresent()) {
                Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(stationChargesDraftId.get());
                if (draft.isEmpty()) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND);
                    return;
                }
                renderAdminFareDataDraftStationCharges(
                        response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty(), editor
                );
                return;
            }
        }
        Optional<DraftBusTramFarePath> deleteBusTramFarePath = draftBusTramFarePath(path, "/delete");
        if (deleteBusTramFarePath.isPresent()) {
            adminFareDataDraftBusTramFareDeleteGet(response, context.get(), deleteBusTramFarePath.get());
            return;
        }
        Optional<DraftBusTramFarePath> editBusTramFarePath = draftBusTramFarePath(path, "");
        if (editBusTramFarePath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService()
                    .draft(editBusTramFarePath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftBusTramFare> fare = services.adminFareDataDraftService()
                    .draftBusTramFare(editBusTramFarePath.get().draftId(), editBusTramFarePath.get().rowKey());
            if (fare.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftSurfaceFares(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    busTramFareFormValues(fare.get()),
                    surfaceFarePolicyFormValues(services.adminFareDataDraftService()
                            .draftSurfaceFarePolicy(draft.get().draftId()))
            );
            return;
        }
        Optional<String> surfaceFaresDraftId = draftSurfaceFaresPath(path);
        if (surfaceFaresDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(surfaceFaresDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftSurfaceFares(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    AdminFormValues.empty(),
                    surfaceFarePolicyFormValues(services.adminFareDataDraftService()
                            .draftSurfaceFarePolicy(draft.get().draftId()))
            );
            return;
        }
        Optional<DraftMjtOverridePath> deleteMjtOverridePath = draftMjtOverridePath(path, "/delete");
        if (deleteMjtOverridePath.isPresent()) {
            adminFareDataDraftMjtOverrideDeleteGet(response, context.get(), deleteMjtOverridePath.get());
            return;
        }
        Optional<String> mjtOverridesDraftId = draftMjtOverridesPath(path);
        if (mjtOverridesDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(mjtOverridesDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftMjtOverrides(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        Optional<DraftMjtExtraChunksPath> deleteMjtExtraChunksPath = draftMjtExtraChunksPath(path, "/delete");
        if (deleteMjtExtraChunksPath.isPresent()) {
            adminFareDataDraftMjtExtraChunksDeleteGet(
                    response, context.get(), deleteMjtExtraChunksPath.get());
            return;
        }
        Optional<String> mjtExtraChunksDraftId = draftMjtExtraChunksPath(path);
        if (mjtExtraChunksDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(mjtExtraChunksDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftMjtExtraChunks(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        Optional<String> mjtPolicyDraftId = draftMjtPolicyPath(path);
        if (mjtPolicyDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(mjtPolicyDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftMjtPolicy(
                    response, context.get(), draft.get(), "", List.of(),
                    mjtPolicyFormValues(services.adminFareDataDraftService().draftMjtPolicy(draft.get().draftId()))
            );
            return;
        }
        Optional<String> routeGenerationPolicyDraftId = draftRouteGenerationPolicyPath(path);
        if (routeGenerationPolicyDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(routeGenerationPolicyDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteGenerationPolicy(
                    response, context.get(), draft.get(), "", List.of(),
                    routeGenerationPolicyFormValues(
                            services.adminFareDataDraftService().draftRouteGenerationPolicy(draft.get().draftId())
                    )
            );
            return;
        }
        Optional<DraftStationPairFarePath> deleteStationPairFarePath = draftStationPairFarePath(path, "/delete");
        if (deleteStationPairFarePath.isPresent()) {
            adminFareDataDraftStationPairFareDeleteGet(response, context.get(), deleteStationPairFarePath.get());
            return;
        }
        Optional<DraftStationPairFarePath> editStationPairFarePath = draftStationPairFarePath(path, "");
        if (editStationPairFarePath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService()
                    .draft(editStationPairFarePath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftStationPairFare> fare = services.adminFareDataDraftService()
                    .draftStationPairFare(editStationPairFarePath.get().draftId(), editStationPairFarePath.get().rowKey());
            if (fare.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftStationPairFares(
                    response, context.get(), draft.get(), "", List.of(), stationPairFareFormValues(fare.get())
            );
            return;
        }
        Optional<String> stationPairFaresDraftId = draftStationPairFaresPath(path);
        if (stationPairFaresDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(stationPairFaresDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftStationPairFares(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftCapLevelPath> deleteCapLevelPath = draftCapLevelPath(path, "/delete");
        if (deleteCapLevelPath.isPresent()) {
            adminFareDataDraftCapLevelDeleteGet(response, context.get(), deleteCapLevelPath.get());
            return;
        }
        Optional<DraftCapLevelPath> editCapLevelPath = draftCapLevelPath(path, "");
        if (editCapLevelPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editCapLevelPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftCapLevel> level = services.adminFareDataDraftService()
                    .draftCapLevel(editCapLevelPath.get().draftId(), editCapLevelPath.get().rowKey());
            if (level.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftCapLevels(
                    response, context.get(), draft.get(), "", List.of(), capLevelFormValues(level.get())
            );
            return;
        }
        Optional<String> capLevelsDraftId = draftCapLevelsPath(path);
        if (capLevelsDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(capLevelsDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftCapLevels(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftPublicHolidayPath> deletePublicHolidayPath = draftPublicHolidayPath(path, "/delete");
        if (deletePublicHolidayPath.isPresent()) {
            adminFareDataDraftPublicHolidayDeleteGet(response, context.get(), deletePublicHolidayPath.get());
            return;
        }
        Optional<DraftOsiLinkPath> deleteOsiLinkPath = draftOsiLinkPath(path, "/delete");
        if (deleteOsiLinkPath.isPresent()) {
            adminFareDataDraftOsiLinkDeleteGet(response, context.get(), deleteOsiLinkPath.get());
            return;
        }
        Optional<DraftOsiLinkPath> editOsiLinkPath = draftOsiLinkPath(path, "");
        if (editOsiLinkPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editOsiLinkPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftOsiLink> link = services.adminFareDataDraftService()
                    .draftOsiLink(editOsiLinkPath.get().draftId(), editOsiLinkPath.get().osiId());
            if (link.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftOsiLinks(
                    response, context.get(), draft.get(), "", List.of(), osiLinkFormValues(link.get())
            );
            return;
        }
        Optional<String> osiLinksDraftId = draftOsiLinksPath(path);
        if (osiLinksDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(osiLinksDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftOsiLinks(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<String> publicHolidaysDraftId = draftPublicHolidaysPath(path);
        if (publicHolidaysDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(publicHolidaysDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftPublicHolidays(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftFareTableEntryPath> deleteFareTableEntryPath = draftFareTableEntryPath(path, "/delete");
        if (deleteFareTableEntryPath.isPresent()) {
            adminFareDataDraftFareTableEntryDeleteGet(response, context.get(), deleteFareTableEntryPath.get());
            return;
        }
        Optional<DraftFareTableEntryPath> editFareTableEntryPath = draftFareTableEntryPath(path, "");
        if (editFareTableEntryPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editFareTableEntryPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftFareTableEntry> entry = services.adminFareDataDraftService()
                    .draftFareTableEntry(editFareTableEntryPath.get().draftId(), editFareTableEntryPath.get().rowKey());
            if (entry.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftFareTable(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    fareTableEntryFormValues(entry.get())
            );
            return;
        }
        Optional<String> fareTableDraftId = draftFareTablePath(path);
        if (fareTableDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(fareTableDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftFareTable(
                    response, context.get(), draft.get(),
                    "1".equals(param(request, "saved")) ? "Fare table entry saved to draft." : "",
                    List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftFareScaleRulePath> deleteFareScaleRulePath = draftFareScaleRulePath(path, "/delete");
        if (deleteFareScaleRulePath.isPresent()) {
            adminFareDataDraftFareScaleRuleDeleteGet(response, context.get(), deleteFareScaleRulePath.get());
            return;
        }
        Optional<DraftFareScaleRulePath> editFareScaleRulePath = draftFareScaleRulePath(path, "");
        if (editFareScaleRulePath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editFareScaleRulePath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftFareScaleRule> rule = services.adminFareDataDraftService()
                    .draftFareScaleRule(editFareScaleRulePath.get().draftId(), editFareScaleRulePath.get().ruleId());
            if (rule.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    AdminFormValues.empty(),
                    fareScaleRuleFormValues(rule.get())
            );
            return;
        }
        Optional<DraftFareScalePath> deleteFareScalePath = draftFareScalePath(path, "/delete");
        if (deleteFareScalePath.isPresent()) {
            adminFareDataDraftFareScaleDeleteGet(response, context.get(), deleteFareScalePath.get());
            return;
        }
        Optional<DraftFareScalePath> editFareScalePath = draftFareScalePath(path, "");
        if (editFareScalePath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editFareScalePath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftFareScale> fareScale = services.adminFareDataDraftService()
                    .draftFareScale(editFareScalePath.get().draftId(), editFareScalePath.get().fareScaleId());
            if (fareScale.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    fareScaleFormValues(fareScale.get()),
                    AdminFormValues.empty()
            );
            return;
        }
        Optional<String> fareScalesDraftId = draftFareScalesPath(path);
        if (fareScalesDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(fareScalesDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    AdminFormValues.empty(),
                    AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftStationGroupPath> deleteStationGroupPath = draftStationGroupPath(path, "/delete");
        if (deleteStationGroupPath.isPresent()) {
            adminFareDataDraftStationGroupDeleteGet(response, context.get(), deleteStationGroupPath.get());
            return;
        }
        Optional<DraftStationGroupPath> editStationGroupPath = draftStationGroupPath(path, "");
        if (editStationGroupPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editStationGroupPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftStationGroup> group = services.adminFareDataDraftService()
                    .draftStationGroup(editStationGroupPath.get().draftId(), editStationGroupPath.get().groupId());
            if (group.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftStationGroups(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    stationGroupFormValues(group.get())
            );
            return;
        }
        Optional<String> stationGroupsDraftId = draftStationGroupsPath(path);
        if (stationGroupsDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(stationGroupsDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftStationGroups(response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        Optional<DraftNetworkNodePath> deleteNetworkNodePath = draftNetworkNodePath(path, "/delete");
        if (deleteNetworkNodePath.isPresent()) {
            adminFareDataDraftNetworkNodeDeleteGet(response, context.get(), deleteNetworkNodePath.get());
            return;
        }
        Optional<DraftNetworkNodePath> editNetworkNodePath = draftNetworkNodePath(path, "");
        if (editNetworkNodePath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editNetworkNodePath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftNetworkNode> node = services.adminFareDataDraftService()
                    .draftNetworkNode(editNetworkNodePath.get().draftId(), editNetworkNodePath.get().nodeId());
            if (node.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftNetworkNodes(
                    response, context.get(), draft.get(), "", List.of(), networkNodeFormValues(node.get())
            );
            return;
        }
        Optional<String> networkNodesDraftId = draftNetworkNodesPath(path);
        if (networkNodesDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(networkNodesDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftNetworkNodes(
                    response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftStationPath> deleteStationPath = draftStationPath(path, "/delete");
        if (deleteStationPath.isPresent()) {
            adminFareDataDraftStationDeleteGet(response, context.get(), deleteStationPath.get());
            return;
        }
        Optional<DraftStationPath> editStationPath = draftStationPath(path, "");
        if (editStationPath.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editStationPath.get().draftId());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            Optional<AdminFareDataDraftStation> station = services.adminFareDataDraftService()
                    .draftStation(editStationPath.get().draftId(), editStationPath.get().stationId());
            if (station.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftStations(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    List.of(),
                    stationFormValues(station.get())
            );
            return;
        }
        Optional<String> stationsDraftId = draftStationsPath(path);
        if (stationsDraftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(stationsDraftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftStations(response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        Optional<String> draftId = pathId(path, "/admin/fare-data/drafts/", "");
        if (draftId.isPresent()) {
            Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId.get());
            if (draft.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraft(response, context.get(), draft.get(), "", List.of(), AdminFormValues.empty());
            return;
        }
        Optional<String> withdrawSnapshotId = pathId(path, "/admin/fare-data/snapshots/", "/withdraw");
        if (withdrawSnapshotId.isPresent()) {
            Optional<AdminFareDataSnapshotSummary> snapshot = services.adminBackOfficeService().fareDataSnapshots(Instant.now()).stream()
                    .filter(candidate -> candidate.snapshotId().equals(withdrawSnapshotId.get()))
                    .findFirst();
            if (snapshot.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminActionConfirmation(
                    response,
                    context.get(),
                    "Confirm Withdrawal",
                    "Published fare data snapshot",
                    "Withdraw " + snapshot.get().snapshotId() + ".",
                    "Valid from " + UkDateDisplay.date(snapshot.get().validFrom()),
                    "/admin/fare-data/snapshots/" + urlPart(snapshot.get().snapshotId()) + "/withdraw",
                    "/admin/fare-data",
                    "withdraw",
                    "Withdraw",
                    "danger",
                    "danger-panel",
                    snapshot.get().withdrawable() ? "" : "Only future-dated snapshots can be withdrawn."
            );
            return;
        }
        Optional<String> snapshotId = pathId(path, "/admin/fare-data/", "/route-catalogue.json");
        if (snapshotId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try {
            String export = services.adminBackOfficeService().exportFareDataRouteCatalogue(snapshotId.get());
            response.setContentType("application/json; charset=UTF-8");
            response.setHeader(
                    "Content-Disposition",
                    "attachment; filename=\"route-catalogue-" + snapshotId.get().replace("\"", "") + ".json\""
            );
            response.getWriter().write(export);
        } catch (IllegalArgumentException | SnapshotValidationException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
        }
    }

    private void adminFareDataPost(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        Optional<String> capIdentitiesDraftId = pathId(path, "/admin/fare-data/drafts/", "/cap-identities");
        if (capIdentitiesDraftId.isPresent()) {
            postAdminFareDataDraftCapIdentity(request, response, capIdentitiesDraftId.get());
            return;
        }
        Optional<String> networkLinksDraftId = pathId(path, "/admin/fare-data/drafts/", "/network-links");
        if (networkLinksDraftId.isPresent()) {
            postAdminFareDataDraftNetworkLink(request, response, networkLinksDraftId.get());
            return;
        }
        Optional<DraftRouteEvidenceEditorPath> routeEvidencePath = draftRouteEvidenceEditorPath(path);
        if (routeEvidencePath.isPresent()) {
            postAdminFareDataDraftRouteEvidence(request, response, routeEvidencePath.get());
            return;
        }
        Optional<String> routePricingDraftId = draftRoutePricingPath(path);
        if (routePricingDraftId.isPresent()) {
            postAdminFareDataDraftRoutePricing(request, response, routePricingDraftId.get());
            return;
        }
        Optional<DraftRoutePricingPath> deleteRoutePricingPath = draftRoutePricingPath(path, "/delete");
        if (deleteRoutePricingPath.isPresent()) {
            postAdminFareDataDraftRoutePricingDelete(request, response, deleteRoutePricingPath.get());
            return;
        }
        Optional<String> routeCandidatesDraftId = draftRouteCandidatesPath(path);
        if (routeCandidatesDraftId.isPresent()) {
            postAdminFareDataDraftRouteCandidate(request, response, routeCandidatesDraftId.get());
            return;
        }
        Optional<DraftRouteCandidatePath> deleteRouteCandidatePath = draftRouteCandidatePath(path, "/delete");
        if (deleteRouteCandidatePath.isPresent()) {
            postAdminFareDataDraftRouteCandidateDelete(request, response, deleteRouteCandidatePath.get());
            return;
        }
        Optional<String> routeDescriptionsDraftId = draftRouteDescriptionsPath(path);
        if (routeDescriptionsDraftId.isPresent()) {
            postAdminFareDataDraftRouteDescription(request, response, routeDescriptionsDraftId.get());
            return;
        }
        Optional<DraftRouteDescriptionPath> deleteRouteDescriptionPath = draftRouteDescriptionPath(path, "/delete");
        if (deleteRouteDescriptionPath.isPresent()) {
            postAdminFareDataDraftRouteDescriptionDelete(request, response, deleteRouteDescriptionPath.get());
            return;
        }
        for (StationChargeEditor editor : StationChargeEditor.values()) {
            Optional<String> stationChargesDraftId = draftStationChargesPath(path, editor);
            if (stationChargesDraftId.isPresent()) {
                postAdminFareDataDraftStationCharge(request, response, stationChargesDraftId.get(), editor);
                return;
            }
            Optional<DraftStationChargePath> deleteChargePath = draftStationChargePath(path, editor, "/delete");
            if (deleteChargePath.isPresent()) {
                postAdminFareDataDraftStationChargeDelete(request, response, deleteChargePath.get(), editor);
                return;
            }
        }
        Optional<String> surfaceFarePolicyDraftId = draftSurfaceFarePolicyPath(path);
        if (surfaceFarePolicyDraftId.isPresent()) {
            postAdminFareDataDraftSurfaceFarePolicy(request, response, surfaceFarePolicyDraftId.get());
            return;
        }
        Optional<String> mjtPolicyDraftId = draftMjtPolicyPath(path);
        if (mjtPolicyDraftId.isPresent()) {
            postAdminFareDataDraftMjtPolicy(request, response, mjtPolicyDraftId.get());
            return;
        }
        Optional<String> routeGenerationPolicyDraftId = draftRouteGenerationPolicyPath(path);
        if (routeGenerationPolicyDraftId.isPresent()) {
            postAdminFareDataDraftRouteGenerationPolicy(request, response, routeGenerationPolicyDraftId.get());
            return;
        }
        Optional<String> surfaceFaresDraftId = draftSurfaceFaresPath(path);
        if (surfaceFaresDraftId.isPresent()) {
            postAdminFareDataDraftBusTramFare(request, response, surfaceFaresDraftId.get());
            return;
        }
        Optional<DraftBusTramFarePath> deleteBusTramFarePath = draftBusTramFarePath(path, "/delete");
        if (deleteBusTramFarePath.isPresent()) {
            postAdminFareDataDraftBusTramFareDelete(request, response, deleteBusTramFarePath.get());
            return;
        }
        Optional<String> mjtOverridesDraftId = draftMjtOverridesPath(path);
        if (mjtOverridesDraftId.isPresent()) {
            postAdminFareDataDraftMjtOverride(request, response, mjtOverridesDraftId.get());
            return;
        }
        Optional<DraftMjtOverridePath> deleteMjtOverridePath = draftMjtOverridePath(path, "/delete");
        if (deleteMjtOverridePath.isPresent()) {
            postAdminFareDataDraftMjtOverrideDelete(request, response, deleteMjtOverridePath.get());
            return;
        }
        Optional<String> mjtExtraChunksDraftId = draftMjtExtraChunksPath(path);
        if (mjtExtraChunksDraftId.isPresent()) {
            postAdminFareDataDraftMjtExtraChunks(request, response, mjtExtraChunksDraftId.get());
            return;
        }
        Optional<DraftMjtExtraChunksPath> deleteMjtExtraChunksPath = draftMjtExtraChunksPath(path, "/delete");
        if (deleteMjtExtraChunksPath.isPresent()) {
            postAdminFareDataDraftMjtExtraChunksDelete(request, response, deleteMjtExtraChunksPath.get());
            return;
        }
        Optional<String> stationPairFaresDraftId = draftStationPairFaresPath(path);
        if (stationPairFaresDraftId.isPresent()) {
            postAdminFareDataDraftStationPairFare(request, response, stationPairFaresDraftId.get());
            return;
        }
        Optional<DraftStationPairFarePath> deleteStationPairFarePath = draftStationPairFarePath(path, "/delete");
        if (deleteStationPairFarePath.isPresent()) {
            postAdminFareDataDraftStationPairFareDelete(request, response, deleteStationPairFarePath.get());
            return;
        }
        Optional<String> capLevelsDraftId = draftCapLevelsPath(path);
        if (capLevelsDraftId.isPresent()) {
            postAdminFareDataDraftCapLevel(request, response, capLevelsDraftId.get());
            return;
        }
        Optional<DraftCapLevelPath> deleteCapLevelPath = draftCapLevelPath(path, "/delete");
        if (deleteCapLevelPath.isPresent()) {
            postAdminFareDataDraftCapLevelDelete(request, response, deleteCapLevelPath.get());
            return;
        }
        Optional<String> publicHolidaysDraftId = draftPublicHolidaysPath(path);
        if (publicHolidaysDraftId.isPresent()) {
            postAdminFareDataDraftPublicHoliday(request, response, publicHolidaysDraftId.get());
            return;
        }
        Optional<DraftPublicHolidayPath> deletePublicHolidayPath = draftPublicHolidayPath(path, "/delete");
        if (deletePublicHolidayPath.isPresent()) {
            postAdminFareDataDraftPublicHolidayDelete(request, response, deletePublicHolidayPath.get());
            return;
        }
        Optional<String> osiLinksDraftId = draftOsiLinksPath(path);
        if (osiLinksDraftId.isPresent()) {
            postAdminFareDataDraftOsiLink(request, response, osiLinksDraftId.get());
            return;
        }
        Optional<DraftOsiLinkPath> deleteOsiLinkPath = draftOsiLinkPath(path, "/delete");
        if (deleteOsiLinkPath.isPresent()) {
            postAdminFareDataDraftOsiLinkDelete(request, response, deleteOsiLinkPath.get());
            return;
        }
        Optional<String> fareTableDraftId = draftFareTablePath(path);
        if (fareTableDraftId.isPresent()) {
            postAdminFareDataDraftFareTableEntry(request, response, fareTableDraftId.get());
            return;
        }
        Optional<DraftFareTableEntryPath> deleteFareTableEntryPath = draftFareTableEntryPath(path, "/delete");
        if (deleteFareTableEntryPath.isPresent()) {
            postAdminFareDataDraftFareTableEntryDelete(request, response, deleteFareTableEntryPath.get());
            return;
        }
        Optional<String> fareScaleRulesDraftId = draftFareScaleRulesPath(path);
        if (fareScaleRulesDraftId.isPresent()) {
            postAdminFareDataDraftFareScaleRule(request, response, fareScaleRulesDraftId.get());
            return;
        }
        Optional<DraftFareScaleRulePath> deleteFareScaleRulePath = draftFareScaleRulePath(path, "/delete");
        if (deleteFareScaleRulePath.isPresent()) {
            postAdminFareDataDraftFareScaleRuleDelete(request, response, deleteFareScaleRulePath.get());
            return;
        }
        Optional<String> fareScalesDraftId = draftFareScalesPath(path);
        if (fareScalesDraftId.isPresent()) {
            postAdminFareDataDraftFareScale(request, response, fareScalesDraftId.get());
            return;
        }
        Optional<DraftFareScalePath> deleteFareScalePath = draftFareScalePath(path, "/delete");
        if (deleteFareScalePath.isPresent()) {
            postAdminFareDataDraftFareScaleDelete(request, response, deleteFareScalePath.get());
            return;
        }
        Optional<String> stationGroupsDraftId = draftStationGroupsPath(path);
        if (stationGroupsDraftId.isPresent()) {
            postAdminFareDataDraftStationGroup(request, response, stationGroupsDraftId.get());
            return;
        }
        Optional<DraftStationGroupPath> deleteStationGroupPath = draftStationGroupPath(path, "/delete");
        if (deleteStationGroupPath.isPresent()) {
            postAdminFareDataDraftStationGroupDelete(request, response, deleteStationGroupPath.get());
            return;
        }
        Optional<String> networkNodesDraftId = draftNetworkNodesPath(path);
        if (networkNodesDraftId.isPresent()) {
            postAdminFareDataDraftNetworkNode(request, response, networkNodesDraftId.get());
            return;
        }
        Optional<DraftNetworkNodePath> deleteNetworkNodePath = draftNetworkNodePath(path, "/delete");
        if (deleteNetworkNodePath.isPresent()) {
            postAdminFareDataDraftNetworkNodeDelete(request, response, deleteNetworkNodePath.get());
            return;
        }
        Optional<String> stationsDraftId = draftStationsPath(path);
        if (stationsDraftId.isPresent()) {
            postAdminFareDataDraftStation(request, response, stationsDraftId.get());
            return;
        }
        Optional<DraftStationPath> deleteStationPath = draftStationPath(path, "/delete");
        if (deleteStationPath.isPresent()) {
            postAdminFareDataDraftStationDelete(request, response, deleteStationPath.get());
            return;
        }
        Optional<String> publishDraftId = pathId(path, "/admin/fare-data/drafts/", "/publish");
        if (publishDraftId.isPresent()) {
            postAdminFareDataDraftPublish(request, response, publishDraftId.get());
            return;
        }
        Optional<String> withdrawSnapshotId = pathId(path, "/admin/fare-data/snapshots/", "/withdraw");
        if (withdrawSnapshotId.isPresent()) {
            postAdminFareDataSnapshotWithdraw(request, response, withdrawSnapshotId.get());
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void postAdminFareDataDraftPublish(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<FareDataSnapshotCatalogueEntry> result = services.adminFareDataDraftService().publishDraft(
                draftId,
                identifierParam(request, "targetSnapshotId"),
                param(request, "validFrom"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraft(response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues());
            return;
        }
        redirect(request, response, "/admin/fare-data");
    }

    private void postAdminFareDataDraftFareScale(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftFareScale> result = services.adminFareDataDraftService().upsertFareScale(
                draftId,
                identifierParam(request, "fareScaleId"),
                param(request, "displayName"),
                param(request, "family"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues(),
                    AdminFormValues.empty()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/fare-scales");
    }

    private void adminFareDataDraftFareScaleDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftFareScalePath fareScalePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(fareScalePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftFareScale> fareScale = services.adminFareDataDraftService()
                .draftFareScale(fareScalePath.draftId(), fareScalePath.fareScaleId());
        if (fareScale.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Fare scale",
                fareScale.get().fareScaleId(),
                fareScale.get().displayName() + " (" + fareScale.get().family() + ")",
                "/admin/fare-data/drafts/" + urlPart(fareScalePath.draftId()) + "/fare-scales/"
                        + urlPart(fareScalePath.fareScaleId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(fareScalePath.draftId()) + "/fare-scales",
                ""
        );
    }

    private void postAdminFareDataDraftFareScaleDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftFareScalePath fareScalePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(fareScalePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Fare scale",
                    fareScalePath.fareScaleId(),
                    "Deletion requires confirmation before the fare scale is removed.",
                    "/admin/fare-data/drafts/" + urlPart(fareScalePath.draftId()) + "/fare-scales/"
                            + urlPart(fareScalePath.fareScaleId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(fareScalePath.draftId()) + "/fare-scales",
                    "Confirm deletion to remove this fare scale from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftFareScale> result = services.adminFareDataDraftService().deleteFareScale(
                fareScalePath.draftId(),
                fareScalePath.fareScaleId(),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues(),
                    AdminFormValues.empty()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(fareScalePath.draftId()) + "/fare-scales");
    }

    private void postAdminFareDataDraftFareScaleRule(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> result = services.adminFareDataDraftService().upsertFareScaleRule(
                draftId,
                identifierParam(request, "ruleId"),
                identifierParam(request, "ruleFareScaleId"),
                param(request, "priority"),
                param(request, "requiredAnyAttributes"),
                param(request, "requiredAllAttributes"),
                param(request, "permittedAttributes"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    AdminFormValues.empty(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/fare-scales");
    }

    private void adminFareDataDraftFareScaleRuleDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftFareScaleRulePath rulePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(rulePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftFareScaleRule> rule = services.adminFareDataDraftService()
                .draftFareScaleRule(rulePath.draftId(), rulePath.ruleId());
        if (rule.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Fare scale rule",
                rule.get().ruleId(),
                "Priority " + rule.get().priority() + " selects " + rule.get().fareScaleId(),
                "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/fare-scale-rules/"
                        + urlPart(rulePath.ruleId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/fare-scales",
                ""
        );
    }

    private void postAdminFareDataDraftFareScaleRuleDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftFareScaleRulePath rulePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(rulePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Fare scale rule",
                    rulePath.ruleId(),
                    "Deletion requires confirmation before the fare scale rule is removed.",
                    "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/fare-scale-rules/"
                            + urlPart(rulePath.ruleId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/fare-scales",
                    "Confirm deletion to remove this fare scale rule from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftFareScaleRule> result = services.adminFareDataDraftService()
                .deleteFareScaleRule(rulePath.draftId(), rulePath.ruleId(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftFareScales(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    AdminFormValues.empty(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/fare-scales");
    }

    private void adminFareDataDraftRouteEvidenceGet(
            HttpServletResponse response,
            AdminContext context,
            DraftRouteEvidenceEditorPath editorPath
    ) throws IOException {
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editorPath.draftId());
        Optional<AdminFareDataDraftRouteCandidate> candidate = services.adminFareDataDraftService()
                .draftRouteCandidate(editorPath.draftId(), editorPath.candidateId());
        if (draft.isEmpty() || candidate.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (editorPath.tail().isEmpty()) {
            renderAdminFareDataDraftRouteEvidence(
                    response, context, draft.get(), candidate.get(), List.of(), AdminFormValues.empty(), AdminFormValues.empty()
            );
            return;
        }
        Optional<DraftRouteEvidenceRequirementPath> deleteRequirement = routeEvidenceRequirementPath(editorPath, "/delete");
        if (deleteRequirement.isPresent()) {
            Optional<AdminFareDataDraftRouteEvidenceRequirement> requirement = services.adminFareDataDraftService()
                    .draftRouteEvidenceRequirement(
                            editorPath.draftId(),
                            editorPath.candidateId(),
                            deleteRequirement.get().groupIndex(),
                            deleteRequirement.get().requirementIndex()
                    );
            if (requirement.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminDeleteConfirmation(
                    response,
                    context,
                    "Route evidence requirement",
                    requirement.get().stationId(),
                    requirement.get().methodsText(),
                    routeEvidenceBasePath(editorPath) + "/groups/" + deleteRequirement.get().groupIndex()
                            + "/requirements/" + deleteRequirement.get().requirementIndex() + "/delete",
                    routeEvidenceBasePath(editorPath),
                    ""
            );
            return;
        }
        Optional<DraftRouteEvidenceGroupPath> deleteGroup = routeEvidenceGroupPath(editorPath, "/delete");
        if (deleteGroup.isPresent()) {
            Optional<AdminFareDataDraftRouteEvidenceGroup> group = services.adminFareDataDraftService()
                    .draftRouteEvidenceGroup(
                            editorPath.draftId(), editorPath.candidateId(), deleteGroup.get().groupIndex()
                    );
            if (group.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminDeleteConfirmation(
                    response,
                    context,
                    "Route evidence group",
                    group.get().displayId(),
                    group.get().requirements().size() + " evidence requirement(s)",
                    routeEvidenceBasePath(editorPath) + "/groups/" + deleteGroup.get().groupIndex() + "/delete",
                    routeEvidenceBasePath(editorPath),
                    ""
            );
            return;
        }
        Optional<DraftRouteEvidenceRequirementPath> editRequirement = routeEvidenceRequirementPath(editorPath, "");
        if (editRequirement.isPresent()) {
            Optional<AdminFareDataDraftRouteEvidenceRequirement> requirement = services.adminFareDataDraftService()
                    .draftRouteEvidenceRequirement(
                            editorPath.draftId(),
                            editorPath.candidateId(),
                            editRequirement.get().groupIndex(),
                            editRequirement.get().requirementIndex()
                    );
            if (requirement.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteEvidence(
                    response,
                    context,
                    draft.get(),
                    candidate.get(),
                    List.of(),
                    AdminFormValues.empty(),
                    routeEvidenceRequirementFormValues(editRequirement.get().groupIndex(), requirement.get())
            );
            return;
        }
        Optional<DraftRouteEvidenceGroupPath> editGroup = routeEvidenceGroupPath(editorPath, "");
        if (editGroup.isPresent()) {
            Optional<AdminFareDataDraftRouteEvidenceGroup> group = services.adminFareDataDraftService()
                    .draftRouteEvidenceGroup(
                            editorPath.draftId(), editorPath.candidateId(), editGroup.get().groupIndex()
                    );
            if (group.isEmpty()) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            renderAdminFareDataDraftRouteEvidence(
                    response,
                    context,
                    draft.get(),
                    candidate.get(),
                    List.of(),
                    routeEvidenceGroupFormValues(group.get()),
                    AdminFormValues.empty()
            );
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void postAdminFareDataDraftRouteEvidence(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftRouteEvidenceEditorPath editorPath
    ) throws IOException {
        if (!"/groups".equals(editorPath.tail()) && !"/requirements".equals(editorPath.tail())
                && !isEvidenceDeletion(editorPath)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(editorPath.draftId());
        Optional<AdminFareDataDraftRouteCandidate> candidate = services.adminFareDataDraftService()
                .draftRouteCandidate(editorPath.draftId(), editorPath.candidateId());
        if (draft.isEmpty() || candidate.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if ("/groups".equals(editorPath.tail())) {
            postAdminFareDataDraftRouteEvidenceGroup(request, response, context.get(), draft.get(), candidate.get(), editorPath);
            return;
        }
        if ("/requirements".equals(editorPath.tail())) {
            postAdminFareDataDraftRouteEvidenceRequirement(
                    request, response, context.get(), draft.get(), candidate.get(), editorPath
            );
            return;
        }
        Optional<DraftRouteEvidenceRequirementPath> deleteRequirement = routeEvidenceRequirementPath(editorPath, "/delete");
        if (deleteRequirement.isPresent()) {
            if (!deleteConfirmed(request)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                renderAdminDeleteConfirmation(
                        response,
                        context.get(),
                        "Route evidence requirement",
                        editorPath.candidateId(),
                        "Deletion requires confirmation before the evidence requirement is removed.",
                        routeEvidenceBasePath(editorPath) + "/groups/" + deleteRequirement.get().groupIndex()
                                + "/requirements/" + deleteRequirement.get().requirementIndex() + "/delete",
                        routeEvidenceBasePath(editorPath),
                        "Confirm deletion to remove this evidence requirement from the draft."
                );
                return;
            }
            AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> result = services.adminFareDataDraftService()
                    .deleteRouteEvidenceRequirement(
                            editorPath.draftId(),
                            editorPath.candidateId(),
                            deleteRequirement.get().groupIndex(),
                            deleteRequirement.get().requirementIndex(),
                            Instant.now()
                    );
            if (!result.accepted()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                renderAdminFareDataDraftRouteEvidence(
                        response,
                        context.get(),
                        draft.get(),
                        candidate.get(),
                        result.messages(),
                        AdminFormValues.empty(),
                        result.preservedFormValues()
                );
                return;
            }
            redirect(request, response, routeEvidenceBasePath(editorPath));
            return;
        }
        Optional<DraftRouteEvidenceGroupPath> deleteGroup = routeEvidenceGroupPath(editorPath, "/delete");
        if (deleteGroup.isPresent()) {
            if (!deleteConfirmed(request)) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                renderAdminDeleteConfirmation(
                        response,
                        context.get(),
                        "Route evidence group",
                        editorPath.candidateId(),
                        "Deletion requires confirmation before the evidence group is removed.",
                        routeEvidenceBasePath(editorPath) + "/groups/" + deleteGroup.get().groupIndex() + "/delete",
                        routeEvidenceBasePath(editorPath),
                        "Confirm deletion to remove this evidence group from the draft."
                );
                return;
            }
            AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> result = services.adminFareDataDraftService()
                    .deleteRouteEvidenceGroup(
                            editorPath.draftId(), editorPath.candidateId(), deleteGroup.get().groupIndex(), Instant.now()
                    );
            if (!result.accepted()) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                renderAdminFareDataDraftRouteEvidence(
                        response,
                        context.get(),
                        draft.get(),
                        candidate.get(),
                        result.messages(),
                        result.preservedFormValues(),
                        AdminFormValues.empty()
                );
                return;
            }
            redirect(request, response, routeEvidenceBasePath(editorPath));
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void postAdminFareDataDraftRouteEvidenceGroup(
            HttpServletRequest request,
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            AdminFareDataDraftRouteCandidate candidate,
            DraftRouteEvidenceEditorPath editorPath
    ) throws IOException {
        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> result;
        String groupIndexText = param(request, "groupIndex");
        if (groupIndexText.isBlank()) {
            result = services.adminFareDataDraftService().createRouteEvidenceGroup(
                    editorPath.draftId(),
                    editorPath.candidateId(),
                    identifierParam(request, "groupId"),
                    identifierParam(request, "evidenceStationId"),
                    checkbox(request, "groupOsi"),
                    checkbox(request, "groupContinuationEntryAsOsi"),
                    checkbox(request, "groupPinkReader"),
                    false,
                    Instant.now()
            );
        } else {
            try {
                result = services.adminFareDataDraftService().renameRouteEvidenceGroup(
                        editorPath.draftId(),
                        editorPath.candidateId(),
                        nonNegativeIndex(groupIndexText),
                        identifierParam(request, "groupId"),
                        Instant.now()
                );
            } catch (IllegalArgumentException exception) {
                response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
                renderAdminFareDataDraftRouteEvidence(
                        response,
                        context,
                        draft,
                        candidate,
                        List.of(AdminValidationMessage.error("groupIndex", "Evidence group is not recognised.", groupIndexText)),
                        routeEvidenceGroupFormValues(request),
                        AdminFormValues.empty()
                );
                return;
            }
        }
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteEvidence(
                    response,
                    context,
                    draft,
                    candidate,
                    result.messages(),
                    result.preservedFormValues(),
                    AdminFormValues.empty()
            );
            return;
        }
        redirect(request, response, routeEvidenceBasePath(editorPath));
    }

    private void postAdminFareDataDraftRouteEvidenceRequirement(
            HttpServletRequest request,
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            AdminFareDataDraftRouteCandidate candidate,
            DraftRouteEvidenceEditorPath editorPath
    ) throws IOException {
        AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> result = services.adminFareDataDraftService()
                .upsertRouteEvidenceRequirement(
                        editorPath.draftId(),
                        editorPath.candidateId(),
                        param(request, "requirementGroupIndex"),
                        param(request, "originalRequirementGroupIndex"),
                        param(request, "originalRequirementIndex"),
                        identifierParam(request, "stationId"),
                        checkbox(request, "osi"),
                        checkbox(request, "continuationEntryAsOsi"),
                        checkbox(request, "pinkReader"),
                        checkbox(request, "requiredEvidence"),
                        false,
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteEvidence(
                    response,
                    context,
                    draft,
                    candidate,
                    result.messages(),
                    AdminFormValues.empty(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, routeEvidenceBasePath(editorPath));
    }

    private void postAdminFareDataDraftRoutePricing(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRoutePricing> result = services.adminFareDataDraftService()
                .upsertRoutePricing(
                        draftId,
                        identifierParam(request, "rowKey"),
                        identifierParam(request, "candidateId"),
                        identifierParam(request, "discount"),
                        param(request, "peakStatus"),
                        param(request, "pricingType"),
                        identifierParam(request, "fareScaleId"),
                        param(request, "zones"),
                        param(request, "amountPence"),
                        param(request, "fareSource"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRoutePricing(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/route-pricing");
    }

    private void adminFareDataDraftRoutePricingDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftRoutePricingPath rowPath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(rowPath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftRoutePricing> row = services.adminFareDataDraftService()
                .draftRoutePricing(rowPath.draftId(), rowPath.rowKey());
        if (row.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminFareDataDraftRoutePricing value = row.get();
        renderAdminDeleteConfirmation(
                response,
                context,
                "Route pricing row",
                value.candidateId(),
                value.discount() + " " + value.peakStatus() + " / " + value.pricingType(),
                "/admin/fare-data/drafts/" + urlPart(rowPath.draftId()) + "/route-pricing/"
                        + urlPart(rowPath.rowKey()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(rowPath.draftId()) + "/route-pricing",
                ""
        );
    }

    private void postAdminFareDataDraftRoutePricingDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftRoutePricingPath rowPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(rowPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Route pricing row",
                    rowPath.rowKey(),
                    "Deletion requires confirmation before the route pricing row is removed.",
                    "/admin/fare-data/drafts/" + urlPart(rowPath.draftId()) + "/route-pricing/"
                            + urlPart(rowPath.rowKey()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(rowPath.draftId()) + "/route-pricing",
                    "Confirm deletion to remove this route pricing row from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRoutePricing> result = services.adminFareDataDraftService()
                .deleteRoutePricing(rowPath.draftId(), rowPath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRoutePricing(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(rowPath.draftId()) + "/route-pricing");
    }

    private void postAdminFareDataDraftRouteCandidate(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> result = services.adminFareDataDraftService().upsertRouteCandidate(
                draftId,
                identifierParam(request, "originalCandidateId"),
                identifierParam(request, "candidateId"),
                identifierParam(request, "originStationId"),
                identifierParam(request, "destinationStationId"),
                identifierParam(request, "routeId"),
                param(request, "routingType"),
                param(request, "description"),
                param(request, "zones"),
                param(request, "zoneSequence"),
                param(request, "lowZone"),
                param(request, "highZone"),
                identifierParam(request, "fareScaleId"),
                param(request, "tariffAttributes"),
                identifierParam(request, "pathSignature"),
                param(request, "enRouteStationIds"),
                param(request, "source"),
                identifierParam(request, "initialEvidenceStationId"),
                param(request, "initialEvidenceMethod"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteCandidates(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/route-candidates");
    }

    private void adminFareDataDraftRouteCandidateDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftRouteCandidatePath candidatePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(candidatePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftRouteCandidate> candidate = services.adminFareDataDraftService()
                .draftRouteCandidate(candidatePath.draftId(), candidatePath.candidateId());
        if (candidate.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Route candidate",
                candidate.get().candidateId(),
                candidate.get().originStationId() + " to " + candidate.get().destinationStationId()
                        + " via " + candidate.get().description(),
                "/admin/fare-data/drafts/" + urlPart(candidatePath.draftId()) + "/route-candidates/"
                        + urlPart(candidatePath.candidateId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(candidatePath.draftId()) + "/route-candidates",
                ""
        );
    }

    private void postAdminFareDataDraftRouteCandidateDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftRouteCandidatePath candidatePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(candidatePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Route candidate",
                    candidatePath.candidateId(),
                    "Deletion requires confirmation before the route candidate is removed.",
                    "/admin/fare-data/drafts/" + urlPart(candidatePath.draftId()) + "/route-candidates/"
                            + urlPart(candidatePath.candidateId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(candidatePath.draftId()) + "/route-candidates",
                    "Confirm deletion to remove this route candidate from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRouteCandidate> result = services.adminFareDataDraftService()
                .deleteRouteCandidate(candidatePath.draftId(), candidatePath.candidateId(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteCandidates(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(candidatePath.draftId()) + "/route-candidates");
    }

    private void postAdminFareDataDraftRouteDescription(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRouteDescription> result = services.adminFareDataDraftService().upsertRouteDescription(
                draftId,
                identifierParam(request, "originalRouteId"),
                identifierParam(request, "routeId"),
                param(request, "operatorCode"),
                param(request, "description"),
                "on".equals(param(request, "defaultRoute")),
                param(request, "displayPriority"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteDescriptions(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/route-descriptions");
    }

    private void adminFareDataDraftRouteDescriptionDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftRouteDescriptionPath routePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(routePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftRouteDescription> route = services.adminFareDataDraftService()
                .draftRouteDescription(routePath.draftId(), routePath.routeId());
        if (route.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Route description",
                route.get().routeId(),
                route.get().description(),
                "/admin/fare-data/drafts/" + urlPart(routePath.draftId()) + "/route-descriptions/"
                        + urlPart(routePath.routeId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(routePath.draftId()) + "/route-descriptions",
                ""
        );
    }

    private void postAdminFareDataDraftRouteDescriptionDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftRouteDescriptionPath routePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(routePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Route description",
                    routePath.routeId(),
                    "Deletion requires confirmation before the route description is removed.",
                    "/admin/fare-data/drafts/" + urlPart(routePath.draftId()) + "/route-descriptions/"
                            + urlPart(routePath.routeId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(routePath.draftId()) + "/route-descriptions",
                    "Confirm deletion to remove this route description from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRouteDescription> result = services.adminFareDataDraftService()
                .deleteRouteDescription(routePath.draftId(), routePath.routeId(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteDescriptions(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(routePath.draftId()) + "/route-descriptions");
    }

    private void postAdminFareDataDraftBusTramFare(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftBusTramFare> result = services.adminFareDataDraftService()
                .upsertBusTramFare(
                        draftId,
                        identifierParam(request, "rowKey"),
                        param(request, "mode"),
                        identifierParam(request, "discount"),
                        param(request, "amountPence"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftSurfaceFares(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues(),
                    surfaceFarePolicyFormValues(services.adminFareDataDraftService()
                            .draftSurfaceFarePolicy(draftId))
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/surface-fares");
    }

    private void postAdminFareDataDraftSurfaceFarePolicy(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftSurfaceFarePolicy> result = services.adminFareDataDraftService()
                .updateSurfaceFarePolicy(
                        draftId,
                        param(request, "hopperWindowSeconds"),
                        param(request, "tramEligibleTravelcardZones"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftSurfaceFares(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    AdminFormValues.empty(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/surface-fares");
    }

    private void postAdminFareDataDraftMjtPolicy(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftMjtPolicy> result = services.adminFareDataDraftService()
                .updateMjtPolicy(
                        draftId, param(request, "profile"), param(request, "baseChunkSeconds"),
                        param(request, "weekdayDaytimeBaseExtraSeconds"),
                        param(request, "weekdayEveningSaturdayMultiplier"),
                        param(request, "sundayPublicHolidayMultiplier"), param(request, "roundUpToSeconds"),
                        param(request, "dualZonedStationExtraChunks"),
                        checkbox(request, "useHighestReasonableRouteChunkCount"),
                        checkbox(request, "zonesOneToNineUseZonalChunks"),
                        param(request, "beyondZoneNineStrategy"), param(request, "minimumAllowanceSeconds"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftMjtPolicy(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/mjt-policy");
    }

    private void postAdminFareDataDraftRouteGenerationPolicy(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftRouteGenerationPolicy> result = services.adminFareDataDraftService()
                .updateRouteGenerationPolicy(
                        draftId,
                        param(request, "defaultPathStrategy"),
                        param(request, "alternativePathStrategy"),
                        param(request, "reasonablenessStrategy"),
                        param(request, "maxAlternatives"),
                        param(request, "maxWeightRatioToDefault"),
                        param(request, "maxAdditionalTransfers"),
                        param(request, "maxOsiLinks"),
                        checkbox(request, "requireObservableEvidenceForAlternativeFare"),
                        checkbox(request, "collapseEquivalentFareCandidates"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftRouteGenerationPolicy(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(draftId) + "/route-generation-policy"
        );
    }

    private void adminFareDataDraftBusTramFareDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftBusTramFarePath farePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(farePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftBusTramFare> fare = services.adminFareDataDraftService()
                .draftBusTramFare(farePath.draftId(), farePath.rowKey());
        if (fare.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminFareDataDraftBusTramFare value = fare.get();
        renderAdminDeleteConfirmation(
                response,
                context,
                "Bus/tram fare",
                value.mode().name() + " " + value.discount(),
                value.amountPenceText() + "p",
                "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/surface-fares/"
                        + urlPart(farePath.rowKey()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/surface-fares",
                ""
        );
    }

    private void postAdminFareDataDraftBusTramFareDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftBusTramFarePath farePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(farePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Bus/tram fare",
                    farePath.rowKey(),
                    "Deletion requires confirmation before the bus/tram fare is removed.",
                    "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/surface-fares/"
                            + urlPart(farePath.rowKey()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/surface-fares",
                    "Confirm deletion to remove this bus/tram fare from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftBusTramFare> result = services.adminFareDataDraftService()
                .deleteBusTramFare(farePath.draftId(), farePath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftSurfaceFares(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues(),
                    surfaceFarePolicyFormValues(services.adminFareDataDraftService()
                            .draftSurfaceFarePolicy(farePath.draftId()))
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/surface-fares"
        );
    }

    private void adminFareDataDraftStationChargeEditGet(
            HttpServletResponse response,
            AdminContext context,
            DraftStationChargePath chargePath,
            StationChargeEditor editor
    ) throws IOException {
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(chargePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftStationCharge> charge = draftStationCharge(editor, chargePath);
        if (charge.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminFareDataDraftStationCharges(
                response, context, draft.get(), "", List.of(), stationChargeFormValues(charge.get()), editor
        );
    }

    private void postAdminFareDataDraftStationCharge(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId,
            StationChargeEditor editor
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStationCharge> result = switch (editor) {
            case ENTRY -> services.adminFareDataDraftService().upsertEntryCharge(
                    draftId,
                    identifierParam(request, "rowKey"),
                    identifierParam(request, "stationId"),
                    identifierParam(request, "discount"),
                    param(request, "peakStatus"),
                    param(request, "chargePence"),
                    param(request, "thresholdPence"),
                    Instant.now()
            );
            case NO_ENTRY_EXIT -> services.adminFareDataDraftService().upsertNoEntryExitCharge(
                    draftId,
                    identifierParam(request, "rowKey"),
                    identifierParam(request, "stationId"),
                    identifierParam(request, "discount"),
                    param(request, "peakStatus"),
                    param(request, "chargePence"),
                    param(request, "thresholdPence"),
                    Instant.now()
            );
        };
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStationCharges(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues(), editor
            );
            return;
        }
        redirect(
                request, response,
                "/admin/fare-data/drafts/" + urlPart(draftId) + "/" + editor.collectionPath
        );
    }

    private void adminFareDataDraftStationChargeDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftStationChargePath chargePath,
            StationChargeEditor editor
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(chargePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftStationCharge> charge = draftStationCharge(editor, chargePath);
        if (charge.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminFareDataDraftStationCharge value = charge.get();
        renderAdminDeleteConfirmation(
                response,
                context,
                editor.itemLabel,
                value.stationId(),
                value.discount() + " " + value.peakStatus() + ": "
                        + value.chargePenceText() + "p charge, " + value.thresholdPenceText() + "p threshold",
                stationChargeItemUrl(chargePath, editor) + "/delete",
                stationChargeCollectionUrl(chargePath.draftId(), editor),
                ""
        );
    }

    private void postAdminFareDataDraftStationChargeDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftStationChargePath chargePath,
            StationChargeEditor editor
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(chargePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    editor.itemLabel,
                    chargePath.rowKey(),
                    "Deletion requires confirmation before the " + editor.itemLabel.toLowerCase() + " is removed.",
                    stationChargeItemUrl(chargePath, editor) + "/delete",
                    stationChargeCollectionUrl(chargePath.draftId(), editor),
                    "Confirm deletion to remove this " + editor.itemLabel.toLowerCase() + " from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStationCharge> result = switch (editor) {
            case ENTRY -> services.adminFareDataDraftService()
                    .deleteEntryCharge(chargePath.draftId(), chargePath.rowKey(), Instant.now());
            case NO_ENTRY_EXIT -> services.adminFareDataDraftService()
                    .deleteNoEntryExitCharge(chargePath.draftId(), chargePath.rowKey(), Instant.now());
        };
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStationCharges(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues(), editor
            );
            return;
        }
        redirect(request, response, stationChargeCollectionUrl(chargePath.draftId(), editor));
    }

    private Optional<AdminFareDataDraftStationCharge> draftStationCharge(
            StationChargeEditor editor,
            DraftStationChargePath chargePath
    ) {
        return switch (editor) {
            case ENTRY -> services.adminFareDataDraftService()
                    .draftEntryCharge(chargePath.draftId(), chargePath.rowKey());
            case NO_ENTRY_EXIT -> services.adminFareDataDraftService()
                    .draftNoEntryExitCharge(chargePath.draftId(), chargePath.rowKey());
        };
    }

    private void postAdminFareDataDraftMjtOverride(
            HttpServletRequest request, HttpServletResponse response, String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) return;
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftMjtOverride> result = services.adminFareDataDraftService()
                .upsertMjtOverride(
                        draftId, identifierParam(request, "originStationId"), identifierParam(request, "destinationStationId"),
                        param(request, "timeCategory"), param(request, "durationSeconds"),
                        param(request, "reason"), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftMjtOverrides(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues());
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/mjt-overrides");
    }

    private void adminFareDataDraftMjtOverrideDeleteGet(
            HttpServletResponse response, AdminContext context, DraftMjtOverridePath overridePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(overridePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftMjtOverride> override = services.adminFareDataDraftService()
                .draftMjtOverride(overridePath.draftId(), overridePath.rowKey());
        if (override.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminFareDataDraftMjtOverride value = override.get();
        renderAdminDeleteConfirmation(
                response, context, "Maximum journey time override",
                value.originStationId() + " to " + value.destinationStationId(),
                value.timeCategory().name() + ": " + value.durationSecondsText() + " seconds",
                "/admin/fare-data/drafts/" + urlPart(overridePath.draftId()) + "/mjt-overrides/"
                        + urlPart(overridePath.rowKey()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(overridePath.draftId()) + "/mjt-overrides", "");
    }

    private void postAdminFareDataDraftMjtOverrideDelete(
            HttpServletRequest request, HttpServletResponse response, DraftMjtOverridePath overridePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) return;
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(overridePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String collectionUrl = "/admin/fare-data/drafts/" + urlPart(overridePath.draftId()) + "/mjt-overrides";
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response, context.get(), "Maximum journey time override", overridePath.rowKey(),
                    "Deletion requires confirmation before the override is removed.",
                    collectionUrl + "/" + urlPart(overridePath.rowKey()) + "/delete", collectionUrl,
                    "Confirm deletion to remove this override from the draft.");
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftMjtOverride> result = services.adminFareDataDraftService()
                .deleteMjtOverride(overridePath.draftId(), overridePath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftMjtOverrides(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues());
            return;
        }
        redirect(request, response, collectionUrl);
    }

    private void postAdminFareDataDraftMjtExtraChunks(
            HttpServletRequest request, HttpServletResponse response, String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftMjtExtraChunks> result = services.adminFareDataDraftService()
                .upsertMjtExtraChunks(
                        draftId, identifierParam(request, "originStationId"), identifierParam(request, "destinationStationId"),
                        param(request, "chunks"), param(request, "reason"), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftMjtExtraChunks(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues());
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/mjt-extra-chunks");
    }

    private void adminFareDataDraftMjtExtraChunksDeleteGet(
            HttpServletResponse response, AdminContext context, DraftMjtExtraChunksPath rulePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(rulePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftMjtExtraChunks> rule = services.adminFareDataDraftService()
                .draftMjtExtraChunks(rulePath.draftId(), rulePath.rowKey());
        if (rule.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminFareDataDraftMjtExtraChunks value = rule.get();
        String collectionUrl = "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/mjt-extra-chunks";
        renderAdminDeleteConfirmation(
                response, context, "Maximum journey time extra-chunk rule",
                value.originStationId() + " to " + value.destinationStationId(),
                value.chunksText() + " extra chunks",
                collectionUrl + "/" + urlPart(rulePath.rowKey()) + "/delete", collectionUrl, "");
    }

    private void postAdminFareDataDraftMjtExtraChunksDelete(
            HttpServletRequest request, HttpServletResponse response, DraftMjtExtraChunksPath rulePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(rulePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String collectionUrl = "/admin/fare-data/drafts/" + urlPart(rulePath.draftId()) + "/mjt-extra-chunks";
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response, context.get(), "Maximum journey time extra-chunk rule", rulePath.rowKey(),
                    "Deletion requires confirmation before the rule is removed.",
                    collectionUrl + "/" + urlPart(rulePath.rowKey()) + "/delete", collectionUrl,
                    "Confirm deletion to remove this rule from the draft.");
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftMjtExtraChunks> result = services.adminFareDataDraftService()
                .deleteMjtExtraChunks(rulePath.draftId(), rulePath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftMjtExtraChunks(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues());
            return;
        }
        redirect(request, response, collectionUrl);
    }

    private void postAdminFareDataDraftStationPairFare(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStationPairFare> result = services.adminFareDataDraftService()
                .upsertStationPairFare(
                        draftId,
                        identifierParam(request, "rowKey"),
                        identifierParam(request, "fareId"),
                        identifierParam(request, "originStationId"),
                        identifierParam(request, "destinationStationId"),
                        identifierParam(request, "discount"),
                        param(request, "peakStatus"),
                        param(request, "amountPence"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStationPairFares(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/station-pair-fares");
    }

    private void adminFareDataDraftStationPairFareDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftStationPairFarePath farePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(farePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftStationPairFare> fare = services.adminFareDataDraftService()
                .draftStationPairFare(farePath.draftId(), farePath.rowKey());
        if (fare.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminFareDataDraftStationPairFare value = fare.get();
        renderAdminDeleteConfirmation(
                response,
                context,
                "Station-pair fare",
                value.originStationId() + " to " + value.destinationStationId(),
                value.discount() + " " + value.peakStatus() + " at " + value.amountPenceText() + "p",
                "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/station-pair-fares/"
                        + urlPart(farePath.rowKey()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/station-pair-fares",
                ""
        );
    }

    private void postAdminFareDataDraftStationPairFareDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftStationPairFarePath farePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(farePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Station-pair fare",
                    farePath.rowKey(),
                    "Deletion requires confirmation before the station-pair fare is removed.",
                    "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/station-pair-fares/"
                            + urlPart(farePath.rowKey()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/station-pair-fares",
                    "Confirm deletion to remove this station-pair fare from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStationPairFare> result = services.adminFareDataDraftService()
                .deleteStationPairFare(farePath.draftId(), farePath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStationPairFares(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(farePath.draftId()) + "/station-pair-fares"
        );
    }

    private void postAdminFareDataDraftCapLevel(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftCapLevel> result = services.adminFareDataDraftService()
                .upsertCapLevel(
                        draftId,
                        identifierParam(request, "originalRowKey"),
                        identifierParam(request, "capIdentityId"),
                        param(request, "zones"),
                        identifierParam(request, "discount"),
                        param(request, "amountPence"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftCapLevels(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/cap-levels");
    }

    private void adminFareDataDraftCapLevelDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftCapLevelPath levelPath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(levelPath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftCapLevel> level = services.adminFareDataDraftService()
                .draftCapLevel(levelPath.draftId(), levelPath.rowKey());
        if (level.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Cap level",
                level.get().capIdentityId(),
                "Zones " + (level.get().zones().isEmpty() ? "none" : level.get().zones().numbers())
                        + ", discount " + level.get().discount() + ", " + level.get().amountPenceText() + "p.",
                "/admin/fare-data/drafts/" + urlPart(levelPath.draftId()) + "/cap-levels/"
                        + urlPart(levelPath.rowKey()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(levelPath.draftId()) + "/cap-levels",
                ""
        );
    }

    private void postAdminFareDataDraftCapLevelDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftCapLevelPath levelPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(levelPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Cap level",
                    levelPath.rowKey(),
                    "Deletion requires confirmation before the cap level is removed.",
                    "/admin/fare-data/drafts/" + urlPart(levelPath.draftId()) + "/cap-levels/"
                            + urlPart(levelPath.rowKey()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(levelPath.draftId()) + "/cap-levels",
                    "Confirm deletion to remove this cap level from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftCapLevel> result = services.adminFareDataDraftService()
                .deleteCapLevel(levelPath.draftId(), levelPath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftCapLevels(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(levelPath.draftId()) + "/cap-levels"
        );
    }

    private void postAdminFareDataDraftPublicHoliday(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftPublicHoliday> result = services.adminFareDataDraftService()
                .addPublicHoliday(draftId, param(request, "date"), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftPublicHolidays(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/public-holidays");
    }

    private void postAdminFareDataDraftOsiLink(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftOsiLink> result = services.adminFareDataDraftService().upsertOsiLink(
                draftId,
                identifierParam(request, "originalOsiId"),
                identifierParam(request, "osiId"),
                identifierParam(request, "fromStationId"),
                identifierParam(request, "toStationId"),
                param(request, "fromDeviceIds"),
                param(request, "toDeviceIds"),
                checkbox(request, "directional"),
                param(request, "windowSeconds"),
                param(request, "weight"),
                checkbox(request, "routeDemonstrationEligible"),
                param(request, "demonstratesStationIds"),
                checkbox(request, "inService"),
                services.validationDeviceConfigurationRepository(),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftOsiLinks(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/osi-links");
    }

    private void adminFareDataDraftOsiLinkDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftOsiLinkPath linkPath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(linkPath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftOsiLink> link = services.adminFareDataDraftService()
                .draftOsiLink(linkPath.draftId(), linkPath.osiId());
        if (link.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "OSI link",
                link.get().osiId(),
                link.get().fromStationId() + " to " + link.get().toStationId()
                        + ", window " + link.get().windowSeconds() + " seconds.",
                "/admin/fare-data/drafts/" + urlPart(linkPath.draftId()) + "/osi-links/"
                        + urlPart(linkPath.osiId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(linkPath.draftId()) + "/osi-links",
                ""
        );
    }

    private void postAdminFareDataDraftOsiLinkDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftOsiLinkPath linkPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(linkPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "OSI link",
                    linkPath.osiId(),
                    "Deletion requires confirmation before the OSI link is removed.",
                    "/admin/fare-data/drafts/" + urlPart(linkPath.draftId()) + "/osi-links/"
                            + urlPart(linkPath.osiId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(linkPath.draftId()) + "/osi-links",
                    "Confirm deletion to remove this OSI link from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftOsiLink> result = services.adminFareDataDraftService()
                .deleteOsiLink(linkPath.draftId(), linkPath.osiId(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftOsiLinks(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(linkPath.draftId()) + "/osi-links"
        );
    }

    private void adminFareDataDraftPublicHolidayDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftPublicHolidayPath holidayPath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(holidayPath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftPublicHoliday> holiday = services.adminFareDataDraftService()
                .draftPublicHoliday(holidayPath.draftId(), holidayPath.date());
        if (holiday.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Public holiday",
                UkDateDisplay.isoDateOrOriginal(holiday.get().dateText()),
                "This date is treated as a public holiday for fare and cap applicability.",
                "/admin/fare-data/drafts/" + urlPart(holidayPath.draftId()) + "/public-holidays/"
                        + urlPart(holidayPath.date()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(holidayPath.draftId()) + "/public-holidays",
                ""
        );
    }

    private void postAdminFareDataDraftPublicHolidayDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftPublicHolidayPath holidayPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(holidayPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Public holiday",
                    holidayPath.date(),
                    "Deletion requires confirmation before the public holiday is removed.",
                    "/admin/fare-data/drafts/" + urlPart(holidayPath.draftId()) + "/public-holidays/"
                            + urlPart(holidayPath.date()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(holidayPath.draftId()) + "/public-holidays",
                    "Confirm deletion to remove this public holiday from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftPublicHoliday> result = services.adminFareDataDraftService()
                .deletePublicHoliday(holidayPath.draftId(), holidayPath.date(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftPublicHolidays(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(holidayPath.draftId()) + "/public-holidays"
        );
    }

    private void postAdminFareDataDraftFareTableEntry(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        GuidedFareTableSubmission submission = guidedFareTableSubmission(request);
        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> result = services.adminFareDataDraftService().upsertFareTableEntry(
                draftId,
                identifierParam(request, "rowKey"),
                submission.zones(),
                identifierParam(request, "fareScaleId"),
                submission.discount(),
                param(request, "peakStatus"),
                submission.amountPence(),
                Instant.now(),
                submission.messages()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            List<AdminValidationMessage> guidedMessages = result.messages().stream()
                    .map(message -> message.path().equals("amountPence")
                            ? new AdminValidationMessage(
                                    "amountPounds",
                                    message.severity(),
                                    message.message(),
                                    Optional.of(submission.formValues().value("amountPounds"))
                            )
                            : message)
                    .toList();
            renderAdminFareDataDraftFareTable(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    guidedMessages,
                    submission.formValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/fare-table?saved=1");
    }

    private void adminFareDataDraftFareTableEntryDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftFareTableEntryPath entryPath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(entryPath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftFareTableEntry> entry = services.adminFareDataDraftService()
                .draftFareTableEntry(entryPath.draftId(), entryPath.rowKey());
        if (entry.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Fare table entry",
                entry.get().fareScaleId() + " " + entry.get().zonesText(),
                entry.get().discount() + " " + entry.get().peakStatus() + " at " + entry.get().amountPenceText() + "p",
                "/admin/fare-data/drafts/" + urlPart(entryPath.draftId()) + "/fare-table/"
                        + urlPart(entryPath.rowKey()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(entryPath.draftId()) + "/fare-table",
                ""
        );
    }

    private void postAdminFareDataDraftFareTableEntryDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftFareTableEntryPath entryPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(entryPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Fare table entry",
                    entryPath.rowKey(),
                    "Deletion requires confirmation before the fare table entry is removed.",
                    "/admin/fare-data/drafts/" + urlPart(entryPath.draftId()) + "/fare-table/"
                            + urlPart(entryPath.rowKey()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(entryPath.draftId()) + "/fare-table",
                    "Confirm deletion to remove this fare table entry from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftFareTableEntry> result = services.adminFareDataDraftService()
                .deleteFareTableEntry(entryPath.draftId(), entryPath.rowKey(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftFareTable(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(entryPath.draftId()) + "/fare-table");
    }

    private void postAdminFareDataDraftStationGroup(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStationGroup> result = services.adminFareDataDraftService().upsertStationGroup(
                draftId,
                identifierParam(request, "groupId"),
                param(request, "purpose"),
                param(request, "stationIds"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStationGroups(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/station-groups");
    }

    private void adminFareDataDraftStationGroupDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftStationGroupPath groupPath
    ) throws IOException {
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(groupPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftStationGroup> group = services.adminFareDataDraftService()
                .draftStationGroup(groupPath.draftId(), groupPath.groupId());
        if (group.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Fare data station group",
                group.get().groupId(),
                group.get().purpose() + " stations [" + group.get().stationIdsText() + "]",
                "/admin/fare-data/drafts/" + urlPart(groupPath.draftId()) + "/station-groups/" + urlPart(groupPath.groupId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(groupPath.draftId()) + "/station-groups",
                ""
        );
    }

    private void postAdminFareDataDraftStationGroupDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftStationGroupPath groupPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(groupPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Fare data station group",
                    groupPath.groupId(),
                    "Deletion requires confirmation before the station group is removed.",
                    "/admin/fare-data/drafts/" + urlPart(groupPath.draftId()) + "/station-groups/" + urlPart(groupPath.groupId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(groupPath.draftId()) + "/station-groups",
                    "Confirm deletion to remove this station group from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStationGroup> result = services.adminFareDataDraftService().deleteStationGroup(
                groupPath.draftId(),
                groupPath.groupId(),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStationGroups(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(groupPath.draftId()) + "/station-groups");
    }

    private void postAdminFareDataDraftNetworkNode(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftNetworkNode> result = services.adminFareDataDraftService()
                .upsertNetworkNode(
                        draftId,
                        identifierParam(request, "originalNodeId"),
                        identifierParam(request, "nodeId"),
                        identifierParam(request, "stationId"),
                        param(request, "kind"),
                        checkbox(request, "inService"),
                        Instant.now()
                );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftNetworkNodes(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/network-nodes");
    }

    private void adminFareDataDraftNetworkNodeDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftNetworkNodePath nodePath
    ) throws IOException {
        if (services.adminFareDataDraftService().draft(nodePath.draftId()).isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftNetworkNode> node = services.adminFareDataDraftService()
                .draftNetworkNode(nodePath.draftId(), nodePath.nodeId());
        if (node.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Transport-network node",
                node.get().nodeId(),
                "Farewise station " + node.get().stationId() + ", kind " + node.get().kind() + ".",
                "/admin/fare-data/drafts/" + urlPart(nodePath.draftId()) + "/network-nodes/"
                        + urlPart(nodePath.nodeId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(nodePath.draftId()) + "/network-nodes",
                ""
        );
    }

    private void postAdminFareDataDraftNetworkNodeDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftNetworkNodePath nodePath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(nodePath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Transport-network node",
                    nodePath.nodeId(),
                    "Deletion requires confirmation before the network node is removed.",
                    "/admin/fare-data/drafts/" + urlPart(nodePath.draftId()) + "/network-nodes/"
                            + urlPart(nodePath.nodeId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(nodePath.draftId()) + "/network-nodes",
                    "Confirm deletion to remove this network node from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftNetworkNode> result = services.adminFareDataDraftService()
                .deleteNetworkNode(nodePath.draftId(), nodePath.nodeId(), Instant.now());
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftNetworkNodes(
                    response, context.get(), draft.get(), "", result.messages(), result.preservedFormValues()
            );
            return;
        }
        redirect(
                request,
                response,
                "/admin/fare-data/drafts/" + urlPart(nodePath.draftId()) + "/network-nodes"
        );
    }

    private void postAdminFareDataDraftStation(
            HttpServletRequest request,
            HttpServletResponse response,
            String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStation> result = services.adminFareDataDraftService().upsertStation(
                draftId,
                identifierParam(request, "stationId"),
                param(request, "displayName"),
                param(request, "pomShortName"),
                param(request, "zones"),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStations(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/stations");
    }

    private void adminFareDataDraftStationDeleteGet(
            HttpServletResponse response,
            AdminContext context,
            DraftStationPath stationPath
    ) throws IOException {
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(stationPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminFareDataDraftStation> station = services.adminFareDataDraftService()
                .draftStation(stationPath.draftId(), stationPath.stationId());
        if (station.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context,
                "Fare data station",
                station.get().stationId(),
                station.get().displayName() + " zones " + station.get().zones().numbers(),
                "/admin/fare-data/drafts/" + urlPart(stationPath.draftId()) + "/stations/" + urlPart(stationPath.stationId()) + "/delete",
                "/admin/fare-data/drafts/" + urlPart(stationPath.draftId()) + "/stations",
                ""
        );
    }

    private void postAdminFareDataDraftStationDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            DraftStationPath stationPath
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(stationPath.draftId());
        if (draft.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Fare data station",
                    stationPath.stationId(),
                    "Deletion requires confirmation before the station is removed.",
                    "/admin/fare-data/drafts/" + urlPart(stationPath.draftId()) + "/stations/" + urlPart(stationPath.stationId()) + "/delete",
                    "/admin/fare-data/drafts/" + urlPart(stationPath.draftId()) + "/stations",
                    "Confirm deletion to remove this station from the draft."
            );
            return;
        }
        AdminSubmissionResult<AdminFareDataDraftStation> result = services.adminFareDataDraftService().deleteStation(
                stationPath.draftId(),
                stationPath.stationId(),
                Instant.now()
        );
        if (!result.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminFareDataDraftStations(
                    response,
                    context.get(),
                    draft.get(),
                    "",
                    result.messages(),
                    result.preservedFormValues()
            );
            return;
        }
        redirect(request, response, "/admin/fare-data/drafts/" + urlPart(stationPath.draftId()) + "/stations");
    }

    private void postAdminFareDataSnapshotWithdraw(
            HttpServletRequest request,
            HttpServletResponse response,
            String snapshotId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!"withdraw".equals(param(request, "confirm"))) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminActionConfirmation(
                    response,
                    context.get(),
                    "Confirm Withdrawal",
                    "Published fare data snapshot",
                    "Withdraw " + snapshotId + ".",
                    "Withdrawal requires confirmation.",
                    "/admin/fare-data/snapshots/" + urlPart(snapshotId) + "/withdraw",
                    "/admin/fare-data",
                    "withdraw",
                    "Withdraw",
                    "danger",
                    "danger-panel",
                    "Confirm withdrawal before removing this future-dated snapshot."
            );
            return;
        }
        try {
            services.adminFareDataDraftService().withdrawFutureSnapshot(snapshotId, Instant.now());
            redirect(request, response, "/admin/fare-data");
        } catch (IllegalArgumentException | SnapshotValidationException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminActionConfirmation(
                    response,
                    context.get(),
                    "Confirm Withdrawal",
                    "Published fare data snapshot",
                    "Withdraw " + snapshotId + ".",
                    exception.getMessage(),
                    "/admin/fare-data/snapshots/" + urlPart(snapshotId) + "/withdraw",
                    "/admin/fare-data",
                    "withdraw",
                    "Withdraw",
                    "danger",
                    "danger-panel",
                    exception.getMessage()
            );
        }
    }

    private void renderAdminFareDataDraft(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        AdminFareDataDraftSummary summary = services.adminFareDataDraftService().draftSummary(draft);
        List<AdminValidationMessage> validationMessages = services.adminFareDataDraftService().validateDraft(draft.draftId());
        String routePreview = "Route catalogue preview unavailable until the draft validates.";
        if (validationMessages.isEmpty()) {
            routePreview = routeCataloguePreviewMessage(services.adminFareDataDraftService().previewRouteCatalogue(draft.draftId()));
        }
        String targetSnapshotId = formValues.submitted()
                ? formValues.value("targetSnapshotId")
                : services.adminFareDataDraftService().suggestedTargetSnapshotId(draft);
        String validFrom = formValues.submitted()
                ? formValues.value("validFrom")
                : summary.validFrom();
        String[] fields = {"targetSnapshotId", "validFrom"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "fare-data-publish", fields);
        renderHtml(response, "admin-fare-data-draft.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftId", draft.draftId(),
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "baseSnapshotId", draft.baseSnapshotId().orElse(""),
                "targetSnapshotId", targetSnapshotId,
                "validFrom", validFrom,
                "updatedAt", UkDateDisplay.dateTime(draft.updatedAt()),
                "routePreview", routePreview
        ), trustedWithFieldErrors(Map.of(
                "validation", adminDraftValidationFragment(validationMessages)
        ), errors, fields));
    }

    private void renderAdminFareDataDraftPreview(
            HttpServletRequest request,
            HttpServletResponse response,
            AdminContext context,
            String draftId
    ) throws IOException {
        boolean query = request.getQueryString() != null;
        String message = "";
        uk.co.nemoshu.uk_ticketing_mod.web.service.AdminFareDataDraftPreviewService.Preview preview;
        LocalDate queryDate;
        try {
            queryDate = param(request, "date").isBlank()
                    ? LocalDate.now(RailwayClock.LONDON)
                    : LocalDate.parse(param(request, "date"));
            preview = services.adminFareDataDraftPreviewService().preview(
                    draftId,
                    identifierParam(request, "origin"),
                    identifierParam(request, "destination"),
                    identifierParam(request, "discount"),
                    queryDate,
                    query
            );
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            message = exception.getMessage();
            queryDate = LocalDate.now(RailwayClock.LONDON);
            preview = services.adminFareDataDraftPreviewService().preview(
                    draftId, "", "", "", queryDate, false
            );
        }
        String results = preview.result() == null
                ? ""
                : singleFarePassengerResultsFragment(preview.result())
                        + "<p class=\"muted\">No Travelcard applied.</p>";
        renderHtml(response, "admin-fare-data-draft-preview.html", Map.of(
                "message", message,
                "draftUrlPart", urlPart(draftId),
                "displayName", preview.draft().displayName(),
                "date", queryDate.toString()
        ), Map.of(
                "originOptions", publicFareFinderOptionsFragment(
                        preview.stationOptions(), identifierParam(request, "origin"), "Select an origin station",
                        "No stations are configured"
                ),
                "destinationOptions", publicFareFinderOptionsFragment(
                        preview.stationOptions(), identifierParam(request, "destination"), "Select a destination station",
                        "No stations are configured"
                ),
                "discountOptions", publicFareFinderOptionsFragment(
                        preview.discountOptions(), discountText(request), null,
                        "No passenger types are configured"
                ),
                "defects", adminDefectsFragment(preview.defects()),
                "results", results
        ));
    }

    private void renderAdminFareDataDraftStations(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {"stationId", "displayName", "pomShortName", "zones"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "draft-station", fields);
        renderHtml(response, "admin-fare-data-draft-stations.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftId", draft.draftId(),
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "stationId", formValues.value("stationId"),
                "stationName", formValues.value("displayName"),
                "pomShortName", formValues.value("pomShortName"),
                "zones", formValues.value("zones")
        ), trustedWithFieldErrors(Map.of(
                "stations", adminFareDataDraftStationsFragment(
                        draft.draftId(),
                        services.adminFareDataDraftService().draftStations(draft.draftId())
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftNetworkLinks(
            HttpServletResponse response, AdminContext context, AdminFareDataDraft draft,
            List<AdminValidationMessage> messages, AdminFormValues values
    ) throws IOException {
        String draftId = draft.draftId();
        Map<String, String> activeControlIds;
        Map<String, String> activePlaceholderPaths;
        switch (values.value("networkKind")) {
            case "transferEdges" -> {
                activeControlIds = Map.of(
                        "edgeId", "network-transfer-edge-id",
                        "interchangeName", "network-transfer-interchange-name",
                        "fromNodeId", "network-transfer-from-node-id",
                        "toNodeId", "network-transfer-to-node-id",
                        "weight", "network-transfer-weight"
                );
                activePlaceholderPaths = Map.of(
                        "transferEdgeId", "edgeId",
                        "transferInterchangeName", "interchangeName",
                        "transferFromNodeId", "fromNodeId",
                        "transferToNodeId", "toNodeId",
                        "transferWeight", "weight"
                );
            }
            case "pinkReaders" -> {
                activeControlIds = Map.of(
                        "readerId", "network-pink-reader-id",
                        "stationId", "network-pink-station-id",
                        "demonstratesStationId", "network-pink-demonstrates-station-id",
                        "transferEdgeIds", "network-pink-transfer-edge-ids"
                );
                activePlaceholderPaths = Map.of(
                        "pinkReaderId", "readerId",
                        "pinkStationId", "stationId",
                        "pinkDemonstratesStationId", "demonstratesStationId",
                        "pinkTransferEdgeIds", "transferEdgeIds"
                );
            }
            case "", "serviceEdges" -> {
                activeControlIds = Map.of(
                        "edgeId", "network-service-edge-id",
                        "fromNodeId", "network-service-from-node-id",
                        "toNodeId", "network-service-to-node-id",
                        "serviceGroup", "network-service-service-group",
                        "zones", "network-service-zones",
                        "zoneSequence", "network-service-zone-sequence",
                        "weight", "network-service-weight",
                        "tariffAttributes", "network-service-tariff-attributes"
                );
                activePlaceholderPaths = Map.of(
                        "serviceEdgeId", "edgeId",
                        "serviceFromNodeId", "fromNodeId",
                        "serviceToNodeId", "toNodeId",
                        "serviceGroup", "serviceGroup",
                        "serviceZones", "zones",
                        "serviceZoneSequence", "zoneSequence",
                        "serviceWeight", "weight",
                        "serviceTariffAttributes", "tariffAttributes"
                );
            }
            default -> {
                activeControlIds = Map.of();
                activePlaceholderPaths = Map.of();
            }
        }
        String[] errorPlaceholders = {
                "serviceEdgeId", "serviceFromNodeId", "serviceToNodeId", "serviceGroup",
                "serviceZones", "serviceZoneSequence", "serviceWeight", "serviceTariffAttributes",
                "transferEdgeId", "transferInterchangeName", "transferFromNodeId", "transferToNodeId",
                "transferWeight", "pinkReaderId", "pinkStationId", "pinkDemonstratesStationId",
                "pinkTransferEdgeIds"
        };
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, activeControlIds);
        renderHtml(response, "admin-fare-data-draft-network-links.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()), Map.entry("draftUrlPart", urlPart(draftId)),
                Map.entry("displayName", draft.displayName()), Map.entry("edgeId", values.value("edgeId")),
                Map.entry("serviceGroup", values.value("serviceGroup")), Map.entry("zones", values.value("zones")),
                Map.entry("zoneSequence", values.value("zoneSequence")), Map.entry("weight", values.value("weight")),
                Map.entry("tariffAttributes", values.value("tariffAttributes")),
                Map.entry("interchangeName", values.value("interchangeName")),
                Map.entry("readerId", values.value("readerId")), Map.entry("transferEdgeIds", values.value("transferEdgeIds")),
                Map.entry("serviceDirectionalChecked", values.checkedAttribute("directional", false)),
                Map.entry("transferDirectionalChecked", values.checkedAttribute("directional", false)),
                Map.entry("requiresTapChecked", values.checkedAttribute("requiresTap", false)),
                Map.entry("serviceInServiceChecked", values.checkedAttribute("inService", true)),
                Map.entry("transferInServiceChecked", values.checkedAttribute("inService", true)),
                Map.entry("pinkInServiceChecked", values.checkedAttribute("inService", true))
        ), trustedWithFormAwareFieldErrors(Map.ofEntries(
                Map.entry("serviceEdges", adminServiceEdgesFragment(draftId, context.session().csrfToken(), services.adminFareDataDraftService().draftServiceEdges(draftId))),
                Map.entry("transferEdges", adminTransferEdgesFragment(draftId, context.session().csrfToken(), services.adminFareDataDraftService().draftTransferEdges(draftId))),
                Map.entry("pinkReaders", adminPinkReadersFragment(draftId, context.session().csrfToken(), services.adminFareDataDraftService().draftPinkReaders(draftId))),
                Map.entry("fromNodeOptions", adminNetworkNodeOptionsFragment(services.adminFareDataDraftService().draftNetworkNodes(draftId), values.value("fromNodeId"))),
                Map.entry("toNodeOptions", adminNetworkNodeOptionsFragment(services.adminFareDataDraftService().draftNetworkNodes(draftId), values.value("toNodeId"))),
                Map.entry("stationOptions", adminFareDataDraftStationOptionsFragment(services.adminFareDataDraftService().draftStations(draftId), values.value("stationId"))),
                Map.entry("demonstratesStationOptions", adminFareDataDraftStationOptionsFragment(services.adminFareDataDraftService().draftStations(draftId), values.value("demonstratesStationId")))
        ), errors, errorPlaceholders, activePlaceholderPaths));
    }

    private void postAdminFareDataDraftNetworkLink(
            HttpServletRequest request, HttpServletResponse response, String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) return;
        if (!csrfValid(request, context.get().session())) { response.sendError(HttpServletResponse.SC_FORBIDDEN); return; }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) { response.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
        String kind = param(request, "networkKind");
        AdminFormValues values = networkLinkFormValues(request);
        AdminSubmissionResult<?> result;
        if (checkbox(request, "delete")) {
            result = services.adminFareDataDraftService().deleteNetworkLink(draftId, values, Instant.now());
        } else if (kind.equals("serviceEdges")) {
            result = services.adminFareDataDraftService().upsertServiceEdge(
                    draftId, identifierParam(request, "edgeId"), identifierParam(request, "fromNodeId"), identifierParam(request, "toNodeId"),
                    checkbox(request, "directional"), identifierParam(request, "serviceGroup"), param(request, "zones"),
                    param(request, "zoneSequence"), param(request, "weight"), param(request, "tariffAttributes"),
                    checkbox(request, "inService"), Instant.now());
        } else if (kind.equals("transferEdges")) {
            result = services.adminFareDataDraftService().upsertTransferEdge(
                    draftId, identifierParam(request, "edgeId"), param(request, "interchangeName"), identifierParam(request, "fromNodeId"),
                    identifierParam(request, "toNodeId"), checkbox(request, "directional"), checkbox(request, "requiresTap"),
                    param(request, "weight"), checkbox(request, "inService"), Instant.now());
        } else if (kind.equals("pinkReaders")) {
            result = services.adminFareDataDraftService().upsertPinkReader(
                    draftId, identifierParam(request, "readerId"), identifierParam(request, "stationId"),
                    identifierParam(request, "demonstratesStationId"), param(request, "transferEdgeIds"),
                    checkbox(request, "inService"), Instant.now());
        } else {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST); return;
        }
        if (result.accepted()) { redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/network-links"); return; }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        renderAdminFareDataDraftNetworkLinks(response, context.get(), draft.get(), result.messages(), values);
    }

    private void renderAdminFareDataDraftCapIdentities(
            HttpServletResponse response, AdminContext context, AdminFareDataDraft draft,
            List<AdminValidationMessage> messages, AdminFormValues values
    ) throws IOException {
        String window = values.value("accountingWindow");
        String[] fields = {
                "identityId", "accountingWindow", "ruleId", "overrideDate", "overrideReason",
                "eligibleJourneys", "calendarSelectors", "startRailwayTime", "endRailwayTime",
                "farePeakStatuses", "originStationIds", "originStationGroupIds", "reason"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "cap-identity", fields);
        renderHtml(response, "admin-fare-data-draft-cap-identities.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()), Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()), Map.entry("identityId", values.value("identityId")),
                Map.entry("ruleId", values.value("ruleId")), Map.entry("overrideDate", values.value("overrideDate")),
                Map.entry("overrideReason", values.value("overrideReason")), Map.entry("eligibleJourneys", values.value("eligibleJourneys")),
                Map.entry("calendarSelectors", values.value("calendarSelectors")), Map.entry("startRailwayTime", values.value("startRailwayTime")),
                Map.entry("endRailwayTime", values.value("endRailwayTime")), Map.entry("farePeakStatuses", values.value("farePeakStatuses")),
                Map.entry("originStationIds", values.value("originStationIds")), Map.entry("originStationGroupIds", values.value("originStationGroupIds")),
                Map.entry("reason", values.value("reason")), Map.entry("zonalChecked", values.checkedAttribute("zonal", true)),
                Map.entry("railwayDaySelected", window.isBlank() || window.equals("RAILWAY_DAY") ? "selected" : ""),
                Map.entry("railwayWeekSelected", window.equals("RAILWAY_WEEK") ? "selected" : "")
        ), trustedWithFieldErrors(Map.of(
                "previousAccountingWindow", previousOption(window, "RAILWAY_DAY", "RAILWAY_WEEK"),
                "capRules", adminCapRulesFragment(
                        draft.draftId(), context.session().csrfToken(),
                        services.adminFareDataDraftService().draftCapRules(draft.draftId())
                )
        ), errors, fields));
    }

    private void postAdminFareDataDraftCapIdentity(
            HttpServletRequest request, HttpServletResponse response, String draftId
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) return;
        if (!csrfValid(request, context.get().session())) { response.sendError(HttpServletResponse.SC_FORBIDDEN); return; }
        Optional<AdminFareDataDraft> draft = services.adminFareDataDraftService().draft(draftId);
        if (draft.isEmpty()) { response.sendError(HttpServletResponse.SC_NOT_FOUND); return; }
        AdminFormValues values = capRuleFormValues(request); AdminSubmissionResult<?> result;
        if (checkbox(request, "deleteRule") || checkbox(request, "deleteIdentity")) {
            result = services.adminFareDataDraftService().deleteCapConfiguration(draftId, values, Instant.now());
        } else {
            result = services.adminFareDataDraftService().upsertCapRule(
                    draftId, identifierParam(request, "identityId"), param(request, "accountingWindow"), checkbox(request, "zonal"),
                    identifierParam(request, "ruleId"), param(request, "overrideDate"), param(request, "overrideReason"),
                    param(request, "eligibleJourneys"), param(request, "calendarSelectors"), param(request, "startRailwayTime"),
                    param(request, "endRailwayTime"), param(request, "farePeakStatuses"), param(request, "originStationIds"),
                    param(request, "originStationGroupIds"), param(request, "reason"), Instant.now());
        }
        if (result.accepted()) { redirect(request, response, "/admin/fare-data/drafts/" + urlPart(draftId) + "/cap-identities"); return; }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        renderAdminFareDataDraftCapIdentities(response, context.get(), draft.get(), result.messages(), values);
    }

    private void renderAdminFareDataDraftStationGroups(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, STATION_GROUP_FIELD_IDS);
        renderHtml(response, "admin-fare-data-draft-station-groups.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftId", draft.draftId(),
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "groupId", formValues.value("groupId"),
                "purpose", formValues.value("purpose"),
                "stationIds", formValues.value("stationIds")
        ), Map.ofEntries(
                Map.entry("groups", adminFareDataDraftStationGroupsFragment(
                        draft.draftId(),
                        services.adminFareDataDraftService().draftStationGroups(draft.draftId())
                )),
                Map.entry("stationOptions", adminFareDataDraftStationOptionsFragment(
                        services.adminFareDataDraftService().draftStations(draft.draftId())
                )),
                Map.entry("defects", errors.summaryFragment()),
                Map.entry("groupIdAttributes", errors.attributesFor("groupId")),
                Map.entry("groupIdError", errors.inlineFragmentFor("groupId")),
                Map.entry("purposeAttributes", errors.attributesFor("purpose")),
                Map.entry("purposeError", errors.inlineFragmentFor("purpose")),
                Map.entry("stationIdsAttributes", errors.attributesFor("stationIds")),
                Map.entry("stationIdsError", errors.inlineFragmentFor("stationIds"))
        ));
    }

    private void renderAdminFareDataDraftNetworkNodes(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {"nodeId", "stationId", "kind"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "network-node", fields);
        renderHtml(response, "admin-fare-data-draft-network-nodes.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "originalNodeId", formValues.value("originalNodeId"),
                "nodeId", formValues.value("nodeId"),
                "kind", formValues.value("kind"),
                "inServiceChecked", formValues.checkedAttribute("inService", true)
        ), trustedWithFieldErrors(Map.of(
                "networkNodes", adminFareDataDraftNetworkNodesFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftNetworkNodes(draft.draftId())
                ),
                "stationOptions", adminFareDataDraftStationOptionsFragment(
                        services.adminFareDataDraftService().draftStations(draft.draftId()),
                        formValues.value("stationId")
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftFareScales(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues fareScaleFormValues,
            AdminFormValues ruleFormValues
    ) throws IOException {
        List<AdminFareDataDraftFareScale> fareScales = services.adminFareDataDraftService().draftFareScales(draft.draftId());
        boolean ruleFormActive = ruleFormValues.submitted();
        Map<String, String> controlIds = ruleFormActive
                ? Map.of(
                        "ruleId", "fare-scale-rule-rule-id",
                        "fareScaleId", "fare-scale-rule-fare-scale-id",
                        "priority", "fare-scale-rule-priority",
                        "requiredAnyAttributes", "fare-scale-rule-required-any-attributes",
                        "requiredAllAttributes", "fare-scale-rule-required-all-attributes",
                        "permittedAttributes", "fare-scale-rule-permitted-attributes"
                )
                : Map.of(
                        "fareScaleId", "fare-scale-fare-scale-id",
                        "displayName", "fare-scale-display-name",
                        "family", "fare-scale-family"
                );
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, controlIds);
        Map<String, String> activePlaceholders = ruleFormActive
                ? Map.of(
                        "ruleId", "ruleId",
                        "ruleFareScaleId", "fareScaleId",
                        "priority", "priority",
                        "requiredAnyAttributes", "requiredAnyAttributes",
                        "requiredAllAttributes", "requiredAllAttributes",
                        "permittedAttributes", "permittedAttributes"
                )
                : Map.of(
                        "fareScaleId", "fareScaleId",
                        "displayName", "displayName",
                        "family", "family"
                );
        String[] placeholders = {
                "fareScaleId", "displayName", "family", "ruleId", "ruleFareScaleId", "priority",
                "requiredAnyAttributes", "requiredAllAttributes", "permittedAttributes"
        };
        renderHtml(response, "admin-fare-data-draft-fare-scales.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("fareScaleId", fareScaleFormValues.value("fareScaleId")),
                Map.entry("fareScaleName", fareScaleFormValues.value("displayName")),
                Map.entry("family", fareScaleFormValues.value("family")),
                Map.entry("ruleId", ruleFormValues.value("ruleId")),
                Map.entry("priority", ruleFormValues.value("priority")),
                Map.entry("requiredAnyAttributes", ruleFormValues.value("requiredAnyAttributes")),
                Map.entry("requiredAllAttributes", ruleFormValues.value("requiredAllAttributes")),
                Map.entry("permittedAttributes", ruleFormValues.value("permittedAttributes"))
        ), trustedWithFormAwareFieldErrors(Map.of(
                "fareScales", adminFareDataDraftFareScalesFragment(draft.draftId(), fareScales),
                "fareScaleRules", adminFareDataDraftFareScaleRulesFragment(
                        draft.draftId(),
                        services.adminFareDataDraftService().draftFareScaleRules(draft.draftId())
                ),
                "fareScaleOptions", adminFareDataDraftFareScaleOptionsFragment(
                        fareScales,
                        ruleFormValues.value("ruleFareScaleId")
                )
        ), errors, placeholders, activePlaceholders));
    }

    private void renderAdminFareDataDraftRouteEvidence(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            AdminFareDataDraftRouteCandidate candidate,
            List<AdminValidationMessage> messages,
            AdminFormValues groupFormValues,
            AdminFormValues requirementFormValues
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        List<AdminFareDataDraftRouteEvidenceGroup> groups = services.adminFareDataDraftService()
                .draftRouteEvidenceGroups(draft.draftId(), candidate.candidateId());
        boolean editingGroup = !groupFormValues.value("groupIndex").isBlank();
        boolean editingRequirement = !requirementFormValues.value("originalRequirementIndex").isBlank();
        boolean requirementFormActive = requirementFormValues.submitted();
        Map<String, String> controlIds = requirementFormActive
                ? Map.of(
                        "requirementGroupIndex", "route-evidence-requirement-group-index",
                        "stationId", "route-evidence-requirement-station-id",
                        "methods", "route-evidence-requirement-methods"
                )
                : Map.of(
                        "groupId", "route-evidence-group-id",
                        "evidenceStationId", "route-evidence-group-station-id",
                        "evidenceMethods", "route-evidence-group-methods"
                );
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, controlIds);
        String[] errorPlaceholders = {
                "groupId", "requirementGroupIndex", "requirementStationId", "requirementMethods"
        };
        Map<String, String> activePlaceholderPaths = requirementFormActive
                ? Map.of(
                        "requirementGroupIndex", "requirementGroupIndex",
                        "requirementStationId", "stationId",
                        "requirementMethods", "methods"
                )
                : Map.of("groupId", "groupId");
        renderHtml(response, "admin-fare-data-draft-route-evidence.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("candidateUrlPart", urlPart(candidate.candidateId())),
                Map.entry("candidateId", candidate.candidateId()),
                Map.entry("candidateDescription", candidate.description()),
                Map.entry("routingType", candidate.routingType()),
                Map.entry("groupHeading", editingGroup ? "Update evidence group" : "Create evidence group"),
                Map.entry("groupButtonLabel", editingGroup ? "Save group" : "Create group"),
                Map.entry("groupIndex", groupFormValues.value("groupIndex")),
                Map.entry("groupId", groupFormValues.value("groupId")),
                Map.entry("requirementHeading", editingRequirement ? "Update evidence requirement" : "Add evidence requirement"),
                Map.entry("requirementButtonLabel", editingRequirement ? "Save requirement" : "Add requirement"),
                Map.entry("originalRequirementGroupIndex", requirementFormValues.value("originalRequirementGroupIndex")),
                Map.entry("originalRequirementIndex", requirementFormValues.value("originalRequirementIndex")),
                Map.entry("osiChecked", requirementFormValues.checkedAttribute("osi", false)),
                Map.entry("continuationEntryAsOsiChecked", requirementFormValues.checkedAttribute("continuationEntryAsOsi", false)),
                Map.entry("pinkReaderChecked", requirementFormValues.checkedAttribute("pinkReader", false)),
                Map.entry("requiredEvidenceChecked", requirementFormValues.checkedAttribute("requiredEvidence", true))
        ), trustedWithFormAwareFieldErrors(Map.of(
                "evidenceGroups", adminFareDataDraftRouteEvidenceGroupsFragment(draft.draftId(), candidate.candidateId(), groups),
                "groupInitialRequirementFields", editingGroup
                        ? ""
                        : adminFareDataDraftRouteEvidenceInitialRequirementFields(stations, groupFormValues, errors),
                "requirementGroupOptions", adminFareDataDraftRouteEvidenceGroupOptionsFragment(
                        groups, requirementFormValues.value("requirementGroupIndex")
                ),
                "requirementStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, requirementFormValues.value("stationId")
                )
        ), errors, errorPlaceholders, activePlaceholderPaths));
    }

    private void renderAdminFareDataDraftRoutePricing(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftRouteCandidate> candidates = services.adminFareDataDraftService()
                .draftRouteCandidates(draft.draftId());
        List<AdminFareDataDraftFareScale> fareScales = services.adminFareDataDraftService()
                .draftFareScales(draft.draftId());
        String[] fields = {
                "candidateId", "discount", "peakStatus", "pricingType", "fareScaleId", "zones",
                "amountPence", "fareSource"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "route-pricing", fields);
        renderHtml(response, "admin-fare-data-draft-route-pricing.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("rowKey", formValues.value("rowKey")),
                Map.entry("discount", formValues.value("discount")),
                Map.entry("zones", formValues.value("zones")),
                Map.entry("amountPence", formValues.value("amountPence")),
                Map.entry("fareSource", formValues.value("fareSource")),
                Map.entry("peakSelected", formValues.selectedAttribute("peakStatus", "PEAK")),
                Map.entry("offPeakSelected", formValues.selectedAttribute("peakStatus", "OFF_PEAK")),
                Map.entry("fareTableReferenceSelected",
                        formValues.selectedAttribute("pricingType", "FARE_TABLE_REFERENCE")),
                Map.entry("fixedAmountOverrideSelected",
                        formValues.selectedAttribute("pricingType", "FIXED_AMOUNT_OVERRIDE"))
        ), trustedWithFieldErrors(Map.of(
                "previousPeakStatus", previousOption(formValues.value("peakStatus"), "PEAK", "OFF_PEAK"),
                "previousPricingType", previousOption(
                        formValues.value("pricingType"), "FARE_TABLE_REFERENCE", "FIXED_AMOUNT_OVERRIDE"),
                "routePricingRows", adminFareDataDraftRoutePricingFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftRoutePricing(draft.draftId())
                ),
                "candidateOptions", adminFareDataDraftRouteCandidateOptionsFragment(
                        candidates, formValues.value("candidateId")
                ),
                "fareScaleOptions", adminFareDataDraftRoutePricingFareScaleOptionsFragment(
                        fareScales, formValues.value("fareScaleId")
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftRouteCandidates(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        List<AdminFareDataDraftRouteDescription> routes = services.adminFareDataDraftService()
                .draftRouteDescriptions(draft.draftId());
        List<AdminFareDataDraftFareScale> fareScales = services.adminFareDataDraftService().draftFareScales(draft.draftId());
        String[] fields = {
                "candidateId", "originStationId", "destinationStationId", "routeId", "routingType",
                "initialEvidenceStationId", "initialEvidenceMethod", "description", "zones", "zoneSequence",
                "lowZone", "highZone", "fareScaleId", "tariffAttributes", "pathSignature", "enRouteStationIds", "source"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "route-candidate", fields);
        renderHtml(response, "admin-fare-data-draft-route-candidates.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("originalCandidateId", formValues.value("originalCandidateId")),
                Map.entry("candidateId", formValues.value("candidateId")),
                Map.entry("description", formValues.value("description")),
                Map.entry("zones", formValues.value("zones")),
                Map.entry("zoneSequence", formValues.value("zoneSequence")),
                Map.entry("lowZone", formValues.value("lowZone")),
                Map.entry("highZone", formValues.value("highZone")),
                Map.entry("tariffAttributes", formValues.value("tariffAttributes")),
                Map.entry("pathSignature", formValues.value("pathSignature")),
                Map.entry("enRouteStationIds", formValues.value("enRouteStationIds")),
                Map.entry("defaultSelected", formValues.selectedAttribute("routingType", "DEFAULT")),
                Map.entry("alternativeSelected", formValues.selectedAttribute("routingType", "ALTERNATIVE")),
                Map.entry("operatorTableSelected", formValues.selectedAttribute("source", "OPERATOR_TABLE")),
                Map.entry("generatedSelected", formValues.selectedAttribute("source", "GENERATED")),
                Map.entry("manualSelected", formValues.selectedAttribute("source", "MANUAL"))
        ), trustedWithFieldErrors(Map.of(
                "previousRoutingType", previousOption(formValues.value("routingType"), "DEFAULT", "ALTERNATIVE"),
                "previousSource", previousOption(formValues.value("source"), "OPERATOR_TABLE", "GENERATED", "MANUAL"),
                "routeCandidates", adminFareDataDraftRouteCandidatesFragment(
                        draft.draftId(),
                        services.adminFareDataDraftService().draftRouteCandidates(draft.draftId())
                ),
                "originStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("originStationId")
                ),
                "destinationStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("destinationStationId")
                ),
                "routeDescriptionOptions", adminFareDataDraftRouteDescriptionOptionsFragment(
                        routes, formValues.value("routeId")
                ),
                "fareScaleOptions", adminFareDataDraftOptionalFareScaleOptionsFragment(
                        fareScales, formValues.value("fareScaleId")
                ),
                "initialEvidenceFields", formValues.value("originalCandidateId").isBlank()
                        ? adminFareDataDraftInitialEvidenceFields(stations, formValues, errors)
                        : ""
        ), errors, fields));
    }

    private void renderAdminFareDataDraftRouteDescriptions(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {"routeId", "operatorCode", "description", "displayPriority"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "route-description", fields);
        renderHtml(response, "admin-fare-data-draft-route-descriptions.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "originalRouteId", formValues.value("originalRouteId"),
                "routeId", formValues.value("routeId"),
                "operatorCode", formValues.value("operatorCode"),
                "description", formValues.value("description"),
                "displayPriority", formValues.value("displayPriority"),
                "defaultChecked", formValues.checkedAttribute("defaultRoute", false)
        ), trustedWithFieldErrors(Map.of(
                "routeDescriptions", adminFareDataDraftRouteDescriptionsFragment(
                        draft.draftId(),
                        services.adminFareDataDraftService().draftRouteDescriptions(draft.draftId())
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftSurfaceFares(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues fareFormValues,
            AdminFormValues policyFormValues
    ) throws IOException {
        boolean defaultBus = !fareFormValues.submitted() || fareFormValues.value("mode").isBlank();
        String[] fields = {
                "hopperWindowSeconds", "tramEligibleTravelcardZones", "mode", "discount", "amountPence"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "surface-fare", fields);
        renderHtml(response, "admin-fare-data-draft-surface-fares.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("rowKey", fareFormValues.value("rowKey")),
                Map.entry("discount", fareFormValues.value("discount")),
                Map.entry("amountPence", fareFormValues.value("amountPence")),
                Map.entry("busSelected", defaultBus
                        ? "selected"
                        : fareFormValues.selectedAttribute("mode", "BUS")),
                Map.entry("tramSelected", fareFormValues.selectedAttribute("mode", "TRAM")),
                Map.entry("hopperWindowSeconds", policyFormValues.value("hopperWindowSeconds")),
                Map.entry("tramEligibleTravelcardZones",
                        policyFormValues.value("tramEligibleTravelcardZones"))
        ), trustedWithFieldErrors(Map.of(
                "previousMode", previousOption(fareFormValues.value("mode"), "BUS", "TRAM"),
                "busTramFares", adminFareDataDraftBusTramFaresFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftBusTramFares(draft.draftId())
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftMjtOverrides(
            HttpServletResponse response, AdminContext context, AdminFareDataDraft draft,
            String message, List<AdminValidationMessage> messages, AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        boolean defaultCategory = !formValues.submitted() || formValues.value("timeCategory").isBlank();
        String[] fields = {"originStationId", "destinationStationId", "timeCategory", "durationSeconds", "reason"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "mjt-override", fields);
        renderHtml(response, "admin-fare-data-draft-mjt-overrides.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()), Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())), Map.entry("displayName", draft.displayName()),
                Map.entry("durationSeconds", formValues.value("durationSeconds")),
                Map.entry("reason", formValues.value("reason")),
                Map.entry("weekdayDaytimeSelected", defaultCategory
                        ? "selected" : formValues.selectedAttribute("timeCategory", "WEEKDAY_DAYTIME")),
                Map.entry("weekdayEveningSelected",
                        formValues.selectedAttribute("timeCategory", "WEEKDAY_EVENING_SATURDAY")),
                Map.entry("sundayHolidaySelected",
                        formValues.selectedAttribute("timeCategory", "SUNDAY_PUBLIC_HOLIDAY"))
        ), trustedWithFieldErrors(Map.of(
                "previousTimeCategory", previousOption(
                        formValues.value("timeCategory"), "WEEKDAY_DAYTIME", "WEEKDAY_EVENING_SATURDAY", "SUNDAY_PUBLIC_HOLIDAY"),
                "overrides", adminFareDataDraftMjtOverridesFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftMjtOverrides(draft.draftId())),
                "originStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("originStationId")),
                "destinationStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("destinationStationId"))
        ), errors, fields));
    }

    private void renderAdminFareDataDraftMjtPolicy(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {
                "profile", "baseChunkSeconds", "weekdayDaytimeBaseExtraSeconds",
                "weekdayEveningSaturdayMultiplier", "sundayPublicHolidayMultiplier", "roundUpToSeconds",
                "dualZonedStationExtraChunks", "beyondZoneNineStrategy", "minimumAllowanceSeconds"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "mjt-policy", fields);
        renderHtml(response, "admin-fare-data-draft-mjt-policy.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("profile", formValues.value("profile")),
                Map.entry("baseChunkSeconds", formValues.value("baseChunkSeconds")),
                Map.entry("weekdayDaytimeBaseExtraSeconds", formValues.value("weekdayDaytimeBaseExtraSeconds")),
                Map.entry("weekdayEveningSaturdayMultiplier", formValues.value("weekdayEveningSaturdayMultiplier")),
                Map.entry("sundayPublicHolidayMultiplier", formValues.value("sundayPublicHolidayMultiplier")),
                Map.entry("roundUpToSeconds", formValues.value("roundUpToSeconds")),
                Map.entry("dualZonedStationExtraChunks", formValues.value("dualZonedStationExtraChunks")),
                Map.entry("highestRouteChecked",
                        formValues.checkedAttribute("useHighestReasonableRouteChunkCount", false)),
                Map.entry("zonalChunksChecked", formValues.checkedAttribute("zonesOneToNineUseZonalChunks", false)),
                Map.entry("beyondZoneNineStrategy", formValues.value("beyondZoneNineStrategy")),
                Map.entry("minimumAllowanceSeconds", formValues.value("minimumAllowanceSeconds"))
        ), trustedWithFieldErrors(Map.of(), errors, fields));
    }

    private void renderAdminFareDataDraftRouteGenerationPolicy(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {
                "defaultPathStrategy", "alternativePathStrategy", "reasonablenessStrategy",
                "maxAlternatives", "maxWeightRatioToDefault", "maxAdditionalTransfers", "maxOsiLinks"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "route-policy", fields);
        renderHtml(response, "admin-fare-data-draft-route-generation-policy.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("lowestWeightSelected",
                        formValues.selectedAttribute("defaultPathStrategy", "LOWEST_WEIGHT")),
                Map.entry("boundedShortestSelected",
                        formValues.selectedAttribute("alternativePathStrategy", "BOUNDED_K_SHORTEST")),
                Map.entry("configuredBoundsSelected",
                        formValues.selectedAttribute("reasonablenessStrategy", "CONFIGURED_BOUNDS")),
                Map.entry("maxAlternatives", formValues.value("maxAlternatives")),
                Map.entry("maxWeightRatioToDefault", formValues.value("maxWeightRatioToDefault")),
                Map.entry("maxAdditionalTransfers", formValues.value("maxAdditionalTransfers")),
                Map.entry("maxOsiLinks", formValues.value("maxOsiLinks")),
                Map.entry("requireEvidenceChecked",
                        formValues.checkedAttribute("requireObservableEvidenceForAlternativeFare", true)),
                Map.entry("collapseEquivalentChecked",
                        formValues.checkedAttribute("collapseEquivalentFareCandidates", true))
        ), trustedWithFieldErrors(Map.of(
                "previousDefaultPathStrategy", previousOption(formValues.value("defaultPathStrategy"), "LOWEST_WEIGHT"),
                "previousAlternativePathStrategy", previousOption(
                        formValues.value("alternativePathStrategy"), "BOUNDED_K_SHORTEST"),
                "previousReasonablenessStrategy", previousOption(
                        formValues.value("reasonablenessStrategy"), "CONFIGURED_BOUNDS")
        ), errors, fields));
    }

    private void renderAdminFareDataDraftMjtExtraChunks(
            HttpServletResponse response, AdminContext context, AdminFareDataDraft draft,
            String message, List<AdminValidationMessage> messages, AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        String[] fields = {"originStationId", "destinationStationId", "chunks", "reason"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "mjt-extra", fields);
        renderHtml(response, "admin-fare-data-draft-mjt-extra-chunks.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()), Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())), Map.entry("displayName", draft.displayName()),
                Map.entry("chunks", formValues.value("chunks")), Map.entry("reason", formValues.value("reason"))
        ), trustedWithFieldErrors(Map.of(
                "extraChunks", adminFareDataDraftMjtExtraChunksFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftMjtExtraChunks(draft.draftId())),
                "originStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("originStationId")),
                "destinationStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("destinationStationId"))
        ), errors, fields));
    }

    private void renderAdminFareDataDraftStationCharges(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues,
            StationChargeEditor editor
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        List<AdminFareDataDraftStationCharge> charges = switch (editor) {
            case ENTRY -> services.adminFareDataDraftService().draftEntryCharges(draft.draftId());
            case NO_ENTRY_EXIT -> services.adminFareDataDraftService().draftNoEntryExitCharges(draft.draftId());
        };
        String[] fields = {"stationId", "discount", "peakStatus", "chargePence", "thresholdPence"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "station-charge", fields);
        renderHtml(response, "admin-fare-data-draft-station-charges.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("pageTitle", editor.heading),
                Map.entry("heading", editor.heading),
                Map.entry("listHeading", editor.listHeading),
                Map.entry("formHeading", editor.formHeading),
                Map.entry("collectionPath", editor.collectionPath),
                Map.entry("saveLabel", editor.saveLabel),
                Map.entry("rowKey", formValues.value("rowKey")),
                Map.entry("discount", formValues.value("discount")),
                Map.entry("chargePence", formValues.value("chargePence")),
                Map.entry("thresholdPence", formValues.value("thresholdPence")),
                Map.entry("peakSelected", formValues.selectedAttribute("peakStatus", "PEAK")),
                Map.entry("offPeakSelected", formValues.selectedAttribute("peakStatus", "OFF_PEAK"))
        ), trustedWithFieldErrors(Map.of(
                "previousPeakStatus", previousOption(formValues.value("peakStatus"), "PEAK", "OFF_PEAK"),
                "stationCharges", adminFareDataDraftStationChargesFragment(draft.draftId(), charges, editor),
                "stationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("stationId")
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftStationPairFares(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        String[] fields = {
                "fareId", "originStationId", "destinationStationId", "discount", "peakStatus", "amountPence"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "station-pair-fare", fields);
        renderHtml(response, "admin-fare-data-draft-station-pair-fares.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("rowKey", formValues.value("rowKey")),
                Map.entry("fareId", formValues.value("fareId")),
                Map.entry("discount", formValues.value("discount")),
                Map.entry("amountPence", formValues.value("amountPence")),
                Map.entry("peakSelected", formValues.selectedAttribute("peakStatus", "PEAK")),
                Map.entry("offPeakSelected", formValues.selectedAttribute("peakStatus", "OFF_PEAK"))
        ), trustedWithFieldErrors(Map.of(
                "previousPeakStatus", previousOption(formValues.value("peakStatus"), "PEAK", "OFF_PEAK"),
                "stationPairFares", adminFareDataDraftStationPairFaresFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftStationPairFares(draft.draftId())
                ),
                "originStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("originStationId")
                ),
                "destinationStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("destinationStationId")
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftCapLevels(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {"capIdentityId", "zones", "discount", "amountPence"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "cap-level", fields);
        renderHtml(response, "admin-fare-data-draft-cap-levels.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "originalRowKey", formValues.value("originalRowKey"),
                "zones", formValues.value("zones"),
                "discount", formValues.value("discount"),
                "amountPence", formValues.value("amountPence")
        ), trustedWithFieldErrors(Map.of(
                "capLevels", adminFareDataDraftCapLevelsFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftCapLevels(draft.draftId())
                ),
                "capIdentityOptions", adminFareDataDraftCapIdentityOptionsFragment(
                        services.adminFareDataDraftService().draftCapIdentityOptions(draft.draftId()),
                        formValues.value("capIdentityId")
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftPublicHolidays(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        String[] fields = {"date"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "public-holiday", fields);
        renderHtml(response, "admin-fare-data-draft-public-holidays.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "draftUrlPart", urlPart(draft.draftId()),
                "displayName", draft.displayName(),
                "date", formValues.value("date")
        ), trustedWithFieldErrors(Map.of(
                "publicHolidays", adminFareDataDraftPublicHolidaysFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftPublicHolidays(draft.draftId())
                )
        ), errors, fields));
    }

    private void renderAdminFareDataDraftOsiLinks(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftStation> stations = services.adminFareDataDraftService().draftStations(draft.draftId());
        String[] fields = {
                "osiId", "fromStationId", "toStationId", "fromDeviceIds", "toDeviceIds", "windowSeconds", "weight", "demonstratesStationIds"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "osi-link", fields);
        Map<String, String> trustedValues = new LinkedHashMap<>(trustedWithFieldErrors(Map.of(
                "osiLinks", adminFareDataDraftOsiLinksFragment(
                        draft.draftId(), services.adminFareDataDraftService().draftOsiLinks(draft.draftId())
                ),
                "fromStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("fromStationId")
                ),
                "toStationOptions", adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("toStationId")
                )
        ), errors, fields));
        trustedValues.put("fromDeviceIdsAttributes", errors.attributesFor("fromDeviceIds", "osi-link-gateline-help"));
        trustedValues.put("toDeviceIdsAttributes", errors.attributesFor("toDeviceIds", "osi-link-gateline-help"));
        renderHtml(response, "admin-fare-data-draft-osi-links.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("originalOsiId", formValues.value("originalOsiId")),
                Map.entry("osiId", formValues.value("osiId")),
                Map.entry("fromDeviceIds", formValues.value("fromDeviceIds")),
                Map.entry("toDeviceIds", formValues.value("toDeviceIds")),
                Map.entry("windowSeconds", formValues.value("windowSeconds")),
                Map.entry("weight", formValues.value("weight")),
                Map.entry("demonstratesStationIds", formValues.value("demonstratesStationIds")),
                Map.entry("directionalChecked", formValues.checkedAttribute("directional", false)),
                Map.entry("routeDemonstrationEligibleChecked",
                        formValues.checkedAttribute("routeDemonstrationEligible", false)),
                Map.entry("inServiceChecked", formValues.checkedAttribute("inService", true))
        ), Map.copyOf(trustedValues));
    }

    private void renderAdminFareDataDraftFareTable(
            HttpServletResponse response,
            AdminContext context,
            AdminFareDataDraft draft,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        List<AdminFareDataDraftFareScale> fareScales = services.adminFareDataDraftService().draftFareScales(draft.draftId());
        List<AdminFareDataDraftFareTableEntry> entries = services.adminFareDataDraftService()
                .draftFareTableEntries(draft.draftId());
        String discountMode = formValues.value("discountMode").isBlank()
                ? "catalogue"
                : formValues.value("discountMode");
        String selectedDiscount = formValues.value("discountSelection");
        if (selectedDiscount.isBlank()) {
            selectedDiscount = formValues.value("discount");
        }
        if (selectedDiscount.isBlank()) {
            selectedDiscount = DiscountEntitlement.ADULT.value();
        }
        String amountPounds = formValues.value("amountPounds");
        if (amountPounds.isBlank() && !formValues.value("amountPence").isBlank()) {
            try {
                amountPounds = AdminMoneyInput.formatPence(Long.parseLong(formValues.value("amountPence")));
            } catch (IllegalArgumentException exception) {
                amountPounds = formValues.value("amountPence");
            }
        }
        Map<String, String> fieldIds = Map.of(
                "zones", "fare-table-zones",
                "fareScaleId", "fare-table-fare-scale",
                "discount", discountMode.equals("new")
                        ? "fare-table-new-discount-id"
                        : "fare-table-discount",
                "peakStatus", "fare-table-peak-status",
                "amountPounds", "fare-table-amount-pounds"
        );
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, fieldIds);
        renderHtml(response, "admin-fare-data-draft-fare-table.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("draftUrlPart", urlPart(draft.draftId())),
                Map.entry("displayName", draft.displayName()),
                Map.entry("rowKey", formValues.value("rowKey")),
                Map.entry("newDiscountId", formValues.value("newDiscountId")),
                Map.entry("amountPounds", amountPounds),
                Map.entry("catalogueDiscountModeChecked", discountMode.equals("new") ? "" : "checked"),
                Map.entry("newDiscountModeChecked", discountMode.equals("new") ? "checked" : ""),
                Map.entry("peakSelected", formValues.selectedAttribute("peakStatus", "PEAK")),
                Map.entry("offPeakSelected", formValues.selectedAttribute("peakStatus", "OFF_PEAK"))
        ), Map.ofEntries(
                Map.entry("previousPeak", messages.stream().anyMatch(error -> error.path().equals("peakStatus"))
                        ? unavailableOption(formValues.value("peakStatus")) : ""),
                Map.entry("fareTableEntries", adminFareDataDraftFareTableEntriesFragment(
                        draft.draftId(),
                        entries
                )),
                Map.entry("zoneCheckboxes", adminFareTableZoneCheckboxesFragment(formValues.value("zones"))),
                Map.entry("fareScaleOptions", adminFareDataDraftFareScaleOptionsFragment(
                        fareScales,
                        formValues.value("fareScaleId")
                )),
                Map.entry("discountOptions", adminFareDiscountOptionsFragment(
                        AdminFareDiscountOptions.build(
                                services.adminBackOfficeService().concessionClasses(),
                                entries
                        ),
                        selectedDiscount
                )),
                Map.entry("defects", errors.summaryFragment()),
                Map.entry("zonesAttributes", errors.attributesFor("zones")),
                Map.entry("zonesError", errors.inlineFragmentFor("zones")),
                Map.entry("fareScaleIdAttributes", errors.attributesFor("fareScaleId")),
                Map.entry("fareScaleIdError", errors.inlineFragmentFor("fareScaleId")),
                Map.entry("catalogueDiscountAttributes",
                        discountMode.equals("new") ? "" : errors.attributesFor("discount")),
                Map.entry("newDiscountAttributes",
                        discountMode.equals("new") ? errors.attributesFor("discount") : ""),
                Map.entry("discountError", errors.inlineFragmentFor("discount")),
                Map.entry("peakStatusAttributes", errors.attributesFor("peakStatus")),
                Map.entry("peakStatusError", errors.inlineFragmentFor("peakStatus")),
                Map.entry("amountPoundsAttributes", errors.attributesFor("amountPounds")),
                Map.entry("amountPoundsError", errors.inlineFragmentFor("amountPounds"))
        ));
    }

    private void postAdminTravelcard(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = travelcardFormValues(request);
        var validation = services.adminBackOfficeService().checkTravelcard(formValues);
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminTravelcards(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        try {
            services.adminBackOfficeService().upsertTravelcardProduct(
                    identifierParam(request, "productId"),
                    param(request, "displayName"),
                    param(request, "zones"),
                    param(request, "fare"),
                    param(request, "validityDays"),
                    checkbox(request, "available")
            );
            redirect(request, response, "/admin/travelcards");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminTravelcards(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void adminTravelcardGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> productId = pathId(path, "/admin/travelcards/", "/delete");
        if (productId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<TravelcardProductConfiguration> product = services.adminBackOfficeService().travelcardProducts().stream()
                .filter(candidate -> candidate.id().equals(productId.get()))
                .findFirst();
        if (product.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context.get(),
                "Travelcard product",
                product.get().id(),
                product.get().displayName() + " zones " + product.get().zoneCoverage().numbers(),
                "/admin/travelcards/" + urlPart(product.get().id()) + "/delete",
                "/admin/travelcards",
                ""
        );
    }

    private void adminTravelcardPost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> productId = pathId(path, "/admin/travelcards/", "/delete");
        if (productId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Travelcard product",
                    productId.get(),
                    "Deletion requires confirmation before the product is removed.",
                    "/admin/travelcards/" + urlPart(productId.get()) + "/delete",
                    "/admin/travelcards",
                    "Confirm deletion to remove this Travelcard product."
            );
            return;
        }
        try {
            services.adminBackOfficeService().deleteTravelcardProduct(productId.get());
            redirect(request, response, "/admin/travelcards");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminTravelcards(request, response, exception.getMessage());
        }
    }

    private void adminConcessions(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminConcessions(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminConcessions(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String[] fields = {
                "concessionClassId", "displayName", "discountEntitlement", "validityDays", "available"
        };
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "concession", fields);
        renderHtml(response, "admin-concessions.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "concessionClassId", formValues.value("concessionClassId"),
                "displayName", formValues.value("displayName"),
                "discountEntitlement", formValues.value("discountEntitlement"),
                "validityDays", formValues.value("validityDays"),
                "availableChecked", formValues.checkedAttribute("available", true)
        ), trustedWithFieldErrors(Map.of(
                "concessionClasses", adminConcessionClassesFragment(services.adminBackOfficeService().concessionClasses()),
                "discountOptions", adminReferenceOptionsFragment(
                        services.adminPublishedFareDataReferences().references(Instant.now()).discounts(),
                        formValues.value("discountEntitlement"), true
                )
        ), errors, fields));
    }

    private void postAdminConcession(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = concessionFormValues(request);
        var validation = services.adminBackOfficeService().checkConcession(formValues);
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminConcessions(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        try {
            services.adminBackOfficeService().upsertConcessionClass(
                    identifierParam(request, "concessionClassId"),
                    param(request, "displayName"),
                    identifierParam(request, "discountEntitlement"),
                    param(request, "validityDays"),
                    checkbox(request, "available")
            );
            redirect(request, response, "/admin/concessions");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminConcessions(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void adminConcessionGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> concessionClassId = pathId(path, "/admin/concessions/", "/delete");
        if (concessionClassId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<ConcessionClassConfiguration> concessionClass = services.adminBackOfficeService().concessionClasses().stream()
                .filter(candidate -> candidate.id().equals(concessionClassId.get()))
                .findFirst();
        if (concessionClass.isEmpty() || concessionClass.get().id().equals(DiscountEntitlement.ADULT.value())) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context.get(),
                "Concession class",
                concessionClass.get().id(),
                concessionClass.get().displayName() + " using " + concessionClass.get().discountEntitlement().value(),
                "/admin/concessions/" + urlPart(concessionClass.get().id()) + "/delete",
                "/admin/concessions",
                ""
        );
    }

    private void adminConcessionPost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> concessionClassId = pathId(path, "/admin/concessions/", "/delete");
        if (concessionClassId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Concession class",
                    concessionClassId.get(),
                    "Deletion requires confirmation before the class is removed.",
                    "/admin/concessions/" + urlPart(concessionClassId.get()) + "/delete",
                    "/admin/concessions",
                    "Confirm deletion to remove this concession class."
            );
            return;
        }
        try {
            services.adminBackOfficeService().deleteConcessionClass(concessionClassId.get());
            redirect(request, response, "/admin/concessions");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminConcessions(request, response, exception.getMessage());
        }
    }

    private void adminBusRoutes(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminBusRoutes(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminBusRoutes(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String[] fields = {"routeId", "displayName", "available"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "bus-route", fields);
        renderHtml(response, "admin-bus-routes.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "routeId", formValues.value("routeId"),
                "displayName", formValues.value("displayName"),
                "availableChecked", formValues.checkedAttribute("available", true)
        ), trustedWithFieldErrors(Map.of(
                "routes", adminBusRoutesFragment(services.surfaceTransportAdminService().busRoutes())
        ), errors, fields));
    }

    private void postAdminBusRoute(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = busRouteFormValues(request);
        var validation = services.surfaceTransportAdminService().checkBusRoute(formValues);
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminBusRoutes(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        try {
            services.surfaceTransportAdminService().upsertBusRoute(
                    param(request, "routeId"),
                    param(request, "displayName"),
                    checkbox(request, "available")
            );
            redirect(request, response, "/admin/bus-routes");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminBusRoutes(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void adminBusRouteGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> routeId = restrictedDeletionId(path, "/admin/bus-routes/");
        if (routeId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<BusRouteConfiguration> route = services.surfaceTransportAdminService().busRoutes().stream()
                .filter(candidate -> candidate.routeId().equals(routeId.get()))
                .findFirst();
        if (route.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context.get(),
                "Bus route",
                route.get().routeId(),
                route.get().displayName(),
                "/admin/bus-routes/" + urlPart(route.get().routeId()) + "/delete",
                "/admin/bus-routes",
                ""
        );
    }

    private void adminBusRoutePost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> routeId = restrictedDeletionId(path, "/admin/bus-routes/");
        if (routeId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Bus route",
                    routeId.get(),
                    "Deletion requires confirmation before the route is removed.",
                    "/admin/bus-routes/" + urlPart(routeId.get()) + "/delete",
                    "/admin/bus-routes",
                    "Confirm deletion to remove this bus route."
            );
            return;
        }
        try {
            services.surfaceTransportAdminService().deleteBusRoute(routeId.get());
            redirect(request, response, "/admin/bus-routes");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminBusRoutes(request, response, exception.getMessage());
        }
    }

    private void adminTramStops(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminTramStops(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminTramStops(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String[] fields = {"stopId", "displayName", "available"};
        AdminFieldErrorIndex errors = AdminFieldErrorIndex.forFields(messages, "tram-stop", fields);
        renderHtml(response, "admin-tram-stops.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "stopId", formValues.value("stopId"),
                "displayName", formValues.value("displayName"),
                "availableChecked", formValues.checkedAttribute("available", true)
        ), trustedWithFieldErrors(Map.of(
                "stops", adminTramStopsFragment(services.surfaceTransportAdminService().tramStops())
        ), errors, fields));
    }

    private void postAdminTramStop(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = tramStopFormValues(request);
        var validation = services.surfaceTransportAdminService().checkTramStop(formValues);
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminTramStops(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        try {
            services.surfaceTransportAdminService().upsertTramStop(
                    param(request, "stopId"),
                    param(request, "displayName"),
                    checkbox(request, "available")
            );
            redirect(request, response, "/admin/tram-stops");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminTramStops(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void adminTramStopGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> stopId = restrictedDeletionId(path, "/admin/tram-stops/");
        if (stopId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<TramStopConfiguration> stop = services.surfaceTransportAdminService().tramStops().stream()
                .filter(candidate -> candidate.stopId().equals(stopId.get()))
                .findFirst();
        if (stop.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context.get(),
                "Tram stop",
                stop.get().stopId(),
                stop.get().displayName(),
                "/admin/tram-stops/" + urlPart(stop.get().stopId()) + "/delete",
                "/admin/tram-stops",
                ""
        );
    }

    private void adminTramStopPost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> stopId = restrictedDeletionId(path, "/admin/tram-stops/");
        if (stopId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Tram stop",
                    stopId.get(),
                    "Deletion requires confirmation before the stop is removed.",
                    "/admin/tram-stops/" + urlPart(stopId.get()) + "/delete",
                    "/admin/tram-stops",
                    "Confirm deletion to remove this tram stop."
            );
            return;
        }
        try {
            services.surfaceTransportAdminService().deleteTramStop(stopId.get());
            redirect(request, response, "/admin/tram-stops");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminTramStops(request, response, exception.getMessage());
        }
    }

    private void adminDevices(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminDevices(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminDevices(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, DEVICE_FIELD_IDS);
        renderHtml(response, "admin-devices.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "configurationNumber", formValues.value("configurationNumber"),
                "displayLabel", formValues.value("displayLabel"),
                "stationId", formValues.value("stationId"),
                "busId", formValues.value("busId"),
                "routeId", formValues.value("routeId"),
                "driverSessionId", formValues.value("driverSessionId"),
                "farewiseJourneyId", formValues.value("farewiseJourneyId"),
                "acceptsOysterChecked", formValues.checkedAttribute("acceptsOyster", true)
        ), Map.ofEntries(
                Map.entry("devices", adminValidationDevicesFragment(
                        services.adminBackOfficeService().validationDeviceConfigurations()
                )),
                Map.entry("formOptions", validationDeviceFormOptionsFragment(formValues.value("form"))),
                Map.entry("modeOptions", validationDeviceModeOptionsFragment(formValues.value("mode"))),
                Map.entry("busRouteOptions", busRouteOptionsFragment(
                        services.surfaceTransportAdminService().busRoutes(), formValues.value("routeId"), true
                )),
                Map.entry("stationOptions", validationDeviceStationOptionsFragment(
                        services.adminPublishedFareDataReferences().references(Instant.now()).stations(),
                        services.surfaceTransportAdminService().tramStops(),
                        formValues.value("stationId")
                )),
                Map.entry("defects", errors.summaryFragment()),
                Map.entry("stationApplicability", ValidationDeviceFieldApplicability.markerAttributes(
                        ValidationDeviceFieldApplicability.FieldGroup.STATION
                )),
                Map.entry("busApplicability", ValidationDeviceFieldApplicability.markerAttributes(
                        ValidationDeviceFieldApplicability.FieldGroup.BUS_CONTEXT
                )),
                Map.entry("configurationNumberAttributes", errors.attributesFor("configurationNumber")),
                Map.entry("configurationNumberError", errors.inlineFragmentFor("configurationNumber")),
                Map.entry("formAttributes", errors.attributesFor("form")),
                Map.entry("formError", errors.inlineFragmentFor("form")),
                Map.entry("modeAttributes", errors.attributesFor("mode")),
                Map.entry("modeError", errors.inlineFragmentFor("mode")),
                Map.entry("displayLabelAttributes", errors.attributesFor("displayLabel")),
                Map.entry("displayLabelError", errors.inlineFragmentFor("displayLabel")),
                Map.entry("stationIdAttributes", errors.attributesFor("stationId")),
                Map.entry("stationIdError", errors.inlineFragmentFor("stationId")),
                Map.entry("busIdAttributes", errors.attributesFor("busId")),
                Map.entry("busIdError", errors.inlineFragmentFor("busId")),
                Map.entry("routeIdAttributes", errors.attributesFor("routeId")),
                Map.entry("routeIdError", errors.inlineFragmentFor("routeId")),
                Map.entry("driverSessionIdAttributes", errors.attributesFor("driverSessionId")),
                Map.entry("driverSessionIdError", errors.inlineFragmentFor("driverSessionId")),
                Map.entry("farewiseJourneyIdAttributes", errors.attributesFor("farewiseJourneyId")),
                Map.entry("farewiseJourneyIdError", errors.inlineFragmentFor("farewiseJourneyId")),
                Map.entry("acceptsOysterAttributes", errors.attributesFor("acceptsOyster")),
                Map.entry("acceptsOysterError", errors.inlineFragmentFor("acceptsOyster"))
        ));
    }

    private void postAdminDevice(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = deviceFormValues(request);
        var validation = services.adminBackOfficeService().checkDevice(formValues);
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminDevices(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        ValidationDeviceFieldApplicability applicability = ValidationDeviceFieldApplicability.selected(
                param(request, "form"), param(request, "mode")
        );
        ValidationDeviceFieldApplicability.SubmittedFields applicableFields = applicability.normalise(
                new ValidationDeviceFieldApplicability.SubmittedFields(
                        identifierParam(request, "stationId"),
                        param(request, "busId"),
                        param(request, "routeId"),
                        param(request, "driverSessionId"),
                        param(request, "farewiseJourneyId")
                )
        );
        try {
            services.adminBackOfficeService().upsertValidationDeviceConfiguration(
                    param(request, "configurationNumber"),
                    param(request, "form"),
                    param(request, "mode"),
                    applicableFields.stationId(),
                    param(request, "displayLabel"),
                    checkbox(request, "acceptsOyster"),
                    applicableFields.busId(),
                    applicableFields.routeId(),
                    applicableFields.driverSessionId(),
                    applicableFields.farewiseJourneyId()
            );
            redirect(request, response, "/admin/devices");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminDevices(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void adminDeviceGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> configurationNumber = restrictedDeletionId(path, "/admin/devices/");
        if (configurationNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<ValidationDeviceConfiguration> configuration = services.adminBackOfficeService().validationDeviceConfigurations().stream()
                .filter(candidate -> candidate.configurationNumber().equals(configurationNumber.get()))
                .findFirst();
        if (configuration.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context.get(),
                "Validation device configuration",
                configuration.get().configurationNumber(),
                configuration.get().displayLabel() + " " + configuration.get().form().label() + " / " + configuration.get().mode().label(),
                "/admin/devices/" + urlPart(configuration.get().configurationNumber()) + "/delete",
                "/admin/devices",
                ""
        );
    }

    private void adminDevicePost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> configurationNumber = restrictedDeletionId(path, "/admin/devices/");
        if (configurationNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Validation device configuration",
                    configurationNumber.get(),
                    "Deletion requires confirmation before the configuration is removed.",
                    "/admin/devices/" + urlPart(configurationNumber.get()) + "/delete",
                    "/admin/devices",
                    "Confirm deletion to remove this validation device configuration."
            );
            return;
        }
        try {
            services.adminBackOfficeService().deleteValidationDeviceConfiguration(configurationNumber.get());
            redirect(request, response, "/admin/devices");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminDevices(request, response, exception.getMessage());
        }
    }

    private void adminCustomers(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        renderHtml(response, "admin-customers.html", Map.of(), Map.of(
                "customers", adminCustomerAccountsFragment(services.adminBackOfficeService().customerAccounts())
        ));
    }

    private void adminCards(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        String cardNumber = identifierParam(request, "cardNumber");
        if (!cardNumber.isBlank()) {
            redirect(request, response, "/admin/cards/" + urlPart(cardNumber));
            return;
        }
        render(response, "admin-cards.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message
        ));
    }

    private void adminCardGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        if (adminCardNumber(path, "").isPresent()) {
            adminCardSummary(request, response, path, "");
            return;
        }
        if (path.endsWith("/history")) {
            adminCardHistory(request, response, path);
            return;
        }
        if (path.endsWith("/disable")) {
            adminCardDisableConfirmation(request, response, path, "");
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void adminCardDisableConfirmation(
            HttpServletRequest request,
            HttpServletResponse response,
            String path,
            String message
    ) throws IOException {
        Optional<CardNumber> cardNumber = adminCardNumber(path, "/disable");
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        try {
            services.adminBackOfficeService().card(cardNumber.get().value(), Instant.now());
            String cardPath = "/admin/cards/" + urlPart(cardNumber.get().value());
            renderAdminActionConfirmation(
                    response,
                    context.get(),
                    "Disable Card",
                    "Nautilus Card",
                    AdminIdentifierList.label(cardNumber.get().value()),
                    "The card will be permanently disabled when next presented.",
                    cardPath + "/disable",
                    cardPath,
                    "disable",
                    "Queue termination",
                    "danger",
                    "danger-panel",
                    message
            );
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
        }
    }

    private void adminCardPost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        if (path.endsWith("/refund")) {
            postAdminCardRefund(request, response, path);
            return;
        }
        if (path.endsWith("/concession")) {
            postAdminCardConcession(request, response, path);
            return;
        }
        if (path.endsWith("/disable")) {
            postAdminCardDisable(request, response, path);
            return;
        }
        response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }

    private void adminCardSummary(
            HttpServletRequest request,
            HttpServletResponse response,
            String cardPath,
            String message
    ) throws IOException {
        adminCardSummary(request, response, cardPath, message, AdminFormValues.empty());
    }

    private void adminCardSummary(
            HttpServletRequest request,
            HttpServletResponse response,
            String cardPath,
            String message,
            AdminFormValues fields
    ) throws IOException {
        Optional<CardNumber> cardNumber = adminCardNumber(cardPath, "");
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        try {
            AdminCardSummary summary = services.adminBackOfficeService().card(cardNumber.get().value(), Instant.now());
            renderHtml(response, "admin-card.html", Map.of(
                    "cardNumber", AdminIdentifierList.label(cardNumber.get().value()),
                    "cardUrlPart", urlPart(cardNumber.get().value()),
                    "csrf", context.get().session().csrfToken(),
                    "message", message,
                    "balance", PomMoneyFormatter.pounds(summary.cardState().balance()),
                    "status", summary.cardState().terminated() ? "Terminated" : "Active",
                    "concession", concession(summary.cardState().concessionEntitlement()),
                    "refundAmount", fields.value("amount"),
                    "startDate", fields.values().getOrDefault("validFrom", LocalDate.now(RailwayClock.LONDON).toString())
            ), Map.of(
                    "travelcards", travelcardsFragment(summary.cardState().travelcards()),
                    "pendingFul", pendingFulFragment(summary.pendingFulInstructions(), true),
                    "failedFul", failedFulFragment(summary.failedFulInstructions(), true),
                    "concessionOptions", adminConcessionOptionsFragment(
                            services.adminBackOfficeService().availableConcessionClasses(), fields.value("concessionClassId"))
            ));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
        }
    }

    private void adminCardHistory(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<CardNumber> cardNumber = adminCardNumber(path, "/history");
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        try {
            AdminCardHistory history = services.adminBackOfficeService().cardHistory(
                    cardNumber.get().value(),
                    Optional.ofNullable(request.getParameter("period")),
                    Instant.now()
            );
            renderHtml(response, "admin-card-history.html", Map.of(
                    "cardNumber", AdminIdentifierList.label(cardNumber.get().value()),
                    "cardUrlPart", urlPart(cardNumber.get().value())
            ), Map.of(
                    "periodOptions", periodOptionsFragment(history.journeys()),
                    "historyRows", history.journeys().items().isEmpty() && !history.refusals().isEmpty()
                            ? "<p>No journey or balance entries for this period.</p>"
                            : historyRowsFragment(history.journeys()),
                    "refusals", refusalSection(history.refusals())
            ));
        } catch (IllegalArgumentException exception) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, exception.getMessage());
        }
    }

    private void postAdminCardRefund(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<CardNumber> cardNumber = adminCardNumber(path, "/refund");
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            services.adminBackOfficeService().enqueueRefund(cardNumber.get().value(), param(request, "amount"), Instant.now());
            redirect(request, response, "/admin/cards/" + urlPart(cardNumber.get().value()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminCardSummary(request, response, "/admin/cards/" + cardNumber.get().value(),
                    exception.getMessage(), AdminFormValues.submittedBuilder()
                            .value("amount", param(request, "amount")).build());
        }
    }

    private void postAdminCardConcession(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<CardNumber> cardNumber = adminCardNumber(path, "/concession");
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        try {
            services.adminBackOfficeService().enqueueConcessionUpdate(
                    cardNumber.get().value(),
                    identifierParam(request, "concessionClassId"),
                    param(request, "validFrom"),
                    Instant.now()
            );
            redirect(request, response, "/admin/cards/" + urlPart(cardNumber.get().value()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminCardSummary(request, response, "/admin/cards/" + cardNumber.get().value(),
                    exception.getMessage(), AdminFormValues.submittedBuilder()
                            .value("concessionClassId", identifierParam(request, "concessionClassId"))
                            .value("validFrom", param(request, "validFrom")).build());
        }
    }

    private void postAdminCardDisable(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<CardNumber> cardNumber = adminCardNumber(path, "/disable");
        if (cardNumber.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!actionConfirmed(request, "disable")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminCardDisableConfirmation(
                    request,
                    response,
                    path,
                    "Confirm disable to queue permanent card termination."
            );
            return;
        }
        try {
            services.adminBackOfficeService().enqueueTermination(cardNumber.get().value(), Instant.now());
            redirect(request, response, "/admin/cards/" + urlPart(cardNumber.get().value()));
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminCardSummary(request, response, "/admin/cards/" + cardNumber.get().value(), exception.getMessage());
        }
    }

    private void adminGatelineLinkages(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        adminGatelineLinkages(request, response, message, List.of(), AdminFormValues.empty());
    }

    private void adminGatelineLinkages(
            HttpServletRequest request,
            HttpServletResponse response,
            String message,
            List<AdminValidationMessage> messages,
            AdminFormValues formValues
    ) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        GatelineProcessingSettings settings = services.gatelineAdminService().settings();
        boolean settingsFormActive = "settings".equals(formValues.value("adminForm"));
        String absorptionWindowSeconds = settingsFormActive
                ? formValues.value("absorptionWindowSeconds")
                : Long.toString(settings.inGatelineExitAbsorptionWindow().toSeconds());
        Map<String, String> controlIds = settingsFormActive
                ? Map.of("absorptionWindowSeconds", "gateline-settings-absorption-window-seconds")
                : Map.of(
                        "linkageId", "gateline-linkage-id",
                        "railStationId", "gateline-rail-station-id",
                        "tramStopId", "gateline-tram-stop-id"
                );
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(messages, controlIds);
        String[] errorPlaceholders = {
                "absorptionWindowSeconds", "linkageId", "railStationId", "tramStopId"
        };
        Map<String, String> activePlaceholderPaths = settingsFormActive
                ? Map.of("absorptionWindowSeconds", "absorptionWindowSeconds")
                : Map.of(
                        "linkageId", "linkageId",
                        "railStationId", "railStationId",
                        "tramStopId", "tramStopId"
                );
        renderHtml(response, "admin-gateline-linkages.html", Map.of(
                "csrf", context.get().session().csrfToken(),
                "message", message,
                "absorptionWindowSeconds", absorptionWindowSeconds,
                "linkageId", formValues.value("linkageId"),
                "railStationId", formValues.value("railStationId"),
                "tramStopId", formValues.value("tramStopId"),
                "enabledChecked", formValues.checkedAttribute("enabled", true)
        ), trustedWithFormAwareFieldErrors(Map.of(
                "linkages", gatelineLinkagesFragment(settings.linkages().linkages()),
                "railStationOptions", adminReferenceOptionsFragment(
                        services.adminPublishedFareDataReferences().references(Instant.now()).stations(),
                        formValues.value("railStationId"), true
                ),
                "tramStopOptions", tramStopOptionsFragment(services.surfaceTransportAdminService().tramStops(), formValues.value("tramStopId"), true)
        ), errors, errorPlaceholders, activePlaceholderPaths));
    }

    private void adminGatelineLinkageGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        if (path.endsWith("/delete")) {
            adminGatelineLinkageDeleteGet(request, response, path);
            return;
        }
        Optional<String> linkageId = linkageId(path, "/edit");
        if (linkageId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<GatelineLinkage> linkage = services.gatelineAdminService().find(linkageId.get());
        if (linkage.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminGatelineLinkageEdit(response, context.get(), linkage.get(), "");
    }

    private void postAdminGatelineLinkage(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        AdminFormValues formValues = gatelineLinkageFormValues(request);
        var validation = services.gatelineAdminService().checkLinkage(formValues, Optional.empty());
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminGatelineLinkages(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        try {
            services.gatelineAdminService().create(
                    identifierParam(request, "linkageId"),
                    identifierParam(request, "railStationId"),
                    param(request, "tramStopId"),
                    checkbox(request, "enabled")
            );
            redirect(request, response, "/admin/gateline-linkages");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminGatelineLinkages(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void postAdminGatelineSettings(
            HttpServletRequest request, HttpServletResponse response, String path
    ) throws IOException {
        // The window form and a linkage named "settings" share this POST address.
        boolean linkage = request.getParameter("railStationId") != null
                || request.getParameter("tramStopId") != null || request.getParameter("enabled") != null;
        if (linkage && request.getParameter("absorptionWindowSeconds") == null) {
            postAdminGatelineLinkageUpdate(request, response, path);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (linkage) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminGatelineLinkages(request, response, "Submit the linkage and the exit absorption window separately.");
            return;
        }
        AdminFormValues formValues = gatelineSettingsFormValues(request);
        AdminSubmissionResult<AdminFormValues> validation = requireFields(formValues, Map.of(
                "absorptionWindowSeconds", "In-gateline exit absorption window"
        ));
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminGatelineLinkages(request, response, "", validation.messages(), validation.preservedFormValues());
            return;
        }
        try {
            services.gatelineAdminService().updateAbsorptionWindow(param(request, "absorptionWindowSeconds"));
            redirect(request, response, "/admin/gateline-linkages");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminGatelineLinkages(request, response, "", List.of(AdminValidationMessage.error("form", exception.getMessage())), formValues);
        }
    }

    private void adminGatelineLinkagePost(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        if (linkageId(path, "/delete").isPresent()) {
            postAdminGatelineLinkageDelete(request, response, path);
            return;
        }
        postAdminGatelineLinkageUpdate(request, response, path);
    }

    private void postAdminGatelineLinkageUpdate(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> linkageId = linkageId(path, "");
        if (linkageId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String railStationId = identifierParam(request, "railStationId");
        String tramStopId = param(request, "tramStopId");
        boolean enabled = checkbox(request, "enabled");
        var validation = services.gatelineAdminService().checkLinkage(gatelineLinkageFormValues(request), linkageId);
        if (!validation.accepted()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            String problems = validation.messages().stream().map(AdminValidationMessage::message)
                    .collect(java.util.stream.Collectors.joining(" "));
            renderAdminGatelineLinkageEdit(response, context.get(), linkageId.get(), railStationId, tramStopId,
                    enabled, problems);
            return;
        }
        try {
            services.gatelineAdminService().update(linkageId.get(), railStationId, tramStopId, enabled);
            redirect(request, response, "/admin/gateline-linkages");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminGatelineLinkageEdit(
                    response,
                    context.get(),
                    linkageId.get(),
                    railStationId,
                    tramStopId,
                    enabled,
                    exception.getMessage()
            );
        }
    }

    private void postAdminGatelineLinkageDelete(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> linkageId = linkageId(path, "/delete");
        if (linkageId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        if (!csrfValid(request, context.get().session())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!deleteConfirmed(request)) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            renderAdminDeleteConfirmation(
                    response,
                    context.get(),
                    "Gateline linkage",
                    linkageId.get(),
                    "Deletion requires confirmation before the linkage is removed.",
                    "/admin/gateline-linkages/" + urlPart(linkageId.get()) + "/delete",
                    "/admin/gateline-linkages",
                    "Confirm deletion to remove this gateline linkage."
            );
            return;
        }
        try {
            services.gatelineAdminService().delete(linkageId.get());
            redirect(request, response, "/admin/gateline-linkages");
        } catch (IllegalArgumentException exception) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            adminGatelineLinkages(request, response, exception.getMessage());
        }
    }

    private void adminGatelineLinkageDeleteGet(
            HttpServletRequest request,
            HttpServletResponse response,
            String path
    ) throws IOException {
        Optional<String> linkageId = linkageId(path, "/delete");
        if (linkageId.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        Optional<AdminContext> context = adminContext(request, response);
        if (context.isEmpty()) {
            return;
        }
        Optional<GatelineLinkage> linkage = services.gatelineAdminService().find(linkageId.get());
        if (linkage.isEmpty()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        renderAdminDeleteConfirmation(
                response,
                context.get(),
                "Gateline linkage",
                linkage.get().linkageId(),
                AdminIdentifierList.label(linkage.get().railStationId().value()) + " to " + linkage.get().tramStopId().value(),
                "/admin/gateline-linkages/" + urlPart(linkage.get().linkageId()) + "/delete",
                "/admin/gateline-linkages",
                ""
        );
    }

    private void renderAdminGatelineLinkageEdit(
            HttpServletResponse response,
            AdminContext context,
            GatelineLinkage linkage,
            String message
    ) throws IOException {
        renderAdminGatelineLinkageEdit(
                response,
                context,
                linkage.linkageId(),
                linkage.railStationId().value(),
                linkage.tramStopId().value(),
                linkage.enabled(),
                message
        );
    }

    private void renderAdminGatelineLinkageEdit(
            HttpServletResponse response,
            AdminContext context,
            String linkageId,
            String railStationId,
            String tramStopId,
            boolean enabled,
            String message
    ) throws IOException {
        renderHtml(response, "admin-gateline-linkage-edit.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "linkageId", linkageId,
                "linkageUrlPart", urlPart(linkageId),
                "railStationId", railStationId,
                "tramStopId", tramStopId,
                "enabledChecked", enabled ? "checked" : ""
        ), Map.of(
                "railStationOptions", adminReferenceOptionsFragment(
                        services.adminPublishedFareDataReferences().references(Instant.now()).stations(),
                        railStationId, true
                ),
                "tramStopOptions", tramStopOptionsFragment(services.surfaceTransportAdminService().tramStops(), tramStopId, true)
        ));
    }

    private void renderAdminDeleteConfirmation(
            HttpServletResponse response,
            AdminContext context,
            String itemType,
            String itemId,
            String itemDescription,
            String actionPath,
            String backPath,
            String message
    ) throws IOException {
        render(response, "admin-delete-confirm.html", Map.of(
                "csrf", context.session().csrfToken(),
                "message", message,
                "itemType", itemType,
                "itemId", AdminIdentifierList.label(itemId),
                "itemDescription", itemDescription,
                "actionPath", actionPath,
                "backPath", backPath
        ));
    }

    private void renderAdminActionConfirmation(
            HttpServletResponse response,
            AdminContext context,
            String title,
            String itemType,
            String summary,
            String detail,
            String actionPath,
            String backPath,
            String confirmValue,
            String buttonLabel,
            String buttonClass,
            String panelClass,
            String message
    ) throws IOException {
        render(response, "admin-action-confirm.html", Map.ofEntries(
                Map.entry("csrf", context.session().csrfToken()),
                Map.entry("message", message),
                Map.entry("title", title),
                Map.entry("itemType", itemType),
                Map.entry("summary", summary),
                Map.entry("detail", detail),
                Map.entry("actionPath", actionPath),
                Map.entry("backPath", backPath),
                Map.entry("confirmValue", confirmValue),
                Map.entry("buttonLabel", buttonLabel),
                Map.entry("buttonClass", buttonClass),
                Map.entry("panelClass", panelClass)
        ));
    }

    private static boolean deleteConfirmed(HttpServletRequest request) {
        return "delete".equals(param(request, "confirm"));
    }

    private static boolean actionConfirmed(HttpServletRequest request, String expectedValue) {
        return expectedValue.equals(param(request, "confirm"));
    }

    private static AdminValidationMessage adminAccountValidationError(IllegalArgumentException exception) {
        String message = exception.getMessage() == null ? "Submission was not accepted." : exception.getMessage();
        String lower = message.toLowerCase();
        if (lower.contains("password")) {
            return AdminValidationMessage.error("password", message);
        }
        if (lower.contains("username")) {
            return AdminValidationMessage.error("username", message);
        }
        if (lower.contains("authenticated")) {
            return AdminValidationMessage.error("disable", message);
        }
        return AdminValidationMessage.error("form", message);
    }

    private static AdminFormValues travelcardFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("productId", identifierParam(request, "productId"))
                .value("displayName", param(request, "displayName"))
                .value("zones", param(request, "zones"))
                .value("fare", param(request, "fare"))
                .value("validityDays", param(request, "validityDays"))
                .checked("available", checkbox(request, "available"))
                .build();
    }

    private static AdminFormValues concessionFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("concessionClassId", identifierParam(request, "concessionClassId"))
                .value("displayName", param(request, "displayName"))
                .value("discountEntitlement", identifierParam(request, "discountEntitlement"))
                .value("validityDays", param(request, "validityDays"))
                .checked("available", checkbox(request, "available"))
                .build();
    }

    private static AdminFormValues busRouteFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("routeId", param(request, "routeId"))
                .value("displayName", param(request, "displayName"))
                .checked("available", checkbox(request, "available"))
                .build();
    }

    private static AdminFormValues tramStopFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("stopId", param(request, "stopId"))
                .value("displayName", param(request, "displayName"))
                .checked("available", checkbox(request, "available"))
                .build();
    }

    private static AdminFormValues deviceFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("configurationNumber", param(request, "configurationNumber"))
                .value("form", param(request, "form"))
                .value("mode", param(request, "mode"))
                .value("displayLabel", param(request, "displayLabel"))
                .value("stationId", identifierParam(request, "stationId"))
                .value("busId", param(request, "busId"))
                .value("routeId", param(request, "routeId"))
                .value("driverSessionId", param(request, "driverSessionId"))
                .value("farewiseJourneyId", param(request, "farewiseJourneyId"))
                .checked("acceptsOyster", checkbox(request, "acceptsOyster"))
                .build();
    }

    private static AdminFormValues networkLinkFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("networkKind", param(request, "networkKind"))
                .value("id", identifierParam(request, "id")).checked("confirmed", checkbox(request, "confirmed"))
                .value("edgeId", identifierParam(request, "edgeId")).value("fromNodeId", identifierParam(request, "fromNodeId"))
                .value("toNodeId", identifierParam(request, "toNodeId")).value("serviceGroup", identifierParam(request, "serviceGroup"))
                .value("zones", param(request, "zones")).value("zoneSequence", param(request, "zoneSequence"))
                .value("weight", param(request, "weight")).value("tariffAttributes", param(request, "tariffAttributes"))
                .value("interchangeName", param(request, "interchangeName")).value("readerId", identifierParam(request, "readerId"))
                .value("stationId", identifierParam(request, "stationId"))
                .value("demonstratesStationId", identifierParam(request, "demonstratesStationId"))
                .value("transferEdgeIds", param(request, "transferEdgeIds"))
                .checked("directional", checkbox(request, "directional"))
                .checked("requiresTap", checkbox(request, "requiresTap"))
                .checked("inService", checkbox(request, "inService")).build();
    }

    private static AdminFormValues capRuleFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .checked("confirmed", checkbox(request, "confirmed"))
                .checked("deleteRule", checkbox(request, "deleteRule"))
                .checked("deleteIdentity", checkbox(request, "deleteIdentity"))
                .value("identityId", identifierParam(request, "identityId")).value("accountingWindow", param(request, "accountingWindow"))
                .value("ruleId", identifierParam(request, "ruleId")).value("overrideDate", param(request, "overrideDate"))
                .value("overrideReason", param(request, "overrideReason")).value("eligibleJourneys", param(request, "eligibleJourneys"))
                .value("calendarSelectors", param(request, "calendarSelectors")).value("startRailwayTime", param(request, "startRailwayTime"))
                .value("endRailwayTime", param(request, "endRailwayTime")).value("farePeakStatuses", param(request, "farePeakStatuses"))
                .value("originStationIds", param(request, "originStationIds")).value("originStationGroupIds", param(request, "originStationGroupIds"))
                .value("reason", param(request, "reason")).checked("zonal", checkbox(request, "zonal")).build();
    }

    private static AdminFormValues gatelineLinkageFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("adminForm", "linkage")
                .value("linkageId", identifierParam(request, "linkageId"))
                .value("railStationId", identifierParam(request, "railStationId"))
                .value("tramStopId", param(request, "tramStopId"))
                .checked("enabled", checkbox(request, "enabled"))
                .build();
    }

    private static AdminFormValues gatelineSettingsFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("adminForm", "settings")
                .value("absorptionWindowSeconds", param(request, "absorptionWindowSeconds"))
                .build();
    }

    private static AdminFormValues stationFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("stationId", identifierParam(request, "stationId"))
                .value("displayName", param(request, "displayName"))
                .value("pomShortName", param(request, "pomShortName"))
                .value("zones", param(request, "zones"))
                .build();
    }

    private static AdminFormValues stationFormValues(AdminFareDataDraftStation station) {
        return AdminFormValues.submittedBuilder()
                .value("stationId", station.stationId())
                .value("displayName", station.displayName())
                .value("pomShortName", station.pomShortName())
                .value("zones", station.zonesText())
                .build();
    }

    private static AdminFormValues stationGroupFormValues(AdminFareDataDraftStationGroup group) {
        return AdminFormValues.submittedBuilder()
                .value("groupId", group.groupId())
                .value("purpose", group.purpose())
                .value("stationIds", group.stationIdsText())
                .build();
    }

    private static AdminFormValues networkNodeFormValues(AdminFareDataDraftNetworkNode node) {
        return AdminFormValues.submittedBuilder()
                .value("originalNodeId", node.nodeId())
                .value("nodeId", node.nodeId())
                .value("stationId", node.stationId())
                .value("kind", node.kind())
                .checked("inService", node.inService())
                .build();
    }

    private static AdminFormValues fareScaleFormValues(AdminFareDataDraftFareScale fareScale) {
        return AdminFormValues.submittedBuilder()
                .value("fareScaleId", fareScale.fareScaleId())
                .value("displayName", fareScale.displayName())
                .value("family", fareScale.family())
                .build();
    }

    private static AdminFormValues fareScaleRuleFormValues(AdminFareDataDraftFareScaleRule rule) {
        return AdminFormValues.submittedBuilder()
                .value("ruleId", rule.ruleId())
                .value("ruleFareScaleId", rule.fareScaleId())
                .value("priority", String.valueOf(rule.priority()))
                .value("requiredAnyAttributes", rule.requiredAnyAttributesText())
                .value("requiredAllAttributes", rule.requiredAllAttributesText())
                .value("permittedAttributes", rule.permittedAttributesText())
                .build();
    }

    private static AdminFormValues fareTableEntryFormValues(AdminFareDataDraftFareTableEntry entry) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", entry.rowKey())
                .value("zones", entry.zonesText())
                .value("fareScaleId", entry.fareScaleId())
                .value("discountMode", "catalogue")
                .value("discountSelection", entry.discount())
                .value("peakStatus", entry.peakStatus().name())
                .value("amountPounds", AdminMoneyInput.formatPence(entry.amount().pence()))
                .build();
    }

    private static GuidedFareTableSubmission guidedFareTableSubmission(HttpServletRequest request) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        boolean guidedSubmission = request.getParameter("discountMode") != null
                || request.getParameter("amountPounds") != null
                || request.getParameterValues("zone") != null;

        String zones;
        if (guidedSubmission) {
            TreeSet<Integer> selectedZones = new TreeSet<>();
            String[] submittedZones = request.getParameterValues("zone");
            if (submittedZones != null) {
                for (String submittedZone : submittedZones) {
                    try {
                        int zone = Integer.parseInt(submittedZone);
                        if (zone < 1 || zone > 15) {
                            throw new NumberFormatException();
                        }
                        selectedZones.add(zone);
                    } catch (NumberFormatException exception) {
                        messages.add(AdminValidationMessage.error(
                                "zones", "Zones must be whole numbers from 1 to 15.", submittedZone
                        ));
                    }
                }
            }
            zones = selectedZones.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", "));
            if (selectedZones.isEmpty()) {
                messages.add(AdminValidationMessage.error("zones", "Select at least one zone."));
            }
        } else {
            zones = param(request, "zones");
        }

        String discountMode = guidedSubmission ? param(request, "discountMode") : "catalogue";
        String discountSelection = guidedSubmission ? identifierParam(request, "discountSelection") : identifierParam(request, "discount");
        String newDiscountId = guidedSubmission ? identifierParam(request, "newDiscountId") : "";
        String discount = "";
        if ("catalogue".equals(discountMode)) {
            if (discountSelection.isBlank()) {
                messages.add(AdminValidationMessage.error("discount", "Select a discount entitlement."));
            } else if (!newDiscountId.isBlank()) {
                messages.add(AdminValidationMessage.error(
                        "discount", "Submit either a catalogue entitlement or a new entitlement id, not both."
                ));
            } else {
                discount = discountSelection;
            }
        } else if ("new".equals(discountMode)) {
            if (newDiscountId.isBlank()) {
                messages.add(AdminValidationMessage.error("discount", "Enter a new discount entitlement id."));
            } else if (!discountSelection.isBlank()) {
                messages.add(AdminValidationMessage.error(
                        "discount", "Submit either a catalogue entitlement or a new entitlement id, not both."
                ));
            } else {
                try {
                    discount = new DiscountEntitlement(newDiscountId).value();
                } catch (IllegalArgumentException exception) {
                    messages.add(AdminValidationMessage.error("discount", exception.getMessage(), newDiscountId));
                }
            }
        } else {
            messages.add(AdminValidationMessage.error(
                    "discount", "Choose a discount entitlement input mode.", discountMode
            ));
        }

        // Conflicting choices still have independently checkable identifier lengths.
        if (discount.isEmpty()) {
            for (String candidate : List.of(discountSelection, newDiscountId)) {
                try {
                    AdminRouteIdentifiers.checked("discount", "Identifier", candidate);
                } catch (IllegalArgumentException exception) {
                    messages.add(AdminValidationMessage.error("discount", exception.getMessage(), candidate));
                }
            }
        }

        String amountPounds;
        String amountPence;
        if (guidedSubmission) {
            amountPounds = param(request, "amountPounds");
            try {
                amountPence = Long.toString(AdminMoneyInput.parsePence(amountPounds));
            } catch (IllegalArgumentException exception) {
                amountPence = "";
                messages.add(AdminValidationMessage.error("amountPounds", exception.getMessage(), amountPounds));
            }
        } else {
            amountPence = param(request, "amountPence");
            try {
                amountPounds = AdminMoneyInput.formatPence(Long.parseLong(amountPence));
            } catch (IllegalArgumentException exception) {
                amountPounds = amountPence;
            }
        }

        AdminFormValues formValues = AdminFormValues.submittedBuilder()
                .value("rowKey", identifierParam(request, "rowKey"))
                .value("zones", zones)
                .value("fareScaleId", identifierParam(request, "fareScaleId"))
                .value("discountMode", discountMode)
                .value("discountSelection", discountSelection)
                .value("newDiscountId", newDiscountId)
                .value("peakStatus", param(request, "peakStatus"))
                .value("amountPounds", amountPounds)
                .build();
        return new GuidedFareTableSubmission(
                zones,
                discount,
                amountPence,
                formValues,
                List.copyOf(messages)
        );
    }

    private static AdminFormValues stationPairFareFormValues(AdminFareDataDraftStationPairFare fare) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", fare.rowKey())
                .value("fareId", fare.fareId())
                .value("originStationId", fare.originStationId())
                .value("destinationStationId", fare.destinationStationId())
                .value("discount", fare.discount())
                .value("peakStatus", fare.peakStatus().name())
                .value("amountPence", fare.amountPenceText())
                .build();
    }

    private static AdminFormValues capLevelFormValues(AdminFareDataDraftCapLevel level) {
        return AdminFormValues.submittedBuilder()
                .value("originalRowKey", level.rowKey())
                .value("capIdentityId", level.capIdentityId())
                .value("zones", level.zonesText())
                .value("discount", level.discount())
                .value("amountPence", level.amountPenceText())
                .build();
    }

    private static AdminFormValues busTramFareFormValues(AdminFareDataDraftBusTramFare fare) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", fare.rowKey())
                .value("mode", fare.mode().name())
                .value("discount", fare.discount())
                .value("amountPence", fare.amountPenceText())
                .build();
    }

    private static AdminFormValues surfaceFarePolicyFormValues(AdminFareDataDraftSurfaceFarePolicy policy) {
        return AdminFormValues.submittedBuilder()
                .value("hopperWindowSeconds", policy.hopperWindowSecondsText())
                .value("tramEligibleTravelcardZones", policy.tramEligibleTravelcardZonesText())
                .build();
    }

    private static AdminFormValues mjtPolicyFormValues(AdminFareDataDraftMjtPolicy policy) {
        return AdminFormValues.submittedBuilder()
                .value("profile", policy.profile())
                .value("baseChunkSeconds", policy.baseChunkSecondsText())
                .value("weekdayDaytimeBaseExtraSeconds", policy.weekdayDaytimeBaseExtraSecondsText())
                .value("weekdayEveningSaturdayMultiplier", policy.weekdayEveningSaturdayMultiplierText())
                .value("sundayPublicHolidayMultiplier", policy.sundayPublicHolidayMultiplierText())
                .value("roundUpToSeconds", policy.roundUpToSecondsText())
                .value("dualZonedStationExtraChunks", policy.dualZonedStationExtraChunksText())
                .checked("useHighestReasonableRouteChunkCount", policy.useHighestReasonableRouteChunkCount())
                .checked("zonesOneToNineUseZonalChunks", policy.zonesOneToNineUseZonalChunks())
                .value("beyondZoneNineStrategy", policy.beyondZoneNineStrategy())
                .value("minimumAllowanceSeconds", policy.minimumAllowanceSecondsText())
                .build();
    }

    private static AdminFormValues routeGenerationPolicyFormValues(
            AdminFareDataDraftRouteGenerationPolicy policy
    ) {
        return AdminFormValues.submittedBuilder()
                .value("defaultPathStrategy", policy.defaultPathStrategy())
                .value("alternativePathStrategy", policy.alternativePathStrategy())
                .value("reasonablenessStrategy", policy.reasonablenessStrategy())
                .value("maxAlternatives", policy.maxAlternativesText())
                .value("maxWeightRatioToDefault", policy.maxWeightRatioText())
                .value("maxAdditionalTransfers", policy.maxAdditionalTransfersText())
                .value("maxOsiLinks", policy.maxOsiLinksText())
                .checked("requireObservableEvidenceForAlternativeFare",
                        policy.requireObservableEvidenceForAlternativeFare())
                .checked("collapseEquivalentFareCandidates", policy.collapseEquivalentFareCandidates())
                .build();
    }

    private static AdminFormValues stationChargeFormValues(AdminFareDataDraftStationCharge charge) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", charge.rowKey())
                .value("stationId", charge.stationId())
                .value("discount", charge.discount())
                .value("peakStatus", charge.peakStatus().name())
                .value("chargePence", charge.chargePenceText())
                .value("thresholdPence", charge.thresholdPenceText())
                .build();
    }

    private static AdminFormValues routePricingFormValues(AdminFareDataDraftRoutePricing row) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", row.rowKey())
                .value("candidateId", row.candidateId())
                .value("discount", row.discount())
                .value("peakStatus", row.peakStatus().name())
                .value("pricingType", row.pricingType())
                .value("fareScaleId", row.fareScaleId())
                .value("zones", row.zonesText())
                .value("amountPence", row.amountPenceText())
                .value("fareSource", row.fareSource())
                .build();
    }

    private static AdminFormValues routeDescriptionFormValues(AdminFareDataDraftRouteDescription route) {
        return AdminFormValues.submittedBuilder()
                .value("originalRouteId", route.routeId())
                .value("routeId", route.routeId())
                .value("operatorCode", route.operatorCode())
                .value("description", route.description())
                .value("displayPriority", route.displayPriorityText())
                .checked("defaultRoute", route.defaultRoute())
                .build();
    }

    private static AdminFormValues routeCandidateFormValues(AdminFareDataDraftRouteCandidate candidate) {
        return AdminFormValues.submittedBuilder()
                .value("originalCandidateId", candidate.candidateId())
                .value("candidateId", candidate.candidateId())
                .value("originStationId", candidate.originStationId())
                .value("destinationStationId", candidate.destinationStationId())
                .value("routeId", candidate.routeId())
                .value("routingType", candidate.routingType())
                .value("description", candidate.description())
                .value("zones", candidate.zonesText())
                .value("zoneSequence", candidate.zoneSequenceText())
                .value("lowZone", candidate.lowZoneText())
                .value("highZone", candidate.highZoneText())
                .value("fareScaleId", candidate.fareScaleId())
                .value("tariffAttributes", candidate.tariffAttributesText())
                .value("pathSignature", candidate.pathSignature())
                .value("enRouteStationIds", candidate.enRouteStationIdsText())
                .value("source", candidate.source())
                .build();
    }

    private static AdminFormValues osiLinkFormValues(AdminFareDataDraftOsiLink link) {
        return AdminFormValues.submittedBuilder()
                .value("originalOsiId", link.osiId())
                .value("osiId", link.osiId())
                .value("fromStationId", link.fromStationId())
                .value("toStationId", link.toStationId())
                .value("fromDeviceIds", String.join("\n", link.fromDeviceIds()))
                .value("toDeviceIds", String.join("\n", link.toDeviceIds()))
                .checked("directional", link.directional())
                .value("windowSeconds", link.windowSecondsText())
                .value("weight", link.weightText())
                .checked("routeDemonstrationEligible", link.routeDemonstrationEligible())
                .value("demonstratesStationIds", link.demonstratesStationsText())
                .checked("inService", link.inService())
                .build();
    }

    private static AdminFormValues routeEvidenceGroupFormValues(HttpServletRequest request) {
        return AdminFormValues.submittedBuilder()
                .value("groupIndex", param(request, "groupIndex"))
                .value("groupId", identifierParam(request, "groupId"))
                .value("evidenceStationId", identifierParam(request, "evidenceStationId"))
                .checked("groupOsi", checkbox(request, "groupOsi"))
                .checked("groupContinuationEntryAsOsi", checkbox(request, "groupContinuationEntryAsOsi"))
                .checked("groupPinkReader", checkbox(request, "groupPinkReader"))
                .checked("groupPinkCountsForHigherFare", checkbox(request, "groupPinkCountsForHigherFare"))
                .build();
    }

    private static AdminFormValues routeEvidenceGroupFormValues(AdminFareDataDraftRouteEvidenceGroup group) {
        return AdminFormValues.submittedBuilder()
                .value("groupIndex", String.valueOf(group.groupIndex()))
                .value("groupId", group.groupId())
                .build();
    }

    private static AdminFormValues routeEvidenceRequirementFormValues(
            int groupIndex,
            AdminFareDataDraftRouteEvidenceRequirement requirement
    ) {
        return AdminFormValues.submittedBuilder()
                .value("requirementGroupIndex", String.valueOf(groupIndex))
                .value("originalRequirementGroupIndex", String.valueOf(groupIndex))
                .value("originalRequirementIndex", String.valueOf(requirement.requirementIndex()))
                .value("stationId", requirement.stationId())
                .checked("osi", requirement.methods().contains("OSI"))
                .checked("continuationEntryAsOsi", requirement.methods().contains("CONTINUATION_ENTRY_AS_OSI"))
                .checked("pinkReader", requirement.methods().contains("PINK_READER"))
                .checked("requiredEvidence", requirement.required())
                .checked("pinkCountsForHigherFare", requirement.pinkCountsForHigherFare())
                .build();
    }

    private static AdminSubmissionResult<AdminFormValues> requireFields(
            AdminFormValues formValues,
            Map<String, String> fields,
            String... routeIdentifiers
    ) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, routeIdentifiers);
        for (Map.Entry<String, String> field : fields.entrySet()) {
            String value = formValues.value(field.getKey());
            if (value.isBlank()) {
                messages.add(AdminValidationMessage.error(field.getKey(), field.getValue() + " is required.", value));
            }
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }
        return AdminSubmissionResult.accepted(formValues);
    }

    private Optional<CustomerContext> customerContext(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<WebSession> session = session(request, PrincipalType.CUSTOMER);
        if (session.isEmpty()) {
            redirect(request, response, "/customer/login");
            return Optional.empty();
        }
        Optional<WebCustomerAccount> account = services.authService().findCustomer(session.get().principalId());
        if (account.isEmpty() || account.get().disabled()) {
            if (!earlierAddress(request)) services.sessionService().delete(session.get().sessionId());
            redirect(request, response, "/customer/login");
            return Optional.empty();
        }
        if (request instanceof DeferredSessionRequest submission) {
            if (rejectEarlierAddress(request, response, session.get(), Optional.empty())) return Optional.empty();
            submission.authenticated = session.get();
        }
        return Optional.of(new CustomerContext(session.get(), account.get()));
    }

    private Optional<AdminContext> adminContext(HttpServletRequest request, HttpServletResponse response) throws IOException {
        Optional<WebSession> session = session(request, PrincipalType.ADMIN);
        if (session.isEmpty()) {
            redirect(request, response, "/admin/login");
            return Optional.empty();
        }
        Optional<WebAdminAccount> account = services.authService().findAdmin(session.get().principalId());
        if (account.isEmpty() || account.get().disabled()) {
            if (!earlierAddress(request)) services.sessionService().delete(session.get().sessionId());
            redirect(request, response, "/admin/login");
            return Optional.empty();
        }
        if (request instanceof DeferredSessionRequest submission) {
            if (rejectEarlierAddress(request, response, session.get(), Optional.of(account.get()))) return Optional.empty();
            submission.authenticated = session.get();
        }
        return Optional.of(new AdminContext(session.get(), account.get()));
    }

    private static boolean earlierAddress(HttpServletRequest request) {
        if (!"POST".equals(request.getMethod())) return false;
        List<String> expected = RouteSegments.markers(path(request));
        if (expected.isEmpty()) return false;
        String[] supplied = request.getParameterValues("_segment");
        return supplied == null || !expected.equals(List.of(supplied));
    }

    // Called after the route, role and account checks, before a handler can change any record.
    private boolean rejectEarlierAddress(HttpServletRequest request, HttpServletResponse response,
                                         WebSession session, Optional<WebAdminAccount> admin) throws IOException {
        if (!earlierAddress(request)) return false;
        String path = path(request);
        if (!csrfValid(request, session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return true;
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        Optional<String> id = linkageId(path, "");
        if (admin.isPresent() && id.isPresent() && services.gatelineAdminService().find(id.get()).isPresent()) {
            renderAdminGatelineLinkageEdit(response, new AdminContext(session, admin.get()), id.get(),
                    identifierParam(request, "railStationId"), param(request, "tramStopId"),
                    checkbox(request, "enabled"), RouteFormRecovery.WARNING);
            return true;
        }
        renderHtml(response, "record-address.html", Map.of(
                "message", RouteFormRecovery.WARNING,
                "targets", RouteFormRecovery.targets(path),
                "home", admin.isPresent() ? "/admin" : "/customer"
        ), Map.of("controls", RouteFormRecovery.controls(request, path, session.csrfToken())));
        return true;
    }

    private static Optional<CardNumber> cardNumber(String cardPath) {
        return pathId(cardPath, "/customer/cards/", "").map(CardNumber::new);
    }

    private static Optional<String> linkageId(String path, String suffix) {
        return pathId(path, "/admin/gateline-linkages/", suffix);
    }

    private static Optional<CardNumber> adminCardNumber(String path, String suffix) {
        return pathId(path, "/admin/cards/", suffix).map(CardNumber::new);
    }

    // Configuration numbers, bus routes and tram stops have a restricted grammar.
    // Reject padded paths before their repositories can trim them to a different target.
    private static Optional<String> restrictedDeletionId(String path, String prefix) {
        return pathId(path, prefix, "/delete").filter(id -> id.equals(id.trim()));
    }

    private static Optional<String> pathId(String path, String prefix, String suffix) {
        if (path == null || !path.startsWith(prefix) || !path.endsWith(suffix)
                || path.length() <= prefix.length() + suffix.length()) {
            return Optional.empty();
        }
        return RouteSegments.identifier(path.substring(prefix.length(), path.length() - suffix.length()));
    }

    private static Optional<String> draftStationsPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/stations");
    }

    private static Optional<String> draftStationGroupsPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/station-groups");
    }

    private static Optional<String> draftNetworkNodesPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/network-nodes");
    }

    private static Optional<String> draftFareScalesPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/fare-scales");
    }

    private static Optional<String> draftFareTablePath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/fare-table");
    }

    private static Optional<String> draftStationPairFaresPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/station-pair-fares");
    }

    private static Optional<String> draftCapLevelsPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/cap-levels");
    }

    private static Optional<String> draftStationChargesPath(String path, StationChargeEditor editor) {
        return pathId(path, "/admin/fare-data/drafts/", "/" + editor.collectionPath);
    }

    private static Optional<String> draftSurfaceFaresPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/surface-fares");
    }

    private static Optional<String> draftSurfaceFarePolicyPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/surface-fares/policy");
    }

    private static Optional<String> draftMjtOverridesPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/mjt-overrides");
    }

    private static Optional<String> draftMjtExtraChunksPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/mjt-extra-chunks");
    }

    private static Optional<String> draftMjtPolicyPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/mjt-policy");
    }

    private static Optional<String> draftRouteGenerationPolicyPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/route-generation-policy");
    }

    private static Optional<String> draftPublicHolidaysPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/public-holidays");
    }

    private static Optional<String> draftOsiLinksPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/osi-links");
    }

    private static Optional<String> draftRoutePricingPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/route-pricing");
    }

    private static Optional<String> draftRouteDescriptionsPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/route-descriptions");
    }

    private static Optional<String> draftRouteCandidatesPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/route-candidates");
    }

    private static Optional<DraftRouteEvidenceEditorPath> draftRouteEvidenceEditorPath(String path) {
        String prefix = "/admin/fare-data/drafts/";
        String routeMarker = "/route-candidates/";
        String evidenceMarker = "/evidence";
        if (path == null || !path.startsWith(prefix)) {
            return Optional.empty();
        }
        String value = path.substring(prefix.length());
        int routeIndex = value.indexOf(routeMarker);
        if (routeIndex <= 0) {
            return Optional.empty();
        }
        String draftId = value.substring(0, routeIndex);
        String candidateAndTail = value.substring(routeIndex + routeMarker.length());
        int evidenceIndex = candidateAndTail.indexOf(evidenceMarker);
        if (evidenceIndex <= 0) {
            return Optional.empty();
        }
        String candidateId = candidateAndTail.substring(0, evidenceIndex);
        String tail = candidateAndTail.substring(evidenceIndex + evidenceMarker.length());
        if (!tail.isEmpty() && !tail.startsWith("/")) {
            return Optional.empty();
        }
        return RouteSegments.identifier(draftId).flatMap(draft -> RouteSegments.identifier(candidateId)
                .map(item -> new DraftRouteEvidenceEditorPath(draft, item, tail)));
    }

    private static Optional<DraftRouteEvidenceGroupPath> routeEvidenceGroupPath(
            DraftRouteEvidenceEditorPath editorPath,
            String suffix
    ) {
        String tail = removePathSuffix(editorPath.tail(), suffix);
        if (tail == null) {
            return Optional.empty();
        }
        String[] parts = tail.split("/", -1);
        if (parts.length != 3 || !parts[0].isEmpty() || !"groups".equals(parts[1])) {
            return Optional.empty();
        }
        try {
            return Optional.of(new DraftRouteEvidenceGroupPath(
                    nonNegativeIndex(RouteSegments.identifier(parts[2]).orElse(""))));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static Optional<DraftRouteEvidenceRequirementPath> routeEvidenceRequirementPath(
            DraftRouteEvidenceEditorPath editorPath,
            String suffix
    ) {
        String tail = removePathSuffix(editorPath.tail(), suffix);
        if (tail == null) {
            return Optional.empty();
        }
        String[] parts = tail.split("/", -1);
        if (parts.length != 5 || !parts[0].isEmpty() || !"groups".equals(parts[1])
                || !"requirements".equals(parts[3])) {
            return Optional.empty();
        }
        try {
            return Optional.of(new DraftRouteEvidenceRequirementPath(
                    nonNegativeIndex(RouteSegments.identifier(parts[2]).orElse("")),
                    nonNegativeIndex(RouteSegments.identifier(parts[4]).orElse(""))
            ));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    private static String removePathSuffix(String path, String suffix) {
        String requiredSuffix = suffix == null ? "" : suffix;
        if (!path.endsWith(requiredSuffix)) {
            return null;
        }
        return path.substring(0, path.length() - requiredSuffix.length());
    }

    private static String routeEvidenceBasePath(DraftRouteEvidenceEditorPath editorPath) {
        return "/admin/fare-data/drafts/" + urlPart(editorPath.draftId()) + "/route-candidates/"
                + urlPart(editorPath.candidateId()) + "/evidence";
    }

    private static Optional<String> draftFareScaleRulesPath(String path) {
        return pathId(path, "/admin/fare-data/drafts/", "/fare-scale-rules");
    }

    private static Optional<DraftFareScalePath> draftFareScalePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/fare-scales/", suffix);
        return item.map(value -> new DraftFareScalePath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftFareScaleRulePath> draftFareScaleRulePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/fare-scale-rules/", suffix);
        return item.map(value -> new DraftFareScaleRulePath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftFareTableEntryPath> draftFareTableEntryPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/fare-table/", suffix);
        return item.map(value -> new DraftFareTableEntryPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftStationPairFarePath> draftStationPairFarePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/station-pair-fares/", suffix);
        return item.map(value -> new DraftStationPairFarePath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftCapLevelPath> draftCapLevelPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/cap-levels/", suffix);
        return item.map(value -> new DraftCapLevelPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftStationChargePath> draftStationChargePath(
            String path,
            StationChargeEditor editor,
            String suffix
    ) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(
                path, "/" + editor.collectionPath + "/", suffix
        );
        return item.map(value -> new DraftStationChargePath(value.draftId(), value.itemId()));
    }

    private static String stationChargeCollectionUrl(String draftId, StationChargeEditor editor) {
        return "/admin/fare-data/drafts/" + urlPart(draftId) + "/" + editor.collectionPath;
    }

    private static String stationChargeItemUrl(DraftStationChargePath path, StationChargeEditor editor) {
        return stationChargeCollectionUrl(path.draftId(), editor) + "/" + urlPart(path.rowKey());
    }

    private static Optional<DraftBusTramFarePath> draftBusTramFarePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/surface-fares/", suffix);
        return item.map(value -> new DraftBusTramFarePath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftMjtOverridePath> draftMjtOverridePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/mjt-overrides/", suffix);
        return item.map(value -> new DraftMjtOverridePath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftMjtExtraChunksPath> draftMjtExtraChunksPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/mjt-extra-chunks/", suffix);
        return item.map(value -> new DraftMjtExtraChunksPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftPublicHolidayPath> draftPublicHolidayPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/public-holidays/", suffix);
        return item.map(value -> new DraftPublicHolidayPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftOsiLinkPath> draftOsiLinkPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/osi-links/", suffix);
        return item.map(value -> new DraftOsiLinkPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftRoutePricingPath> draftRoutePricingPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/route-pricing/", suffix);
        return item.map(value -> new DraftRoutePricingPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftRouteDescriptionPath> draftRouteDescriptionPath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/route-descriptions/", suffix);
        return item.map(value -> new DraftRouteDescriptionPath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftRouteCandidatePath> draftRouteCandidatePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/route-candidates/", suffix);
        return item.map(value -> new DraftRouteCandidatePath(value.draftId(), value.itemId()));
    }

    private static Optional<DraftEditorItemPath> draftEditorItemPath(String path, String marker, String suffix) {
        String prefix = "/admin/fare-data/drafts/";
        String pathSuffix = suffix == null ? "" : suffix;
        if (path == null || !path.startsWith(prefix) || !path.endsWith(pathSuffix)
                || path.length() <= prefix.length() + pathSuffix.length()) {
            return Optional.empty();
        }
        String value = path.substring(prefix.length(), path.length() - pathSuffix.length());
        int markerIndex = value.indexOf(marker);
        if (markerIndex <= 0) {
            return Optional.empty();
        }
        String draftId = value.substring(0, markerIndex);
        String itemId = value.substring(markerIndex + marker.length());
        // Composite row keys already use their own base64url encoding (Web Routes section 1(4)).
        if (itemId.startsWith("~") && switch (marker) {
            case "/fare-table/", "/station-pair-fares/", "/cap-levels/", "/entry-charges/",
                    "/no-entry-exit-charges/", "/surface-fares/", "/mjt-overrides/",
                    "/mjt-extra-chunks/", "/route-pricing/" -> true;
            default -> false;
        }) return Optional.empty();
        return RouteSegments.identifier(draftId).flatMap(draft -> RouteSegments.identifier(itemId)
                .map(item -> new DraftEditorItemPath(draft, item)));
    }

    private static Optional<DraftStationPath> draftStationPath(String path, String suffix) {
        return draftEditorItemPath(path, "/stations/", suffix)
                .map(item -> new DraftStationPath(item.draftId(), item.itemId()));
    }

    private static Optional<DraftStationGroupPath> draftStationGroupPath(String path, String suffix) {
        return draftEditorItemPath(path, "/station-groups/", suffix)
                .map(item -> new DraftStationGroupPath(item.draftId(), item.itemId()));
    }

    private static Optional<DraftNetworkNodePath> draftNetworkNodePath(String path, String suffix) {
        Optional<DraftEditorItemPath> item = draftEditorItemPath(path, "/network-nodes/", suffix);
        return item.map(value -> new DraftNetworkNodePath(value.draftId(), value.itemId()));
    }

    private static String cardsFragment(List<CardNumber> cards) {
        if (cards.isEmpty()) {
            return "<p class=\"message\">No cards are associated.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Card number</th><th></th></tr></thead><tbody>");
        for (CardNumber card : cards) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(card.value())))
                    .append("</td><td><a href=\"/customer/cards/")
                    .append(urlPart(card.value()))
                    .append("\">Open</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    static String customerQueueMessage(String queued) {
        return switch (queued == null ? "" : queued) {
            case "top-up" -> "Top-up queued. Present the card at a barrier or validator to add it to the card.";
            case "travelcard" -> "Travelcard queued. Present the card at a barrier or validator to load it onto the card.";
            default -> "";
        };
    }

    private static String travelcardsFragment(List<TravelcardEntitlement> travelcards) {
        if (travelcards.isEmpty()) {
            return "<p class=\"message\">No Travelcards are stored on this card.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Zones</th><th>Valid from</th><th>Valid until</th></tr></thead><tbody>");
        for (TravelcardEntitlement travelcard : travelcards) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(PassengerZoneRangeFormatter.format(travelcard.zoneCoverage())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.date(travelcard.validFrom())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.date(travelcard.validUntil())))
                    .append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String pendingFulFragment(List<FulInstruction> instructions, boolean administrator) {
        if (instructions.isEmpty()) {
            return "<p class=\"message\">No retained instructions are pending.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Type</th><th>Value</th><th>Issued</th></tr></thead><tbody>");
        for (FulInstruction instruction : instructions) {
            html.append("<tr><td>")
                    .append(instructionTypeHtml(instruction, administrator))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(fulValue(instruction)))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(administrator
                            ? UkDateDisplay.dateTime(instruction.issuedAt())
                            : UkDateDisplay.customerDateTime(instruction.issuedAt())))
                    .append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String failedFulFragment(List<FulInstructionFailure> failures, boolean administrator) {
        if (failures.isEmpty()) {
            return "<p class=\"message\">No retained instructions have failed.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Type</th><th>Value</th><th>Failed</th><th>Reason</th></tr></thead><tbody>");
        for (FulInstructionFailure failure : failures) {
            html.append("<tr><td>")
                    .append(instructionTypeHtml(failure.instruction(), administrator))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(fulValue(failure.instruction())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(administrator
                            ? UkDateDisplay.dateTime(failure.failedAt())
                            : UkDateDisplay.customerDateTime(failure.failedAt())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(fulFailureReason(failure.reason())))
                    .append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String instructionTypeHtml(FulInstruction instruction, boolean administrator) {
        String label = HtmlTemplateRenderer.escape(fulTypeLabel(instruction.type()));
        if (!administrator) {
            return label;
        }
        return label + "<span class=\"instruction-reference\">Reference "
                + HtmlTemplateRenderer.escape(instruction.instructionId().value()) + "</span>";
    }

    private static String fulFailureReason(FulInstructionFailureReason reason) {
        return switch (reason) {
            case TRAVELCARD_COVERAGE_NOT_CONTIGUOUS ->
                    "Travelcard zones would not be contiguous with products already on the card.";
            case INVALID_INSTRUCTION -> "The retained instruction was invalid and could not be applied.";
        };
    }

    static String fulTypeLabel(FulInstructionType type) {
        return switch (type) {
            case TOP_UP -> "Top-up";
            case REFUND -> "Refund";
            case TERMINATION -> "Card termination";
            case TRAVELCARD_LOAD -> "Travelcard";
            case CONCESSION_UPDATE -> "Concession update";
        };
    }

    private String topUpOptionsFragment() {
        StringBuilder html = new StringBuilder();
        for (Money amount : services.customerBackOfficeService().topUpOptions()) {
            html.append("<option value=\"")
                    .append(amount.pence())
                    .append("\">")
                    .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(amount)))
                    .append("</option>");
        }
        return html.toString();
    }

    private String travelcardProductOptionsFragment(String selectedProductId) {
        return customerTravelcardProductOptionsFragment(
                services.customerBackOfficeService().availableTravelcardProducts(),
                selectedProductId
        );
    }

    private static String customerTravelcardProductOptionsFragment(
            List<TravelcardProductConfiguration> products,
            String selectedProductId
    ) {
        if (products.isEmpty()) {
            return "<option value=\"\" disabled>No products configured</option>";
        }
        StringBuilder html = new StringBuilder();
        for (TravelcardProductConfiguration product : products) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(product.id()))
                    .append("\"");
            if (product.id().equals(selectedProductId)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(product.displayName()))
                    .append(" - ")
                    .append(HtmlTemplateRenderer.escape(PassengerZoneRangeFormatter.format(product.zoneCoverage())))
                    .append(", ")
                    .append(product.validityDays())
                    .append(" days, ")
                    .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(product.fare())))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String adminAccountsFragment(List<AdminAccountSummary> accounts) {
        if (accounts.isEmpty()) {
            return "<p class=\"message\">No administrator accounts are configured.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Administrator</th><th>Status</th><th>Created</th><th></th></tr></thead><tbody>");
        for (AdminAccountSummary account : accounts) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(account.username()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(account.adminId().toString()))
                    .append("</span></td><td>")
                    .append(account.disabled() ? "Disabled" : "Active");
            if (account.current()) {
                html.append("<br><span class=\"muted\">Current account</span>");
            }
            html.append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.dateTime(account.createdAt())))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/accounts/")
                    .append(urlPart(account.adminId().toString()))
                    .append("\">Manage</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminAccountStatusActionFragment(AdminAccountSummary account) {
        if (account.current()) {
            return "<p class=\"message\">This is the account currently in use.</p>";
        }
        String action = account.disabled() ? "enable" : "disable";
        String label = account.disabled() ? "Re-enable account" : "Disable account";
        return "<p><a href=\"/admin/accounts/"
                + urlPart(account.adminId().toString())
                + "/"
                + action
                + "\">"
                + HtmlTemplateRenderer.escape(label)
                + "</a></p>";
    }

    private static String adminTravelcardProductsFragment(List<TravelcardProductConfiguration> products) {
        if (products.isEmpty()) {
            return "<p class=\"message\">No Travelcard products are configured.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Product</th><th>Zones</th><th>Fare</th><th>Validity</th><th>Status</th><th></th></tr></thead><tbody>");
        for (TravelcardProductConfiguration product : products) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(product.id())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(product.displayName()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(product.zoneCoverage().numbers().toString()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(product.fare())))
                    .append("</td><td>")
                    .append(product.validityDays())
                    .append(" days</td><td>")
                    .append(product.available() ? "Available" : "Unavailable")
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/travelcards/")
                    .append(urlPart(product.id()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminDefectsFragment(List<AdminValidationMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return "";
        }
        StringBuilder html = new StringBuilder("<div class=\"defect-list\" role=\"alert\"><strong>Submission not accepted</strong><ul>");
        for (AdminValidationMessage message : messages) {
            html.append("<li><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(message.path()))
                    .append("</span>: ")
                    .append(HtmlTemplateRenderer.escape(message.message()));
            message.submittedValue()
                    .filter(value -> !value.isBlank())
                    .ifPresent(value -> html.append(" Submitted: ")
                            .append(HtmlTemplateRenderer.escape(value)));
            html.append("</li>");
        }
        return html.append("</ul></div>").toString();
    }

    private static Map<String, String> trustedWithFieldErrors(
            Map<String, String> trustedValues,
            AdminFieldErrorIndex errors,
            String... paths
    ) {
        Map<String, String> values = new LinkedHashMap<>(trustedValues);
        values.put("defects", errors.summaryFragment());
        for (String path : paths) {
            values.put(path + "Attributes", errors.attributesFor(path));
            values.put(path + "Error", errors.inlineFragmentFor(path));
        }
        return Map.copyOf(values);
    }

    private static Map<String, String> trustedWithFormAwareFieldErrors(
            Map<String, String> trustedValues,
            AdminFieldErrorIndex errors,
            String[] placeholders,
            Map<String, String> activePlaceholderPaths
    ) {
        Map<String, String> values = new LinkedHashMap<>(trustedValues);
        values.put("defects", errors.summaryFragment());
        for (String placeholder : placeholders) {
            values.put(placeholder + "Attributes", "");
            values.put(placeholder + "Error", "");
        }
        activePlaceholderPaths.forEach((placeholder, path) -> {
            values.put(placeholder + "Attributes", errors.attributesFor(path));
            values.put(placeholder + "Error", errors.inlineFragmentFor(path));
        });
        return Map.copyOf(values);
    }

    private static String adminBundleChangesFragment(List<AdminBundleSectionChange> changes) {
        if (changes == null || changes.isEmpty()) {
            return "<p class=\"message\">No configuration sections will be changed.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Section</th><th>Additions</th><th>Replacements</th><th>Removals</th><th>Final count</th></tr></thead><tbody>");
        for (AdminBundleSectionChange change : changes) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(change.sectionName()))
                    .append("</td><td>")
                    .append(change.additions())
                    .append("</td><td>")
                    .append(change.replacements())
                    .append("</td><td>")
                    .append(adminBundleRemovalFragment(change))
                    .append("</td><td>")
                    .append(change.finalCount())
                    .append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminBundleRemovalFragment(AdminBundleSectionChange change) {
        if (change.removals() == 0) {
            return "0";
        }
        StringBuilder html = new StringBuilder();
        html.append(change.removals());
        if (!change.removalIds().isEmpty()) {
            html.append("<br><span class=\"muted\">");
            int shown = Math.min(change.removalIds().size(), 12);
            for (int i = 0; i < shown; i++) {
                if (i > 0) {
                    html.append(", ");
                }
                html.append(HtmlTemplateRenderer.escape(change.removalIds().get(i)));
            }
            if (change.removals() > shown) {
                html.append(", and ").append(change.removals() - shown).append(" more");
            }
            html.append("</span>");
        }
        return html.toString();
    }

    private static String adminFareDataDraftsFragment(List<AdminFareDataDraftSummary> drafts) {
        if (drafts == null || drafts.isEmpty()) {
            return "<p class=\"message\">No fare data drafts are recorded.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Draft</th><th>Base</th><th>Target</th><th>Updated</th><th>Status</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftSummary draft : drafts) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(draft.displayName()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(draft.draftId()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(draft.baseSnapshotId().orElse("")))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(draft.targetSnapshotId()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.isoDateOrOriginal(draft.validFrom())))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.dateTime(draft.updatedAt())))
                    .append("</td><td>")
                    .append(draft.valid() ? "Valid" : draft.validationMessages().size() + " defects")
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(urlPart(draft.draftId()))
                    .append("\">Open</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataSnapshotOptionsFragment(
            List<AdminFareDataSnapshotSummary> snapshots,
            String selectedSnapshotId
    ) {
        StringBuilder html = new StringBuilder();
        if (selectedSnapshotId != null && !selectedSnapshotId.isBlank() && !BLANK_FARE_DATA_BASE.equals(selectedSnapshotId)
                && (snapshots == null || snapshots.stream().noneMatch(row -> row.snapshotId().equals(selectedSnapshotId)))) {
            html.append(unavailableOption(selectedSnapshotId));
        }
        if (snapshots == null || snapshots.isEmpty()) {
            return html.append("<option value=\"")
                    .append(BLANK_FARE_DATA_BASE)
                    .append("\">Blank baseline</option>")
                    .toString();
        }
        for (AdminFareDataSnapshotSummary snapshot : snapshots) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(snapshot.snapshotId()))
                    .append("\"");
            if (snapshot.snapshotId().equals(selectedSnapshotId)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(snapshot.snapshotId()))
                    .append(" (")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.date(snapshot.validFrom())))
                    .append(")</option>");
        }
        html.append("<option value=\"")
                .append(BLANK_FARE_DATA_BASE)
                .append("\"");
        if (BLANK_FARE_DATA_BASE.equals(selectedSnapshotId)) {
            html.append(" selected");
        }
        return html.append(">Blank baseline</option>").toString();
    }

    private static String adminDraftValidationFragment(List<AdminValidationMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return "<p class=\"message\">Draft validates.</p>";
        }
        return adminDefectsFragment(messages);
    }

    private static String adminFareDataDraftStationsFragment(
            String draftId,
            List<AdminFareDataDraftStation> stations
    ) {
        if (stations == null || stations.isEmpty()) {
            return "<p class=\"message\">No stations are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Station</th><th>POM short name</th><th>Zones</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftStation station : stations) {
            String stationUrlPart = urlPart(station.stationId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(station.stationId())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(station.displayName()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(station.pomShortName()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(station.zones().numbers().toString()))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/stations/")
                    .append(stationUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/stations/")
                    .append(stationUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftStationGroupsFragment(
            String draftId,
            List<AdminFareDataDraftStationGroup> groups
    ) {
        if (groups == null || groups.isEmpty()) {
            return "<p class=\"message\">No station groups are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Group</th><th>Stations</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftStationGroup group : groups) {
            String groupUrlPart = urlPart(group.groupId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(group.groupId())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(group.purpose()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape("[" + group.stationIdsText() + "]"))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/station-groups/")
                    .append(groupUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/station-groups/")
                    .append(groupUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftNetworkNodesFragment(
            String draftId,
            List<AdminFareDataDraftNetworkNode> nodes
    ) {
        if (nodes == null || nodes.isEmpty()) {
            return "<p class=\"message\">No transport-network nodes are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Node</th><th>Station</th><th>Kind</th><th>Status</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftNetworkNode node : nodes) {
            String itemUrl = "/admin/fare-data/drafts/" + draftUrlPart + "/network-nodes/" + urlPart(node.nodeId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(node.nodeId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(node.stationId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(node.kind()))
                    .append("</td><td>")
                    .append(node.inService() ? "In service" : "Out of service")
                    .append("</td><td class=\"row-actions\"><a href=\"")
                    .append(itemUrl)
                    .append("\">Edit</a><a href=\"")
                    .append(itemUrl)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftStationOptionsFragment(List<AdminFareDataDraftStation> stations) {
        if (stations == null || stations.isEmpty()) {
            return "";
        }
        StringBuilder html = new StringBuilder();
        for (AdminFareDataDraftStation station : stations) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.token(station.stationId())))
                    .append("\">")
                    .append(HtmlTemplateRenderer.escape(station.displayName()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String adminFareDataDraftStationOptionsFragment(
            List<AdminFareDataDraftStation> stations,
            String selectedStationId
    ) {
        StringBuilder html = new StringBuilder();
        boolean selectedFound = false;
        for (AdminFareDataDraftStation station : stations) {
            boolean selected = station.stationId().equals(selectedStationId);
            selectedFound |= selected;
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(station.stationId()))
                    .append("\"")
                    .append(selected ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(station.displayName()))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedStationId, selectedFound);
        return html.toString();
    }

    private static String adminNetworkNodeOptionsFragment(
            List<AdminFareDataDraftNetworkNode> nodes, String selectedNodeId
    ) {
        StringBuilder html = new StringBuilder();
        for (AdminFareDataDraftNetworkNode node : nodes) {
            html.append("<option value=\"").append(HtmlTemplateRenderer.escape(node.nodeId())).append("\"")
                    .append(node.nodeId().equals(selectedNodeId) ? " selected" : "").append(">")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(node.nodeId()) + " ("
                            + AdminIdentifierList.label(node.stationId()) + ")"))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedNodeId,
                nodes.stream().anyMatch(node -> node.nodeId().equals(selectedNodeId)));
        return html.toString();
    }

    private static String adminServiceEdgesFragment(
            String draftId, String csrf, List<AdminFareDataDraftServiceEdge> rows
    ) {
        if (rows.isEmpty()) return "<p class=\"message\">No service edges are configured.</p>";
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Edge</th><th>Nodes</th><th>Fare path</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftServiceEdge row : rows) {
            html.append("<tr><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.edgeId()))).append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.fromNodeId()) + " -> "
                            + AdminIdentifierList.label(row.toNodeId()))).append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(row.serviceGroup() + " zones " + row.zonesText() + ", weight " + row.weight()))
                    .append("</td><td>").append(networkDeleteForm(draftId, csrf, "serviceEdges", row.edgeId())).append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminTransferEdgesFragment(
            String draftId, String csrf, List<AdminFareDataDraftTransferEdge> rows
    ) {
        if (rows.isEmpty()) return "<p class=\"message\">No transfer edges are configured.</p>";
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Edge</th><th>Nodes</th><th>Interchange</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftTransferEdge row : rows) {
            html.append("<tr><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.edgeId()))).append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.fromNodeId()) + " -> "
                            + AdminIdentifierList.label(row.toNodeId()))).append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(row.interchangeName() + ", weight " + row.weight()))
                    .append("</td><td>").append(networkDeleteForm(draftId, csrf, "transferEdges", row.edgeId())).append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminPinkReadersFragment(
            String draftId, String csrf, List<AdminFareDataDraftPinkReader> rows
    ) {
        if (rows.isEmpty()) return "<p class=\"message\">No pink readers are configured.</p>";
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Reader</th><th>Station</th><th>Transfer edges</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftPinkReader row : rows) {
            html.append("<tr><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.readerId()))).append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.stationId()) + " demonstrates "
                            + AdminIdentifierList.label(row.demonstratesStationId())))
                    .append("</td><td>").append(HtmlTemplateRenderer.escape(row.transferEdgesText()))
                    .append("</td><td>").append(networkDeleteForm(draftId, csrf, "pinkReaders", row.readerId())).append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String networkDeleteForm(String draftId, String csrf, String kind, String id) {
        return "<form method=\"post\" action=\"/admin/fare-data/drafts/" + urlPart(draftId)
                + "/network-links\"><input type=\"hidden\" name=\"_csrf\" value=\"" + HtmlTemplateRenderer.escape(csrf)
                + "\"><input type=\"hidden\" name=\"networkKind\" value=\"" + kind
                + "\"><input type=\"hidden\" name=\"id\" value=\"" + HtmlTemplateRenderer.escape(id)
                + "\"><label><input type=\"checkbox\" name=\"confirmed\" required> Confirm deletion</label>"
                + "<button type=\"submit\" name=\"delete\" value=\"on\">Delete</button></form>";
    }

    private static String adminCapRulesFragment(
            String draftId, String csrf, List<AdminFareDataDraftCapRule> rules
    ) {
        if (rules.isEmpty()) return "<p class=\"message\">No cap identities are configured.</p>";
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Identity</th><th>Rule</th><th>Eligibility</th><th>Window</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftCapRule rule : rules) {
            html.append("<tr><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(rule.identityId())))
                    .append("<br><span class=\"muted\">").append(HtmlTemplateRenderer.escape(rule.accountingWindow() + (rule.zonal() ? ", zonal" : ", non-zonal")))
                    .append("</span></td><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(rule.ruleId())))
                    .append(rule.overrideDate().map(date -> "<br><span class=\"muted\">Override "
                            + HtmlTemplateRenderer.escape(UkDateDisplay.isoDateOrOriginal(date)) + "</span>").orElse(""))
                    .append("</td><td>").append(HtmlTemplateRenderer.escape(String.join(", ", rule.eligibleJourneys())))
                    .append("</td><td>").append(HtmlTemplateRenderer.escape(rule.startRailwayTime() + " to " + rule.endRailwayTime()))
                    .append("</td><td>").append(capDeleteForm(draftId, csrf, rule, false))
                    .append(capDeleteForm(draftId, csrf, rule, true)).append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String capDeleteForm(
            String draftId, String csrf, AdminFareDataDraftCapRule rule, boolean wholeIdentity
    ) {
        return "<form method=\"post\" action=\"/admin/fare-data/drafts/" + urlPart(draftId)
                + "/cap-identities\"><input type=\"hidden\" name=\"_csrf\" value=\"" + HtmlTemplateRenderer.escape(csrf)
                + "\"><input type=\"hidden\" name=\"identityId\" value=\"" + HtmlTemplateRenderer.escape(rule.identityId())
                + "\"><input type=\"hidden\" name=\"ruleId\" value=\"" + HtmlTemplateRenderer.escape(rule.ruleId())
                + "\"><input type=\"hidden\" name=\"overrideDate\" value=\"" + HtmlTemplateRenderer.escape(rule.overrideDate().orElse(""))
                + "\"><label><input type=\"checkbox\" name=\"confirmed\" required> Confirm deletion</label>"
                + "<button type=\"submit\" name=\"" + (wholeIdentity ? "deleteIdentity" : "deleteRule")
                + "\" value=\"on\">" + (wholeIdentity ? "Delete identity" : "Delete rule") + "</button></form>";
    }

    private static String adminFareDataDraftFareScalesFragment(
            String draftId,
            List<AdminFareDataDraftFareScale> fareScales
    ) {
        if (fareScales == null || fareScales.isEmpty()) {
            return "<p class=\"message\">No fare scales are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Fare scale</th><th>Family</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftFareScale fareScale : fareScales) {
            String fareScaleUrlPart = urlPart(fareScale.fareScaleId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(fareScale.fareScaleId())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(fareScale.displayName()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(fareScale.family()))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/fare-scales/")
                    .append(fareScaleUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/fare-scales/")
                    .append(fareScaleUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftFareScaleRulesFragment(
            String draftId,
            List<AdminFareDataDraftFareScaleRule> rules
    ) {
        if (rules == null || rules.isEmpty()) {
            return "<p class=\"message\">No fare scale rules are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Rule</th><th>Scale</th><th>Tariff attributes</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftFareScaleRule rule : rules) {
            String ruleUrlPart = urlPart(rule.ruleId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(rule.ruleId())))
                    .append("<br><span class=\"muted\">Priority ")
                    .append(rule.priority())
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(rule.fareScaleId())))
                    .append("</td><td><span class=\"muted\">All:</span> ")
                    .append(HtmlTemplateRenderer.escape("[" + rule.requiredAllAttributesText() + "]"))
                    .append("<br><span class=\"muted\">Any:</span> ")
                    .append(HtmlTemplateRenderer.escape("[" + rule.requiredAnyAttributesText() + "]"))
                    .append("<br><span class=\"muted\">Permitted:</span> ")
                    .append(HtmlTemplateRenderer.escape("[" + rule.permittedAttributesText() + "]"))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/fare-scale-rules/")
                    .append(ruleUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/fare-scale-rules/")
                    .append(ruleUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String previousOption(String value, String... choices) {
        return value.isBlank() || List.of(choices).contains(value) ? "" : unavailableOption(value);
    }

    private static String unavailableOption(String value) {
        String escaped = HtmlTemplateRenderer.escape(value);
        return "<option value=\"" + escaped + "\" selected>" + escaped + " (unavailable)</option>";
    }

    private static String adminFareDataDraftFareScaleOptionsFragment(
            List<AdminFareDataDraftFareScale> fareScales,
            String selectedFareScaleId
    ) {
        StringBuilder html = new StringBuilder();
        if (!selectedFareScaleId.isBlank()
                && fareScales.stream().noneMatch(row -> row.fareScaleId().equals(selectedFareScaleId))) {
            html.append(unavailableOption(selectedFareScaleId));
        }
        for (AdminFareDataDraftFareScale fareScale : fareScales) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(fareScale.fareScaleId()))
                    .append("\"");
            if (fareScale.fareScaleId().equals(selectedFareScaleId)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(fareScale.displayName()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String adminFareDataDraftOptionalFareScaleOptionsFragment(
            List<AdminFareDataDraftFareScale> fareScales,
            String selectedFareScaleId
    ) {
        StringBuilder html = new StringBuilder("<option value=\"\"");
        if (selectedFareScaleId == null || selectedFareScaleId.isBlank()) {
            html.append(" selected");
        }
        html.append(">Resolve from fare-scale rules</option>");
        boolean selectedFound = selectedFareScaleId == null || selectedFareScaleId.isBlank();
        for (AdminFareDataDraftFareScale fareScale : fareScales) {
            boolean selected = fareScale.fareScaleId().equals(selectedFareScaleId);
            selectedFound |= selected;
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(fareScale.fareScaleId()))
                    .append("\"")
                    .append(selected ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(fareScale.displayName()))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedFareScaleId, selectedFound);
        return html.toString();
    }

    private static String adminFareDataDraftRoutePricingFareScaleOptionsFragment(
            List<AdminFareDataDraftFareScale> fareScales,
            String selectedFareScaleId
    ) {
        StringBuilder html = new StringBuilder("<option value=\"\"");
        if (selectedFareScaleId == null || selectedFareScaleId.isBlank()) {
            html.append(" selected");
        }
        html.append(">Select fare scale</option>");
        boolean selectedFound = selectedFareScaleId == null || selectedFareScaleId.isBlank();
        for (AdminFareDataDraftFareScale fareScale : fareScales) {
            boolean selected = fareScale.fareScaleId().equals(selectedFareScaleId);
            selectedFound |= selected;
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(fareScale.fareScaleId()))
                    .append("\"")
                    .append(selected ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(fareScale.displayName()))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedFareScaleId, selectedFound);
        return html.toString();
    }

    private static String adminFareDataDraftFareTableEntriesFragment(
            String draftId,
            List<AdminFareDataDraftFareTableEntry> entries
    ) {
        if (entries == null || entries.isEmpty()) {
            return "<p class=\"message\">No fare table entries are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Zones</th><th>Fare scale</th><th>Discount</th><th>Peak status</th><th>Amount</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftFareTableEntry entry : entries) {
            String rowUrlPart = urlPart(entry.rowKey());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(entry.zonesText()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(entry.fareScaleId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(entry.discount())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(entry.peakStatus().name()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(entry.amountPenceText()))
                    .append("p</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/fare-table/")
                    .append(rowUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/fare-table/")
                    .append(rowUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareTableZoneCheckboxesFragment(String selectedZones) {
        java.util.Set<Integer> selected = new java.util.HashSet<>();
        for (String token : selectedZones == null ? new String[0] : selectedZones.split("[,\\s]+")) {
            if (token.isBlank()) continue;
            try {
                // Direct submissions can contain ranges as well as individual zones.
                selected.addAll(AdminFareDataDraftService.parseZoneSet(token).numbers());
            } catch (IllegalArgumentException ignored) {
                // Invalid compatibility input remains represented by the linked summary.
            }
        }
        StringBuilder html = new StringBuilder("<div class=\"checkbox-grid\">");
        for (int zone = 1; zone <= 15; zone++) {
            html.append("<label><input type=\"checkbox\" name=\"zone\" value=\"")
                    .append(zone)
                    .append("\"")
                    .append(selected.contains(zone) ? " checked" : "")
                    .append("> Zone ")
                    .append(zone)
                    .append("</label>");
        }
        return html.append("</div>").toString();
    }

    private static String adminFareDiscountOptionsFragment(
            List<AdminFareDiscountOption> options,
            String selectedDiscount
    ) {
        StringBuilder html = new StringBuilder();
        if (!selectedDiscount.isBlank()
                && options.stream().noneMatch(row -> row.value().equals(selectedDiscount))) {
            html.append(unavailableOption(selectedDiscount));
        }
        for (AdminFareDiscountOption option : options) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(option.value()))
                    .append("\"")
                    .append(option.value().equals(selectedDiscount) ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(option.label()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String adminFareDataDraftBusTramFaresFragment(
            String draftId,
            List<AdminFareDataDraftBusTramFare> fares
    ) {
        if (fares == null || fares.isEmpty()) {
            return "<p class=\"message\">No bus or tram fares are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Mode</th><th>Discount</th><th>Amount</th><th></th>"
                        + "</tr></thead><tbody>"
        );
        for (AdminFareDataDraftBusTramFare fare : fares) {
            String rowUrlPart = urlPart(fare.rowKey());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(fare.mode().name()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(fare.discount())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(fare.amountPenceText()))
                    .append("p</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/surface-fares/")
                    .append(rowUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/surface-fares/")
                    .append(rowUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftStationPairFaresFragment(
            String draftId,
            List<AdminFareDataDraftStationPairFare> fares
    ) {
        if (fares == null || fares.isEmpty()) {
            return "<p class=\"message\">No station-pair fares are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Fare</th><th>Journey</th><th>Discount</th>"
                        + "<th>Peak status</th><th>Amount</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftStationPairFare fare : fares) {
            String rowUrlPart = urlPart(fare.rowKey());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(fare.fareId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(fare.originStationId())))
                    .append(" to ")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(fare.destinationStationId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(fare.discount())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(fare.peakStatus().name()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(fare.amountPenceText()))
                    .append("p</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/station-pair-fares/")
                    .append(rowUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/station-pair-fares/")
                    .append(rowUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftCapLevelsFragment(
            String draftId,
            List<AdminFareDataDraftCapLevel> levels
    ) {
        if (levels == null || levels.isEmpty()) {
            return "<p class=\"message\">No cap levels are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Cap identity</th><th>Zones</th><th>Discount</th>"
                        + "<th>Amount</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftCapLevel level : levels) {
            String itemUrl = "/admin/fare-data/drafts/" + draftUrlPart + "/cap-levels/" + urlPart(level.rowKey());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(level.capIdentityId())))
                    .append("</td><td>")
                    .append(level.zones().isEmpty() ? "Non-zonal" : HtmlTemplateRenderer.escape(level.zonesText()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(level.discount())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(level.amountPenceText()))
                    .append("p</td><td class=\"row-actions\"><a href=\"")
                    .append(itemUrl)
                    .append("\">Edit</a><a href=\"")
                    .append(itemUrl)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftCapIdentityOptionsFragment(
            List<AdminFareDataDraftCapIdentityOption> identities,
            String selectedIdentityId
    ) {
        if (identities == null || identities.isEmpty()) {
            return (selectedIdentityId == null || selectedIdentityId.isBlank() ? "" : unavailableOption(selectedIdentityId))
                    + "<option value=\"\" disabled>No cap identities configured</option>";
        }
        StringBuilder html = new StringBuilder();
        for (AdminFareDataDraftCapIdentityOption identity : identities) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(identity.capIdentityId()))
                    .append("\"");
            if (identity.capIdentityId().equals(selectedIdentityId)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(identity.capIdentityId())))
                    .append(identity.zonal() ? " (zonal)" : " (non-zonal)")
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedIdentityId,
                identities.stream().anyMatch(identity -> identity.capIdentityId().equals(selectedIdentityId)));
        return html.toString();
    }

    private static String adminFareDataDraftPublicHolidaysFragment(
            String draftId,
            List<AdminFareDataDraftPublicHoliday> holidays
    ) {
        if (holidays == null || holidays.isEmpty()) {
            return "<p class=\"message\">No public holidays are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Date</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftPublicHoliday holiday : holidays) {
            String date = HtmlTemplateRenderer.escape(UkDateDisplay.isoDateOrOriginal(holiday.dateText()));
            html.append("<tr><td>")
                    .append(date)
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/public-holidays/")
                    .append(urlPart(holiday.dateText()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftOsiLinksFragment(
            String draftId,
            List<AdminFareDataDraftOsiLink> links
    ) {
        if (links == null || links.isEmpty()) {
            return "<p class=\"message\">No OSI links are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>OSI</th><th>Stations</th><th>Window</th><th>Routing evidence</th>"
                        + "<th>Status</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftOsiLink link : links) {
            String itemUrl = "/admin/fare-data/drafts/" + draftUrlPart + "/osi-links/" + urlPart(link.osiId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(link.osiId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(link.fromStationId())))
                    .append(link.directional() ? " to " : " and ")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(link.toStationId())))
                    .append(link.fromDeviceIds().isEmpty() ? "" : "<br>"
                            + HtmlTemplateRenderer.escape(String.join(", ", link.fromDeviceIds()))
                            + (link.directional() ? " to " : " and ")
                            + HtmlTemplateRenderer.escape(String.join(", ", link.toDeviceIds())))
                    .append("</td><td>")
                    .append(link.windowSeconds())
                    .append(" seconds; weight ")
                    .append(link.weight())
                    .append("</td><td>")
                    .append(link.routeDemonstrationEligible()
                            ? "Eligible: " + HtmlTemplateRenderer.escape(link.demonstratesStationsText())
                            : "Not eligible")
                    .append("</td><td>")
                    .append(link.fromStationId().equals(link.toStationId()) && link.fromDeviceIds().isEmpty()
                            ? "<strong>Needs repair</strong> — edit this link to add both gateline device lists."
                            : link.inService() ? "In service" : "Out of service")
                    .append("</td><td class=\"row-actions\"><a href=\"")
                    .append(itemUrl)
                    .append("\">Edit</a><a href=\"")
                    .append(itemUrl)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftStationChargesFragment(
            String draftId,
            List<AdminFareDataDraftStationCharge> charges,
            StationChargeEditor editor
    ) {
        if (charges == null || charges.isEmpty()) {
            return "<p class=\"message\">No " + editor.itemLabel.toLowerCase()
                    + " rows are configured in this draft.</p>";
        }
        String collectionUrl = stationChargeCollectionUrl(draftId, editor);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Station</th><th>Discount</th><th>Peak status</th>"
                        + "<th>Charge</th><th>Threshold</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftStationCharge charge : charges) {
            String itemUrl = collectionUrl + "/" + urlPart(charge.rowKey());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(charge.stationId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(charge.discount())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(charge.peakStatus().name()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(charge.chargePenceText()))
                    .append("p</td><td>")
                    .append(HtmlTemplateRenderer.escape(charge.thresholdPenceText()))
                    .append("p</td><td class=\"row-actions\"><a href=\"")
                    .append(itemUrl)
                    .append("\">Edit</a><a href=\"")
                    .append(itemUrl)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftMjtExtraChunksFragment(
            String draftId, List<AdminFareDataDraftMjtExtraChunks> rules
    ) {
        if (rules == null || rules.isEmpty()) {
            return "<p class=\"message\">No maximum journey time extra-chunk rules are configured.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Origin</th><th>Destination</th><th>Extra chunks</th>"
                        + "<th>Reason</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftMjtExtraChunks rule : rules) {
            html.append("<tr><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(rule.originStationId())))
                    .append("</td><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(rule.destinationStationId())))
                    .append("</td><td>").append(rule.chunksText()).append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(rule.reason()))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart).append("/mjt-extra-chunks/").append(urlPart(rule.rowKey()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftMjtOverridesFragment(
            String draftId, List<AdminFareDataDraftMjtOverride> overrides
    ) {
        if (overrides == null || overrides.isEmpty()) {
            return "<p class=\"message\">No explicit maximum journey time overrides are configured.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Origin</th><th>Destination</th><th>Time category</th>"
                        + "<th>Duration</th><th>Reason</th><th></th></tr></thead><tbody>");
        for (AdminFareDataDraftMjtOverride override : overrides) {
            html.append("<tr><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(override.originStationId())))
                    .append("</td><td>").append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(override.destinationStationId())))
                    .append("</td><td>").append(HtmlTemplateRenderer.escape(override.timeCategory().name()))
                    .append("</td><td>").append(override.durationSecondsText()).append(" seconds</td><td>")
                    .append(HtmlTemplateRenderer.escape(override.reason()))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart).append("/mjt-overrides/").append(urlPart(override.rowKey()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftRoutePricingFragment(
            String draftId,
            List<AdminFareDataDraftRoutePricing> rows
    ) {
        if (rows == null || rows.isEmpty()) {
            return "<p class=\"message\">No explicit route pricing rows are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Candidate</th><th>Discount</th><th>Peak status</th>"
                        + "<th>Pricing</th><th>Source</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftRoutePricing row : rows) {
            String rowUrlPart = urlPart(row.rowKey());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.candidateId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(row.discount())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(row.peakStatus().name()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(routePricingDescription(row)))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(row.fareSource()))
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-pricing/")
                    .append(rowUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-pricing/")
                    .append(rowUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String routePricingDescription(AdminFareDataDraftRoutePricing row) {
        if ("FIXED_AMOUNT_OVERRIDE".equals(row.pricingType())) {
            return "Fixed amount " + row.amountPenceText() + "p";
        }
        return "Fare table " + row.fareScaleId() + " / zones " + row.zonesText();
    }

    private static String adminFareDataDraftRouteEvidenceGroupsFragment(
            String draftId,
            String candidateId,
            List<AdminFareDataDraftRouteEvidenceGroup> groups
    ) {
        if (groups == null || groups.isEmpty()) {
            return "<p class=\"message\">No route evidence groups are configured for this candidate.</p>";
        }
        String basePath = "/admin/fare-data/drafts/" + urlPart(draftId) + "/route-candidates/"
                + urlPart(candidateId) + "/evidence";
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Group</th><th>Station</th><th>Methods</th><th>Flags</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftRouteEvidenceGroup group : groups) {
            for (int row = 0; row < group.requirements().size(); row++) {
                AdminFareDataDraftRouteEvidenceRequirement requirement = group.requirements().get(row);
                html.append("<tr><td>")
                        .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(group.displayId())));
                if (row == 0) {
                    html.append("<br><span class=\"row-actions\"><a href=\"")
                            .append(basePath)
                            .append("/groups/")
                            .append(group.groupIndex())
                            .append("\">Edit group</a><a href=\"")
                            .append(basePath)
                            .append("/groups/")
                            .append(group.groupIndex())
                            .append("/delete\">Delete group</a></span>");
                }
                html.append("</td><td>")
                        .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(requirement.stationId())))
                        .append("</td><td>")
                        .append(HtmlTemplateRenderer.escape(requirement.methodsText()))
                        .append("</td><td>")
                        .append(requirement.required() ? "Required" : "Recorded only")
                        .append("</td><td class=\"row-actions\"><a href=\"")
                        .append(basePath)
                        .append("/groups/")
                        .append(group.groupIndex())
                        .append("/requirements/")
                        .append(requirement.requirementIndex())
                        .append("\">Edit</a><a href=\"")
                        .append(basePath)
                        .append("/groups/")
                        .append(group.groupIndex())
                        .append("/requirements/")
                        .append(requirement.requirementIndex())
                        .append("/delete\">Delete</a></td></tr>");
            }
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftInitialEvidenceFields(
            List<AdminFareDataDraftStation> stations,
            AdminFormValues formValues,
            AdminFieldErrorIndex errors
    ) {
        String selectedStationId = formValues.value("initialEvidenceStationId");
        StringBuilder stationOptions = new StringBuilder("<option value=\"\"");
        if (selectedStationId.isBlank()) {
            stationOptions.append(" selected");
        }
        stationOptions.append(">No initial evidence</option>")
                .append(adminFareDataDraftStationOptionsFragment(stations, selectedStationId));
        String method = formValues.value("initialEvidenceMethod");
        return new StringBuilder("<label>Initial evidence station<select id=\"route-candidate-initial-evidence-station-id\" name=\"initialEvidenceStationId\" ")
                .append(errors.attributesFor("initialEvidenceStationId"))
                .append(">")
                .append(stationOptions)
                .append("</select>")
                .append(errors.inlineFragmentFor("initialEvidenceStationId"))
                .append("</label>")
                .append("<label>Initial evidence method<select id=\"route-candidate-initial-evidence-method\" name=\"initialEvidenceMethod\" ")
                .append(errors.attributesFor("initialEvidenceMethod"))
                .append(">")
                .append("<option value=\"\"")
                .append(method.isBlank() ? " selected" : "")
                .append(">No initial evidence</option>")
                .append(previousOption(method, "OSI", "CONTINUATION_ENTRY_AS_OSI", "PINK_READER"))
                .append("<option value=\"OSI\"")
                .append("OSI".equals(method) ? " selected" : "")
                .append(">OSI</option>")
                .append("<option value=\"CONTINUATION_ENTRY_AS_OSI\"")
                .append("CONTINUATION_ENTRY_AS_OSI".equals(method) ? " selected" : "")
                .append(">Continuation entry as OSI</option>")
                .append("<option value=\"PINK_READER\"")
                .append("PINK_READER".equals(method) ? " selected" : "")
                .append(">Pink reader</option></select>")
                .append(errors.inlineFragmentFor("initialEvidenceMethod"))
                .append("</label>")
                .toString();
    }

    private static String adminFareDataDraftRouteEvidenceInitialRequirementFields(
            List<AdminFareDataDraftStation> stations,
            AdminFormValues formValues,
            AdminFieldErrorIndex errors
    ) {
        return new StringBuilder("<label>Initial evidence station<select id=\"route-evidence-group-station-id\" name=\"evidenceStationId\" ")
                .append(errors.attributesFor("evidenceStationId"))
                .append(" required>")
                .append(adminFareDataDraftStationOptionsFragment(
                        stations, formValues.value("evidenceStationId")
                ))
                .append("</select>")
                .append(errors.inlineFragmentFor("evidenceStationId"))
                .append("</label>")
                .append("<fieldset id=\"route-evidence-group-methods\" ")
                .append(errors.attributesFor("evidenceMethods"))
                .append("><legend>Evidence methods</legend>")
                .append("<label><input type=\"checkbox\" name=\"groupOsi\" ")
                .append(formValues.checkedAttribute("groupOsi", false))
                .append("> OSI</label>")
                .append("<label><input type=\"checkbox\" name=\"groupContinuationEntryAsOsi\" ")
                .append(formValues.checkedAttribute("groupContinuationEntryAsOsi", false))
                .append("> Continuation entry as OSI</label>")
                .append("<label><input type=\"checkbox\" name=\"groupPinkReader\" ")
                .append(formValues.checkedAttribute("groupPinkReader", false))
                .append("> Pink reader</label>")
                .append(errors.inlineFragmentFor("evidenceMethods"))
                .append("</fieldset>")
                .toString();
    }

    private static String adminFareDataDraftRouteEvidenceGroupOptionsFragment(
            List<AdminFareDataDraftRouteEvidenceGroup> groups,
            String selectedGroupIndex
    ) {
        StringBuilder html = new StringBuilder();
        boolean selectedFound = false;
        for (AdminFareDataDraftRouteEvidenceGroup group : groups) {
            String groupIndex = String.valueOf(group.groupIndex());
            boolean selected = groupIndex.equals(selectedGroupIndex);
            selectedFound |= selected;
            html.append("<option value=\"")
                    .append(groupIndex)
                    .append("\"")
                    .append(selected ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(group.displayId())))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedGroupIndex, selectedFound);
        return html.toString();
    }

    private static String adminFareDataDraftRouteCandidatesFragment(
            String draftId,
            List<AdminFareDataDraftRouteCandidate> candidates
    ) {
        if (candidates == null || candidates.isEmpty()) {
            return "<p class=\"message\">No explicit route candidates are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Candidate</th><th>Journey</th><th>Route</th><th>Fare inputs</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftRouteCandidate candidate : candidates) {
            String candidateUrlPart = urlPart(candidate.candidateId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.candidateId())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(candidate.routingType()))
                    .append(" / ")
                    .append(HtmlTemplateRenderer.escape(candidate.source()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.originStationId())))
                    .append(" to ")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.destinationStationId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.routeId())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(candidate.description()))
                    .append("</span></td><td>Zones ")
                    .append(HtmlTemplateRenderer.escape(candidate.zonesText()))
                    .append("<br><span class=\"muted\">Scale: ")
                    .append(HtmlTemplateRenderer.escape(
                            candidate.fareScaleId().isBlank() ? "resolved by rules" : candidate.fareScaleId()
                    ))
                    .append("; evidence groups: ")
                    .append(candidate.evidenceRequirementGroupCount())
                    .append("; en-route stations: ")
                    .append(candidate.enRouteStationIds().size())
                    .append("; MJT overrides: ")
                    .append(candidate.mjtOverrideCount())
                    .append("</span></td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-candidates/")
                    .append(candidateUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-candidates/")
                    .append(candidateUrlPart)
                    .append("/evidence\">Evidence</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-candidates/")
                    .append(candidateUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataDraftRouteCandidateOptionsFragment(
            List<AdminFareDataDraftRouteCandidate> candidates,
            String selectedCandidateId
    ) {
        StringBuilder html = new StringBuilder("<option value=\"\"");
        if (selectedCandidateId == null || selectedCandidateId.isBlank()) {
            html.append(" selected");
        }
        html.append(">Select route candidate</option>");
        boolean selectedFound = selectedCandidateId == null || selectedCandidateId.isBlank();
        for (AdminFareDataDraftRouteCandidate candidate : candidates) {
            boolean selected = candidate.candidateId().equals(selectedCandidateId);
            selectedFound |= selected;
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(candidate.candidateId()))
                    .append("\"")
                    .append(selected ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.candidateId())))
                    .append(" - ")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.originStationId())))
                    .append(" to ")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(candidate.destinationStationId())))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedCandidateId, selectedFound);
        return html.toString();
    }

    private static String adminFareDataDraftRouteDescriptionOptionsFragment(
            List<AdminFareDataDraftRouteDescription> routes,
            String selectedRouteId
    ) {
        StringBuilder html = new StringBuilder();
        boolean selectedFound = false;
        for (AdminFareDataDraftRouteDescription route : routes) {
            boolean selected = route.routeId().equals(selectedRouteId);
            selectedFound |= selected;
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(route.routeId()))
                    .append("\"")
                    .append(selected ? " selected" : "")
                    .append(">")
                    .append(HtmlTemplateRenderer.escape(route.description()))
                    .append("</option>");
        }
        appendPreservedUnknownOption(html, selectedRouteId, selectedFound);
        return html.toString();
    }

    private static void appendPreservedUnknownOption(
            StringBuilder html,
            String selectedValue,
            boolean selectedFound
    ) {
        if (!selectedFound && selectedValue != null && !selectedValue.isBlank()) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(selectedValue))
                    .append("\" selected>")
                    .append(HtmlTemplateRenderer.escape(selectedValue))
                    .append(" (not configured)</option>");
        }
    }

    private static String adminFareDataDraftRouteDescriptionsFragment(
            String draftId,
            List<AdminFareDataDraftRouteDescription> routes
    ) {
        if (routes == null || routes.isEmpty()) {
            return "<p class=\"message\">No route descriptions are configured in this draft.</p>";
        }
        String draftUrlPart = urlPart(draftId);
        StringBuilder html = new StringBuilder(
                "<table><thead><tr><th>Route</th><th>Operator</th><th>Display</th><th></th></tr></thead><tbody>"
        );
        for (AdminFareDataDraftRouteDescription route : routes) {
            String routeUrlPart = urlPart(route.routeId());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(route.routeId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(route.operatorCode()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(route.description()))
                    .append("<br><span class=\"muted\">")
                    .append(route.defaultRoute() ? "Default route" : "Alternative route")
                    .append(route.displayPriority().map(priority -> " priority " + priority).orElse(""))
                    .append("</span></td><td class=\"row-actions\"><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-descriptions/")
                    .append(routeUrlPart)
                    .append("\">Edit</a><a href=\"/admin/fare-data/drafts/")
                    .append(draftUrlPart)
                    .append("/route-descriptions/")
                    .append(routeUrlPart)
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminFareDataSnapshotsFragment(List<AdminFareDataSnapshotSummary> snapshots) {
        if (snapshots.isEmpty()) {
            return "<p class=\"message\">No fare data snapshots are published.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Snapshot</th><th>Valid from</th><th>File</th><th>Status</th><th>Route catalogue</th></tr></thead><tbody>");
        for (AdminFareDataSnapshotSummary snapshot : snapshots) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(snapshot.snapshotId()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.date(snapshot.validFrom())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(snapshot.file()))
                    .append("</td><td>")
                    .append(snapshot.active() ? "Active" : "")
                    .append("</td><td><a href=\"/admin/fare-data/")
                    .append(urlPart(snapshot.snapshotId()))
                    .append("/route-catalogue.json\">Export JSON</a>");
            if (snapshot.withdrawable()) {
                html.append(" <a href=\"/admin/fare-data/snapshots/")
                        .append(urlPart(snapshot.snapshotId()))
                        .append("/withdraw\">Withdraw</a>");
            }
            html.append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String routeCataloguePreviewMessage(FareDataRouteCatalogueSummary summary) {
        String message = "Preview " + summary.snapshotId()
                + ": " + summary.routeDescriptionCount() + " route descriptions"
                + ", " + summary.fareRouteCandidateCount() + " route candidates"
                + ", " + summary.routePricingRowCount() + " pricing rows"
                + ", " + summary.orderedPairCount() + " ordered pairs"
                + ", " + summary.defaultCandidateCount() + " default candidates"
                + ", " + summary.alternativeCandidateCount() + " alternative candidates"
                + ", " + summary.generatedCandidateCount() + " generated candidates.";
        if (summary.warnings().isEmpty()) {
            return message;
        }
        return message + " Warnings: " + String.join(" ", summary.warnings());
    }

    private static String singleFarePassengerResultsFragment(QueryResult<SingleFareValue> result) {
        return singleFarePassengerResultsFragment(new PublicSingleFareResult(result, Map.of()));
    }

    private static String singleFarePassengerResultsFragment(PublicSingleFareResult result) {
        if (result.resolvedResult().candidates().isEmpty()) {
            return "<p class=\"message\">No single fare was found for this journey.</p>";
        }
        StringBuilder html = new StringBuilder("<div class=\"result-list\">");
        for (Candidate<SingleFareValue> candidate : result.resolvedResult().candidates()) {
            Map<String, String> metadata = candidate.qualificationMetadata();
            html.append("<article class=\"fare-result-item\"><h3>")
                    .append(HtmlTemplateRenderer.escape(routingLabel(metadata)))
                    .append("</h3><p class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(routeDescription(metadata)))
                    .append("</p><dl class=\"fare-values\">");
            for (PeakStatus peakStatus : PeakStatus.values()) {
                Money fare = candidate.value().faresByPeakStatus().get(peakStatus);
                if (fare == null) {
                    continue;
                }
                html.append("<dt>")
                        .append(HtmlTemplateRenderer.escape(peakStatusLabel(peakStatus)))
                        .append("</dt><dd><strong>")
                        .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(fare)))
                        .append("</strong><span>")
                        .append(HtmlTemplateRenderer.escape(peakStatusValidity(peakStatus)))
                        .append("</span></dd>");
            }
            html.append("</dl>")
                    .append(singleFareTransitionFragment(result.transitionsFor(metadata.get("candidateId"))))
                    .append("<p>")
                    .append(HtmlTemplateRenderer.escape(qualificationText(metadata, result.stationDisplayNames())))
                    .append("</p><details><summary>Qualification metadata</summary>")
                    .append(metadataFragment(metadata))
                    .append("</details></article>");
        }
        return html.append("</div>").toString();
    }

    private static String singleFareTransitionFragment(List<PublicSingleFareTransition> transitions) {
        if (transitions.isEmpty()) {
            return "";
        }
        StringBuilder html = new StringBuilder("<div class=\"transition-fares\"><h4>Transition fares</h4><dl class=\"fare-values\">");
        for (PublicSingleFareTransition transition : transitions) {
            html.append("<dt>")
                    .append(HtmlTemplateRenderer.escape(transitionLabel(transition)))
                    .append("</dt><dd>");
            for (PeakStatus peakStatus : PeakStatus.values()) {
                Money fare = transition.value().faresByPeakStatus().get(peakStatus);
                if (fare == null) {
                    continue;
                }
                html.append("<span>")
                        .append(HtmlTemplateRenderer.escape(peakStatusLabel(peakStatus)))
                        .append(": ")
                        .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(fare)))
                        .append("</span>");
            }
            html.append("</dd>");
        }
        return html.append("</dl></div>").toString();
    }

    private static String transitionLabel(PublicSingleFareTransition transition) {
        if (transition.kind() == PublicSingleFareTransitionKind.PREVIOUS) {
            return "Until " + UkDateDisplay.date(transition.transitionDate());
        }
        return "From " + UkDateDisplay.date(transition.transitionDate());
    }

    private static String datedRailCapsFragment(
            List<PublicFarePrices.DatedCaps> editions, LocalDate date, ZoneSet requested
    ) {
        StringBuilder html = new StringBuilder("<h2>Pay as you go caps</h2>");
        if (editions.stream().noneMatch(edition -> edition.date().equals(date))) {
            html.append("<p>No current cap prices were found for this passenger type and these zones.</p>");
        }
        for (var edition : editions) {
            String label = edition.date().equals(date) ? "Current prices on " : "Prices from ";
            html.append("<h3>").append(label).append(UkDateDisplay.date(edition.date())).append("</h3>");
            if (edition.rows().isEmpty()) {
                html.append("<p>No cap prices were found for this passenger type and these zones.</p>");
            } else {
                html.append(railCapPricesFragment(edition.rows(), requested));
            }
        }
        return html.toString();
    }

    private static String railCapPricesFragment(List<PublicFarePrices.RailCap> rows, ZoneSet requested) {
        StringBuilder html = new StringBuilder("<table><thead><tr><th scope=\"col\">Cap</th>"
                + "<th scope=\"col\">Price</th><th scope=\"col\">Journeys counted</th></tr></thead><tbody>");
        for (var row : rows) {
            Candidate<Money> candidate = row.price();
            Map<String, String> metadata = candidate.qualificationMetadata();
            html.append("<tr><th scope=\"row\">")
                    .append(HtmlTemplateRenderer.escape(capLabel(metadata.get("capIdentity"))))
                    .append("<br>").append(HtmlTemplateRenderer.escape(PassengerZoneRangeFormatter.format(row.zones())));
            if (!row.zones().equals(requested)) {
                html.append("<br><span class=\"muted\">No exact match. Cheapest covering cap.</span>");
            }
            html.append("</th><td>")
                    .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(candidate.value())))
                    .append("</td><td>");
            List<String> summaries = CapApplicabilityDisplay.summaries(metadata.get("applicabilityDetails"));
            if (summaries.isEmpty()) {
                html.append("See the guide to caps for eligible journeys and times.");
            } else {
                html.append("<ul>");
                for (String summary : summaries) {
                    html.append("<li>").append(HtmlTemplateRenderer.escape(summary)).append("</li>");
                }
                html.append("</ul>");
            }
            html.append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String matchingTravelcardProductsFragment(
            List<TravelcardProductConfiguration> products, ZoneSet zones
    ) {
        String heading = "<h2>Travelcards for these zones</h2>";
        List<TravelcardProductConfiguration> exact = products.stream()
                .filter(product -> product.zoneCoverage().equals(zones)).toList();
        if (!exact.isEmpty()) {
            return heading + publicTravelcardProductsFragment(exact);
        }
        Map<Integer, TravelcardProductConfiguration> cheapestByValidity = new LinkedHashMap<>();
        products.stream().filter(product -> product.zoneCoverage().containsAll(zones))
                .sorted(Comparator.comparingInt(TravelcardProductConfiguration::validityDays)
                        .thenComparing(TravelcardProductConfiguration::fare)
                        .thenComparing(TravelcardProductConfiguration::id))
                .forEach(product -> cheapestByValidity.putIfAbsent(product.validityDays(), product));
        if (cheapestByValidity.isEmpty()) {
            return heading + "<p>No Travelcard covers all the selected zones.</p>";
        }
        return heading + "<p>No exact match. These are the cheapest covering Travelcards for each validity period.</p>"
                + publicTravelcardProductsFragment(List.copyOf(cheapestByValidity.values()));
    }

    private static String surfacePricesFragment(
            PublicFarePrices.SurfacePrices prices, List<PublicFareFinderInputService.Option> passengers
    ) {
        Map<String, String> names = new LinkedHashMap<>();
        passengers.forEach(option -> names.put(option.value(), option.label()));
        Map<String, Money> bus = new LinkedHashMap<>();
        Map<String, Money> tram = new LinkedHashMap<>();
        Map<String, Money> caps = new LinkedHashMap<>();
        prices.fares().stream()
                .filter(fare -> names.containsKey(fare.passenger().value()))
                .forEach(fare -> (fare.mode() == TransportMode.BUS ? bus : tram)
                        .put(fare.passenger().value(), fare.price()));
        prices.caps().stream()
                .filter(cap -> names.containsKey(cap.passenger().value()))
                .forEach(cap -> caps.put(cap.passenger().value(), cap.price()));
        if (bus.isEmpty() && tram.isEmpty() && caps.isEmpty()) {
            return "<p>No bus or tram fares or caps are currently published.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th scope=\"col\">Passenger type</th>"
                + "<th scope=\"col\">Bus single</th><th scope=\"col\">Tram single</th>"
                + "<th scope=\"col\">Daily cap</th></tr></thead><tbody>");
        names.forEach((id, name) -> html.append("<tr><th scope=\"row\">").append(HtmlTemplateRenderer.escape(name))
                .append("</th><td>").append(surfacePrice(bus.get(id)))
                .append("</td><td>").append(surfacePrice(tram.get(id)))
                .append("</td><td>").append(surfacePrice(caps.get(id))).append("</td></tr>"));
        return html.append("</tbody></table>").toString();
    }

    private static String surfacePrice(Money amount) {
        return amount == null ? "Not published" : HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(amount));
    }

    private static String hopperDuration(Duration window) {
        if (window.toSeconds() % 3600 == 0) {
            long hours = window.toHours();
            return hours + (hours == 1 ? " hour" : " hours");
        }
        if (window.toSeconds() % 60 == 0) {
            long minutes = window.toMinutes();
            return minutes + (minutes == 1 ? " minute" : " minutes");
        }
        long seconds = window.toSeconds();
        return seconds + (seconds == 1 ? " second" : " seconds");
    }

    private static String publicFareFinderOptionsFragment(
            List<PublicFareFinderInputService.Option> options,
            String selectedValue,
            String prompt,
            String emptyLabel
    ) {
        if (options.isEmpty()) {
            return "<option value=\"\" selected disabled>"
                    + HtmlTemplateRenderer.escape(emptyLabel)
                    + "</option>";
        }
        String selected = selectedValue == null ? "" : selectedValue;
        boolean hasSelection = options.stream().anyMatch(option -> option.value().equals(selected));
        StringBuilder html = new StringBuilder();
        if (prompt != null) {
            html.append("<option value=\"\" disabled");
            if (!hasSelection) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(prompt))
                    .append("</option>");
        }
        for (PublicFareFinderInputService.Option option : options) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(option.value()))
                    .append("\"");
            if (option.value().equals(selected)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(option.label()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String publicZoneOptionsFragment(String selectedValue) {
        String selected = selectedValue == null ? "" : selectedValue.trim();
        StringBuilder html = new StringBuilder();
        for (int zone = 1; zone <= 15; zone++) {
            String value = Integer.toString(zone);
            html.append("<option value=\"")
                    .append(value)
                    .append("\"");
            if (value.equals(selected)) {
                html.append(" selected");
            }
            html.append(">").append(value).append("</option>");
        }
        return html.toString();
    }

    private static String adminReferenceOptionsFragment(
            List<AdminPublishedFareDataReferences.Option> options,
            String selectedValue,
            boolean includeBlank
    ) {
        String selected = selectedValue == null ? "" : selectedValue;
        StringBuilder html = new StringBuilder();
        if (includeBlank) {
            html.append("<option value=\"\"></option>");
        }
        if (includeBlank && !selected.isEmpty()
                && options.stream().noneMatch(option -> option.value().equals(selected))) {
            html.append(unavailableOption(selected));
        }
        for (AdminPublishedFareDataReferences.Option option : options) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(option.value()))
                    .append("\"");
            if (option.value().equals(selected)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(option.label()))
                    .append(" (")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(option.value())))
                    .append(")</option>");
        }
        return html.toString();
    }

    private static String validationDeviceStationOptionsFragment(
            List<AdminPublishedFareDataReferences.Option> railStations,
            List<TramStopConfiguration> tramStops,
            String selectedValue
    ) {
        boolean unavailable = !selectedValue.isBlank()
                && railStations.stream().noneMatch(station -> station.value().equals(selectedValue))
                && tramStops.stream().noneMatch(stop -> stop.stopId().equals(selectedValue));
        return (unavailable ? unavailableOption(selectedValue) : "")
                + "<option value=\"\"></option><optgroup label=\"Rail stations\">"
                + adminReferenceOptionsFragment(railStations, selectedValue, false)
                + "</optgroup><optgroup label=\"Tram stops\">"
                + tramStopOptionsFragment(tramStops, selectedValue, false)
                + "</optgroup>";
    }

    private static String publicTravelcardProductsFragment(List<TravelcardProductConfiguration> products) {
        if (products.isEmpty()) {
            return "<p class=\"message\">No Travelcard products are currently available.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Product</th><th>Fare</th><th>Zones</th><th>Validity</th></tr></thead><tbody>");
        for (TravelcardProductConfiguration product : products) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(product.displayName()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(product.id()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(product.fare())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(PassengerZoneRangeFormatter.format(product.zoneCoverage())))
                    .append("</td><td>")
                    .append(product.validityDays())
                    .append(" days</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String routingLabel(Map<String, String> metadata) {
        String routingType = metadata.getOrDefault("routingType", "");
        if ("DEFAULT".equals(routingType)) {
            return "Default routing";
        }
        if ("ALTERNATIVE".equals(routingType)) {
            return "Alternative routing";
        }
        return "Routing";
    }

    private static String routeDescription(Map<String, String> metadata) {
        String description = metadata.get("routeDescription");
        if (description != null && !description.isBlank()) {
            return description;
        }
        if ("DEFAULT".equals(metadata.get("routingType"))) {
            return "Default route";
        }
        if ("ALTERNATIVE".equals(metadata.get("routingType"))) {
            return "Alternative route";
        }
        return "Configured route";
    }

    private static String peakStatusLabel(PeakStatus peakStatus) {
        return peakStatus == PeakStatus.PEAK ? "Peak" : "Off peak";
    }

    private static String peakStatusValidity(PeakStatus peakStatus) {
        if (peakStatus == PeakStatus.PEAK) {
            return "Monday to Friday, 06:30 to 09:30 and 16:00 to 19:00, except public holidays. "
                    + "Evening journeys from outside Zone 1 into Zone 1 are off-peak.";
        }
        return "At other times, including weekends and public holidays.";
    }

    private static String qualificationText(Map<String, String> metadata, Map<StationId, String> stationDisplayNames) {
        String groups = metadata.get("qualificationRequirementGroups");
        if (groups == null || groups.isBlank() || "[]".equals(groups)) {
            return "No route demonstration is needed for this fare.";
        }
        List<String> descriptions = new ArrayList<>();
        for (var group : StationEvidence.groups(groups)) {
            List<String> stations = group.stream()
                    .map(id -> stationDisplayNames.getOrDefault(id, id.value()))
                    .toList();
            if (stations.size() == 1) {
                descriptions.add(stations.get(0));
            } else if (!stations.isEmpty()) {
                descriptions.add("one of " + joinHuman(stations));
            }
        }
        if (descriptions.isEmpty()) {
            return "No route demonstration is needed for this fare.";
        }
        return "To qualify for this fare, your journey must demonstrate passage through " + joinHumanAnd(descriptions) + ".";
    }

    private static String capLabel(String capIdentity) {
        if ("all_day".equals(capIdentity)) {
            return "All-day cap";
        }
        if ("off_peak".equals(capIdentity)) {
            return "Off-peak cap";
        }
        if ("weekly".equals(capIdentity)) {
            return "Weekly cap";
        }
        if ("bus_tram_daily".equals(capIdentity)) {
            return "Bus and tram cap";
        }
        return capIdentity == null || capIdentity.isBlank() ? "Cap" : capIdentity;
    }

    private static String joinHuman(List<String> values) {
        if (values.isEmpty()) {
            return "";
        }
        if (values.size() == 1) {
            return values.get(0);
        }
        if (values.size() == 2) {
            return values.get(0) + " or " + values.get(1);
        }
        return String.join(", ", values.subList(0, values.size() - 1)) + ", or " + values.get(values.size() - 1);
    }

    private static String joinHumanAnd(List<String> values) {
        if (values.isEmpty()) {
            return "";
        }
        if (values.size() == 1) {
            return values.get(0);
        }
        if (values.size() == 2) {
            return values.get(0) + " and " + values.get(1);
        }
        return String.join(", ", values.subList(0, values.size() - 1)) + ", and " + values.get(values.size() - 1);
    }

    private static String metadataFragment(Map<String, String> metadata) {
        if (metadata.isEmpty()) {
            return "<span class=\"muted\">No metadata</span>";
        }
        List<String> keys = new ArrayList<>(metadata.keySet());
        keys.sort(String::compareTo);
        StringBuilder html = new StringBuilder("<dl class=\"metadata-list\">");
        for (String key : keys) {
            html.append("<dt>")
                    .append(HtmlTemplateRenderer.escape(key))
                    .append("</dt><dd>")
                    .append(HtmlTemplateRenderer.escape(metadata.get(key)))
                    .append("</dd>");
        }
        return html.append("</dl>").toString();
    }

    private static String adminConcessionClassesFragment(List<ConcessionClassConfiguration> concessionClasses) {
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Class</th><th>Discount</th><th>Validity</th><th>Status</th><th></th></tr></thead><tbody>");
        for (ConcessionClassConfiguration concessionClass : concessionClasses) {
            boolean adult = concessionClass.id().equals(DiscountEntitlement.ADULT.value());
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(concessionClass.id())))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(concessionClass.displayName()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(concessionClass.discountEntitlement().value())))
                    .append("</td><td>")
                    .append(concessionClass.validityDays().map(days -> days + " days").orElse("No expiry"))
                    .append("</td><td>")
                    .append(concessionClass.available() ? "Available" : "Unavailable")
                    .append("</td><td class=\"row-actions\">");
            if (!adult) {
                html.append("<a href=\"/admin/concessions/")
                        .append(urlPart(concessionClass.id()))
                        .append("/delete\">Delete</a>");
            }
            html.append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminConcessionOptionsFragment(
            List<ConcessionClassConfiguration> concessionClasses, String selected
    ) {
        StringBuilder html = new StringBuilder();
        if (!selected.isBlank() && concessionClasses.stream().noneMatch(row -> row.id().equals(selected))) {
            html.append(unavailableOption(selected));
        }
        if (concessionClasses.isEmpty()) {
            return html.append("<option value=\"\" disabled>No concession classes configured</option>").toString();
        }
        for (ConcessionClassConfiguration concessionClass : concessionClasses) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(concessionClass.id()))
                    .append(concessionClass.id().equals(selected) ? "\" selected>" : "\">")
                    .append(HtmlTemplateRenderer.escape(concessionClass.displayName()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String adminBusRoutesFragment(List<BusRouteConfiguration> routes) {
        if (routes.isEmpty()) {
            return "<p class=\"message\">No bus routes are configured.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Route</th><th>Status</th><th></th></tr></thead><tbody>");
        for (BusRouteConfiguration route : routes) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(route.routeId()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(route.displayName()))
                    .append("</span></td><td>")
                    .append(route.available() ? "Available" : "Unavailable")
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/bus-routes/")
                    .append(urlPart(route.routeId()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminTramStopsFragment(List<TramStopConfiguration> stops) {
        if (stops.isEmpty()) {
            return "<p class=\"message\">No tram stops are configured.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Stop</th><th>Status</th><th></th></tr></thead><tbody>");
        for (TramStopConfiguration stop : stops) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(stop.stopId()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(stop.displayName()))
                    .append("</span></td><td>")
                    .append(stop.available() ? "Available" : "Unavailable")
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/tram-stops/")
                    .append(urlPart(stop.stopId()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String busRouteOptionsFragment(
            List<BusRouteConfiguration> routes,
            String selectedRouteId,
            boolean includeBlank
    ) {
        StringBuilder html = new StringBuilder();
        if (includeBlank) {
            html.append("<option value=\"\"></option>");
        }
        if (!selectedRouteId.isBlank() && routes.stream().noneMatch(route -> route.routeId().equals(selectedRouteId))) {
            html.append(unavailableOption(selectedRouteId));
        }
        for (BusRouteConfiguration route : routes) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(route.routeId()))
                    .append("\"");
            if (route.routeId().equals(selectedRouteId)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(route.displayName()))
                    .append(" (")
                    .append(HtmlTemplateRenderer.escape(route.routeId()))
                    .append(route.available() ? "" : ", unavailable")
                    .append(")</option>");
        }
        return html.toString();
    }

    private static String tramStopOptionsFragment(
            List<TramStopConfiguration> stops,
            String selectedStopId,
            boolean includeBlank
    ) {
        StringBuilder html = new StringBuilder();
        if (includeBlank) {
            html.append("<option value=\"\"></option>");
        }
        if (includeBlank && !selectedStopId.isBlank()
                && stops.stream().noneMatch(stop -> stop.stopId().equals(selectedStopId))) {
            html.append(unavailableOption(selectedStopId));
        }
        for (TramStopConfiguration stop : stops) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(stop.stopId()))
                    .append("\"");
            if (stop.stopId().equals(selectedStopId)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(stop.displayName()))
                    .append(" (")
                    .append(HtmlTemplateRenderer.escape(stop.stopId()))
                    .append(stop.available() ? "" : ", unavailable")
                    .append(")</option>");
        }
        return html.toString();
    }

    private static String adminValidationDevicesFragment(List<ValidationDeviceConfiguration> devices) {
        if (devices.isEmpty()) {
            return "<p class=\"message\">No validation device configurations are recorded.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Configuration</th><th>Form and mode</th><th>Location</th><th>Mediums</th><th></th></tr></thead><tbody>");
        for (ValidationDeviceConfiguration device : devices) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(device.configurationNumber()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(device.displayLabel()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(device.form().label()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(device.mode().label()))
                    .append(" / ")
                    .append(HtmlTemplateRenderer.escape(device.effectiveDeviceClass().name()))
                    .append("</span></td><td>")
                    .append(HtmlTemplateRenderer.escape(deviceLocation(device)))
                    .append("</td><td>")
                    .append(device.acceptsOyster() ? "Nautilus" : "None")
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/devices/")
                    .append(urlPart(device.configurationNumber()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String deviceLocation(ValidationDeviceConfiguration device) {
        if (device.form() == ValidationDeviceForm.BUS_READER) {
            return device.busJourneyContext()
                    .map(context -> "bus " + context.busId() + " route " + context.routeId().value())
                    .orElse("No bus context");
        }
        return device.stationId().map(StationId::value).map(AdminIdentifierList::label).orElse("No station");
    }

    private static String validationDeviceFormOptionsFragment(String selectedForm) {
        StringBuilder html = new StringBuilder();
        if (!selectedForm.isBlank() && java.util.Arrays.stream(ValidationDeviceForm.values())
                .noneMatch(form -> form.name().equals(selectedForm))) {
            html.append(unavailableOption(selectedForm));
        }
        for (ValidationDeviceForm form : ValidationDeviceForm.values()) {
            html.append("<option value=\"")
                    .append(form.name())
                    .append("\"");
            if (form.name().equals(selectedForm)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(form.label()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String validationDeviceModeOptionsFragment(String selectedMode) {
        StringBuilder html = new StringBuilder();
        if (!selectedMode.isBlank() && ValidationDeviceMode.parse(selectedMode).isEmpty()) {
            html.append(unavailableOption(selectedMode));
        }
        for (ValidationDeviceMode mode : ValidationDeviceMode.values()) {
            html.append("<option value=\"")
                    .append(mode.name())
                    .append("\" ")
                    .append(ValidationDeviceFieldApplicability.modeMarkerAttributes(mode));
            if (mode.name().equals(selectedMode)) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(mode.label()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String adminCustomerAccountsFragment(List<AdminCustomerAccountSummary> accounts) {
        if (accounts.isEmpty()) {
            return "<p class=\"message\">No customer accounts are registered.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Customer</th><th>Associated cards</th><th>Status</th><th>Created</th></tr></thead><tbody>");
        for (AdminCustomerAccountSummary account : accounts) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(account.username()))
                    .append("<br><span class=\"muted\">")
                    .append(HtmlTemplateRenderer.escape(account.customerId().toString()))
                    .append("</span></td><td>")
                    .append(adminCustomerCardsFragment(account.associatedCards()))
                    .append("</td><td>")
                    .append(account.disabled() ? "Disabled" : "Active")
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(UkDateDisplay.dateTime(account.createdAt())))
                    .append("</td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String adminCustomerCardsFragment(List<CardNumber> cards) {
        if (cards.isEmpty()) {
            return "<span class=\"muted\">No cards</span>";
        }
        StringBuilder html = new StringBuilder();
        for (int i = 0; i < cards.size(); i++) {
            CardNumber card = cards.get(i);
            if (i > 0) {
                html.append(", ");
            }
            html.append("<a href=\"/admin/cards/")
                    .append(urlPart(card.value()))
                    .append("\">")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(card.value())))
                    .append("</a>");
        }
        return html.toString();
    }

    private static String gatelineLinkagesFragment(List<GatelineLinkage> linkages) {
        if (linkages.isEmpty()) {
            return "<p class=\"message\">No gateline linkages are configured.</p>";
        }
        StringBuilder html = new StringBuilder("<table><thead><tr><th>Linkage</th><th>Rail station</th><th>Tram stop</th><th>Status</th><th></th></tr></thead><tbody>");
        for (GatelineLinkage linkage : linkages) {
            html.append("<tr><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(linkage.linkageId())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(AdminIdentifierList.label(linkage.railStationId().value())))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(linkage.tramStopId().value()))
                    .append("</td><td>")
                    .append(linkage.enabled() ? "Enabled" : "Disabled")
                    .append("</td><td class=\"row-actions\"><a href=\"/admin/gateline-linkages/")
                    .append(urlPart(linkage.linkageId()))
                    .append("/edit\">Edit</a>")
                    .append("<a href=\"/admin/gateline-linkages/")
                    .append(urlPart(linkage.linkageId()))
                    .append("/delete\">Delete</a></td></tr>");
        }
        return html.append("</tbody></table>").toString();
    }

    private static String periodOptionsFragment(BackOfficeHistoryView history) {
        StringBuilder html = new StringBuilder();
        for (BackOfficeHistoryPeriod period : history.periods()) {
            html.append("<option value=\"")
                    .append(HtmlTemplateRenderer.escape(period.periodId()))
                    .append("\"");
            if (period.periodId().equals(history.selectedPeriod().periodId())) {
                html.append(" selected");
            }
            html.append(">")
                    .append(HtmlTemplateRenderer.escape(period.label()))
                    .append("</option>");
        }
        return html.toString();
    }

    private static String historyDate(Instant instant) {
        return new RailwayClock().railwayDate(instant).toString();
    }

    private static String customerPeriodOptionsFragment(BackOfficeHistoryView history, boolean customSubmitted) {
        String selected = customSubmitted ? "custom" : history.selectedPeriod().periodId();
        StringBuilder html = new StringBuilder("<option value=\"custom\"");
        if (selected.equals("custom")) {
            html.append(" selected");
        }
        html.append(">Custom date range</option>");
        for (BackOfficeHistoryPeriod period : history.periods()) {
            if (!period.periodId().startsWith("week-") && !period.periodId().equals("recent")) {
                continue;
            }
            html.append("<option value=\"").append(HtmlTemplateRenderer.escape(period.periodId())).append("\"");
            if (period.periodId().equals(selected)) {
                html.append(" selected");
            }
            html.append(">").append(HtmlTemplateRenderer.escape(period.label())).append("</option>");
        }
        return html.toString();
    }

    static String refusalSection(List<AdminCardHistory.Refusal> refusals) {
        if (refusals.isEmpty()) {
            return "";
        }
        StringBuilder html = new StringBuilder("""
                <section class="panel card-refusals" aria-labelledby="card-refusals-title">
                    <h2 id="card-refusals-title">Refused taps</h2>
                    <p>These taps are listed separately for reconciliation. Unknown means the record does not give a reason.</p>
                    <ul>
                """);
        for (var refusal : refusals) {
            html.append("<li><strong>").append(UkDateDisplay.dateTime(refusal.time()))
                    .append("</strong> · ").append(HtmlTemplateRenderer.escape(refusal.device()).replace("{", "&#123;"))
                    .append("<br>Code ").append(refusal.code()).append(" — ")
                    .append(HtmlTemplateRenderer.escape(refusal.reason())).append("</li>");
        }
        return html.append("</ul></section>").toString();
    }

    private static String historyRowsFragment(BackOfficeHistoryView history) {
        List<BackOfficeHistoryItem> items = history.items();
        if (items.isEmpty()) {
            return "<p class=\"message\">No history is available for this period.</p>";
        }
        StringBuilder html = new StringBuilder("<table class=\"history-table\"><thead><tr><th>Date / Time</th><th>Journey / Action</th><th>Charge</th><th>Balance</th></tr></thead><tbody>");
        String previousDate = "";
        int frameIndex = 0;
        for (BackOfficeHistoryItem item : items) {
            if (!item.dateLabel().equals(previousDate)) {
                html.append("<tr class=\"date-row\"><td colspan=\"2\">")
                        .append(HtmlTemplateRenderer.escape(item.dateLabel()));
                html.append("</td><td class=\"history-daily-total\">");
                Money dailyTotal = history.dailyTotals().getOrDefault(item.railwayDate(), Money.ZERO);
                html.append("<strong>")
                        .append(HtmlTemplateRenderer.escape(PomMoneyFormatter.pounds(dailyTotal)))
                        .append("</strong> daily total");
                html.append("</td><td></td></tr>");
                previousDate = item.dateLabel();
            }
            String frameId = "history-frame-" + frameIndex;
            html.append("<tr class=\"");
            if (item.framed()) {
                html.append("history-frame");
            }
            if (item.capReducedCharge()) {
                html.append(item.framed() ? " history-capped" : "history-capped");
            }
            html.append("\"");
            if (item.framed()) {
                html.append(" data-frame=\"").append(frameId).append("\"");
            }
            html.append("><td>")
                    .append(HtmlTemplateRenderer.escape(item.timeDisplay()))
                    .append("</td><td class=\"history-action\">");
            if (item.framed()) {
                html.append("<button class=\"history-summary-control\" type=\"button\" aria-expanded=\"false\" aria-controls=\"")
                        .append(detailIds(frameId, item.details().size()))
                        .append("\">")
                        .append(HtmlTemplateRenderer.escape(item.action()))
                        .append("</button>");
            } else {
                html.append(HtmlTemplateRenderer.escape(item.action()));
            }
            if (item.travelcardExtensionCharged()) {
                html.append(" <span class=\"history-fare-indicator\">Travelcard extension<span class=\"visually-hidden\">: Charged for travel outside your Travelcard zones</span></span>");
            }
            html.append("</td><td>");
            if (item.capReducedCharge()) {
                html.append("<span class=\"history-charge-capped\"><span class=\"history-cap-indicator\">")
                        .append("<svg viewBox=\"0 0 16 16\" width=\"16\" height=\"16\" aria-hidden=\"true\" focusable=\"false\">")
                        .append("<circle cx=\"8\" cy=\"8\" r=\"8\" fill=\"#208a3d\"/>")
                        .append("<path d=\"M8 12V4m-3 3 3-3 3 3\" fill=\"none\" stroke=\"#fff\" stroke-width=\"1.8\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/></svg>")
                        .append("<span class=\"visually-hidden\">Capped: A cap reduced this journey charge</span></span>");
            }
            html.append(HtmlTemplateRenderer.escape(item.chargeDisplay()));
            if (item.capReducedCharge()) {
                html.append("</span>");
            }
            html.append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(item.balanceDisplay()))
                    .append("</td></tr>");
            if (item.framed()) {
                html.append(detailRowsFragment(frameId, item.details()));
                frameIndex++;
            }
        }
        return html.append("</tbody></table>").toString();
    }

    private static String detailRowsFragment(String frameId, List<BackOfficeHistoryDetail> details) {
        StringBuilder html = new StringBuilder();
        for (int index = 0; index < details.size(); index++) {
            BackOfficeHistoryDetail detail = details.get(index);
            html.append("<tr class=\"history-detail\" id=\"")
                    .append(detailId(frameId, index))
                    .append("\" hidden><td>")
                    .append(HtmlTemplateRenderer.escape(detail.timeDisplay()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(detail.action()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(detail.chargeDisplay()))
                    .append("</td><td>")
                    .append(HtmlTemplateRenderer.escape(detail.balanceDisplay()))
                    .append("</td></tr>");
        }
        return html.toString();
    }

    private static String detailIds(String frameId, int detailCount) {
        List<String> ids = new ArrayList<>();
        for (int index = 0; index < detailCount; index++) {
            ids.add(detailId(frameId, index));
        }
        return String.join(" ", ids);
    }

    private static String detailId(String frameId, int detailIndex) {
        return frameId + "-detail-" + detailIndex;
    }

    private static String concession(ConcessionEntitlement concession) {
        String value = concession.discountEntitlement().value();
        return concession.validUntil()
                .map(date -> value + " until " + UkDateDisplay.date(date))
                .orElse(value);
    }

    private static String fulValue(FulInstruction instruction) {
        if (instruction.amount().isPresent()) {
            return PomMoneyFormatter.pounds(instruction.amount().get());
        }
        if (instruction.travelcard().isPresent()) {
            TravelcardEntitlement travelcard = instruction.travelcard().get();
            return PassengerZoneRangeFormatter.format(travelcard.zoneCoverage())
                    + " " + UkDateDisplay.date(travelcard.validFrom())
                    + " to " + UkDateDisplay.date(travelcard.validUntil());
        }
        if (instruction.concession().isPresent()) {
            return concession(instruction.concession().get());
        }
        return "";
    }

    private Optional<WebSession> session(HttpServletRequest request, PrincipalType principalType) {
        Optional<String> token = sessionCookie(request);
        if (token.isEmpty()) {
            return Optional.empty();
        }
        if (request instanceof DeferredSessionRequest) {
            return services.sessionService().readValid(token.get(), Instant.now())
                    .filter(session -> session.principalType() == principalType);
        }
        return services.sessionService().findValid(token.get(), Instant.now())
                .filter(session -> session.principalType() == principalType);
    }

    private static boolean csrfValid(HttpServletRequest request, WebSession session) {
        return session.csrfToken().equals(request.getParameter("_csrf"));
    }

    private static Optional<String> sessionCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (WebSessionService.COOKIE_NAME.equals(cookie.getName())) {
                return Optional.ofNullable(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private void staticResource(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String name = RouteSegments.identifier(path(request).substring("/static/".length())).orElse("");
        if (!name.matches("[A-Za-z0-9_.-]+")) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try (InputStream stream = WebTicketingServlet.class.getResourceAsStream(STATIC_ROOT + name)) {
            if (stream == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            if (name.endsWith(".css")) {
                response.setContentType("text/css; charset=UTF-8");
            } else if (name.endsWith(".js")) {
                response.setContentType("application/javascript; charset=UTF-8");
            } else {
                response.setContentType("application/octet-stream");
            }
            response.getOutputStream().write(stream.readAllBytes());
        }
    }

    private void manualResource(String name, HttpServletResponse response) throws IOException {
        String contentType = switch (name) {
            case "index.html" -> "text/html; charset=UTF-8";
            case "style.css" -> "text/css; charset=UTF-8";
            case "manual.js" -> "application/javascript; charset=UTF-8";
            default -> null;
        };
        if (contentType == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        try (InputStream stream = WebTicketingServlet.class.getResourceAsStream(MANUAL_ROOT + name)) {
            if (stream == null) {
                response.sendError(HttpServletResponse.SC_NOT_FOUND);
                return;
            }
            response.setContentType(contentType);
            response.getOutputStream().write(stream.readAllBytes());
        }
    }

    private void render(HttpServletResponse response, String template, Map<String, String> values) throws IOException {
        response.setContentType("text/html; charset=UTF-8");
        response.getWriter().write(RouteSegments.bindForms(templates.render(template, values)));
    }

    private void renderHtml(
            HttpServletResponse response,
            String template,
            Map<String, String> values,
            Map<String, String> trustedHtmlValues
    ) throws IOException {
        response.setContentType("text/html; charset=UTF-8");
        response.getWriter().write(RouteSegments.bindForms(templates.renderWithTrustedHtml(template, values, trustedHtmlValues)));
    }

    private static void redirect(HttpServletRequest request, HttpServletResponse response, String path) throws IOException {
        response.setStatus(HttpServletResponse.SC_SEE_OTHER);
        response.setHeader("Location", request.getContextPath() + path);
    }

    private static void setSessionCookie(HttpServletResponse response, String token) {
        response.addHeader("Set-Cookie", WebSessionService.COOKIE_NAME + "=" + token
                + "; Path=/; HttpOnly; SameSite=Strict");
    }

    private static void clearSessionCookie(HttpServletResponse response) {
        response.addHeader("Set-Cookie", WebSessionService.COOKIE_NAME
                + "=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
    }

    private static String path(HttpServletRequest request) {
        // The container has already decoded this path. Form decoding here or in a
        // segment parser would change literal plus signs and percent sequences.
        String path = request.getPathInfo();
        if (path == null || path.isBlank()) {
            path = request.getServletPath();
        }
        return path == null || path.isBlank() ? "/" : path;
    }

    private static String param(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value.trim();
    }

    // Identifiers are opaque. Whitespace at either end can distinguish two records.
    private static String identifierParam(HttpServletRequest request, String name) {
        String value = request.getParameter(name);
        return value == null ? "" : value;
    }

    private static String defaultValue(String value, String defaultValue) {
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static LocalDate dateParam(HttpServletRequest request) {
        String value = param(request, "date");
        return LocalDate.parse(value.isBlank() ? LocalDate.now(RailwayClock.LONDON).toString() : value);
    }

    private static String discountText(HttpServletRequest request) {
        String value = identifierParam(request, "discount");
        return value.isBlank() ? DiscountEntitlement.ADULT.value() : value;
    }

    private static Optional<ZoneConfiguration> zoneConfiguration(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        List<Integer> numbers = new ArrayList<>();
        for (String token : value.split("[,\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            String trimmed = token.trim();
            if (trimmed.contains("-")) {
                String[] bounds = trimmed.split("-", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("zones must be a list such as 1-2 or 1,2");
                }
                int start = Integer.parseInt(bounds[0].trim());
                int end = Integer.parseInt(bounds[1].trim());
                if (end < start) {
                    throw new IllegalArgumentException("zone range must not descend");
                }
                for (int zone = start; zone <= end; zone++) {
                    numbers.add(zone);
                }
            } else {
                numbers.add(Integer.parseInt(trimmed));
            }
        }
        int[] zones = numbers.stream().mapToInt(Integer::intValue).toArray();
        return Optional.of(new ZoneConfiguration(ZoneSet.fromNumbers(zones)));
    }

    private static String requiredText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value.trim();
    }

    private static int nonNegativeIndex(String value) {
        try {
            int index = Integer.parseInt(value);
            if (index < 0) {
                throw new IllegalArgumentException("index must not be negative");
            }
            return index;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("index must be a non-negative whole number", exception);
        }
    }

    private static boolean checkbox(HttpServletRequest request, String name) {
        return request.getParameter(name) != null;
    }

    private static String urlPart(String value) {
        return RouteSegments.part(value);
    }

    private record CustomerContext(WebSession session, WebCustomerAccount account) {
    }

    private record AdminContext(WebSession session, WebAdminAccount account) {
    }

    private record DraftStationPath(String draftId, String stationId) {
    }

    private record DraftStationGroupPath(String draftId, String groupId) {
    }

    private record DraftNetworkNodePath(String draftId, String nodeId) {
    }

    private record DraftFareScalePath(String draftId, String fareScaleId) {
    }

    private record DraftFareScaleRulePath(String draftId, String ruleId) {
    }

    private record DraftFareTableEntryPath(String draftId, String rowKey) {
    }

    private record DraftStationPairFarePath(String draftId, String rowKey) {
    }

    private record DraftCapLevelPath(String draftId, String rowKey) {
    }

    private record DraftStationChargePath(String draftId, String rowKey) {
    }

    private record DraftBusTramFarePath(String draftId, String rowKey) {
    }

    private record DraftMjtOverridePath(String draftId, String rowKey) {
    }

    private record DraftMjtExtraChunksPath(String draftId, String rowKey) {
    }

    private record DraftPublicHolidayPath(String draftId, String date) {
    }

    private record DraftOsiLinkPath(String draftId, String osiId) {
    }

    private record DraftRoutePricingPath(String draftId, String rowKey) {
    }

    private record DraftRouteDescriptionPath(String draftId, String routeId) {
    }

    private record DraftRouteCandidatePath(String draftId, String candidateId) {
    }

    private record DraftRouteEvidenceEditorPath(String draftId, String candidateId, String tail) {
    }

    private record DraftRouteEvidenceGroupPath(int groupIndex) {
    }

    private record DraftRouteEvidenceRequirementPath(int groupIndex, int requirementIndex) {
    }

    private record GuidedFareTableSubmission(
            String zones,
            String discount,
            String amountPence,
            AdminFormValues formValues,
            List<AdminValidationMessage> messages
    ) {
    }

    private record DraftEditorItemPath(String draftId, String itemId) {
    }
}
