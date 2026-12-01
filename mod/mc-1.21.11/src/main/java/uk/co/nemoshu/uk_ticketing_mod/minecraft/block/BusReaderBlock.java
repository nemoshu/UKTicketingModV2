package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

public final class BusReaderBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<BusReaderBlock> CODEC = simpleCodec(BusReaderBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<BusReaderBlock> codec() { return CODEC; }


    public BusReaderBlock(Properties settings) {
        super(ValidationDeviceForm.BUS_READER, ValidationDeviceMode.BUS, false, settings);
    }
}
