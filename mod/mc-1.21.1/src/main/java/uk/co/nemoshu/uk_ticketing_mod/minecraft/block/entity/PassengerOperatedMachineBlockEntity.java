package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlockEntities;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class PassengerOperatedMachineBlockEntity extends BlockEntity {
    private Optional<StationId> stationId = Optional.empty();

    public PassengerOperatedMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PASSENGER_OPERATED_MACHINE, pos, state);
    }

    public Optional<StationId> stationId() {
        return stationId;
    }

    public void setStationId(StationId station) {
        stationId = Optional.ofNullable(station);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(nbt, registries);
        writeStation(nbt, stationId);
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(nbt, registries);
        stationId = readStation(nbt);
    }

    static void writeStation(CompoundTag nbt, Optional<StationId> station) {
        nbt.remove("stationId");
        station.ifPresent(value -> nbt.putString("stationId", value.value()));
    }

    static Optional<StationId> readStation(CompoundTag nbt) {
        return nbt.contains("stationId", net.minecraft.nbt.Tag.TAG_STRING) && !nbt.getString("stationId").isBlank()
                ? Optional.of(new StationId(nbt.getString("stationId"))) : Optional.empty();
    }
}
