package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.DeviceConfigurationScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;

class TypedPayloadTest {
    @Test
    void managedIdentifiersRoundTripAtFieldBoundaries() {
        for (int units : new int[]{127, 128, 129, 32_767}) {
            String number = "N".repeat(units);
            String suffix = "😀".repeat((units - 1) / 2) + "x".repeat((units - 1) % 2);
            var effective = new DeviceConfigurationPayloads.EffectiveConfiguration(
                    "BUS", "S" + suffix, "B" + suffix, "R" + suffix);
            String message = DeviceConfigurationPayloads.bindingConfirmation(number);
            roundTrip(DeviceConfigurationPayloads.Save.CODEC, new DeviceConfigurationPayloads.Save(
                    BlockPos.ZERO, "BUS", "", "", true, "", "", "", "", number));
            roundTrip(DeviceConfigurationPayloads.Result.CODEC,
                    new DeviceConfigurationPayloads.Result(true, message, Optional.of(effective)));
        }
    }

    @Test
    void saveLimitCountsTheWholeEncodedPacketInBytes() {
        for (int units : new int[]{32_745, 32_746, 32_767}) {
            var save = new DeviceConfigurationPayloads.Save(BlockPos.ZERO, "BUS", "", "", true,
                    "", "", "", "", "N".repeat(units));
            var buf = buffer();
            try {
                DeviceConfigurationPayloads.Save.CODEC.encode(buf, save);
                // BUS with the six local fields empty uses 22 bytes including the number prefix.
                assertEquals(units + 22, buf.readableBytes());
                assertEquals(units == 32_745, save.fitsSavePacket());
                assertEquals("N".repeat(units), save.configurationNumber());
            } finally {
                buf.release();
            }
        }
    }

    @Test
    void localFieldsAndResultModeKeepTheirLimits() {
        String ok = "x".repeat(128);
        roundTrip(DeviceConfigurationPayloads.Save.CODEC, new DeviceConfigurationPayloads.Save(
                BlockPos.ZERO, ok, ok, ok, true, ok, ok, ok, ok, ""));
        var buf = buffer();
        try {
            for (int field = 0; field < 7; field++) {
                buf.clear();
                String[] fields = {"BUS", "", "", "", "", "", ""};
                fields[field] = "x".repeat(129);
                var save = new DeviceConfigurationPayloads.Save(BlockPos.ZERO, fields[0], fields[1],
                        fields[2], true, fields[3], fields[4], fields[5], fields[6], "");
                assertThrows(RuntimeException.class, () -> DeviceConfigurationPayloads.Save.CODEC.encode(buf, save));
            }
            buf.clear();
            DeviceConfigurationPayloads.writeEffectiveConfiguration(buf,
                    new DeviceConfigurationPayloads.EffectiveConfiguration("M".repeat(129), "", "", ""));
            assertThrows(RuntimeException.class, () -> DeviceConfigurationPayloads.readEffectiveConfiguration(buf));
        } finally {
            buf.release();
        }
    }

    @Test
    void catalogueSelectionsReturnTheEntireKey() {
        for (String action : List.of("preview_travelcard", "concession")) {
            roundTrip(PomPayloads.Command.CODEC, new PomPayloads.Command(BlockPos.ZERO, action, "é".repeat(129)));
        }
    }

    @Test
    void commandsAndRepliesRoundTripAsTypedPayloads() {
        var pos = new BlockPos(-8, 64, 11);
        roundTrip(PomPayloads.Command.CODEC, new PomPayloads.Command(pos, "top_up", "20.00"));
        roundTrip(DeviceConfigurationPayloads.Save.CODEC, new DeviceConfigurationPayloads.Save(pos,
                "ENTRY", "SYN", "Synthetic", true, "bus", "route", "driver", "journey", "cfg"));
        roundTrip(PomPayloads.Result.CODEC, new PomPayloads.Result(false, "refused", Optional.empty()));
        roundTrip(DeviceConfigurationPayloads.Result.CODEC, new DeviceConfigurationPayloads.Result(true, "saved",
                Optional.of(new DeviceConfigurationPayloads.EffectiveConfiguration("ENTRY", "SYN", "", ""))));
        assertEquals(PomPayloads.COMMAND, new PomPayloads.Command(pos, "history", "").type());
    }

    @Test
    void screenOpeningAndSnapshotResultsPreserveTypedData() {
        var snapshot = new PomSnapshot(PomView.CARD_HOME, Optional.empty(), false, Optional.empty(), "0.00",
                List.of(), "Adult", List.of(), Optional.empty(), List.of(), false, List.of());
        roundTrip(PomScreenHandler.OpeningData.CODEC, new PomScreenHandler.OpeningData(BlockPos.ZERO, snapshot));
        roundTrip(PomPayloads.Result.CODEC, new PomPayloads.Result(true, "shown", Optional.of(snapshot)));
        roundTrip(DeviceConfigurationScreenHandler.OpeningData.CODEC,
                new DeviceConfigurationScreenHandler.OpeningData(BlockPos.ZERO, "BARRIER", "ENTRY", true,
                        List.of("ENTRY", "EXIT"), "SYN", "label", false, "", "", "", "", ""));
    }

    @Test
    void malformedTruncatedAndOverlongCommandsAreRejected() {
        var buf = buffer();
        try {
            buf.writeBlockPos(BlockPos.ZERO);
            buf.writeUtf("x".repeat(65));
            buf.writeUtf("");
            assertThrows(RuntimeException.class, () -> PomPayloads.Command.CODEC.decode(buf));
            buf.clear();
            buf.writeBlockPos(BlockPos.ZERO);
            assertThrows(RuntimeException.class, () -> DeviceConfigurationPayloads.Save.CODEC.decode(buf));
            buf.clear();
            assertThrows(RuntimeException.class, () -> PomPayloads.Command.CODEC.encode(buf,
                    new PomPayloads.Command(BlockPos.ZERO, "top_up", "x".repeat(129))));
        } finally { buf.release(); }
    }

    @Test
    void negativeAndImpossibleScreenCollectionSizesAreRejected() {
        for (int count : new int[] {-1, Integer.MAX_VALUE}) {
            var buf = buffer();
            try {
                buf.writeBlockPos(BlockPos.ZERO);
                buf.writeUtf("BARRIER");
                buf.writeUtf("ENTRY");
                buf.writeBoolean(true);
                buf.writeInt(count);
                assertThrows(IllegalArgumentException.class, () -> DeviceConfigurationScreenHandler.OpeningData.CODEC.decode(buf));
                buf.clear();
                buf.writeEnum(PomView.CARD_HOME);
                buf.writeBoolean(false);
                buf.writeBoolean(false);
                buf.writeBoolean(false);
                buf.writeUtf("0.00");
                buf.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> PomScreenHandler.readSnapshot(buf));
            } finally { buf.release(); }
        }
    }

    private static RegistryFriendlyByteBuf buffer() {
        return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
    }

    private static <T> void roundTrip(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var buf = buffer();
        try {
            codec.encode(buf, value);
            assertEquals(value, codec.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally { buf.release(); }
    }
}
