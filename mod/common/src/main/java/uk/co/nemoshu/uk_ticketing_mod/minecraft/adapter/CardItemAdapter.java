package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;

import java.util.Optional;

public interface CardItemAdapter<TItemStack> {
    Optional<CardNumber> readCardNumber(TItemStack itemStack);

    TItemStack writeCardNumber(TItemStack itemStack, CardNumber cardNumber);
}
