package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class DeviceConfigurationResultPacketTest {
    @Test
    void effectiveConfigurationRoundTripsAfterBind() {
        var effective = new DeviceConfigurationPayloads.EffectiveConfiguration(
                "CONTINUATION_ENTRY", "CRY", "", "");
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            DeviceConfigurationPayloads.writeEffectiveConfiguration(buffer, effective);
            assertEquals(effective, DeviceConfigurationPayloads.readEffectiveConfiguration(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
