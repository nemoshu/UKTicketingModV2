package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class TramReaderBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<TramReaderBlock> CODEC = simpleCodec(TramReaderBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<TramReaderBlock> codec() { return CODEC; }


    public TramReaderBlock(Properties settings) {
        super(ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceMode.TRAM, false, settings);
    }
}
