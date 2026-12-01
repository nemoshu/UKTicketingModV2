package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WorldTicketingDirectoryBoundaryTest {
    @TempDir
    Path temporary;

    @Test
    void storageDirectoryApiHasNoGameParameterTypes() {
        for (var method : WorldTicketingDirectory.class.getDeclaredMethods()) {
            for (var parameter : method.getParameterTypes()) {
                assertFalse(parameter.getName().startsWith("net.minecraft."),
                        "world discovery belongs to the game adapter, not the shared storage API");
            }
        }
    }

    @Test
    void explicitRootKeepsTheExistingStorageLayout() {
        Path root = temporary.resolve("uk_ticketing_mod");
        WorldTicketingDirectory directory = new WorldTicketingDirectory(root);
        directory.ensure();

        assertEquals(root, directory.root());
        assertEquals(root.resolve("cards"), directory.cardsDirectory());
        assertEquals(root.resolve("devices/configurations.json"), directory.deviceConfigurationsFile());
        assertEquals(root.resolve("web/config.json"), directory.webConfigFile());
        assertTrue(Files.isDirectory(directory.cardsDirectory()));
        assertTrue(Files.isDirectory(directory.webSessionsDirectory()));
        assertThrows(IllegalArgumentException.class, () -> new WorldTicketingDirectory(null));
    }
}
