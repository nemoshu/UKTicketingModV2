package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

final class StandaloneValidatorAppearanceTest {
    @Test
    void configurableModesUseTheirReaderColoursForEveryBlockState() throws Exception {
        JsonObject variants = resource("assets/uk-ticketing-mod/blockstates/standalone_validator.json")
                .getAsJsonObject("variants");
        for (String facing : new String[] {"north", "east", "south", "west"}) {
            for (boolean open : new boolean[] {false, true}) {
                for (boolean tram : new boolean[] {false, true}) {
                    for (boolean pink : new boolean[] {false, true}) {
                        String state = "facing=" + facing + ",open=" + open
                                + ",tram_mode=" + tram + ",pink_mode=" + pink;
                        String expectedModel = pink ? "ticket_processor_pink_top_none"
                                : tram ? "ticket_processor_tram_top_none" : "ticket_processor_top_none";
                        assertEquals("uk-ticketing-mod:block/" + expectedModel,
                                variants.getAsJsonObject(state).get("model").getAsString(), state);
                    }
                }
            }
        }
        assertEquals(32, variants.size());
        assertEquals("block/lime_concrete",
                resource("assets/uk-ticketing-mod/models/block/ticket_processor_tram_top_none.json")
                        .getAsJsonObject("textures").get("color").getAsString());
        assertEquals("uk-ticketing-mod:block/metal",
                resource("assets/uk-ticketing-mod/models/block/ticket_processor_pink_top_none.json")
                        .getAsJsonObject("textures").get("color").getAsString());
    }

    private JsonObject resource(String path) throws Exception {
        InputStream stream = getClass().getClassLoader().getResourceAsStream(path);
        assertNotNull(stream, path);
        try (stream; InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
