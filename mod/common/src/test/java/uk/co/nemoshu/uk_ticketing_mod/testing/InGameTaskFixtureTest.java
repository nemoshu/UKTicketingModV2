package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class InGameTaskFixtureTest {
    @TempDir
    Path temp;

    private static final LocalDate DATE = LocalDate.of(2026, 10, 18);

    @Test
    void taskSixHasPOMAndPurchasableTravelcard() throws Exception {
        Path root = temp.resolve("task6");
        InGameTaskFixture.seed(root, InGameTaskFixture.Task.SIX, DATE);
        assertCommon(root, 6, "passenger_operated_machine");
        WorldTicketingDirectory world = world(root);
        var product = new JsonTravelcardProductRepository(world.travelcardProductsFile())
                .findAvailable("audience-zones-1-4-weekly").orElseThrow();
        assertEquals(4250, product.fare().pence());
        assertEquals(7, product.validityDays());
        assertFalse(Files.exists(root.resolve("operator-credentials.txt")));
        assertThrows(IllegalStateException.class,
                () -> InGameTaskFixture.seed(root, InGameTaskFixture.Task.SIX, DATE));
    }

    @Test
    void taskFourHasLinkedCardAndReaderWithoutPendingTopUp() throws Exception {
        Path root = temp.resolve("task4");
        InGameTaskFixture.seed(root, InGameTaskFixture.Task.FOUR, DATE);
        assertCommon(root, 4, "standalone_validator");
        assertTrue(Files.readString(root.resolve("server/world/datapacks/audience-fixture/data/fixture/functions/build.mcfunction"))
                .contains("stationId:\"MTP\""));
        assertTrue(Files.readString(root.resolve("server/world/datapacks/audience-fixture/data/fixture/functions/join.mcfunction"))
                .contains(InGameTaskFixture.CARD_NUMBER));
        WorldTicketingDirectory world = world(root);
        assertEquals(2000, new JsonOysterCardRepository(world.cardsDirectory())
                .find(new CardNumber(InGameTaskFixture.CARD_NUMBER)).orElseThrow().balance().pence());
        WebTicketingServices services = new WebTicketingServices(world);
        String[] credentials = Files.readString(root.resolve("operator-credentials.txt")).split("\n");
        String username = credentials[0].substring("customer=".length());
        String password = credentials[1].substring("password=".length());
        var customer = services.authService().loginCustomer(username, password).orElseThrow();
        assertTrue(customer.associatedCards().contains(new CardNumber(InGameTaskFixture.CARD_NUMBER)));
        assertTrue(services.fulInstructionRepository().pendingFor(new CardNumber(InGameTaskFixture.CARD_NUMBER),
                java.time.Instant.now()).isEmpty());
    }

    @Test
    void taskThreeHasIssuedInventoryCardButNoWebAssociation() throws Exception {
        Path root = temp.resolve("task3");
        InGameTaskFixture.seed(root, InGameTaskFixture.Task.THREE, DATE);
        String build = Files.readString(root.resolve("server/world/datapacks/audience-fixture/data/fixture/functions/build.mcfunction"));
        String join = Files.readString(root.resolve("server/world/datapacks/audience-fixture/data/fixture/functions/join.mcfunction"));
        assertTrue(build.contains("setblock 0 100 2 minecraft:stone"));
        assertTrue(join.contains(InGameTaskFixture.CARD_NUMBER));

        WorldTicketingDirectory world = world(root);
        assertTrue(new JsonOysterCardRepository(world.cardsDirectory())
                .find(new CardNumber(InGameTaskFixture.CARD_NUMBER)).isPresent());
        String[] credentials = Files.readString(root.resolve("operator-credentials.txt")).split("\n");
        String username = credentials[0].substring("customer=".length());
        String password = credentials[1].substring("password=".length());
        var customer = new WebTicketingServices(world).authService().loginCustomer(username, password).orElseThrow();
        assertTrue(customer.associatedCards().isEmpty());
        assertTrue(credentials[3].startsWith("wrongNumber="));
        assertFalse(credentials[3].endsWith(InGameTaskFixture.CARD_NUMBER));
    }

    @Test
    void taskEightManagedRecordCanBeChangedOnceByColleague() throws Exception {
        Path root = temp.resolve("task8");
        InGameTaskFixture.seed(root, InGameTaskFixture.Task.EIGHT, DATE);
        assertCommon(root, 8, "entry_barrier");
        String properties = Files.readString(root.resolve("server/server.properties"));
        assertTrue(properties.contains("op-permission-level=2"));
        var repository = new JsonValidationDeviceConfigurationRepository(world(root).deviceConfigurationsFile());
        var initial = repository.find(InGameTaskFixture.MANAGED_NUMBER).orElseThrow();
        assertEquals(ValidationDeviceMode.STANDARD_ENTRY, initial.mode());
        assertEquals(Optional.of(new StationId("MTP")), initial.stationId());
        InGameTaskFixture.colleagueUpdate(root);
        var updated = repository.find(InGameTaskFixture.MANAGED_NUMBER).orElseThrow();
        assertEquals(ValidationDeviceMode.CONTINUATION_ENTRY, updated.mode());
        assertEquals(Optional.of(new StationId("CRS")), updated.stationId());
        assertThrows(IllegalStateException.class, () -> InGameTaskFixture.colleagueUpdate(root));
    }

    private static WorldTicketingDirectory world(Path root) {
        return new WorldTicketingDirectory(root.resolve("server/world/uk_ticketing_mod"));
    }

    private static void assertCommon(Path root, int task, String block) throws Exception {
        String options = Files.readString(root.resolve("client/options.txt"));
        assertTrue(options.contains("tutorialStep:none"));
        assertTrue(options.contains("pauseOnLostFocus:false"));
        assertTrue(options.contains("guiScale:0"));
        String properties = Files.readString(root.resolve("server/server.properties"));
        assertTrue(properties.contains("gamemode=survival"));
        assertTrue(properties.contains("force-gamemode=true"));
        assertTrue(properties.contains("server-ip=127.0.0.1"));
        assertTrue(properties.contains("online-mode=false"));
        assertTrue(properties.contains("spawn-protection=0"));
        assertTrue(properties.contains("broadcast-console-to-ops=false"));
        assertTrue(properties.contains("server-port=" + (25570 + task)));
        assertTrue(properties.contains("level-seed=221984"));
        String build = Files.readString(root.resolve("server/world/datapacks/audience-fixture/data/fixture/functions/build.mcfunction"));
        assertTrue(build.contains("uk-ticketing-mod:" + block));
        assertTrue(Files.exists(world(root).fareDataDirectory()));
    }
}
