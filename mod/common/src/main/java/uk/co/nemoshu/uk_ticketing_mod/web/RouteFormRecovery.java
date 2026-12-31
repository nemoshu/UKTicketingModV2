package uk.co.nemoshu.uk_ticketing_mod.web;

import jakarta.servlet.http.HttpServletRequest;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminIdentifierList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer.escape;

/** A pre-upgrade form may refer to an entirely different record. Never replay its confirmation. */
final class RouteFormRecovery {
    private RouteFormRecovery() {}

    static final String WARNING = "Nothing was changed. This form may use an earlier address. "
            + "Check the record the address now names before continuing.";

    static String targets(String path) {
        List<String> names = new ArrayList<>();
        for (String part : path.substring(1).split("/")) {
            String name = part.startsWith("~") ? RouteSegments.identifier(part).orElseThrow() : part;
            names.add(AdminIdentifierList.token(name));
        }
        return String.join(" → ", names);
    }

    private static final Set<String> CHECKBOXES = Set.of(
            "collapseEquivalentFareCandidates", "continuationEntryAsOsi", "defaultRoute", "directional",
            "enabled", "groupContinuationEntryAsOsi", "groupOsi", "groupPinkCountsForHigherFare",
            "groupPinkReader", "inService", "osi", "pinkReader", "requireObservableEvidenceForAlternativeFare",
            "requiredEvidence", "requiresTap", "routeDemonstrationEligible", "useHighestReasonableRouteChunkCount",
            "zonal", "zonesOneToNineUseZonalChunks");

    static String controls(HttpServletRequest request, String path, String csrf) {
        // Return to the actual confirmation page for a new decision. A reset requires a fresh
        // credential on the account page, never a copy of the password in an error response.
        String action = actionPath(path);
        if (path.endsWith("/credentials")) {
            return link(action.substring(0, action.lastIndexOf('/')), "Review the account");
        }
        if (path.endsWith("/delete") || path.endsWith("/disable") || path.endsWith("/enable")
                || path.endsWith("/withdraw")
                || (path.endsWith("/network-links") && request.getParameter("delete") != null)
                || (path.endsWith("/cap-identities") && (request.getParameter("deleteRule") != null
                    || request.getParameter("deleteIdentity") != null))) {
            return link(action, "Review the current record and decide again");
        }
        String review = action;
        if (path.startsWith("/admin/gateline-linkages/")) {
            review += "/edit";
        } else if (path.startsWith("/admin/cards/") || path.startsWith("/customer/cards/")) {
            review = action.substring(0, action.lastIndexOf('/'));
        } else if (path.startsWith("/admin/fare-data/drafts/")) {
            review = action.substring(0, action.indexOf('/', "/admin/fare-data/drafts/".length()));
        }
        StringBuilder html = new StringBuilder(link(review, "Check the current record"))
                .append("<form class=\"form\" method=\"post\" action=\"")
                .append(escape(action)).append("\"><input type=\"hidden\" name=\"_csrf\" value=\"")
                .append(escape(csrf)).append("\">");
        for (Map.Entry<String, String[]> field : request.getParameterMap().entrySet()) {
            String key = field.getKey();
            if (key.startsWith("_") || Set.of("password", "passwordConfirmation", "confirm", "confirmed").contains(key)) {
                continue;
            }
            for (String value : field.getValue()) {
                String label = key.replaceAll("([a-z])([A-Z])", "$1 $2");
                if (CHECKBOXES.contains(key)) {
                    html.append("<label><input type=\"checkbox\" name=\"").append(escape(key))
                            .append("\" value=\"").append(escape(value)).append("\" checked> ")
                            .append(escape(label)).append("</label>");
                    continue;
                }
                html.append("<label>").append(escape(label)).append("<textarea name=\"")
                        .append(escape(key)).append("\">\n").append(escape(value)).append("</textarea></label>");
            }
        }
        return html.append("<button type=\"submit\">Submit to the record shown above</button></form>").toString();
    }

    private static String actionPath(String path) {
        StringBuilder result = new StringBuilder();
        for (String part : path.substring(1).split("/", -1)) {
            result.append('/').append(part.startsWith("~") ? part : RouteSegments.part(part));
        }
        return result.toString();
    }

    private static String link(String destination, String label) {
        return "<p><a href=\"" + escape(destination) + "\">" + label + "</a></p>";
    }
}
