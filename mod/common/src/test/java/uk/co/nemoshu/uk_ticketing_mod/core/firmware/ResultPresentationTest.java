package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ResultPresentationTest {
    private static final OysterResultCodeMapper ALTERNATE = new OysterResultCodeMapper(Map.of(
            OysterResultKind.DOUBLE_ENTRY, 1210,
            OysterResultKind.DOUBLE_EXIT, 1220,
            OysterResultKind.LOW_STORED_VALUE, 136,
            OysterResultKind.OYSTER_UNSUPPORTED, 21,
            OysterResultKind.CARD_COMMUNICATION_FAILURE, 22
    ));

    private final FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
    private final DefaultTicketValidationFirmware firmware = new DefaultTicketValidationFirmware(
            store, store, store, store, store, new DefaultOysterCore(), FirmwareFixtures.fareFinder(),
            ALTERNATE, new OysterRepeatedPresentationPolicy()
    );

    private ValidationResult present(DeviceConfiguration device) {
        return firmware.processInteraction(new ValidationInteraction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), device, TEN_AM));
    }

    private void repeat(DeviceConfiguration device, OysterTapAction action, int code, String text, boolean logged) {
        var card = FirmwareFixtures.card(CARD_1, 1000);
        store.putCard(card);
        var prior = new FirmwarePresentationRecord(CARD_1, device.deviceId(), device.deviceClass(),
                device.stationId(), device.busJourneyContext(), TEN_AM.minusSeconds(1), 0,
                Optional.of(action), FirmwareAction.DELEGATED, true);
        store.putLastSuccessfulPresentation(prior);
        ValidationResult result = present(device);
        assertEquals(code, result.resultCode());
        assertFalse(result.accepted());
        assertEquals(text, ValidationFrontEndPresentation.text(result, device.deviceClass()));
        assertEquals(Optional.of(card), store.find(CARD_1));
        assertEquals(Optional.of(prior), store.lastSuccessfulPresentation(CARD_1));
        if (logged) {
            var expected = switch (device.deviceClass()) {
                case ENTRY_BARRIER -> TapRefusal.Cause.REPEATED_ENTRY;
                case EXIT_BARRIER -> TapRefusal.Cause.REPEATED_EXIT;
                default -> TapRefusal.Cause.REPEATED_PRESENTATION;
            };
            assertEquals(expected, store.tapRecords().get(0).refusal().orElseThrow().cause());
        }
        assertEquals(logged ? List.of(code) : List.of(),
                store.tapRecords().stream().map(FirmwareTapRecord::resultCode).toList());
    }

    @Test
    void repeatedEntryKeepsItsSecondLine() {
        repeat(FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry", "A"),
                OysterTapAction.TOUCH_IN, 1210, "Seek assistance 1210\nCard Already Used", true);
    }

    @Test
    void repeatedExitKeepsItsSecondLine() {
        repeat(FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit", "A"),
                OysterTapAction.TOUCH_OUT, 1220, "Seek assistance 1220\nCard Already Used", true);
    }

    @Test
    void repeatedValidatorAfterAnExitDoesNotClaimAnotherEntry() {
        repeat(FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "reader", "A"),
                OysterTapAction.TOUCH_OUT, 1210, "Seek assistance 1210\nCard Already Used", true);
    }

    @Test
    void repeatedTramTouchKeepsItsSecondLineWithoutRecordingAnotherTap() {
        repeat(FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram", "P"),
                OysterTapAction.BUS_TRAM_TOUCH, 1210, "Seek assistance 1210\nCard Already Used", false);
    }

    @Test
    void busRepeatUsesItsLabelAndActualCode() {
        repeat(FirmwareFixtures.bus("bus", "journey"),
                OysterTapAction.BUS_TRAM_TOUCH, 1210, "Result 1210: DOUBLE ENTRY", false);
    }

    @Test
    void formerRepeatNumbersDoNotCauseRepeatMessages() {
        var unsupported = present(FirmwareFixtures.oysterDisabledDevice(DeviceClass.ENTRY_BARRIER, "entry", "A"));
        assertEquals(new ValidationResult(21, Optional.of("Seek assistance 21")), unsupported);
        assertEquals(21, store.tapRecords().get(0).resultCode());
        assertEquals(TapRefusal.Cause.UNSUPPORTED_CARD, store.tapRecords().get(0).refusal().orElseThrow().cause());
        var missing = present(FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit", "A"));
        assertEquals(new ValidationResult(22, Optional.of("Seek assistance 22")), missing);
        var bus = present(FirmwareFixtures.bus("bus", "journey"));
        assertEquals("Result 22: CARD COMMS", ValidationFrontEndPresentation.text(bus, DeviceClass.BUS_READER));
    }

    @Test
    void lowBalanceUsesTheDelegatedOutcomeAndKeepsTheTapNumber() {
        store.putCard(FirmwareFixtures.card(CARD_1, 100));
        var result = present(FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry", "A"));
        assertEquals(new ValidationResult(136, Optional.of("Seek assistance 136\nPlease Top Up")), result);
        assertEquals(136, store.tapRecords().get(0).resultCode());
        assertEquals(TapRefusal.Cause.INSUFFICIENT_ENTRY_BALANCE, store.tapRecords().get(0).refusal().orElseThrow().cause());
    }

    @Test
    void configurationRefusalUsesTheActiveNumberAndTheDeviceLabel() {
        for (var type : List.of(DeviceClass.ENTRY_BARRIER, DeviceClass.TRAM_READER)) {
            assertEquals(new ValidationResult(21, Optional.of("Seek assistance 21")),
                    firmware.configurationFailure(type));
        }
        var result = firmware.configurationFailure(DeviceClass.BUS_READER);
        assertEquals("Result 21: DEVICE CFG", ValidationFrontEndPresentation.text(result, DeviceClass.BUS_READER));
        assertTrue(store.tapRecords().isEmpty());
    }

    @Test
    void changingRefusalCodesKeepsTheEmergencyFareAndItsCue() {
        store.putCard(FirmwareFixtures.card(CARD_1, -25));
        var result = present(FirmwareFixtures.bus("bus", "journey"));
        assertTrue(result.accepted());
        assertEquals(ValidationCue.EMERGENCY_FARE, result.cue());
        assertEquals("Result 0: EMERGENCY FARE", ValidationFrontEndPresentation.text(result, DeviceClass.BUS_READER));
        assertEquals(0, store.tapRecords().get(0).resultCode());
    }

    @Test
    void testMappingCannotChangeAcceptanceOrAliasAnotherMeaning() {
        assertThrows(IllegalArgumentException.class, () -> new OysterResultCodeMapper(Map.of(OysterResultKind.SUCCESS, 1)));
        for (int code : new int[]{-1, 0, 22}) {
            assertThrows(IllegalArgumentException.class, () ->
                    new OysterResultCodeMapper(Map.of(OysterResultKind.DOUBLE_ENTRY, code)));
        }
    }
}
