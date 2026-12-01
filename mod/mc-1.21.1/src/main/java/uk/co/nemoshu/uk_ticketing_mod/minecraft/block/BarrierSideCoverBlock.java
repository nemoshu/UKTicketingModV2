package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BarrierSideCoverBlock extends Block {
    public static final com.mojang.serialization.MapCodec<BarrierSideCoverBlock> CODEC = simpleCodec(BarrierSideCoverBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<BarrierSideCoverBlock> codec() { return CODEC; }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BarrierSideCoverBlock(Properties settings) {
        super(settings);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return sideCoverShape(state);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        // A side cover uses a vanilla-fence-style overheight shape, not a tap helper.
        Direction facing = state.getValue(FACING);
        return Shapes.or(DeviceModelShapes.collision("uk_barrier_side_cover", facing, false),
                DeviceModelShapes.collision("uk_barrier_side_cover", facing, true).move(0, 1, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    private static VoxelShape sideCoverShape(BlockState state) {
        return DeviceModelShapes.shape("uk_barrier_side_cover", state.getValue(FACING), false);
    }
}
