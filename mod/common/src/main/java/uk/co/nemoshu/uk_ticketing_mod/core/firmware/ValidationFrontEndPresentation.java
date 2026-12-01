package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;

public final class ValidationFrontEndPresentation {
    private ValidationFrontEndPresentation() {
    }

    public static String text(ValidationResult result, DeviceClass deviceClass) {
        if (deviceClass == DeviceClass.BUS_READER || deviceClass == DeviceClass.POM) {
            return "Result " + result.resultCode()
                    + result.displayText().map(value -> ": " + value).orElse("");
        }
        return result.displayText().orElse("Seek assistance " + result.resultCode());
    }
}
