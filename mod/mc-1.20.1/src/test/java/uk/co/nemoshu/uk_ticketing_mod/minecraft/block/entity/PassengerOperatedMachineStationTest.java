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
        CompoundTag nbt = new CompoundTag();
        assertTrue(PassengerOperatedMachineBlockEntity.readStation(nbt).isEmpty());
        PassengerOperatedMachineBlockEntity.writeStation(nbt, Optional.of(new StationId("A")));
        assertEquals(new StationId("A"), PassengerOperatedMachineBlockEntity.readStation(nbt).orElseThrow());
        PassengerOperatedMachineBlockEntity.writeStation(nbt, Optional.empty());
        assertTrue(PassengerOperatedMachineBlockEntity.readStation(nbt).isEmpty());
        nbt.putInt("stationId", 3);
        assertTrue(PassengerOperatedMachineBlockEntity.readStation(nbt).isEmpty());
    }
}
