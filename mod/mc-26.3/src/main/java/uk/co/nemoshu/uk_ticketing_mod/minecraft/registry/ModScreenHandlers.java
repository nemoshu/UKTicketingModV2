package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.DeviceConfigurationScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.inventory.MenuType;

public final class ModScreenHandlers {
    public static final MenuType<PomScreenHandler> POM = Registry.register(
            BuiltInRegistries.MENU,
            UKTicketingMod.id("pom"),
            new ExtendedMenuType<>(PomScreenHandler::new, PomScreenHandler.OpeningData.CODEC)
    );

    public static final MenuType<DeviceConfigurationScreenHandler> DEVICE_CONFIGURATION = Registry.register(
            BuiltInRegistries.MENU,
            UKTicketingMod.id("device_configuration"),
            new ExtendedMenuType<>(DeviceConfigurationScreenHandler::new, DeviceConfigurationScreenHandler.OpeningData.CODEC)
    );

    private ModScreenHandlers() {
    }

    public static void register() {
    }
}
