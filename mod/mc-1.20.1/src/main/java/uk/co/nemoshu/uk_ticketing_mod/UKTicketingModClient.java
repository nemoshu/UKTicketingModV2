package uk.co.nemoshu.uk_ticketing_mod;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.client.DeviceConfigurationScreen;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.client.PomScreen;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.client.ValidationIndicatorRenderer;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlockEntities;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.DeviceConfigurationPayloads;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.PomPayloads;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModScreenHandlers;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlocks;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.fabricmc.fabric.api.blockrenderlayer.v1.BlockRenderLayerMap;
import java.util.Optional;

public final class UKTicketingModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRenderers.register(ModBlockEntities.VALIDATION_DEVICE, ValidationIndicatorRenderer::new);
        BlockRenderLayerMap.INSTANCE.putBlocks(RenderType.cutout(),
                ModBlocks.STANDALONE_VALIDATOR, ModBlocks.CONTINUATION_EXIT_VALIDATOR,
                ModBlocks.PINK_READER, ModBlocks.BUS_READER, ModBlocks.TRAM_READER);
        MenuScreens.register(ModScreenHandlers.POM, PomScreen::new);
        MenuScreens.register(ModScreenHandlers.DEVICE_CONFIGURATION, DeviceConfigurationScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(PomPayloads.RESULT, (client, handler, buf, responseSender) -> {
            boolean success = buf.readBoolean();
            String message = buf.readUtf();
            Optional<PomSnapshot> snapshot = buf.readBoolean()
                    ? Optional.of(PomScreenHandler.readSnapshot(buf))
                    : Optional.empty();
            client.execute(() -> {
                if (client.screen instanceof PomScreen screen) {
                    screen.applyResult(success, message, snapshot);
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(DeviceConfigurationPayloads.RESULT, (client, handler, buf, responseSender) -> {
            boolean success = buf.readBoolean();
            String message = buf.readUtf();
            Optional<DeviceConfigurationPayloads.EffectiveConfiguration> effective = buf.readBoolean()
                    ? Optional.of(DeviceConfigurationPayloads.readEffectiveConfiguration(buf))
                    : Optional.empty();
            client.execute(() -> {
                if (client.screen instanceof DeviceConfigurationScreen screen) {
                    screen.setStatus(success, message, effective);
                }
            });
        });
    }
}
