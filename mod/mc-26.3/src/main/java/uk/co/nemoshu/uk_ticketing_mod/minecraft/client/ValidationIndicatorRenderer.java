package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.AbstractValidationDeviceBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.DeviceModelGeometry;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.presentation.ValidationIndicatorPresentation;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class ValidationIndicatorRenderer implements BlockEntityRenderer<ValidationDeviceBlockEntity, ValidationIndicatorRenderer.State> {
    public static final class State extends BlockEntityRenderState {
        private List<Vec3> quad = List.of();
        private int color;
    }

    public ValidationIndicatorRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ValidationDeviceBlockEntity device, State state, float delta,
                                   Vec3 camera, ModelFeatureRenderer.CrumblingOverlay overlay) {
        BlockEntityRenderer.super.extractRenderState(device, state, delta, camera, overlay);
        state.quad = List.of();
        var blockState = device.getBlockState();
        if (!(blockState.getBlock() instanceof AbstractValidationDeviceBlock block)) return;
        var indicator = device.indicatorState();
        if (indicator == ValidationIndicatorPresentation.State.OFF) return;
        state.color = 0xff000000 | indicator.rgb();
        Direction facing = blockState.getValue(AbstractValidationDeviceBlock.FACING);
        state.quad = DeviceModelGeometry.indicatorQuad(block.modelName(blockState)).stream().map(point -> {
            double x = point.x() / 16, y = point.y() / 16, z = point.z() / 16;
            double rotatedX = switch (facing) {
                case NORTH -> x;
                case SOUTH -> 1-x;
                case EAST -> 1-z;
                case WEST -> z;
                default -> throw new IllegalStateException();
            };
            double rotatedZ = switch (facing) {
                case NORTH -> z;
                case SOUTH -> 1-z;
                case EAST -> x;
                case WEST -> 1-x;
                default -> throw new IllegalStateException();
            };
            return new Vec3(rotatedX, y, rotatedZ);
        }).toList();
    }

    @Override
    public void submit(State state, PoseStack matrices, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.quad.isEmpty()) return;
        var quad = state.quad;
        int color = state.color;
        // Submission captures extracted values, never the live block entity.
        collector.submitCustomGeometry(matrices, RenderTypes.debugQuads(), (pose, vertices) -> {
            for (Vec3 point : quad) {
                vertices.addVertex(pose.pose(), (float)point.x, (float)point.y, (float)point.z).setColor(color);
            }
        });
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }
}
