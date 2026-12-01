package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class ExitBarrierBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<ExitBarrierBlock> CODEC = simpleCodec(ExitBarrierBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<ExitBarrierBlock> codec() { return CODEC; }


    public ExitBarrierBlock(Properties settings) {
        super(ValidationDeviceForm.EXIT_BARRIER, ValidationDeviceMode.STANDARD_EXIT, true, settings);
    }
}
