package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.LegacyValidationDeviceMigrator;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlockEntities;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlocks;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModGameRules;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModItems;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.DeviceConfigurationScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public abstract class AbstractValidationDeviceBlock extends BaseEntityBlock {
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final ValidationDeviceForm deviceForm;
    private final ValidationDeviceMode defaultMode;
    private final boolean barrier;

    protected AbstractValidationDeviceBlock(
            ValidationDeviceForm deviceForm,
            ValidationDeviceMode defaultMode,
            boolean barrier,
            Properties settings
    ) {
        super(settings);
        if (!defaultMode.isAllowedFor(deviceForm)) {
            throw new IllegalArgumentException(defaultMode + " is not valid for " + deviceForm);
        }
        this.deviceForm = deviceForm;
        this.defaultMode = defaultMode;
        this.barrier = barrier;
        registerDefaultState(getStateDefinition().any().setValue(OPEN, false).setValue(FACING, Direction.NORTH));
    }

    public ValidationDeviceForm deviceForm() {
        return deviceForm;
    }

    public ValidationDeviceMode defaultMode() {
        return defaultMode;
    }

    public boolean barrier() {
        return barrier;
    }

    public boolean requiresUpperTarget() {
        return deviceForm != ValidationDeviceForm.BUS_READER;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ValidationDeviceBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level world, BlockState state, BlockEntityType<T> type) {
        if (world.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, ModBlockEntities.VALIDATION_DEVICE, (serverWorld, pos, blockState, blockEntity) -> {
            if (LegacyValidationDeviceMigrator.migrateIfNeeded((ServerLevel) serverWorld, pos, blockState, blockEntity)) {
                // Closing with the incoming state would put the legacy barrier back.
                blockState = serverWorld.getBlockState(pos);
                if (!(blockState.getBlock() instanceof AbstractValidationDeviceBlock currentBlock)
                        || currentBlock.deviceForm() != deviceForm
                        || !(serverWorld.getBlockEntity(pos) instanceof ValidationDeviceBlockEntity currentEntity)) {
                    return;
                }
                blockEntity = currentEntity;
            }
            blockEntity.synchronizeAppearance();
            if (requiresUpperTarget()) {
                BarrierUpperTargetBlock.ensurePresent((ServerLevel) serverWorld, pos, blockState);
            }
            if (barrier) {
                if (blockState.getValue(OPEN)) {
                    if (blockEntity.shouldCloseBarrier((ServerLevel) serverWorld)) {
                        serverWorld.setBlock(pos, blockState.setValue(OPEN, false), Block.UPDATE_ALL);
                        blockEntity.clearBarrierPassage();
                    }
                } else {
                    blockEntity.clearBarrierPassage();
                }
            }
        });
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        if (requiresUpperTarget() && (context.getLevel().isOutsideBuildHeight(above)
                || !context.getLevel().getBlockState(above).isAir())) {
            return null;
        }
        return defaultBlockState()
                .setValue(OPEN, false)
                .setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    public void setPlacedBy(Level world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack itemStack) {
        super.setPlacedBy(world, pos, state, placer, itemStack);
        if (requiresUpperTarget() && !world.isClientSide()) {
            BarrierUpperTargetBlock.ensurePresent(world, pos, state);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel world, BlockPos pos, boolean moved) {
        if (requiresUpperTarget() && !state.is(world.getBlockState(pos).getBlock())
                && world.getBlockState(pos.above()).is(ModBlocks.BARRIER_UPPER_TARGET)) {
            world.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        super.affectNeighborsAfterRemoval(state, world, pos, moved);
    }

    @Override
    protected net.minecraft.world.InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return BlockInteractionResults.forItem(interact(state, world, pos, player, hand, hit));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level world, BlockPos pos, Player player, BlockHitResult hit) {
        return interact(state, world, pos, player, InteractionHand.MAIN_HAND, hit);
    }

    public InteractionResult interact(BlockState state, Level world, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        if (ValidationDeviceInteractionPolicy.isConfigurationGesture(player.isShiftKeyDown(), stack.isEmpty())) {
            return openConfigurationScreen(world, pos, player);
        }
        if (!isTicketingMedium(stack)) {
            return InteractionResult.PASS;
        }
        if (barrier && !ValidationDeviceInteractionPolicy.isBarrierApproachSide(
                pos, state.getValue(FACING), player.getX(), player.getZ())) {
            return InteractionResult.SUCCESS;
        }
        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (!(blockEntity instanceof ValidationDeviceBlockEntity device)) {
            return InteractionResult.PASS;
        }

        ValidationResult result = ServerTicketingServices.forWorld((ServerLevel) world)
                .validationDeviceService()
                .process((ServerLevel) world, pos, player, stack, device);
        String display = uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationFrontEndPresentation
                .text(result, device.deviceClass());
        ((ServerPlayer) player).sendSystemMessage(Component.literal(display), !display.contains("\n"));

        if (barrier && result.accepted()) {
            device.openBarrierFor(player.getUUID(), world.getGameTime(),
                    ((ServerLevel) world).getGameRules().get(ModGameRules.BARRIER_OPEN_TIMEOUT_TICKS));
            world.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_ALL);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceModelShapes.collision(modelName(state), state.getValue(FACING), false);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        return DeviceModelShapes.shape(modelName(state), state.getValue(FACING), false);
    }

    VoxelShape upperShape(BlockState state) {
        return DeviceModelShapes.shape(modelName(state), state.getValue(FACING), true);
    }

    VoxelShape upperCollisionShape(BlockState state) {
        return DeviceModelShapes.collision(modelName(state), state.getValue(FACING), true);
    }

    public String modelName(BlockState state) {
        if (barrier) return state.getValue(OPEN) ? "uk_barrier_open" : "uk_barrier_closed";
        return deviceForm == ValidationDeviceForm.BUS_READER ? "bus_reader_head" : "ticket_processor_top_base";
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, FACING);
    }

    private static boolean isTicketingMedium(ItemStack stack) {
        return stack != null && stack.is(ModItems.OYSTER_CARD);
    }

    private static InteractionResult openConfigurationScreen(Level world, BlockPos pos, Player player) {
        if (world.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (!serverPlayer.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            serverPlayer.sendSystemMessage(Component.literal("Device configuration requires operator permission level 2."), true);
            return InteractionResult.CONSUME;
        }
        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity instanceof ValidationDeviceBlockEntity device) {
            ServerTicketingServices.forWorld((ServerLevel) world).validationDeviceService().applyBoundConfiguration(device);
            serverPlayer.openMenu(DeviceConfigurationScreenHandler.factory(device));
            return InteractionResult.CONSUME;
        }
        UKTicketingMod.LOGGER.warn("Unable to open validation-device configuration at {}: block entity is missing or incompatible", pos);
        serverPlayer.sendSystemMessage(Component.literal("Device configuration is unavailable because its device data is missing."), true);
        return InteractionResult.CONSUME;
    }
}
