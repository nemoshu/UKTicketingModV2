package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

final class DeviceModelShapes {
    private record Key(String model, Direction facing, boolean upper, boolean gatelineCollision) { }
    private static final Map<Key, VoxelShape> CACHE = new ConcurrentHashMap<>();

    private DeviceModelShapes() { }

    static VoxelShape shape(String model, Direction facing, boolean upper) {
        return CACHE.computeIfAbsent(new Key(model, facing, upper, false), DeviceModelShapes::create);
    }

    static VoxelShape collision(String model, Direction facing, boolean upper) {
        if (!model.equals("uk_barrier_open") && !model.equals("uk_barrier_closed")
                && !model.equals("uk_barrier_side_cover")) return shape(model, facing, upper);
        return CACHE.computeIfAbsent(new Key(model, facing, upper, true), DeviceModelShapes::create);
    }

    private static VoxelShape create(Key key) {
        if (key.gatelineCollision) return gatelineGuard(key);
        VoxelShape shape = Shapes.empty();
        double bottom = key.upper ? 16 : 0;
        for (DeviceModelGeometry.Box box : DeviceModelGeometry.boxes(key.model)) {
            double y1 = Math.max(bottom, box.y1()), y2 = Math.min(bottom + 16, box.y2());
            if (y2 <= y1) continue;
            shape = Shapes.or(shape, DirectionalShapeSupport.createDirectionalVoxelShape(
                    box.x1(), y1 - bottom, box.z1(), box.x2(), y2 - bottom, box.z2(), key.facing));
        }
        return shape.optimize();
    }

    private static VoxelShape gatelineGuard(Key key) {
        // Explicit gateline exception: fence-height collision has no low steps.
        // Selection stays model-exact; open strips preserve the 15/16 aisle.
        var boxes = DeviceModelGeometry.boxes(key.model);
        double minZ = boxes.stream().mapToDouble(DeviceModelGeometry.Box::z1).min().orElseThrow();
        double maxZ = boxes.stream().mapToDouble(DeviceModelGeometry.Box::z2).max().orElseThrow();
        double bottom = key.upper ? 16 : 0;
        double top = Math.min(bottom + 16, 24);
        double[][] spans;
        if (key.model.equals("uk_barrier_open")) {
            spans = new double[][] {{0, 0.5}, {15.5, 16}};
        } else if (key.model.equals("uk_barrier_side_cover")) {
            spans = new double[][] {{boxes.stream().mapToDouble(DeviceModelGeometry.Box::x1).min().orElseThrow(),
                    boxes.stream().mapToDouble(DeviceModelGeometry.Box::x2).max().orElseThrow()}};
        } else {
            spans = new double[][] {{0, 16}};
        }
        VoxelShape guard = Shapes.empty();
        for (double[] span : spans) {
            guard = Shapes.or(guard, DirectionalShapeSupport.createDirectionalVoxelShape(
                    span[0], 0, minZ, span[1], top - bottom, maxZ, key.facing));
        }
        return guard.optimize();
    }
}
