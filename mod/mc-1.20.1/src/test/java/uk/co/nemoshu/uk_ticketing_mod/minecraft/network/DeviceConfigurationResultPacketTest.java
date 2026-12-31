package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class DeviceConfigurationResultPacketTest {
    @Test
    void managedIdentifiersRoundTripAtFieldBoundaries() {
        for (int units : new int[]{127, 128, 129, 32_767}) {
            String number = "N".repeat(units);
            String suffix = "😀".repeat((units - 1) / 2) + "x".repeat((units - 1) % 2);
            var effective = new DeviceConfigurationPayloads.EffectiveConfiguration(
                    "BUS", "S" + suffix, "B" + suffix, "R" + suffix);
            String message = DeviceConfigurationPayloads.bindingConfirmation(number);

            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            try {
                DeviceConfigurationPayloads.writeConfigurationNumber(buf, number);
                assertEquals(number, DeviceConfigurationPayloads.readConfigurationNumber(buf));
                buf.writeUtf(message);
                DeviceConfigurationPayloads.writeEffectiveConfiguration(buf, effective);
                assertEquals(message, buf.readUtf());
                assertEquals(effective, DeviceConfigurationPayloads.readEffectiveConfiguration(buf));
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }
    }

    @Test
    void saveLimitCountsTheWholeEncodedPacketInBytes() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (int units : new int[]{32_745, 32_746, 32_767}) {
                buf.clear();
                buf.writeBlockPos(net.minecraft.core.BlockPos.ZERO);
                buf.writeUtf("BUS");
                buf.writeUtf("");
                buf.writeUtf("");
                buf.writeBoolean(true);
                for (int i = 0; i < 4; ++i) buf.writeUtf("");
                DeviceConfigurationPayloads.writeConfigurationNumber(buf, "N".repeat(units));
                // BUS with the six local fields empty uses 22 bytes including the number prefix.
                assertEquals(units + 22, buf.readableBytes());
                assertEquals(units == 32_745, DeviceConfigurationPayloads.fitsSavePacket(buf));
            }
        } finally {
            buf.release();
        }
    }

    @Test
    void resultModeStillHasTheLocalLimit() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            DeviceConfigurationPayloads.writeEffectiveConfiguration(buf,
                    new DeviceConfigurationPayloads.EffectiveConfiguration("M".repeat(129), "", "", ""));
            assertThrows(RuntimeException.class, () -> DeviceConfigurationPayloads.readEffectiveConfiguration(buf));
        } finally {
            buf.release();
        }
    }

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
