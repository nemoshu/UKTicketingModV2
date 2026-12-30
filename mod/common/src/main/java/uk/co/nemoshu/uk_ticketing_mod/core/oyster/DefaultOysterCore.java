package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceContext;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.BusTramFare;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.BusTramFareQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.EntryChargeQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.MaximumJourneyTimeQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.NoEntryExitChargeQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.OsiLinkQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.QueryResult;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.StationChargeValue;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TimeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TravelcardContext;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class DefaultOysterCore implements OysterCore {
    private static final Duration SAME_STATION_CONTINUATION_LIMIT = Duration.ofMinutes(2);
    private static final Duration SAME_STATION_REENTRY_LIMIT = Duration.ofMinutes(45);
    private static final Duration SAME_STATION_TOUCH_OUT_LIMIT = Duration.ofMinutes(30);

    private final RailwayClock clock;
    private final FulInstructionApplier fulInstructionApplier;
    private final OysterCapCalculator capCalculator;
    private final OysterFareCalculator fareCalculator;

    public DefaultOysterCore() {
        this(new RailwayClock(), new FulInstructionApplier(), new OysterCapCalculator(), new OysterFareCalculator());
    }

    DefaultOysterCore(
            RailwayClock clock,
            FulInstructionApplier fulInstructionApplier,
            OysterCapCalculator capCalculator,
            OysterFareCalculator fareCalculator
    ) {
        this.clock = clock;
        this.fulInstructionApplier = fulInstructionApplier;
        this.capCalculator = capCalculator;
        this.fareCalculator = fareCalculator;
    }

    @Override
    public OysterOutcome process(OysterInteractionQuery query) {
        if (query.deviceContext().deviceClass() == DeviceClass.POM) {
            throw new IllegalArgumentException("POM interactions are outside Oyster Core");
        }

        List<BalanceMovement> movements = new ArrayList<>();
        List<FulInstructionFailure> fulInstructionFailures = List.of();
        OysterCardState cardState;
        try {
            FulApplication fulApplication = fulInstructionApplier.apply(query.cardState(), query.instructions(), query.tapTime());
            cardState = fulApplication.cardState();
            movements.addAll(fulApplication.balanceMovements());
            fulInstructionFailures = fulApplication.failures();
        } catch (IllegalArgumentException exception) {
            return finish(query, OutcomeCategory.UNSUPPORTED, query.cardState(), movements, OysterFailureReason.FUL_REJECTED);
        }

        if (cardState.terminated()) {
            return withFulInstructionFailures(
                    finish(query, OutcomeCategory.CARD_DISABLED, cardState, movements, OysterFailureReason.CARD_DISABLED),
                    fulInstructionFailures
            );
        }

        try {
            DeviceClass deviceClass = query.deviceContext().deviceClass();
            if (isStationRailDevice(deviceClass) && cardState.journeyState().isPresent()) {
                JourneyState priorJourney = cardState.journeyState().orElseThrow();
                StationId station = requiredStation(query.deviceContext());
                LocalDate date = clock.railwayDate(query.tapTime());
                boolean closedOsiReentry = priorJourney.status() == JourneyStatus.CLOSED_REACTIVATABLE
                        && (deviceClass == DeviceClass.ENTRY_BARRIER
                        || deviceClass == DeviceClass.CONTINUATION_ENTRY_BARRIER
                        || deviceClass == DeviceClass.STANDALONE_VALIDATOR)
                        && qualifyingOsiForJourney(query, priorJourney, station, date).isPresent();
                if (priorJourney.active() || closedOsiReentry) {
                    Duration elapsed = Duration.between(priorJourney.originalTouchInTime(), query.tapTime());
                    boolean atOrigin = priorJourney.origin().equals(station);
                    boolean activeAtOrigin = priorJourney.active() && atOrigin;
                    boolean beforeSameStationCutoff = elapsed.compareTo(SAME_STATION_TOUCH_OUT_LIMIT) <= 0;
                    boolean canTouchOut = deviceClass == DeviceClass.EXIT_BARRIER
                            || deviceClass == DeviceClass.STANDALONE_VALIDATOR
                            || deviceClass == DeviceClass.CONTINUATION_EXIT_VALIDATOR;
                    if (activeAtOrigin && canTouchOut && !beforeSameStationCutoff) {
                        // The same-station rule ends the old journey before selecting the device's next action.
                        cardState = withJourney(cardState, Optional.empty());
                    } else if (!(activeAtOrigin && beforeSameStationCutoff) && priorJourney.sameStationExit().isEmpty()) {
                        Optional<Duration> maximumJourneyTime = maximumJourneyTime(
                                query.fareFinder(),
                                priorJourney.origin(),
                                station,
                                date,
                                query.tapTime()
                        );
                        boolean activeRouteTrace = priorJourney.active() && recordsActiveRouteTrace(deviceClass);
                        if (maximumJourneyTime.isEmpty() && !activeRouteTrace && !atOrigin) {
                            return withFulInstructionFailures(
                                    finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED),
                                    fulInstructionFailures
                            );
                        }
                        if (maximumJourneyTime.isPresent() && elapsed.compareTo(maximumJourneyTime.get()) > 0) {
                            cardState = withJourney(cardState, Optional.empty());
                        }
                    }
                }
            }
            OysterOutcome outcome = switch (deviceClass) {
                case ENTRY_BARRIER -> processTouchIn(query, cardState, movements, requiredStation(query.deviceContext()));
                case EXIT_BARRIER -> processExitBarrier(query, cardState, movements);
                case STANDALONE_VALIDATOR -> processStandaloneValidator(query, cardState, movements);
                case CONTINUATION_ENTRY_BARRIER -> processRouteTraceOrTouchIn(query, cardState, movements, "CONTINUATION_ENTRY");
                case CONTINUATION_EXIT_VALIDATOR -> processLinkedRailDemonstrationReader(query, cardState, movements);
                case PINK_READER -> processLinkedRailDemonstrationReader(query, cardState, movements);
                case BUS_READER -> processBusOrTram(query, cardState, movements, TransportMode.BUS);
                case TRAM_READER -> processLinkedTramReader(query, cardState, movements);
                case POM -> throw new IllegalArgumentException("POM interactions are outside Oyster Core");
            };
            return withFulInstructionFailures(outcome, fulInstructionFailures);
        } catch (IllegalArgumentException exception) {
            return withFulInstructionFailures(
                    finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.INVALID_DEVICE_CONTEXT),
                    fulInstructionFailures
            );
        }
    }

    private static boolean isStationRailDevice(DeviceClass deviceClass) {
        return switch (deviceClass) {
            case ENTRY_BARRIER,
                    EXIT_BARRIER,
                    STANDALONE_VALIDATOR,
                    CONTINUATION_ENTRY_BARRIER,
                    CONTINUATION_EXIT_VALIDATOR,
                    PINK_READER -> true;
            case BUS_READER, TRAM_READER, POM -> false;
        };
    }

    private static boolean recordsActiveRouteTrace(DeviceClass deviceClass) {
        return deviceClass == DeviceClass.PINK_READER
                || deviceClass == DeviceClass.CONTINUATION_ENTRY_BARRIER;
    }

    private OysterOutcome processExitBarrier(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements
    ) {
        StationId station = requiredStation(query.deviceContext());
        Optional<StationId> linkedTramStop = query.gatelineProcessingSettings().linkages().linkedTramStop(station);
        if (linkedTramStop.isPresent()
                && cardState.journeyState().filter(JourneyState::active).isEmpty()
                && qualifiesForInGatelineExitAbsorption(
                cardState,
                linkedTramStop.get(),
                query.tapTime(),
                query.gatelineProcessingSettings().inGatelineExitAbsorptionWindow()
        )) {
            return finish(query, OutcomeCategory.ACCEPTED, cardState, movements, OysterTapAction.IN_GATELINE_EXIT_ABSORBED);
        }
        return processTouchOut(query, cardState, movements, station, false);
    }

    private OysterOutcome processLinkedTramReader(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements
    ) {
        Optional<StationId> tramStopMaybe = query.deviceContext().stationId();
        if (tramStopMaybe.isEmpty()) {
            return processBusOrTram(query, cardState, movements, TransportMode.TRAM);
        }
        StationId tramStop = tramStopMaybe.get();
        Optional<StationId> linkedRailStation = query.gatelineProcessingSettings().linkages().linkedRailStation(tramStop);
        if (linkedRailStation.isEmpty()) {
            return processBusOrTram(query, cardState, movements, TransportMode.TRAM);
        }

        Optional<OysterTransactionTrace> priorRailEntry = qualifyingPriorRailEntry(cardState, linkedRailStation.get());
        if (priorRailEntry.isPresent()) {
            ReversalDetail reversalDetail = reversalDetail(
                    OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED,
                    priorRailEntry.get(),
                    tramStop
            );
            OysterCardState reversed = reversePriorRailEntry(cardState, movements, priorRailEntry.get());
            return withReversalDetails(
                    processBusOrTram(query, reversed, movements, TransportMode.TRAM),
                    List.of(reversalDetail)
            );
        }

        if (cardState.journeyState().filter(DefaultOysterCore::eligibleForLinkedRailTouchOut).isPresent()) {
            OysterOutcome railTouchOut = processTouchOut(query, cardState, movements, linkedRailStation.get(), false);
            if (railTouchOut.category() != OutcomeCategory.ACCEPTED) {
                return railTouchOut;
            }
            OysterOutcome composite = processBusOrTram(
                    query,
                    railTouchOut.cardState(),
                    movements,
                    TransportMode.TRAM,
                    OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH
            );
            // Rail settlement has already changed the card even if the tram component fails.
            List<JourneyFareAssessment> assessments = new ArrayList<>(railTouchOut.fareAssessments().stream()
                    .map(assessment -> assessment.withSettledAtStation(tramStop)).toList());
            assessments.addAll(composite.fareAssessments());
            return composite.withFareAssessments(assessments);
        }

        return processBusOrTram(query, cardState, movements, TransportMode.TRAM);
    }

    private static boolean eligibleForLinkedRailTouchOut(JourneyState journey) {
        return journey.active()
                && journey.sameStationExit().isEmpty()
                && !activeJourneyAroseFromContinuationExit(journey);
    }

    private static boolean activeJourneyAroseFromContinuationExit(JourneyState journey) {
        Optional<Instant> priorTouchOutTime = journey.priorTouchOutTime();
        if (priorTouchOutTime.isEmpty()) {
            return false;
        }
        return journey.osiHistory().stream()
                .noneMatch(osi -> !osi.reentryTime().isBefore(priorTouchOutTime.get()));
    }

    private OysterOutcome processLinkedRailDemonstrationReader(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements
    ) {
        StationId station = requiredStation(query.deviceContext());
        Optional<StationId> linkedTramStop = query.gatelineProcessingSettings().linkages().linkedTramStop(station);
        if (linkedTramStop.isEmpty()) {
            return processRailDemonstrationReader(query, cardState, movements);
        }

        Optional<OysterTransactionTrace> priorTramTouch = qualifyingPriorTramTouch(cardState, linkedTramStop.get());
        if (priorTramTouch.isEmpty()) {
            return processRailDemonstrationReader(query, cardState, movements);
        }

        ReversalDetail reversalDetail = reversalDetail(
                OysterTapAction.PRIOR_TRAM_TAP_REVERSED,
                priorTramTouch.get(),
                station
        );
        OysterCardState reversed = reversePriorTramTouch(cardState, movements, priorTramTouch.get());
        return withReversalDetails(
                processRailDemonstrationReader(query, reversed, movements),
                List.of(reversalDetail)
        );
    }

    private OysterOutcome processRailDemonstrationReader(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements
    ) {
        return switch (query.deviceContext().deviceClass()) {
            case CONTINUATION_EXIT_VALIDATOR -> processContinuationExitValidator(query, cardState, movements);
            case PINK_READER -> processRouteTraceOrTouchIn(query, cardState, movements, "PINK_READER");
            default -> throw new IllegalArgumentException("not a rail route-demonstration reader");
        };
    }

    private OysterOutcome processContinuationExitValidator(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements
    ) {
        StationId station = requiredStation(query.deviceContext());
        if (cardState.journeyState().filter(JourneyState::active).isPresent()) {
            return processTouchOut(query, cardState, movements, station, true);
        }
        return processTouchIn(query, cardState, movements, station);
    }

    private OysterOutcome processStandaloneValidator(OysterInteractionQuery query, OysterCardState cardState, List<BalanceMovement> movements) {
        StationId station = requiredStation(query.deviceContext());
        if (cardState.journeyState().filter(JourneyState::active).isPresent()) {
            return processTouchOut(query, cardState, movements, station, false);
        }
        return processTouchIn(query, cardState, movements, station);
    }

    private OysterOutcome processRouteTraceOrTouchIn(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            String source
    ) {
        StationId station = requiredStation(query.deviceContext());
        Optional<JourneyState> activeJourney = cardState.journeyState().filter(JourneyState::active);
        if (activeJourney.isEmpty()) {
            return processTouchIn(query, cardState, movements, station);
        }

        JourneyState journey = activeJourney.get();
        List<RoutingTrace> traces = new ArrayList<>(journey.routingTraces());
        traces.add(new RoutingTrace(station, query.tapTime(), source));
        JourneyState updated = new JourneyState(
                journey.origin(),
                journey.originalTouchInTime(),
                journey.status(),
                journey.priorTouchOutStation(),
                journey.priorTouchOutTime(),
                journey.deposit(),
                journey.committedFare(),
                traces,
                journey.osiHistory(),
                journey.sameStationExit(),
                journey.journeyChainId(),
                journey.priorTouchOutDeviceId()
        );
        return finish(query, OutcomeCategory.ACCEPTED, withJourney(cardState, Optional.of(updated)), movements, OysterTapAction.ROUTE_TRACE);
    }

    private OysterOutcome processTouchIn(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            StationId station
    ) {
        LocalDate date = clock.railwayDate(query.tapTime());
        Optional<JourneyState> existingJourney = cardState.journeyState();
        if (existingJourney.isPresent()) {
            JourneyState journey = existingJourney.get();
            Optional<OsiMatch> osiMatch = qualifyingOsiForJourney(query, journey, station, date);
            if (osiMatch.isPresent()) {
                return processOsiReentry(query, cardState, movements, station, journey, osiMatch.get());
            }
            // A failed fresh entry must leave a closed journey available for a later OSI.
            if (journey.active() && journey.sameStationExit().isPresent()) {
                SameStationExit sameStationExit = journey.sameStationExit().get();
                if (Duration.between(sameStationExit.touchOutTime(), query.tapTime()).compareTo(SAME_STATION_REENTRY_LIMIT) <= 0) {
                    cardState = applyMovement(cardState, movements, sameStationExit.retainedDeposit(), "SAME_STATION_REFUND");
                }
                cardState = withJourney(cardState, Optional.empty());
            } else if (journey.active()) {
                cardState = withJourney(cardState, Optional.empty());
            }
        }

        PeakStatus peakStatus = tapPeakStatus(query);
        QueryResult<StationChargeValue> entryValues = query.fareFinder().queryEntryValues(new EntryChargeQuery(
                station,
                date,
                discount(cardState, date),
                travelcardContext(cardState, query.tapTime())
        ));
        Optional<Candidate<Money>> entryThreshold = selectStationThresholdByPeak(entryValues, peakStatus);
        if (entryThreshold.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
        if (cardState.balance().compareTo(entryThreshold.get().value()) < 0) {
            return finish(query, OutcomeCategory.INSUFFICIENT_BALANCE, cardState, movements, OysterFailureReason.INSUFFICIENT_ENTRY_BALANCE);
        }

        Optional<Candidate<Money>> entryCharge = selectStationChargeByPeak(entryValues, peakStatus);
        if (entryCharge.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
        Money deposit = entryCharge.get().value();

        OysterCardState preEntryState = cardState;
        cardState = applyMovement(cardState, movements, debit(deposit), "ENTRY_CHARGE");
        String journeyChainId = UUID.randomUUID().toString();
        JourneyState journey = new JourneyState(
                station,
                query.tapTime(),
                JourneyStatus.ACTIVE,
                Optional.empty(),
                Optional.empty(),
                deposit,
                Money.ZERO,
                List.of(),
                List.of(),
                Optional.empty(),
                Optional.of(journeyChainId)
        );
        ReversibleTransactionSnapshot reversibleSnapshot = new ReversibleTransactionSnapshot(
                ReversibleTransactionType.RAIL_ENTRY,
                preEntryState.journeyState(),
                Optional.of(journey),
                preEntryState.capLedgers(),
                cardState.capLedgers(),
                preEntryState.hopperState(),
                cardState.hopperState(),
                deposit,
                deposit.compareTo(Money.ZERO) > 0
        );
        return finish(
                query,
                OutcomeCategory.ACCEPTED,
                withJourney(cardState, Optional.of(journey)),
                movements,
                OysterTapAction.TOUCH_IN,
                OysterFailureReason.NONE,
                Optional.of(reversibleSnapshot)
        );
    }

    private Optional<OsiMatch> qualifyingOsiForJourney(
            OysterInteractionQuery query,
            JourneyState journey,
            StationId station,
            LocalDate date
    ) {
        if (!journey.active() && journey.status() != JourneyStatus.CLOSED_REACTIVATABLE) {
            return Optional.empty();
        }
        Optional<StationId> priorTouchOutStation = journey.priorTouchOutStation()
                .or(() -> journey.sameStationExit().map(SameStationExit::station));
        Optional<Instant> priorTouchOutTime = journey.priorTouchOutTime()
                .or(() -> journey.sameStationExit().map(SameStationExit::touchOutTime));
        if (priorTouchOutStation.isEmpty() || priorTouchOutTime.isEmpty()) {
            return Optional.empty();
        }
        return qualifyingOsi(
                query.fareFinder(),
                new OsiLinkQuery(priorTouchOutStation.get(), station, date,
                        journey.priorTouchOutDeviceId(), Optional.of(query.deviceContext().deviceId())),
                priorTouchOutTime.get(),
                query.tapTime()
        );
    }

    private OysterOutcome processOsiReentry(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            StationId station,
            JourneyState journey,
            OsiMatch osiMatch
    ) {
        LocalDate date = clock.railwayDate(query.tapTime());
        Optional<Candidate<Money>> entryCharge = selectStationChargeByPeak(
                query.fareFinder().queryEntryValues(new EntryChargeQuery(
                        station,
                        date,
                        discount(cardState, date),
                        travelcardContext(cardState, journey.originalTouchInTime())
                )),
                tapPeakStatus(query)
        );
        if (entryCharge.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }

        Money newDeposit = entryCharge.get().value();
        Money adjustment = journey.deposit().minus(newDeposit);
        List<OsiHistoryEntry> osiHistory = new ArrayList<>(journey.osiHistory());
        StationId fromStation = journey.priorTouchOutStation().orElseGet(() ->
                journey.sameStationExit().map(SameStationExit::station).orElse(journey.origin()));
        Instant priorTouchOutTime = journey.priorTouchOutTime().orElseGet(() ->
                journey.sameStationExit().map(SameStationExit::touchOutTime).orElse(journey.originalTouchInTime()));
        osiHistory.add(new OsiHistoryEntry(
                fromStation,
                station,
                priorTouchOutTime,
                query.tapTime(),
                osiMatch.demonstratedStations()
        ));

        JourneyState reactivated = new JourneyState(
                journey.origin(),
                journey.originalTouchInTime(),
                JourneyStatus.ACTIVE,
                Optional.of(fromStation),
                Optional.of(priorTouchOutTime),
                newDeposit,
                journey.committedFare(),
                journey.routingTraces(),
                osiHistory,
                Optional.empty(),
                journey.journeyChainId(),
                journey.priorTouchOutDeviceId()
        );
        cardState = withJourney(cardState, Optional.of(reactivated));
        cardState = applyMovement(cardState, movements, adjustment, "OSI_REENTRY_ADJUSTMENT");
        return finish(query, OutcomeCategory.ACCEPTED, cardState, movements, OysterTapAction.OSI_REENTRY);
    }

    private OysterOutcome processTouchOut(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            StationId station,
            boolean continuationExit
    ) {
        Optional<JourneyState> activeJourney = cardState.journeyState().filter(JourneyState::active);
        if (activeJourney.isEmpty()) {
            return processIncompleteExit(query, cardState, movements, station);
        }
        JourneyState journey = activeJourney.get();
        LocalDate fareDate = clock.railwayDate(journey.originalTouchInTime());
        LocalDate tapDate = clock.railwayDate(query.tapTime());
        Duration elapsedFromTouchIn = Duration.between(journey.originalTouchInTime(), query.tapTime());

        if (journey.origin().equals(station) && elapsedFromTouchIn.compareTo(SAME_STATION_CONTINUATION_LIMIT) < 0) {
            SameStationExit sameStationExit = new SameStationExit(
                    station,
                    journey.originalTouchInTime(),
                    query.tapTime(),
                    journey.deposit()
            );
            JourneyState retained = new JourneyState(
                    journey.origin(),
                    journey.originalTouchInTime(),
                    JourneyStatus.ACTIVE,
                    Optional.of(station),
                    Optional.of(query.tapTime()),
                    journey.deposit(),
                    journey.committedFare(),
                    journey.routingTraces(),
                    journey.osiHistory(),
                    Optional.of(sameStationExit),
                    journey.journeyChainId(),
                    Optional.of(query.deviceContext().deviceId())
            );
            OysterTapAction tapAction = continuationExit ? OysterTapAction.CONTINUATION_EXIT : OysterTapAction.SAME_STATION_EXIT;
            return finish(query, OutcomeCategory.ACCEPTED, withJourney(cardState, Optional.of(retained)), movements, tapAction);
        }

        if (journey.origin().equals(station)) {
            if (elapsedFromTouchIn.compareTo(SAME_STATION_TOUCH_OUT_LIMIT) > 0) {
                return processIncompleteExit(query, withJourney(cardState, Optional.empty()), movements, station);
            }
            PeakStatus farePeak = railPeakStatus(query.fareFinder(), journey, station);
            Optional<SelectedFare> selectedFare = fareCalculator.minimumSingleFareAsSelected(
                    query.fareFinder(),
                    station,
                    fareDate,
                    discount(cardState, fareDate),
                    travelcardContext(cardState, journey.originalTouchInTime()),
                    farePeak
            );
            if (selectedFare.isEmpty()) {
                return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
            }
            return completeRailTouchOut(
                    query, cardState, movements, journey, station, selectedFare.get(), farePeak, continuationExit,
                    continuationExit ? OysterTapAction.CONTINUATION_EXIT : OysterTapAction.SAME_STATION_EXIT
            );
        }

        Optional<Duration> maximumJourneyTime = maximumJourneyTime(query.fareFinder(), journey.origin(), station, tapDate, query.tapTime());
        if (maximumJourneyTime.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
        if (elapsedFromTouchIn.compareTo(maximumJourneyTime.get()) > 0) {
            return processIncompleteExit(query, withJourney(cardState, Optional.empty()), movements, station);
        }

        PeakStatus farePeak = railPeakStatus(query.fareFinder(), journey, station);
        Optional<SelectedFare> selectedFare = fareCalculator.selectSingleFare(
                query.fareFinder(),
                journey,
                station,
                fareDate,
                discount(cardState, fareDate),
                travelcardContext(cardState, journey.originalTouchInTime()),
                farePeak
        );
        if (selectedFare.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
        return completeRailTouchOut(
                query,
                cardState,
                movements,
                journey,
                station,
                selectedFare.get(),
                farePeak,
                continuationExit,
                continuationExit ? OysterTapAction.CONTINUATION_EXIT : OysterTapAction.TOUCH_OUT
        );
    }

    private OysterOutcome completeRailTouchOut(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            JourneyState journey,
            StationId station,
            SelectedFare selectedFare,
            PeakStatus farePeak,
            boolean continuationExit,
            OysterTapAction tapAction
    ) {
        LocalDate capDate = clock.railwayDate(journey.originalTouchInTime());
        Money uncappedTotalFare = selectedFare.fare().max(journey.committedFare());
        CapApplication capApplication = capCalculator.apply(
                query.fareFinder(),
                cardState,
                journey.originalTouchInTime(),
                discount(cardState, capDate),
                TransportMode.RAIL,
                farePeak,
                Optional.of(journey.origin()),
                journey.committedFare(),
                uncappedTotalFare,
                selectedFare.runningMaximumZone()
        );
        Money newCommittedFare = capApplication.farePaidToDate();
        cardState = withCapLedgers(cardState, capApplication.capLedgers());
        Money adjustment = journey.deposit().minus(newCommittedFare);
        cardState = applyMovement(cardState, movements, adjustment, "RAIL_FARE_ADJUSTMENT");

        JourneyState updated = new JourneyState(
                journey.origin(),
                journey.originalTouchInTime(),
                continuationExit ? JourneyStatus.ACTIVE : JourneyStatus.CLOSED_REACTIVATABLE,
                Optional.of(station),
                Optional.of(query.tapTime()),
                newCommittedFare,
                newCommittedFare,
                journey.routingTraces(),
                journey.osiHistory(),
                Optional.empty(),
                journey.journeyChainId(),
                Optional.of(query.deviceContext().deviceId())
        );
        OysterOutcome outcome = finish(query, OutcomeCategory.ACCEPTED,
                withJourney(cardState, Optional.of(updated)), movements, tapAction);
        String chainId = journey.journeyChainId().orElseGet(() ->
                outcome.cardState().lastTransaction().orElseThrow().transactionId().toString());
        return outcome.withFareAssessments(List.of(JourneyFareAssessment.settled(
                TransportMode.RAIL, chainId, journey.originalTouchInTime(), query.tapTime(),
                uncappedTotalFare, journey.committedFare(), newCommittedFare,
                selectedFare.outsideTravelcardCoverage(), Optional.of(station)
        )));
    }

    private OysterOutcome processIncompleteExit(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            StationId station
    ) {
        LocalDate date = clock.railwayDate(query.tapTime());
        PeakStatus peakStatus = tapPeakStatus(query);
        QueryResult<StationChargeValue> noEntryExitValues = query.fareFinder().queryNoEntryExitValues(new NoEntryExitChargeQuery(
                station,
                date,
                discount(cardState, date),
                travelcardContext(cardState, query.tapTime())
        ));
        Optional<Candidate<Money>> charge = selectStationChargeByPeak(
                noEntryExitValues,
                peakStatus
        );
        if (charge.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
        Optional<Candidate<Money>> threshold = selectStationThresholdByPeak(noEntryExitValues, peakStatus);
        if (threshold.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }
        if (cardState.balance().compareTo(threshold.get().value()) < 0) {
            return finish(query, OutcomeCategory.INSUFFICIENT_BALANCE, cardState, movements, OysterFailureReason.INSUFFICIENT_EXIT_BALANCE);
        }
        cardState = applyMovement(cardState, movements, debit(charge.get().value()), "NO_ENTRY_EXIT_CHARGE");
        return finish(query, OutcomeCategory.ACCEPTED, cardState, movements, OysterTapAction.INCOMPLETE_EXIT_CHARGE);
    }

    private OysterOutcome processBusOrTram(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            TransportMode mode
    ) {
        return processBusOrTram(query, cardState, movements, mode, OysterTapAction.BUS_TRAM_TOUCH);
    }

    private OysterOutcome processBusOrTram(
            OysterInteractionQuery query,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            TransportMode mode,
            OysterTapAction tapAction
    ) {
        LocalDate date = clock.railwayDate(query.tapTime());
        OysterCardState preTransactionState = cardState;
        cardState = withJourney(cardState, Optional.empty());
        HopperState hopperState = cardState.hopperState();

        QueryResult<BusTramFare> fareResult = query.fareFinder().queryBusTramFlatFare(new BusTramFareQuery(
                date,
                discount(cardState, date),
                mode,
                travelcardContext(cardState, query.tapTime())
        ));
        Optional<Candidate<BusTramFare>> candidate = fareResult.candidates().stream()
                .min(Comparator.comparingLong(candidateValue -> candidateValue.value().fare().pence()));
        if (candidate.isEmpty()) {
            return finish(query, OutcomeCategory.UNSUPPORTED, cardState, movements, OysterFailureReason.FARE_DATA_UNSUPPORTED);
        }

        BusTramFare busTramFare = candidate.get().value();
        Money fare = busTramFare.fare();
        if (hopperState.negativeBusTramDebt() && !busTramFare.travelcardCovered()) {
            return finish(query, OutcomeCategory.INSUFFICIENT_BALANCE, cardState, movements, OysterFailureReason.NEGATIVE_BUS_TRAM_LOCKOUT);
        }
        boolean hopperApplies = hopperState.lastChargedTapTime()
                .map(lastCharged -> Duration.between(lastCharged, query.tapTime()).compareTo(busTramFare.hopperWindow()) <= 0)
                .orElse(false);
        Money charge = hopperApplies ? Money.ZERO : fare;
        Money uncappedFare = charge;
        boolean negativeDebt = hopperState.negativeBusTramDebt();
        Optional<Instant> lastChargedTapTime = hopperState.lastChargedTapTime();
        if (charge.compareTo(Money.ZERO) > 0) {
            CapApplication capApplication = capCalculator.apply(
                    query.fareFinder(),
                    cardState,
                    query.tapTime(),
                    discount(cardState, date),
                    mode,
                    tapPeakStatus(query),
                    Optional.empty(),
                    Money.ZERO,
                    charge,
                    Optional.empty()
            );
            charge = capApplication.incrementalCharge();
            cardState = withCapLedgers(cardState, capApplication.capLedgers());
        }
        boolean emergencyFare = !busTramFare.travelcardCovered()
                && cardState.balance().compareTo(charge) < 0;
        if (charge.compareTo(Money.ZERO) > 0) {
            cardState = applyMovement(cardState, movements, debit(charge), mode.name() + "_FARE");
            lastChargedTapTime = Optional.of(query.tapTime());
        }
        negativeDebt = cardState.balance().isNegative() && (negativeDebt || emergencyFare);
        cardState = withHopper(cardState, new HopperState(lastChargedTapTime, negativeDebt));
        ReversibleTransactionSnapshot reversibleSnapshot = new ReversibleTransactionSnapshot(
                ReversibleTransactionType.BUS_TRAM_TOUCH,
                preTransactionState.journeyState(),
                cardState.journeyState(),
                preTransactionState.capLedgers(),
                cardState.capLedgers(),
                preTransactionState.hopperState(),
                cardState.hopperState(),
                charge,
                charge.compareTo(Money.ZERO) > 0
        );
        OysterOutcome outcome = finish(
                query,
                OutcomeCategory.ACCEPTED,
                cardState,
                movements,
                tapAction,
                OysterFailureReason.NONE,
                Optional.of(reversibleSnapshot),
                emergencyFare
        );
        return outcome.withFareAssessments(List.of(JourneyFareAssessment.settled(
                mode, outcome.cardState().lastTransaction().orElseThrow().transactionId().toString(),
                query.tapTime(), query.tapTime(), uncappedFare, Money.ZERO, charge,
                Boolean.parseBoolean(candidate.get().qualificationMetadata().get("outsideTravelcardCoverage"))
        )));
    }

    private static Optional<OysterTransactionTrace> qualifyingPriorRailEntry(
            OysterCardState cardState,
            StationId linkedRailStation
    ) {
        return cardState.lastTransaction()
                .filter(trace -> trace.kind() == OysterTransactionKind.VALIDATION_TAP)
                .filter(trace -> trace.tapAction().filter(OysterTapAction.TOUCH_IN::equals).isPresent())
                .filter(trace -> trace.deviceClass().filter(DeviceClass.ENTRY_BARRIER::equals).isPresent())
                .filter(trace -> trace.stationId().filter(linkedRailStation::equals).isPresent())
                .filter(trace -> trace.reversibleSnapshot()
                        .filter(snapshot -> snapshot.reversibleType() == ReversibleTransactionType.RAIL_ENTRY)
                        .isPresent());
    }

    private static Optional<OysterTransactionTrace> qualifyingPriorTramTouch(
            OysterCardState cardState,
            StationId linkedTramStop
    ) {
        return cardState.lastTransaction()
                .filter(trace -> trace.kind() == OysterTransactionKind.VALIDATION_TAP)
                .filter(trace -> trace.tapAction().filter(DefaultOysterCore::isTramTouchAction).isPresent())
                .filter(trace -> trace.deviceClass().filter(DeviceClass.TRAM_READER::equals).isPresent())
                .filter(trace -> trace.transportMode().filter(TransportMode.TRAM::equals).isPresent())
                .filter(trace -> trace.stationId().filter(linkedTramStop::equals).isPresent())
                .filter(trace -> trace.reversibleSnapshot()
                        .filter(snapshot -> snapshot.reversibleType() == ReversibleTransactionType.BUS_TRAM_TOUCH)
                        .isPresent());
    }

    private static boolean qualifiesForInGatelineExitAbsorption(
            OysterCardState cardState,
            StationId linkedTramStop,
            Instant tapTime,
            Duration window
    ) {
        return cardState.lastTransaction()
                .filter(trace -> trace.kind() == OysterTransactionKind.VALIDATION_TAP)
                .filter(trace -> trace.tapAction().filter(DefaultOysterCore::isTramTouchAction).isPresent())
                .filter(trace -> trace.deviceClass().filter(DeviceClass.TRAM_READER::equals).isPresent())
                .filter(trace -> trace.transportMode().filter(TransportMode.TRAM::equals).isPresent())
                .filter(trace -> trace.stationId().filter(station -> !station.equals(linkedTramStop)).isPresent())
                .filter(trace -> {
                    Duration elapsed = Duration.between(trace.occurredAt(), tapTime);
                    return !elapsed.isNegative() && elapsed.compareTo(window) <= 0;
                })
                .isPresent();
    }

    private static boolean isTramTouchAction(OysterTapAction action) {
        return action == OysterTapAction.BUS_TRAM_TOUCH
                || action == OysterTapAction.GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH;
    }

    private static OysterCardState reversePriorRailEntry(
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterTransactionTrace priorRailEntry
    ) {
        ReversibleTransactionSnapshot snapshot = priorRailEntry.reversibleSnapshot().orElseThrow();
        OysterCardState restored = restoreReversibleState(cardState, snapshot);
        return applyMovement(restored, movements, snapshot.fareDebited(), "RAIL_ENTRY_REVERSAL");
    }

    private static OysterCardState reversePriorTramTouch(
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterTransactionTrace priorTramTouch
    ) {
        ReversibleTransactionSnapshot snapshot = priorTramTouch.reversibleSnapshot().orElseThrow();
        OysterCardState restored = restoreReversibleState(cardState, snapshot);
        return applyMovement(restored, movements, snapshot.fareDebited(), "TRAM_TOUCH_REVERSAL");
    }

    private static OysterCardState restoreReversibleState(
            OysterCardState cardState,
            ReversibleTransactionSnapshot snapshot
    ) {
        return copy(
                cardState,
                cardState.balance(),
                snapshot.preTransactionJourneyState(),
                snapshot.preTransactionHopperState(),
                cardState.lastSuccessfulTap(),
                cardState.lastTransaction(),
                snapshot.preTransactionCapLedgers()
        );
    }

    private static ReversalDetail reversalDetail(
            OysterTapAction reversalAction,
            OysterTransactionTrace reversedTransaction,
            StationId displayStation
    ) {
        return new ReversalDetail(
                reversalAction,
                Optional.of(reversedTransaction.transactionId()),
                Optional.of(displayStation)
        );
    }

    private static OysterOutcome withReversalDetails(OysterOutcome outcome, List<ReversalDetail> reversalDetails) {
        if (reversalDetails == null || reversalDetails.isEmpty()) {
            return outcome;
        }
        List<ReversalDetail> combined = new ArrayList<>(outcome.reversalDetails());
        combined.addAll(reversalDetails);
        return new OysterOutcome(
                outcome.category(),
                outcome.failureReason(),
                outcome.cardState(),
                outcome.balanceMovements(),
                outcome.tapRecords(),
                outcome.tapAction(),
                outcome.journeyChainId(),
                combined,
                outcome.fulInstructionFailures(),
                outcome.emergencyFare(),
                outcome.fareAssessments()
        );
    }

    private static OysterOutcome withFulInstructionFailures(
            OysterOutcome outcome,
            List<FulInstructionFailure> failures
    ) {
        if (failures == null || failures.isEmpty()) {
            return outcome;
        }
        List<FulInstructionFailure> combined = new ArrayList<>(outcome.fulInstructionFailures());
        combined.addAll(failures);
        return new OysterOutcome(
                outcome.category(),
                outcome.failureReason(),
                outcome.cardState(),
                outcome.balanceMovements(),
                outcome.tapRecords(),
                outcome.tapAction(),
                outcome.journeyChainId(),
                outcome.reversalDetails(),
                combined,
                outcome.emergencyFare(),
                outcome.fareAssessments()
        );
    }

    private Optional<Duration> maximumJourneyTime(
            FareFinderCore fareFinder,
            StationId origin,
            StationId destination,
            LocalDate date,
            Instant tapTime
    ) {
        TimeCategory timeCategory = timeCategory(fareFinder, date, tapTime);
        return fareFinder.queryMaximumJourneyTime(new MaximumJourneyTimeQuery(origin, destination, date))
                .candidates()
                .stream()
                .map(Candidate::value)
                .map(value -> value.duration(timeCategory))
                .flatMap(Optional::stream)
                .min(Comparator.comparingLong(Duration::toSeconds));
    }

    private Optional<OsiMatch> qualifyingOsi(
            FareFinderCore fareFinder,
            OsiLinkQuery link,
            Instant priorTouchOutTime,
            Instant tapTime
    ) {
        Duration elapsed = Duration.between(priorTouchOutTime, tapTime);
        if (elapsed.isNegative()) {
            return Optional.empty();
        }
        return fareFinder.queryOsiLink(link)
                .candidates()
                .stream()
                .filter(candidate -> elapsed.compareTo(candidate.value()) <= 0)
                .min(Comparator.comparingLong((Candidate<Duration> candidate) -> candidate.value().toSeconds())
                        .thenComparing(candidate -> candidate.qualificationMetadata().getOrDefault("osiLinkId", "")))
                .map(candidate -> new OsiMatch(candidate.value(), demonstratedStations(candidate)));
    }

    private static Optional<Candidate<Money>> selectStationChargeByPeak(QueryResult<StationChargeValue> result, PeakStatus peakStatus) {
        return result.candidates().stream()
                .flatMap(candidate -> candidate.value()
                        .charge(peakStatus)
                        .map(amount -> new Candidate<>(amount, candidate.qualificationMetadata()))
                        .stream())
                .min(moneyCandidateComparator());
    }

    private static Optional<Candidate<Money>> selectStationThresholdByPeak(QueryResult<StationChargeValue> result, PeakStatus peakStatus) {
        return result.candidates().stream()
                .flatMap(candidate -> candidate.value()
                        .threshold(peakStatus)
                        .map(amount -> new Candidate<>(amount, candidate.qualificationMetadata()))
                        .stream())
                .min(moneyCandidateComparator());
    }

    private static Comparator<Candidate<Money>> moneyCandidateComparator() {
        return Comparator
                .comparingLong((Candidate<Money> candidate) -> candidate.value().pence())
                .thenComparing(candidate -> candidate.qualificationMetadata().getOrDefault("candidateId", ""));
    }

    private PeakStatus tapPeakStatus(OysterInteractionQuery query) {
        Instant at = query.tapTime();
        LocalDate date = at.atZone(RailwayClock.LONDON).toLocalDate();
        return clock.peakStatus(at, false, query.fareFinder().publicHolidays(date));
    }

    private PeakStatus railPeakStatus(FareFinderCore finder, JourneyState journey, StationId destination) {
        Instant entry = journey.originalTouchInTime();
        LocalDate date = entry.atZone(RailwayClock.LONDON).toLocalDate();
        Set<LocalDate> holidays = finder.publicHolidays(date);
        PeakStatus ordinary = clock.peakStatus(entry, false, holidays);
        if (ordinary == PeakStatus.OFF_PEAK || journey.origin().equals(destination)) {
            return ordinary;
        }
        PeakStatus intoZoneOne = clock.peakStatus(entry, true, holidays);
        if (intoZoneOne == ordinary) {
            return ordinary;
        }
        Zone one = new Zone(1);
        boolean inbound = finder.stationZones(destination, date).filter(zones -> zones.contains(one)).isPresent()
                && finder.stationZones(journey.origin(), date).filter(zones -> !zones.contains(one)).isPresent();
        return inbound ? intoZoneOne : ordinary;
    }

    private TimeCategory timeCategory(FareFinderCore finder, LocalDate railwayDate, Instant instant) {
        DayOfWeek day = railwayDate.getDayOfWeek();
        if (day == DayOfWeek.SUNDAY || finder.publicHolidays(railwayDate).contains(railwayDate)) {
            return TimeCategory.SUNDAY_PUBLIC_HOLIDAY;
        }
        LocalTime time = instant.atZone(RailwayClock.LONDON).toLocalTime();
        if (day == DayOfWeek.SATURDAY || time.isBefore(RailwayClock.RAILWAY_DAY_START)
                || !time.isBefore(LocalTime.of(19, 0))) {
            return TimeCategory.WEEKDAY_EVENING_SATURDAY;
        }
        return TimeCategory.WEEKDAY_DAYTIME;
    }

    private DiscountEntitlement discount(OysterCardState cardState, LocalDate date) {
        return cardState.concessionEntitlement().validUntil()
                .filter(validUntil -> validUntil.isBefore(date))
                .map(unused -> DiscountEntitlement.ADULT)
                .orElse(cardState.concessionEntitlement().discountEntitlement());
    }

    private TravelcardContext travelcardContext(OysterCardState cardState, Instant journeyStartTime) {
        return new TravelcardContext(cardState.travelcards(), Optional.of(journeyStartTime));
    }

    private static List<StationId> demonstratedStations(Candidate<Duration> candidate) {
        if (!Boolean.parseBoolean(candidate.qualificationMetadata().getOrDefault("routeDemonstrationEligible", "false"))) {
            return List.of();
        }
        return List.copyOf(stationSet(candidate.qualificationMetadata().getOrDefault("demonstratesStations", "[]")));
    }

    private static Set<StationId> stationSet(String encoded) {
        String trimmed = encoded == null ? "" : encoded.trim();
        if (trimmed.length() < 2 || "[]".equals(trimmed)) {
            return Set.of();
        }
        String body = trimmed;
        if (body.startsWith("[") && body.endsWith("]")) {
            body = body.substring(1, body.length() - 1);
        }
        Set<StationId> result = new LinkedHashSet<>();
        for (String value : body.split(",")) {
            String station = value.trim();
            if (!station.isEmpty()) {
                result.add(new StationId(station));
            }
        }
        return Set.copyOf(result);
    }

    private static StationId requiredStation(DeviceContext deviceContext) {
        return deviceContext.stationId()
                .orElseThrow(() -> new IllegalArgumentException(deviceContext.deviceClass() + " requires a station id"));
    }

    private static OysterCardState applyMovement(
            OysterCardState cardState,
            List<BalanceMovement> movements,
            Money amount,
            String reason
    ) {
        if (amount.compareTo(Money.ZERO) != 0) {
            movements.add(new BalanceMovement(amount, reason));
        }
        return copy(
                cardState,
                cardState.balance().plus(amount),
                cardState.journeyState(),
                cardState.hopperState(),
                cardState.lastSuccessfulTap()
        );
    }

    private static Money debit(Money amount) {
        return Money.ofPence(-amount.pence());
    }

    private OysterOutcome finish(
            OysterInteractionQuery query,
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> movements
    ) {
        OysterTapAction action = category == OutcomeCategory.ACCEPTED ? OysterTapAction.FUL_ONLY : OysterTapAction.REJECTED;
        OysterFailureReason reason = category == OutcomeCategory.CARD_DISABLED ? OysterFailureReason.CARD_DISABLED : OysterFailureReason.NONE;
        return finish(query, category, cardState, movements, action, reason);
    }

    private OysterOutcome finish(
            OysterInteractionQuery query,
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterTapAction tapAction
    ) {
        return finish(query, category, cardState, movements, tapAction, OysterFailureReason.NONE);
    }

    private OysterOutcome finish(
            OysterInteractionQuery query,
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterFailureReason failureReason
    ) {
        return finish(query, category, cardState, movements, OysterTapAction.REJECTED, failureReason);
    }

    private OysterOutcome finish(
            OysterInteractionQuery query,
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterTapAction tapAction,
            OysterFailureReason failureReason
    ) {
        return finish(query, category, cardState, movements, tapAction, failureReason, Optional.empty());
    }

    private OysterOutcome finish(
            OysterInteractionQuery query,
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterTapAction tapAction,
            OysterFailureReason failureReason,
            Optional<ReversibleTransactionSnapshot> reversibleSnapshot
    ) {
        return finish(
                query,
                category,
                cardState,
                movements,
                tapAction,
                failureReason,
                reversibleSnapshot,
                false
        );
    }

    private OysterOutcome finish(
            OysterInteractionQuery query,
            OutcomeCategory category,
            OysterCardState cardState,
            List<BalanceMovement> movements,
            OysterTapAction tapAction,
            OysterFailureReason failureReason,
            Optional<ReversibleTransactionSnapshot> reversibleSnapshot,
            boolean emergencyFare
    ) {
        Optional<String> journeyChainId = cardState.journeyState().flatMap(JourneyState::journeyChainId);
        TapRecord tapRecord = new TapRecord(
                cardState.cardNumber(),
                query.deviceContext().deviceId(),
                query.tapTime(),
                category,
                journeyChainId
        );
        OysterCardState finalCardState = category == OutcomeCategory.ACCEPTED
                ? copy(
                cardState,
                cardState.balance(),
                cardState.journeyState(),
                cardState.hopperState(),
                Optional.of(tapRecord),
                Optional.of(transactionTrace(query, tapAction, movements, cardState.balance(), journeyChainId, reversibleSnapshot))
        )
                : cardState;
        return new OysterOutcome(
                category,
                failureReason,
                finalCardState,
                movements,
                List.of(tapRecord),
                tapAction,
                journeyChainId,
                List.of(),
                List.of(),
                emergencyFare
        );
    }

    private static OysterTransactionTrace transactionTrace(
            OysterInteractionQuery query,
            OysterTapAction tapAction,
            List<BalanceMovement> movements,
            Money resultingBalance,
            Optional<String> journeyChainId,
            Optional<ReversibleTransactionSnapshot> reversibleSnapshot
    ) {
        return new OysterTransactionTrace(
                UUID.randomUUID(),
                OysterTransactionKind.VALIDATION_TAP,
                query.tapTime(),
                Optional.of(query.deviceContext().deviceId()),
                Optional.of(query.deviceContext().deviceClass()),
                query.deviceContext().stationId(),
                query.deviceContext().mode(),
                Optional.of(tapAction),
                Optional.empty(),
                movements,
                Optional.of(resultingBalance),
                journeyChainId,
                reversibleSnapshot
        );
    }

    private static OysterCardState withJourney(OysterCardState cardState, Optional<JourneyState> journeyState) {
        return copy(cardState, cardState.balance(), journeyState, cardState.hopperState(), cardState.lastSuccessfulTap());
    }

    private static OysterCardState withHopper(OysterCardState cardState, HopperState hopperState) {
        return copy(cardState, cardState.balance(), cardState.journeyState(), hopperState, cardState.lastSuccessfulTap());
    }

    private static OysterCardState withCapLedgers(OysterCardState cardState, List<CapLedger> capLedgers) {
        return copy(
                cardState,
                cardState.balance(),
                cardState.journeyState(),
                cardState.hopperState(),
                cardState.lastSuccessfulTap(),
                cardState.lastTransaction(),
                capLedgers
        );
    }

    private static OysterCardState copy(
            OysterCardState cardState,
            Money balance,
            Optional<JourneyState> journeyState,
            HopperState hopperState,
            Optional<TapRecord> lastSuccessfulTap
    ) {
        return copy(cardState, balance, journeyState, hopperState, lastSuccessfulTap, cardState.lastTransaction(), cardState.capLedgers());
    }

    private static OysterCardState copy(
            OysterCardState cardState,
            Money balance,
            Optional<JourneyState> journeyState,
            HopperState hopperState,
            Optional<TapRecord> lastSuccessfulTap,
            Optional<OysterTransactionTrace> lastTransaction
    ) {
        return copy(cardState, balance, journeyState, hopperState, lastSuccessfulTap, lastTransaction, cardState.capLedgers());
    }

    private static OysterCardState copy(
            OysterCardState cardState,
            Money balance,
            Optional<JourneyState> journeyState,
            HopperState hopperState,
            Optional<TapRecord> lastSuccessfulTap,
            Optional<OysterTransactionTrace> lastTransaction,
            List<CapLedger> capLedgers
    ) {
        return new OysterCardState(
                cardState.cardNumber(),
                cardState.internalId() == null ? UUID.randomUUID() : cardState.internalId(),
                balance,
                cardState.terminated(),
                cardState.concessionEntitlement(),
                cardState.travelcards(),
                journeyState,
                capLedgers,
                hopperState,
                cardState.appliedFulInstructionIds(),
                lastSuccessfulTap,
                lastTransaction
        );
    }

    private record OsiMatch(Duration window, List<StationId> demonstratedStations) {
        private OsiMatch {
            demonstratedStations = demonstratedStations == null ? List.of() : List.copyOf(demonstratedStations);
        }
    }
}
