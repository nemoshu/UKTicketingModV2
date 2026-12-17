package uk.co.nemoshu.uk_ticketing_mod.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
                  "basePath": "/"
                }
                """);

        WebConfig config = new WebConfigRepository(file).load();

        assertFalse(config.enabled());
        assertEquals(8766, config.port());
        assertEquals("/", config.basePath());
    }

    @Test
    void refusesMissingEnabledRatherThanDisablingTheServer() throws Exception {
        assertRefused("""
                {"schemaVersion": 1, "host": "127.0.0.1", "port": 8765, "basePath": "/"}
                """, "web config field enabled must be true or false");
    }

    @Test
    void refusesNonBooleanEnabled() throws Exception {
        assertRefused("""
                {"schemaVersion": 1, "enabled": "yes", "host": "127.0.0.1", "port": 8765, "basePath": "/"}
                """, "web config field enabled must be true or false");
    }

    @Test
    void refusesMissingHostPortOrBasePath() throws Exception {
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "port": 8765, "basePath": "/"}
                """, "web config field host must be a string");
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "host": "127.0.0.1", "basePath": "/"}
                """, "web config field port must be a whole number");
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "host": "127.0.0.1", "port": 8765}
                """, "web config field basePath must be a string");
    }

    @Test
    void refusesFractionalOrTextPort() throws Exception {
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "host": "127.0.0.1", "port": 8765.5, "basePath": "/"}
                """, "web config field port must be a whole number");
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "host": "127.0.0.1", "port": "8765", "basePath": "/"}
                """, "web config field port must be a whole number");
    }

    @Test
    void refusesBasePathOtherThanRoot() throws Exception {
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "host": "127.0.0.1", "port": 8765, "basePath": "/tickets"}
                """, "web config field basePath must be /");
        assertRefused("""
                {"schemaVersion": 1, "enabled": true, "host": "127.0.0.1", "port": 8765, "basePath": "/tickets/"}
                """, "web config field basePath must be /");
    }

    @Test
    void refusesMissingSchemaVersion() throws Exception {
        assertRefused("""
                {"enabled": true, "host": "127.0.0.1", "port": 8765, "basePath": "/"}
                """, "web config field schemaVersion must be a whole number");
    }

    private void assertRefused(String json, String message) throws Exception {
        Path file = directory.resolve("config.json");
        Files.writeString(file, json);
        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> new WebConfigRepository(file).load()
        );
        assertEquals(message, exception.getMessage());
    }
}
