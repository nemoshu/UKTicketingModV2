package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import java.util.Optional;

public record ValidationResult(int resultCode, Optional<String> displayText, ValidationCue cue) {
    public ValidationResult(int resultCode, Optional<String> displayText) {
        this(resultCode, displayText, ValidationCue.STANDARD);
    }

    public ValidationResult {
        if (resultCode < 0) {
            throw new IllegalArgumentException("result code must be non-negative");
        }
        displayText = displayText == null ? Optional.empty() : displayText;
        cue = cue == null ? ValidationCue.STANDARD : cue;
        if (cue == ValidationCue.EMERGENCY_FARE && resultCode != 0) {
            throw new IllegalArgumentException("an emergency-fare cue must accompany an accepted result");
        }
    }

    public boolean accepted() {
        return resultCode == 0;
    }

    public boolean emergencyFare() {
        return cue == ValidationCue.EMERGENCY_FARE;
    }
}
