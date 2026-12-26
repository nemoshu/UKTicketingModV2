package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.PassengerOperatedMachineBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.MinecraftPomService;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomOperationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class PomPayloads {
    public static final CustomPacketPayload.Type<Command> COMMAND = new CustomPacketPayload.Type<>(UKTicketingMod.id("pom_command"));
    public static final CustomPacketPayload.Type<Result> RESULT = new CustomPacketPayload.Type<>(UKTicketingMod.id("pom_result"));

    public record Command(BlockPos pos, String action, String value) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, Command> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeBlockPos(value.pos());
                    buf.writeUtf(value.action(), 64);
                    buf.writeUtf(value.value(), PomSnapshot.commandValueLimit(value.action()));
                }, buf -> {
                    BlockPos pos = buf.readBlockPos();
                    String action = buf.readUtf(64);
                    return new Command(pos, action, buf.readUtf(PomSnapshot.commandValueLimit(action)));
                });

        @Override
        public Type<Command> type() { return COMMAND; }
    }

    public record Result(boolean success, String message, Optional<PomSnapshot> snapshot) implements CustomPacketPayload {
        public static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeBoolean(value.success());
                    buf.writeUtf(value.message());
                    buf.writeBoolean(value.snapshot().isPresent());
                    value.snapshot().ifPresent(snapshot -> PomScreenHandler.writeSnapshot(buf, snapshot));
                }, buf -> new Result(buf.readBoolean(), buf.readUtf(), buf.readBoolean()
                        ? Optional.of(PomScreenHandler.readSnapshot(buf)) : Optional.empty()));

        @Override
        public Type<Result> type() { return RESULT; }
    }

    private PomPayloads() {
    }

    public static void registerServer() {
        PayloadTypeRegistry.serverboundPlay().register(COMMAND, Command.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RESULT, Result.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(COMMAND, (payload, context) ->
                context.server().execute(() -> handleCommand(context.player(), payload.pos(), payload.action(), payload.value())));
    }

    private static void handleCommand(ServerPlayer player, BlockPos pos, String action, String value) {
        if (!(player.containerMenu instanceof PomScreenHandler screenHandler)
                || !screenHandler.pos().equals(pos) || !screenHandler.stillValid(player)) {
            sendResult(player, PomOperationResult.failure("POM interaction is no longer valid."));
            return;
        }
        MinecraftPomService pomService = ServerTicketingServices.forServer(player.level().getServer()).pomService();
        StationId station = player.level().getBlockEntity(pos) instanceof PassengerOperatedMachineBlockEntity machine
                ? machine.stationId().orElse(null) : null;
        if (!action.equals("confirm_travelcard") && !action.equals("cancel_travelcard")) {
            screenHandler.clearPendingTravelcardQuote();
        }
        PomOperationResult result = switch (action) {
            case "issue" -> pomService.issueCard(player, value, station);
            case "top_up" -> pomService.topUp(player, value, station);
            case "balance" -> pomService.showBalance(player.getMainHandItem());
            case "history" -> pomService.showHistory(player);
            case "preview_travelcard" -> pomService.previewTravelcardProduct(player, screenHandler, value);
            case "confirm_travelcard" -> pomService.confirmTravelcardProduct(player, screenHandler);
            case "cancel_travelcard" -> pomService.cancelTravelcardProduct(player, screenHandler);
            case "authenticate" -> pomService.authenticateAdmin(player);
            case "refund" -> pomService.refund(player, value);
            case "concession" -> pomService.setConcessionClass(player, value);
            default -> PomOperationResult.failure("Unknown POM command.");
        };
        sendResult(player, result);
    }

    private static void sendResult(ServerPlayer player, PomOperationResult result) {
        if (ServerPlayNetworking.canSend(player, RESULT)) {
            ServerPlayNetworking.send(player, new Result(result.success(), result.displayText(), result.snapshot()));
        } else {
            player.sendSystemMessage(Component.literal(result.displayText()), false);
        }
    }
}
