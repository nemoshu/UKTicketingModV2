package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter.CardIdentityCodecs;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;

public final class ModDataComponents {
    public static final DataComponentType<CardNumber> CARD_NUMBER = Registry.register(
            BuiltInRegistries.DATA_COMPONENT_TYPE, UKTicketingMod.id("card_number"),
            DataComponentType.<CardNumber>builder().persistent(CardIdentityCodecs.PERSISTENT)
                    .networkSynchronized(CardIdentityCodecs.NETWORK).build());

    private ModDataComponents() {
    }

    public static void register() {
    }
}
