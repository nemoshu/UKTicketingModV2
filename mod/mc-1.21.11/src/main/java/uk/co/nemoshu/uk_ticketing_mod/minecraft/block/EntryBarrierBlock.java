package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class EntryBarrierBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<EntryBarrierBlock> CODEC = simpleCodec(EntryBarrierBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<EntryBarrierBlock> codec() { return CODEC; }


    public EntryBarrierBlock(Properties settings) {
        super(ValidationDeviceForm.ENTRY_BARRIER, ValidationDeviceMode.STANDARD_ENTRY, true, settings);
    }
}
