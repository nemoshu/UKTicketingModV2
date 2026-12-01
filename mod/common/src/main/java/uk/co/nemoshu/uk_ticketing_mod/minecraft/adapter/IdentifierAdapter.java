package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

public interface IdentifierAdapter<TIdentifier> {
    TIdentifier create(String namespace, String path);
}
