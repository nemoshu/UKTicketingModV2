package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ModernTargetResourcesTest {
    @Test
    void everyRegisteredItemHasTheModernDefinitionAndAnExistingModel() throws Exception {
        for (String name : Set.of("oyster_card", "entry_barrier", "exit_barrier", "standalone_validator",
                "bus_reader", "passenger_operated_machine", "barrier_side_cover", "validator_pole")) {
            String path = "/assets/uk-ticketing-mod/items/" + name + ".json";
            try (var input = getClass().getResourceAsStream(path)) {
                assertNotNull(input, path);
                var model = JsonParser.parseString(new String(input.readAllBytes(), StandardCharsets.UTF_8))
                        .getAsJsonObject().getAsJsonObject("model");
                assertEquals("minecraft:model", model.get("type").getAsString());
                assertEquals("uk-ticketing-mod:item/" + name, model.get("model").getAsString());
                assertNotNull(getClass().getResource("/assets/uk-ticketing-mod/models/item/" + name + ".json"));
            }
        }
    }

    @Test
    void targetTestsActuallyUseJava25AndCommonClassesRemainJava17() throws Exception {
        assertEquals(25, Runtime.version().feature());
        try (var input = getClass().getResourceAsStream("/uk/co/nemoshu/uk_ticketing_mod/core/common/CardNumber.class")) {
            assertNotNull(input);
            byte[] bytes = input.readNBytes(8);
            assertEquals(61, (bytes[6] & 255) * 256 + (bytes[7] & 255));
        }
    }
}
