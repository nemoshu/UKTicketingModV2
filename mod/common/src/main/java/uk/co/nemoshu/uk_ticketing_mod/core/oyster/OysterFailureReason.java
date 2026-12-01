package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

public enum OysterFailureReason {
    NONE,
    CARD_DISABLED,
    FARE_DATA_UNSUPPORTED,
    FUL_REJECTED,
    INSUFFICIENT_ENTRY_BALANCE,
    INSUFFICIENT_EXIT_BALANCE,
    NEGATIVE_BUS_TRAM_LOCKOUT,
    INVALID_DEVICE_CONTEXT
}
