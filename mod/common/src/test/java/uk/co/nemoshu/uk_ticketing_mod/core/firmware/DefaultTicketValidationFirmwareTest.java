package uk.co.nemoshu.uk_ticketing_mod.core.firmware;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OutcomeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterInteractionQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterOutcome;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.testing.ExampleFareDataFixtures;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_2;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DefaultTicketValidationFirmwareTest {
    private final FareFinderCore fareFinder = FirmwareFixtures.fareFinder();

    @Test
    void mediumFailuresReturnSingleResultCodeWithoutDelegation() {
        CountingOysterCore countingCore = new CountingOysterCore();
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, countingCore);
        DeviceConfiguration device = FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A");

        assertEquals(94, firmware.processInteraction(interaction(List.of(), device, TEN_AM)).resultCode());
        assertEquals(94, firmware.processInteraction(interaction(List.of(
                PresentedTicketingMedium.oyster(CARD_1),
                PresentedTicketingMedium.oyster(CARD_2)
        ), device, TEN_AM)).resultCode());
        assertEquals(94, firmware.processInteraction(interaction(List.of(
                PresentedTicketingMedium.failed(TicketMediumClass.OYSTER, Optional.of(CARD_1), PresentationFailure.UNREADABLE)
        ), device, TEN_AM)).resultCode());
        assertEquals(75, firmware.processInteraction(interaction(List.of(
                new PresentedTicketingMedium(TicketMediumClass.OTHER, Optional.empty(), Optional.empty())
        ), device, TEN_AM)).resultCode());

        assertEquals(0, countingCore.calls());
        assertTrue(store.tapRecords().isEmpty());
    }

    @Test
    void unsupportedOysterDeviceAcceptanceReturnsSeventyFiveAndTapRecord() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, new CountingOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.oysterDisabledDevice(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));

        assertEquals(75, result.resultCode());
        assertEquals(1, store.tapRecords().size());
        assertEquals(FirmwareTapRecordSource.MEDIUM_FAILURE, store.tapRecords().get(0).source());
    }

    @Test
    void successfulOysterTouchInDelegatesPersistsCardTapRecordAndPresentation() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));

        assertEquals(0, result.resultCode());
        assertEquals(Optional.of("Enter £10.00"), result.displayText());
        OysterCardState saved = store.find(CARD_1).orElseThrow();
        assertEquals(Money.ofPence(305), saved.balance());
        assertEquals(1, store.tapRecords().size());
        FirmwarePresentationRecord presentation = store.lastSuccessfulPresentation(CARD_1).orElseThrow();
        assertEquals(OysterTapAction.TOUCH_IN, presentation.oysterTapAction().orElseThrow());
        assertTrue(presentation.tapRecordProduced());
        assertEquals(saved.lastTransaction().orElseThrow().transactionId(), store.tapRecords().get(0).transactionId().orElseThrow());
        assertTrue(store.tapRecords().get(0).fareAssessments().isEmpty());
    }

    @Test
    void settledAssessmentPersistsThroughFirmwareAndJsonWithoutUsingCardVersionAsTransactionId() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"), TEN_AM));
        ValidationResult result = firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-P", "P"), TEN_AM.plusSeconds(1200)));

        assertEquals(0, result.resultCode());
        assertEquals(Optional.of("Exit £7.80 (£2.20)"), result.displayText());
        FirmwareTapRecord tap = store.tapRecords().get(1);
        assertEquals(1, tap.fareAssessments().size());
        assertEquals(Money.ofPence(220), tap.fareAssessments().get(0).committedFareAfter());
        assertEquals(store.find(CARD_1).orElseThrow().lastTransaction().orElseThrow().transactionId(), tap.transactionId().orElseThrow());
        assertFalse(tap.transactionId().equals(tap.cardStateVersionHint()));
        var gson = uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson.createCompact();
        assertEquals(tap, gson.fromJson(gson.toJson(tap), FirmwareTapRecord.class));
    }

    @Test
    void emergencyFareRemainsSuccessfulAndCarriesDistinctCue() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, -25);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.bus("bus-1", "journey-1"),
                TEN_AM
        ));

        assertEquals(0, result.resultCode());
        assertEquals(ValidationCue.EMERGENCY_FARE, result.cue());
        assertEquals(Optional.of("EMERGENCY FARE"), result.displayText());
        assertTrue(result.emergencyFare());
    }

    @Test
    void tramEmergencyFareShowsTheSignBeforeTheCurrencySymbol() {
        var store = storeWithCard(CARD_1, 100);
        var tram = FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-reader", "TRAM-P");
        var result = firmware(store, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), tram, TEN_AM));

        assertEquals(0, result.resultCode());
        assertEquals(ValidationCue.EMERGENCY_FARE, result.cue());
        assertEquals(Optional.of("Board Tram -£0.75 (£1.75)"), result.displayText());
    }

    @Test
    void tramFareLeavingAZeroBalanceDoesNotShowASign() {
        var store = storeWithCard(CARD_1, 175);
        var tram = FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-reader", "TRAM-P");
        var result = firmware(store, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), tram, TEN_AM));

        assertEquals(0, result.resultCode());
        assertEquals(Optional.of("Board Tram £0.00 (£1.75)"), result.displayText());
    }

    @Test
    void railExitWithANegativeBalanceShowsTheSignBeforeTheCurrencySymbol() {
        var store = storeWithCard(CARD_1, 200);
        var firmware = new DefaultTicketValidationFirmware(
                store, store, store, store, store, new DefaultOysterCore(), ExampleFareDataFixtures.fareFinder());
        var media = List.of(PresentedTicketingMedium.oyster(CARD_1));
        var at = Instant.parse("2027-03-01T10:00:00Z");
        var entry = FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-NXS", "NXS");
        var exit = FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-ACB", "ACB");

        assertEquals(0, firmware.processInteraction(interaction(media, entry, at)).resultCode());
        var result = firmware.processInteraction(interaction(media, exit, at.plusSeconds(600)));

        assertEquals(0, result.resultCode());
        assertEquals(Optional.of("Exit -£1.20 (£3.20)"), result.displayText());
    }

    @Test
    void alternateValidatorEnterDisplayShowsTheSignBeforeTheCurrencySymbol() {
        var store = storeWithCard(CARD_1, 200);
        var firmware = firmware(store, new DefaultOysterCore());
        var media = List.of(PresentedTicketingMedium.oyster(CARD_1));
        var first = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "A-first", "A");
        var alternate = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "A-alternate", "A");

        var entry = firmware.processInteraction(interaction(media, first, TEN_AM));
        var repeat = firmware.processInteraction(interaction(media, alternate, TEN_AM.plusSeconds(1)));

        assertEquals(Optional.of("Enter £2.00"), entry.displayText());
        assertEquals(0, repeat.resultCode());
        assertEquals(Optional.of("Enter -£4.95"), repeat.displayText());
        assertEquals(1, store.tapRecords().size());
    }

    @Test
    void entryUsesOpeningBalanceAfterFulNotTheEntryDebit() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        store.addInstruction(new FulInstruction(new FulInstructionId("top-up"), CARD_1,
                FulInstructionType.TOP_UP, Optional.of(Money.ofPence(500)), Optional.empty(),
                TEN_AM.minusSeconds(60)));
        ValidationResult result = firmware(store, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"), TEN_AM));

        assertEquals(Optional.of("Enter £15.00"), result.displayText());
        assertEquals(Money.ofPence(805), store.find(CARD_1).orElseThrow().balance());
    }

    @Test
    void pinkTraceAndTramTouchUseTheirDistinctDisplayForms() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"), TEN_AM));
        ValidationResult pink = firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.PINK_READER, "pink-Q", "Q"), TEN_AM.plusSeconds(300)));

        assertEquals(Optional.of("Enter Interchange"), pink.displayText());

        FirmwareFixtures.InMemoryFirmwareStore tramStore = storeWithCard(CARD_1, 1000);
        ValidationResult tram = firmware(tramStore, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-P", "P"), TEN_AM));
        assertEquals(Optional.of("Board Tram £8.25 (£1.75)"), tram.displayText());
    }

    @Test
    void absorbedRailExitDisplaysTheFareOfThePrecedingTramJourney() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        GatelineProcessingSettings settings = new GatelineProcessingSettings(new GatelineLinkageSet(List.of(
                new GatelineLinkage("P-TRAM-P", new StationId("P"), new StationId("TRAM-P"), true))),
                Duration.ofMinutes(5));
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore(), () -> settings);
        firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-Q", "TRAM-Q"), TEN_AM));

        ValidationResult exit = firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-P", "P"), TEN_AM.plusSeconds(60)));

        assertEquals(0, exit.resultCode());
        assertEquals(Optional.of("Exit £8.25 (£1.75)"), exit.displayText());
    }

    @Test
    void incompleteExitShowsTheWholeNoEntryExitCharge() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        ValidationResult exit = firmware(store, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-A", "A"), TEN_AM));

        assertEquals(0, exit.resultCode());
        assertEquals(Optional.of("Exit £4.05 (£5.95)"), exit.displayText());
    }

    @Test
    void repeatedIncompleteExitChargesOnlyOnce() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 2000);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        DeviceConfiguration exit = FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-A", "A");

        ValidationResult first = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), exit, TEN_AM));
        ValidationResult second = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), exit, TEN_AM.plusSeconds(5)));
        ValidationResult third = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), exit, TEN_AM.plusSeconds(11)));

        assertEquals(0, first.resultCode());
        assertEquals(22, second.resultCode());
        assertEquals(22, third.resultCode());
        assertEquals(Optional.of("Seek assistance 22\nCard Already Used"), second.displayText());
        assertEquals(second.displayText(), third.displayText());
        assertEquals(Money.ofPence(1405), store.find(CARD_1).orElseThrow().balance());
        assertEquals(Optional.of(OysterTapAction.INCOMPLETE_EXIT_CHARGE), store.tapRecords().get(0).oysterTapAction());
        assertEquals(3, store.tapRecords().size());
    }

    @Test
    void coveredStationOmitsAmountsRegardlessOfTheJourneyCharge() {
        FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
        store.putCard(FirmwareFixtures.card(CARD_1, 1000, List.of(travelcard(1, 2))));
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        ValidationResult entry = firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"), TEN_AM));
        ValidationResult exit = firmware.processInteraction(interaction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-P", "P"), TEN_AM.plusSeconds(1200)));

        assertEquals(Optional.of("Enter"), entry.displayText());
        assertEquals(Optional.of("Exit"), exit.displayText());
    }

    @Test
    void exitAfterTravelcardCutoffStillOmitsAmountsForCoveredJourney() {
        FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
        LocalDate date = LocalDate.of(2026, 6, 17);
        var travelcard = new TravelcardEntitlement(ZoneSet.fromNumbers(1, 2), date, date);
        store.putCard(FirmwareFixtures.card(CARD_1, 1000, List.of(travelcard)));
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        var medium = List.of(PresentedTicketingMedium.oyster(CARD_1));
        ValidationResult entry = firmware.processInteraction(interaction(medium,
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                Instant.parse("2026-06-18T03:29:00Z")));
        ValidationResult exit = firmware.processInteraction(interaction(medium,
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-P", "P"),
                Instant.parse("2026-06-18T03:50:00Z")));

        assertEquals(Optional.of("Enter"), entry.displayText());
        assertEquals(Optional.of("Exit"), exit.displayText());
        assertEquals(Money.ofPence(1000), store.find(CARD_1).orElseThrow().balance());
    }

    @Test
    void travelcardLoadedByFulAtTheTapAlsoSuppressesTheEntryAmount() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        store.addInstruction(new FulInstruction(new FulInstructionId("travelcard"), CARD_1,
                FulInstructionType.TRAVELCARD_LOAD, Optional.empty(), Optional.of(travelcard(1, 2)),
                TEN_AM.minusSeconds(60)));

        ValidationResult result = firmware(store, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"), TEN_AM));

        assertEquals(Optional.of("Enter"), result.displayText());
        assertEquals(Money.ofPence(1000), store.find(CARD_1).orElseThrow().balance());
    }

    @Test
    void rejectionExplainsInsufficientBalanceButNotUnrelatedFailures() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 0);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        DeviceConfiguration entry = FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A");
        ValidationResult lowBalance = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)), entry, TEN_AM));
        ValidationResult unreadable = firmware.processInteraction(interaction(List.of(
                PresentedTicketingMedium.failed(TicketMediumClass.OYSTER, Optional.of(CARD_1), PresentationFailure.UNREADABLE)),
                entry, TEN_AM.plusSeconds(60)));

        assertEquals(Optional.of("Seek assistance 36\nPlease Top Up"), lowBalance.displayText());
        assertEquals(Optional.of("Seek assistance 94"), unreadable.displayText());
    }

    @Test
    void negativeBalanceTravelcardTapUsesOrdinaryAcceptanceCue() {
        FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
        store.putCard(FirmwareFixtures.card(CARD_1, -25, List.of(travelcard(3, 4))));
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.bus("bus-1", "journey-1"),
                TEN_AM
        ));

        assertEquals(0, result.resultCode());
        assertEquals(ValidationCue.STANDARD, result.cue());
        assertEquals(Optional.of("OK"), result.displayText());
        assertFalse(result.emergencyFare());
    }

    @Test
    void lowPositiveBalanceFreeHopperContinuationUsesOrdinaryAcceptanceCue() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 225);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult chargedTap = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.bus("bus-1", "journey-1"),
                TEN_AM
        ));
        ValidationResult freeContinuation = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.bus("bus-2", "journey-2"),
                TEN_AM.plusSeconds(30 * 60)
        ));

        assertEquals(0, chargedTap.resultCode());
        assertEquals(Money.ofPence(50), store.find(CARD_1).orElseThrow().balance());
        assertEquals(0, freeContinuation.resultCode());
        assertEquals(ValidationCue.STANDARD, freeContinuation.cue());
        assertEquals(Optional.of("OK"), freeContinuation.displayText());
        assertFalse(freeContinuation.emergencyFare());
    }

    @Test
    void terminationFulPersistsDisabledCardAndMarksInstructionApplied() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        FulInstructionId instructionId = new FulInstructionId("ful-terminate");
        store.addInstruction(new FulInstruction(
                instructionId,
                CARD_1,
                FulInstructionType.TERMINATION,
                Optional.empty(),
                Optional.empty(),
                TEN_AM.minusSeconds(60)
        ));
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));

        assertEquals(30, result.resultCode());
        assertTrue(store.find(CARD_1).orElseThrow().terminated());
        assertTrue(store.appliedInstructionIds(CARD_1).contains(instructionId));
        assertFalse(store.lastSuccessfulPresentation(CARD_1).isPresent());
    }

    @Test
    void pendingTravelcardFulBecomesFailedAfterInterveningPomLoad() {
        FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
        store.putCard(FirmwareFixtures.card(CARD_1, 1000, List.of(travelcard(5, 6))));
        FulInstructionId instructionId = new FulInstructionId("ful-travelcard-z1-2");
        store.addInstruction(new FulInstruction(
                instructionId,
                CARD_1,
                FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(),
                Optional.of(travelcard(1, 2)),
                TEN_AM.minusSeconds(60)
        ));
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));

        assertEquals(0, result.resultCode());
        assertEquals(Money.ofPence(305), store.find(CARD_1).orElseThrow().balance());
        assertFalse(store.appliedInstructionIds(CARD_1).contains(instructionId));
        assertTrue(store.pendingFor(CARD_1, TEN_AM.plusSeconds(60)).isEmpty());
        assertEquals(1, store.failuresFor(CARD_1).size());
        assertEquals(instructionId, store.failuresFor(CARD_1).get(0).instruction().instructionId());
        assertEquals(TEN_AM, store.failuresFor(CARD_1).get(0).failedAt());
        assertEquals(
                FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS,
                store.failuresFor(CARD_1).get(0).reason()
        );
    }

    @Test
    void standaloneValidatorRepeatRulesHandleDoubleEntryAndEnterFastPath() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DeviceConfiguration validator = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "validator-A", "A");
        store.putLastSuccessfulPresentation(presentation(
                validator,
                TEN_AM.minusSeconds(10),
                Optional.of(OysterTapAction.TOUCH_IN),
                FirmwareAction.DELEGATED,
                true
        ));
        DefaultTicketValidationFirmware firmware = firmware(store, new CountingOysterCore());

        ValidationResult doubleEntry = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                validator,
                TEN_AM
        ));

        assertEquals(21, doubleEntry.resultCode());
        assertEquals(1, store.tapRecords().size());
        assertEquals(TEN_AM.minusSeconds(10), store.lastSuccessfulPresentation(CARD_1).orElseThrow().interactionTime());

        FirmwareFixtures.InMemoryFirmwareStore fastPathStore = storeWithCard(CARD_1, 1000);
        fastPathStore.putLastSuccessfulPresentation(presentation(
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM.minusSeconds(60),
                Optional.of(OysterTapAction.TOUCH_IN),
                FirmwareAction.DELEGATED,
                true
        ));
        DefaultTicketValidationFirmware fastPathFirmware = firmware(fastPathStore, new CountingOysterCore());

        ValidationResult enter = fastPathFirmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                validator,
                TEN_AM
        ));

        assertEquals(0, enter.resultCode());
        assertEquals(Optional.of("Enter £10.00"), enter.displayText());
        assertTrue(fastPathStore.tapRecords().isEmpty());
        assertEquals(Money.ofPence(1000), fastPathStore.find(CARD_1).orElseThrow().balance());
        assertEquals(TEN_AM.minusSeconds(60), fastPathStore.lastSuccessfulPresentation(CARD_1).orElseThrow().interactionTime());
        assertEquals(Optional.of(OysterTapAction.TOUCH_IN),
                fastPathStore.lastSuccessfulPresentation(CARD_1).orElseThrow().oysterTapAction());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void standaloneOsiReentryRetainsItsChainAndDoesNotRecordSubsequentPlacebos(boolean withTopUp) {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 240);
        DefaultTicketValidationFirmware firmware = new DefaultTicketValidationFirmware(
                store, store, store, store, store, new DefaultOysterCore(), ExampleFareDataFixtures.fareFinder());
        List<PresentedTicketingMedium> media = List.of(PresentedTicketingMedium.oyster(CARD_1));
        DeviceConfiguration start = FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "origin", "GHV");
        DeviceConfiguration exit = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "exit", "ACB");
        DeviceConfiguration reentry = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "reentry", "ACBUND");
        DeviceConfiguration other = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "other", "ACBUND");
        Instant touchOutTime = Instant.parse("2026-12-03T17:35:33.037Z");
        Instant reentryTime = touchOutTime.plusSeconds(105);
        assertEquals(0, firmware.processInteraction(interaction(media, start, Instant.parse("2026-12-03T17:30:54.423Z"))).resultCode());
        assertEquals(0, firmware.processInteraction(interaction(media, exit, touchOutTime)).resultCode());
        var closedCard = store.find(CARD_1).orElseThrow();
        var closedJourney = closedCard.journeyState().orElseThrow();
        assertEquals(OysterTapAction.TOUCH_OUT, store.tapRecords().get(1).oysterTapAction().orElseThrow());
        assertTrue(closedCard.balance().pence() < 240);

        DeviceConfiguration exitStationReader = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "exit-station-reader", "ACB");
        assertEquals(36, firmware.processInteraction(interaction(media, exitStationReader, touchOutTime.plusSeconds(5))).resultCode());
        assertEquals(closedCard, store.find(CARD_1).orElseThrow(),
                "a rejected fresh entry must leave the closed journey eligible for an OSI");

        if (withTopUp) {
            store.addInstruction(new FulInstruction(new FulInstructionId("osi-top-up"), CARD_1,
                    FulInstructionType.TOP_UP, Optional.of(Money.ofPence(5000)), Optional.empty(), touchOutTime));
        }
        assertEquals(0, firmware.processInteraction(interaction(media, reentry, reentryTime)).resultCode());
        var reenteredCard = store.find(CARD_1).orElseThrow();
        var reenteredJourney = reenteredCard.journeyState().orElseThrow();
        assertEquals(OysterTapAction.OSI_REENTRY, store.tapRecords().get(3).oysterTapAction().orElseThrow());
        assertEquals(closedJourney.journeyChainId(), reenteredJourney.journeyChainId());
        assertEquals(Money.ofPence(1030), reenteredJourney.deposit());
        assertEquals(closedCard.balance().plus(closedJourney.committedFare()).minus(Money.ofPence(1030))
                .plus(Money.ofPence(withTopUp ? 5000 : 0)), reenteredCard.balance());

        var last = store.lastSuccessfulPresentation(CARD_1).orElseThrow();
        for (long seconds : List.of(5L, 18L, 119L)) {
            var placebo = firmware.processInteraction(interaction(media, other, reentryTime.plusSeconds(seconds)));
            assertEquals(0, placebo.resultCode());
            assertTrue(placebo.displayText().orElseThrow().startsWith("Enter "));
            assertEquals(last, store.lastSuccessfulPresentation(CARD_1).orElseThrow());
            assertEquals(reenteredCard, store.find(CARD_1).orElseThrow());
            assertEquals(4, store.tapRecords().size());
        }

        assertEquals(0, firmware.processInteraction(interaction(media, other, reentryTime.plusSeconds(120))).resultCode());
        assertEquals(5, store.tapRecords().size());
        assertEquals(OysterTapAction.TOUCH_OUT, store.tapRecords().get(4).oysterTapAction().orElseThrow());
    }

    @Test
    void ordinaryValidatorTouchInEnablesTheFastPathWithoutExtendingItsWindow() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        List<PresentedTicketingMedium> media = List.of(PresentedTicketingMedium.oyster(CARD_1));
        DeviceConfiguration entry = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "first-A", "A");
        DeviceConfiguration other = FirmwareFixtures.device(DeviceClass.STANDALONE_VALIDATOR, "second-A", "A");

        assertEquals(0, firmware.processInteraction(interaction(media, entry, TEN_AM)).resultCode());
        var entered = store.find(CARD_1).orElseThrow();
        var presentation = store.lastSuccessfulPresentation(CARD_1).orElseThrow();
        assertEquals(Optional.of(OysterTapAction.TOUCH_IN), presentation.oysterTapAction());

        assertEquals(21, firmware.processInteraction(interaction(media, entry, TEN_AM.plusSeconds(14))).resultCode());
        var atFifteenSeconds = firmware.processInteraction(interaction(media, entry, TEN_AM.plusSeconds(15)));
        assertEquals(0, atFifteenSeconds.resultCode());
        assertEquals(Optional.of("Enter £3.05"), atFifteenSeconds.displayText());

        var atOtherReader = firmware.processInteraction(interaction(media, other, TEN_AM.plusSeconds(119)));
        assertEquals(0, atOtherReader.resultCode());
        assertEquals(Optional.of("Enter £3.05"), atOtherReader.displayText());
        assertEquals(2, store.tapRecords().size(), "only the touch-in and the rejected same-reader repeat are recorded");
        assertEquals(entered, store.find(CARD_1).orElseThrow());
        assertEquals(presentation, store.lastSuccessfulPresentation(CARD_1).orElseThrow());

        assertEquals(0, firmware.processInteraction(interaction(media, other, TEN_AM.plusSeconds(120))).resultCode());
        assertEquals(OysterTapAction.SAME_STATION_EXIT, store.tapRecords().get(2).oysterTapAction().orElseThrow());
        assertEquals(Money.ofPence(800), store.find(CARD_1).orElseThrow().balance());
    }

    @Test
    void pinkReaderTouchInEnablesPlaceboEntryAtAnotherPinkReader() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());
        List<PresentedTicketingMedium> media = List.of(PresentedTicketingMedium.oyster(CARD_1));
        DeviceConfiguration entry = FirmwareFixtures.device(DeviceClass.PINK_READER, "pink-entry-A", "A");
        DeviceConfiguration other = FirmwareFixtures.device(DeviceClass.PINK_READER, "pink-other-A", "A");

        assertEquals(0, firmware.processInteraction(interaction(media, entry, TEN_AM)).resultCode());
        var entered = store.find(CARD_1).orElseThrow();
        var last = store.lastSuccessfulPresentation(CARD_1).orElseThrow();
        assertEquals(Optional.of(OysterTapAction.TOUCH_IN), last.oysterTapAction());

        var placebo = firmware.processInteraction(interaction(media, other, TEN_AM.plusSeconds(60)));
        assertEquals(0, placebo.resultCode());
        assertEquals(Optional.of("Enter"), placebo.displayText());
        assertEquals(1, store.tapRecords().size());
        assertEquals(entered, store.find(CARD_1).orElseThrow());
        assertEquals(last, store.lastSuccessfulPresentation(CARD_1).orElseThrow());
    }

    @Test
    void pinkReaderFastPathDisplaysEnterWithoutDelegationOrRecord() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        store.putLastSuccessfulPresentation(presentation(
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM.minusSeconds(60), Optional.of(OysterTapAction.TOUCH_IN), FirmwareAction.DELEGATED, true));
        CountingOysterCore core = new CountingOysterCore();

        ValidationResult result = firmware(store, core).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.PINK_READER, "pink-A", "A"), TEN_AM));

        assertEquals(0, result.resultCode());
        assertEquals(Optional.of("Enter"), result.displayText());
        assertEquals(0, core.calls());
        assertTrue(store.tapRecords().isEmpty());
    }

    @Test
    void barrierTramAndBusRepeatedPresentationRulesMatchSchedule() {
        assertRepeated(
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                Optional.of(OysterTapAction.TOUCH_IN),
                TEN_AM.minusSeconds(60),
                21,
                true
        );
        assertRepeated(
                FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-A", "A"),
                Optional.of(OysterTapAction.TOUCH_OUT),
                TEN_AM.minusSeconds(60),
                22,
                true
        );
        for (OysterTapAction action : List.of(
                OysterTapAction.INCOMPLETE_EXIT_CHARGE,
                OysterTapAction.SAME_STATION_EXIT,
                OysterTapAction.IN_GATELINE_EXIT_ABSORBED)) {
            assertRepeated(
                    FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-A", "A"),
                    Optional.of(action),
                    TEN_AM.minusSeconds(60),
                    22,
                    true
            );
        }
        assertRepeated(
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-A", "A"),
                Optional.of(OysterTapAction.BUS_TRAM_TOUCH),
                TEN_AM.minusSeconds(20 * 60),
                21,
                false
        );
        assertRepeated(
                FirmwareFixtures.bus("bus-1", "journey-1"),
                Optional.of(OysterTapAction.BUS_TRAM_TOUCH),
                TEN_AM.minusSeconds(20 * 60),
                21,
                false
        );
    }

    @Test
    void transactionFailureRollsBackSideEffectsAndReturnsCommunicationsFailure() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        store.failNextCommit();
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));

        assertEquals(94, result.resultCode());
        assertEquals(Money.ofPence(1000), store.find(CARD_1).orElseThrow().balance());
        assertTrue(store.tapRecords().isEmpty());
        assertFalse(store.lastSuccessfulPresentation(CARD_1).isPresent());
    }

    @Test
    void gatelineSettingsSupplierIsReadForEachDelegatedTap() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        AtomicReference<GatelineProcessingSettings> settings = new AtomicReference<>(GatelineProcessingSettings.EMPTY);
        DefaultTicketValidationFirmware firmware = firmware(store, new DefaultOysterCore(), settings::get);

        ValidationResult touchIn = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));
        settings.set(gatelineSettings("A", "P"));
        ValidationResult tram = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-P", "P"),
                TEN_AM.plusSeconds(60)
        ));

        assertEquals(0, touchIn.resultCode());
        assertEquals(0, tram.resultCode());
        assertEquals(Money.ofPence(825), store.find(CARD_1).orElseThrow().balance());
        assertEquals(OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED, store.tapRecords().get(1).reversalDetails().get(0).reversalAction());
    }

    @Test
    void failingGatelineSettingsSupplierFallsBackToOrdinaryProcessing() {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        DefaultTicketValidationFirmware firmware = firmware(
                store,
                new DefaultOysterCore(),
                () -> {
                    throw new IllegalStateException("malformed settings");
                }
        );

        ValidationResult touchIn = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));
        ValidationResult tram = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.TRAM_READER, "tram-P", "P"),
                TEN_AM.plusSeconds(60)
        ));

        assertEquals(0, touchIn.resultCode());
        assertEquals(0, tram.resultCode());
        assertEquals(Money.ofPence(130), store.find(CARD_1).orElseThrow().balance());
        assertTrue(store.tapRecords().get(1).reversalDetails().isEmpty());
    }

    @Test
    void resultCodeMappingCoversLowValueUnsupportedAndMissingCard() {
        FirmwareFixtures.InMemoryFirmwareStore lowValueStore = storeWithCard(CARD_1, 100);
        ValidationResult lowValue = firmware(lowValueStore, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));
        assertEquals(36, lowValue.resultCode());

        FirmwareFixtures.InMemoryFirmwareStore unsupportedStore = storeWithCard(CARD_1, 1000);
        ValidationResult unsupported = firmware(unsupportedStore, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-missing-station", null),
                TEN_AM
        ));
        assertEquals(75, unsupported.resultCode());

        FirmwareFixtures.InMemoryFirmwareStore missingStore = new FirmwareFixtures.InMemoryFirmwareStore();
        ValidationResult missing = firmware(missingStore, new DefaultOysterCore()).processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-A", "A"),
                TEN_AM
        ));
        assertEquals(94, missing.resultCode());
    }

    private void assertRepeated(
            DeviceConfiguration device,
            Optional<OysterTapAction> lastAction,
            Instant lastTime,
            int expectedCode,
            boolean expectedTapRecord
    ) {
        FirmwareFixtures.InMemoryFirmwareStore store = storeWithCard(CARD_1, 1000);
        store.putLastSuccessfulPresentation(presentation(device, lastTime, lastAction, FirmwareAction.DELEGATED, true));
        DefaultTicketValidationFirmware firmware = firmware(store, new CountingOysterCore());

        ValidationResult result = firmware.processInteraction(interaction(
                List.of(PresentedTicketingMedium.oyster(CARD_1)),
                device,
                TEN_AM
        ));

        assertEquals(expectedCode, result.resultCode());
        if (device.deviceClass() != DeviceClass.BUS_READER) {
            assertEquals(Optional.of("Seek assistance " + expectedCode + "\nCard Already Used"), result.displayText());
        }
        assertEquals(expectedTapRecord ? 1 : 0, store.tapRecords().size());
        assertEquals(lastTime, store.lastSuccessfulPresentation(CARD_1).orElseThrow().interactionTime());
    }

    private DefaultTicketValidationFirmware firmware(FirmwareFixtures.InMemoryFirmwareStore store, OysterCore oysterCore) {
        return new DefaultTicketValidationFirmware(
                store,
                store,
                store,
                store,
                store,
                oysterCore,
                fareFinder
        );
    }

    private DefaultTicketValidationFirmware firmware(
            FirmwareFixtures.InMemoryFirmwareStore store,
            OysterCore oysterCore,
            Supplier<GatelineProcessingSettings> settings
    ) {
        return new DefaultTicketValidationFirmware(
                store,
                store,
                store,
                store,
                store,
                oysterCore,
                fareFinder,
                settings
        );
    }

    private static GatelineProcessingSettings gatelineSettings(String railStation, String tramStop) {
        return new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(new GatelineLinkage(
                        railStation + "-" + tramStop,
                        new StationId(railStation),
                        new StationId(tramStop),
                        true
                ))),
                Duration.ZERO
        );
    }

    private static ValidationInteraction interaction(
            List<PresentedTicketingMedium> media,
            DeviceConfiguration device,
            Instant time
    ) {
        return new ValidationInteraction(media, device, time);
    }

    private static FirmwareFixtures.InMemoryFirmwareStore storeWithCard(CardNumber cardNumber, long balancePence) {
        FirmwareFixtures.InMemoryFirmwareStore store = new FirmwareFixtures.InMemoryFirmwareStore();
        store.putCard(FirmwareFixtures.card(cardNumber, balancePence));
        return store;
    }

    private static TravelcardEntitlement travelcard(int firstZone, int lastZone) {
        return new TravelcardEntitlement(
                ZoneSet.fromNumbers(firstZone, lastZone),
                LocalDate.parse("2026-06-17"),
                LocalDate.parse("2026-06-23")
        );
    }

    private static FirmwarePresentationRecord presentation(
            DeviceConfiguration device,
            Instant time,
            Optional<OysterTapAction> action,
            FirmwareAction firmwareAction,
            boolean tapRecordProduced
    ) {
        return new FirmwarePresentationRecord(
                CARD_1,
                device.deviceId(),
                device.deviceClass(),
                device.stationId(),
                device.busJourneyContext(),
                time,
                0,
                action,
                firmwareAction,
                tapRecordProduced
        );
    }

    private static final class CountingOysterCore implements OysterCore {
        private final AtomicInteger calls = new AtomicInteger();

        @Override
        public OysterOutcome process(OysterInteractionQuery query) {
            calls.incrementAndGet();
            return new OysterOutcome(
                    OutcomeCategory.ACCEPTED,
                    query.cardState(),
                    List.of(),
                    List.of()
            );
        }

        int calls() {
            return calls.get();
        }
    }
}
