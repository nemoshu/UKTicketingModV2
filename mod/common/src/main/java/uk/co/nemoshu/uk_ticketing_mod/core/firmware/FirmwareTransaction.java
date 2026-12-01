package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

public interface FirmwareTransaction {
    void commit(FirmwareTransactionRequest request);
}
