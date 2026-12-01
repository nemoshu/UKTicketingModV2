package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwarePresentationRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareStateRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTransaction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTransactionRequest;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.OysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TicketMediumClass;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.CapLedger;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.HopperState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.TapRecord;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock.LONDON;

public final class FirmwareFixtures {
    public static final Instant TEN_AM = ZonedDateTime.of(2026, 6, 17, 10, 0, 0, 0, LONDON).toInstant();
    public static final CardNumber CARD_1 = new CardNumber("card-1");
    public static final CardNumber CARD_2 = new CardNumber("card-2");

    private FirmwareFixtures() {
    }

    public static DeviceConfiguration device(DeviceClass deviceClass, String deviceId, String stationId) {
        return new DeviceConfiguration(
                new DeviceId(deviceId),
                deviceClass,
                stationId == null ? Optional.empty() : Optional.of(new StationId(stationId)),
                Set.of(TicketMediumClass.OYSTER),
                Optional.empty()
        );
    }

    public static DeviceConfiguration bus(String busId, String farewiseJourneyId) {
        return new DeviceConfiguration(
                new DeviceId("bus-reader-" + busId),
                DeviceClass.BUS_READER,
                Optional.empty(),
                Set.of(TicketMediumClass.OYSTER),
                Optional.of(new BusJourneyContext(busId, new RouteId("route-1"), "driver-1", farewiseJourneyId))
        );
    }

    public static DeviceConfiguration oysterDisabledDevice(DeviceClass deviceClass, String deviceId, String stationId) {
        return new DeviceConfiguration(
                new DeviceId(deviceId),
                deviceClass,
                Optional.of(new StationId(stationId)),
                Set.of(),
                Optional.empty()
        );
    }

    public static OysterCardState card(CardNumber cardNumber, long balancePence) {
        return card(cardNumber, balancePence, List.of());
    }

