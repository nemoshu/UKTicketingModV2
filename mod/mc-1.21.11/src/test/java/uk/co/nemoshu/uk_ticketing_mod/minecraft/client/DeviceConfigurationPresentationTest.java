package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.DeviceConfigurationPayloads;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class DeviceConfigurationPresentationTest {
    @Test
    void deviceFieldsAcceptIdentifiersUpToTheNetworkLimit() {
        String longConfigurationNumber = "audience-demo-device-configuration-with-a-long-identifier";

        assertTrue(longConfigurationNumber.length() > 32);
        assertTrue(longConfigurationNumber.length() <= DeviceConfigurationPayloads.MAX_TEXT_LENGTH);
    }

    @Test
    void managedBindingEditsOnlyTheConfigurationNumber() {
        assertEquals(
                new DeviceConfigurationPresentation.Fields(true, false, false, false),
                DeviceConfigurationPresentation.fields(true, ValidationDeviceForm.BUS_READER)
        );
    }

    @Test
    void managedViewNamesTheAppliedModeAndStation() {
        assertEquals(java.util.List.of("Applied at device", "Mode: Continuation entry", "Station: CRY"),
                DeviceConfigurationPresentation.effectiveSummary(
                        ValidationDeviceForm.ENTRY_BARRIER, "CONTINUATION_ENTRY", "CRY", "", ""));
    }

    @Test
    void managedBusViewNamesTheAppliedBusAndRoute() {
        assertEquals(java.util.List.of("Applied at device", "Mode: Bus", "Bus: BUS-1", "Route: 29"),
                DeviceConfigurationPresentation.effectiveSummary(
                        ValidationDeviceForm.BUS_READER, "BUS", "", "BUS-1", "29"));
    }

    @Test
    void localStationDeviceHidesBusFields() {
        assertEquals(
                new DeviceConfigurationPresentation.Fields(false, true, true, false),
                DeviceConfigurationPresentation.fields(false, ValidationDeviceForm.STANDALONE_VALIDATOR)
        );
    }

    @Test
    void localBusDeviceShowsOnlyItsCommonAndBusFields() {
        assertEquals(
                new DeviceConfigurationPresentation.Fields(false, true, false, true),
                DeviceConfigurationPresentation.fields(false, ValidationDeviceForm.BUS_READER)
        );
    }

    @Test
    void validatesOnlyTheFieldsShownForTheSelectedSource() {
        DeviceConfigurationPresentation.Fields managed = DeviceConfigurationPresentation.fields(
                true,
                ValidationDeviceForm.BUS_READER
        );
        DeviceConfigurationPresentation.Fields localStation = DeviceConfigurationPresentation.fields(
                false,
                ValidationDeviceForm.ENTRY_BARRIER
        );
        DeviceConfigurationPresentation.Fields localBus = DeviceConfigurationPresentation.fields(
                false,
                ValidationDeviceForm.BUS_READER
        );

        assertEquals(
                "Enter a configuration number.",
                DeviceConfigurationPresentation.validationMessage(managed, "", "", "", "", "", "").orElseThrow()
        );
        assertEquals(
                "Enter a station.",
                DeviceConfigurationPresentation.validationMessage(localStation, "", "", "", "", "", "").orElseThrow()
        );
        assertEquals(
                "Enter bus, route, driver, and journey identifiers.",
                DeviceConfigurationPresentation.validationMessage(
                        localBus,
                        "",
                        "",
                        "BUS-1",
                        "R1",
                        "",
                        "J1"
                ).orElseThrow()
        );
        assertTrue(DeviceConfigurationPresentation.validationMessage(
                managed,
                "CFG-1",
                "",
                "",
                "",
                "",
                ""
        ).isEmpty());
    }

    @Test
    void stationRequirementGuidanceClearsWhenAStationIsPresent() {
        assertEquals(
                "Station is required for validation.",
                DeviceConfigurationPresentation.stationGuidance(" ").orElseThrow()
        );
        assertTrue(DeviceConfigurationPresentation.stationGuidance("CRS").isEmpty());
    }

    @Test
    void inventoryShortcutIsSuppressedOnlyWhileTypingInADeviceField() {
        assertTrue(DeviceConfigurationPresentation.suppressInventoryShortcut(true, true));
        assertFalse(DeviceConfigurationPresentation.suppressInventoryShortcut(false, true));
        assertFalse(DeviceConfigurationPresentation.suppressInventoryShortcut(true, false));
    }

    @Test
    void everyFormLayoutFitsAboveTheReservedStatusRowAndMinimumGuiHeight() {
        for (DeviceConfigurationPresentation.Fields fields : java.util.List.of(
                DeviceConfigurationPresentation.fields(true, ValidationDeviceForm.BUS_READER),
                DeviceConfigurationPresentation.fields(false, ValidationDeviceForm.ENTRY_BARRIER),
                DeviceConfigurationPresentation.fields(false, ValidationDeviceForm.BUS_READER)
        )) {
            DeviceConfigurationPresentation.Layout layout = DeviceConfigurationPresentation.layout(fields);
            assertTrue(layout.actionY() + 20 <= DeviceConfigurationPresentation.STATUS_Y);
            assertTrue(DeviceConfigurationPresentation.STATUS_Y + 18 <= DeviceConfigurationPresentation.PANEL_HEIGHT);
            assertTrue(DeviceConfigurationPresentation.MANAGED_SUMMARY_Y
                    + (DeviceConfigurationPresentation.MANAGED_SUMMARY_MAX_LINES - 1)
                    * DeviceConfigurationPresentation.MANAGED_SUMMARY_LINE_HEIGHT + 9
                    < DeviceConfigurationPresentation.STATUS_Y);
            assertTrue(DeviceConfigurationPresentation.PANEL_HEIGHT <= 240);
        }
    }
}
