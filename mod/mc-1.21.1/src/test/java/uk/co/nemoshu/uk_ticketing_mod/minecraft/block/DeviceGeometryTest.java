package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import static org.junit.jupiter.api.Assertions.*;

final class DeviceGeometryTest {
    @Test
    void openGateClearsAPlayerWidthInBothDirectionsForEveryFacing() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape sweptPlayer = DirectionalShapeSupport.createDirectionalVoxelShape(
                    3.2, 0, -8, 12.8, 28.8, 24, facing);
            assertFalse(Shapes.joinIsNotEmpty(collision("uk_barrier_open", facing), sweptPlayer,
                    BooleanOp.AND), facing.toString());
            assertTrue(Shapes.joinIsNotEmpty(collision("uk_barrier_closed", facing), sweptPlayer,
                    BooleanOp.AND), facing.toString());
        }
    }

    @Test
    void openCollisionKeepsOuterEdgesButSelectionRetainsCompleteCabinets() {
        VoxelShape edge = Shapes.box(0, 0, 0, 0.5/16, 13.0/16, 1);
        VoxelShape tolerance = Shapes.box(1.0/16, 0, 0, 3.0/16, 13.0/16, 1);
        assertTrue(Shapes.joinIsNotEmpty(collision("uk_barrier_open", Direction.NORTH), edge,
                BooleanOp.AND));
        assertFalse(Shapes.joinIsNotEmpty(collision("uk_barrier_open", Direction.NORTH), tolerance,
                BooleanOp.AND));
        assertTrue(Shapes.joinIsNotEmpty(whole("uk_barrier_open", Direction.NORTH), tolerance,
                BooleanOp.AND));
    }

    @Test
    void openGateClearsOffCentreWalkingSweepsInEveryFacing() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (double offset : new double[] {-0.15, -0.1, 0.1, 0.15}) {
                VoxelShape sweptPlayer = DirectionalShapeSupport.createDirectionalVoxelShape(
                        3.2 + offset*16, 0, -8, 12.8 + offset*16, 28.8, 24, facing);
                assertFalse(Shapes.joinIsNotEmpty(collision("uk_barrier_open", facing), sweptPlayer,
                        BooleanOp.AND), facing + " offset=" + offset);
                assertTrue(Shapes.joinIsNotEmpty(collision("uk_barrier_closed", facing), sweptPlayer,
                        BooleanOp.AND), facing + " offset=" + offset);
            }
        }
    }

    @Test
    void closedPaddlesStillIntersectAPlayerRaisedByOneAndAQuarterBlocks() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape jumpingPlayer = DirectionalShapeSupport.createDirectionalVoxelShape(
                    3.2, 20, 7, 12.8, 48.8, 9, facing);
            assertTrue(Shapes.joinIsNotEmpty(collision("uk_barrier_closed", facing), jumpingPlayer,
                    BooleanOp.AND), facing.toString());
        }
    }

    @Test
    void gatelineGuardsHaveNoStandingSurfaceBelowFenceHeight() {
        for (String model : List.of("uk_barrier_closed", "uk_barrier_open", "uk_barrier_side_cover")) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                VoxelShape guard = collision(model, facing).optimize();
                assertEquals(1.5, guard.max(Direction.Axis.Y), 1e-9, model);
                assertTrue(guard.toAabbs().stream().allMatch(b -> b.minY == 0 && b.maxY >= 1.5),
                        model + " " + facing);
            }
        }
    }

    @Test
    void gatelineCollisionUsesUniformGuardsAndPreservesTheOpenAisle() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape closed = DirectionalShapeSupport.createDirectionalVoxelShape(0, 0, -4, 16, 24, 20, facing);
            VoxelShape opened = Shapes.or(
                    DirectionalShapeSupport.createDirectionalVoxelShape(0, 0, -4, 0.5, 24, 20, facing),
                    DirectionalShapeSupport.createDirectionalVoxelShape(15.5, 0, -4, 16, 24, 20, facing));
            VoxelShape cover = DirectionalShapeSupport.createDirectionalVoxelShape(5, 0, -4, 11, 24, 20, facing);
            assertFalse(Shapes.joinIsNotEmpty(closed, collision("uk_barrier_closed", facing), BooleanOp.NOT_SAME));
            assertFalse(Shapes.joinIsNotEmpty(opened, collision("uk_barrier_open", facing), BooleanOp.NOT_SAME));
            assertFalse(Shapes.joinIsNotEmpty(cover, collision("uk_barrier_side_cover", facing), BooleanOp.NOT_SAME));
            assertEquals(1, DeviceModelShapes.collision("uk_barrier_closed", facing, false).max(Direction.Axis.Y));
            assertEquals(0.5, DeviceModelShapes.collision("uk_barrier_closed", facing, true).max(Direction.Axis.Y));
        }
    }

    @Test
    void nonGatelineCollisionRemainsModelExact() {
        for (String model : List.of("ticket_processor_top_base", "bus_reader_head", "ticket_processor_bottom")) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                assertFalse(Shapes.joinIsNotEmpty(whole(model, facing), collision(model, facing), BooleanOp.NOT_SAME));
            }
        }
    }

    @Test
    void upperAndLowerShapesReconstructEveryModelSolid() {
        for (String model : List.of("uk_barrier_open", "uk_barrier_closed", "uk_barrier_side_cover",
                "ticket_processor_top_base", "bus_reader_head", "ticket_processor_bottom")) {
            VoxelShape expected = Shapes.empty();
            for (DeviceModelGeometry.Box box : DeviceModelGeometry.boxes(model)) {
                expected = Shapes.or(expected, Shapes.box(box.x1()/16, box.y1()/16, box.z1()/16,
                        box.x2()/16, box.y2()/16, box.z2()/16));
            }
            assertFalse(Shapes.joinIsNotEmpty(expected, whole(model, Direction.NORTH),
                    BooleanOp.NOT_SAME), model);
        }
    }

    @Test
    void gateReaderTopCanBeHitInEveryFacing() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            // The raised reader follows the sloping approach head.
            Vec3 point = rotate(14.5/16, 15.85/16, facing);
            var hit = whole("uk_barrier_closed", facing).clip(
                    new Vec3(point.x, 1.5, point.z), new Vec3(point.x, 0.5, point.z), BlockPos.ZERO);
            assertNotNull(hit, facing.toString());
            assertEquals(Direction.UP, hit.getDirection());
            assertTrue(hit.getLocation().y > 14.0/16 && hit.getLocation().y < 19.0/16);
        }
    }

    @Test
    void gatePassageStaysToTheLeftOfEachReaderForEveryFacing() throws Exception {
        for (String model : List.of("uk_barrier_closed", "uk_barrier_open")) {
            var elements = json(Path.of("src/main/resources/assets/uk-ticketing-mod/models/block/" + model + ".json"))
                    .getAsJsonArray("elements");
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                for (String side : List.of("approach", "reverse")) {
                    Direction travel = side.equals("approach") ? facing : facing.getOpposite();
                    int checked = 0;
                    for (var value : elements) {
                        var element = value.getAsJsonObject();
                        if (!List.of(side + " reader", side + " LCD", side + " status lamp",
                                side + " direction roundel", side + " blue notice")
                                .contains(element.get("name").getAsString())) continue;
                        var low = element.getAsJsonArray("from");
                        var high = element.getAsJsonArray("to");
                        Vec3 centre = rotate((low.get(0).getAsDouble() + high.get(0).getAsDouble()) / 32,
                                (low.get(2).getAsDouble() + high.get(2).getAsDouble()) / 32, facing);
                        double aisleToLeft = (0.5 - centre.x) * travel.getStepZ()
                                - (0.5 - centre.z) * travel.getStepX();
                        assertTrue(aisleToLeft > 0.3,
                                model + " " + facing + " " + element.get("name").getAsString());
                        checked++;
                    }
                    assertEquals(5, checked);
                }
            }
        }
    }

    @Test
    void slopingValidatorDiscHasAnUpperBlockHitShape() {
        VoxelShape shape = whole("ticket_processor_top_base", Direction.NORTH);
        var hit = shape.clip(new Vec3(0.6, 1.05, 1), new Vec3(0.6, 1.05, 0.3), BlockPos.ZERO);
        assertNotNull(hit);
        assertTrue(hit.getLocation().y > 1);
        assertFalse(DeviceModelShapes.shape("ticket_processor_top_base", Direction.NORTH, true).isEmpty());
        assertTrue(DeviceModelShapes.shape("bus_reader_head", Direction.NORTH, true).isEmpty());
    }

    @Test
    void validatorIsASolidWaistHighColumnAndTheBusHeadIsCompact() {
        List<DeviceModelGeometry.Box> column = DeviceModelGeometry.boxes("ticket_processor_top_base");
        assertTrue(column.stream().anyMatch(b -> b.x2()-b.x1() >= 6.3 && b.y2()-b.y1() >= 12));
        double height = column.stream().mapToDouble(DeviceModelGeometry.Box::y2).max().orElseThrow();
        assertTrue(height >= 17 && height <= 19);
        assertTrue(DeviceModelGeometry.boxes("bus_reader_head").stream().allMatch(b -> b.y2() <= 16));
    }

    @Test
    void validatorUsesAUprightSlopingFrontInsteadOfAnOverhangingTable() throws Exception {
        var model = json(Path.of("src/main/resources/assets/uk-ticketing-mod/models/block/ticket_processor_top_base.json"));
        int checked = 0;
        for (var value : model.getAsJsonArray("elements")) {
            var element = value.getAsJsonObject();
            if (element.get("name").getAsString().equals("sloping reader face")) {
                assertEquals(-22.5, element.getAsJsonObject("rotation").get("angle").getAsDouble());
                assertEquals(element.getAsJsonArray("from").get(2), element.getAsJsonArray("to").get(2));
                assertTrue(element.getAsJsonObject("faces").has("south"));
                var low = element.getAsJsonArray("from"); var high = element.getAsJsonArray("to");
                assertEquals(1.6, (high.get(0).getAsDouble()-low.get(0).getAsDouble())
                        / (high.get(1).getAsDouble()-low.get(1).getAsDouble()), 1e-6);
                checked++;
            }
        }
        assertEquals(1, checked);
    }

    @Test
    void entryExitAndContinuationEntryKeepTheirPropertiesAndSharePhysicalGeometry() throws Exception {
        Path path = Path.of("src/main/resources/assets/uk-ticketing-mod/blockstates");
        JsonObject expected = json(path.resolve("entry_barrier.json"));
        assertEquals(expected, json(path.resolve("continuation_entry_barrier.json")));
        assertEquals(8, expected.getAsJsonObject("variants").size());
        JsonObject exits = json(path.resolve("exit_barrier.json")).getAsJsonObject("variants");
        assertEquals(expected.getAsJsonObject("variants").keySet(), exits.keySet());
        for (var state : expected.getAsJsonObject("variants").entrySet()) {
            var entry = state.getValue().getAsJsonObject();
            var exit = exits.getAsJsonObject(state.getKey());
            String parent = entry.get("model").getAsString();
            assertEquals(parent.replace("block/uk_barrier_", "block/uk_exit_barrier_"), exit.get("model").getAsString());
            var child = json(Path.of("src/main/resources/assets/uk-ticketing-mod/models/"
                    + exit.get("model").getAsString().split(":")[1] + ".json"));
            assertEquals(parent, child.get("parent").getAsString());
            assertFalse(child.has("elements"), "Exit changes notice side, not physics");
            assertEquals("uk-ticketing-mod:block/device_notice", child.getAsJsonObject("textures")
                    .get("reverse_penalty").getAsString());
        }
    }

    @Test
    void directionRoundelsAreOnCabinetEndsAndThereAreNoSeparatePosts() throws Exception {
        for (String model : List.of("uk_barrier_closed", "uk_barrier_open")) {
            var elements = json(Path.of("src/main/resources/assets/uk-ticketing-mod/models/block/" + model + ".json"))
                    .getAsJsonArray("elements");
            int checked = 0;
            for (var value : elements) {
                var element = value.getAsJsonObject();
                String name = element.get("name").getAsString();
                assertFalse(name.endsWith(" post") || name.contains("direction pod"));
                if (name.equals("approach direction roundel")) {
                    assertEquals("#direction", element.getAsJsonObject("faces").getAsJsonObject("south")
                            .get("texture").getAsString());
                    checked++;
                } else if (name.equals("reverse direction roundel")) {
                    assertEquals("#reverse_direction", element.getAsJsonObject("faces").getAsJsonObject("north")
                            .get("texture").getAsString());
                    checked++;
                }
            }
            assertEquals(2, checked);
        }
    }

    @Test
    void statusLampGeometryComesFromTheActualReaderFaces() {
        for (String model : List.of("uk_barrier_closed", "uk_barrier_open", "ticket_processor_top_base", "bus_reader_head")) {
            var quad = DeviceModelGeometry.indicatorQuad(model);
            assertEquals(4, quad.size());
            assertTrue(quad.stream().allMatch(p -> Double.isFinite(p.x()) && Double.isFinite(p.y()) && Double.isFinite(p.z())));
            assertTrue(quad.stream().allMatch(p -> p.y() > 0 && p.y() < 24));
            if (model.startsWith("uk_barrier_")) {
                assertTrue(quad.stream().allMatch(p -> p.x() > 13 && p.x() < 16));
            }
        }
        assertEquals(DeviceModelGeometry.indicatorQuad("uk_barrier_closed"),
                DeviceModelGeometry.indicatorQuad("uk_barrier_open"));
    }

    private static VoxelShape whole(String model, Direction facing) {
        return Shapes.or(DeviceModelShapes.shape(model, facing, false),
                DeviceModelShapes.shape(model, facing, true).move(0, 1, 0));
    }

    private static VoxelShape collision(String model, Direction facing) {
        return Shapes.or(DeviceModelShapes.collision(model, facing, false),
                DeviceModelShapes.collision(model, facing, true).move(0, 1, 0));
    }

    private static Vec3 rotate(double x, double z, Direction facing) {
        return switch (facing) {
            case NORTH -> new Vec3(x, 0, z);
            case SOUTH -> new Vec3(1-x, 0, 1-z);
            case WEST -> new Vec3(z, 0, 1-x);
            case EAST -> new Vec3(1-z, 0, x);
            default -> throw new IllegalArgumentException();
        };
    }

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
