package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public record BackOfficeHistoryItem(
        String itemId,
        Instant occurredAt,
        LocalDate railwayDate,
        String dateLabel,
        String timeDisplay,
        String action,
        String chargeDisplay,
        String balanceDisplay,
        List<BackOfficeHistoryDetail> details,
        Optional<Money> journeyCharge,
        boolean capReducedCharge,
        boolean travelcardExtensionCharged,
        List<Instant> interactionTimes
) {
    public BackOfficeHistoryItem(String itemId, Instant occurredAt, LocalDate railwayDate, String dateLabel,
            String timeDisplay, String action, String chargeDisplay, String balanceDisplay,
            List<BackOfficeHistoryDetail> details) {
        this(itemId, occurredAt, railwayDate, dateLabel, timeDisplay, action, chargeDisplay, balanceDisplay,
                details, Optional.empty(), false, false, List.of(occurredAt));
    }

    public BackOfficeHistoryItem {
        if (itemId == null || itemId.isBlank() || occurredAt == null || railwayDate == null) {
            throw new IllegalArgumentException("history item requires id, time, and railway date");
        }
        dateLabel = dateLabel == null ? "" : dateLabel;
        timeDisplay = timeDisplay == null ? "" : timeDisplay;
        action = action == null ? "" : action;
        chargeDisplay = chargeDisplay == null ? "" : chargeDisplay;
        balanceDisplay = balanceDisplay == null ? "" : balanceDisplay;
        details = details == null ? List.of() : List.copyOf(details);
        journeyCharge = journeyCharge == null ? Optional.empty() : journeyCharge;
        interactionTimes = interactionTimes == null ? List.of(occurredAt) : List.copyOf(interactionTimes);
    }

    public boolean framed() {
        return !details.isEmpty();
    }
}
