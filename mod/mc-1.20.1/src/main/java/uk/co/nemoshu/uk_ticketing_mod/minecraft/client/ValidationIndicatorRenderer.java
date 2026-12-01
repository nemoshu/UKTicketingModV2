package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.AbstractValidationDeviceBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.DeviceModelGeometry;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.presentation.ValidationIndicatorPresentation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

public final class ValidationIndicatorRenderer implements BlockEntityRenderer<ValidationDeviceBlockEntity> {
    public ValidationIndicatorRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(ValidationDeviceBlockEntity device, float tickDelta, PoseStack matrices,
                       MultiBufferSource consumers, int light, int overlay) {
        var state = device.getBlockState();
        if (!(state.getBlock() instanceof AbstractValidationDeviceBlock block)) return;
        var indicator = device.indicatorState();
        if (indicator == ValidationIndicatorPresentation.State.OFF) return;
        int rgb = indicator.rgb();
        var vertices = consumers.getBuffer(RenderType.debugQuads());
        var matrix = matrices.last().pose();
        Direction facing = state.getValue(AbstractValidationDeviceBlock.FACING);
        for (var point : DeviceModelGeometry.indicatorQuad(block.modelName(state))) {
            double x = point.x()/16, y = point.y()/16, z = point.z()/16;
            double X = switch (facing) {
                case NORTH -> x;
                case SOUTH -> 1-x;
                case EAST -> 1-z;
                case WEST -> z;
                default -> throw new IllegalStateException();
            };
            double Z = switch (facing) {
                case NORTH -> z;
                case SOUTH -> 1-z;
                case EAST -> x;
                case WEST -> 1-x;
                default -> throw new IllegalStateException();
            };
            // Position-colour quads are unlit: an active LED stays visible in
            // shade without emitting artificial light into the world.
            vertices.vertex(matrix, (float)X, (float)y, (float)Z)
                    .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, 255).endVertex();
        }
    }

    @Override
    public boolean shouldRenderOffScreen(ValidationDeviceBlockEntity device) {
        return true;
    }
}
