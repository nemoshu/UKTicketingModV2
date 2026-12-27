package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

/** Decision made by the firmware before it assigns a presentation number. */
enum OysterResultKind {
    SUCCESS(OysterResultCodeMapper.SUCCESS, "OK"),
    DOUBLE_ENTRY(OysterResultCodeMapper.DOUBLE_ENTRY, "DOUBLE ENTRY"),
    DOUBLE_EXIT(OysterResultCodeMapper.DOUBLE_EXIT, "DOUBLE EXIT"),
    CARD_DISABLED(OysterResultCodeMapper.CARD_DISABLED, "CARD DIS"),
    LOW_STORED_VALUE(OysterResultCodeMapper.LOW_STORED_VALUE, "LOW SV"),
    OYSTER_UNSUPPORTED(OysterResultCodeMapper.OYSTER_UNSUPPORTED, "CARD UNSUP"),
    CARD_COMMUNICATION_FAILURE(OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE, "CARD COMMS");

    final int defaultCode;
    final String busText;

    OysterResultKind(int defaultCode, String busText) {
        this.defaultCode = defaultCode;
        this.busText = busText;
    }
}
