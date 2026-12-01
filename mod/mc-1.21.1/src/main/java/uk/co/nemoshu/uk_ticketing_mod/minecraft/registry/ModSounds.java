package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ValidationSoundCue;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
    public static final SoundEvent VALIDATOR_SUCCESS = register("validator_success");
    public static final SoundEvent VALIDATOR_EMERGENCY_FARE = register("validator_emergency_fare");
    public static final SoundEvent VALIDATOR_FAIL = register("validator_fail");
    public static final SoundEvent BARRIER_SUCCESS = register("barrier_success");
    public static final SoundEvent BARRIER_FAIL = register("barrier_fail");
    public static final SoundEvent BARRIER_EMERGENCY_FARE = register("barrier_emergency_fare");

    private ModSounds() {
    }

    public static void register() {
    }

    public static SoundEvent forResult(ValidationDeviceForm form, ValidationResult result) {
        return switch (ValidationSoundCue.forResult(form, result)) {
            case VALIDATOR_SUCCESS -> VALIDATOR_SUCCESS;
            case VALIDATOR_FAIL -> VALIDATOR_FAIL;
            case VALIDATOR_EMERGENCY_FARE -> VALIDATOR_EMERGENCY_FARE;
            case BARRIER_SUCCESS -> BARRIER_SUCCESS;
            case BARRIER_FAIL -> BARRIER_FAIL;
            case BARRIER_EMERGENCY_FARE -> BARRIER_EMERGENCY_FARE;
        };
    }

    private static SoundEvent register(String path) {
        ResourceLocation id = UKTicketingMod.id(path);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
    }
}
