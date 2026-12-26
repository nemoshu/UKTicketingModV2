package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PomCommandTest {
    @Test
    void longValuesAreReservedForCatalogueSelections() {
        String key = "é".repeat(129);
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (String action : List.of("preview_travelcard", "concession")) {
                var selection = new PomPayloads.Command(BlockPos.ZERO, action, key);
                selection.write(buf);
                assertEquals(selection, PomPayloads.Command.read(buf));
                assertEquals(0, buf.readableBytes());
            }
            buf.writeBlockPos(BlockPos.ZERO);
            buf.writeUtf("top_up");
            buf.writeUtf(key);
            assertThrows(RuntimeException.class, () -> PomPayloads.Command.read(buf));
        } finally {
            buf.release();
        }
    }
}
