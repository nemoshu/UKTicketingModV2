package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.HopperState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Disposable, test-only starting states for the isolated in-game audience runs. */
public final class InGameTaskFixture {
    static final String MANAGED_NUMBER = "audience-managed-entry-configuration-with-a-long-identifier";
    static final String CARD_NUMBER = "9800000000000001";

    private InGameTaskFixture() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 3 || args[2].isBlank()) {
            throw new IllegalArgumentException("usage: seed|colleague-update 3|4|6|8 FRESH_FIXTURE_ROOT");
        }
        Path root = Path.of(args[2]).toAbsolutePath().normalize();
        if ("seed".equals(args[0])) {
            Task task = Task.from(args[1]);
            seed(root, task, new RailwayClock().railwayDate(Instant.now()));
            System.out.println("Seeded Task " + task.number + " at " + root);
        } else if ("colleague-update".equals(args[0]) && "8".equals(args[1])) {
            colleagueUpdate(root);
            System.out.println("Task 8 central record updated at " + root);
        } else {
            throw new IllegalArgumentException("colleague-update is only valid for Task 8");
        }
    }

    static void seed(Path root, Task task, LocalDate date) throws Exception {
        if (Files.exists(root)) {
            throw new IllegalStateException("fixture root already exists; choose a fresh disposable directory");
        }
        Path client = root.resolve("client");
        Path server = root.resolve("server");
        Path save = server.resolve("world");
        Files.createDirectories(client);
        Files.createDirectories(save);
        Files.writeString(client.resolve("options.txt"), "tutorialStep:none\npauseOnLostFocus:false\nguiScale:0\n");
        Files.writeString(server.resolve("server.properties"), "level-name=world\n"
                + "level-seed=221984\nlevel-type=minecraft:flat\n"
                + "server-ip=127.0.0.1\nserver-port=" + (25570 + task.number) + "\n"
                + "online-mode=false\ngamemode=survival\nforce-gamemode=true\n"
                + "spawn-protection=0\nmax-players=1\nop-permission-level=2\nenable-command-block=false\n"
                + "enable-rcon=false\nbroadcast-console-to-ops=false\nwhite-list=false\n");

        WorldTicketingDirectory world = new WorldTicketingDirectory(save.resolve("uk_ticketing_mod"));
        world.ensure();
        new JsonFareDataSnapshotStore(world.fareDataDirectory())
                .publishStrictAdminSubmission(AudienceTaskFixture.snapshotJson(date));

        if (task == Task.THREE) {
            seedUnlinkedCard(root, world);
        } else if (task == Task.SIX) {
            new JsonTravelcardProductRepository(world.travelcardProductsFile()).upsert(
                    new TravelcardProductConfiguration("audience-zones-1-4-weekly", "Zones 1-4 weekly Travelcard",
                            ZoneSet.fromNumbers(1, 2, 3, 4), Money.ofPence(4250), 7, true));
        } else if (task == Task.FOUR) {
            seedLinkedCard(root, world);
        } else {
            new JsonValidationDeviceConfigurationRepository(world.deviceConfigurationsFile()).upsert(
                    managedConfiguration(ValidationDeviceMode.STANDARD_ENTRY, "MTP", "Central entry"));
        }

        writeDatapack(save, task);
        Files.writeString(root.resolve("operator-setup.txt"), operatorSetup(task));
    }

    static void colleagueUpdate(Path root) {
        Path file = root.resolve("server/world/uk_ticketing_mod/devices/configurations.json");
        if (!Files.isRegularFile(file)) {
            throw new IllegalStateException("Task 8 managed record does not exist at " + file);
        }
        JsonValidationDeviceConfigurationRepository repository = new JsonValidationDeviceConfigurationRepository(file);
        ValidationDeviceConfiguration current = repository.find(MANAGED_NUMBER).orElseThrow();
        if (current.mode() != ValidationDeviceMode.STANDARD_ENTRY || !current.stationId().equals(Optional.of(new StationId("MTP")))) {
            throw new IllegalStateException("Task 8 record is not at its initial state; refusing a repeated or unexpected update");
        }
        repository.upsert(managedConfiguration(ValidationDeviceMode.CONTINUATION_ENTRY, "CRS", "Central continuation entry"));
    }

    private static ValidationDeviceConfiguration managedConfiguration(ValidationDeviceMode mode, String station, String label) {
        return new ValidationDeviceConfiguration(MANAGED_NUMBER, ValidationDeviceForm.ENTRY_BARRIER, mode,
                Optional.of(new StationId(station)), label, true, Optional.empty());
    }

    private static void seedLinkedCard(Path root, WorldTicketingDirectory world) throws Exception {
        CardNumber cardNumber = new CardNumber(CARD_NUMBER);
        new JsonOysterCardRepository(world.cardsDirectory()).save(new OysterCardState(
                cardNumber, UUID.randomUUID(), Money.ofPence(2000), false, ConcessionEntitlement.ADULT,
                List.of(), Optional.empty(), List.of(), HopperState.EMPTY, Set.of(), Optional.empty()));
        WebTicketingServices services = new WebTicketingServices(world);
        String username = "game-passenger-" + UUID.randomUUID().toString().substring(0, 8);
        String password = "Demo" + UUID.randomUUID().toString().replace("-", "");
        var customer = services.authService().registerCustomer(username, password, Instant.now());
        services.customerBackOfficeService().associateCard(customer.customerId(), CARD_NUMBER);
        Path credentials = root.resolve("operator-credentials.txt");
        Files.writeString(credentials, "customer=" + username + "\npassword=" + password + "\ncard=" + CARD_NUMBER + "\n");
        Files.setPosixFilePermissions(credentials, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    }

    private static void seedUnlinkedCard(Path root, WorldTicketingDirectory world) throws Exception {
        CardNumber cardNumber = new CardNumber(CARD_NUMBER);
        new JsonOysterCardRepository(world.cardsDirectory()).save(new OysterCardState(
                cardNumber, UUID.randomUUID(), Money.ofPence(2000), false, ConcessionEntitlement.ADULT,
                List.of(), Optional.empty(), List.of(), HopperState.EMPTY, Set.of(), Optional.empty()));
        WebTicketingServices services = new WebTicketingServices(world);
        String username = "game-passenger-" + UUID.randomUUID().toString().substring(0, 8);
        String password = "Demo" + UUID.randomUUID().toString().replace("-", "");
        services.authService().registerCustomer(username, password, Instant.now());
        Path credentials = root.resolve("operator-credentials.txt");
        Files.writeString(credentials, "customer=" + username + "\npassword=" + password
                + "\ncard=" + CARD_NUMBER + "\nwrongNumber=9800000000000002\n");
        Files.setPosixFilePermissions(credentials,
                Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    }

    private static void writeDatapack(Path save, Task task) throws Exception {
        Path pack = save.resolve("datapacks/audience-fixture");
        Path tags = pack.resolve("data/minecraft/tags/functions");
        Path functions = pack.resolve("data/fixture/functions");
        Files.createDirectories(tags);
        Files.createDirectories(functions);
        JsonObject metadata = new JsonObject();
        JsonObject packInfo = new JsonObject();
        packInfo.addProperty("pack_format", 15);
        packInfo.addProperty("description", "Disposable audience in-game fixture");
        metadata.add("pack", packInfo);
        Files.writeString(pack.resolve("pack.mcmeta"), metadata.toString());
        writeTag(tags.resolve("tick.json"), "fixture:tick");
        Files.writeString(functions.resolve("tick.mcfunction"),
                "execute in minecraft:overworld unless data storage fixture:state {ready:1b} run function fixture:build\n"
                        + "execute if data storage fixture:state {ready:1b} as @a[tag=!fixture_arrived] at @s run function fixture:join\n");
        String block = switch (task) {
            case THREE -> "minecraft:stone";
            case FOUR -> "uk-ticketing-mod:standalone_validator";
            case SIX -> "uk-ticketing-mod:passenger_operated_machine";
            case EIGHT -> "uk-ticketing-mod:entry_barrier";
        };
        String build = "gamerule doDaylightCycle false\n"
                + "gamerule doWeatherCycle false\n"
                + "gamerule doMobSpawning false\n"
                + "time set day\nweather clear\n"
                + "fill -4 99 -4 4 99 4 minecraft:stone\n"
                + "setworldspawn 0 100 0\n"
                + "setblock 0 100 2 " + block + "\n"
                + (task == Task.FOUR ? "data merge block 0 100 2 {stationId:\"MTP\",acceptsOyster:1b}\n" : "")
                + "execute if block 0 99 0 minecraft:stone if block 0 100 2 " + block
                + " run data modify storage fixture:state ready set value 1b\n";
        Files.writeString(functions.resolve("build.mcfunction"), build);
        String join = "gamemode survival @s\n"
                + "tp @s 0.5 100 0.5 0 0\n"
                + (task == Task.FOUR || task == Task.THREE ? "item replace entity @s weapon.mainhand with uk-ticketing-mod:oyster_card{uk_ticketing_mod:{schemaVersion:1,cardNumber:\"" + CARD_NUMBER + "\"}}\n" : "")
                + "tag @s add fixture_arrived\n";
        Files.writeString(functions.resolve("join.mcfunction"), join);
    }

    private static void writeTag(Path file, String function) throws Exception {
        JsonObject tag = new JsonObject();
        JsonArray values = new JsonArray();
        values.add(function);
        tag.add("values", values);
        Files.writeString(file, tag.toString());
    }

    private static String operatorSetup(Task task) {
        return "Disposable Task " + task.number + " setup (operator-only; never give this file to the persona):\n"
                + "1. Use a fresh fixture root. The client --gameDir is <root>/client; server gameDir is <root>/server.\n"
                + "2. Use your own previously accepted Minecraft server EULA for this disposable server.\n"
                + "3. Start the Fabric dedicated server with -PfixtureServerDir=<root>/server. Launch the client with --gameDir <root>/client --quickPlayMultiplayer 127.0.0.1:" + (25570 + task.number) + ". The disposable server is loopback-only and offline-mode.\n"
                + "4. Before the persona begins, verify the platform and device appear and the player is Survival.\n"
                + (task == Task.EIGHT ? "5. Grant operator status from the server console before the persona begins. At the agreed midpoint, run the colleague-update fixture mode outside the persona's view, then resume.\n"
                        : "5. Keep the player non-op; do not grant chat-command permissions.\n")
                + (task == Task.FOUR ? "6. Use operator-credentials.txt to sign the passenger into the web site before the task. No top-up is queued; the passenger must add £10 through the website.\n" : "")
                + (task == Task.THREE ? "6. Use operator-credentials.txt to sign the passenger into the web site before the task. Fill the wrong-number goal placeholder; keep the real number in the card tooltip, not the goal.\n" : "")
                + "Do not show this setup file, credentials, or repository content to the persona.\n";
    }

    enum Task {
        THREE(3), FOUR(4), SIX(6), EIGHT(8);

        private final int number;

        Task(int number) {
            this.number = number;
        }

        static Task from(String number) {
            return switch (number) {
                case "3" -> THREE;
                case "4" -> FOUR;
                case "6" -> SIX;
                case "8" -> EIGHT;
                default -> throw new IllegalArgumentException("supported tasks: 3, 4, 6, 8");
            };
        }
    }
}
