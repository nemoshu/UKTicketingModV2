package net.fabricmc.api;

/** Compile-only stand-in for Fabric Loader's interface. It is never packaged; the installed server supplies the real one. */
public interface ModInitializer {
    void onInitialize();
}
