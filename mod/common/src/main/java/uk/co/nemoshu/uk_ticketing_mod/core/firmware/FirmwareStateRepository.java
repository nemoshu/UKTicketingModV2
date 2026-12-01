package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;

import java.util.Optional;

public interface FirmwareStateRepository {
    Optional<FirmwarePresentationRecord> lastSuccessfulPresentation(CardNumber cardNumber);

    void saveLastSuccessfulPresentation(CardNumber cardNumber, FirmwarePresentationRecord record);
}
