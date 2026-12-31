package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonReader;

import java.io.IOException;
import java.io.StringReader;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Ordinary lists accept commas and whitespace. Quote individual identifiers that need either literally. */
public final class AdminIdentifierList {
    private AdminIdentifierList() {
    }

    public static String format(List<String> ids) {
        return ids.stream().map(AdminIdentifierList::token).collect(Collectors.joining(", "));
    }

    /** Keep significant outer whitespace visible even where the browser collapses it. */
    public static String label(String id) {
        return id.equals(id.strip()) && !id.startsWith("\"") ? id : token(id);
    }

    public static String token(String id) {
        return id.chars().anyMatch(c -> separator(c) || c == '"' || c < 32)
                ? new JsonPrimitive(id).toString() : id;
    }

    private static boolean separator(int c) {
        return c == ',' || Character.isWhitespace(c);
    }

    public static List<String> parse(String text, String field, List<AdminValidationMessage> errors) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        var result = new TreeSet<String>();
        int i = 0;
        while (i < text.length()) {
            if (separator(text.charAt(i))) {
                i++;
                continue;
            }
            int start = i;
            if (text.charAt(i) != '"') {
                while (i < text.length() && !separator(text.charAt(i))) {
                    i++;
                }
                result.add(text.substring(start, i));
                continue;
            }

            // Read one quoted string only. A malformed quote must never save a partial list.
            i++;
            while (i < text.length() && text.charAt(i) != '"') {
                if (text.charAt(i) == '\\' && i + 1 < text.length()) {
                    i++;
                }
                i++;
            }
            if (i < text.length()) {
                i++;
            }
            try (var reader = new JsonReader(new StringReader(text.substring(start, i)))) {
                String value = reader.nextString();
                if (value.isBlank() || (i < text.length() && !separator(text.charAt(i)))) {
                    throw new IOException("Missing identifier or separator");
                }
                result.add(value);
            } catch (IOException | IllegalArgumentException exception) {
                errors.add(AdminValidationMessage.error(field,
                        "Check the quoted identifier. Separate entries with spaces or commas.", text));
                return List.of();
            }
        }
        return List.copyOf(result);
    }
}
