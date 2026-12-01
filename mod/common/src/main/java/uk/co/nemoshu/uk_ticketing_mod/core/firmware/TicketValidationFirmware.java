package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

public interface TicketValidationFirmware {
    ValidationResult processInteraction(ValidationInteraction interaction);
}
