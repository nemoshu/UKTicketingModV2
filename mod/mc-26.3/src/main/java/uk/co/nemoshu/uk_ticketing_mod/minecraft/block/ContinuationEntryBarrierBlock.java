package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class ContinuationEntryBarrierBlock extends AbstractValidationDeviceBlock {

    public ContinuationEntryBarrierBlock(Properties settings) {
        super(ValidationDeviceForm.ENTRY_BARRIER, ValidationDeviceMode.CONTINUATION_ENTRY, true, settings);
    }
}
