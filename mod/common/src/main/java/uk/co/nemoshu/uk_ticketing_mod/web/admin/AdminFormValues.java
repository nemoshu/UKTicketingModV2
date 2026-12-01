package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public record AdminFormValues(
        boolean submitted,
        Map<String, String> values,
        Set<String> checkedFields
) {
    public AdminFormValues {
        values = Map.copyOf(values == null ? Map.of() : values);
        checkedFields = Set.copyOf(checkedFields == null ? Set.of() : checkedFields);
    }

    public static AdminFormValues empty() {
        return new AdminFormValues(false, Map.of(), Set.of());
    }

    public static Builder submittedBuilder() {
        return new Builder(true);
    }

    public String value(String name) {
        return values.getOrDefault(name, "");
    }

    public String checkedAttribute(String name, boolean defaultChecked) {
        boolean checked = submitted ? checkedFields.contains(name) : defaultChecked;
        return checked ? "checked" : "";
    }

    public String selectedAttribute(String name, String candidate) {
        return value(name).equals(candidate) ? "selected" : "";
    }

    public static final class Builder {
        private final boolean submitted;
        private final Map<String, String> values = new LinkedHashMap<>();
        private final Set<String> checkedFields = new LinkedHashSet<>();

        private Builder(boolean submitted) {
            this.submitted = submitted;
        }

        public Builder value(String name, String value) {
            values.put(name, value == null ? "" : value);
            return this;
        }

        public Builder checked(String name, boolean checked) {
            if (checked) {
                checkedFields.add(name);
            }
            return this;
        }

        public AdminFormValues build() {
            return new AdminFormValues(submitted, values, checkedFields);
        }
    }
}
