package uk.co.nemoshu.uk_ticketing_mod.minecraft.screen;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModScreenHandlers;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

public final class DeviceConfigurationScreenHandler extends AbstractContainerMenu {
    private final BlockPos pos;
    private final String form;
    private final String currentMode;
    private final boolean modeValid;
    private final List<String> allowedModes;
    private final String stationId;
    private final String label;
    private final boolean acceptsOyster;
    private final String busId;
    private final String busRouteId;
    private final String driverSessionId;
    private final String farewiseJourneyId;
    private final String configurationNumber;

    public DeviceConfigurationScreenHandler(int syncId, Inventory inventory, FriendlyByteBuf buf) {
        this(
                syncId,
                inventory,
                buf.readBlockPos(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readBoolean(),
                readAllowedModes(buf),
                buf.readUtf(),
                buf.readUtf(),
                buf.readBoolean(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readUtf(),
                buf.readUtf()
        );
    }

    public DeviceConfigurationScreenHandler(
            int syncId,
            Inventory inventory,
            BlockPos pos,
            String form,
            String currentMode,
            boolean modeValid,
            List<String> allowedModes,
            String stationId,
            String label,
            boolean acceptsOyster,
            String busId,
            String busRouteId,
            String driverSessionId,
            String farewiseJourneyId,
            String configurationNumber
    ) {
        super(ModScreenHandlers.DEVICE_CONFIGURATION, syncId);
        this.pos = pos;
        this.form = form;
        this.currentMode = currentMode;
        this.modeValid = modeValid;
        this.allowedModes = List.copyOf(allowedModes);
        this.stationId = stationId;
        this.label = label;
        this.acceptsOyster = acceptsOyster;
        this.busId = busId;
        this.busRouteId = busRouteId;
        this.driverSessionId = driverSessionId;
        this.farewiseJourneyId = farewiseJourneyId;
        this.configurationNumber = configurationNumber;
    }

    public BlockPos pos() {
        return pos;
    }

    public String form() {
        return form;
    }

    public String currentMode() {
        return currentMode;
    }

    public boolean modeValid() {
        return modeValid;
    }

    public List<String> allowedModes() {
        return allowedModes;
    }

    public String stationId() {
        return stationId;
    }

    public String label() {
        return label;
    }

    public boolean acceptsOyster() {
        return acceptsOyster;
    }

    public String busId() {
        return busId;
    }

    public String busRouteId() {
        return busRouteId;
    }

    public String driverSessionId() {
        return driverSessionId;
    }

    public String farewiseJourneyId() {
        return farewiseJourneyId;
    }

    public String configurationNumber() {
        return configurationNumber;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof ValidationDeviceBlockEntity
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    public static ExtendedScreenHandlerFactory factory(ValidationDeviceBlockEntity entity) {
        return new ExtendedScreenHandlerFactory() {
            @Override
            public void writeScreenOpeningData(ServerPlayer player, FriendlyByteBuf buf) {
                buf.writeBlockPos(entity.getBlockPos());
                buf.writeUtf(entity.form().name());
                buf.writeUtf(entity.mode().name());
                buf.writeBoolean(entity.validMode());
                writeAllowedModes(buf, entity.allowedModes().stream().map(Enum::name).toList());
                buf.writeUtf(entity.stationId().map(uk.co.nemoshu.uk_ticketing_mod.core.common.StationId::value).orElse(""));
                buf.writeUtf(entity.displayLabel());
                buf.writeBoolean(entity.acceptsOyster());
                buf.writeUtf(entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::busId).orElse(""));
                buf.writeUtf(entity.busJourneyContext().map(value -> value.routeId().value()).orElse(""));
                buf.writeUtf(entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::driverSessionId).orElse(""));
                buf.writeUtf(entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::farewiseJourneyId).orElse(""));
                buf.writeUtf(entity.configurationNumber().orElse(""));
            }

            @Override
            public Component getDisplayName() {
                return Component.literal("Device Configuration");
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
                return new DeviceConfigurationScreenHandler(
                        syncId,
                        playerInventory,
                        entity.getBlockPos(),
                        entity.form().name(),
                        entity.mode().name(),
                        entity.validMode(),
                        entity.allowedModes().stream().map(Enum::name).toList(),
                        entity.stationId().map(uk.co.nemoshu.uk_ticketing_mod.core.common.StationId::value).orElse(""),
                        entity.displayLabel(),
                        entity.acceptsOyster(),
                        entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::busId).orElse(""),
                        entity.busJourneyContext().map(value -> value.routeId().value()).orElse(""),
                        entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::driverSessionId).orElse(""),
                        entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::farewiseJourneyId).orElse(""),
                        entity.configurationNumber().orElse("")
                );
            }
        };
    }

    private static List<String> readAllowedModes(FriendlyByteBuf buf) {
        int count = buf.readInt();
        List<String> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(buf.readUtf());
        }
        return result;
    }

    private static void writeAllowedModes(FriendlyByteBuf buf, List<String> allowedModes) {
        buf.writeInt(allowedModes.size());
        for (String mode : allowedModes) {
            buf.writeUtf(mode);
        }
    }
}
