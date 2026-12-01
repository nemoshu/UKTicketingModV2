package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class TramReaderBlock extends AbstractValidationDeviceBlock {

    public TramReaderBlock(Properties settings) {
        super(ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceMode.TRAM, false, settings);
    }
}
