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
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
    private static BlockBehaviour.Properties settings(String path) {
        return BlockBehaviour.Properties.of().strength(2.0F).noOcclusion()
                .setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BLOCK, UKTicketingMod.id(path)));
    }

    public static final EntryBarrierBlock ENTRY_BARRIER = register("entry_barrier", new EntryBarrierBlock(settings("entry_barrier")));
    public static final ExitBarrierBlock EXIT_BARRIER = register("exit_barrier", new ExitBarrierBlock(settings("exit_barrier")));
    public static final StandaloneValidatorBlock STANDALONE_VALIDATOR = register("standalone_validator", new StandaloneValidatorBlock(settings("standalone_validator")));
    public static final ContinuationEntryBarrierBlock CONTINUATION_ENTRY_BARRIER = registerBlockOnly("continuation_entry_barrier", new ContinuationEntryBarrierBlock(settings("continuation_entry_barrier")));
    public static final ContinuationExitValidatorBlock CONTINUATION_EXIT_VALIDATOR = registerBlockOnly("continuation_exit_validator", new ContinuationExitValidatorBlock(settings("continuation_exit_validator")));
    public static final PinkReaderBlock PINK_READER = registerBlockOnly("pink_reader", new PinkReaderBlock(settings("pink_reader")));
    public static final BusReaderBlock BUS_READER = register("bus_reader", new BusReaderBlock(settings("bus_reader")));
    public static final TramReaderBlock TRAM_READER = registerBlockOnly("tram_reader", new TramReaderBlock(settings("tram_reader")));
    public static final PassengerOperatedMachineBlock PASSENGER_OPERATED_MACHINE = register("passenger_operated_machine", new PassengerOperatedMachineBlock(settings("passenger_operated_machine")));
    public static final BarrierSideCoverBlock BARRIER_SIDE_COVER = register("barrier_side_cover", new BarrierSideCoverBlock(settings("barrier_side_cover")));
    // This helper's collision depends on the live base state, not its own facing.
    public static final BarrierUpperTargetBlock BARRIER_UPPER_TARGET = registerBlockOnly("barrier_upper_target",
            new BarrierUpperTargetBlock(settings("barrier_upper_target").dynamicShape()));
    public static final ValidatorPoleBlock VALIDATOR_POLE = register("validator_pole", new ValidatorPoleBlock(settings("validator_pole")));

    private ModBlocks() {
    }

    public static void register() {
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> {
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
        Registry.register(BuiltInRegistries.ITEM, UKTicketingMod.id(path), new BlockItem(registered, new Item.Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, UKTicketingMod.id(path))).useBlockDescriptionPrefix()));
        return registered;
    }

    private static <T extends Block> T registerBlockOnly(String path, T block) {
        return Registry.register(BuiltInRegistries.BLOCK, UKTicketingMod.id(path), block);
    }
}
