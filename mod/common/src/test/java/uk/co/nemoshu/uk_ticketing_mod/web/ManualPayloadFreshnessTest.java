package uk.co.nemoshu.uk_ticketing_mod.web;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

final class ManualPayloadFreshnessTest {
    private static final String ROOT = "/assets/uk-ticketing-mod/web/manual/";
    private static final List<String> PAYLOAD = List.of("index.html", "manual.js", "style.css");

    @Test
    void packagedManualMatchesCanonicalManifest() throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (String name : PAYLOAD) {
            digest.update(name.getBytes(StandardCharsets.UTF_8));
            digest.update((byte) 0);
            digest.update(resource(name));
            digest.update((byte) 0);
        }

        String manifest = new String(resource("manifest.sha256"), StandardCharsets.UTF_8).trim();
        assertEquals(manifest, HexFormat.of().formatHex(digest.digest()));
    }

    private static byte[] resource(String name) throws Exception {
        try (InputStream stream = ManualPayloadFreshnessTest.class.getResourceAsStream(ROOT + name)) {
            assertNotNull(stream, () -> "Missing packaged manual resource " + name);
            return stream.readAllBytes();
        }
    }
}
