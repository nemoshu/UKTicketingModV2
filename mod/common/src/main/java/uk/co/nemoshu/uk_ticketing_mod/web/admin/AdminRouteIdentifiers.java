package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataIdentifierLimits;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;

/** New input only. Existing worlds must still load, list and export their original identifiers. */
public final class AdminRouteIdentifiers {
    private static final int DEVICE_LIMIT = 32_767;
    private AdminRouteIdentifiers() {}

    private static String problem(String field, String label, String value) {
        if ("configurationNumber".equals(field)) {
            return value.length() > DEVICE_LIMIT ? label + " must be at most 32,767 characters." : null;
        }
        return FareDataIdentifierLimits.problem(field, label, value);
    }

    public static String checked(String field, String label, String value) {
        if (value != null) {
            String error = problem(field, label, value);
            if (error != null) {
                throw new IllegalArgumentException(error);
            }
        }
        return value;
    }

    public static void checkForm(AdminFormValues form, List<AdminValidationMessage> messages, String... fields) {
        for (String field : fields) {
            String value = form.value(field);
            String error = problem(field, "configurationNumber".equals(field) ? "Configuration number" : "Identifier", value);
            if (error != null) {
                messages.add(AdminValidationMessage.error(field, error, value));
            }
        }
    }

    public static void checkRow(JsonObject row, String path, List<AdminValidationMessage> messages, String... fields) {
        for (String field : fields) {
            JsonElement value = row.get(field);
            if (value != null && value.isJsonPrimitive()) {
                String error = problem(field, path + "." + field, value.getAsString());
                if (error != null) {
                    messages.add(AdminValidationMessage.error(path + "." + field, error));
                }
            }
        }
    }

    public static void checkSnapshot(JsonObject snapshot, String path, List<AdminValidationMessage> messages) {
        FareDataIdentifierLimits.check(snapshot, path,
                (field, error) -> messages.add(AdminValidationMessage.error(field, error)));
    }
}
