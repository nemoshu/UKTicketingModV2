package uk.co.nemoshu.uk_ticketing_mod.core.history;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;

import java.util.List;
import java.util.Optional;

/** Separates an atomic rail-out/tram transaction for display without duplicating its money. */
public final class HistoryTapComponents {
    private HistoryTapComponents() {
    }

    public static List<FirmwareTapRecord> split(FirmwareTapRecord record) {
        boolean composite = record.oysterTapAction()
                .filter(OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH::equals).isPresent();
        boolean settledRailOnTram = record.deviceClass() == DeviceClass.TRAM_READER
                && record.fareAssessments().stream().anyMatch(a -> a.component() == TransportMode.RAIL);
        if (!composite && !settledRailOnTram) {
            return List.of(record);
        }
        List<BalanceMovement> surface = record.balanceMovements().stream()
                .filter(HistoryTapComponents::surfaceFare).toList();
        List<BalanceMovement> rail = record.balanceMovements().stream()
                .filter(movement -> !surfaceFare(movement)).toList();
        Money surfaceChange = surface.stream().map(BalanceMovement::amount).reduce(Money.ZERO, Money::plus);
        List<JourneyFareAssessment> railAssessments = record.fareAssessments().stream()
                .filter(a -> a.component() == TransportMode.RAIL).toList();
        Optional<StationId> railStation = railAssessments.stream()
                .flatMap(assessment -> assessment.settledAtStation().stream())
                .findFirst().or(record::stationId);
        FirmwareTapRecord railRecord = new FirmwareTapRecord(record.cardNumber(), record.deviceId(), record.deviceClass(),
                record.interactionTime(), 0, OutcomeCategory.ACCEPTED, Optional.of(OysterTapAction.TOUCH_OUT),
                railStation, record.busJourneyContext(), rail,
                record.resultingBalance().map(balance -> balance.minus(surfaceChange)), record.cardStateVersionHint(),
                record.source(), railAssessments.stream().map(JourneyFareAssessment::journeyChainId).findFirst()
                .or(record::journeyChainId), record.reversalDetails(), record.transactionId(), railAssessments);
        if (!composite) {
            return List.of(railRecord);
        }
        FirmwareTapRecord tramRecord = new FirmwareTapRecord(record.cardNumber(), record.deviceId(), record.deviceClass(),
                record.interactionTime(), record.resultCode(), record.outcomeCategory(), Optional.of(OysterTapAction.BUS_TRAM_TOUCH),
                record.stationId(), record.busJourneyContext(), surface, record.resultingBalance(), record.cardStateVersionHint(),
                record.source(), Optional.empty(), List.of(), record.transactionId(), record.fareAssessments().stream()
                .filter(a -> a.component() == TransportMode.TRAM).toList());
        return List.of(railRecord, tramRecord);
    }

    private static boolean surfaceFare(BalanceMovement movement) {
        return movement.reason().equals("TRAM_FARE") || movement.reason().equals("BUS_FARE");
    }
}
