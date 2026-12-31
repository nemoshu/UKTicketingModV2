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
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.time.Instant;
import java.util.Optional;

public final class DeviceConfigurationPayloads {
    public static final int MAX_TEXT_LENGTH = 128;
    public static final int MAX_IDENTIFIER_LENGTH = 32_767;
    public static final CustomPacketPayload.Type<Save> SAVE = new CustomPacketPayload.Type<>(UKTicketingMod.id("device_config_save"));
    public static final CustomPacketPayload.Type<Result> RESULT = new CustomPacketPayload.Type<>(UKTicketingMod.id("device_config_result"));

    public record Save(BlockPos pos, String mode, String stationId, String label, boolean acceptsOyster,
                       String busId, String routeId, String driverSessionId, String farewiseJourneyId,
                       String configurationNumber) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, Save> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeBlockPos(value.pos());
                    buf.writeUtf(value.mode(), MAX_TEXT_LENGTH);
                    buf.writeUtf(value.stationId(), MAX_TEXT_LENGTH);
                    buf.writeUtf(value.label(), MAX_TEXT_LENGTH);
                    buf.writeBoolean(value.acceptsOyster());
                    buf.writeUtf(value.busId(), MAX_TEXT_LENGTH);
                    buf.writeUtf(value.routeId(), MAX_TEXT_LENGTH);
                    buf.writeUtf(value.driverSessionId(), MAX_TEXT_LENGTH);
                    buf.writeUtf(value.farewiseJourneyId(), MAX_TEXT_LENGTH);
                    buf.writeUtf(value.configurationNumber(), MAX_IDENTIFIER_LENGTH);
                }, buf -> new Save(buf.readBlockPos(), buf.readUtf(MAX_TEXT_LENGTH),
                        buf.readUtf(MAX_TEXT_LENGTH), buf.readUtf(MAX_TEXT_LENGTH), buf.readBoolean(),
                        buf.readUtf(MAX_TEXT_LENGTH), buf.readUtf(MAX_TEXT_LENGTH), buf.readUtf(MAX_TEXT_LENGTH),
                        buf.readUtf(MAX_TEXT_LENGTH), buf.readUtf(MAX_IDENTIFIER_LENGTH)));

        public boolean fitsSavePacket() {
            // Measure the full encoded body, including UTF-8 bytes and length prefixes.
            // This codec uses only positions, strings and a flag, with no registry lookups.
            var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
            try {
                CODEC.encode(buf, this);
                return buf.readableBytes() <= 32_767;
            } finally {
                buf.release();
            }
        }

        @Override
        public Type<Save> type() { return SAVE; }
    }

    public record Result(boolean success, String message, Optional<EffectiveConfiguration> effective)
            implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeBoolean(value.success());
                    buf.writeUtf(value.message());
                    buf.writeBoolean(value.effective().isPresent());
                    value.effective().ifPresent(config -> writeEffectiveConfiguration(buf, config));
                }, buf -> new Result(buf.readBoolean(), buf.readUtf(), buf.readBoolean()
                        ? Optional.of(readEffectiveConfiguration(buf)) : Optional.empty()));

        @Override
        public Type<Result> type() { return RESULT; }
    }

    private DeviceConfigurationPayloads() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.serverboundPlay().register(SAVE, Save.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RESULT, Result.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SAVE, (payload, context) ->
                context.server().execute(() -> save(context.player(), payload.pos(), payload.mode(),
                        payload.stationId(), payload.label(), payload.acceptsOyster(), payload.busId(),
                        payload.routeId(), payload.driverSessionId(), payload.farewiseJourneyId(), payload.configurationNumber())));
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
        if (!player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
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
                        ServerTicketingServices.forServer(player.level().getServer()).validationDeviceConfigurationRepository()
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
                        ServerTicketingServices.forServer(player.level().getServer()).webServices()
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
        player.sendSystemMessage(Component.literal(message), false);
        if (ServerPlayNetworking.canSend(player, RESULT)) {
            Optional<EffectiveConfiguration> effective = device == null ? Optional.empty()
                    : Optional.of(new EffectiveConfiguration(
                        device.mode().name(),
                        device.stationId().map(StationId::value).orElse(""),
                        device.busJourneyContext().map(BusJourneyContext::busId).orElse(""),
                        device.busJourneyContext().map(value -> value.routeId().value()).orElse("")
                ));
            ServerPlayNetworking.send(player, new Result(success, message, effective));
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
