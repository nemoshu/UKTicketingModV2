package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.PassengerOperatedMachineBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.MinecraftPomService;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomOperationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class PomPayloads {
    public static final ResourceLocation COMMAND = UKTicketingMod.id("pom_command");
    public static final ResourceLocation RESULT = UKTicketingMod.id("pom_result");

    private PomPayloads() {
    }

    public record Command(BlockPos pos, String action, String value) {
        public void write(FriendlyByteBuf buf) {
            buf.writeBlockPos(pos);
            buf.writeUtf(action, 64);
            buf.writeUtf(value, PomSnapshot.commandValueLimit(action));
        }

        static Command read(FriendlyByteBuf buf) {
            BlockPos pos = buf.readBlockPos();
            String action = buf.readUtf(64);
            return new Command(pos, action, buf.readUtf(PomSnapshot.commandValueLimit(action)));
        }
    }

    public static void registerServer() {
        ServerPlayNetworking.registerGlobalReceiver(COMMAND, (server, player, handler, buf, responseSender) -> {
            Command command = Command.read(buf);
            server.execute(() -> handleCommand(player, command.pos(), command.action(), command.value()));
        });
    }

    private static void handleCommand(ServerPlayer player, BlockPos pos, String action, String value) {
        if (!(player.containerMenu instanceof PomScreenHandler screenHandler)
                || !screenHandler.pos().equals(pos) || !screenHandler.stillValid(player)) {
            sendResult(player, PomOperationResult.failure("POM interaction is no longer valid."));
            return;
        }
        MinecraftPomService pomService = ServerTicketingServices.forServer(player.getServer()).pomService();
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
            FriendlyByteBuf buf = PacketByteBufs.create();
            buf.writeBoolean(result.success());
            buf.writeUtf(result.displayText());
            buf.writeBoolean(result.snapshot().isPresent());
            result.snapshot().ifPresent(snapshot -> PomScreenHandler.writeSnapshot(buf, snapshot));
            ServerPlayNetworking.send(player, RESULT, buf);
        } else {
            player.displayClientMessage(Component.literal(result.displayText()), false);
        }
    }
}
