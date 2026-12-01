package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.PassengerOperatedMachineBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
    public static final BlockEntityType<ValidationDeviceBlockEntity> VALIDATION_DEVICE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            UKTicketingMod.id("validation_device"),
            new BlockEntityType<>(
                    ValidationDeviceBlockEntity::new, java.util.Set.of(
                    ModBlocks.ENTRY_BARRIER,
                    ModBlocks.EXIT_BARRIER,
                    ModBlocks.STANDALONE_VALIDATOR,
                    ModBlocks.CONTINUATION_ENTRY_BARRIER,
                    ModBlocks.CONTINUATION_EXIT_VALIDATOR,
                    ModBlocks.PINK_READER,
                    ModBlocks.BUS_READER,
                    ModBlocks.TRAM_READER
            ))
    );

    public static final BlockEntityType<PassengerOperatedMachineBlockEntity> PASSENGER_OPERATED_MACHINE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            UKTicketingMod.id("passenger_operated_machine"),
            new BlockEntityType<>(
                    PassengerOperatedMachineBlockEntity::new, java.util.Set.of(
                    ModBlocks.PASSENGER_OPERATED_MACHINE
            ))
    );

    private ModBlockEntities() {
    }

    public static void register() {
    }
}
