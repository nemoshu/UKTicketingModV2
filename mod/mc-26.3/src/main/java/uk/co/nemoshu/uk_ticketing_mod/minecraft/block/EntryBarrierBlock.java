package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class EntryBarrierBlock extends AbstractValidationDeviceBlock {

    public EntryBarrierBlock(Properties settings) {
        super(ValidationDeviceForm.ENTRY_BARRIER, ValidationDeviceMode.STANDARD_ENTRY, true, settings);
    }
}
