package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BarrierUpperTargetBlock extends Block {
    public static final com.mojang.serialization.MapCodec<BarrierUpperTargetBlock> CODEC = simpleCodec(BarrierUpperTargetBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<BarrierUpperTargetBlock> codec() { return CODEC; }

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public BarrierUpperTargetBlock(Properties settings) {
        super(settings);
        registerDefaultState(getStateDefinition().any().setValue(FACING, Direction.NORTH));
    }

    public static void ensurePresent(Level world, BlockPos basePos, BlockState baseState) {
        if (world.isClientSide) {
            return;
        }
        BlockPos targetPos = basePos.above();
        if (!world.isOutsideBuildHeight(targetPos) && world.getBlockState(targetPos).isAir()) {
            world.setBlock(targetPos,
                    ModBlocks.BARRIER_UPPER_TARGET.defaultBlockState().setValue(FACING, baseState.getValue(AbstractValidationDeviceBlock.FACING)),
                    Block.UPDATE_ALL);
        }
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        BlockState baseState = world.getBlockState(pos.below());
        if (baseState.getBlock() instanceof AbstractValidationDeviceBlock base && base.requiresUpperTarget()) {
            return base.upperCollisionShape(baseState);
        }
        return Shapes.empty();
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        BlockState baseState = world.getBlockState(pos.below());
        if (baseState.getBlock() instanceof AbstractValidationDeviceBlock base && base.requiresUpperTarget()) {
            return base.upperShape(baseState);
        }
        return Shapes.empty();
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return BlockInteractionResults.forItem(interact(state, world, pos, player, hand, hit));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        return interact(state, world, pos, player, InteractionHand.MAIN_HAND, hit);
    }

    public InteractionResult interact(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BlockPos basePos = pos.below();
        BlockState baseState = world.getBlockState(basePos);
        if (!(baseState.getBlock() instanceof AbstractValidationDeviceBlock base) || !base.requiresUpperTarget()) {
            return InteractionResult.PASS;
        }
        BlockHitResult baseHit = new BlockHitResult(hit.getLocation(), hit.getDirection(), basePos, hit.isInside());
        return base.interact(baseState, world, basePos, player, hand, baseHit);
    }

    @Override
    public BlockState playerWillDestroy(Level world, BlockPos pos, BlockState state, Player player) {
        if (world.isClientSide) {
            return super.playerWillDestroy(world, pos, state, player);
        }
        BlockPos basePos = pos.below();
        BlockState baseState = world.getBlockState(basePos);
        if (baseState.getBlock() instanceof AbstractValidationDeviceBlock base && base.requiresUpperTarget()) {
            world.destroyBlock(basePos, !player.isCreative(), player);
        }
        return super.playerWillDestroy(world, pos, state, player);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                                LevelAccessor world, BlockPos pos, BlockPos neighborPos) {
        if (direction == Direction.DOWN) {
            if (!(neighborState.getBlock() instanceof AbstractValidationDeviceBlock base) || !base.requiresUpperTarget()) {
                return Blocks.AIR.defaultBlockState();
            }
            return state.setValue(FACING, neighborState.getValue(AbstractValidationDeviceBlock.FACING));
        }
        return super.updateShape(state, direction, neighborState, world, pos, neighborPos);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
}
