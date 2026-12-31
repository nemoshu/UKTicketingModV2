package uk.co.nemoshu.uk_ticketing_mod.web;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Web Routes section 1. The servlet container has already percent-decoded the request path. */
final class RouteSegments {
    private RouteSegments() {}

    static String part(String identifier) {
        if (identifier.startsWith("~") || identifier.contains("/") || identifier.equals(".") || identifier.equals("..")) {
            return encoded(identifier);
        }
        return URLEncoder.encode(identifier, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String encoded(String identifier) {
        return "~" + Base64.getUrlEncoder().withoutPadding().encodeToString(identifier.getBytes(StandardCharsets.UTF_8));
    }

    // Call only after the literal route and the boundaries of this one segment are known.
    static Optional<String> identifier(String part) {
        if (part.isBlank() || part.contains("/")) return Optional.empty();
        if (!part.startsWith("~")) return Optional.of(part);
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(part.substring(1));
            String value = new String(bytes, StandardCharsets.UTF_8);
            // Re-encoding rejects replacement of malformed UTF-8, padding and non-zero unused bits.
            return !value.isBlank() && encoded(value).equals(part) ? Optional.of(value) : Optional.empty();
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }

    static List<String> markers(String path) {
        if (!path.contains("/~")) return List.of();
        return Arrays.stream(path.split("/")).filter(part -> part.startsWith("~")).toList();
    }

    static boolean valid(String path) {
        return markers(path).stream().allMatch(part -> identifier(part).isPresent());
    }

    // All generated form actions use double quotes and absolute paths. Match individual forms,
    // as the actions in a page need not have the same identifiers as the request or each other.
    private static final Pattern FORM = Pattern.compile("<form\\b[^>]*?\\saction=\"(/[^\"?#]*)\"[^>]*>");

    static String bindForms(String html) {
        if (!html.contains("/~")) return html;
        return FORM.matcher(html).replaceAll(form -> {
            StringBuilder result = new StringBuilder(form.group());
            for (String part : markers(form.group(1))) {
                if (identifier(part).isEmpty()) throw new IllegalStateException("Invalid generated address");
                result.append("<input type=\"hidden\" name=\"_segment\" value=\"").append(part).append("\">");
            }
            return Matcher.quoteReplacement(result.toString());
        });
    }
}
