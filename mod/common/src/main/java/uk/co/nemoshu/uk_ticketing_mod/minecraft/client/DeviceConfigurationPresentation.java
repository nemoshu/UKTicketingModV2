package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

import java.util.List;
import java.util.Optional;

final class DeviceConfigurationPresentation {
    static final int PANEL_WIDTH = 292;
    static final int PANEL_HEIGHT = 234;
    static final int LEFT_X = 10;
    static final int RIGHT_X = 150;
    static final int COLUMN_WIDTH = 132;
    static final int FULL_WIDTH = 272;
    static final int SOURCE_LABEL_Y = 18;
    static final int SOURCE_BUTTON_Y = 28;
    static final int ROW_ONE_LABEL_Y = 52;
    static final int ROW_ONE_FIELD_Y = 62;
    static final int ROW_TWO_LABEL_Y = 84;
    static final int ROW_TWO_FIELD_Y = 94;
    static final int ROW_THREE_LABEL_Y = 116;
    static final int ROW_THREE_FIELD_Y = 126;
    static final int STATUS_Y = 208;
    static final int MANAGED_SUMMARY_Y = 152;
    static final int MANAGED_SUMMARY_LINE_HEIGHT = 14;
    static final int MANAGED_SUMMARY_MAX_LINES = 4;

    private DeviceConfigurationPresentation() {
    }

    static Fields fields(boolean managedBinding, ValidationDeviceForm form) {
        if (managedBinding) {
            return new Fields(true, false, false, false);
        }
        boolean bus = form == ValidationDeviceForm.BUS_READER;
        return new Fields(false, true, !bus, bus);
    }

    static Layout layout(Fields fields) {
        if (fields.configurationNumber()) {
            return new Layout(0, 0, 124, 94);
        }
        if (fields.busContext()) {
            return new Layout(148, 158, 182, 0);
        }
        return new Layout(94, 104, 128, 160);
    }

    static Optional<String> validationMessage(
            Fields fields,
            String configurationNumber,
            String stationId,
            String busId,
            String routeId,
            String driverSessionId,
            String farewiseJourneyId
    ) {
        if (fields.configurationNumber() && blank(configurationNumber)) {
            return Optional.of("Enter a configuration number.");
        }
        if (fields.station() && blank(stationId)) {
            return Optional.of("Enter a station.");
        }
        if (fields.busContext() && (blank(busId) || blank(routeId)
                || blank(driverSessionId) || blank(farewiseJourneyId))) {
            return Optional.of("Enter bus, route, driver, and journey identifiers.");
        }
        return Optional.empty();
    }

    static Optional<String> stationGuidance(String stationId) {
        if (blank(stationId)) {
            return Optional.of("Station is required for validation.");
        }
        return Optional.empty();
    }

    static boolean suppressInventoryShortcut(boolean textFieldFocused, boolean inventoryKey) {
        return textFieldFocused && inventoryKey;
    }

    static List<String> effectiveSummary(ValidationDeviceForm form, String mode,
                                         String stationId, String busId, String routeId) {
        String modeName = ValidationDeviceMode.parse(mode)
                .map(ValidationDeviceMode::label)
                .orElse(mode);
        if (form == ValidationDeviceForm.BUS_READER) {
            return List.of("Applied at device", "Mode: " + modeName,
                    "Bus: " + textOrNone(busId), "Route: " + textOrNone(routeId));
        }
        return List.of("Applied at device", "Mode: " + modeName,
                "Station: " + textOrNone(stationId));
    }

    private static String textOrNone(String value) {
        return value == null || value.isBlank() ? "(none)" : value;
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    record Fields(boolean configurationNumber, boolean label, boolean station, boolean busContext) {
    }

    record Layout(int modeLabelY, int modeButtonY, int actionY, int helpY) {
    }
}
