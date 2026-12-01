package uk.co.nemoshu.uk_ticketing_mod.minecraft.command;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.PassengerOperatedMachineBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.time.Instant;
import java.util.Optional;

import static com.mojang.brigadier.arguments.IntegerArgumentType.getInteger;
import static com.mojang.brigadier.arguments.IntegerArgumentType.integer;
import static com.mojang.brigadier.arguments.StringArgumentType.greedyString;
import static com.mojang.brigadier.arguments.StringArgumentType.getString;
import static com.mojang.brigadier.arguments.StringArgumentType.word;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

public final class TestOysterCardCommand {
    private static final int DEFAULT_BALANCE_PENCE = 5000;

    private TestOysterCardCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(literal("ukticketing")
                        .then(literal("test-card")
                                .then(argument("station", word())
                                        .executes(context -> issue(context, DEFAULT_BALANCE_PENCE))
                                        .then(argument("balancePence", integer(0))
                                                .executes(context -> issue(context, getInteger(context, "balancePence"))))))
                        .then(literal("pom-station")
                                .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                                .then(argument("pos", BlockPosArgument.blockPos())
                                        .then(argument("station", word())
                                                .executes(TestOysterCardCommand::setPomStation))))
                        .then(literal("travelcard-product")
                                .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                                .then(literal("add")
                                        .then(argument("id", word())
                                                .then(argument("minZone", integer(1))
                                                                .then(argument("maxZone", integer(1))
                                                                        .then(argument("validityDays", integer(1))
                                                                                .then(argument("farePence", integer(1))
                                                                                        .executes(TestOysterCardCommand::addTravelcardProduct))))))))
                        .then(literal("concession-class")
                                .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER))
                                .then(literal("add")
                                        .then(argument("id", word())
                                                .then(argument("label", word())
                                                        .then(argument("discountEntitlement", word())
                                                                .then(argument("validityDays", integer(0))
                                                                        .executes(TestOysterCardCommand::addConcessionClass)))))))
                        .then(literal("web-admin")
                                .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_OWNER))
                                .then(literal("add")
                                        .then(argument("username", word())
                                                .then(argument("password", greedyString())
                                                        .executes(TestOysterCardCommand::addWebAdmin))))))
        );
    }

    private static int issue(CommandContext<CommandSourceStack> context, int balancePence) {
        ServerPlayer player;
        try {
            player = context.getSource().getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException exception) {
            context.getSource().sendFailure(Component.literal("Only players can issue test Nautilus Cards."));
            return 0;
        }
        if (!player.isCreative() && !context.getSource().permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            context.getSource().sendFailure(Component.literal("Test Nautilus Cards require creative mode or operator permission."));
            return 0;
        }

        StationId station;
        try {
            station = station(context);
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
        ItemStack stack = ServerTicketingServices.forServer(context.getSource().getServer())
                .issueTestOysterCard(Money.ofPence(balancePence), station);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        context.getSource().sendSuccess(() -> Component.literal("Issued test Nautilus Card."), false);
        return 1;
    }

    private static int addTravelcardProduct(CommandContext<CommandSourceStack> context) {
        String id = getString(context, "id");
        int minZone = getInteger(context, "minZone");
        int maxZone = getInteger(context, "maxZone");
        int validityDays = getInteger(context, "validityDays");
        int farePence = getInteger(context, "farePence");
        if (maxZone <= minZone) {
            context.getSource().sendFailure(Component.literal("Travelcard products must cover at least two adjacent zones."));
            return 0;
        }
        int[] zones = new int[maxZone - minZone + 1];
        for (int i = 0; i < zones.length; i++) {
            zones[i] = minZone + i;
        }
        TravelcardProductConfiguration product = new TravelcardProductConfiguration(
                id,
                "Zones " + minZone + "-" + maxZone + " " + validityDays + " days",
                ZoneSet.fromNumbers(zones),
                Money.ofPence(farePence),
                validityDays,
                true
        );
        ServerTicketingServices.forServer(context.getSource().getServer())
                .travelcardProductRepository()
                .upsert(product);
        context.getSource().sendSuccess(() -> Component.literal("Configured Travelcard product " + id + "."), false);
        return 1;
    }

    private static StationId station(CommandContext<CommandSourceStack> context) {
        String id = getString(context, "station");
        ServerTicketingServices.forServer(context.getSource().getServer()).webServices()
                .adminPublishedFareDataReferences().references(Instant.now()).requireStation(id);
        return new StationId(id);
    }

    private static int setPomStation(CommandContext<CommandSourceStack> context)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        BlockPos pos = BlockPosArgument.getLoadedBlockPos(context, "pos");
        if (!(context.getSource().getLevel().getBlockEntity(pos) instanceof PassengerOperatedMachineBlockEntity machine)) {
            context.getSource().sendFailure(Component.literal("No passenger operated machine at that position."));
            return 0;
        }
        try {
            StationId station = station(context);
            machine.setStationId(station);
            context.getSource().sendSuccess(() -> Component.literal("POM station set to " + station.value() + "."), false);
            return 1;
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }

    private static int addConcessionClass(CommandContext<CommandSourceStack> context) {
        String id = getString(context, "id");
        String label = getString(context, "label");
        String discountEntitlement = getString(context, "discountEntitlement");
        int validityDays = getInteger(context, "validityDays");
        ConcessionClassConfiguration concessionClass = new ConcessionClassConfiguration(
                id,
                label,
                new DiscountEntitlement(discountEntitlement),
                validityDays == 0 ? Optional.empty() : Optional.of(validityDays),
                true
        );
        ServerTicketingServices.forServer(context.getSource().getServer())
                .concessionClassRepository()
                .upsert(concessionClass);
        context.getSource().sendSuccess(() -> Component.literal("Configured concession class " + id + "."), false);
        return 1;
    }

    private static int addWebAdmin(CommandContext<CommandSourceStack> context) {
        String username = getString(context, "username");
        String password = getString(context, "password");
        try {
            ServerTicketingServices.forServer(context.getSource().getServer())
                    .webServices()
                    .authService()
                    .createAdmin(username, password, Instant.now());
            context.getSource().sendSuccess(() -> Component.literal("Created web admin " + username + "."), false);
            return 1;
        } catch (IllegalArgumentException exception) {
            context.getSource().sendFailure(Component.literal(exception.getMessage()));
            return 0;
        }
    }
}
