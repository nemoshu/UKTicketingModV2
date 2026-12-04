package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRouteCatalogueSummary;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminBundleSectionChange;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCustomerAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftBusTramFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapIdentityOption;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapLevel;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScale;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScaleRule;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareTableEntry;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftNetworkNode;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftOsiLink;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftPublicHoliday;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteCandidate;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteDescription;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceRequirement;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRoutePricing;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStation;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationCharge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationPairFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataSnapshotSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFieldErrorIndex;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebTicketingServletAdminRenderingTest {
    @Test
    void guidedFareTableSubmissionCanonicalisesControlsToStoredValues() throws Exception {
        Map<String, String[]> parameters = Map.ofEntries(
                Map.entry("rowKey", new String[]{"row-1"}),
                Map.entry("zone", new String[]{"3", "1", "2"}),
                Map.entry("fareScaleId", new String[]{"tfl_lu"}),
                Map.entry("discountMode", new String[]{"catalogue"}),
                Map.entry("discountSelection", new String[]{"adult"}),
                Map.entry("peakStatus", new String[]{"OFF_PEAK"}),
                Map.entry("amountPounds", new String[]{"3.90"})
        );
        HttpServletRequest request = parameterRequest(parameters);
        Method adapter = WebTicketingServlet.class.getDeclaredMethod(
                "guidedFareTableSubmission", HttpServletRequest.class
        );
        adapter.setAccessible(true);

        Object submission = adapter.invoke(null, request);

        assertEquals("1, 2, 3", recordValue(submission, "zones"));
        assertEquals("adult", recordValue(submission, "discount"));
        assertEquals("390", recordValue(submission, "amountPence"));
        assertTrue(((List<?>) recordValue(submission, "messages")).isEmpty());
    }

    @Test
    void guidedFareTableSubmissionRejectsConflictingDiscountAndMalformedMoney() throws Exception {
        Map<String, String[]> parameters = Map.ofEntries(
                Map.entry("zone", new String[]{"1"}),
                Map.entry("fareScaleId", new String[]{"tfl_lu"}),
                Map.entry("discountMode", new String[]{"new"}),
                Map.entry("discountSelection", new String[]{"adult"}),
                Map.entry("newDiscountId", new String[]{"visitor"}),
                Map.entry("peakStatus", new String[]{"PEAK"}),
                Map.entry("amountPounds", new String[]{"3.999"})
        );
        Method adapter = WebTicketingServlet.class.getDeclaredMethod(
                "guidedFareTableSubmission", HttpServletRequest.class
        );
        adapter.setAccessible(true);

        Object submission = adapter.invoke(null, parameterRequest(parameters));
        @SuppressWarnings("unchecked")
        List<AdminValidationMessage> messages = (List<AdminValidationMessage>) recordValue(submission, "messages");

        assertTrue(messages.stream().anyMatch(message -> message.path().equals("discount")));
        assertTrue(messages.stream().anyMatch(message -> message.path().equals("amountPounds")));
        AdminFormValues values = (AdminFormValues) recordValue(submission, "formValues");
        assertEquals("visitor", values.value("newDiscountId"));
        assertEquals("3.999", values.value("amountPounds"));
    }

    @Test
    void guidedFareTableSubmissionAcceptsANewEntitlementId() throws Exception {
        Map<String, String[]> parameters = Map.ofEntries(
                Map.entry("zone", new String[]{"2"}),
                Map.entry("fareScaleId", new String[]{"tfl_lu"}),
                Map.entry("discountMode", new String[]{"new"}),
                Map.entry("newDiscountId", new String[]{"visitor"}),
                Map.entry("peakStatus", new String[]{"PEAK"}),
                Map.entry("amountPounds", new String[]{"1.75"})
        );
        Method adapter = WebTicketingServlet.class.getDeclaredMethod(
                "guidedFareTableSubmission", HttpServletRequest.class
        );
        adapter.setAccessible(true);

        Object submission = adapter.invoke(null, parameterRequest(parameters));

        assertEquals("visitor", recordValue(submission, "discount"));
        assertEquals("175", recordValue(submission, "amountPence"));
        assertTrue(((List<?>) recordValue(submission, "messages")).isEmpty());
    }

    @Test
    void fareTableCompatibilityAdapterAcceptsLegacyParameters() throws Exception {
        Map<String, String[]> parameters = Map.ofEntries(
                Map.entry("zones", new String[]{"1, 3"}),
                Map.entry("fareScaleId", new String[]{"tfl_lu"}),
                Map.entry("discount", new String[]{"adult"}),
                Map.entry("peakStatus", new String[]{"OFF_PEAK"}),
                Map.entry("amountPence", new String[]{"390"})
        );
        Method adapter = WebTicketingServlet.class.getDeclaredMethod(
                "guidedFareTableSubmission", HttpServletRequest.class
        );
        adapter.setAccessible(true);

        Object submission = adapter.invoke(null, parameterRequest(parameters));
        AdminFormValues values = (AdminFormValues) recordValue(submission, "formValues");

        assertEquals("1, 3", recordValue(submission, "zones"));
        assertEquals("adult", recordValue(submission, "discount"));
        assertEquals("390", recordValue(submission, "amountPence"));
        assertEquals("3.90", values.value("amountPounds"));
        assertTrue(((List<?>) recordValue(submission, "messages")).isEmpty());
    }

    @Test
    void networkLinkFormValuesRetainTheActiveFormKind() throws Exception {
        Map<String, String> parameters = Map.of(
                "networkKind", "transferEdges",
                "edgeId", "transfer-1"
        );
        HttpServletRequest request = (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, arguments) -> method.getName().equals("getParameter")
                        ? parameters.get(arguments[0])
                        : null
        );
        Method method = WebTicketingServlet.class.getDeclaredMethod("networkLinkFormValues", HttpServletRequest.class);
        method.setAccessible(true);

        AdminFormValues values = (AdminFormValues) method.invoke(null, request);

        assertEquals("transferEdges", values.value("networkKind"));
        assertEquals("transfer-1", values.value("edgeId"));
    }

    private static HttpServletRequest parameterRequest(Map<String, String[]> parameters) {
        return (HttpServletRequest) Proxy.newProxyInstance(
                HttpServletRequest.class.getClassLoader(),
                new Class<?>[]{HttpServletRequest.class},
                (proxy, method, arguments) -> switch (method.getName()) {
                    case "getParameter" -> {
                        String[] values = parameters.get(arguments[0]);
                        yield values == null || values.length == 0 ? null : values[0];
                    }
                    case "getParameterValues" -> parameters.get(arguments[0]);
                    default -> null;
                }
        );
    }

    private static Object recordValue(Object record, String accessor) throws Exception {
        Method method = record.getClass().getDeclaredMethod(accessor);
        method.setAccessible(true);
        return method.invoke(record);
    }

    @Test
    void formAwareErrorsBindSharedPathOnlyToTheActiveFormControl() throws Exception {
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(
                List.of(AdminValidationMessage.error("fareScaleId", "Fare scale is not recognised.")),
                Map.of("fareScaleId", "fare-scale-rule-fare-scale-id")
        );
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "trustedWithFormAwareFieldErrors",
                Map.class,
                AdminFieldErrorIndex.class,
                String[].class,
                Map.class
        );
        method.setAccessible(true);

        @SuppressWarnings("unchecked")
        Map<String, String> trusted = (Map<String, String>) method.invoke(
                null,
                Map.of(),
                errors,
                new String[]{"fareScaleId", "ruleFareScaleId"},
                Map.of("ruleFareScaleId", "fareScaleId")
        );

        assertTrue(trusted.get("fareScaleIdAttributes").isEmpty());
        assertTrue(trusted.get("fareScaleIdError").isEmpty());
        assertTrue(trusted.get("ruleFareScaleIdAttributes").contains("aria-invalid=\"true\""));
        assertTrue(trusted.get("ruleFareScaleIdError").contains("error-fare-scale-rule-fare-scale-id"));
        assertTrue(trusted.get("defects").contains("href=\"#fare-scale-rule-fare-scale-id\""));
        assertFalse(trusted.get("defects").contains("href=\"#fare-scale-fare-scale-id\""));
    }

    @Test
    void generatedRouteEvidenceControlsExposeLinkedErrors() throws Exception {
        Method candidateMethod = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftInitialEvidenceFields",
                List.class,
                AdminFormValues.class,
                AdminFieldErrorIndex.class
        );
        candidateMethod.setAccessible(true);
        AdminFieldErrorIndex candidateErrors = AdminFieldErrorIndex.forFields(
                List.of(AdminValidationMessage.error("initialEvidenceStationId", "Initial evidence is required.")),
                "route-candidate",
                "initialEvidenceStationId"
        );
        String candidateHtml = (String) candidateMethod.invoke(
                null,
                List.of(),
                AdminFormValues.submittedBuilder().value("initialEvidenceStationId", "").build(),
                candidateErrors
        );

        Method groupMethod = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftRouteEvidenceInitialRequirementFields",
                List.class,
                AdminFormValues.class,
                AdminFieldErrorIndex.class
        );
        groupMethod.setAccessible(true);
        AdminFieldErrorIndex groupErrors = new AdminFieldErrorIndex(
                List.of(AdminValidationMessage.error("evidenceMethods", "Choose an evidence method.")),
                Map.of("evidenceMethods", "route-evidence-group-methods")
        );
        String groupHtml = (String) groupMethod.invoke(
                null,
                List.of(),
                AdminFormValues.submittedBuilder().build(),
                groupErrors
        );

        assertTrue(candidateHtml.contains("id=\"route-candidate-initial-evidence-station-id\""));
        assertTrue(candidateHtml.contains("aria-invalid=\"true\""));
        assertTrue(candidateHtml.contains("Initial evidence is required."));
        assertTrue(groupHtml.contains("id=\"route-evidence-group-methods\""));
        assertTrue(groupHtml.contains("aria-describedby=\"error-route-evidence-group-methods\""));
        assertTrue(groupHtml.contains("Choose an evidence method."));
    }

    @Test
    void rendersFailedTravelcardInstructionWithPassengerFacingReason() throws Exception {
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("ful-z1-2"),
                new CardNumber("card-1"),
                FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(),
                Optional.of(new TravelcardEntitlement(
                        ZoneSet.fromNumbers(1, 2),
                        LocalDate.parse("2026-07-15"),
                        LocalDate.parse("2026-07-21")
                )),
                Instant.parse("2026-07-15T10:00:00Z")
        );

        String html = renderFailedFul(List.of(new FulInstructionFailure(
                instruction,
                Instant.parse("2026-07-15T10:30:00Z"),
                FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS
        )));

        assertTrue(html.contains("Travelcard"));
        assertFalse(html.contains("TRAVELCARD_LOAD"));
        assertTrue(html.contains("Zones 1-2"));
        assertFalse(html.contains("[1, 2]"));
        assertTrue(html.contains("15/07/2026 11:30:00 BST"));
        assertTrue(html.contains("Travelcard zones would not be contiguous"));
    }

    @Test
    void rendersAdminAccountsWithoutCredentialMaterial() throws Exception {
        String html = renderAdminAccounts(List.of(new AdminAccountSummary(
                UUID.fromString("00000000-0000-0000-0000-000000000071"),
                "admin <one>",
                false,
                Instant.parse("2026-07-06T10:00:00Z"),
                true
        )));

        assertTrue(html.contains("admin &lt;one&gt;"));
        assertTrue(html.contains("Current account"));
        assertTrue(html.contains("/admin/accounts/00000000-0000-0000-0000-000000000071"));
        assertFalse(html.contains("password"));
        assertFalse(html.contains("credential"));
    }

    @Test
    void rendersAdminAccountStatusActionForCurrentAndDisabledAccounts() throws Exception {
        AdminAccountSummary current = new AdminAccountSummary(
                UUID.fromString("00000000-0000-0000-0000-000000000071"),
                "current",
                false,
                Instant.parse("2026-07-06T10:00:00Z"),
                true
        );
        AdminAccountSummary disabled = new AdminAccountSummary(
                UUID.fromString("00000000-0000-0000-0000-000000000072"),
                "disabled",
                true,
                Instant.parse("2026-07-06T10:00:00Z"),
                false
        );

        String currentHtml = renderAdminAccountStatusAction(current);
        String disabledHtml = renderAdminAccountStatusAction(disabled);

        assertTrue(currentHtml.contains("currently in use"));
        assertFalse(currentHtml.contains("/disable"));
        assertTrue(disabledHtml.contains("/admin/accounts/00000000-0000-0000-0000-000000000072/enable"));
    }

    @Test
    void rendersGatelineLinkagesWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderGatelineLinkages(List.of(new GatelineLinkage(
                "link one",
                new StationId("Rail <A>"),
                new StationId("Tram & P"),
                true
        )));

        assertTrue(html.contains("Rail &lt;A&gt;"));
        assertTrue(html.contains("Tram &amp; P"));
        assertTrue(html.contains("/admin/gateline-linkages/link%20one/edit"));
        assertTrue(html.contains("/admin/gateline-linkages/link%20one/delete"));
        assertFalse(html.contains("method=\"post\" action=\"/admin/gateline-linkages/link%20one/delete\""));
    }

    @Test
    void rendersTravelcardProductsWithEscapedTextAndEncodedDeleteUrls() throws Exception {
        String html = renderTravelcardProducts(List.of(new TravelcardProductConfiguration(
                "z 1&2",
                "Zones <1-2>",
                ZoneSet.fromNumbers(1, 2),
                uk.co.nemoshu.uk_ticketing_mod.core.common.Money.ofPence(4520),
                7,
                true
        )));

        assertTrue(html.contains("Zones &lt;1-2&gt;"));
        assertTrue(html.contains("\u00a345.20"));
        assertTrue(html.contains("/admin/travelcards/z%201%262/delete"));
        assertFalse(html.contains("method=\"post\" action=\"/admin/travelcards/z%201%262/delete\""));
    }

    @Test
    void rendersConcessionClassesWithEscapedTextAndEncodedDeleteUrls() throws Exception {
        String html = renderConcessionClasses(List.of(new ConcessionClassConfiguration(
                "young visitor",
                "Young <Visitor>",
                new DiscountEntitlement("young&visitor"),
                Optional.of(30),
                true
        )));

        assertTrue(html.contains("Young &lt;Visitor&gt;"));
        assertTrue(html.contains("young&amp;visitor"));
        assertTrue(html.contains("/admin/concessions/young%20visitor/delete"));
        assertFalse(html.contains("method=\"post\" action=\"/admin/concessions/young%20visitor/delete\""));
    }

    @Test
    void rendersValidationDeviceConfigurationsWithEscapedTextAndEncodedDeleteUrls() throws Exception {
        String html = renderValidationDevices(List.of(new ValidationDeviceConfiguration(
                "device-1_2",
                ValidationDeviceForm.STANDALONE_VALIDATOR,
                ValidationDeviceMode.PINK_ROUTE_ONLY,
                Optional.of(new StationId("Station <P>")),
                "Pink <reader>",
                true,
                Optional.empty()
        )));

        assertTrue(html.contains("device-1_2"));
        assertTrue(html.contains("Pink &lt;reader&gt;"));
        assertTrue(html.contains("Station &lt;P&gt;"));
        assertTrue(html.contains("PINK_READER"));
        assertTrue(html.contains("/admin/devices/device-1_2/delete"));
        assertFalse(html.contains("method=\"post\" action=\"/admin/devices/device-1_2/delete\""));
    }

    @Test
    void rendersDefectListWithEscapedSubmittedValues() throws Exception {
        String html = renderDefects(List.of(
                AdminValidationMessage.error("productId", "Product id is required.", "<bad>"),
                AdminValidationMessage.error("fare", "Fare is not valid.")
        ));

        assertTrue(html.contains("Submission not accepted"));
        assertTrue(html.contains("productId"));
        assertTrue(html.contains("&lt;bad&gt;"));
        assertTrue(html.contains("Fare is not valid."));
        assertFalse(html.contains("<bad>"));
    }

    @Test
    void travelcardTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-travelcards.html", Map.of(
                "csrf", "csrf-token",
                "message", "",
                "productId", "z 1&2",
                "displayName", "Zones <1-2>",
                "zones", "1-2",
                "fare", "45.20",
                "validityDays", "7",
                "availableChecked", ""
        ), Map.of(
                "products", "",
                "defects", ""
        ));

        assertTrue(html.contains("value=\"z 1&amp;2\""));
        assertTrue(html.contains("value=\"Zones &lt;1-2&gt;\""));
        assertTrue(html.contains("value=\"45.20\""));
        assertFalse(html.contains("name=\"available\" checked"));
    }

    @Test
    void deleteConfirmationTemplateRequiresConfirmationPost() {
        String html = new HtmlTemplateRenderer().render("admin-delete-confirm.html", Map.of(
                "csrf", "csrf-token",
                "message", "",
                "itemType", "Travelcard product",
                "itemId", "z1_2",
                "itemDescription", "Zones 1-2 weekly",
                "actionPath", "/admin/travelcards/z1_2/delete",
                "backPath", "/admin/travelcards"
        ));

        assertTrue(html.contains("method=\"post\" action=\"/admin/travelcards/z1_2/delete\""));
        assertTrue(html.contains("name=\"confirm\" value=\"delete\""));
        assertTrue(html.contains("value=\"csrf-token\""));
    }

    @Test
    void actionConfirmationTemplateUsesSuppliedConfirmationValue() {
        String html = new HtmlTemplateRenderer().render("admin-action-confirm.html", Map.ofEntries(
                Map.entry("csrf", "csrf-token"),
                Map.entry("message", ""),
                Map.entry("title", "Disable Administrator Account"),
                Map.entry("itemType", "Administrator account"),
                Map.entry("summary", "operator"),
                Map.entry("detail", "Prevents sign-in"),
                Map.entry("actionPath", "/admin/accounts/00000000-0000-0000-0000-000000000072/disable"),
                Map.entry("backPath", "/admin/accounts/00000000-0000-0000-0000-000000000072"),
                Map.entry("confirmValue", "disable"),
                Map.entry("buttonLabel", "Disable account"),
                Map.entry("buttonClass", "danger"),
                Map.entry("panelClass", "danger-panel")
        ));

        assertTrue(html.contains("method=\"post\" action=\"/admin/accounts/00000000-0000-0000-0000-000000000072/disable\""));
        assertTrue(html.contains("name=\"confirm\" value=\"disable\""));
        assertTrue(html.contains("class=\"danger\""));
    }

    @Test
    void adminAccountCreationTemplateDoesNotEchoPassword() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-account-new.html", Map.of(
                "csrf", "csrf-token",
                "message", "",
                "username", "operator"
        ), Map.of(
                "defects", ""
        ));

        assertTrue(html.contains("value=\"operator\""));
        assertTrue(html.contains("type=\"password\" name=\"password\""));
        assertFalse(html.contains("value=\"password"));
    }

    @Test
    void rendersCustomerAccountsWithEscapedTextAndEncodedCardLinks() throws Exception {
        String html = renderCustomerAccounts(List.of(new AdminCustomerAccountSummary(
                UUID.fromString("00000000-0000-0000-0000-000000000041"),
                "alice <admin>",
                List.of(new CardNumber("card one&two")),
                true,
                Instant.parse("2026-07-02T10:00:00Z")
        )));

        assertTrue(html.contains("alice &lt;admin&gt;"));
        assertTrue(html.contains("00000000-0000-0000-0000-000000000041"));
        assertTrue(html.contains("card one&amp;two"));
        assertTrue(html.contains("/admin/cards/card%20one%26two"));
        assertTrue(html.contains("Disabled"));
    }

    @Test
    void rendersFareDataSnapshotsWithEscapedTextAndActiveState() throws Exception {
        String html = renderFareDataSnapshots(List.of(new AdminFareDataSnapshotSummary(
                "2026-01-01 <base>",
                java.time.LocalDate.parse("2026-01-01"),
                "snapshots/base&one.json",
                true
        )));

        assertTrue(html.contains("2026-01-01 &lt;base&gt;"));
        assertTrue(html.contains("01/01/2026"));
        assertTrue(html.contains("snapshots/base&amp;one.json"));
        assertTrue(html.contains("Active"));
        assertTrue(html.contains("/admin/fare-data/2026-01-01%20%3Cbase%3E/route-catalogue.json"));
        assertTrue(html.contains("Export JSON"));
    }

    @Test
    void rendersFareDataSnapshotsWithWithdrawLinkOnlyForFutureEntries() throws Exception {
        String html = renderFareDataSnapshots(List.of(
                new AdminFareDataSnapshotSummary(
                        "2026-01-01",
                        java.time.LocalDate.parse("2026-01-01"),
                        "snapshots/2026-01-01.json",
                        true,
                        false
                ),
                new AdminFareDataSnapshotSummary(
                        "2026-09-01",
                        java.time.LocalDate.parse("2026-09-01"),
                        "snapshots/2026-09-01.json",
                        false,
                        true
                )
        ));

        assertFalse(html.contains("/admin/fare-data/snapshots/2026-01-01/withdraw"));
        assertTrue(html.contains("/admin/fare-data/snapshots/2026-09-01/withdraw"));
    }

    @Test
    void rendersBlankFareDataBaselineWithoutPublishedSnapshots() throws Exception {
        String emptyCatalogue = renderFareDataSnapshotOptions(List.of(), "");

        assertTrue(emptyCatalogue.contains("value=\":blank-baseline\""));
        assertTrue(emptyCatalogue.contains("Blank baseline"));
        assertFalse(emptyCatalogue.contains("No published snapshots"));

        String selected = renderFareDataSnapshotOptions(List.of(new AdminFareDataSnapshotSummary(
                "2026-01-01",
                java.time.LocalDate.parse("2026-01-01"),
                "snapshots/2026-01-01.json",
                true,
                false
        )), ":blank-baseline");
        assertTrue(selected.contains("value=\":blank-baseline\" selected"));
        assertTrue(selected.contains("value=\"2026-01-01\""));
        assertTrue(selected.indexOf("value=\"2026-01-01\"") < selected.indexOf("Blank baseline"));
    }

    @Test
    void rendersFareDataDraftsWithEscapedTextAndValidationState() throws Exception {
        String html = renderFareDataDrafts(List.of(new AdminFareDataDraftSummary(
                "draft one&two",
                "Draft <one>",
                Optional.of("2026-01-01"),
                "2026-09-01",
                "2026-09-01",
                Instant.parse("2026-07-02T10:00:00Z"),
                List.of(AdminValidationMessage.error("snapshot", "broken <field>"))
        )));

        assertTrue(html.contains("Draft &lt;one&gt;"));
        assertTrue(html.contains("draft one&amp;two"));
        assertTrue(html.contains("1 defects"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two"));
        assertFalse(html.contains("Draft <one>"));
    }

    @Test
    void rendersFareDataDraftStationsWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftStations("draft one&two", List.of(new AdminFareDataDraftStation(
                "ST <1>",
                "Station & One",
                ZoneSet.fromNumbers(1, 2),
                "Short & <One>"
        )));

        assertTrue(html.contains("ST &lt;1&gt;"));
        assertTrue(html.contains("Station &amp; One"));
        assertTrue(html.contains("<th>POM short name</th>"));
        assertTrue(html.contains("Short &amp; &lt;One&gt;"));
        assertFalse(html.contains("Short & <One>"));
        assertTrue(html.contains("[1, 2]"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/stations/ST%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/stations/ST%20%3C1%3E/delete"));
        assertFalse(html.contains("Station & One"));
    }

    @Test
    void rendersFareDataDraftStationGroupsWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftStationGroups("draft one&two", List.of(new AdminFareDataDraftStationGroup(
                "group <1>",
                "CAP & DISPLAY",
                List.of("A", "B")
        )));

        assertTrue(html.contains("group &lt;1&gt;"));
        assertTrue(html.contains("CAP &amp; DISPLAY"));
        assertTrue(html.contains("[A, B]"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/station-groups/group%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/station-groups/group%20%3C1%3E/delete"));
        assertFalse(html.contains("CAP & DISPLAY"));
    }

    @Test
    void rendersFareDataDraftFareScalesWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftFareScales("draft one&two", List.of(new AdminFareDataDraftFareScale(
                "scale <1>",
                "Scale & One",
                "CURRENT <FAMILY>"
        )));

        assertTrue(html.contains("scale &lt;1&gt;"));
        assertTrue(html.contains("Scale &amp; One"));
        assertTrue(html.contains("CURRENT &lt;FAMILY&gt;"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/fare-scales/scale%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/fare-scales/scale%20%3C1%3E/delete"));
        assertFalse(html.contains("Scale & One"));
    }

    @Test
    void rendersFareScaleRulesInPriorityOrderWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftFareScaleRules("draft one&two", List.of(new AdminFareDataDraftFareScaleRule(
                "rule <1>",
                "scale & one",
                10,
                List.of("any <attribute>"),
                List.of("all & attribute"),
                List.of("all & attribute", "any <attribute>")
        )));

        assertTrue(html.contains("rule &lt;1&gt;"));
        assertTrue(html.contains("scale &amp; one"));
        assertTrue(html.contains("Priority 10"));
        assertTrue(html.contains("any &lt;attribute&gt;"));
        assertTrue(html.contains("all &amp; attribute"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/fare-scale-rules/rule%20%3C1%3E/delete"));
        assertFalse(html.contains("any <attribute>"));
    }

    @Test
    void rendersFareDataDraftFareTableEntriesWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftFareTableEntries("draft one&two", List.of(new AdminFareDataDraftFareTableEntry(
                "row <1>",
                ZoneSet.fromNumbers(1, 2),
                "scale & one",
                "adult <visitor>",
                PeakStatus.OFF_PEAK,
                Money.ofPence(345)
        )));

        assertTrue(html.contains("1, 2"));
        assertTrue(html.contains("scale &amp; one"));
        assertTrue(html.contains("adult &lt;visitor&gt;"));
        assertTrue(html.contains("OFF_PEAK"));
        assertTrue(html.contains("345p"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/fare-table/row%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/fare-table/row%20%3C1%3E/delete"));
        assertFalse(html.contains("adult <visitor>"));
    }

    @Test
    void rendersFareDataDraftStationPairFaresWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftStationPairFares("draft one&two", List.of(
                new AdminFareDataDraftStationPairFare(
                        "row <1>",
                        "fare & one",
                        "origin <one>",
                        "destination & two",
                        "adult <visitor>",
                        PeakStatus.OFF_PEAK,
                        Money.ofPence(345)
                )
        ));

        assertTrue(html.contains("fare &amp; one"));
        assertTrue(html.contains("origin &lt;one&gt; to destination &amp; two"));
        assertTrue(html.contains("adult &lt;visitor&gt;"));
        assertTrue(html.contains("345p"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/station-pair-fares/row%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/station-pair-fares/row%20%3C1%3E/delete"));
        assertFalse(html.contains("adult <visitor>"));
    }

    @Test
    void rendersFareDataDraftBusTramFaresWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftBusTramFares("draft one&two", List.of(
                new AdminFareDataDraftBusTramFare(
                        "row <1>", TransportMode.TRAM, "adult <visitor>", Money.ofPence(175)
                )
        ));

        assertTrue(html.contains("TRAM"));
        assertTrue(html.contains("adult &lt;visitor&gt;"));
        assertTrue(html.contains("175p"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/surface-fares/row%20%3C1%3E"));
        assertTrue(html.contains(
                "/admin/fare-data/drafts/draft%20one%26two/surface-fares/row%20%3C1%3E/delete"
        ));
        assertFalse(html.contains("adult <visitor>"));
    }

    @Test
    void rendersFareDataDraftPublicHolidaysWithEncodedDeleteUrls() throws Exception {
        String html = renderFareDataDraftPublicHolidays("draft one&two", List.of(
                new AdminFareDataDraftPublicHoliday(LocalDate.parse("2026-12-25"))
        ));

        assertTrue(html.contains(">25/12/2026</td>"));
        assertTrue(html.contains(
                "/admin/fare-data/drafts/draft%20one%26two/public-holidays/2026-12-25/delete"
        ));
        assertFalse(html.contains(">Edit<"));
    }

    @Test
    void rendersNoEntryExitChargesWithEscapedTextSignedThresholdsAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftStationCharges("draft one&two", List.of(
                new AdminFareDataDraftStationCharge(
                        "row <1>",
                        "station & one",
                        "adult <visitor>",
                        PeakStatus.OFF_PEAK,
                        Money.ofPence(595),
                        Money.ofPence(-200)
                )
        ), "NO_ENTRY_EXIT");

        assertTrue(html.contains("station &amp; one"));
        assertTrue(html.contains("adult &lt;visitor&gt;"));
        assertTrue(html.contains("595p"));
        assertTrue(html.contains("-200p"));
        assertTrue(html.contains(
                "/admin/fare-data/drafts/draft%20one%26two/no-entry-exit-charges/row%20%3C1%3E"
        ));
        assertTrue(html.contains(
                "/admin/fare-data/drafts/draft%20one%26two/no-entry-exit-charges/row%20%3C1%3E/delete"
        ));
        assertFalse(html.contains("adult <visitor>"));
    }

    @Test
    void rendersFareDataDraftRoutePricingWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftRoutePricing("draft one&two", List.of(new AdminFareDataDraftRoutePricing(
                "row <1>",
                "candidate & one",
                "adult <visitor>",
                PeakStatus.OFF_PEAK,
                "FIXED_AMOUNT_OVERRIDE",
                "",
                ZoneSet.empty(),
                Optional.of(Money.ofPence(425)),
                "source <one>"
        )));

        assertTrue(html.contains("candidate &amp; one"));
        assertTrue(html.contains("adult &lt;visitor&gt;"));
        assertTrue(html.contains("Fixed amount 425p"));
        assertTrue(html.contains("source &lt;one&gt;"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-pricing/row%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-pricing/row%20%3C1%3E/delete"));
        assertFalse(html.contains("adult <visitor>"));
    }

    @Test
    void rendersFareDataDraftRouteDescriptionsWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftRouteDescriptions("draft one&two", List.of(new AdminFareDataDraftRouteDescription(
                "route <1>",
                "op & one",
                "Via <Central>",
                true,
                Optional.of(7)
        )));

        assertTrue(html.contains("route &lt;1&gt;"));
        assertTrue(html.contains("op &amp; one"));
        assertTrue(html.contains("Via &lt;Central&gt;"));
        assertTrue(html.contains("Default route priority 7"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-descriptions/route%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-descriptions/route%20%3C1%3E/delete"));
        assertFalse(html.contains("Via <Central>"));
    }

    @Test
    void rendersFareDataDraftRouteCandidatesWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftRouteCandidates("draft one&two", List.of(new AdminFareDataDraftRouteCandidate(
                "candidate <1>",
                "origin & one",
                "destination <two>",
                "route & one",
                "ALTERNATIVE",
                "Via <Central>",
                ZoneSet.fromNumbers(1, 2),
                List.of(1, 2),
                Optional.of(1),
                Optional.of(2),
                "scale & one",
                List.of("attribute <one>"),
                "path:<one>",
                List.of("origin & one", "destination <two>"),
                "MANUAL",
                2,
                1
        )));

        assertTrue(html.contains("candidate &lt;1&gt;"));
        assertTrue(html.contains("origin &amp; one to destination &lt;two&gt;"));
        assertTrue(html.contains("route &amp; one"));
        assertTrue(html.contains("Via &lt;Central&gt;"));
        assertTrue(html.contains("Scale: scale &amp; one; evidence groups: 2; en-route stations: 2; MJT overrides: 1"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-candidates/candidate%20%3C1%3E"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-candidates/candidate%20%3C1%3E/evidence"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-candidates/candidate%20%3C1%3E/delete"));
        assertFalse(html.contains("Via <Central>"));
    }

    @Test
    void rendersRouteEvidenceGroupsWithEscapedTextAndEncodedUrls() throws Exception {
        String html = renderFareDataDraftRouteEvidenceGroups(
                "draft one&two",
                "candidate <one>",
                List.of(new AdminFareDataDraftRouteEvidenceGroup(
                        0,
                        "via <Central>",
                        List.of(new AdminFareDataDraftRouteEvidenceRequirement(
                                0,
                                "station & one",
                                List.of("OSI", "PINK_READER"),
                                true,
                                false
                        ))
                ))
        );

        assertTrue(html.contains("via &lt;Central&gt;"));
        assertTrue(html.contains("station &amp; one"));
        assertTrue(html.contains("OSI, PINK_READER"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-candidates/candidate%20%3Cone%3E/evidence/groups/0"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft%20one%26two/route-candidates/candidate%20%3Cone%3E/evidence/groups/0/requirements/0/delete"));
        assertFalse(html.contains("via <Central>"));
    }

    @Test
    void fareScaleTemplatePreservesBothRejectedFormTypes() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-fare-data-draft-fare-scales.html", Map.ofEntries(
                Map.entry("csrf", "csrf-token"),
                Map.entry("message", ""),
                Map.entry("draftUrlPart", "draft-one"),
                Map.entry("displayName", "Draft <one>"),
                Map.entry("fareScaleId", "scale & one"),
                Map.entry("fareScaleName", "Scale <One>"),
                Map.entry("family", "CURRENT & OLD"),
                Map.entry("ruleId", "rule <one>"),
                Map.entry("priority", "not-a-number"),
                Map.entry("requiredAnyAttributes", "any <one>"),
                Map.entry("requiredAllAttributes", "all & one"),
                Map.entry("permittedAttributes", "any <one>, all & one")
        ), Map.of(
                "fareScales", "",
                "fareScaleRules", "",
                "fareScaleOptions", "<option value=\"scale-one\">Scale one</option>",
                "defects", ""
        ));

        assertTrue(html.contains("value=\"scale &amp; one\""));
        assertTrue(html.contains("value=\"Scale &lt;One&gt;\""));
        assertTrue(html.contains("value=\"rule &lt;one&gt;\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("value=\"any &lt;one&gt;, all &amp; one\""));
    }

    @Test
    void fareTableTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-fare-data-draft-fare-table.html", Map.ofEntries(
                Map.entry("csrf", "csrf-token"),
                Map.entry("message", ""),
                Map.entry("draftUrlPart", "draft-one"),
                Map.entry("displayName", "Draft <one>"),
                Map.entry("rowKey", "row & one"),
                Map.entry("newDiscountId", "adult & visitor"),
                Map.entry("amountPounds", "not-a-number"),
                Map.entry("catalogueDiscountModeChecked", ""),
                Map.entry("newDiscountModeChecked", "checked"),
                Map.entry("peakSelected", ""),
                Map.entry("offPeakSelected", "selected")
        ), Map.of(
                "fareTableEntries", "",
                "zoneCheckboxes", "<label>Zone &amp; one</label>",
                "fareScaleOptions", "<option value=\"scale-one\">Scale one</option>",
                "discountOptions", "<option value=\"adult\">Adult</option>",
                "defects", ""
        ));

        assertTrue(html.contains("value=\"row &amp; one\""));
        assertTrue(html.contains("value=\"adult &amp; visitor\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("<option value=\"OFF_PEAK\" selected>Off peak</option>"));
        assertTrue(html.contains("Zone &amp; one"));
        assertTrue(html.contains("<h2>Configured fare table entries</h2>"));
        assertFalse(html.contains("<summary>Advanced reference</summary>"));
    }

    @Test
    void stationPairFareTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-station-pair-fares.html",
                Map.of(
                        "csrf", "csrf-token",
                        "message", "",
                        "draftUrlPart", "draft-one",
                        "displayName", "Draft <one>",
                        "rowKey", "row & one",
                        "fareId", "fare <one>",
                        "discount", "adult & visitor",
                        "amountPence", "not-a-number",
                        "peakSelected", "",
                        "offPeakSelected", "selected"
                ),
                Map.of(
                        "stationPairFares", "",
                        "originStationOptions", "<option selected>Origin &amp; one</option>",
                        "destinationStationOptions", "<option selected>Destination one</option>",
                        "defects", ""
                )
        );

        assertTrue(html.contains("value=\"row &amp; one\""));
        assertTrue(html.contains("value=\"fare &lt;one&gt;\""));
        assertTrue(html.contains("value=\"adult &amp; visitor\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("<option value=\"OFF_PEAK\" selected>"));
    }

    @Test
    void capLevelTemplatePreservesRejectedValuesAndFragmentsEscapeContent() throws Exception {
        String levels = renderFareDataDraftCapLevels("draft-one", List.of(new AdminFareDataDraftCapLevel(
                "row-one", "cap <one>", ZoneSet.fromNumbers(1, 2), "adult & visitor", Money.ofPence(860)
        )));
        String identities = renderFareDataDraftCapIdentityOptions(
                List.of(new AdminFareDataDraftCapIdentityOption("cap <one>", true)), "cap <one>"
        );
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-cap-levels.html",
                Map.of(
                        "csrf", "csrf-token", "message", "", "draftUrlPart", "draft-one",
                        "displayName", "Draft <one>", "originalRowKey", "row & one",
                        "zones", "bad <zones>", "discount", "adult & visitor", "amountPence", "-1"
                ),
                Map.of(
                        "capLevels", levels,
                        "capIdentityOptions", identities,
                        "defects", "<p>Cap-level defect</p>"
                )
        );

        assertTrue(html.contains("value=\"bad &lt;zones&gt;\""));
        assertTrue(html.contains("value=\"adult &amp; visitor\""));
        assertTrue(html.contains("cap &lt;one&gt;"));
        assertTrue(html.contains("adult &amp; visitor"));
        assertTrue(html.contains(" selected"));
        assertTrue(html.contains("<p>Cap-level defect</p>"));
        assertFalse(html.contains("cap <one>"));
    }

    @Test
    void surfaceFareTemplatePreservesRejectedRowAndPolicyValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-surface-fares.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"),
                        Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"),
                        Map.entry("displayName", "Draft <one>"),
                        Map.entry("rowKey", "row & one"),
                        Map.entry("discount", "adult & visitor"),
                        Map.entry("amountPence", "not-a-number"),
                        Map.entry("busSelected", ""),
                        Map.entry("tramSelected", "selected"),
                        Map.entry("hopperWindowSeconds", "-60"),
                        Map.entry("tramEligibleTravelcardZones", "3, <4>")
                ),
                Map.of(
                        "busTramFares", "",
                        "defects", ""
                )
        );

        assertTrue(html.contains("value=\"row &amp; one\""));
        assertTrue(html.contains("value=\"adult &amp; visitor\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("<option value=\"TRAM\" selected>TRAM</option>"));
        assertTrue(html.contains("value=\"-60\""));
        assertTrue(html.contains("value=\"3, &lt;4&gt;\""));
    }

    @Test
    void mjtPolicyTemplatePreservesRejectedValuesAndCheckboxes() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-mjt-policy.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"), Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"), Map.entry("displayName", "Draft <one>"),
                        Map.entry("profile", "minecraft <short>"), Map.entry("baseChunkSeconds", "0"),
                        Map.entry("weekdayDaytimeBaseExtraSeconds", "-1"),
                        Map.entry("weekdayEveningSaturdayMultiplier", "0.5"),
                        Map.entry("sundayPublicHolidayMultiplier", "not-a-number"),
                        Map.entry("roundUpToSeconds", "0"), Map.entry("dualZonedStationExtraChunks", "-2"),
                        Map.entry("highestRouteChecked", ""), Map.entry("zonalChunksChecked", "checked"),
                        Map.entry("beyondZoneNineStrategy", "explicit <override>"),
                        Map.entry("minimumAllowanceSeconds", "-3")
                ),
                Map.of("defects", "<p>Policy defect</p>")
        );

        assertTrue(html.contains("value=\"minecraft &lt;short&gt;\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("value=\"explicit &lt;override&gt;\""));
        assertTrue(html.contains("name=\"zonesOneToNineUseZonalChunks\" checked"));
        assertTrue(html.contains("<p>Policy defect</p>"));
    }

    @Test
    void routeGenerationPolicyTemplatePreservesRejectedValuesAndCheckboxes() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-route-generation-policy.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"), Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"), Map.entry("displayName", "Draft <one>"),
                        Map.entry("lowestWeightSelected", ""), Map.entry("boundedShortestSelected", "selected"),
                        Map.entry("configuredBoundsSelected", "selected"), Map.entry("maxAlternatives", "-1"),
                        Map.entry("maxWeightRatioToDefault", "NaN <bad>"),
                        Map.entry("maxAdditionalTransfers", "bad"), Map.entry("maxOsiLinks", "-2"),
                        Map.entry("requireEvidenceChecked", ""), Map.entry("collapseEquivalentChecked", "checked")
                ),
                Map.of("defects", "<p>Route policy defect</p>")
        );

        assertTrue(html.contains("value=\"NaN &lt;bad&gt;\""));
        assertTrue(html.contains("value=\"-1\""));
        assertTrue(html.contains("name=\"collapseEquivalentFareCandidates\" checked"));
        assertTrue(html.contains("<p>Route policy defect</p>"));
        assertFalse(html.contains("NaN <bad>"));
    }

    @Test
    void publicHolidayTemplatePreservesRejectedSubmissionValue() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-public-holidays.html",
                Map.of(
                        "csrf", "csrf-token",
                        "message", "",
                        "draftUrlPart", "draft-one",
                        "displayName", "Draft <one>",
                        "date", "not-a-date <one>"
                ),
                Map.of(
                        "publicHolidays", "",
                        "defects", "<p>Date defect</p>"
                )
        );

        assertTrue(html.contains("value=\"not-a-date &lt;one&gt;\""));
        assertTrue(html.contains("<p>Date defect</p>"));
        assertFalse(html.contains("not-a-date <one>"));
    }

    @Test
    void networkNodeTemplatePreservesRejectedValuesAndFragmentEscapesContent() throws Exception {
        String nodes = renderFareDataDraftNetworkNodes("draft-one", List.of(
                new AdminFareDataDraftNetworkNode("node <one>", "A&1", "lu <kind>", false)
        ));
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-network-nodes.html",
                Map.of(
                        "csrf", "csrf-token",
                        "message", "",
                        "draftUrlPart", "draft-one",
                        "displayName", "Draft <one>",
                        "originalNodeId", "old <node>",
                        "nodeId", "new <node>",
                        "kind", "kind <bad>",
                        "inServiceChecked", ""
                ),
                Map.of(
                        "networkNodes", nodes,
                        "stationOptions", "<option selected>Station</option>",
                        "defects", "<p>Node defect</p>"
                )
        );

        assertTrue(html.contains("value=\"new &lt;node&gt;\""));
        assertTrue(html.contains("value=\"kind &lt;bad&gt;\""));
        assertTrue(html.contains("<p>Node defect</p>"));
        assertTrue(html.contains("node &lt;one&gt;"));
        assertTrue(html.contains("A&amp;1"));
        assertFalse(html.contains("lu <kind>"));
    }

    @Test
    void osiTemplatePreservesRejectedValuesAndFragmentEscapesContent() throws Exception {
        String links = renderFareDataDraftOsiLinks("draft-one", List.of(new AdminFareDataDraftOsiLink(
                "osi <one>", "A&1", "B<2", true, 900, 2, true, List.of("Q<3"), false, List.of("first<gate>", "first&other"), List.of("second&gate")
        )));
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-osi-links.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"), Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"), Map.entry("displayName", "Draft <one>"),
                        Map.entry("originalOsiId", "old <osi>"), Map.entry("osiId", "new <osi>"),
                        Map.entry("fromDeviceIds", "form<gate>\nfirst"), Map.entry("toDeviceIds", "other&gate"),
                        Map.entry("windowSeconds", "bad <window>"), Map.entry("weight", "-1"),
                        Map.entry("demonstratesStationIds", "Q <three>"),
                        Map.entry("directionalChecked", "checked"),
                        Map.entry("routeDemonstrationEligibleChecked", "checked"),
                        Map.entry("inServiceChecked", "")
                ),
                Map.of(
                        "osiLinks", links,
                        "fromStationOptions", "<option selected>A</option>",
                        "toStationOptions", "<option selected>B</option>",
                        "defects", "<p>OSI defect</p>"
                )
        );

        assertTrue(html.contains("value=\"new &lt;osi&gt;\""));
        assertTrue(html.contains(">form&lt;gate&gt;\nfirst</textarea>"));
        assertTrue(html.contains(">other&amp;gate</textarea>"));
        assertTrue(html.contains("first&lt;gate&gt;, first&amp;other to second&amp;gate"));
        assertTrue(html.contains("value=\"bad &lt;window&gt;\""));
        assertTrue(html.contains("name=\"directional\" checked"));
        assertTrue(html.contains("<p>OSI defect</p>"));
        assertTrue(html.contains("osi &lt;one&gt;"));
        assertTrue(html.contains("A&amp;1 to B&lt;2"));
        assertFalse(html.contains("Q<3"));
    }

    @Test
    void mjtOverrideTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-mjt-overrides.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"), Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"), Map.entry("displayName", "Draft <one>"),
                        Map.entry("durationSeconds", "-1"), Map.entry("reason", "reason <one>"),
                        Map.entry("weekdayDaytimeSelected", ""), Map.entry("weekdayEveningSelected", "selected"),
                        Map.entry("sundayHolidaySelected", "")
                ),
                Map.of(
                        "overrides", "", "originStationOptions", "<option selected>Origin</option>",
                        "destinationStationOptions", "<option selected>Destination</option>",
                        "defects", "<p>Override defect</p>"
                )
        );

        assertTrue(html.contains("value=\"-1\""));
        assertTrue(html.contains("value=\"reason &lt;one&gt;\""));
        assertTrue(html.contains("<option value=\"WEEKDAY_EVENING_SATURDAY\" selected>"));
        assertTrue(html.contains("<p>Override defect</p>"));
    }

    @Test
    void mjtExtraChunksTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-mjt-extra-chunks.html",
                Map.of(
                        "csrf", "csrf-token", "message", "", "draftUrlPart", "draft-one",
                        "displayName", "Draft <one>", "chunks", "-1", "reason", "reason <one>"
                ),
                Map.of(
                        "extraChunks", "", "originStationOptions", "<option selected>Origin</option>",
                        "destinationStationOptions", "<option selected>Destination</option>",
                        "defects", "<p>Extra chunk defect</p>"
                )
        );

        assertTrue(html.contains("value=\"-1\""));
        assertTrue(html.contains("value=\"reason &lt;one&gt;\""));
        assertTrue(html.contains("<p>Extra chunk defect</p>"));
    }

    @Test
    void stationChargeTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-station-charges.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"),
                        Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"),
                        Map.entry("displayName", "Draft <one>"),
                        Map.entry("pageTitle", "Entry Charges"),
                        Map.entry("heading", "Entry Charges"),
                        Map.entry("listHeading", "Configured entry charges"),
                        Map.entry("formHeading", "Create or update entry charge"),
                        Map.entry("collectionPath", "entry-charges"),
                        Map.entry("saveLabel", "Save entry charge"),
                        Map.entry("rowKey", "row & one"),
                        Map.entry("discount", "adult & visitor"),
                        Map.entry("chargePence", "not-a-charge"),
                        Map.entry("thresholdPence", "-200"),
                        Map.entry("peakSelected", ""),
                        Map.entry("offPeakSelected", "selected")
                ),
                Map.of(
                        "stationCharges", "",
                        "stationOptions", "<option selected>Station &amp; one</option>",
                        "defects", ""
                )
        );

        assertTrue(html.contains("value=\"row &amp; one\""));
        assertTrue(html.contains("value=\"adult &amp; visitor\""));
        assertTrue(html.contains("value=\"not-a-charge\""));
        assertTrue(html.contains("value=\"-200\""));
        assertTrue(html.contains("<option value=\"OFF_PEAK\" selected>"));
        assertTrue(html.contains("/admin/fare-data/drafts/draft-one/entry-charges"));
    }

    @Test
    void routePricingTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml(
                "admin-fare-data-draft-route-pricing.html",
                Map.ofEntries(
                        Map.entry("csrf", "csrf-token"),
                        Map.entry("message", ""),
                        Map.entry("draftUrlPart", "draft-one"),
                        Map.entry("displayName", "Draft <one>"),
                        Map.entry("rowKey", "row & one"),
                        Map.entry("discount", "adult & visitor"),
                        Map.entry("zones", "1, <2>"),
                        Map.entry("amountPence", "not-a-number"),
                        Map.entry("fareSource", "source <one>"),
                        Map.entry("peakSelected", ""),
                        Map.entry("offPeakSelected", "selected"),
                        Map.entry("fareTableReferenceSelected", ""),
                        Map.entry("fixedAmountOverrideSelected", "selected")
                ),
                Map.of(
                        "routePricingRows", "",
                        "candidateOptions", "<option selected>Candidate &amp; one</option>",
                        "fareScaleOptions", "<option selected>Scale one</option>",
                        "defects", ""
                )
        );

        assertTrue(html.contains("value=\"row &amp; one\""));
        assertTrue(html.contains("value=\"adult &amp; visitor\""));
        assertTrue(html.contains("value=\"1, &lt;2&gt;\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("value=\"source &lt;one&gt;\""));
        assertTrue(html.contains("<option value=\"OFF_PEAK\" selected>"));
        assertTrue(html.contains("<option value=\"FIXED_AMOUNT_OVERRIDE\" selected>"));
    }

    @Test
    void routeDescriptionTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-fare-data-draft-route-descriptions.html", Map.of(
                "csrf", "csrf-token",
                "message", "",
                "draftUrlPart", "draft-one",
                "displayName", "Draft <one>",
                "originalRouteId", "old & route",
                "routeId", "route <one>",
                "operatorCode", "op & one",
                "description", "Via <Central>",
                "displayPriority", "not-a-number",
                "defaultChecked", "checked"
        ), Map.of(
                "routeDescriptions", "",
                "defects", ""
        ));

        assertTrue(html.contains("value=\"old &amp; route\""));
        assertTrue(html.contains("value=\"route &lt;one&gt;\""));
        assertTrue(html.contains("value=\"op &amp; one\""));
        assertTrue(html.contains("value=\"Via &lt;Central&gt;\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("name=\"defaultRoute\" checked"));
    }

    @Test
    void routeCandidateTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-fare-data-draft-route-candidates.html", Map.ofEntries(
                Map.entry("csrf", "csrf-token"),
                Map.entry("message", ""),
                Map.entry("draftUrlPart", "draft-one"),
                Map.entry("displayName", "Draft <one>"),
                Map.entry("originalCandidateId", "old & candidate"),
                Map.entry("candidateId", "candidate <one>"),
                Map.entry("description", "Via <Central>"),
                Map.entry("zones", "1, <2>"),
                Map.entry("zoneSequence", "1, nope & 2"),
                Map.entry("lowZone", "not-a-number"),
                Map.entry("highZone", "-2"),
                Map.entry("tariffAttributes", "one & two"),
                Map.entry("pathSignature", "path:<one>"),
                Map.entry("defaultSelected", ""),
                Map.entry("alternativeSelected", "selected"),
                Map.entry("operatorTableSelected", ""),
                Map.entry("generatedSelected", ""),
                Map.entry("manualSelected", "selected")
        ), Map.of(
                "routeCandidates", "",
                "originStationOptions", "<option selected>Origin &amp; one</option>",
                "destinationStationOptions", "<option selected>Destination one</option>",
                "routeDescriptionOptions", "<option selected>Route one</option>",
                "fareScaleOptions", "<option selected>Scale one</option>",
                "initialEvidenceFields", "<label>Initial evidence station</label>",
                "defects", ""
        ));

        assertTrue(html.contains("value=\"old &amp; candidate\""));
        assertTrue(html.contains("value=\"candidate &lt;one&gt;\""));
        assertTrue(html.contains("value=\"Via &lt;Central&gt;\""));
        assertTrue(html.contains("value=\"1, &lt;2&gt;\""));
        assertTrue(html.contains("value=\"1, nope &amp; 2\""));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("value=\"path:&lt;one&gt;\""));
        assertTrue(html.contains("<option value=\"ALTERNATIVE\" selected>"));
        assertTrue(html.contains("<option value=\"MANUAL\" selected>"));
        assertTrue(html.contains("<label>Initial evidence station</label>"));
    }

    @Test
    void routeEvidenceTemplatePreservesRejectedSubmissionValues() {
        String html = new HtmlTemplateRenderer().renderWithTrustedHtml("admin-fare-data-draft-route-evidence.html", Map.ofEntries(
                Map.entry("csrf", "csrf-token"),
                Map.entry("draftUrlPart", "draft-one"),
                Map.entry("candidateUrlPart", "candidate-one"),
                Map.entry("candidateId", "candidate <one>"),
                Map.entry("candidateDescription", "Via <Central>"),
                Map.entry("routingType", "ALTERNATIVE"),
                Map.entry("groupHeading", "Create evidence group"),
                Map.entry("groupButtonLabel", "Create group"),
                Map.entry("groupIndex", "not-a-number"),
                Map.entry("groupId", "group & one"),
                Map.entry("requirementHeading", "Update evidence requirement"),
                Map.entry("requirementButtonLabel", "Save requirement"),
                Map.entry("originalRequirementGroupIndex", "bad group <index>"),
                Map.entry("originalRequirementIndex", "bad <index>"),
                Map.entry("osiChecked", "checked"),
                Map.entry("continuationEntryAsOsiChecked", ""),
                Map.entry("pinkReaderChecked", "checked"),
                Map.entry("requiredEvidenceChecked", "checked")
        ), Map.of(
                "evidenceGroups", "",
                "groupInitialRequirementFields", "<label>Initial station</label>",
                "requirementGroupOptions", "<option selected>Group &amp; one</option>",
                "requirementStationOptions", "<option selected>Station &lt;one&gt;</option>",
                "defects", ""
        ));

        assertTrue(html.contains("candidate &lt;one&gt; Route Evidence"));
        assertTrue(html.contains("Via &lt;Central&gt; / ALTERNATIVE"));
        assertTrue(html.contains("value=\"not-a-number\""));
        assertTrue(html.contains("value=\"group &amp; one\""));
        assertTrue(html.contains("value=\"bad group &lt;index&gt;\""));
        assertTrue(html.contains("value=\"bad &lt;index&gt;\""));
        assertTrue(html.contains("name=\"osi\" checked"));
        assertTrue(html.contains("name=\"pinkReader\" checked"));
    }

    @Test
    void rendersBundleImportRemovalsByIdentifier() throws Exception {
        String html = renderBundleChanges(List.of(new AdminBundleSectionChange(
                "Validation devices",
                0,
                1,
                2,
                1,
                List.of("gate-1", "gate <2>")
        )));

        assertTrue(html.contains("Validation devices"));
        assertTrue(html.contains("gate-1"));
        assertTrue(html.contains("gate &lt;2&gt;"));
        assertFalse(html.contains("gate <2>"));
    }

    @Test
    void rendersRouteCataloguePreviewMessage() throws Exception {
        String message = routeCataloguePreviewMessage(new FareDataRouteCatalogueSummary(
                "2026-01-01",
                java.time.LocalDate.parse("2026-01-01"),
                2,
                3,
                4,
                5,
                1,
                2,
                1,
                List.of("Review generated labels.")
        ));

        assertTrue(message.contains("Preview 2026-01-01"));
        assertTrue(message.contains("2 route descriptions"));
        assertTrue(message.contains("3 route candidates"));
        assertTrue(message.contains("Warnings: Review generated labels."));
    }

    @SuppressWarnings("unchecked")
    private static String renderGatelineLinkages(List<GatelineLinkage> linkages) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("gatelineLinkagesFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, linkages);
    }

    @SuppressWarnings("unchecked")
    private static String renderTravelcardProducts(List<TravelcardProductConfiguration> products) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminTravelcardProductsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, products);
    }

    @SuppressWarnings("unchecked")
    private static String renderConcessionClasses(List<ConcessionClassConfiguration> concessionClasses) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminConcessionClassesFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, concessionClasses);
    }

    @SuppressWarnings("unchecked")
    private static String renderValidationDevices(List<ValidationDeviceConfiguration> devices) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminValidationDevicesFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, devices);
    }

    @SuppressWarnings("unchecked")
    private static String renderCustomerAccounts(List<AdminCustomerAccountSummary> accounts) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminCustomerAccountsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, accounts);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataSnapshots(List<AdminFareDataSnapshotSummary> snapshots) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataSnapshotsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, snapshots);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataSnapshotOptions(
            List<AdminFareDataSnapshotSummary> snapshots,
            String selectedSnapshotId
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataSnapshotOptionsFragment", List.class, String.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, snapshots, selectedSnapshotId);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDrafts(List<AdminFareDataDraftSummary> drafts) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, drafts);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftStations(String draftId, List<AdminFareDataDraftStation> stations) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftStationsFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, stations);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftStationGroups(String draftId, List<AdminFareDataDraftStationGroup> groups) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftStationGroupsFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, groups);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftFareScales(String draftId, List<AdminFareDataDraftFareScale> fareScales) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftFareScalesFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, fareScales);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftFareScaleRules(
            String draftId,
            List<AdminFareDataDraftFareScaleRule> rules
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftFareScaleRulesFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, rules);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftFareTableEntries(
            String draftId,
            List<AdminFareDataDraftFareTableEntry> entries
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftFareTableEntriesFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, entries);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftStationPairFares(
            String draftId,
            List<AdminFareDataDraftStationPairFare> fares
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftStationPairFaresFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, fares);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftBusTramFares(
            String draftId,
            List<AdminFareDataDraftBusTramFare> fares
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftBusTramFaresFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, fares);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftPublicHolidays(
            String draftId,
            List<AdminFareDataDraftPublicHoliday> holidays
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftPublicHolidaysFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, holidays);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftCapLevels(
            String draftId,
            List<AdminFareDataDraftCapLevel> levels
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftCapLevelsFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, levels);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftCapIdentityOptions(
            List<AdminFareDataDraftCapIdentityOption> identities,
            String selectedIdentityId
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftCapIdentityOptionsFragment", List.class, String.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, identities, selectedIdentityId);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftNetworkNodes(
            String draftId,
            List<AdminFareDataDraftNetworkNode> nodes
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftNetworkNodesFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, nodes);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftOsiLinks(
            String draftId,
            List<AdminFareDataDraftOsiLink> links
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftOsiLinksFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, links);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static String renderFareDataDraftStationCharges(
            String draftId,
            List<AdminFareDataDraftStationCharge> charges,
            String editorName
    ) throws Exception {
        Class<?> editorClass = Class.forName(WebTicketingServlet.class.getName() + "$StationChargeEditor");
        Object editor = Enum.valueOf((Class<? extends Enum>) editorClass.asSubclass(Enum.class), editorName);
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftStationChargesFragment", String.class, List.class, editorClass
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, charges, editor);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftRoutePricing(
            String draftId,
            List<AdminFareDataDraftRoutePricing> rows
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftRoutePricingFragment", String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, rows);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftRouteDescriptions(
            String draftId,
            List<AdminFareDataDraftRouteDescription> routes
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftRouteDescriptionsFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, routes);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftRouteCandidates(
            String draftId,
            List<AdminFareDataDraftRouteCandidate> candidates
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminFareDataDraftRouteCandidatesFragment", String.class, List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, candidates);
    }

    @SuppressWarnings("unchecked")
    private static String renderFareDataDraftRouteEvidenceGroups(
            String draftId,
            String candidateId,
            List<AdminFareDataDraftRouteEvidenceGroup> groups
    ) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod(
                "adminFareDataDraftRouteEvidenceGroupsFragment", String.class, String.class, List.class
        );
        method.setAccessible(true);
        return (String) method.invoke(null, draftId, candidateId, groups);
    }

    @SuppressWarnings("unchecked")
    private static String renderBundleChanges(List<AdminBundleSectionChange> changes) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminBundleChangesFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, changes);
    }

    private static String routeCataloguePreviewMessage(FareDataRouteCatalogueSummary summary) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("routeCataloguePreviewMessage", FareDataRouteCatalogueSummary.class);
        method.setAccessible(true);
        return (String) method.invoke(null, summary);
    }

    @SuppressWarnings("unchecked")
    private static String renderAdminAccounts(List<AdminAccountSummary> accounts) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminAccountsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, accounts);
    }

    private static String renderAdminAccountStatusAction(AdminAccountSummary account) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminAccountStatusActionFragment", AdminAccountSummary.class);
        method.setAccessible(true);
        return (String) method.invoke(null, account);
    }

    @SuppressWarnings("unchecked")
    private static String renderDefects(List<AdminValidationMessage> messages) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("adminDefectsFragment", List.class);
        method.setAccessible(true);
        return (String) method.invoke(null, messages);
    }

    @SuppressWarnings("unchecked")
    private static String renderFailedFul(List<FulInstructionFailure> failures) throws Exception {
        Method method = WebTicketingServlet.class.getDeclaredMethod("failedFulFragment", List.class, boolean.class);
        method.setAccessible(true);
        return (String) method.invoke(null, failures, true);
    }
}
