package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;

import java.util.Optional;

public final class OysterResultCodeMapper {
    public static final int SUCCESS = 0;
    public static final int DOUBLE_ENTRY = 21;
    public static final int DOUBLE_EXIT = 22;
    public static final int CARD_DISABLED = 30;
    public static final int LOW_STORED_VALUE = 36;
    public static final int OYSTER_UNSUPPORTED = 75;
    public static final int CARD_COMMUNICATION_FAILURE = 94;

    public int map(OysterOutcome outcome) {
        if (outcome == null) {
            return OYSTER_UNSUPPORTED;
        }
        return switch (outcome.category()) {
            case ACCEPTED -> SUCCESS;
            case INSUFFICIENT_BALANCE -> LOW_STORED_VALUE;
            case CARD_DISABLED -> CARD_DISABLED;
            case CARD_COMMUNICATION_FAILURE -> CARD_COMMUNICATION_FAILURE;
            case REPEATED_PRESENTATION -> DOUBLE_ENTRY;
            case UNSUPPORTED -> unsupportedCode(outcome.failureReason());
        };
    }

    public Optional<String> displayText(int resultCode) {
        return switch (resultCode) {
            case SUCCESS -> Optional.of("OK");
            case DOUBLE_ENTRY -> Optional.of("DOUBLE ENTRY");
            case DOUBLE_EXIT -> Optional.of("DOUBLE EXIT");
            case CARD_DISABLED -> Optional.of("CARD DIS");
            case LOW_STORED_VALUE -> Optional.of("LOW SV");
            case OYSTER_UNSUPPORTED -> Optional.of("CARD UNSUP");
            case CARD_COMMUNICATION_FAILURE -> Optional.of("CARD COMMS");
            default -> Optional.empty();
        };
    }

    private static int unsupportedCode(OysterFailureReason failureReason) {
        return failureReason == OysterFailureReason.CARD_DISABLED ? CARD_DISABLED : OYSTER_UNSUPPORTED;
    }
}
