package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CardIdentityCodecsTest {
    @Test
    void persistenceAndSyncCarryOnlyTheExactReference() {
        var card = new CardNumber("  synthetic-reference  ");
        var stored = CardIdentityCodecs.PERSISTENT.encodeStart(NbtOps.INSTANCE, card).getOrThrow();
        assertEquals(card.value(), stored.asString().orElseThrow());
        assertEquals(card, CardIdentityCodecs.PERSISTENT.parse(NbtOps.INSTANCE, stored).getOrThrow());
        var buf = Unpooled.buffer();
        try {
            CardIdentityCodecs.NETWORK.encode(buf, card);
            assertEquals(card, CardIdentityCodecs.NETWORK.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }

    @Test
    void blankAndNonStringSerializedReferencesAreRejected() {
        for (String invalid : new String[] {"", " ", "\t"}) {
            assertTrue(CardIdentityCodecs.PERSISTENT.parse(JsonOps.INSTANCE, new JsonPrimitive(invalid)).error().isPresent());
        }
        assertTrue(CardIdentityCodecs.PERSISTENT.parse(JsonOps.INSTANCE, new JsonPrimitive(1)).error().isPresent());
        var buf = Unpooled.buffer();
        try {
            assertThrows(RuntimeException.class, () -> CardIdentityCodecs.NETWORK.decode(buf));
            buf.clear();
            net.minecraft.network.codec.ByteBufCodecs.fromCodec(com.mojang.serialization.Codec.STRING).encode(buf, " ");
            assertThrows(RuntimeException.class, () -> CardIdentityCodecs.NETWORK.decode(buf));
        } finally { buf.release(); }
    }
}
