package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.PassengerOperatedMachineBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;

public final class ModBlockEntities {
    public static final BlockEntityType<ValidationDeviceBlockEntity> VALIDATION_DEVICE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            UKTicketingMod.id("validation_device"),
            FabricBlockEntityTypeBuilder.create(
                    ValidationDeviceBlockEntity::new,
                    ModBlocks.ENTRY_BARRIER,
                    ModBlocks.EXIT_BARRIER,
                    ModBlocks.STANDALONE_VALIDATOR,
                    ModBlocks.CONTINUATION_ENTRY_BARRIER,
                    ModBlocks.CONTINUATION_EXIT_VALIDATOR,
                    ModBlocks.PINK_READER,
                    ModBlocks.BUS_READER,
                    ModBlocks.TRAM_READER
            ).build()
    );

    public static final BlockEntityType<PassengerOperatedMachineBlockEntity> PASSENGER_OPERATED_MACHINE = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            UKTicketingMod.id("passenger_operated_machine"),
            FabricBlockEntityTypeBuilder.create(
                    PassengerOperatedMachineBlockEntity::new,
                    ModBlocks.PASSENGER_OPERATED_MACHINE
            ).build()
    );

    private ModBlockEntities() {
    }

    public static void register() {
    }
}
