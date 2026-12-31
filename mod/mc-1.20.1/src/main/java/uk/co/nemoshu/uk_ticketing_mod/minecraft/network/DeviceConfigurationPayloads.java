package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.DeviceConfigurationScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ValidationDeviceBindingResolver;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminPublishedFareDataReferences;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.time.Instant;
import java.util.Optional;

public final class DeviceConfigurationPayloads {
    public static final int MAX_TEXT_LENGTH = 128;
    public static final int MAX_IDENTIFIER_LENGTH = 32_767;
    public static final ResourceLocation SAVE = UKTicketingMod.id("device_config_save");
    public static final ResourceLocation RESULT = UKTicketingMod.id("device_config_result");

    private DeviceConfigurationPayloads() {
    }

    public static void writeConfigurationNumber(FriendlyByteBuf buf, String number) {
        buf.writeUtf(number, MAX_IDENTIFIER_LENGTH);
    }

    static String readConfigurationNumber(FriendlyByteBuf buf) {
        return buf.readUtf(MAX_IDENTIFIER_LENGTH);
    }

    // This version bounds the entire serverbound custom payload in bytes.
    public static boolean fitsSavePacket(FriendlyByteBuf buf) {
        return buf.readableBytes() <= 32_767;
    }

    public static void registerServer() {
        ServerPlayNetworking.registerGlobalReceiver(SAVE, (server, player, handler, buf, responseSender) -> {
            BlockPos pos = buf.readBlockPos();
            String mode = buf.readUtf(MAX_TEXT_LENGTH);
            String stationId = buf.readUtf(MAX_TEXT_LENGTH);
            String label = buf.readUtf(MAX_TEXT_LENGTH);
            boolean acceptsOyster = buf.readBoolean();
            String busId = buf.readUtf(MAX_TEXT_LENGTH);
            String routeId = buf.readUtf(MAX_TEXT_LENGTH);
            String driverSessionId = buf.readUtf(MAX_TEXT_LENGTH);
            String farewiseJourneyId = buf.readUtf(MAX_TEXT_LENGTH);
            String configurationNumber = readConfigurationNumber(buf);
            server.execute(() -> save(
                    player,
                    pos,
                    mode,
                    stationId,
                    label,
                    acceptsOyster,
                    busId,
                    routeId,
                    driverSessionId,
                    farewiseJourneyId,
                    configurationNumber
            ));
        });
    }

