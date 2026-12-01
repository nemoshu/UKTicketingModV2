package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.web.template.HtmlTemplateRenderer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AdminFieldErrorIndex {
    private final List<AdminValidationMessage> messages;
    private final Map<String, String> controlIds;
    private final Map<String, List<AdminValidationMessage>> fieldMessages;

    public AdminFieldErrorIndex(List<AdminValidationMessage> messages, Map<String, String> controlIds) {
        this.messages = List.copyOf(messages == null ? List.of() : messages);
        this.controlIds = Map.copyOf(controlIds == null ? Map.of() : controlIds);
        this.controlIds.values().forEach(AdminFieldErrorIndex::requireControlId);
        Map<String, List<AdminValidationMessage>> indexed = new LinkedHashMap<>();
        for (AdminValidationMessage message : this.messages) {
            if (this.controlIds.containsKey(message.path())) {
                indexed.computeIfAbsent(message.path(), ignored -> new ArrayList<>()).add(message);
            }
        }
        Map<String, List<AdminValidationMessage>> copied = new LinkedHashMap<>();
        indexed.forEach((path, values) -> copied.put(path, List.copyOf(values)));
        this.fieldMessages = Map.copyOf(copied);
    }

    public static AdminFieldErrorIndex forFields(
            List<AdminValidationMessage> messages,
            String controlPrefix,
            String... paths
    ) {
        requireControlId(controlPrefix);
        Map<String, String> controlIds = new LinkedHashMap<>();
        for (String path : paths) {
            if (path == null || path.isBlank()) {
                throw new IllegalArgumentException("field path must not be blank");
            }
            controlIds.put(path, controlPrefix + "-" + kebabCase(path));
        }
        return new AdminFieldErrorIndex(messages, controlIds);
    }

    public String summaryFragment() {
        if (messages.isEmpty()) {
            return "";
        }
        StringBuilder html = new StringBuilder(
                "<div class=\"defect-list\" role=\"alert\" tabindex=\"-1\" data-error-summary>"
                        + "<strong>Submission not accepted</strong><ul>"
        );
        for (AdminValidationMessage message : messages) {
            html.append("<li>");
            String controlId = controlIds.get(message.path());
            if (controlId != null) {
                html.append("<a href=\"#")
                        .append(controlId)
                        .append("\">");
            }
            appendMessage(html, message);
            if (controlId != null) {
                html.append("</a>");
            }
            html.append("</li>");
        }
        return html.append("</ul></div>").toString();
    }

    public String attributesFor(String path) {
        return attributesFor(path, new String[0]);
    }

    public String attributesFor(String path, String... describedByIds) {
        List<String> descriptions = new ArrayList<>();
        if (describedByIds != null) {
            for (String describedById : describedByIds) {
                requireControlId(describedById);
                descriptions.add(describedById);
            }
        }
        boolean invalid = fieldMessages.containsKey(path);
        if (invalid) {
            descriptions.add(errorId(path));
        }
        if (!invalid && descriptions.isEmpty()) {
            return "";
        }
        return (invalid ? "aria-invalid=\"true\" " : "")
                + "aria-describedby=\"" + String.join(" ", descriptions) + "\"";
    }

    public String inlineFragmentFor(String path) {
        List<AdminValidationMessage> values = fieldMessages.get(path);
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder html = new StringBuilder("<span class=\"field-error\" id=\"")
                .append(errorId(path))
                .append("\">");
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                html.append("<br>");
            }
            html.append(HtmlTemplateRenderer.escape(values.get(index).message()));
        }
        return html.append("</span>").toString();
    }

    private String errorId(String path) {
        return "error-" + controlIds.get(path);
    }

    private static void appendMessage(StringBuilder html, AdminValidationMessage message) {
        html.append("<span class=\"muted\">")
                .append(HtmlTemplateRenderer.escape(message.path()))
                .append("</span>: ")
                .append(HtmlTemplateRenderer.escape(message.message()));
        message.submittedValue()
                .filter(value -> !value.isBlank())
                .ifPresent(value -> html.append(" Submitted: ")
                        .append(HtmlTemplateRenderer.escape(value)));
    }

    private static void requireControlId(String controlId) {
        if (controlId == null || !controlId.matches("[A-Za-z][A-Za-z0-9_.:-]*")) {
            throw new IllegalArgumentException("control id must be a stable HTML id");
        }
    }

    private static String kebabCase(String value) {
        return value.replaceAll("([a-z0-9])([A-Z])", "$1-$2").toLowerCase(java.util.Locale.ROOT);
    }
}
