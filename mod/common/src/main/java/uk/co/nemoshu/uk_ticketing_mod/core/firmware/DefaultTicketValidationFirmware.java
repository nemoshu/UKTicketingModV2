package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SnapshotValidationException;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterInteractionQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyFareAssessment;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTransactionTrace;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.ReversalDetail;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

public final class DefaultTicketValidationFirmware implements TicketValidationFirmware {
    private final OysterCardRepository oysterCardRepository;
    private final FulInstructionRepository fulInstructionRepository;
    private final FirmwareStateRepository firmwareStateRepository;
    private final TapRecordRepository tapRecordRepository;
    private final FirmwareTransaction transaction;
    private final OysterCore oysterCore;
    private final FareFinderCore fareFinder;
    private final OysterResultCodeMapper resultCodeMapper;
    private final OysterRepeatedPresentationPolicy repeatedPresentationPolicy;
    private final OysterFrontEndDisplay frontEndDisplay = new OysterFrontEndDisplay();
    private final Supplier<GatelineProcessingSettings> gatelineProcessingSettingsSupplier;

    public DefaultTicketValidationFirmware(
            OysterCardRepository oysterCardRepository,
            FulInstructionRepository fulInstructionRepository,
            FirmwareStateRepository firmwareStateRepository,
            TapRecordRepository tapRecordRepository,
            FirmwareTransaction transaction,
            OysterCore oysterCore,
            FareFinderCore fareFinder
    ) {
        this(
                oysterCardRepository,
                fulInstructionRepository,
                firmwareStateRepository,
                tapRecordRepository,
                transaction,
                oysterCore,
                fareFinder,
                new OysterResultCodeMapper(),
                new OysterRepeatedPresentationPolicy(),
                () -> GatelineProcessingSettings.EMPTY
        );
    }

    public DefaultTicketValidationFirmware(
            OysterCardRepository oysterCardRepository,
            FulInstructionRepository fulInstructionRepository,
            FirmwareStateRepository firmwareStateRepository,
            TapRecordRepository tapRecordRepository,
            FirmwareTransaction transaction,
            OysterCore oysterCore,
            FareFinderCore fareFinder,
            GatelineProcessingSettings gatelineProcessingSettings
    ) {
        this(
                oysterCardRepository,
                fulInstructionRepository,
                firmwareStateRepository,
                tapRecordRepository,
                transaction,
                oysterCore,
                fareFinder,
                constantSettings(gatelineProcessingSettings)
        );
    }

    public DefaultTicketValidationFirmware(
            OysterCardRepository oysterCardRepository,
            FulInstructionRepository fulInstructionRepository,
            FirmwareStateRepository firmwareStateRepository,
            TapRecordRepository tapRecordRepository,
            FirmwareTransaction transaction,
            OysterCore oysterCore,
            FareFinderCore fareFinder,
            Supplier<GatelineProcessingSettings> gatelineProcessingSettingsSupplier
    ) {
        this(
                oysterCardRepository,
                fulInstructionRepository,
                firmwareStateRepository,
                tapRecordRepository,
                transaction,
                oysterCore,
                fareFinder,
                new OysterResultCodeMapper(),
                new OysterRepeatedPresentationPolicy(),
                gatelineProcessingSettingsSupplier
        );
    }

    DefaultTicketValidationFirmware(
            OysterCardRepository oysterCardRepository,
            FulInstructionRepository fulInstructionRepository,
            FirmwareStateRepository firmwareStateRepository,
            TapRecordRepository tapRecordRepository,
            FirmwareTransaction transaction,
            OysterCore oysterCore,
            FareFinderCore fareFinder,
            OysterResultCodeMapper resultCodeMapper,
            OysterRepeatedPresentationPolicy repeatedPresentationPolicy
    ) {
        this(
                oysterCardRepository,
                fulInstructionRepository,
                firmwareStateRepository,
                tapRecordRepository,
                transaction,
                oysterCore,
                fareFinder,
                resultCodeMapper,
                repeatedPresentationPolicy,
                () -> GatelineProcessingSettings.EMPTY
        );
    }

