package uk.co.nemoshu.uk_ticketing_mod;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.command.TestOysterCardCommand;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlockEntities;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlocks;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModGameRules;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModItems;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModScreenHandlers;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModSounds;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.DeviceConfigurationPayloads;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.PomPayloads;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.web.MinecraftWebServerLifecycle;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class UKTicketingMod implements ModInitializer {
    public static final String MOD_ID = "uk-ticketing-mod";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ModGameRules.register();
        uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModDataComponents.register();
        ModItems.register();
        ModBlocks.register();
        ModBlockEntities.register();
        ModScreenHandlers.register();
        ModSounds.register();
        PomPayloads.registerServer();
        DeviceConfigurationPayloads.registerServer();
        TestOysterCardCommand.register();
        MinecraftWebServerLifecycle.register();
        LOGGER.info("UK Ticketing Mod loaded");
    }
}
