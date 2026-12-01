package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import net.minecraft.nbt.CompoundTag;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PassengerOperatedMachineStationTest {
    @Test
    void blockEntityStationCodecRoundTripsAndClearsTheBinding() {
        var output = net.minecraft.world.level.storage.TagValueOutput.createWithoutContext(net.minecraft.util.ProblemReporter.DISCARDING);
        assertTrue(StoredDeviceFields.readStation(input(output.buildResult())).isEmpty());
        StoredDeviceFields.writeStation(output, Optional.of(new StationId("A")));
        assertEquals(new StationId("A"), StoredDeviceFields.readStation(input(output.buildResult())).orElseThrow());
        StoredDeviceFields.writeStation(output, Optional.empty());
        assertTrue(StoredDeviceFields.readStation(input(output.buildResult())).isEmpty());
        output.putInt("stationId", 3);
        assertTrue(StoredDeviceFields.readStation(input(output.buildResult())).isEmpty());
    }

    private static net.minecraft.world.level.storage.ValueInput input(CompoundTag nbt) {
        return net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,
                net.minecraft.core.RegistryAccess.EMPTY, nbt);
    }
}
