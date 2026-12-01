package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PrincipalType;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSession;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletCustomerCardAssociationTest {
    private static final CardNumber ISSUED_CARD = new CardNumber("issued-card-1");

    @TempDir
    private Path directory;

    private WebTicketingServices services;
    private WebTicketingServlet servlet;
    private WebCustomerAccount customer;
    private WebSession customerSession;

    @BeforeEach
    void setUp() {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory);
        world.ensure();
        services = new WebTicketingServices(world);
        customer = services.authService().registerCustomer("cardholder", "secretPassword123", Instant.now());
        customerSession = services.sessionService().create(
                PrincipalType.CUSTOMER,
                customer.customerId(),
                Instant.now()
        );
        servlet = new WebTicketingServlet(services);
    }

    @Test
    void unknownCardRendersFocusedFieldRecoveryAndPreservesEscapedValue() throws Exception {
        String submitted = "missing-<card>&\"";

        CapturedResponse response = post(submitted);

        assertEquals(HttpServletResponse.SC_BAD_REQUEST, response.status);
        assertFalse(response.headers.containsKey("Location"));
        assertTrue(response.body().contains(
                "<div class=\"defect-list\" role=\"alert\" tabindex=\"-1\" data-error-summary>"
        ));
        assertTrue(response.body().contains("href=\"#customer-card-association-card-number\""));
        assertTrue(response.body().contains(
                "id=\"customer-card-association-card-number\" name=\"cardNumber\" "
                        + "value=\"missing-&lt;card&gt;&amp;&quot;\" required aria-invalid=\"true\" "
                        + "aria-describedby=\"error-customer-card-association-card-number\""
        ));
        assertTrue(response.body().contains(
                "class=\"field-error\" id=\"error-customer-card-association-card-number\""
        ));
        assertTrue(response.body().contains("Card number is not recognised."));
        assertTrue(response.body().contains(
                "<p class=\"message\" role=\"status\" aria-live=\"polite\"></p>"
        ));
        assertTrue(services.authService().findCustomer(customer.customerId()).orElseThrow().associatedCards().isEmpty());
    }

    @Test
    void ordinaryCardsPageRendersAnEmptyAssociationModel() throws Exception {
        CapturedResponse response = new CapturedResponse();

        servlet.doGet(request("/customer/cards", Map.of()), response.proxy());

        assertEquals(HttpServletResponse.SC_OK, response.status);
        assertTrue(response.body().contains("name=\"cardNumber\" value=\"\" required"));
        assertFalse(response.body().contains("data-error-summary"));
        assertFalse(response.body().contains("{{"));
    }

    @Test
    void homeAccountTileOpensAccountForSignedInCustomer() throws Exception {
        CapturedResponse home = new CapturedResponse();
        servlet.doGet(request("/", Map.of()), home.proxy());
        assertTrue(home.body().contains("href=\"/customer\""));

        CapturedResponse account = new CapturedResponse();
        servlet.doGet(request("/customer", Map.of()), account.proxy());
        assertEquals(HttpServletResponse.SC_OK, account.status);
        assertTrue(account.body().contains("Signed in as cardholder"));
        assertFalse(account.body().contains("name=\"password\""));
    }

    @Test
    void homeAccountTileStillLeadsSignedOutCustomerToLogin() throws Exception {
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request("/customer", Map.of(), new Cookie[0]), response.proxy());

        assertEquals(HttpServletResponse.SC_SEE_OTHER, response.status);
        assertEquals("/customer/login", response.headers.get("Location"));
    }

    @Test
    void issuedCardRetainsExistingRedirectAndAssociation() throws Exception {
        services.oysterCardRepository().save(FirmwareFixtures.card(ISSUED_CARD, 2500));

        CapturedResponse response = post(ISSUED_CARD.value());

        assertEquals(HttpServletResponse.SC_SEE_OTHER, response.status);
        assertEquals("/customer/cards", response.headers.get("Location"));
        assertEquals("", response.body());
        assertEquals(
                java.util.Set.of(ISSUED_CARD),
                services.authService().findCustomer(customer.customerId()).orElseThrow().associatedCards()
        );
    }

    @Test
    void templateDeclaresAssociationErrorContractAndFocusScript() {
        String html = new HtmlTemplateRenderer().raw("customer-cards.html");

        assertTrue(html.contains("{{defects}}"));
        assertTrue(html.contains("id=\"customer-card-association-card-number\""));
        assertTrue(html.contains("value=\"{{cardNumber}}\""));
        assertTrue(html.contains("{{cardNumberAttributes}}"));
        assertTrue(html.contains("{{cardNumberError}}"));
        assertTrue(html.contains("/static/admin-form-errors.js"));
    }

    @Test
    void customHistoryUsesSubmittedRailwayDatesAndOffersOperatorStyleRanges() throws Exception {
        services.oysterCardRepository().save(FirmwareFixtures.card(ISSUED_CARD, 2500));
        services.customerBackOfficeService().associateCard(customer.customerId(), ISSUED_CARD.value());
        String yesterday = new uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock()
                .railwayDate(Instant.now()).minusDays(1).toString();
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request("/customer/cards/" + ISSUED_CARD.value() + "/history",
                Map.of("period", "custom", "from", yesterday, "until", yesterday)), response.proxy());
        assertEquals(HttpServletResponse.SC_OK, response.status);
        assertTrue(response.body().contains("<option value=\"custom\" selected>Custom date range</option>"));
        assertTrue(response.body().contains("<label>Date range"));
        assertTrue(response.body().contains("Last seven days"));
        assertTrue(response.body().contains("name=\"from\" value=\"" + yesterday + "\""));
        assertTrue(response.body().contains("name=\"until\" value=\"" + yesterday + "\""));
        assertFalse(response.body().contains("{{"));
    }

    @Test
    void invalidCustomHistoryDatesRecoverOnThePageWithEscapedValues() throws Exception {
        services.oysterCardRepository().save(FirmwareFixtures.card(ISSUED_CARD, 2500));
        services.customerBackOfficeService().associateCard(customer.customerId(), ISSUED_CARD.value());
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request("/customer/cards/" + ISSUED_CARD.value() + "/history",
                Map.of("period", "custom", "from", "<invalid>", "until", "2026-01-01")), response.proxy());
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, response.status);
        assertTrue(response.body().contains("Choose valid start and end dates."));
        assertTrue(response.body().contains("value=\"&lt;invalid&gt;\""));
        assertFalse(response.body().contains("value=\"<invalid>\""));
        assertTrue(response.body().contains("<option value=\"custom\" selected>Custom date range</option>"));
        assertFalse(response.body().contains("class=\"history-table\""));
    }

    @Test
    void customHistoryCannotBypassCardAssociation() throws Exception {
        services.oysterCardRepository().save(FirmwareFixtures.card(ISSUED_CARD, 2500));
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request("/customer/cards/" + ISSUED_CARD.value() + "/history",
                Map.of("period", "custom", "from", "invalid", "until", "invalid")), response.proxy());
        assertEquals(HttpServletResponse.SC_FORBIDDEN, response.status);
    }

    @Test
    void defaultHistorySelectsLastSevenDaysAndActuallyFiltersToThatRange() throws Exception {
        LocalDate today = associatedHistoryCard();
        historyCredit(today.minusDays(1), 111);
        historyCredit(today.minusDays(8), 222);
        historyCredit(today, 333);

        CapturedResponse response = history(Map.of());

        assertEquals(HttpServletResponse.SC_OK, response.status);
        assertTrue(response.body().contains("<option value=\"recent\" selected>Last seven days</option>"));
        assertFalse(response.body().contains("<option value=\"custom\" selected>"));
        assertTrue(response.body().contains("+\u00a31.11"));
        assertFalse(response.body().contains("+\u00a32.22"));
        assertFalse(response.body().contains("+\u00a33.33"));
        assertTrue(response.body().contains("name=\"from\" value=\"" + today.minusDays(7) + "\""));
        assertTrue(response.body().contains("name=\"until\" value=\"" + today.minusDays(1) + "\""));
    }

    @Test
    void blankUnknownAndUnexposedPeriodIdsFallBackToRecentNotAnImplicitCustomView() throws Exception {
        LocalDate today = associatedHistoryCard();
        historyCredit(today.minusDays(1), 111);
        historyCredit(today.minusDays(8), 222);
        for (String period : List.of("", "unknown", "week-1900-01-01", "eight-weeks")) {
            CapturedResponse response = history(Map.of("period", period));
            assertEquals(HttpServletResponse.SC_OK, response.status);
            assertTrue(response.body().contains("<option value=\"recent\" selected>Last seven days</option>"));
            assertFalse(response.body().contains("<option value=\"custom\" selected>"));
            assertTrue(response.body().contains("+\u00a31.11"));
            assertFalse(response.body().contains("+\u00a32.22"));
        }
    }

    @Test
    void customHistoryWithoutSubmittedEndpointsDoesNotSelectCustomOrShowUnrequestedData() throws Exception {
        associatedHistoryCard();
        CapturedResponse response = history(Map.of("period", "custom"));
        assertEquals(HttpServletResponse.SC_BAD_REQUEST, response.status);
        assertTrue(response.body().contains("Choose valid start and end dates."));
        assertTrue(response.body().contains("<option value=\"recent\" selected>Last seven days</option>"));
        assertFalse(response.body().contains("<option value=\"custom\" selected>"));
        assertFalse(response.body().contains("class=\"history-table\""));
    }

    @Test
    void explicitCustomDatesKeepTheEightWeekMaximumAvailable() throws Exception {
        LocalDate today = associatedHistoryCard();
        historyCredit(today.minusDays(1), 111);
        historyCredit(today.minusDays(8), 222);
        historyCredit(today.minusDays(56), 333);
        historyCredit(today.minusDays(57), 444);
        String from = today.minusDays(56).toString();
        String until = today.minusDays(1).toString();

        CapturedResponse response = history(Map.of("period", "custom", "from", from, "until", until));

        assertEquals(HttpServletResponse.SC_OK, response.status);
        assertTrue(response.body().contains("<option value=\"custom\" selected>Custom date range</option>"));
        assertFalse(response.body().contains("<option value=\"recent\" selected>"));
        assertTrue(response.body().contains("name=\"from\" value=\"" + from + "\""));
        assertTrue(response.body().contains("name=\"until\" value=\"" + until + "\""));
        for (String value : List.of("+\u00a31.11", "+\u00a32.22", "+\u00a33.33")) {
            assertTrue(response.body().contains(value));
        }
        assertFalse(response.body().contains("+\u00a34.44"));
    }

    @Test
    void explicitWeeklySelectionRemainsWeeklyNotCustom() throws Exception {
        associatedHistoryCard();
        String week = "week-" + new RailwayClock().railwayWeekStart(Instant.now()).minusWeeks(1);
        CapturedResponse response = history(Map.of("period", week));
        assertEquals(HttpServletResponse.SC_OK, response.status);
        assertTrue(response.body().contains("<option value=\"" + week + "\" selected>"));
        assertFalse(response.body().contains("<option value=\"custom\" selected>"));
    }

    private LocalDate associatedHistoryCard() {
        services.oysterCardRepository().save(FirmwareFixtures.card(ISSUED_CARD, 2500));
        services.customerBackOfficeService().associateCard(customer.customerId(), ISSUED_CARD.value());
        return new RailwayClock().railwayDate(Instant.now());
    }

    private void historyCredit(LocalDate day, int pence) {
        var repository = new JsonPomHistoryEventRepository(new WorldTicketingDirectory(directory).pomHistoryEventsDirectory());
        repository.append(PomHistoryEvent.topUp(ISSUED_CARD,
                day.atTime(RailwayClock.RAILWAY_DAY_START).atZone(RailwayClock.LONDON).toInstant().plusSeconds(60),
                Money.ofPence(pence), new StationId("A")));
    }

    private CapturedResponse history(Map<String, String> parameters) throws Exception {
        CapturedResponse response = new CapturedResponse();
        servlet.doGet(request("/customer/cards/" + ISSUED_CARD.value() + "/history", parameters), response.proxy());
        return response;
    }

    private CapturedResponse post(String cardNumber) throws Exception {
        Map<String, String> parameters = Map.of(
                "_csrf", customerSession.csrfToken(),
                "cardNumber", cardNumber
        );
        CapturedResponse response = new CapturedResponse();
        servlet.doPost(request("/customer/cards/associate", parameters), response.proxy());
        return response;
    }

    private HttpServletRequest request(String path, Map<String, String> parameters) {
        return request(path, parameters, new Cookie[]{
                new Cookie(WebSessionService.COOKIE_NAME, customerSession.sessionId())
        });
    }

    private HttpServletRequest request(String path, Map<String, String> parameters, Cookie[] cookies) {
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
                    case "getCookies" -> cookies;
                    default -> defaultValue(method.getReturnType());
                }
        );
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
                            case "setHeader", "addHeader" -> headers.put((String) arguments[0], (String) arguments[1]);
                            case "getStatus" -> {
                                return status;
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
