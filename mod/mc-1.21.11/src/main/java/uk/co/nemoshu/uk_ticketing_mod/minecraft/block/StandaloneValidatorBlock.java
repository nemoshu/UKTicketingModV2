package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class StandaloneValidatorBlock extends AbstractValidationDeviceBlock {
    public static final com.mojang.serialization.MapCodec<StandaloneValidatorBlock> CODEC = simpleCodec(StandaloneValidatorBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<StandaloneValidatorBlock> codec() { return CODEC; }


    public static final BooleanProperty TRAM_MODE = BooleanProperty.create("tram_mode");
    public static final BooleanProperty PINK_MODE = BooleanProperty.create("pink_mode");

    public StandaloneValidatorBlock(Properties settings) {
        super(ValidationDeviceForm.STANDALONE_VALIDATOR, ValidationDeviceMode.STANDARD_BIDIRECTIONAL, false, settings);
        registerDefaultState(defaultBlockState().setValue(TRAM_MODE, false).setValue(PINK_MODE, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(TRAM_MODE, PINK_MODE);
    }
}
