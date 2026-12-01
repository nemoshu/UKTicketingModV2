package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class PinkReaderBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<PinkReaderBlock> CODEC = simpleCodec(PinkReaderBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<PinkReaderBlock> codec() { return CODEC; }


    public PinkReaderBlock(Properties settings) {
        super(ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceMode.PINK_ROUTE_ONLY, false, settings);
    }
}
