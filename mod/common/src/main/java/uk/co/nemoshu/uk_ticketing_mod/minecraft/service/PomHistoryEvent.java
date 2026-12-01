package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public record PomHistoryEvent(
        UUID eventId,
        CardNumber cardNumber,
        Instant occurredAt,
        PomHistoryEventType eventType,
        Optional<DeviceId> deviceId,
        Optional<StationId> originStationId,
        Optional<StationId> destinationStationId,
        Optional<String> actionLabel,
        Optional<Money> charge,
        Optional<Money> resultingBalance,
        Optional<String> journeyChainId,
        boolean settledForContinuation,
        boolean routeDemonstration,
        Optional<String> routeDemonstrationKind
) {
    public PomHistoryEvent {
        if (eventId == null || cardNumber == null || occurredAt == null || eventType == null) {
            throw new IllegalArgumentException("POM history event requires id, card, time, and type");
        }
        deviceId = deviceId == null ? Optional.empty() : deviceId;
        originStationId = originStationId == null ? Optional.empty() : originStationId;
        destinationStationId = destinationStationId == null ? Optional.empty() : destinationStationId;
        if (eventType == PomHistoryEventType.POM_TOP_UP && originStationId.isEmpty()) {
            throw new IllegalArgumentException("POM top-up history requires its station");
        }
        actionLabel = actionLabel == null ? Optional.empty() : actionLabel;
        charge = charge == null ? Optional.empty() : charge;
        resultingBalance = resultingBalance == null ? Optional.empty() : resultingBalance;
        journeyChainId = journeyChainId == null ? Optional.empty() : journeyChainId;
        routeDemonstrationKind = routeDemonstrationKind == null ? Optional.empty() : routeDemonstrationKind;
    }

    public static PomHistoryEvent topUp(CardNumber cardNumber, Instant occurredAt, Money amount, StationId station) {
        return topUp(cardNumber, occurredAt, amount, Optional.empty(), station);
    }

    public static PomHistoryEvent topUp(
            CardNumber cardNumber,
            Instant occurredAt,
            Money amount,
            Optional<Money> resultingBalance,
            StationId station
    ) {
        return new PomHistoryEvent(
                UUID.randomUUID(),
                cardNumber,
                occurredAt,
                PomHistoryEventType.POM_TOP_UP,
                Optional.empty(),
                Optional.ofNullable(station),
                Optional.empty(),
                Optional.of("Pay As You Go"),
                Optional.of(amount),
                resultingBalance,
                Optional.empty(),
                false,
                false,
                Optional.empty()
        );
    }

    public static PomHistoryEvent refund(CardNumber cardNumber, Instant occurredAt, Money amount) {
        return refund(cardNumber, occurredAt, amount, Optional.empty());
    }

    public static PomHistoryEvent refund(
            CardNumber cardNumber,
            Instant occurredAt,
            Money amount,
            Optional<Money> resultingBalance
    ) {
        return new PomHistoryEvent(
                UUID.randomUUID(),
                cardNumber,
                occurredAt,
                PomHistoryEventType.POM_REFUND,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of("Pay As You Go"),
                Optional.of(Money.ofPence(-amount.pence())),
                resultingBalance,
                Optional.empty(),
                false,
                false,
                Optional.empty()
        );
    }
}
