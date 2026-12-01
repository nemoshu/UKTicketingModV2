package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminPublishedFareDataReferences;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class DeviceConfigurationStationValidationTest {
    private static final AdminPublishedFareDataReferences.References REFERENCES =
            new AdminPublishedFareDataReferences.References(
                    List.of(new AdminPublishedFareDataReferences.Option("CRS", "Central Rail Station")),
                    List.of());

    @Test
    void localRailAndTramModesRejectUnknownOrMissingPublishedStations() {
        assertDoesNotThrow(() -> DeviceConfigurationPayloads.requireLocalStation(
                ValidationDeviceForm.ENTRY_BARRIER, "CRS", REFERENCES));
        assertThrows(IllegalArgumentException.class, () -> DeviceConfigurationPayloads.requireLocalStation(
                ValidationDeviceForm.ENTRY_BARRIER, "CRCRS", REFERENCES));
        assertThrows(IllegalArgumentException.class, () -> DeviceConfigurationPayloads.requireLocalStation(
                ValidationDeviceForm.STANDALONE_VALIDATOR, "", REFERENCES));
    }

    @Test
    void busReadersDoNotRequireAStation() {
        assertDoesNotThrow(() -> DeviceConfigurationPayloads.requireLocalStation(
                ValidationDeviceForm.BUS_READER, "", REFERENCES));
    }
}
