package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareStateRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTransaction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTransactionRequest;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.OysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TapRecordRepository;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class JsonFirmwareTransaction implements FirmwareTransaction {
    private static final Logger LOGGER = Logger.getLogger(JsonFirmwareTransaction.class.getName());
    private final OysterCardRepository oysterCardRepository;
    private final FulInstructionRepository fulInstructionRepository;
    private final FirmwareStateRepository firmwareStateRepository;
    private final TapRecordRepository tapRecordRepository;
    private final JournaledFileStore fileStore;

    public JsonFirmwareTransaction(
            JournaledFileStore fileStore,
            JsonOysterCardRepository oysterCardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonFirmwareStateRepository firmwareStateRepository,
            JsonTapRecordRepository tapRecordRepository
    ) {
        this.fileStore = fileStore;
        if (fileStore == null || oysterCardRepository.storage() != fileStore
                || fulInstructionRepository.storage() != fileStore || firmwareStateRepository.storage() != fileStore
                || tapRecordRepository.storage() != fileStore) {
            throw new IllegalArgumentException("firmware repositories must share one journalled world store");
        }
        this.oysterCardRepository = oysterCardRepository;
        this.fulInstructionRepository = fulInstructionRepository;
        this.firmwareStateRepository = firmwareStateRepository;
        this.tapRecordRepository = tapRecordRepository;
    }

    @Override
    public void commit(FirmwareTransactionRequest request) {
        try {
            fileStore.batch(() -> {
                request.cardState().ifPresent(oysterCardRepository::save);
                if (request.cardNumber().isPresent() && !request.newlyAppliedFulInstructionIds().isEmpty()) {
                    fulInstructionRepository.markApplied(request.cardNumber().get(), request.newlyAppliedFulInstructionIds());
                }
                if (request.cardNumber().isPresent() && !request.newlyFailedFulInstructions().isEmpty()) {
                    fulInstructionRepository.markFailed(request.cardNumber().get(), request.newlyFailedFulInstructions());
                }
                request.lastSuccessfulPresentation().ifPresent(record ->
                        firmwareStateRepository.saveLastSuccessfulPresentation(record.cardNumber(), record)
                );
                request.tapRecord().ifPresent(tapRecordRepository::append);
            });
        } catch (RuntimeException failure) {
            LOGGER.log(Level.WARNING, "Firmware commit failed; no accepted result will be returned", failure);
            throw failure;
        }
    }
}
