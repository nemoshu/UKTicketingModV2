package uk.co.nemoshu.uk_ticketing_mod.minecraft.screen;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModScreenHandlers;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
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

    public record OpeningData(BlockPos pos, String form, String currentMode, boolean modeValid,
                              List<String> allowedModes, String stationId, String label, boolean acceptsOyster,
                              String busId, String busRouteId, String driverSessionId, String farewiseJourneyId,
                              String configurationNumber) {
        public OpeningData { allowedModes = List.copyOf(allowedModes); }

        public static final StreamCodec<RegistryFriendlyByteBuf, OpeningData> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeBlockPos(value.pos());
                    buf.writeUtf(value.form());
                    buf.writeUtf(value.currentMode());
                    buf.writeBoolean(value.modeValid());
                    writeAllowedModes(buf, value.allowedModes());
                    buf.writeUtf(value.stationId());
                    buf.writeUtf(value.label());
                    buf.writeBoolean(value.acceptsOyster());
                    buf.writeUtf(value.busId());
                    buf.writeUtf(value.busRouteId());
                    buf.writeUtf(value.driverSessionId());
                    buf.writeUtf(value.farewiseJourneyId());
                    buf.writeUtf(value.configurationNumber());
                }, buf -> new OpeningData(buf.readBlockPos(), buf.readUtf(), buf.readUtf(), buf.readBoolean(),
                        readAllowedModes(buf), buf.readUtf(), buf.readUtf(), buf.readBoolean(), buf.readUtf(),
                        buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf()));
    }

    public DeviceConfigurationScreenHandler(int syncId, Inventory inventory, OpeningData data) {
        this(syncId, inventory, data.pos(), data.form(), data.currentMode(), data.modeValid(), data.allowedModes(),
                data.stationId(), data.label(), data.acceptsOyster(), data.busId(), data.busRouteId(),
                data.driverSessionId(), data.farewiseJourneyId(), data.configurationNumber());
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

    public static ExtendedScreenHandlerFactory<OpeningData> factory(ValidationDeviceBlockEntity entity) {
        return new ExtendedScreenHandlerFactory<>() {
            @Override
            public OpeningData getScreenOpeningData(ServerPlayer player) {
                return new OpeningData(entity.getBlockPos(), entity.form().name(), entity.mode().name(), entity.validMode(),
                        entity.allowedModes().stream().map(Enum::name).toList(),
                        entity.stationId().map(uk.co.nemoshu.uk_ticketing_mod.core.common.StationId::value).orElse(""),
                        entity.displayLabel(), entity.acceptsOyster(),
                        entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::busId).orElse(""),
                        entity.busJourneyContext().map(value -> value.routeId().value()).orElse(""),
                        entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::driverSessionId).orElse(""),
                        entity.busJourneyContext().map(uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext::farewiseJourneyId).orElse(""),
                        entity.configurationNumber().orElse(""));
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
        if (count < 0 || count > buf.readableBytes()) {
            throw new IllegalArgumentException("invalid allowed-mode count");
        }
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