    private static void save(
            ServerPlayer player,
            BlockPos pos,
            String mode,
            String stationId,
            String label,
            boolean acceptsOyster,
            String busId,
            String routeId,
            String driverSessionId,
            String farewiseJourneyId,
            String configurationNumber
    ) {
        if (!player.hasPermissions(2)) {
            sendResult(player, false, "Device configuration requires operator permission.");
            return;
        }
        if (!(player.containerMenu instanceof DeviceConfigurationScreenHandler screenHandler)
                || !screenHandler.pos().equals(pos)) {
            sendResult(player, false, "Device configuration screen is no longer valid.");
            return;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(pos);
        if (!(blockEntity instanceof ValidationDeviceBlockEntity device)) {
            sendResult(player, false, "No validation device found at this position.");
            return;
        }
        Optional<String> bindingNumber = optionalConfigurationNumber(configurationNumber);
        if (bindingNumber.isPresent()) {
            try {
                new ValidationDeviceBindingResolver(
                        ServerTicketingServices.forServer(player.getServer()).validationDeviceConfigurationRepository()
                ).bind(device.form(), bindingNumber.get(), device::applyConfiguration);
                sendResult(player, true, bindingConfirmation(bindingNumber.get()), device);
            } catch (IllegalArgumentException exception) {
                sendResult(player, false, exception.getMessage());
            }
            return;
        }
        Optional<ValidationDeviceMode> requestedMode = ValidationDeviceMode.parse(mode);
        if (requestedMode.isEmpty()) {
            sendResult(player, false, "Unknown device mode.");
            return;
        }
        if (!requestedMode.get().isAllowedFor(device.form())) {
            sendResult(player, false, "Mode is not valid for this device form.");
            return;
        }
        Optional<BusJourneyContext> busContext;
        try {
            busContext = busContext(busId, routeId, driverSessionId, farewiseJourneyId);
        } catch (IllegalArgumentException exception) {
            sendResult(player, false, exception.getMessage());
            return;
        }
        if (device.form() != ValidationDeviceForm.BUS_READER) {
            try {
                requireLocalStation(device.form(), stationId,
                        ServerTicketingServices.forServer(player.getServer()).webServices()
                                .adminPublishedFareDataReferences().references(Instant.now()));
            } catch (IllegalArgumentException exception) {
                sendResult(player, false, exception.getMessage());
                return;
            }
        }
        device.configure(
                requestedMode.get(),
                stationId.isBlank() ? Optional.empty() : Optional.of(new StationId(stationId.trim())),
                acceptsOyster,
                busContext,
                label,
                Optional.empty()
        );
        sendResult(player, true, "Device configuration saved.", device);
    }

    static void requireLocalStation(ValidationDeviceForm form, String stationId,
                                    AdminPublishedFareDataReferences.References references) {
        if (form != ValidationDeviceForm.BUS_READER) {
            references.requireStation(stationId);
        }
    }

    private static Optional<String> optionalConfigurationNumber(String configurationNumber) {
        return configurationNumber == null || configurationNumber.isBlank()
                ? Optional.empty()
                : Optional.of(configurationNumber.trim());
    }

    private static Optional<BusJourneyContext> busContext(
            String busId,
            String routeId,
            String driverSessionId,
            String farewiseJourneyId
    ) {
        if (busId.isBlank() && routeId.isBlank() && driverSessionId.isBlank() && farewiseJourneyId.isBlank()) {
            return Optional.empty();
        }
        if (busId.isBlank() || routeId.isBlank() || driverSessionId.isBlank() || farewiseJourneyId.isBlank()) {
            throw new IllegalArgumentException("Bus context requires bus, route, driver-session, and farewise journey identifiers.");
        }
        return Optional.of(new BusJourneyContext(
                busId.trim(),
                new RouteId(routeId.trim()),
                driverSessionId.trim(),
                farewiseJourneyId.trim()
        ));
    }

    private static void sendResult(ServerPlayer player, boolean success, String message) {
        sendResult(player, success, message, null);
    }

    private static void sendResult(ServerPlayer player, boolean success, String message,
                                   ValidationDeviceBlockEntity device) {
        player.displayClientMessage(Component.literal(message), false);
        if (ServerPlayNetworking.canSend(player, RESULT)) {
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeBoolean(success);
            buf.writeUtf(message);
            buf.writeBoolean(device != null);
            if (device != null) {
                writeEffectiveConfiguration(buf, new EffectiveConfiguration(
                        device.mode().name(),
                        device.stationId().map(StationId::value).orElse(""),
                        device.busJourneyContext().map(BusJourneyContext::busId).orElse(""),
                        device.busJourneyContext().map(value -> value.routeId().value()).orElse("")
                ));
            }
            ServerPlayNetworking.send(player, RESULT, buf);
        }
    }

    static String bindingConfirmation(String number) {
        // Keep the confirmation within the message limit even for a full-length identifier.
        return number.length() <= MAX_TEXT_LENGTH
                ? "Device bound to configuration " + number + "."
                : "Device bound to configuration.";
    }

    public static void writeEffectiveConfiguration(FriendlyByteBuf buf, EffectiveConfiguration value) {
        buf.writeUtf(value.mode());
        buf.writeUtf(value.stationId());
        buf.writeUtf(value.busId());
        buf.writeUtf(value.routeId());
    }

    public static EffectiveConfiguration readEffectiveConfiguration(FriendlyByteBuf buf) {
        return new EffectiveConfiguration(
                buf.readUtf(MAX_TEXT_LENGTH),
                buf.readUtf(MAX_IDENTIFIER_LENGTH),
                buf.readUtf(MAX_IDENTIFIER_LENGTH),
                buf.readUtf(MAX_IDENTIFIER_LENGTH)
        );
    }

    public record EffectiveConfiguration(String mode, String stationId, String busId, String routeId) {
    }
}
