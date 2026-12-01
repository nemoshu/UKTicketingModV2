package uk.co.nemoshu.uk_ticketing_mod.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebConfigRepositoryTest {
    @TempDir
    private Path directory;

    @Test
    void missingConfigUsesDefaults() {
        WebConfig config = new WebConfigRepository(directory.resolve("config.json")).load();

        assertTrue(config.enabled());
        assertEquals("127.0.0.1", config.host());
        assertEquals(8765, config.port());
    }

    @Test
    void readsConfiguredDisabledServer() throws Exception {
        Path file = directory.resolve("config.json");
        Files.writeString(file, """
                {
                  "schemaVersion": 1,
                  "enabled": false,
                  "host": "127.0.0.1",
                  "port": 8766,
                  "basePath": "/tickets"
                }
                """);

        WebConfig config = new WebConfigRepository(file).load();

        assertFalse(config.enabled());
        assertEquals(8766, config.port());
        assertEquals("/tickets", config.basePath());
    }
}
