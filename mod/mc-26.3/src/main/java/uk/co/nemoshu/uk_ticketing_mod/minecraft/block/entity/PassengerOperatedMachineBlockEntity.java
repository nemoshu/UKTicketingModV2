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
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput nbt) {
        super.saveAdditional(nbt);
        StoredDeviceFields.writeStation(nbt, stationId);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput nbt) {
        super.loadAdditional(nbt);
        stationId = StoredDeviceFields.readStation(nbt);
    }
}
