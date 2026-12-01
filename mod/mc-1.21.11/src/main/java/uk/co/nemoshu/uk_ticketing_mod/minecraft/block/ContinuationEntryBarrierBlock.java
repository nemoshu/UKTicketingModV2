package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class ContinuationEntryBarrierBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<ContinuationEntryBarrierBlock> CODEC = simpleCodec(ContinuationEntryBarrierBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<ContinuationEntryBarrierBlock> codec() { return CODEC; }


    public ContinuationEntryBarrierBlock(Properties settings) {
        super(ValidationDeviceForm.ENTRY_BARRIER, ValidationDeviceMode.CONTINUATION_ENTRY, true, settings);
    }
}
