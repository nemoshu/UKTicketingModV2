package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;

public enum ValidationSoundCue {
    VALIDATOR_SUCCESS, VALIDATOR_FAIL, VALIDATOR_EMERGENCY_FARE,
    BARRIER_SUCCESS, BARRIER_FAIL, BARRIER_EMERGENCY_FARE;

    public static ValidationSoundCue forResult(ValidationDeviceForm form, ValidationResult result) {
        boolean barrier = form == ValidationDeviceForm.ENTRY_BARRIER || form == ValidationDeviceForm.EXIT_BARRIER;
        if (result.emergencyFare()) {
            return barrier ? BARRIER_EMERGENCY_FARE : VALIDATOR_EMERGENCY_FARE;
        }
        if (result.accepted()) {
            return barrier ? BARRIER_SUCCESS : VALIDATOR_SUCCESS;
        }
        return barrier ? BARRIER_FAIL : VALIDATOR_FAIL;
    }
}
