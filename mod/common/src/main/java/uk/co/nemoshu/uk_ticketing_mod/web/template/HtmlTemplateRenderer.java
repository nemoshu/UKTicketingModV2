package uk.co.nemoshu.uk_ticketing_mod.web.template;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HtmlTemplateRenderer {
    private static final String TEMPLATE_ROOT = "/assets/uk-ticketing-mod/web/templates/";

    private static final Pattern TYPED_INPUT = Pattern.compile(
            "<input\\b[^>]*? type=\"(number|date)\"[^>]*? value=\"\\{\\{(\\w+)}}\""
    );
    private static final Pattern HTML_NUMBER = Pattern.compile("-?(?:[0-9]+|[0-9]*\\.[0-9]+)(?:[eE][+-]?[0-9]+)?");

    public String render(String templateName, Map<String, String> values) {
        String template = load(templateName);
        String rendered = templateName.startsWith("admin-") ? preserveInvalidInputs(template, values) : template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", escape(entry.getValue()));
        }
        return rendered;
    }

    // Browsers clear malformed values from date and number controls. Only examine trusted
    // template markup, before inserting any submitted text or generated fragments.
    private static String preserveInvalidInputs(String template, Map<String, String> values) {
        return TYPED_INPUT.matcher(template).replaceAll(match -> {
            String value = values.get(match.group(2));
            String input = match.group();
            if (value != null && !value.isEmpty() && !displayable(match.group(1), value)) {
                input = input.replaceAll(" (?:min|max|step)=\"[^\"]*\"", "")
                        .replace("type=\"" + match.group(1) + "\"", "type=\"text\"");
            }
            return Matcher.quoteReplacement(input);
        });
    }

    private static boolean displayable(String type, String value) {
        if ("number".equals(type)) {
            return HTML_NUMBER.matcher(value).matches() && Double.isFinite(Double.parseDouble(value));
        }
        try {
            return LocalDate.parse(value).getYear() > 0;
        } catch (DateTimeParseException invalid) {
            return false;
        }
    }

    public String renderWithTrustedHtml(
            String templateName,
            Map<String, String> values,
            Map<String, String> trustedHtmlValues
    ) {
        String rendered = render(templateName, values);
        for (Map.Entry<String, String> entry : trustedHtmlValues.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", entry.getValue() == null ? "" : entry.getValue());
        }
        return rendered;
    }

    public String raw(String templateName) {
        return load(templateName);
    }

    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#x27;");
    }

    private String load(String templateName) {
        String path = TEMPLATE_ROOT + templateName;
        try (InputStream stream = HtmlTemplateRenderer.class.getResourceAsStream(path)) {
            if (stream == null) {
                throw new IllegalArgumentException("template not found: " + templateName);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to load template " + templateName, exception);
        }
    }
}
