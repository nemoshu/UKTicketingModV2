package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class DirectionalShapeSupport {
    private DirectionalShapeSupport() {
    }

    static VoxelShape createDirectionalVoxelShape(
            double minX,
            double minY,
            double minZ,
            double maxX,
            double maxY,
            double maxZ,
            Direction facing
    ) {
        minX = minX / 16.0;
        minY = minY / 16.0;
        minZ = minZ / 16.0;
        maxX = maxX / 16.0;
        maxY = maxY / 16.0;
        maxZ = maxZ / 16.0;

        return switch (facing) {
            case NORTH -> Shapes.box(minX, minY, minZ, maxX, maxY, maxZ);
            case SOUTH -> Shapes.box(1 - maxX, minY, 1 - maxZ, 1 - minX, maxY, 1 - minZ);
            case WEST -> Shapes.box(minZ, minY, 1 - maxX, maxZ, maxY, 1 - minX);
            case EAST -> Shapes.box(1 - maxZ, minY, minX, 1 - minZ, maxY, maxX);
            default -> throw new IllegalStateException("Unexpected facing direction: " + facing);
        };
    }
}
