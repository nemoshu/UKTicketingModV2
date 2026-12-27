package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;

public final class OysterResultCodeMapper {
    public static final int SUCCESS = 0;
    public static final int DOUBLE_ENTRY = 21;
    public static final int DOUBLE_EXIT = 22;
    public static final int CARD_DISABLED = 30;
    public static final int LOW_STORED_VALUE = 36;
    public static final int OYSTER_UNSUPPORTED = 75;
    public static final int CARD_COMMUNICATION_FAILURE = 94;

    private final Map<OysterResultKind, Integer> codes;

    public OysterResultCodeMapper() {
        this(Map.of());
    }

    OysterResultCodeMapper(Map<OysterResultKind, Integer> replacements) {
        var current = new EnumMap<OysterResultKind, Integer>(OysterResultKind.class);
        var used = new HashSet<Integer>();
        for (var kind : OysterResultKind.values()) {
            int code = replacements.getOrDefault(kind, kind.defaultCode);
            if (code < 0 || (code == 0) != (kind == OysterResultKind.SUCCESS) || !used.add(code)) {
                throw new IllegalArgumentException("invalid card result code");
            }
            current.put(kind, code);
        }
        codes = Map.copyOf(current);
    }

    int code(OysterResultKind kind) {
        return codes.get(kind);
    }

    public int map(OysterOutcome outcome) {
        return code(classify(outcome));
    }

    OysterResultKind classify(OysterOutcome outcome) {
        if (outcome == null) {
            return OysterResultKind.OYSTER_UNSUPPORTED;
        }
        return switch (outcome.category()) {
            case ACCEPTED -> OysterResultKind.SUCCESS;
            case INSUFFICIENT_BALANCE -> OysterResultKind.LOW_STORED_VALUE;
            case CARD_DISABLED -> OysterResultKind.CARD_DISABLED;
            case CARD_COMMUNICATION_FAILURE -> OysterResultKind.CARD_COMMUNICATION_FAILURE;
            case REPEATED_PRESENTATION -> OysterResultKind.DOUBLE_ENTRY;
            case UNSUPPORTED -> unsupportedKind(outcome.failureReason());
        };
    }

    static OysterResultKind unsupportedKind(OysterFailureReason reason) {
        return reason == OysterFailureReason.CARD_DISABLED
                ? OysterResultKind.CARD_DISABLED : OysterResultKind.OYSTER_UNSUPPORTED;
    }

    /** Lookup retained for callers with only a number. Live decisions supply their kind directly. */
    public Optional<String> displayText(int resultCode) {
        return codes.entrySet().stream()
                .filter(entry -> entry.getValue() == resultCode)
                .map(entry -> entry.getKey().busText)
                .findFirst();
    }
}
