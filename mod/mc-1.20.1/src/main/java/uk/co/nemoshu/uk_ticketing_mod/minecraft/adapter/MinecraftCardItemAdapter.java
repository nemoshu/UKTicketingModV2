package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModItems;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class MinecraftCardItemAdapter implements CardItemAdapter<ItemStack> {
    private static final String ROOT_KEY = "uk_ticketing_mod";
    private static final String SCHEMA_VERSION_KEY = "schemaVersion";
    private static final String CARD_NUMBER_KEY = "cardNumber";
    private static final int SCHEMA_VERSION = 1;

    @Override
    public Optional<CardNumber> readCardNumber(ItemStack itemStack) {
        if (itemStack == null || !itemStack.is(ModItems.OYSTER_CARD)) {
            return Optional.empty();
        }
        CompoundTag root = itemStack.getTagElement(ROOT_KEY);
        if (root == null || root.getInt(SCHEMA_VERSION_KEY) != SCHEMA_VERSION || !root.contains(CARD_NUMBER_KEY)) {
            return Optional.empty();
        }
        String cardNumber = root.getString(CARD_NUMBER_KEY);
        if (cardNumber.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new CardNumber(cardNumber));
    }

    @Override
    public ItemStack writeCardNumber(ItemStack itemStack, CardNumber cardNumber) {
        if (itemStack == null || cardNumber == null) {
            throw new IllegalArgumentException("item stack and card number must not be null");
        }
        CompoundTag root = itemStack.getOrCreateTagElement(ROOT_KEY);
        root.putInt(SCHEMA_VERSION_KEY, SCHEMA_VERSION);
        root.putString(CARD_NUMBER_KEY, cardNumber.value());
        return itemStack;
    }
}
