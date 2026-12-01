package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class DeviceTextureResourcesTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/uk-ticketing-mod");
    private static final String PREFIX = "uk-ticketing-mod:";

    @Test
    void everyTextureIsSquarePowerOfTwoAndSupportsFourMipLevels() throws Exception {
        try (var paths = Files.walk(ASSETS.resolve("textures"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".png")).toList()) {
                BufferedImage image = ImageIO.read(path.toFile());
                assertNotNull(image, path.toString());
                int side = image.getWidth();
                assertEquals(side, image.getHeight(), path.toString());
                assertTrue(side >= 16 && (side & (side - 1)) == 0, path.toString());
            }
        }
    }

    @Test
    void registeredRootsReachEveryModelAndTextureWithoutDanglingReferences() throws Exception {
        Set<String> models = new HashSet<>();
        Set<String> textures = new HashSet<>();
        try (var paths = Files.list(ASSETS.resolve("blockstates"))) {
            for (Path path : paths.toList()) {
                collectModels(json(path), models, textures);
            }
        }
        // ModBlocks' seven registered BlockItems plus ModItems' Oyster card.
        for (String item : Set.of("entry_barrier", "exit_barrier", "standalone_validator", "bus_reader",
                "passenger_operated_machine", "barrier_side_cover", "validator_pole", "oyster_card")) {
            visitModel(PREFIX + "item/" + item, models, textures);
        }
        assertEquals(assetIds("models", ".json"), models, "Unreachable models or missing registered root");
        assertEquals(assetIds("textures", ".png"), textures, "Unreachable textures");
    }

    @Test
    void ticketMachineHasOneNorthFacingScreenAndCasingElsewhere() throws Exception {
        JsonObject model = json(ASSETS.resolve("models/block/tfl_ticket_machine_block.json"));
        assertEquals("minecraft:block/orientable", model.get("parent").getAsString());
        JsonObject textures = model.getAsJsonObject("textures");
        assertEquals(PREFIX + "block/tfl_ticket_machine_block", textures.get("front").getAsString());
        assertEquals(PREFIX + "block/ticket_machine_casing", textures.get("side").getAsString());
        assertEquals(textures.get("side"), textures.get("top"));
        JsonObject variants = json(ASSETS.resolve("blockstates/passenger_operated_machine.json"))
                .getAsJsonObject("variants");
        String[] directions = {"north", "east", "south", "west"};
        for (int i = 0; i < directions.length; i++) {
            JsonObject variant = variants.getAsJsonObject("facing=" + directions[i]);
            assertEquals(PREFIX + "block/tfl_ticket_machine_block", variant.get("model").getAsString());
            assertEquals(i * 90, variant.has("y") ? variant.get("y").getAsInt() : 0);
        }
    }

    @Test
    void cardKeepsItsPhysicalAspectRatioInsideTransparentSquareSprite() throws Exception {
        BufferedImage image = ImageIO.read(ASSETS.resolve("textures/item/oyster_card.png").toFile());
        int left = image.getWidth(), top = image.getHeight(), right = -1, bottom = -1;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = Math.max(bottom, y);
                }
            }
        }
        assertEquals(1.6, (right - left + 1.0) / (bottom - top + 1.0), 0.001);
        assertTrue(top > 0 && bottom < image.getHeight() - 1);
    }

    @Test
    void originalGeometryCreditsReplaceTheRemovedMeshAndOpenPaddlesDiffer() throws Exception {
        for (String name : Set.of("uk_barrier_closed", "uk_barrier_open", "uk_barrier_side_cover")) {
            JsonObject model = json(ASSETS.resolve("models/block/" + name + ".json"));
            assertEquals("Original UKTM block-scale geometry, Implementation Secretary (2026)", model.get("credit").getAsString());
        }
        assertFalse(java.util.Arrays.equals(
                Files.readAllBytes(ASSETS.resolve("models/block/uk_barrier_closed.json")),
                Files.readAllBytes(ASSETS.resolve("models/block/uk_barrier_open.json"))));
    }

    @Test
    void routeReadersUsePinkTargetsButTramReadersKeepYellowTargets() throws Exception {
        assertEquals(PREFIX + "block/ticket_processor_pink",
                json(ASSETS.resolve("models/block/ticket_processor_pink_top_none.json"))
                        .getAsJsonObject("textures").get("overlay").getAsString());
        assertEquals(PREFIX + "block/ticket_processor_tram",
                json(ASSETS.resolve("models/block/ticket_processor_tram_top_none.json"))
                        .getAsJsonObject("textures").get("overlay").getAsString());
        assertEquals(0xffffcd00, pixel("ticket_processor", 46, 10));
        assertEquals(0xffec008c, pixel("ticket_processor_pink", 46, 10));
        assertEquals(0xffffcd00, pixel("ticket_processor_tram", 46, 10));
        assertEquals(0xff5fb526, pixel("ticket_processor_tram", 5, 39));
    }

    @Test
    void bothGateReadersFollowTheRaisedSlopingCabinetHeads() throws Exception {
        for (String name : Set.of("uk_barrier_closed", "uk_barrier_open")) {
            JsonObject model = json(ASSETS.resolve("models/block/" + name + ".json"));
            int readers = 0;
            for (JsonElement element : model.getAsJsonArray("elements")) {
                JsonObject data = element.getAsJsonObject();
                if (data.get("name").getAsString().endsWith(" reader")) {
                    assertEquals("#target", data.getAsJsonObject("faces").getAsJsonObject("up")
                            .get("texture").getAsString());
                    assertEquals(22.5, Math.abs(data.getAsJsonObject("rotation").get("angle").getAsDouble()));
                    assertTrue(data.getAsJsonArray("to").get(1).getAsDouble() < 19);
                    readers++;
                }
            }
            assertEquals(2, readers, name);
        }
    }

    @Test
    void paddlesCarryNoEntrySymbolsOrNoticePanelsAndPomHasNoBrandedHeader() throws Exception {
        for (String name : Set.of("uk_barrier_closed", "uk_barrier_open")) {
            for (JsonElement element : json(ASSETS.resolve("models/block/" + name + ".json"))
                    .getAsJsonArray("elements")) {
                JsonObject data = element.getAsJsonObject();
                if (data.get("name").getAsString().contains("paddle")) {
                    for (var face : data.getAsJsonObject("faces").entrySet()) {
                        assertEquals("#glass", face.getValue().getAsJsonObject().get("texture").getAsString());
                    }
                }
            }
        }
        assertEquals(0xff323e48, pixel("tfl_ticket_machine_block", 20, 6));
        BufferedImage card = ImageIO.read(ASSETS.resolve("textures/item/oyster_card.png").toFile());
        assertEquals(0xfff5d9a3, card.getRGB(20, 8));
        assertEquals(0xff147d79, card.getRGB(20, 22));
    }

    private int pixel(String name, int x, int y) throws Exception {
        return ImageIO.read(ASSETS.resolve("textures/block/" + name + ".png").toFile()).getRGB(x, y);
    }

    private Set<String> assetIds(String directory, String suffix) throws Exception {
        Path base = ASSETS.resolve(directory);
        Set<String> result = new HashSet<>();
        try (var paths = Files.walk(base)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(suffix)).toList()) {
                String relative = base.relativize(path).toString().replace('\\', '/');
                assertFalse(relative.contains("moscow"), relative);
                result.add(PREFIX + relative.substring(0, relative.length() - suffix.length()));
            }
        }
        return result;
    }

    private void collectModels(JsonElement value, Set<String> models, Set<String> textures) throws Exception {
        if (value.isJsonObject()) {
            for (var entry : value.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("model")) {
                    visitModel(entry.getValue().getAsString(), models, textures);
                } else {
                    collectModels(entry.getValue(), models, textures);
                }
            }
        } else if (value.isJsonArray()) {
            for (JsonElement child : value.getAsJsonArray()) collectModels(child, models, textures);
        }
    }

    private void visitModel(String id, Set<String> models, Set<String> textures) throws Exception {
        if (!id.startsWith(PREFIX) || !models.add(id)) return;
        Path path = ASSETS.resolve("models/" + id.substring(PREFIX.length()) + ".json");
        assertTrue(Files.exists(path), id);
        JsonObject model = json(path);
        if (model.has("parent")) visitModel(model.get("parent").getAsString(), models, textures);
        if (model.has("textures")) {
            for (var entry : model.getAsJsonObject("textures").entrySet()) {
                String texture = entry.getValue().getAsString();
                if (texture.startsWith(PREFIX)) {
                    assertTrue(Files.exists(ASSETS.resolve("textures/" + texture.substring(PREFIX.length()) + ".png")), texture);
                    textures.add(texture);
                }
            }
        }
    }

    private JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }
}
