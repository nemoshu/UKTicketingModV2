package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;

public interface TicketValidationFirmware {
    ValidationResult processInteraction(ValidationInteraction interaction);

    default ValidationResult configurationFailure(DeviceClass deviceClass) {
        return ValidationFrontEndPresentation.configurationFailure(deviceClass, OysterResultCodeMapper.OYSTER_UNSUPPORTED);
    }
}
