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
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import java.util.Optional;

public final class UKTicketingModClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(ModBlockEntities.VALIDATION_DEVICE, ValidationIndicatorRenderer::new);
        MenuScreens.register(ModScreenHandlers.POM, PomScreen::new);
        MenuScreens.register(ModScreenHandlers.DEVICE_CONFIGURATION, DeviceConfigurationScreen::new);
        ClientPlayNetworking.registerGlobalReceiver(PomPayloads.RESULT, (payload, context) -> {
            var client = context.client();
            client.execute(() -> {
                if (client.gui.screen() instanceof PomScreen screen) {
                    screen.applyResult(payload.success(), payload.message(), payload.snapshot());
                }
            });
        });
        ClientPlayNetworking.registerGlobalReceiver(DeviceConfigurationPayloads.RESULT, (payload, context) -> {
            var client = context.client();
            client.execute(() -> {
                if (client.gui.screen() instanceof DeviceConfigurationScreen screen) {
                    screen.setStatus(payload.success(), payload.message(), payload.effective());
                }
            });
        });
    }
}
