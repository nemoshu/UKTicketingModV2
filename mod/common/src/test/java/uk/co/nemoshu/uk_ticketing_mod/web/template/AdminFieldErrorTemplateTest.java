package uk.co.nemoshu.uk_ticketing_mod.web.template;

import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFieldErrorIndex;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminFieldErrorTemplateTest {
    private final HtmlTemplateRenderer templates = new HtmlTemplateRenderer();

    @Test
    void pilotFormsExposeStableIdsInlineErrorsAndFocusHook() {
        String devices = templates.raw("admin-devices.html");
        String groups = templates.raw("admin-fare-data-draft-station-groups.html");
        String fares = templates.raw("admin-fare-data-draft-fare-table.html");

        assertTrue(devices.contains("id=\"device-configuration-number\""));
        assertTrue(devices.contains("{{configurationNumberAttributes}}"));
        assertTrue(devices.contains("{{configurationNumberError}}"));
        assertTrue(devices.contains("/static/admin-form-errors.js"));
        assertTrue(groups.contains("id=\"station-group-station-ids\""));
        assertTrue(groups.contains("{{stationIdsAttributes}}"));
        assertTrue(groups.contains("{{stationIdsError}}"));
        assertTrue(groups.contains("/static/admin-form-errors.js"));
        assertTrue(fares.contains("id=\"fare-table-amount-pounds\""));
        assertTrue(fares.contains("{{amountPoundsAttributes}}"));
        assertTrue(fares.contains("{{amountPoundsError}}"));
        assertTrue(fares.contains("{{zoneCheckboxes}}"));
        assertTrue(fares.contains("name=\"discountMode\""));
        assertTrue(fares.contains("/static/admin-fare-table.js"));
        assertTrue(fares.contains("/static/admin-form-errors.js"));
        assertTrue(resource("admin-form-errors.js").contains(
                "document.querySelector(\"[data-error-summary]\")?.focus()"
        ));
    }

    @Test
    void rejectedRenderPreservesEscapedValueAndLinksSummaryToInlineError() {
        AdminFieldErrorIndex errors = new AdminFieldErrorIndex(
                List.of(AdminValidationMessage.error("stationIds", "Unknown station <id>", "A & B")),
                Map.of("stationIds", "station-group-station-ids")
        );
        String html = templates.renderWithTrustedHtml(
                "admin-fare-data-draft-station-groups.html",
                Map.of(
                        "csrf", "token",
                        "draftUrlPart", "draft",
                        "displayName", "Draft",
                        "message", "",
                        "groupId", "group",
                        "purpose", "purpose",
                        "stationIds", "A & B"
                ),
                Map.of(
                        "defects", errors.summaryFragment(),
                        "groups", "",
                        "stationOptions", "",
                        "groupIdAttributes", "",
                        "groupIdError", "",
                        "purposeAttributes", "",
                        "purposeError", "",
                        "stationIdsAttributes", errors.attributesFor("stationIds"),
                        "stationIdsError", errors.inlineFragmentFor("stationIds")
                )
        );

        assertTrue(html.contains("value=\"A &amp; B\""));
        assertTrue(html.contains("href=\"#station-group-station-ids\""));
        assertTrue(html.contains("aria-invalid=\"true\""));
        assertTrue(html.contains("aria-describedby=\"error-station-group-station-ids\""));
        assertTrue(html.contains("id=\"error-station-group-station-ids\""));
        assertTrue(html.contains("Unknown station &lt;id&gt;"));
        assertFalse(html.contains("Unknown station <id>"));
    }

    @Test
    void deviceDisclosureUsesServerMarkersWithoutClearingEnteredValues() {
        String devices = templates.raw("admin-devices.html");
        String script = resource("validation-device-fields.js");

        assertTrue(devices.contains("id=\"device-form\""));
        assertTrue(devices.contains("id=\"device-mode\""));
        assertTrue(devices.contains("{{stationApplicability}}"));
        assertTrue(devices.contains("{{busApplicability}}"));
        assertTrue(devices.contains("/static/validation-device-fields.js"));
        assertTrue(script.contains("wrapper.hidden = !applicable"));
        assertTrue(script.contains("control.disabled = !applicable"));
        assertFalse(script.contains("control.value = \"\""));
    }

    @Test
    void liveCatalogueFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-travelcards.html", "travelcard-validity-days",
                "admin-concessions.html", "concession-discount-entitlement",
                "admin-bus-routes.html", "bus-route-route-id",
                "admin-tram-stops.html", "tram-stop-stop-id"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    @Test
    void administratorControlFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-account-new.html", "admin-account-new-username",
                "admin-account.html", "admin-account-password",
                "admin-configuration-import.html", "configuration-import-bundle-json",
                "admin-fare-data.html", "fare-data-draft-base-snapshot-id",
                "admin-fare-data-draft.html", "fare-data-publish-valid-from"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    @Test
    void stationAndNetworkFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-fare-data-draft-stations.html", "draft-station-zones",
                "admin-fare-data-draft-network-nodes.html", "network-node-station-id",
                "admin-fare-data-draft-osi-links.html", "osi-link-demonstrates-station-ids"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    @Test
    void journeyTimeAndRoutePolicyFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-fare-data-draft-mjt-overrides.html", "mjt-override-duration-seconds",
                "admin-fare-data-draft-mjt-extra-chunks.html", "mjt-extra-chunks",
                "admin-fare-data-draft-mjt-policy.html", "mjt-policy-minimum-allowance-seconds",
                "admin-fare-data-draft-route-generation-policy.html", "route-policy-max-osi-links"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    @Test
    void fareCapAndCalendarFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-fare-data-draft-station-charges.html", "station-charge-charge-pence",
                "admin-fare-data-draft-station-pair-fares.html", "station-pair-fare-amount-pence",
                "admin-fare-data-draft-cap-levels.html", "cap-level-cap-identity-id",
                "admin-fare-data-draft-public-holidays.html", "public-holiday-date"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    @Test
    void routeAndSurfaceFareFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-fare-data-draft-route-descriptions.html", "route-description-route-id",
                "admin-fare-data-draft-route-pricing.html", "route-pricing-candidate-id",
                "admin-fare-data-draft-surface-fares.html", "surface-fare-hopper-window-seconds"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    @Test
    void capIdentityFormAdoptsTheSharedFieldErrorContract() {
        String html = templates.raw("admin-fare-data-draft-cap-identities.html");

        assertTrue(html.contains("id=\"cap-identity-eligible-journeys\""));
        assertTrue(html.contains("{{eligibleJourneysAttributes}}"));
        assertTrue(html.contains("{{eligibleJourneysError}}"));
        assertTrue(html.contains("{{defects}}"));
        assertTrue(html.contains("/static/admin-form-errors.js"));
    }

    @Test
    void fareScaleFormsExposeDistinctControlsForTheSharedFareScalePath() {
        String html = templates.raw("admin-fare-data-draft-fare-scales.html");

        assertTrue(html.contains("id=\"fare-scale-fare-scale-id\""));
        assertTrue(html.contains("{{fareScaleIdAttributes}}"));
        assertTrue(html.contains("id=\"fare-scale-rule-fare-scale-id\""));
        assertTrue(html.contains("{{ruleFareScaleIdAttributes}}"));
        assertTrue(html.contains("/static/admin-form-errors.js"));
    }

    @Test
    void networkLinkFormsExposeDistinctControlsForSharedValidationPaths() {
        String html = templates.raw("admin-fare-data-draft-network-links.html");

        assertTrue(html.contains("id=\"network-service-edge-id\""));
        assertTrue(html.contains("{{serviceEdgeIdAttributes}}"));
        assertTrue(html.contains("id=\"network-transfer-edge-id\""));
        assertTrue(html.contains("{{transferEdgeIdAttributes}}"));
        assertTrue(html.contains("id=\"network-pink-station-id\""));
        assertTrue(html.contains("{{pinkStationIdAttributes}}"));
        assertTrue(html.contains("/static/admin-form-errors.js"));
    }

    @Test
    void remainingCompositeFormsAdoptTheSharedFieldErrorContract() {
        Map<String, String> expectedIds = Map.of(
                "admin-fare-data-draft-route-candidates.html", "route-candidate-candidate-id",
                "admin-fare-data-draft-route-evidence.html", "route-evidence-requirement-methods",
                "admin-gateline-linkages.html", "gateline-settings-absorption-window-seconds"
        );

        expectedIds.forEach((template, controlId) -> {
            String html = templates.raw(template);
            assertTrue(html.contains("id=\"" + controlId + "\""), template);
            assertTrue(html.contains("{{defects}}"), template);
            assertTrue(html.contains("/static/admin-form-errors.js"), template);
            assertFalse(html.contains("required{{"), template);
        });
    }

    private static String resource(String name) {
        String path = "/assets/uk-ticketing-mod/web/static/" + name;
        try (InputStream stream = AdminFieldErrorTemplateTest.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new AssertionError("Missing resource " + path);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (java.io.IOException exception) {
            throw new AssertionError(exception);
        }
    }

    @Test
    void shortNameFieldHasLengthLimitEscapingAndLinkedValidationErrors() {
        var errors = AdminFieldErrorIndex.forFields(
                List.of(AdminValidationMessage.error("pomShortName", "At most 15 characters.", "<short> & name")),
                "draft-station", "pomShortName");
        String html = templates.renderWithTrustedHtml("admin-fare-data-draft-stations.html",
                Map.of("pomShortName", "<short> & name"),
                Map.of("pomShortNameAttributes", errors.attributesFor("pomShortName"),
                        "pomShortNameError", errors.inlineFragmentFor("pomShortName"), "defects", errors.summaryFragment()));
        assertTrue(html.contains("name=\"pomShortName\" maxlength=\"15\""));
        assertTrue(html.contains("value=\"&lt;short&gt; &amp; name\""));
        assertTrue(html.contains("href=\"#draft-station-pom-short-name\""));
        assertTrue(html.contains("aria-invalid=\"true\""));
        assertTrue(html.contains("id=\"error-draft-station-pom-short-name\""));
    }
}
