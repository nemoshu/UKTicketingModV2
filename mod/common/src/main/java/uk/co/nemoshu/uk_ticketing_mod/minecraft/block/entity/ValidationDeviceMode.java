package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public enum ValidationDeviceMode {
    STANDARD_ENTRY(
            "Standard entry",
            DeviceClass.ENTRY_BARRIER,
            ValidationDeviceForm.ENTRY_BARRIER
    ),
    CONTINUATION_ENTRY(
            "Continuation entry",
            DeviceClass.CONTINUATION_ENTRY_BARRIER,
            ValidationDeviceForm.ENTRY_BARRIER
    ),
    STANDARD_EXIT(
            "Standard exit",
            DeviceClass.EXIT_BARRIER,
            ValidationDeviceForm.EXIT_BARRIER
    ),
    STANDARD_BIDIRECTIONAL(
            "Standard bidirectional",
            DeviceClass.STANDALONE_VALIDATOR,
            ValidationDeviceForm.STANDALONE_VALIDATOR
    ),
    CONTINUATION_EXIT(
            "Continuation exit",
            DeviceClass.CONTINUATION_EXIT_VALIDATOR,
            ValidationDeviceForm.STANDALONE_VALIDATOR
    ),
    PINK_ROUTE_ONLY(
            "Pink route only",
            DeviceClass.PINK_READER,
            ValidationDeviceForm.STANDALONE_VALIDATOR
    ),
    TRAM(
            "Tram",
            DeviceClass.TRAM_READER,
            ValidationDeviceForm.STANDALONE_VALIDATOR
    ),
    BUS(
            "Bus",
            DeviceClass.BUS_READER,
            ValidationDeviceForm.BUS_READER
    );

    private final String label;
    private final DeviceClass effectiveDeviceClass;
    private final Set<ValidationDeviceForm> allowedForms;

    ValidationDeviceMode(String label, DeviceClass effectiveDeviceClass, ValidationDeviceForm firstAllowedForm) {
        this.label = label;
        this.effectiveDeviceClass = effectiveDeviceClass;
        this.allowedForms = EnumSet.of(firstAllowedForm);
    }

    public String label() {
        return label;
    }

    public DeviceClass effectiveDeviceClass() {
        return effectiveDeviceClass;
    }

    public boolean isAllowedFor(ValidationDeviceForm form) {
        return allowedForms.contains(form);
    }

    public static ValidationDeviceMode defaultFor(ValidationDeviceForm form) {
        return switch (form) {
            case ENTRY_BARRIER -> STANDARD_ENTRY;
            case EXIT_BARRIER -> STANDARD_EXIT;
            case STANDALONE_VALIDATOR -> STANDARD_BIDIRECTIONAL;
            case BUS_READER -> BUS;
        };
    }

    public static List<ValidationDeviceMode> allowedFor(ValidationDeviceForm form) {
        return Arrays.stream(values())
                .filter(mode -> mode.isAllowedFor(form))
                .toList();
    }

    public static Optional<ValidationDeviceMode> parse(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(valueOf(value.trim()));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