    public static OysterCardState card(
            CardNumber cardNumber,
            long balancePence,
            List<TravelcardEntitlement> travelcards
    ) {
        return new OysterCardState(
                cardNumber,
                UUID.nameUUIDFromBytes(cardNumber.value().getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                Money.ofPence(balancePence),
                false,
                ConcessionEntitlement.ADULT,
                travelcards,
                Optional.empty(),
                List.<CapLedger>of(),
                HopperState.EMPTY,
                Set.of(),
                Optional.<TapRecord>empty()
        );
    }

    public static DefaultFareFinderCore fareFinder() {
        return new DefaultFareFinderCore(new JsonFareDataRepository(List.of(FareDataFixtures.snapshot())));
    }

    public static final class InMemoryFirmwareStore implements OysterCardRepository, FulInstructionRepository,
            FirmwareStateRepository, TapRecordRepository, FirmwareTransaction {
        private Map<CardNumber, OysterCardState> cards = new LinkedHashMap<>();
        private Map<CardNumber, FirmwarePresentationRecord> presentations = new LinkedHashMap<>();
        private List<FulInstruction> instructions = new ArrayList<>();
        private Map<CardNumber, Set<FulInstructionId>> appliedInstructions = new LinkedHashMap<>();
        private Map<CardNumber, List<FulInstructionFailure>> failedInstructions = new LinkedHashMap<>();
        private List<FirmwareTapRecord> tapRecords = new ArrayList<>();
        private boolean failNextCommit;

        public void putCard(OysterCardState cardState) {
            cards.put(cardState.cardNumber(), cardState);
        }

        public void addInstruction(FulInstruction instruction) {
            instructions.add(instruction);
        }

        public void putLastSuccessfulPresentation(FirmwarePresentationRecord record) {
            presentations.put(record.cardNumber(), record);
        }

        public void failNextCommit() {
            failNextCommit = true;
        }

        public List<FirmwareTapRecord> tapRecords() {
            return List.copyOf(tapRecords);
        }

        public Set<FulInstructionId> appliedInstructionIds(CardNumber cardNumber) {
            return Set.copyOf(appliedInstructions.getOrDefault(cardNumber, Set.of()));
        }

        @Override
        public List<FulInstructionFailure> failuresFor(CardNumber cardNumber) {
            return List.copyOf(failedInstructions.getOrDefault(cardNumber, List.of()));
        }

        @Override
        public Optional<OysterCardState> find(CardNumber cardNumber) {
            return Optional.ofNullable(cards.get(cardNumber));
        }

        @Override
        public void save(OysterCardState cardState) {
            cards.put(cardState.cardNumber(), cardState);
        }

        @Override
        public List<FulInstruction> pendingFor(CardNumber cardNumber, Instant interactionTime) {
            Set<FulInstructionId> applied = appliedInstructions.getOrDefault(cardNumber, Set.of());
            Set<FulInstructionId> failed = failedInstructions.getOrDefault(cardNumber, List.of()).stream()
                    .map(failure -> failure.instruction().instructionId())
                    .collect(java.util.stream.Collectors.toSet());
            return instructions.stream()
                    .filter(instruction -> instruction.cardNumber().equals(cardNumber))
                    .filter(instruction -> !instruction.issuedAt().isAfter(interactionTime))
                    .filter(instruction -> !applied.contains(instruction.instructionId()))
                    .filter(instruction -> !failed.contains(instruction.instructionId()))
                    .toList();
        }

        @Override
        public void markApplied(CardNumber cardNumber, Set<FulInstructionId> instructionIds) {
            appliedInstructions.computeIfAbsent(cardNumber, unused -> new LinkedHashSet<>()).addAll(instructionIds);
        }

        @Override
        public void markFailed(CardNumber cardNumber, List<FulInstructionFailure> failures) {
            failedInstructions.computeIfAbsent(cardNumber, unused -> new ArrayList<>()).addAll(failures);
        }

        @Override
        public void expireBefore(Instant cutoff) {
            instructions = new ArrayList<>(instructions.stream()
                    .filter(instruction -> !instruction.issuedAt().isBefore(cutoff))
                    .toList());
        }

        @Override
        public Optional<FirmwarePresentationRecord> lastSuccessfulPresentation(CardNumber cardNumber) {
            return Optional.ofNullable(presentations.get(cardNumber));
        }

        @Override
        public void saveLastSuccessfulPresentation(CardNumber cardNumber, FirmwarePresentationRecord record) {
            presentations.put(cardNumber, record);
        }

        @Override
        public void append(FirmwareTapRecord record) {
            tapRecords.add(record);
        }

        @Override
        public void commit(FirmwareTransactionRequest request) {
            if (failNextCommit) {
                failNextCommit = false;
                throw new IllegalStateException("injected transaction failure");
            }
            Map<CardNumber, OysterCardState> cardsCopy = new LinkedHashMap<>(cards);
            Map<CardNumber, FirmwarePresentationRecord> presentationsCopy = new LinkedHashMap<>(presentations);
            Map<CardNumber, Set<FulInstructionId>> appliedCopy = copyApplied();
            Map<CardNumber, List<FulInstructionFailure>> failedCopy = copyFailed();
            List<FirmwareTapRecord> tapRecordsCopy = new ArrayList<>(tapRecords);

            request.cardState().ifPresent(cardState -> cardsCopy.put(cardState.cardNumber(), cardState));
            if (!request.newlyAppliedFulInstructionIds().isEmpty()) {
                CardNumber cardNumber = request.cardNumber().orElseThrow();
                appliedCopy.computeIfAbsent(cardNumber, unused -> new LinkedHashSet<>())
                        .addAll(request.newlyAppliedFulInstructionIds());
            }
            if (!request.newlyFailedFulInstructions().isEmpty()) {
                CardNumber cardNumber = request.cardNumber().orElseThrow();
                failedCopy.computeIfAbsent(cardNumber, unused -> new ArrayList<>())
                        .addAll(request.newlyFailedFulInstructions());
            }
            request.lastSuccessfulPresentation().ifPresent(record -> presentationsCopy.put(record.cardNumber(), record));
            request.tapRecord().ifPresent(tapRecordsCopy::add);

            cards = cardsCopy;
            presentations = presentationsCopy;
            appliedInstructions = appliedCopy;
            failedInstructions = failedCopy;
            tapRecords = tapRecordsCopy;
        }

        private Map<CardNumber, Set<FulInstructionId>> copyApplied() {
            Map<CardNumber, Set<FulInstructionId>> copy = new LinkedHashMap<>();
            for (Map.Entry<CardNumber, Set<FulInstructionId>> entry : appliedInstructions.entrySet()) {
                copy.put(entry.getKey(), new LinkedHashSet<>(entry.getValue()));
            }
            return copy;
        }

        private Map<CardNumber, List<FulInstructionFailure>> copyFailed() {
            Map<CardNumber, List<FulInstructionFailure>> copy = new LinkedHashMap<>();
            for (Map.Entry<CardNumber, List<FulInstructionFailure>> entry : failedInstructions.entrySet()) {
                copy.put(entry.getKey(), new ArrayList<>(entry.getValue()));
            }
            return copy;
        }
    }
}
