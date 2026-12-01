package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.BarrierSideCoverBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.BarrierUpperTargetBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.BusReaderBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.ContinuationEntryBarrierBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.ContinuationExitValidatorBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.EntryBarrierBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.ExitBarrierBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.PassengerOperatedMachineBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.PinkReaderBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.StandaloneValidatorBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.TramReaderBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.ValidatorPoleBlock;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
    private static final BlockBehaviour.Properties DEVICE_SETTINGS = BlockBehaviour.Properties.of().strength(2.0F).noOcclusion();

    public static final EntryBarrierBlock ENTRY_BARRIER = register("entry_barrier", new EntryBarrierBlock(DEVICE_SETTINGS));
    public static final ExitBarrierBlock EXIT_BARRIER = register("exit_barrier", new ExitBarrierBlock(DEVICE_SETTINGS));
    public static final StandaloneValidatorBlock STANDALONE_VALIDATOR = register("standalone_validator", new StandaloneValidatorBlock(DEVICE_SETTINGS));
    public static final ContinuationEntryBarrierBlock CONTINUATION_ENTRY_BARRIER = registerBlockOnly("continuation_entry_barrier", new ContinuationEntryBarrierBlock(DEVICE_SETTINGS));
    public static final ContinuationExitValidatorBlock CONTINUATION_EXIT_VALIDATOR = registerBlockOnly("continuation_exit_validator", new ContinuationExitValidatorBlock(DEVICE_SETTINGS));
    public static final PinkReaderBlock PINK_READER = registerBlockOnly("pink_reader", new PinkReaderBlock(DEVICE_SETTINGS));
    public static final BusReaderBlock BUS_READER = register("bus_reader", new BusReaderBlock(DEVICE_SETTINGS));
    public static final TramReaderBlock TRAM_READER = registerBlockOnly("tram_reader", new TramReaderBlock(DEVICE_SETTINGS));
    public static final PassengerOperatedMachineBlock PASSENGER_OPERATED_MACHINE = register("passenger_operated_machine", new PassengerOperatedMachineBlock(DEVICE_SETTINGS));
    public static final BarrierSideCoverBlock BARRIER_SIDE_COVER = register("barrier_side_cover", new BarrierSideCoverBlock(DEVICE_SETTINGS));
    // This helper's collision depends on the live base state, not its own facing.
    public static final BarrierUpperTargetBlock BARRIER_UPPER_TARGET = registerBlockOnly("barrier_upper_target",
            new BarrierUpperTargetBlock(BlockBehaviour.Properties.of().strength(2.0F).noOcclusion().dynamicShape()));
    public static final ValidatorPoleBlock VALIDATOR_POLE = register("validator_pole", new ValidatorPoleBlock(DEVICE_SETTINGS));

    private ModBlocks() {
    }

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
            entries.accept(ENTRY_BARRIER);
            entries.accept(EXIT_BARRIER);
            entries.accept(STANDALONE_VALIDATOR);
            entries.accept(BUS_READER);
            entries.accept(PASSENGER_OPERATED_MACHINE);
            entries.accept(BARRIER_SIDE_COVER);
            entries.accept(VALIDATOR_POLE);
        });
    }

    private static <T extends Block> T register(String path, T block) {
        T registered = Registry.register(BuiltInRegistries.BLOCK, UKTicketingMod.id(path), block);
        Registry.register(BuiltInRegistries.ITEM, UKTicketingMod.id(path), new BlockItem(registered, new Item.Properties()));
        return registered;
    }

    private static <T extends Block> T registerBlockOnly(String path, T block) {
        return Registry.register(BuiltInRegistries.BLOCK, UKTicketingMod.id(path), block);
    }
}
