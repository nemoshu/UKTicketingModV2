package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;

import java.util.Objects;
import java.util.Optional;

/** Records the decision and the label in use at the tap, independently of later configuration. */
public record TapRefusal(Cause cause, String deviceLabel) {
    public enum Cause {
        UNSUPPORTED_CARD,
        NO_APPLICABLE_FARE_DATA,
        INVALID_FARE_DATA,
        PROCESSING_FAILURE,
        INVALID_DEVICE_CONTEXT,
        REPEATED_ENTRY,
        REPEATED_EXIT,
        CARD_DISABLED,
        INSUFFICIENT_ENTRY_BALANCE,
        INSUFFICIENT_EXIT_BALANCE,
        NEGATIVE_BUS_TRAM_LOCKOUT,
        INSTRUCTION_REJECTED,
        CARD_COMMUNICATION_FAILURE,
        INSUFFICIENT_BALANCE,
        REPEATED_PRESENTATION
    }

    public TapRefusal {
        Objects.requireNonNull(cause, "refusal cause");
        deviceLabel = deviceLabel == null ? "" : deviceLabel.strip();
    }

    static Optional<TapRefusal> delegated(DeviceConfiguration device, OysterOutcome outcome) {
        if (outcome.category() == OutcomeCategory.ACCEPTED) {
            return Optional.empty();
        }
        Cause cause = switch (outcome.failureReason()) {
            case FARE_DATA_UNSUPPORTED -> Cause.NO_APPLICABLE_FARE_DATA;
            case INVALID_DEVICE_CONTEXT -> Cause.INVALID_DEVICE_CONTEXT;
            case CARD_DISABLED -> Cause.CARD_DISABLED;
            case INSUFFICIENT_ENTRY_BALANCE -> Cause.INSUFFICIENT_ENTRY_BALANCE;
            case INSUFFICIENT_EXIT_BALANCE -> Cause.INSUFFICIENT_EXIT_BALANCE;
            case NEGATIVE_BUS_TRAM_LOCKOUT -> Cause.NEGATIVE_BUS_TRAM_LOCKOUT;
            case FUL_REJECTED -> Cause.INSTRUCTION_REJECTED;
            case NONE -> switch (outcome.category()) {
                case CARD_DISABLED -> Cause.CARD_DISABLED;
                case CARD_COMMUNICATION_FAILURE -> Cause.CARD_COMMUNICATION_FAILURE;
                case INSUFFICIENT_BALANCE -> Cause.INSUFFICIENT_BALANCE;
                case REPEATED_PRESENTATION -> Cause.REPEATED_PRESENTATION;
                default -> Cause.PROCESSING_FAILURE;
            };
        };
        return Optional.of(new TapRefusal(cause, device.displayLabel()));
    }
}
