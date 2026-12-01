package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

public interface TapRecordRepository {
    void append(FirmwareTapRecord record);
}
