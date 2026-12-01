package uk.co.nemoshu.uk_ticketing_mod.build;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class CommonRuntimeBoundaryTest {
    @Test
    void sharedTestsRunWithoutGameLoaderOrClockTooling() {
        for (String type : new String[]{"net.minecraft.server.MinecraftServer",
                "net.fabricmc.loader.api.FabricLoader", "net.fabricmc.api.EnvType",
                "uk.co.nemoshu.uktm_round_c_clock.RoundCClockAgent"}) {
            assertThrows(ClassNotFoundException.class, () -> Class.forName(type), type);
        }
    }
}
