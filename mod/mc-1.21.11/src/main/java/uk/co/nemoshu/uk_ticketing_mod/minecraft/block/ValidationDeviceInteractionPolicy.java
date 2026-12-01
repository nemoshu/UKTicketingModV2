package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ValidationDeviceInteractionPolicy {
    private ValidationDeviceInteractionPolicy() {
    }

    static boolean isConfigurationGesture(boolean sneaking, boolean handEmpty) {
        return sneaking || handEmpty;
    }

    static boolean isBarrierApproachSide(BlockPos pos, Direction facing, double playerX, double playerZ) {
        double fromCenterX = playerX - pos.getX() - 0.5;
        double fromCenterZ = playerZ - pos.getZ() - 0.5;
        double alongPassage = fromCenterX * facing.getStepX() + fromCenterZ * facing.getStepZ();
        return alongPassage < -0.125;
    }
}
