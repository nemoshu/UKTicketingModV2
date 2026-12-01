package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationCue;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

final class ValidationSoundCueTest {
    @Test
    void barriersUseTheirOwnSuccessRejectionAndEmergencyEvents() {
        for (var form : new ValidationDeviceForm[]{ValidationDeviceForm.ENTRY_BARRIER, ValidationDeviceForm.EXIT_BARRIER}) {
            assertEquals(ValidationSoundCue.BARRIER_SUCCESS, cue(form, 0, ValidationCue.STANDARD));
            assertEquals(ValidationSoundCue.BARRIER_FAIL, cue(form, 21, ValidationCue.STANDARD));
            assertEquals(ValidationSoundCue.BARRIER_EMERGENCY_FARE, cue(form, 0, ValidationCue.EMERGENCY_FARE));
        }
    }

    @Test
    void nonBarrierReadersRetainTheValidatorEventFamily() {
        for (var form : new ValidationDeviceForm[]{ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceForm.BUS_READER}) {
            assertEquals(ValidationSoundCue.VALIDATOR_SUCCESS, cue(form, 0, ValidationCue.STANDARD));
            assertEquals(ValidationSoundCue.VALIDATOR_FAIL, cue(form, 75, ValidationCue.STANDARD));
            assertEquals(ValidationSoundCue.VALIDATOR_EMERGENCY_FARE, cue(form, 0, ValidationCue.EMERGENCY_FARE));
        }
    }

    @Test
    void everyNonzeroResultHasADifferentCueFromSuccess() {
        for (var form : ValidationDeviceForm.values()) {
            for (int code : new int[]{1, 21, 75, 999}) {
                assertNotEquals(cue(form, 0, ValidationCue.STANDARD), cue(form, code, ValidationCue.STANDARD));
            }
            assertNotEquals(cue(form, 0, ValidationCue.STANDARD), cue(form, 0, ValidationCue.EMERGENCY_FARE));
        }
    }

    private static ValidationSoundCue cue(ValidationDeviceForm form, int code, ValidationCue cue) {
        return ValidationSoundCue.forResult(form, new ValidationResult(code, Optional.empty(), cue));
    }
}
