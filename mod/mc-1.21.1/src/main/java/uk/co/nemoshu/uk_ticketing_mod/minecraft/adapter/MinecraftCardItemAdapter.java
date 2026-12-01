package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModItems;
import java.util.Optional;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;

public final class MinecraftCardItemAdapter implements CardItemAdapter<ItemStack> {
    @Override
    public Optional<CardNumber> readCardNumber(ItemStack itemStack) {
        if (itemStack == null || !itemStack.is(ModItems.OYSTER_CARD)) {
            return Optional.empty();
        }
        return Optional.ofNullable(itemStack.get(ModDataComponents.CARD_NUMBER));
    }

    @Override
    public ItemStack writeCardNumber(ItemStack itemStack, CardNumber cardNumber) {
        if (itemStack == null || cardNumber == null) {
            throw new IllegalArgumentException("item stack and card number must not be null");
        }
        itemStack.set(ModDataComponents.CARD_NUMBER, cardNumber);
        return itemStack;
    }
}
