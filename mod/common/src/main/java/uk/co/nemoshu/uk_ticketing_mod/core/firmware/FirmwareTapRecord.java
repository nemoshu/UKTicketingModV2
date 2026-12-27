package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.ReversalDetail;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record FirmwareTapRecord(
        Optional<CardNumber> cardNumber,
        DeviceId deviceId,
        DeviceClass deviceClass,
        Instant interactionTime,
        int resultCode,
        OutcomeCategory outcomeCategory,
        Optional<OysterTapAction> oysterTapAction,
        Optional<StationId> stationId,
        Optional<BusJourneyContext> busJourneyContext,
        List<BalanceMovement> balanceMovements,
        Optional<Money> resultingBalance,
        Optional<UUID> cardStateVersionHint,
        FirmwareTapRecordSource source,
        Optional<String> journeyChainId,
        List<ReversalDetail> reversalDetails,
        Optional<UUID> transactionId,
        List<JourneyFareAssessment> fareAssessments,
        Optional<TapRefusal> refusal
) {
    public FirmwareTapRecord(
            Optional<CardNumber> cardNumber,
            DeviceId deviceId,
            DeviceClass deviceClass,
            Instant interactionTime,
            int resultCode,
            OutcomeCategory outcomeCategory,
            Optional<OysterTapAction> oysterTapAction,
            Optional<StationId> stationId,
            Optional<BusJourneyContext> busJourneyContext,
            List<BalanceMovement> balanceMovements,
            Optional<Money> resultingBalance,
            Optional<UUID> cardStateVersionHint,
            FirmwareTapRecordSource source,
            Optional<String> journeyChainId,
            List<ReversalDetail> reversalDetails,
            Optional<UUID> transactionId,
            List<JourneyFareAssessment> fareAssessments
    ) {
        this(cardNumber, deviceId, deviceClass, interactionTime, resultCode, outcomeCategory,
                oysterTapAction, stationId, busJourneyContext, balanceMovements, resultingBalance,
                cardStateVersionHint, source, journeyChainId, reversalDetails, transactionId, fareAssessments,
                Optional.empty());
    }

    public FirmwareTapRecord(
            Optional<CardNumber> cardNumber,
            DeviceId deviceId,
            DeviceClass deviceClass,
            Instant interactionTime,
            int resultCode,
            OutcomeCategory outcomeCategory,
            Optional<OysterTapAction> oysterTapAction,
            Optional<StationId> stationId,
            Optional<BusJourneyContext> busJourneyContext,
            List<BalanceMovement> balanceMovements,
            Optional<Money> resultingBalance,
            Optional<UUID> cardStateVersionHint,
            FirmwareTapRecordSource source,
            Optional<String> journeyChainId,
            List<ReversalDetail> reversalDetails
    ) {
        this(cardNumber, deviceId, deviceClass, interactionTime, resultCode, outcomeCategory,
                oysterTapAction, stationId, busJourneyContext, balanceMovements, resultingBalance,
                cardStateVersionHint, source, journeyChainId, reversalDetails, Optional.empty(), List.of());
    }

    public FirmwareTapRecord(
            Optional<CardNumber> cardNumber,
            DeviceId deviceId,
            DeviceClass deviceClass,
            Instant interactionTime,
            int resultCode,
            OutcomeCategory outcomeCategory,
            Optional<OysterTapAction> oysterTapAction,
            Optional<StationId> stationId,
            Optional<BusJourneyContext> busJourneyContext,
            List<BalanceMovement> balanceMovements,
            Optional<Money> resultingBalance,
            Optional<UUID> cardStateVersionHint,
            FirmwareTapRecordSource source
    ) {
        this(
                cardNumber,
                deviceId,
                deviceClass,
                interactionTime,
                resultCode,
                outcomeCategory,
                oysterTapAction,
                stationId,
                busJourneyContext,
                balanceMovements,
                resultingBalance,
                cardStateVersionHint,
                source,
                Optional.empty(),
                List.of()
        );
    }

    public FirmwareTapRecord {
        if (deviceId == null || deviceClass == null || interactionTime == null || outcomeCategory == null || source == null) {
            throw new IllegalArgumentException("firmware tap record required fields must not be null");
        }
        if (resultCode < 0) {
            throw new IllegalArgumentException("result code must be non-negative");
        }
        refusal = refusal == null ? Optional.empty() : refusal;
        if (resultCode == 0 && refusal.isPresent()) {
            throw new IllegalArgumentException("an accepted tap cannot have a refusal");
        }
        cardNumber = cardNumber == null ? Optional.empty() : cardNumber;
        oysterTapAction = oysterTapAction == null ? Optional.empty() : oysterTapAction;
        stationId = stationId == null ? Optional.empty() : stationId;
        busJourneyContext = busJourneyContext == null ? Optional.empty() : busJourneyContext;
        balanceMovements = balanceMovements == null ? List.of() : List.copyOf(balanceMovements);
        resultingBalance = resultingBalance == null ? Optional.empty() : resultingBalance;
        cardStateVersionHint = cardStateVersionHint == null ? Optional.empty() : cardStateVersionHint;
        journeyChainId = journeyChainId == null ? Optional.empty() : journeyChainId;
        reversalDetails = reversalDetails == null ? List.of() : List.copyOf(reversalDetails);
        transactionId = transactionId == null ? Optional.empty() : transactionId;
        fareAssessments = fareAssessments == null ? List.of() : List.copyOf(fareAssessments);
    }
}
