package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;

import java.time.Instant;
import java.util.Optional;

public record TapRecord(
        CardNumber cardNumber,
        DeviceId deviceId,
        Instant tappedAt,
        OutcomeCategory outcomeCategory,
        Optional<String> journeyChainId
) {
    public TapRecord(CardNumber cardNumber, DeviceId deviceId, Instant tappedAt, OutcomeCategory outcomeCategory) {
        this(cardNumber, deviceId, tappedAt, outcomeCategory, Optional.empty());
    }

    public TapRecord {
        if (cardNumber == null || deviceId == null || tappedAt == null || outcomeCategory == null) {
            throw new IllegalArgumentException("tap record fields must not be null");
        }
        journeyChainId = journeyChainId == null ? Optional.empty() : journeyChainId;
    }
}
