package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class OysterRepeatedPresentationPolicyTest {
    private final OysterRepeatedPresentationPolicy policy = new OysterRepeatedPresentationPolicy();

    @Test
    void pinkAndStandaloneTouchInsDoNotQualifyForTheTwoMinuteFastPath() {
        for (DeviceClass deviceClass : new DeviceClass[] {
                DeviceClass.PINK_READER,
                DeviceClass.STANDALONE_VALIDATOR,
                DeviceClass.CONTINUATION_EXIT_VALIDATOR
        }) {
            DeviceConfiguration device = device(deviceClass, "reader-A");
            assertTrue(policy.evaluate(device, TEN_AM,
                    Optional.of(presentation(device, OysterTapAction.TOUCH_IN, TEN_AM.minusSeconds(20)))).isEmpty(),
                    deviceClass.name());
        }
    }

    @Test
    void entryBarrierTouchInsAndSpecifiedRouteOperationsStillQualify() {
        for (DeviceClass deviceClass : new DeviceClass[] {
                DeviceClass.ENTRY_BARRIER,
                DeviceClass.CONTINUATION_ENTRY_BARRIER
        }) {
            assertFastPath(deviceClass, OysterTapAction.TOUCH_IN);
        }
        assertFastPath(DeviceClass.STANDALONE_VALIDATOR, OysterTapAction.OSI_REENTRY);
        assertFastPath(DeviceClass.PINK_READER, OysterTapAction.ROUTE_TRACE);
        assertFastPath(DeviceClass.CONTINUATION_ENTRY_BARRIER, OysterTapAction.ROUTE_TRACE);
    }

    @Test
    void aRouteTraceAtAnUnlistedDeviceDoesNotQualify() {
        DeviceConfiguration previous = device(DeviceClass.STANDALONE_VALIDATOR, "previous");
        DeviceConfiguration current = device(DeviceClass.STANDALONE_VALIDATOR, "current");
        assertTrue(policy.evaluate(current, TEN_AM,
                Optional.of(presentation(previous, OysterTapAction.ROUTE_TRACE, TEN_AM.minusSeconds(60)))).isEmpty());
    }

    @Test
    void theSameValidatorStillRejectsAPresentationWithinFifteenSeconds() {
        DeviceConfiguration device = device(DeviceClass.PINK_READER, "pink-A");
        RepeatedPresentationDecision decision = policy.evaluate(device, TEN_AM,
                Optional.of(presentation(device, OysterTapAction.TOUCH_IN, TEN_AM.minusSeconds(10)))).orElseThrow();
        assertEquals(OysterResultCodeMapper.DOUBLE_ENTRY, decision.resultCode());
        assertFalse(decision.updateLastSuccessfulPresentation());
    }

    @Test
    void continuationEntryTouchInsQualifyAsPreviousButCurrentContinuationEntryIsExempt() {
        DeviceConfiguration previous = device(DeviceClass.CONTINUATION_ENTRY_BARRIER, "previous");
        DeviceConfiguration current = device(DeviceClass.ENTRY_BARRIER, "current");
        RepeatedPresentationDecision decision = policy.evaluate(current, TEN_AM,
                Optional.of(presentation(previous, OysterTapAction.TOUCH_IN, TEN_AM.minusSeconds(60)))).orElseThrow();
        assertEquals(OysterResultCodeMapper.DOUBLE_ENTRY, decision.resultCode());

        assertTrue(policy.evaluate(previous, TEN_AM,
                Optional.of(presentation(current, OysterTapAction.TOUCH_IN, TEN_AM.minusSeconds(60)))).isEmpty());
    }

    private void assertFastPath(DeviceClass previousClass, OysterTapAction action) {
        DeviceConfiguration previous = device(previousClass, "previous");
        DeviceConfiguration current = device(DeviceClass.STANDALONE_VALIDATOR, "current");
        RepeatedPresentationDecision decision = policy.evaluate(current, TEN_AM,
                Optional.of(presentation(previous, action, TEN_AM.minusSeconds(60)))).orElseThrow();
        assertEquals(FirmwareAction.VALIDATOR_ENTER_FAST_PATH, decision.firmwareAction());
        assertFalse(decision.tapRecordProduced());
    }

    private static DeviceConfiguration device(DeviceClass deviceClass, String id) {
        return FirmwareFixtures.device(deviceClass, id, "A");
    }

    private static FirmwarePresentationRecord presentation(
            DeviceConfiguration device, OysterTapAction action, Instant time
    ) {
        return new FirmwarePresentationRecord(
                CARD_1, device.deviceId(), device.deviceClass(), device.stationId(),
                device.busJourneyContext(), time, OysterResultCodeMapper.SUCCESS,
                Optional.of(action), FirmwareAction.DELEGATED, true
        );
    }
}
