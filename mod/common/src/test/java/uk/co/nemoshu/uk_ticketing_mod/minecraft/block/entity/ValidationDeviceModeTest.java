package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ValidationDeviceModeTest {
    @Test
    void exposesAllowedModesByPhysicalForm() {
        assertEquals(
                List.of(ValidationDeviceMode.STANDARD_ENTRY, ValidationDeviceMode.CONTINUATION_ENTRY),
                ValidationDeviceMode.allowedFor(ValidationDeviceForm.ENTRY_BARRIER)
        );
        assertEquals(
                List.of(ValidationDeviceMode.STANDARD_EXIT),
                ValidationDeviceMode.allowedFor(ValidationDeviceForm.EXIT_BARRIER)
        );
        assertEquals(
                List.of(
                        ValidationDeviceMode.STANDARD_BIDIRECTIONAL,
                        ValidationDeviceMode.CONTINUATION_EXIT,
                        ValidationDeviceMode.PINK_ROUTE_ONLY,
                        ValidationDeviceMode.TRAM
                ),
                ValidationDeviceMode.allowedFor(ValidationDeviceForm.STANDALONE_VALIDATOR)
        );
        assertEquals(
                List.of(ValidationDeviceMode.BUS),
                ValidationDeviceMode.allowedFor(ValidationDeviceForm.BUS_READER)
        );
    }

    @Test
    void mapsModesToEffectiveFirmwareClasses() {
        assertEquals(DeviceClass.ENTRY_BARRIER, ValidationDeviceMode.STANDARD_ENTRY.effectiveDeviceClass());
        assertEquals(DeviceClass.CONTINUATION_ENTRY_BARRIER, ValidationDeviceMode.CONTINUATION_ENTRY.effectiveDeviceClass());
        assertEquals(DeviceClass.EXIT_BARRIER, ValidationDeviceMode.STANDARD_EXIT.effectiveDeviceClass());
        assertEquals(DeviceClass.STANDALONE_VALIDATOR, ValidationDeviceMode.STANDARD_BIDIRECTIONAL.effectiveDeviceClass());
        assertEquals(DeviceClass.CONTINUATION_EXIT_VALIDATOR, ValidationDeviceMode.CONTINUATION_EXIT.effectiveDeviceClass());
        assertEquals(DeviceClass.PINK_READER, ValidationDeviceMode.PINK_ROUTE_ONLY.effectiveDeviceClass());
        assertEquals(DeviceClass.TRAM_READER, ValidationDeviceMode.TRAM.effectiveDeviceClass());
        assertEquals(DeviceClass.BUS_READER, ValidationDeviceMode.BUS.effectiveDeviceClass());
    }

    @Test
    void rejectsIncompatibleFormAndModePairs() {
        assertTrue(ValidationDeviceMode.CONTINUATION_ENTRY.isAllowedFor(ValidationDeviceForm.ENTRY_BARRIER));
        assertFalse(ValidationDeviceMode.CONTINUATION_ENTRY.isAllowedFor(ValidationDeviceForm.STANDALONE_VALIDATOR));
        assertTrue(ValidationDeviceMode.TRAM.isAllowedFor(ValidationDeviceForm.STANDALONE_VALIDATOR));
        assertFalse(ValidationDeviceMode.TRAM.isAllowedFor(ValidationDeviceForm.BUS_READER));
        assertTrue(ValidationDeviceMode.BUS.isAllowedFor(ValidationDeviceForm.BUS_READER));
        assertFalse(ValidationDeviceMode.BUS.isAllowedFor(ValidationDeviceForm.STANDALONE_VALIDATOR));
    }
}
