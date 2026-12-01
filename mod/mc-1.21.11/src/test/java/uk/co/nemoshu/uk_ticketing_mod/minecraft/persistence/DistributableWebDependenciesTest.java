package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;

class DistributableWebDependenciesTest {
    @Test
    void remappedDistributableContainsWebClosureWithoutDuplicateClasses() throws Exception {
        String filename = System.getProperty("uktm.distributableJar");
        assertNotNull(filename, "test task must provide the remapped distributable");
        Map<String, byte[]> root = entries(Files.readAllBytes(Path.of(filename)));
        var metadata = JsonParser.parseString(new String(root.get("fabric.mod.json"), StandardCharsets.UTF_8))
                .getAsJsonObject();
        assertEquals("1.21.11", metadata.getAsJsonObject("depends").get("minecraft").getAsString());
        assertEquals(">=21", metadata.getAsJsonObject("depends").get("java").getAsString());
        assertEquals(">=0.20.1", metadata.getAsJsonObject("depends").get("fabricloader").getAsString());
        assertEquals(">=0.141.6", metadata.getAsJsonObject("depends").get("fabric-api").getAsString());
        for (var entry : root.entrySet()) {
            if (entry.getKey().startsWith("uk/co/nemoshu/") && entry.getKey().endsWith(".class")) {
                byte[] bytes = entry.getValue();
                assertEquals(65, (bytes[6] & 255) * 256 + (bytes[7] & 255), entry.getKey());
            }
        }
        Set<String> expected = Set.of("gson-2.13.2.jar", "jetty-server-11.0.19.jar",
                "jetty-servlet-11.0.19.jar", "jetty-util-11.0.19.jar", "jetty-http-11.0.19.jar",
                "jetty-io-11.0.19.jar", "jetty-security-11.0.19.jar", "jetty-jakarta-servlet-api-5.0.2.jar",
                "uk-ticketing-common-0.1.0-alpha.1.jar");
        Set<String> actual = new HashSet<>();
        Map<String, String> classOwners = new HashMap<>();
        indexClasses(root, "production", classOwners);
        for (var item : metadata.getAsJsonArray("jars")) {
            String path = item.getAsJsonObject().get("file").getAsString();
            String jar = Path.of(path).getFileName().toString();
            assertTrue(actual.add(jar), "duplicate nested artifact " + jar);
            assertNotNull(root.get(path), "declared nested jar must exist: " + path);
            indexClasses(entries(root.get(path)), jar, classOwners);
        }
        assertEquals(expected, actual);
        assertEquals("jetty-http-11.0.19.jar", classOwners.get("org/eclipse/jetty/http/HttpField.class"));
        assertEquals("jetty-io-11.0.19.jar", classOwners.get("org/eclipse/jetty/io/EndPoint.class"));
        assertEquals("jetty-security-11.0.19.jar", classOwners.get("org/eclipse/jetty/security/SecurityHandler.class"));
        assertEquals("jetty-jakarta-servlet-api-5.0.2.jar", classOwners.get("jakarta/servlet/Servlet.class"));
        assertFalse(classOwners.containsKey("org/slf4j/LoggerFactory.class"), "SLF4J stays game-provided");
        String common = "uk-ticketing-common-0.1.0-alpha.1.jar";
        assertEquals(common, classOwners.get("uk/co/nemoshu/uk_ticketing_mod/core/oyster/DefaultOysterCore.class"));
        assertEquals(common, classOwners.get("uk/co/nemoshu/uk_ticketing_mod/web/WebTicketingServer.class"));
        assertEquals(common, classOwners.get("uk/co/nemoshu/uk_ticketing_mod/minecraft/persistence/WorldTicketingDirectory.class"));
        Map<String, byte[]> shared = entries(root.get("META-INF/jars/" + common));
        assertNormalizedTimestamps(root.get("META-INF/jars/" + common));
        for (String resource : Set.of("assets/uk-ticketing-mod/web/templates/home.html",
                "assets/uk-ticketing-mod/web/static/style.css",
                "assets/uk-ticketing-mod/web/manual/index.html")) {
            assertNotNull(shared.get(resource), "shared jar must ship " + resource);
            assertFalse(root.containsKey(resource), "shared resource must not also be in the adapter: " + resource);
        }
        assertTrue(shared.keySet().stream().noneMatch(name -> name.contains("uktm_round_c")
                || name.contains("/testing/") || name.startsWith("net/minecraft/")
                || name.startsWith("net/fabricmc/")), "common jar must exclude game and test tooling");
    }

    private static void assertNormalizedTimestamps(byte[] bytes) throws Exception {
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                assertEquals(1980, entry.getTimeLocal().getYear(),
                        "shared archive timestamp must be normalized: " + entry.getName());
            }
        }
    }

    private static Map<String, byte[]> entries(byte[] bytes) throws Exception {
        Map<String, byte[]> entries = new HashMap<>();
        try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (var entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry()) {
                if (!entry.isDirectory()) {
                    assertNull(entries.put(entry.getName(), zip.readAllBytes()), "duplicate ZIP entry " + entry.getName());
                }
            }
        }
        return entries;
    }

    private static void indexClasses(Map<String, byte[]> entries, String owner, Map<String, String> owners) {
        for (String path : entries.keySet()) {
            if (!path.endsWith(".class")) continue;
            String name = path;
            if (path.startsWith("META-INF/versions/")) {
                String[] parts = path.split("/", 4);
                if (Integer.parseInt(parts[2]) > 21) continue;
                name = parts[3];
            }
            if (name.equals("module-info.class")) continue;
            String previous = owners.putIfAbsent(name, owner);
            assertTrue(previous == null || previous.equals(owner),
                    "duplicate runtime class " + name + " in " + previous + " and " + owner);
        }
    }
}
