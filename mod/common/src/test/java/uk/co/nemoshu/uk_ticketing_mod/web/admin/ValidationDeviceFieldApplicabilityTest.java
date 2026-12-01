package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ValidationDeviceFieldApplicabilityTest {
    @Test
    void everySupportedFormModePairUsesTheEnumCompatibilityMatrix() {
        for (ValidationDeviceForm form : ValidationDeviceForm.values()) {
            for (ValidationDeviceMode mode : ValidationDeviceMode.values()) {
                ValidationDeviceFieldApplicability applicability =
                        ValidationDeviceFieldApplicability.selected(form.name(), mode.name());
                assertEquals(mode.isAllowedFor(form), applicability.recognisedCompatibleSelection());
            }
        }
    }

    @Test
    void normalisesOnlySuccessfulApplicableContext() {
        ValidationDeviceFieldApplicability.SubmittedFields submitted =
                new ValidationDeviceFieldApplicability.SubmittedFields("station", "bus", "route", "driver", "journey");

        assertEquals(
                new ValidationDeviceFieldApplicability.SubmittedFields("station", "", "", "", ""),
                ValidationDeviceFieldApplicability.selected(
                        ValidationDeviceForm.ENTRY_BARRIER.name(), ValidationDeviceMode.STANDARD_ENTRY.name()
                ).normalise(submitted)
        );
        assertEquals(
                new ValidationDeviceFieldApplicability.SubmittedFields("", "bus", "route", "driver", "journey"),
                ValidationDeviceFieldApplicability.selected(
                        ValidationDeviceForm.BUS_READER.name(), ValidationDeviceMode.BUS.name()
                ).normalise(submitted)
        );
        assertEquals(submitted, ValidationDeviceFieldApplicability.selected(
                ValidationDeviceForm.ENTRY_BARRIER.name(), ValidationDeviceMode.BUS.name()
        ).normalise(submitted));
    }

    @Test
    void serverMarkersAreDerivedFromAllowedModes() {
        String station = ValidationDeviceFieldApplicability.markerAttributes(
                ValidationDeviceFieldApplicability.FieldGroup.STATION
        );
        String bus = ValidationDeviceFieldApplicability.markerAttributes(
                ValidationDeviceFieldApplicability.FieldGroup.BUS_CONTEXT
        );

        assertTrue(station.contains("STANDALONE_VALIDATOR"));
        assertFalse(station.contains("data-applicable-modes=\"BUS"));
        assertTrue(bus.contains("data-applicable-forms=\"BUS_READER\""));
        assertTrue(bus.contains("data-applicable-modes=\"BUS\""));
        Arrays.stream(ValidationDeviceMode.values()).forEach(mode -> {
            String marker = ValidationDeviceFieldApplicability.modeMarkerAttributes(mode);
            Arrays.stream(ValidationDeviceForm.values()).forEach(form ->
                    assertEquals(mode.isAllowedFor(form), marker.contains(form.name()))
            );
        });
    }
}
