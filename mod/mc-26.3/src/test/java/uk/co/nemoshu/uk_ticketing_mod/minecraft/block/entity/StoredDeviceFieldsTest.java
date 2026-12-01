package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StoredDeviceFieldsTest {
    @Test
    void absentModeUsesTheBlockDefaultButUnknownOrWrongTypeFailsClosed() {
        var nbt = new CompoundTag();
        var fallback = ValidationDeviceMode.STANDARD_ENTRY;
        assertEquals(fallback, StoredDeviceFields.mode(input(nbt), fallback).orElseThrow());
        nbt.putString("mode", "NOT_A_MODE");
        assertTrue(StoredDeviceFields.mode(input(nbt), fallback).isEmpty());
        nbt.putInt("mode", 3);
        assertTrue(StoredDeviceFields.mode(input(nbt), fallback).isEmpty());
        nbt.putString("mode", "STANDARD_EXIT");
        assertEquals(ValidationDeviceMode.STANDARD_EXIT, StoredDeviceFields.mode(input(nbt), fallback).orElseThrow());
    }

    @Test
    void absentFlagRetainsDefaultButPresentMalformedOrFalseDoesNotEnableIt() {
        var nbt = new CompoundTag();
        for (String key : new String[]{"validMode", "acceptsOyster"}) {
            assertTrue(StoredDeviceFields.flag(input(nbt), key, true));
            nbt.putString(key, "true");
            assertFalse(StoredDeviceFields.flag(input(nbt), key, true));
            nbt.putBoolean(key, false);
            assertFalse(StoredDeviceFields.flag(input(nbt), key, true));
            nbt.putBoolean(key, true);
            assertTrue(StoredDeviceFields.flag(input(nbt), key, false));
        }
    }

    private static ValueInput input(CompoundTag nbt) {
        return TagValueInput.create(ProblemReporter.DISCARDING, RegistryAccess.EMPTY, nbt);
    }
}
