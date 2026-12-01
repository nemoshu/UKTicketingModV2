package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterFailureReason;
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
        if (device.deviceClass() == uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass.POM) {
            return result(device, OysterResultCodeMapper.OYSTER_UNSUPPORTED);
        }

        List<PresentedTicketingMedium> media = interaction.presentedMedia();
        if (media.isEmpty()) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        if (media.size() > 1) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }

        PresentedTicketingMedium medium = media.get(0);
        if (medium.presentationFailure().isPresent()) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        if (medium.mediumClass() != TicketMediumClass.OYSTER) {
            return result(device, OysterResultCodeMapper.OYSTER_UNSUPPORTED);
        }
        if (!device.acceptedMediumClasses().contains(TicketMediumClass.OYSTER)) {
            return firmwareTapOnly(
                    medium.cardNumber(),
                    device,
                    interaction,
                    OysterResultCodeMapper.OYSTER_UNSUPPORTED,
                    OutcomeCategory.UNSUPPORTED
            );
        }
        CardNumber cardNumber = medium.cardNumber()
                .orElseThrow(() -> new IllegalArgumentException("readable Oyster medium must carry a card number"));

        OysterCardState cardState;
        try {
            cardState = oysterCardRepository.find(cardNumber).orElse(null);
        } catch (RuntimeException exception) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        if (cardState == null) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }

        Optional<FirmwarePresentationRecord> lastSuccessful;
        try {
            lastSuccessful = firmwareStateRepository.lastSuccessfulPresentation(cardNumber);
        } catch (RuntimeException exception) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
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
                return result(device, OysterResultCodeMapper.OYSTER_UNSUPPORTED);
            }
        }

        List<FulInstruction> pendingInstructions;
        try {
            pendingInstructions = fulInstructionRepository.pendingFor(cardNumber, interaction.interactionTime());
        } catch (RuntimeException exception) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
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
        } catch (IllegalArgumentException exception) {
            return delegatedFailure(cardNumber, device, interaction, cardState, OysterFailureReason.INVALID_DEVICE_CONTEXT);
        } catch (RuntimeException exception) {
            return delegatedFailure(cardNumber, device, interaction, cardState, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
    }

    private ValidationResult processRepeatedDecision(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterCardState cardState,
            RepeatedPresentationDecision decision
    ) {
        Optional<String> display = !OysterFrontEndDisplay.applies(device)
                ? decision.displayText()
                : Optional.of(decision.resultCode() == OysterResultCodeMapper.SUCCESS
                        ? frontEndDisplay.fastPath(device, cardState, interaction.interactionTime(), fareFinder,
                                gatelineProcessingSettings())
                        : frontEndDisplay.rejected(device, decision.resultCode(), false));
        Optional<FirmwarePresentationRecord> presentationRecord = decision.updateLastSuccessfulPresentation()
                ? Optional.of(presentationRecord(cardNumber, device, interaction, decision.resultCode(), Optional.empty(), decision.firmwareAction(), false))
                : Optional.empty();
        Optional<FirmwareTapRecord> tapRecord = decision.tapRecordProduced()
                ? Optional.of(tapRecord(
                        Optional.of(cardNumber),
                        device,
                        interaction,
                        decision.resultCode(),
                        OutcomeCategory.REPEATED_PRESENTATION,
                        Optional.empty(),
                        List.of(),
                        Optional.of(cardState.balance()),
                        Optional.of(cardState.internalId()),
                        FirmwareTapRecordSource.FIRMWARE_REPEAT_RULE
                ))
                : Optional.empty();
        FirmwareTransactionRequest request = new FirmwareTransactionRequest(
                Optional.of(cardNumber),
                Optional.empty(),
                Set.of(),
                presentationRecord,
                tapRecord
        );
        if (!commit(request)) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        return new ValidationResult(decision.resultCode(), display);
    }

    private ValidationResult processDelegatedOutcome(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterCardState priorCardState,
            OysterOutcome outcome,
            GatelineProcessingSettings settings
    ) {
        int resultCode = resultCodeMapper.map(outcome);
        Optional<String> display = OysterFrontEndDisplay.applies(device)
                ? Optional.of(resultCode == OysterResultCodeMapper.SUCCESS
                        ? frontEndDisplay.accepted(device, priorCardState, outcome, interaction.interactionTime(),
                                fareFinder, settings)
                        : frontEndDisplay.rejected(device, resultCode,
                                outcome.category() == OutcomeCategory.INSUFFICIENT_BALANCE))
                : outcome.emergencyFare() ? Optional.of("EMERGENCY FARE") : resultCodeMapper.displayText(resultCode);
        Set<FulInstructionId> newlyApplied = difference(
                outcome.cardState().appliedFulInstructionIds(),
                priorCardState.appliedFulInstructionIds()
        );
        Optional<OysterCardState> cardWrite = outcome.cardState().equals(priorCardState)
                ? Optional.empty()
                : Optional.of(outcome.cardState());
        Optional<FirmwarePresentationRecord> presentationWrite = resultCode == OysterResultCodeMapper.SUCCESS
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
                outcome.fareAssessments()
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
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        return new ValidationResult(resultCode, display,
                outcome.emergencyFare() ? ValidationCue.EMERGENCY_FARE : ValidationCue.STANDARD);
    }

    private ValidationResult delegatedFailure(
            CardNumber cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            OysterCardState cardState,
            OysterFailureReason failureReason
    ) {
        int resultCode = failureReason == OysterFailureReason.INVALID_DEVICE_CONTEXT
                ? OysterResultCodeMapper.OYSTER_UNSUPPORTED
                : OysterResultCodeMapper.OYSTER_UNSUPPORTED;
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
                        FirmwareTapRecordSource.DELEGATED
                ))
        );
        if (!commit(request)) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        return result(device, resultCode);
    }

    private ValidationResult firmwareTapOnly(
            Optional<CardNumber> cardNumber,
            DeviceConfiguration device,
            ValidationInteraction interaction,
            int resultCode,
            OutcomeCategory category
    ) {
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
                        FirmwareTapRecordSource.MEDIUM_FAILURE
                ))
        );
        if (!commit(request)) {
            return result(device, OysterResultCodeMapper.CARD_COMMUNICATION_FAILURE);
        }
        return result(device, resultCode);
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

    private ValidationResult result(int resultCode) {
        return new ValidationResult(resultCode, resultCodeMapper.displayText(resultCode));
    }

    private ValidationResult result(DeviceConfiguration device, int resultCode) {
        if (OysterFrontEndDisplay.applies(device)) {
            return new ValidationResult(resultCode, Optional.of(frontEndDisplay.rejected(device, resultCode,
                    resultCode == OysterResultCodeMapper.LOW_STORED_VALUE)));
        }
        return result(resultCode);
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
            FirmwareTapRecordSource source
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
                List.of()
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
            List<JourneyFareAssessment> fareAssessments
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
                fareAssessments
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
