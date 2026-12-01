package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

final class ValidationDeviceInteractionPolicyTest {
    @Test
    void recognisesSneakUseAndEmptyHandConfigurationGestures() {
        assertTrue(ValidationDeviceInteractionPolicy.isConfigurationGesture(true, false));
        assertTrue(ValidationDeviceInteractionPolicy.isConfigurationGesture(false, true));
        assertTrue(ValidationDeviceInteractionPolicy.isConfigurationGesture(true, true));
        assertFalse(ValidationDeviceInteractionPolicy.isConfigurationGesture(false, false));
    }

    @Test
    void entryBarrierAcceptsUnpaidApproachAndRejectsPaidDeparture() {
        assertApproachOnlyForEveryFacing();
    }

    @Test
    void exitBarrierAcceptsPaidApproachAndRejectsUnpaidDeparture() {
        assertApproachOnlyForEveryFacing();
    }

    private static void assertApproachOnlyForEveryFacing() {
        BlockPos pos = new BlockPos(886, 71, -546);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            double approachX = pos.getX() + 0.5 - facing.getStepX();
            double approachZ = pos.getZ() + 0.5 - facing.getStepZ();
            double departureX = pos.getX() + 0.5 + facing.getStepX();
            double departureZ = pos.getZ() + 0.5 + facing.getStepZ();
            assertTrue(ValidationDeviceInteractionPolicy.isBarrierApproachSide(pos, facing, approachX, approachZ));
            assertFalse(ValidationDeviceInteractionPolicy.isBarrierApproachSide(pos, facing, departureX, departureZ));
            assertFalse(ValidationDeviceInteractionPolicy.isBarrierApproachSide(
                    pos, facing, pos.getX() + 0.5, pos.getZ() + 0.5));
        }
    }
}
