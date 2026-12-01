package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public record OysterTransactionTrace(
        UUID transactionId,
        OysterTransactionKind kind,
        Instant occurredAt,
        Optional<DeviceId> deviceId,
        Optional<DeviceClass> deviceClass,
        Optional<StationId> stationId,
        Optional<TransportMode> transportMode,
        Optional<OysterTapAction> tapAction,
        Optional<FulInstructionId> fulInstructionId,
        List<BalanceMovement> balanceMovements,
        Optional<Money> resultingBalance,
        Optional<String> journeyChainId,
        Optional<ReversibleTransactionSnapshot> reversibleSnapshot
) {
    public OysterTransactionTrace {
        if (transactionId == null || kind == null || occurredAt == null) {
            throw new IllegalArgumentException("transaction trace requires id, kind, and time");
        }
        deviceId = deviceId == null ? Optional.empty() : deviceId;
        deviceClass = deviceClass == null ? Optional.empty() : deviceClass;
        stationId = stationId == null ? Optional.empty() : stationId;
        transportMode = transportMode == null ? Optional.empty() : transportMode;
        tapAction = tapAction == null ? Optional.empty() : tapAction;
        fulInstructionId = fulInstructionId == null ? Optional.empty() : fulInstructionId;
        balanceMovements = balanceMovements == null ? List.of() : List.copyOf(balanceMovements);
        resultingBalance = resultingBalance == null ? Optional.empty() : resultingBalance;
        journeyChainId = journeyChainId == null ? Optional.empty() : journeyChainId;
        reversibleSnapshot = reversibleSnapshot == null ? Optional.empty() : reversibleSnapshot;
    }

    public static OysterTransactionTrace fulApplication(
            FulInstruction instruction,
            Instant appliedAt,
            List<BalanceMovement> balanceMovements,
            Money resultingBalance
    ) {
        return new OysterTransactionTrace(
                UUID.randomUUID(),
                OysterTransactionKind.FUL_APPLICATION,
                appliedAt,
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of(instruction.instructionId()),
                balanceMovements,
                Optional.of(resultingBalance),
                Optional.empty(),
                Optional.empty()
        );
    }
}
