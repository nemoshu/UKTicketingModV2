package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

public interface TextAdapter<TText> {
    TText literal(String value);

    TText translatable(String translationKey);
}
