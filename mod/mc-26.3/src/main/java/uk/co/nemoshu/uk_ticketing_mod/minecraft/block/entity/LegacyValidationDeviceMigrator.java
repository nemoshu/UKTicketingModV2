package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.AbstractValidationDeviceBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlocks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class LegacyValidationDeviceMigrator {
    private LegacyValidationDeviceMigrator() {
    }

    /** Returns true when a legacy replacement was attempted and the caller must refresh the tick inputs. */
    public static boolean migrateIfNeeded(
            ServerLevel world,
            BlockPos pos,
            BlockState state,
            ValidationDeviceBlockEntity entity
    ) {
        Optional<Block> replacement = replacementBlock(state.getBlock());
        if (replacement.isEmpty()) {
            return false;
        }

        CompoundTag snapshot = entity.saveWithoutMetadata(world.registryAccess());
        BlockState replacementState = copyValidationProperties(state, replacement.get().defaultBlockState());
        world.setBlock(pos, replacementState, Block.UPDATE_ALL);
        if (world.getBlockEntity(pos) instanceof ValidationDeviceBlockEntity replacementEntity) {
            replacementEntity.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(
                    net.minecraft.util.ProblemReporter.DISCARDING, world.registryAccess(), snapshot));
            replacementEntity.setChanged();
        }
        return true;
    }

    private static Optional<Block> replacementBlock(Block block) {
        if (block == ModBlocks.CONTINUATION_ENTRY_BARRIER) {
            return Optional.of(ModBlocks.ENTRY_BARRIER);
        }
        if (block == ModBlocks.CONTINUATION_EXIT_VALIDATOR || block == ModBlocks.PINK_READER || block == ModBlocks.TRAM_READER) {
            return Optional.of(ModBlocks.STANDALONE_VALIDATOR);
        }
        return Optional.empty();
    }

    private static BlockState copyValidationProperties(BlockState source, BlockState target) {
        BlockState result = target;
        if (source.hasProperty(AbstractValidationDeviceBlock.FACING) && result.hasProperty(AbstractValidationDeviceBlock.FACING)) {
            result = result.setValue(AbstractValidationDeviceBlock.FACING, source.getValue(AbstractValidationDeviceBlock.FACING));
        }
        if (source.hasProperty(AbstractValidationDeviceBlock.OPEN) && result.hasProperty(AbstractValidationDeviceBlock.OPEN)) {
            result = result.setValue(AbstractValidationDeviceBlock.OPEN, source.getValue(AbstractValidationDeviceBlock.OPEN));
        }
        return result;
    }
}
