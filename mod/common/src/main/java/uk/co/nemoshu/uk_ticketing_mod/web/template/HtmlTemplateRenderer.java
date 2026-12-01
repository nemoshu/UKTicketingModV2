package uk.co.nemoshu.uk_ticketing_mod.web.template;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class HtmlTemplateRenderer {
    private static final String TEMPLATE_ROOT = "/assets/uk-ticketing-mod/web/templates/";

    public String render(String templateName, Map<String, String> values) {
        String template = load(templateName);
        String rendered = template;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", escape(entry.getValue()));
        }
        return rendered;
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
