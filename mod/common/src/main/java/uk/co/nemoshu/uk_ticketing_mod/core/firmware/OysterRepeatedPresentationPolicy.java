package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

public final class OysterRepeatedPresentationPolicy {
    private static final Duration SAME_VALIDATOR_LIMIT = Duration.ofSeconds(15);
    private static final Duration VALIDATOR_ENTER_LIMIT = Duration.ofMinutes(2);
    private static final Duration BARRIER_REPEAT_LIMIT = Duration.ofMinutes(5);
    private static final Duration TRAM_REPEAT_LIMIT = Duration.ofMinutes(30);

    public Optional<RepeatedPresentationDecision> evaluate(
            DeviceConfiguration currentDevice,
            Instant interactionTime,
            Optional<FirmwarePresentationRecord> lastSuccessfulPresentation
    ) {
        if (currentDevice == null || interactionTime == null || lastSuccessfulPresentation == null || lastSuccessfulPresentation.isEmpty()) {
            return Optional.empty();
        }
        FirmwarePresentationRecord last = lastSuccessfulPresentation.get();
        if (last.resultCode() != OysterResultCodeMapper.SUCCESS) {
            return Optional.empty();
        }

        return switch (currentDevice.deviceClass()) {
            case STANDALONE_VALIDATOR, PINK_READER, CONTINUATION_EXIT_VALIDATOR ->
                    standaloneValidator(currentDevice, interactionTime, last);
            case ENTRY_BARRIER -> entryBarrier(currentDevice, interactionTime, last);
            case EXIT_BARRIER -> exitBarrier(currentDevice, interactionTime, last);
            case TRAM_READER -> tramReader(currentDevice, interactionTime, last);
            case BUS_READER -> busReader(currentDevice, last);
            default -> Optional.empty();
        };
    }

    private Optional<RepeatedPresentationDecision> standaloneValidator(
            DeviceConfiguration currentDevice,
            Instant interactionTime,
            FirmwarePresentationRecord last
    ) {
        if (last.deviceClass() == currentDevice.deviceClass()
                && currentDevice.deviceId().equals(last.deviceId())
                && within(last.interactionTime(), interactionTime, SAME_VALIDATOR_LIMIT)) {
            return Optional.of(RepeatedPresentationDecision.rejected(OysterResultCodeMapper.DOUBLE_ENTRY, true));
        }
        if (sameStation(currentDevice, last)
                && within(last.interactionTime(), interactionTime, VALIDATOR_ENTER_LIMIT)
                && entryOrRouteValidation(last)) {
            return Optional.of(RepeatedPresentationDecision.validatorEnterFastPath());
        }
        return Optional.empty();
    }

    private Optional<RepeatedPresentationDecision> entryBarrier(
            DeviceConfiguration currentDevice,
            Instant interactionTime,
            FirmwarePresentationRecord last
    ) {
        if (isEntryBarrier(last.deviceClass())
                && sameStation(currentDevice, last)
                && last.oysterTapAction().filter(action -> action == OysterTapAction.TOUCH_IN).isPresent()
                && within(last.interactionTime(), interactionTime, BARRIER_REPEAT_LIMIT)) {
            return Optional.of(RepeatedPresentationDecision.rejected(OysterResultCodeMapper.DOUBLE_ENTRY, true));
        }
        return Optional.empty();
    }

    private Optional<RepeatedPresentationDecision> exitBarrier(
            DeviceConfiguration currentDevice,
            Instant interactionTime,
            FirmwarePresentationRecord last
    ) {
        if (last.deviceClass() == DeviceClass.EXIT_BARRIER
                && sameStation(currentDevice, last)
                && last.oysterTapAction().filter(OysterRepeatedPresentationPolicy::exitTouchOutAction).isPresent()
                && within(last.interactionTime(), interactionTime, BARRIER_REPEAT_LIMIT)) {
            return Optional.of(RepeatedPresentationDecision.rejected(OysterResultCodeMapper.DOUBLE_EXIT, true));
        }
        return Optional.empty();
    }

