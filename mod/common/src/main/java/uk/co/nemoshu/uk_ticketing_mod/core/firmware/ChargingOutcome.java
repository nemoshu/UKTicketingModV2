package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

public record ChargingOutcome(boolean accepted, String outcomeCode) {
    public ChargingOutcome {
        if (outcomeCode == null || outcomeCode.isBlank()) {
            throw new IllegalArgumentException("outcome code must not be blank");
        }
    }
}
