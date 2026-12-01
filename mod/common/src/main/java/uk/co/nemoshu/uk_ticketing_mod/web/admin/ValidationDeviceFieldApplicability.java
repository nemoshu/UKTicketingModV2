package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

public final class ValidationDeviceFieldApplicability {
    public enum FieldGroup {
        STATION,
        BUS_CONTEXT
    }

    public record SubmittedFields(
            String stationId,
            String busId,
            String routeId,
            String driverSessionId,
            String farewiseJourneyId
    ) {
        public SubmittedFields {
            stationId = value(stationId);
            busId = value(busId);
            routeId = value(routeId);
            driverSessionId = value(driverSessionId);
            farewiseJourneyId = value(farewiseJourneyId);
        }

        private static String value(String value) {
            return value == null ? "" : value;
        }
    }

    private final Optional<ValidationDeviceForm> selectedForm;
    private final Optional<ValidationDeviceMode> selectedMode;

    private ValidationDeviceFieldApplicability(
            Optional<ValidationDeviceForm> selectedForm,
            Optional<ValidationDeviceMode> selectedMode
    ) {
        this.selectedForm = selectedForm;
        this.selectedMode = selectedMode;
    }

    public static ValidationDeviceFieldApplicability selected(String formText, String modeText) {
        return new ValidationDeviceFieldApplicability(parseForm(formText), ValidationDeviceMode.parse(modeText));
    }

    public boolean recognisedCompatibleSelection() {
        return selectedForm.isPresent()
                && selectedMode.isPresent()
                && selectedMode.get().isAllowedFor(selectedForm.get());
    }

    public boolean applies(FieldGroup fieldGroup) {
        if (!recognisedCompatibleSelection()) {
            return true;
        }
        return modesFor(fieldGroup).contains(selectedMode.orElseThrow());
    }

    public SubmittedFields normalise(SubmittedFields submitted) {
        if (!recognisedCompatibleSelection()) {
            return submitted;
        }
        return new SubmittedFields(
                applies(FieldGroup.STATION) ? submitted.stationId() : "",
                applies(FieldGroup.BUS_CONTEXT) ? submitted.busId() : "",
                applies(FieldGroup.BUS_CONTEXT) ? submitted.routeId() : "",
                applies(FieldGroup.BUS_CONTEXT) ? submitted.driverSessionId() : "",
                applies(FieldGroup.BUS_CONTEXT) ? submitted.farewiseJourneyId() : ""
        );
    }

    public static String markerAttributes(FieldGroup fieldGroup) {
        Set<ValidationDeviceMode> modes = modesFor(fieldGroup);
        Set<ValidationDeviceForm> forms = modes.stream()
                .flatMap(mode -> Arrays.stream(ValidationDeviceForm.values()).filter(mode::isAllowedFor))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ValidationDeviceForm.class)));
        return "data-applicable-forms=\"" + tokens(forms) + "\" data-applicable-modes=\"" + tokens(modes) + "\"";
    }

    public static String modeMarkerAttributes(ValidationDeviceMode mode) {
        String forms = Arrays.stream(ValidationDeviceForm.values())
                .filter(mode::isAllowedFor)
                .map(Enum::name)
                .collect(Collectors.joining(" "));
        return "data-applicable-forms=\"" + forms + "\"";
    }

    private static Set<ValidationDeviceMode> modesFor(FieldGroup fieldGroup) {
        return switch (fieldGroup) {
            case STATION -> Arrays.stream(ValidationDeviceMode.values())
                    .filter(mode -> mode != ValidationDeviceMode.BUS)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(ValidationDeviceMode.class)));
            case BUS_CONTEXT -> EnumSet.of(ValidationDeviceMode.BUS);
        };
    }

    private static String tokens(Set<? extends Enum<?>> values) {
        return values.stream().map(Enum::name).collect(Collectors.joining(" "));
    }

    private static Optional<ValidationDeviceForm> parseForm(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(ValidationDeviceForm.valueOf(value.trim()));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