    DefaultTicketValidationFirmware(
            OysterCardRepository oysterCardRepository,
            FulInstructionRepository fulInstructionRepository,
            FirmwareStateRepository firmwareStateRepository,
            TapRecordRepository tapRecordRepository,
            FirmwareTransaction transaction,
            OysterCore oysterCore,
            FareFinderCore fareFinder,
            OysterResultCodeMapper resultCodeMapper,
            OysterRepeatedPresentationPolicy repeatedPresentationPolicy,
            Supplier<GatelineProcessingSettings> gatelineProcessingSettingsSupplier
    ) {
        if (oysterCardRepository == null || fulInstructionRepository == null || firmwareStateRepository == null
                || tapRecordRepository == null || transaction == null || oysterCore == null || fareFinder == null
                || resultCodeMapper == null || repeatedPresentationPolicy == null || gatelineProcessingSettingsSupplier == null) {
            throw new IllegalArgumentException("firmware dependencies must not be null");
        }
        this.oysterCardRepository = oysterCardRepository;
        this.fulInstructionRepository = fulInstructionRepository;
        this.firmwareStateRepository = firmwareStateRepository;
        this.tapRecordRepository = tapRecordRepository;
        this.transaction = transaction;
        this.oysterCore = oysterCore;
        this.fareFinder = fareFinder;
        this.resultCodeMapper = resultCodeMapper;
        this.repeatedPresentationPolicy = repeatedPresentationPolicy;
        this.gatelineProcessingSettingsSupplier = gatelineProcessingSettingsSupplier;
    }

    @Override
    public ValidationResult processInteraction(ValidationInteraction interaction) {
        if (interaction == null) {
            throw new IllegalArgumentException("validation interaction must not be null");
        }
        DeviceConfiguration device = interaction.deviceConfiguration();
        if (device.deviceClass() == DeviceClass.POM) {
            return result(device, OysterResultKind.OYSTER_UNSUPPORTED);
        }

        List<PresentedTicketingMedium> media = interaction.presentedMedia();
        if (media.isEmpty()) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        if (media.size() > 1) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }

        PresentedTicketingMedium medium = media.get(0);
        if (medium.presentationFailure().isPresent()) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        if (medium.mediumClass() != TicketMediumClass.OYSTER) {
            return result(device, OysterResultKind.OYSTER_UNSUPPORTED);
        }
        if (!device.acceptedMediumClasses().contains(TicketMediumClass.OYSTER)) {
            return firmwareTapOnly(
                    medium.cardNumber(),
                    device,
                    interaction,
                    OysterResultKind.OYSTER_UNSUPPORTED,
                    OutcomeCategory.UNSUPPORTED
            );
        }
        CardNumber cardNumber = medium.cardNumber()
                .orElseThrow(() -> new IllegalArgumentException("readable Oyster medium must carry a card number"));

