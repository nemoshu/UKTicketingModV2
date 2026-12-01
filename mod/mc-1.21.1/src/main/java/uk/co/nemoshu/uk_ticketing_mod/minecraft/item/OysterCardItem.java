package uk.co.nemoshu.uk_ticketing_mod.minecraft.item;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter.MinecraftCardItemAdapter;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class OysterCardItem extends Item {
    private static final MinecraftCardItemAdapter CARD_ADAPTER = new MinecraftCardItemAdapter();

    public OysterCardItem(Properties settings) {
        super(settings);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext world, List<Component> tooltip, TooltipFlag context) {
        Optional<CardNumber> cardNumber = CARD_ADAPTER.readCardNumber(stack);
        tooltip.add(Component.literal(cardNumber.map(value -> "Card " + value.value()).orElse("Unissued Nautilus Card")));
    }
}
