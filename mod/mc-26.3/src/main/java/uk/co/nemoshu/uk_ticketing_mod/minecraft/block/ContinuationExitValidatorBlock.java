package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class ContinuationExitValidatorBlock extends AbstractValidationDeviceBlock {

    public ContinuationExitValidatorBlock(Properties settings) {
        super(ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceMode.CONTINUATION_EXIT, false, settings);
    }
}
