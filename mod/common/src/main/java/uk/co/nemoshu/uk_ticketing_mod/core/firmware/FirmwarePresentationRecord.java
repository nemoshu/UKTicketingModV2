package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;

import java.time.Instant;
import java.util.Optional;

public record FirmwarePresentationRecord(
        CardNumber cardNumber,
        DeviceId deviceId,
        DeviceClass deviceClass,
        Optional<StationId> stationId,
        Optional<BusJourneyContext> busJourneyContext,
        Instant interactionTime,
        int resultCode,
        Optional<OysterTapAction> oysterTapAction,
        FirmwareAction firmwareAction,
        boolean tapRecordProduced
) {
    public FirmwarePresentationRecord {
        if (cardNumber == null || deviceId == null || deviceClass == null || interactionTime == null || firmwareAction == null) {
            throw new IllegalArgumentException("firmware presentation record required fields must not be null");
        }
        if (resultCode < 0) {
            throw new IllegalArgumentException("result code must be non-negative");
        }
        stationId = stationId == null ? Optional.empty() : stationId;
        busJourneyContext = busJourneyContext == null ? Optional.empty() : busJourneyContext;
        oysterTapAction = oysterTapAction == null ? Optional.empty() : oysterTapAction;
    }
}
