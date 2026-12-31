package uk.co.nemoshu.uk_ticketing_mod.core.fares;

/** Identifier fields in the in-memory applicabilityRules exchange. Unmarked candidates use legacy tokens. */
public final class CapRuleIdentifiers {
    public static final String ENCODING_KEY = "applicabilityRuleEncoding";
    public static final String ENCODING = "escaped-v1";

    private CapRuleIdentifiers() {
    }

    public static String encode(String identifier) {
        // Escape the escape character first so literal values such as "%2C" stay distinct.
        return identifier.replace("%", "%25")
                .replace("|", "%7C")
                .replace(";", "%3B")
                .replace(",", "%2C")
                .replace("*", "%2A");
    }
}
