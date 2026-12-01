package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class ValidationSoundResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/uk-ticketing-mod");
    private static final Set<String> EVENTS = Set.of("validator_success", "validator_fail",
            "validator_emergency_fare", "barrier_success", "barrier_fail", "barrier_emergency_fare");

    @Test
    void soundEventsUseSeparateAssetsWithTranslatedSubtitles() throws Exception {
        JsonObject sounds = json(ASSETS.resolve("sounds.json"));
        JsonObject language = json(ASSETS.resolve("lang/en_us.json"));
        assertEquals(EVENTS, sounds.keySet());
        for (String name : EVENTS) {
            var event = sounds.getAsJsonObject(name);
            var files = event.getAsJsonArray("sounds");
            assertEquals(1, files.size());
            assertEquals("uk-ticketing-mod:" + name, files.get(0).getAsString());
            assertFalse(language.get(event.get("subtitle").getAsString()).getAsString().isBlank());
        }
        Set<String> files = new HashSet<>();
        try (var paths = Files.list(ASSETS.resolve("sounds"))) {
            paths.forEach(p -> files.add(p.getFileName().toString().replace(".ogg", "")));
        }
        assertEquals(EVENTS, files);
    }

    @Test
    void shippedVorbisBytesMatchProvenanceAndResultsRemainDistinct() throws Exception {
        JsonObject cues = json(Path.of(System.getProperty("uktm.repositoryRoot"),
                "mod/sound-provenance.json")).getAsJsonObject("cues");
        assertEquals(EVENTS, cues.keySet());
        for (String name : EVENTS) {
            byte[] bytes = Files.readAllBytes(ASSETS.resolve("sounds/" + name + ".ogg"));
            assertTrue(bytes.length > 1000);
            assertEquals("OggS", new String(bytes, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
            assertEquals(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)),
                    hash(cues, name));
        }
        for (String family : new String[]{"validator_", "barrier_"}) {
            assertNotEquals(hash(cues, family + "success"), hash(cues, family + "fail"));
            assertNotEquals(hash(cues, family + "success"), hash(cues, family + "emergency_fare"));
            assertNotEquals(hash(cues, family + "fail"), hash(cues, family + "emergency_fare"));
        }
        assertNotEquals(hash(cues, "validator_success"), hash(cues, "barrier_success"));
        assertNotEquals(hash(cues, "validator_fail"), hash(cues, "barrier_fail"));
        // The retained decoded synthetic report binds ONLY interim assets, not recordings.
        JsonObject old = json(Path.of(System.getProperty("uktm.repositoryRoot"),
                "working/device-geometry-308/sound-analysis.json")).getAsJsonObject("cues");
        String[] outcomes = {"success", "fail", "emergency_fare"};
        for (int i = 0; i < outcomes.length; i++) {
            var evidence = old.getAsJsonObject("validator_" + outcomes[i]);
            assertEquals(hash(cues, "barrier_" + outcomes[i]), evidence.get("sha256").getAsString());
            assertEquals(i + 1, evidence.get("tones").getAsInt());
        }
    }

    @Test
    void compiledPlaybackUsesFormAwareSelectionAndAllSixEvents() throws Exception {
        Set<String> calls = new HashSet<>();
        Set<String> fields = new HashSet<>();
        for (String type : new String[]{"service/MinecraftValidationDeviceService", "registry/ModSounds"}) {
            try (var stream = getClass().getResourceAsStream("/uk/co/nemoshu/uk_ticketing_mod/minecraft/" + type + ".class")) {
                assertNotNull(stream);
                new ClassReader(stream).accept(new ClassVisitor(Opcodes.ASM9) {
                    @Override
                    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                        if (!name.equals("process") && !name.equals("forResult")) return null;
                        return new MethodVisitor(Opcodes.ASM9) {
                            @Override
                            public void visitMethodInsn(int opcode, String owner, String method, String desc, boolean itf) {
                                calls.add(owner + "." + method);
                            }
                            @Override
                            public void visitFieldInsn(int opcode, String owner, String field, String desc) {
                                if (opcode == Opcodes.GETSTATIC && owner.endsWith("/registry/ModSounds")) fields.add(field);
                            }
                        };
                    }
                }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            }
        }
        assertTrue(calls.contains("uk/co/nemoshu/uk_ticketing_mod/minecraft/block/entity/ValidationDeviceBlockEntity.form"));
        assertTrue(calls.contains("uk/co/nemoshu/uk_ticketing_mod/minecraft/registry/ModSounds.forResult"));
        assertTrue(calls.contains("uk/co/nemoshu/uk_ticketing_mod/minecraft/service/ValidationSoundCue.forResult"));
        assertEquals(Set.of("VALIDATOR_SUCCESS", "VALIDATOR_FAIL", "VALIDATOR_EMERGENCY_FARE",
                "BARRIER_SUCCESS", "BARRIER_FAIL", "BARRIER_EMERGENCY_FARE"), fields);
    }

    private static String hash(JsonObject cues, String name) {
        return cues.getAsJsonObject(name).get("sha256").getAsString();
    }

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
