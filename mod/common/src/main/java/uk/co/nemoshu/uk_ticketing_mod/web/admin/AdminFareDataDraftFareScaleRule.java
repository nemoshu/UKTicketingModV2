package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminFareDataDraftFareScaleRule(
        String ruleId,
        String fareScaleId,
        int priority,
        List<String> requiredAnyAttributes,
        List<String> requiredAllAttributes,
        List<String> permittedAttributes
) {
    public AdminFareDataDraftFareScaleRule {
        if (ruleId == null || ruleId.isBlank() || fareScaleId == null || fareScaleId.isBlank()
                || requiredAnyAttributes == null || requiredAllAttributes == null || permittedAttributes == null) {
            throw new IllegalArgumentException("draft fare scale rule fields must not be null or blank");
        }
        ruleId = ruleId.trim();
        fareScaleId = fareScaleId.trim();
        requiredAnyAttributes = normalise(requiredAnyAttributes);
        requiredAllAttributes = normalise(requiredAllAttributes);
        permittedAttributes = normalise(permittedAttributes);
    }

    public String requiredAnyAttributesText() {
        return AdminIdentifierList.format(requiredAnyAttributes);
    }

    public String requiredAllAttributesText() {
        return AdminIdentifierList.format(requiredAllAttributes);
    }

    public String permittedAttributesText() {
        return AdminIdentifierList.format(permittedAttributes);
    }

    private static List<String> normalise(List<String> values) {
        return values.stream()
                .filter(value -> !value.isBlank())
                .distinct()
                .sorted()
                .toList();
    }
}