    private Optional<RepeatedPresentationDecision> tramReader(
            DeviceConfiguration currentDevice,
            Instant interactionTime,
            FirmwarePresentationRecord last
    ) {
        if (last.deviceClass() == DeviceClass.TRAM_READER
                && sameStation(currentDevice, last)
                && within(last.interactionTime(), interactionTime, TRAM_REPEAT_LIMIT)) {
            return Optional.of(RepeatedPresentationDecision.rejected(OysterResultCodeMapper.DOUBLE_ENTRY, false));
        }
        return Optional.empty();
    }

    private Optional<RepeatedPresentationDecision> busReader(DeviceConfiguration currentDevice, FirmwarePresentationRecord last) {
        if (last.deviceClass() == DeviceClass.BUS_READER
                && currentDevice.busJourneyContext().isPresent()
                && last.busJourneyContext().isPresent()
                && currentDevice.busJourneyContext().get().busId().equals(last.busJourneyContext().get().busId())
                && currentDevice.busJourneyContext().get().farewiseJourneyId().equals(last.busJourneyContext().get().farewiseJourneyId())) {
            return Optional.of(RepeatedPresentationDecision.rejected(OysterResultCodeMapper.DOUBLE_ENTRY, false));
        }
        return Optional.empty();
    }

    private static boolean sameStation(DeviceConfiguration currentDevice, FirmwarePresentationRecord last) {
        return currentDevice.stationId().isPresent()
                && last.stationId().isPresent()
                && currentDevice.stationId().get().equals(last.stationId().get());
    }

    private static boolean within(Instant previous, Instant current, Duration limit) {
        Duration elapsed = Duration.between(previous, current);
        return !elapsed.isNegative() && elapsed.compareTo(limit) < 0;
    }

    private static boolean entryOrRouteValidation(FirmwarePresentationRecord last) {
        return last.oysterTapAction().map(action -> switch (action) {
            case TOUCH_IN -> isEntryBarrier(last.deviceClass());
            case OSI_REENTRY -> true;
            case ROUTE_TRACE -> last.deviceClass() == DeviceClass.CONTINUATION_ENTRY_BARRIER
                    || last.deviceClass() == DeviceClass.PINK_READER;
            default -> false;
        }).orElse(false);
    }

    private static boolean isEntryBarrier(DeviceClass deviceClass) {
        return deviceClass == DeviceClass.ENTRY_BARRIER
                || deviceClass == DeviceClass.CONTINUATION_ENTRY_BARRIER;
    }

    private static boolean exitTouchOutAction(OysterTapAction action) {
        return action == OysterTapAction.TOUCH_OUT
                || action == OysterTapAction.INCOMPLETE_EXIT_CHARGE
                || action == OysterTapAction.SAME_STATION_EXIT
                || action == OysterTapAction.IN_GATELINE_EXIT_ABSORBED;
    }
}

record RepeatedPresentationDecision(
        int resultCode,
        Optional<String> displayText,
        boolean tapRecordProduced,
        boolean updateLastSuccessfulPresentation,
        FirmwareAction firmwareAction
) {
    RepeatedPresentationDecision {
        if (resultCode < 0 || firmwareAction == null) {
            throw new IllegalArgumentException("repeated-presentation decision fields are invalid");
        }
        displayText = displayText == null ? Optional.empty() : displayText;
    }

    static RepeatedPresentationDecision rejected(int resultCode, boolean tapRecordProduced) {
        String text = resultCode == OysterResultCodeMapper.DOUBLE_EXIT ? "DOUBLE EXIT" : "DOUBLE ENTRY";
        return new RepeatedPresentationDecision(
                resultCode,
                Optional.of(text),
                tapRecordProduced,
                false,
                FirmwareAction.REPEATED_PRESENTATION
        );
    }

    static RepeatedPresentationDecision validatorEnterFastPath() {
        return new RepeatedPresentationDecision(
                OysterResultCodeMapper.SUCCESS,
                Optional.of("Enter"),
                false,
                true,
                FirmwareAction.VALIDATOR_ENTER_FAST_PATH
        );
    }
}