        OysterCardState cardState;
        try {
            cardState = oysterCardRepository.find(cardNumber).orElse(null);
        } catch (RuntimeException exception) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        if (cardState == null) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }

        Optional<FirmwarePresentationRecord> lastSuccessful;
        try {
            lastSuccessful = firmwareStateRepository.lastSuccessfulPresentation(cardNumber);
        } catch (RuntimeException exception) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }

        Optional<RepeatedPresentationDecision> repeatedDecision = repeatedPresentationPolicy.evaluate(
                device,
                interaction.interactionTime(),
                lastSuccessful
        );
        if (repeatedDecision.isPresent()) {
            try {
                return processRepeatedDecision(cardNumber, device, interaction, cardState, repeatedDecision.get());
            } catch (RuntimeException exception) {
                return result(device, OysterResultKind.OYSTER_UNSUPPORTED);
            }
        }

        List<FulInstruction> pendingInstructions;
        try {
            pendingInstructions = fulInstructionRepository.pendingFor(cardNumber, interaction.interactionTime());
        } catch (RuntimeException exception) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }

        try {
            GatelineProcessingSettings settings = gatelineProcessingSettings();
            OysterOutcome outcome = oysterCore.process(new OysterInteractionQuery(
                    cardState,
                    deviceContext(device),
                    interaction.interactionTime(),
                    pendingInstructions,
                    fareFinder,
                    settings
            ));
            return processDelegatedOutcome(cardNumber, device, interaction, cardState, outcome, settings);
        } catch (SnapshotValidationException exception) {
            return delegatedFailure(cardNumber, device, interaction, cardState, TapRefusal.Cause.INVALID_FARE_DATA);
        } catch (RuntimeException exception) {
            return delegatedFailure(cardNumber, device, interaction, cardState, TapRefusal.Cause.PROCESSING_FAILURE);
        }
    }

    private ValidationResult processRepeatedDecision(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterCardState cardState,
            RepeatedPresentationDecision decision
    ) {
        int resultCode = resultCodeMapper.code(decision.kind());
        Optional<String> display = !OysterFrontEndDisplay.applies(device)
                ? Optional.of(decision.kind().busText)
                : Optional.of(decision.kind() == OysterResultKind.SUCCESS
                        ? frontEndDisplay.fastPath(device, cardState, interaction.interactionTime(), fareFinder,
                                gatelineProcessingSettings())
                        : frontEndDisplay.rejected(decision.kind(), resultCode));
        Optional<FirmwareTapRecord> tapRecord = decision.tapRecordProduced()
                ? Optional.of(tapRecord(
                        Optional.of(cardNumber),
                        device,
                        interaction,
                        resultCode,
                        OutcomeCategory.REPEATED_PRESENTATION,
                        Optional.empty(),
                        List.of(),
                        Optional.of(cardState.balance()),
                        Optional.of(cardState.internalId()),
                        FirmwareTapRecordSource.FIRMWARE_REPEAT_RULE,
                        switch (device.deviceClass()) {
                            case ENTRY_BARRIER -> TapRefusal.Cause.REPEATED_ENTRY;
                            case EXIT_BARRIER -> TapRefusal.Cause.REPEATED_EXIT;
                            default -> TapRefusal.Cause.REPEATED_PRESENTATION;
                        }
                ))
                : Optional.empty();
        FirmwareTransactionRequest request = new FirmwareTransactionRequest(
                Optional.of(cardNumber),
                Optional.empty(),
                Set.of(),
                Optional.empty(),
                tapRecord
        );
        if (!commit(request)) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        return new ValidationResult(resultCode, display);
    }

    private ValidationResult processDelegatedOutcome(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterCardState priorCardState,
            OysterOutcome outcome,
            GatelineProcessingSettings settings
    ) {
        OysterResultKind kind = resultCodeMapper.classify(outcome);
        int resultCode = resultCodeMapper.code(kind);
        Optional<String> display = OysterFrontEndDisplay.applies(device)
                ? Optional.of(kind == OysterResultKind.SUCCESS
                        ? frontEndDisplay.accepted(device, priorCardState, outcome, interaction.interactionTime(),
                                fareFinder, settings)
                        : frontEndDisplay.rejected(kind, resultCode))
                : outcome.emergencyFare() ? Optional.of("EMERGENCY FARE") : Optional.of(kind.busText);
        Set<FulInstructionId> newlyApplied = difference(
                outcome.cardState().appliedFulInstructionIds(),
                priorCardState.appliedFulInstructionIds()
        );
        Optional<OysterCardState> cardWrite = outcome.cardState().equals(priorCardState)
                ? Optional.empty()
                : Optional.of(outcome.cardState());
        Optional<FirmwarePresentationRecord> presentationWrite = kind == OysterResultKind.SUCCESS
                ? Optional.of(presentationRecord(
                        cardNumber,
                        device,
                        interaction,
                        resultCode,
                        Optional.of(outcome.tapAction()),
                        FirmwareAction.DELEGATED,
                        true
                ))
                : Optional.empty();
        Optional<FirmwareTapRecord> tapWrite = Optional.of(tapRecord(
                Optional.of(cardNumber),
                device,
                interaction,
                resultCode,
                outcome.category(),
                Optional.of(outcome.tapAction()),
                outcome.balanceMovements(),
                Optional.of(outcome.cardState().balance()),
                Optional.of(outcome.cardState().internalId()),
                FirmwareTapRecordSource.DELEGATED,
                outcome.journeyChainId(),
                outcome.reversalDetails(),
                outcome.cardState().lastTransaction()
                        .filter(trace -> trace.kind() == uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTransactionKind.VALIDATION_TAP)
                        .filter(trace -> priorCardState.lastTransaction()
                                .map(prior -> !prior.transactionId().equals(trace.transactionId())).orElse(true))
                        .map(OysterTransactionTrace::transactionId),
                outcome.fareAssessments(),
                TapRefusal.delegated(device, outcome)
        ));
        FirmwareTransactionRequest request = new FirmwareTransactionRequest(
                Optional.of(cardNumber),
                cardWrite,
                newlyApplied,
                presentationWrite,
                tapWrite,
                outcome.fulInstructionFailures()
        );
        if (!commit(request)) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        return new ValidationResult(resultCode, display,
                outcome.emergencyFare() ? ValidationCue.EMERGENCY_FARE : ValidationCue.STANDARD);
    }

    private ValidationResult delegatedFailure(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterCardState cardState,
            TapRefusal.Cause cause
    ) {
        OysterResultKind kind = OysterResultKind.OYSTER_UNSUPPORTED;
        int resultCode = resultCodeMapper.code(kind);
        FirmwareTransactionRequest request = new FirmwareTransactionRequest(
                Optional.of(cardNumber),
                Optional.empty(),
                Set.of(),
                Optional.empty(),
                Optional.of(tapRecord(
                        Optional.of(cardNumber),
                        device,
                        interaction,
                        resultCode,
                        OutcomeCategory.UNSUPPORTED,
                        Optional.of(OysterTapAction.REJECTED),
                        List.of(),
                        Optional.of(cardState.balance()),
                        Optional.of(cardState.internalId()),
                        FirmwareTapRecordSource.DELEGATED,
                        cause
                ))
        );
        if (!commit(request)) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        return result(device, kind);
    }

    private ValidationResult firmwareTapOnly(
            Optional<CardNumber> cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterResultKind kind,
            OutcomeCategory category
    ) {
        int resultCode = resultCodeMapper.code(kind);
        FirmwareTransactionRequest request = new FirmwareTransactionRequest(
                cardNumber,
                Optional.empty(),
                Set.of(),
                Optional.empty(),
                Optional.of(tapRecord(
                        cardNumber,
                        device,
                        interaction,
                        resultCode,
                        category,
                        Optional.of(OysterTapAction.REJECTED),
                        List.of(),
                        Optional.empty(),
                        Optional.empty(),
                        FirmwareTapRecordSource.MEDIUM_FAILURE,
                        TapRefusal.Cause.UNSUPPORTED_CARD
                ))
        );
        if (!commit(request)) {
            return result(device, OysterResultKind.CARD_COMMUNICATION_FAILURE);
        }
        return result(device, kind);
    }

    private GatelineProcessingSettings gatelineProcessingSettings() {
        try {
            GatelineProcessingSettings settings = gatelineProcessingSettingsSupplier.get();
            return settings == null ? GatelineProcessingSettings.EMPTY : settings;
        } catch (RuntimeException exception) {
            return GatelineProcessingSettings.EMPTY;
        }
    }

    private static Supplier<GatelineProcessingSettings> constantSettings(GatelineProcessingSettings settings) {
        GatelineProcessingSettings value = settings == null ? GatelineProcessingSettings.EMPTY : settings;
        return () -> value;
    }

    private boolean commit(FirmwareTransactionRequest request) {
        if (request.empty()) {
            return true;
        }
        try {
            transaction.commit(request);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    @Override
    public ValidationResult configurationFailure(DeviceClass deviceClass) {
        return ValidationFrontEndPresentation.configurationFailure(
                deviceClass, resultCodeMapper.code(OysterResultKind.OYSTER_UNSUPPORTED));
    }

    private ValidationResult result(DeviceConfiguration device, OysterResultKind kind) {
        int code = resultCodeMapper.code(kind);
        String text = OysterFrontEndDisplay.applies(device) ? frontEndDisplay.rejected(kind, code) : kind.busText;
        return new ValidationResult(code, Optional.of(text));
    }

    private FirmwarePresentationRecord presentationRecord(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            int resultCode,
            Optional<OysterTapAction> tapAction,
            FirmwareAction firmwareAction,
            boolean tapRecordProduced
    ) {
        return new FirmwarePresentationRecord(
                cardNumber,
                device.deviceId(),
                device.deviceClass(),
                device.stationId(),
                device.busJourneyContext(),
                interaction.interactionTime(),
                resultCode,
                tapAction,
                firmwareAction,
                tapRecordProduced
        );
    }

    private FirmwareTapRecord tapRecord(
            Optional<CardNumber> cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            int resultCode,
            OutcomeCategory category,
            Optional<OysterTapAction> tapAction,
            List<uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement> balanceMovements,
            Optional<Money> resultingBalance,
            Optional<java.util.UUID> cardStateVersionHint,
            FirmwareTapRecordSource source,
            TapRefusal.Cause cause
    ) {
        return tapRecord(
                cardNumber,
                device,
                interaction,
                resultCode,
                category,
                tapAction,
                balanceMovements,
                resultingBalance,
                cardStateVersionHint,
                source,
                Optional.empty(),
                List.of(),
                Optional.empty(),
                List.of(),
                Optional.of(new TapRefusal(cause, device.displayLabel()))
        );
    }

    private FirmwareTapRecord tapRecord(
            Optional<CardNumber> cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            int resultCode,
            OutcomeCategory category,
            Optional<OysterTapAction> tapAction,
            List<uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement> balanceMovements,
            Optional<Money> resultingBalance,
            Optional<java.util.UUID> cardStateVersionHint,
            FirmwareTapRecordSource source,
            Optional<String> journeyChainId,
            List<ReversalDetail> reversalDetails,
            Optional<java.util.UUID> transactionId,
            List<JourneyFareAssessment> fareAssessments,
            Optional<TapRefusal> refusal
    ) {
        return new FirmwareTapRecord(
                cardNumber,
                device.deviceId(),
                device.deviceClass(),
                interaction.interactionTime(),
                resultCode,
                category,
                tapAction,
                device.stationId(),
                device.busJourneyContext(),
                balanceMovements,
                resultingBalance,
                cardStateVersionHint,
                source,
                journeyChainId,
                reversalDetails,
                transactionId,
                fareAssessments,
                refusal
        );
    }

    private static DeviceContext deviceContext(DeviceConfiguration device) {
        Optional<TransportMode> mode = switch (device.deviceClass()) {
            case BUS_READER -> Optional.of(TransportMode.BUS);
            case TRAM_READER -> Optional.of(TransportMode.TRAM);
            default -> Optional.empty();
        };
        return new DeviceContext(device.deviceId(), device.deviceClass(), device.stationId(), mode);
    }

    private static Set<FulInstructionId> difference(Set<FulInstructionId> updated, Set<FulInstructionId> prior) {
        Set<FulInstructionId> result = new LinkedHashSet<>(updated);
        result.removeAll(prior);
        return Set.copyOf(result);
    }
}
