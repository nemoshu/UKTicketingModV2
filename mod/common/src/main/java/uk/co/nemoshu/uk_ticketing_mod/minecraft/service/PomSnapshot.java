package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;

import java.util.List;
import java.util.Optional;
import java.time.LocalDate;

public record PomSnapshot(
        PomView view,
        Optional<String> message,
        boolean cardPresent,
        Optional<CardNumber> cardNumber,
        String balanceDisplay,
        List<String> currentTravelcards,
        String currentConcessionLabel,
        List<TravelcardProductOption> travelcardProductOptions,
        Optional<PaymentPreview> paymentPreview,
        List<ConcessionClassOption> concessionClassOptions,
        boolean administrator,
        List<PomHistoryRow> journeyHistoryRows
) {
    // Match the game string codec for configured names and the keys sent back on selection.
    public static final int CATALOGUE_TEXT_LIMIT = 32_767;

    public static int commandValueLimit(String action) {
        return switch (action) {
            case "preview_travelcard", "concession" -> CATALOGUE_TEXT_LIMIT;
            default -> 128;
        };
    }

    public PomSnapshot {
        if (view == null) {
            throw new IllegalArgumentException("POM view must not be null");
        }
        message = message == null ? Optional.empty() : message;
        cardNumber = cardNumber == null ? Optional.empty() : cardNumber;
        balanceDisplay = balanceDisplay == null ? "" : balanceDisplay;
        currentTravelcards = currentTravelcards == null ? List.of() : List.copyOf(currentTravelcards);
        currentConcessionLabel = currentConcessionLabel == null ? "" : currentConcessionLabel;
        travelcardProductOptions = travelcardProductOptions == null ? List.of() : List.copyOf(travelcardProductOptions);
        paymentPreview = paymentPreview == null ? Optional.empty() : paymentPreview;
        concessionClassOptions = concessionClassOptions == null ? List.of() : List.copyOf(concessionClassOptions);
        journeyHistoryRows = journeyHistoryRows == null ? List.of() : List.copyOf(journeyHistoryRows);
    }

    public PomSnapshot withView(PomView view) {
        return new PomSnapshot(
                view,
                message,
                cardPresent,
                cardNumber,
                balanceDisplay,
                currentTravelcards,
                currentConcessionLabel,
                travelcardProductOptions,
                paymentPreview,
                concessionClassOptions,
                administrator,
                journeyHistoryRows
        );
    }

    public PomSnapshot withMessage(String message) {
        return new PomSnapshot(
                view,
                Optional.ofNullable(message),
                cardPresent,
                cardNumber,
                balanceDisplay,
                currentTravelcards,
                currentConcessionLabel,
                travelcardProductOptions,
                paymentPreview,
                concessionClassOptions,
                administrator,
                journeyHistoryRows
        );
    }

    public PomSnapshot withJourneyHistory(List<PomHistoryRow> rows) {
        return new PomSnapshot(
                PomView.JOURNEY_HISTORY,
                message,
                cardPresent,
                cardNumber,
                balanceDisplay,
                currentTravelcards,
                currentConcessionLabel,
                travelcardProductOptions,
                paymentPreview,
                concessionClassOptions,
                administrator,
                rows
        );
    }

    public PomSnapshot withPaymentPreview(PaymentPreview preview) {
        return new PomSnapshot(PomView.TRAVELCARD_PAYMENT, message, cardPresent, cardNumber,
                balanceDisplay, currentTravelcards, currentConcessionLabel, travelcardProductOptions,
                Optional.of(preview), concessionClassOptions, administrator, journeyHistoryRows);
    }

    public record PaymentPreview(String productId, String label, long pricePence, List<Integer> zones,
                                 LocalDate validFrom, LocalDate validUntil) {
        public PaymentPreview {
            if (productId == null || productId.isBlank() || label == null || label.isBlank()
                    || pricePence < 0 || zones == null || zones.isEmpty()
                    || validFrom == null || validUntil == null || validUntil.isBefore(validFrom)) {
                throw new IllegalArgumentException("invalid Travelcard payment preview");
            }
            zones = List.copyOf(zones);
        }
    }

    public record TravelcardProductOption(String id, String label, String details) {
        public TravelcardProductOption {
            if (id == null || id.isBlank() || label == null || label.isBlank()) {
                throw new IllegalArgumentException("Travelcard product option requires id and label");
            }
            details = details == null ? "" : details;
        }
    }

    public record ConcessionClassOption(String id, String label, String details) {
        public ConcessionClassOption {
            if (id == null || id.isBlank() || label == null || label.isBlank()) {
                throw new IllegalArgumentException("concession class option requires id and label");
            }
            details = details == null ? "" : details;
        }
    }
}
