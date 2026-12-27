package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TapRefusal;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryPeriod;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryView;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** Keep refusals separate from passenger history, linked journeys and daily charges. */
public record AdminCardHistory(BackOfficeHistoryView journeys, List<Refusal> refusals) {
    public AdminCardHistory {
        refusals = List.copyOf(refusals);
    }

    public record Refusal(Instant time, String device, int code, String reason) {}

    public static List<Refusal> refusalsIn(List<FirmwareTapRecord> records, BackOfficeHistoryPeriod period) {
        return records.stream()
                .filter(tap -> tap.resultCode() != 0)
                .filter(tap -> !tap.interactionTime().isBefore(period.startInclusive())
                        && tap.interactionTime().isBefore(period.endExclusive()))
                .sorted(Comparator.comparing(FirmwareTapRecord::interactionTime).reversed())
                .map(tap -> new Refusal(tap.interactionTime(), device(tap), tap.resultCode(),
                        tap.refusal().map(detail -> reason(detail.cause())).orElse("Unknown")))
                .toList();
    }

    private static String device(FirmwareTapRecord tap) {
        String id = tap.deviceId().value();
        return tap.refusal().map(TapRefusal::deviceLabel)
                .filter(label -> !label.isBlank() && !label.equals(id) && !label.equals(tap.deviceClass().name()))
                .map(label -> label + " (" + id + ")")
                .orElse(id);
    }

    private static String reason(TapRefusal.Cause cause) {
        return switch (cause) {
            case UNSUPPORTED_CARD -> "Device does not support this card";
            case NO_APPLICABLE_FARE_DATA -> "No applicable fare data";
            case INVALID_FARE_DATA -> "Fare data failed validation";
            case PROCESSING_FAILURE -> "Processing failed";
            case INVALID_DEVICE_CONTEXT -> "Invalid device settings";
            case REPEATED_ENTRY -> "Repeated entry";
            case REPEATED_EXIT -> "Repeated exit";
            case CARD_DISABLED -> "Card disabled";
            case INSUFFICIENT_ENTRY_BALANCE -> "Insufficient balance for entry";
            case INSUFFICIENT_EXIT_BALANCE -> "Insufficient balance for exit";
            case NEGATIVE_BUS_TRAM_LOCKOUT -> "Outstanding bus or tram debt";
            case INSTRUCTION_REJECTED -> "Card instruction rejected";
            case CARD_COMMUNICATION_FAILURE -> "Card communication failed";
            case INSUFFICIENT_BALANCE -> "Insufficient balance";
            case REPEATED_PRESENTATION -> "Card already used";
        };
    }
}
