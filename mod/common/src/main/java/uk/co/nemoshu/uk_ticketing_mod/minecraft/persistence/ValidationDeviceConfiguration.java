package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TicketMediumClass;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

import java.util.Optional;
import java.util.Set;

public record ValidationDeviceConfiguration(
        String configurationNumber,
        ValidationDeviceForm form,
        ValidationDeviceMode mode,
        Optional<StationId> stationId,
        String displayLabel,
        boolean acceptsOyster,
        Optional<BusJourneyContext> busJourneyContext
) {
    public ValidationDeviceConfiguration {
        if (configurationNumber == null || configurationNumber.isBlank() || form == null || mode == null) {
            throw new IllegalArgumentException("validation device configuration required fields must be present");
        }
        configurationNumber = normaliseNumber(configurationNumber);
        if (!mode.isAllowedFor(form)) {
            throw new IllegalArgumentException("mode is not valid for the selected device form");
        }
        stationId = stationId == null ? Optional.empty() : stationId;
        displayLabel = displayLabel == null ? "" : displayLabel.trim();
        busJourneyContext = busJourneyContext == null ? Optional.empty() : busJourneyContext;
    }

    public static String normaliseNumber(String configurationNumber) {
        configurationNumber = configurationNumber.trim();
        if (!configurationNumber.matches("[A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException("configuration number must contain only letters, numbers, dots, underscores, and hyphens");
        }
        return configurationNumber;
    }

    public DeviceClass effectiveDeviceClass() {
        return mode.effectiveDeviceClass();
    }

    public DeviceConfiguration toDeviceConfiguration(DeviceId deviceId) {
        return new DeviceConfiguration(
                deviceId,
                effectiveDeviceClass(),
                stationId,
                acceptsOyster ? Set.of(TicketMediumClass.OYSTER) : Set.of(),
                busJourneyContext,
                displayLabel
        );
    }
}
