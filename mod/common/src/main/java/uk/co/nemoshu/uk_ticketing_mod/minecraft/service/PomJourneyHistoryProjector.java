package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.history.HistoryTapComponents;
import uk.co.nemoshu.uk_ticketing_mod.core.history.JourneyFareAssessmentResolver;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.JourneyState;
import uk.co.nemoshu.uk_ticketing_mod.web.display.DisplaySurface;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class PomJourneyHistoryProjector {
    public static final int MAX_ROWS = 8;
    private static final ZoneId LONDON = ZoneId.of("Europe/London");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("E d MMM", Locale.UK);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.UK);
    private static final DateTimeFormatter MINUTE_KEY_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.UK);
    private final LocationDisplayNameResolver locationResolver;

    public PomJourneyHistoryProjector(LocationDisplayNameResolver locationResolver) {
        this.locationResolver = Objects.requireNonNull(locationResolver);
    }

    public List<PomHistoryRow> project(List<PomHistoryEvent> events, List<FirmwareTapRecord> tapRecords) {
        return project(events, tapRecords, Optional.empty());
    }

    public List<PomHistoryRow> project(List<PomHistoryEvent> events, List<FirmwareTapRecord> tapRecords,
                                       Optional<JourneyState> currentJourney) {
        List<VisibleRow> rows = new ArrayList<>();
        Optional<Instant> activeTouchIn = currentJourney.filter(JourneyState::active).map(JourneyState::originalTouchInTime);
        for (PomHistoryEvent event : events == null ? List.<PomHistoryEvent>of() : events) {
            eventRow(event, activeTouchIn).ifPresent(rows::add);
        }
        rows.addAll(tapRows(tapRecords == null ? List.of() : tapRecords, activeTouchIn));
        return materialise(rows);
    }

    private List<PomHistoryRow> materialise(List<VisibleRow> rows) {
        List<VisibleRow> newestFirst = rows.stream()
                .sorted(Comparator.comparing(VisibleRow::groupLatestAt).reversed()
                        .thenComparing(VisibleRow::collectedCredit)
                        .thenComparing(VisibleRow::occurredAt, Comparator.reverseOrder()))
                .limit(MAX_ROWS)
                .toList();
        List<PomHistoryRow> result = new ArrayList<>();
        String displayedMinute = "";
        Optional<Instant> previousJourney = Optional.empty();
        for (VisibleRow row : newestFirst) {
            String minute = minuteKey(row.occurredAt());
            boolean suppressDate = minute.equals(displayedMinute)
                    || row.journeyStart().isPresent() && row.journeyStart().equals(previousJourney);
            result.add(new PomHistoryRow(
                    suppressDate ? "" : date(row.occurredAt()),
                    suppressDate ? "" : time(row.occurredAt()),
                    row.action(),
                    row.chargeDisplay(),
                    row.balanceDisplay(),
                    row.capReducedCharge(),
                    row.incomplete()
            ));
            if (!suppressDate) {
                displayedMinute = minute;
            }
            previousJourney = row.journeyStart();
        }
        return List.copyOf(result);
    }

    private Optional<VisibleRow> eventRow(PomHistoryEvent event, Optional<Instant> activeTouchIn) {
        if (event.routeDemonstration() || event.eventType() == PomHistoryEventType.ROUTE_DEMONSTRATION) {
            return Optional.empty();
        }
        boolean activeEntry = event.eventType() == PomHistoryEventType.RAIL_TOUCH_IN
                && event.originStationId().isPresent() && activeTouchIn.filter(event.occurredAt()::equals).isPresent();
        return switch (event.eventType()) {
            case POM_TOP_UP, POM_REFUND -> Optional.of(new VisibleRow(
                    event.occurredAt(),
                    "Pay As You Go",
                    event.charge().map(PomMoneyFormatter::tableCharge).orElse(""),
                    PomMoneyFormatter.balance(event.resultingBalance())
            ));
            case BUS_OR_TRAM_TOUCH, RAIL_TOUCH_IN, RAIL_TOUCH_OUT, ABNORMAL_TOUCH_OUT -> Optional.of(new VisibleRow(
                    event.occurredAt(),
                    activeEntry ? stationName(event.originStationId().orElseThrow(), event.occurredAt()) : eventAction(event),
                    event.charge().map(PomMoneyFormatter::tableCharge).orElse(""),
                    PomMoneyFormatter.balance(event.resultingBalance())
            ).withIncomplete(!activeEntry && event.eventType() != PomHistoryEventType.BUS_OR_TRAM_TOUCH
                    && (event.originStationId().isEmpty() || event.destinationStationId().isEmpty())));
            case ROUTE_DEMONSTRATION -> Optional.empty();
        };
    }

    private List<VisibleRow> tapRows(List<FirmwareTapRecord> tapRecords, Optional<Instant> activeTouchIn) {
        JourneyFareAssessmentResolver attribution = new JourneyFareAssessmentResolver(tapRecords);
        List<FirmwareTapRecord> chronological = tapRecords.stream()
                .sorted(Comparator.comparing(FirmwareTapRecord::interactionTime))
                .flatMap(record -> HistoryTapComponents.split(record).stream())
                .toList();
        List<VisibleRow> rows = new ArrayList<>();
        JourneySegment journey = null;

        // A refused tram presentation can still produce a successful rail component.
        // Keep the original interaction once, separately from any settlement it triggered.
        Map<UUID, FirmwareTapRecord> reversals = new HashMap<>();
        for (FirmwareTapRecord tap : tapRecords) {
            addCollectedCredits(rows, tap);
            if (tap.resultCode() != 0) {
                rows.add(new VisibleRow(tap.interactionTime(), "Refused, " + tapLocation(tap),
                        PomMoneyFormatter.tableCharge(Money.ZERO), PomMoneyFormatter.balance(tap.resultingBalance())));
                tap.reversalDetails().forEach(detail -> detail.reversedTransactionId()
                        .ifPresent(id -> reversals.put(id, tap)));
            }
        }
        for (FirmwareTapRecord record : chronological) {
            if (record.resultCode() != 0) {
                if (journey != null) {
                    journey.applySettlement(record, "SAME_STATION_REFUND");
                }
                continue;
            }
            OysterTapAction action = record.oysterTapAction().orElse(OysterTapAction.REJECTED);
            if (action == OysterTapAction.ROUTE_TRACE || action == OysterTapAction.FUL_ONLY) {
                continue;
            }
            if (action == OysterTapAction.TOUCH_IN) {
                if (journey != null) {
                    rows.addAll(journey.finish());
                }
                JourneySegment entry = JourneySegment.start(record, location(record));
                record.transactionId().map(reversals::get)
                        .ifPresent(tap -> entry.applySettlement(tap, "RAIL_ENTRY_REVERSAL"));
                journey = entry;
                continue;
            }
            if (action == OysterTapAction.OSI_REENTRY) {
                if (journey != null) {
                    journey.reenter(record);
                }
                continue;
            }
            if (isSegmentClose(action)) {
                if (journey != null) {
                    journey.add(record);
                    journey.close(record, location(record),
                            attribution.forRecord(record, TransportMode.RAIL).capReducedCharge());
                } else {
                    rows.add(unknownExitRow(record).withCap(attribution.forRecord(record, TransportMode.RAIL).capReducedCharge()));
                }
                continue;
            }
            if (action == OysterTapAction.INCOMPLETE_EXIT_CHARGE) {
                if (journey != null) {
                    rows.addAll(journey.finish());
                }
                rows.add(unknownExitRow(record));
                journey = null;
                continue;
            }
            if (action == OysterTapAction.BUS_TRAM_TOUCH) {
                if (journey != null) {
                    rows.addAll(journey.finish());
                }
                journey = null;
                // A linked rail-out and tram ride share an ID. Only the tram part reverses.
                Optional<FirmwareTapRecord> reversal = record.transactionId().map(reversals::get)
                        .filter(tap -> record.deviceClass() == DeviceClass.TRAM_READER);
                Money change = balanceChange(record).plus(reversal
                        .map(tap -> movementTotal(tap, "TRAM_TOUCH_REVERSAL")).orElse(Money.ZERO));
                rows.add(new VisibleRow(
                        record.interactionTime(),
                        busOrTramAction(record),
                        PomMoneyFormatter.tableCharge(change),
                        PomMoneyFormatter.balance(reversal.orElse(record).resultingBalance()),
                        attribution.forRecord(record, record.deviceClass() == DeviceClass.TRAM_READER
                                ? TransportMode.TRAM : TransportMode.BUS).capReducedCharge()
                ));
                continue;
            }
            rows.add(new VisibleRow(
                    record.interactionTime(),
                    location(record),
                    PomMoneyFormatter.tableCharge(balanceChange(record)),
                    PomMoneyFormatter.balance(record.resultingBalance())
            ));
        }

        if (journey != null) {
            rows.addAll(journey.finish(activeTouchIn.filter(journey.touchInTime::equals).isPresent()));
        }
        return rows;
    }

    private VisibleRow unknownExitRow(FirmwareTapRecord record) {
        return new VisibleRow(
                record.interactionTime(),
                "[No touch-in] to " + location(record),
                PomMoneyFormatter.tableCharge(balanceChange(record)),
                PomMoneyFormatter.balance(record.resultingBalance())
        ).withIncomplete(true);
    }

    private static boolean isSegmentClose(OysterTapAction action) {
        return action == OysterTapAction.TOUCH_OUT
                || action == OysterTapAction.SAME_STATION_EXIT
                || action == OysterTapAction.CONTINUATION_EXIT;
    }

    private void addCollectedCredits(List<VisibleRow> rows, FirmwareTapRecord tap) {
        List<BalanceMovement> movements = tap.balanceMovements();
        if (movements.isEmpty() || movements.stream().noneMatch(PomJourneyHistoryProjector::isCollectedCredit)) {
            return;
        }
        // Undo later movements to recover each post-credit balance, newest first.
        Optional<Money> balance = tap.resultingBalance();
        for (int index = movements.size() - 1; index >= 0; index--) {
            BalanceMovement movement = movements.get(index);
            if (isCollectedCredit(movement)) {
                rows.add(new VisibleRow(tap.interactionTime(), "Pay As You Go, " + tapLocation(tap),
                        PomMoneyFormatter.tableCharge(movement.amount()), PomMoneyFormatter.balance(balance),
                        false, false, Optional.empty(), tap.interactionTime(), true));
            }
            balance = balance.map(value -> value.minus(movement.amount()));
        }
    }

    private String tapLocation(FirmwareTapRecord tap) {
        return tap.deviceClass() == DeviceClass.BUS_READER ? busOrTramAction(tap) : location(tap);
    }

    private static boolean isCollectedCredit(BalanceMovement movement) {
        return movement.amount().pence() > 0
                && (movement.reason().equals("FUL_TOP_UP") || movement.reason().equals("FUL_REFUND"));
    }

    private static Money movementTotal(FirmwareTapRecord record, String reason) {
        return record.balanceMovements().stream().filter(movement -> movement.reason().equals(reason))
                .map(BalanceMovement::amount).reduce(Money.ZERO, Money::plus);
    }

    private static Money balanceChange(FirmwareTapRecord record) {
        Money total = Money.ZERO;
        for (BalanceMovement movement : record.balanceMovements()) {
            if (!isCollectedCredit(movement)) {
                total = total.plus(movement.amount());
            }
        }
        return total;
    }

    private static String busOrTramAction(FirmwareTapRecord record) {
        if (record.deviceClass() == DeviceClass.TRAM_READER) {
            return "No. TRAM Tram";
        }
        return record.busJourneyContext().map(context -> "Bus journey, route " + context.routeId().value())
                .orElse("Bus journey");
    }

    private String location(FirmwareTapRecord record) {
        if (record.stationId().isPresent()) {
            return locationResolver.stationName(record.stationId().get(), record.interactionTime(), DisplaySurface.POM);
        }
        if (record.deviceClass() == DeviceClass.TRAM_READER) {
            return "No. TRAM Tram";
        }
        return "Unknown location";
    }

    private String eventAction(PomHistoryEvent event) {
        if (event.eventType() == PomHistoryEventType.RAIL_TOUCH_IN) {
            return event.originStationId().map(station -> stationName(station, event.occurredAt()) + " to [No touch-out]")
                    .orElse("[No touch-in]");
        }
        if (event.eventType() == PomHistoryEventType.RAIL_TOUCH_OUT) {
            return event.originStationId().map(station -> stationName(station, event.occurredAt()) + " to ")
                    .orElse("[No touch-in] to ")
                    + event.destinationStationId().map(station -> stationName(station, event.occurredAt()))
                    .orElse("[No touch-out]");
        }
        if (event.eventType() == PomHistoryEventType.ABNORMAL_TOUCH_OUT) {
            return "[No touch-in] to " + event.destinationStationId()
                    .map(station -> stationName(station, event.occurredAt())).orElse("[No touch-out]");
        }
        return event.actionLabel()
                .or(() -> event.originStationId().map(station -> stationName(station, event.occurredAt())))
                .orElse("Bus or tram journey");
    }

    private String stationName(StationId station, Instant at) {
        return locationResolver.stationName(station, at, DisplaySurface.POM);
    }

    private static String date(Instant instant) {
        return DATE_FORMAT.format(instant.atZone(LONDON));
    }

    private static String time(Instant instant) {
        return TIME_FORMAT.format(instant.atZone(LONDON));
    }

    private static String minuteKey(Instant instant) {
        return MINUTE_KEY_FORMAT.format(instant.atZone(LONDON));
    }

    private record VisibleRow(
            Instant occurredAt,
            String action,
            String chargeDisplay,
            String balanceDisplay,
            boolean capReducedCharge,
            boolean incomplete,
            Optional<Instant> journeyStart,
            Instant groupLatestAt,
            boolean collectedCredit
    ) {
        VisibleRow(Instant occurredAt, String action, String chargeDisplay, String balanceDisplay, boolean capped) {
            this(occurredAt, action, chargeDisplay, balanceDisplay, capped, false, Optional.empty(), occurredAt, false);
        }

        VisibleRow(Instant occurredAt, String action, String chargeDisplay, String balanceDisplay) {
            this(occurredAt, action, chargeDisplay, balanceDisplay, false);
        }

        VisibleRow withCap(boolean capped) {
            return new VisibleRow(occurredAt, action, chargeDisplay, balanceDisplay, capped, incomplete,
                    journeyStart, groupLatestAt, collectedCredit);
        }

        VisibleRow withIncomplete(boolean value) {
            return new VisibleRow(occurredAt, action, chargeDisplay, balanceDisplay, capReducedCharge, value,
                    journeyStart, groupLatestAt, collectedCredit);
        }

        VisibleRow inJourney(Instant start, Instant latest) {
            return new VisibleRow(occurredAt, action, chargeDisplay, balanceDisplay, capReducedCharge, incomplete,
                    Optional.of(start), latest, collectedCredit);
        }
    }

    private static final class JourneySegment {
        private final String origin;
        private final Instant touchInTime;
        private final Optional<Money> preJourneyBalance;
        private final List<VisibleRow> segmentRows = new ArrayList<>();
        private Instant latestInteractionTime;
        private Optional<Money> latestBalance;
        private Money journeyMovement;
        private boolean capReducedCharge;
        private boolean openAfterOsi;

        private JourneySegment(String origin, Instant touchInTime, Optional<Money> touchInBalance, Money entryMovement) {
            this.origin = origin;
            this.touchInTime = touchInTime;
            this.preJourneyBalance = touchInBalance.map(balance -> balance.minus(entryMovement));
            this.latestInteractionTime = touchInTime;
            this.latestBalance = touchInBalance;
            this.journeyMovement = entryMovement;
        }

        static JourneySegment start(FirmwareTapRecord touchIn, String origin) {
            return new JourneySegment(
                    origin,
                    touchIn.interactionTime(),
                    touchIn.resultingBalance(),
                    balanceChange(touchIn)
            );
        }

        void add(FirmwareTapRecord record) {
            journeyMovement = journeyMovement.plus(balanceChange(record));
            latestInteractionTime = record.interactionTime();
            latestBalance = record.resultingBalance();
        }

        void applySettlement(FirmwareTapRecord record, String reason) {
            Money adjustment = movementTotal(record, reason);
            if (adjustment.pence() != 0) {
                journeyMovement = journeyMovement.plus(adjustment);
                latestBalance = record.resultingBalance();
            }
        }

        void reenter(FirmwareTapRecord record) {
            add(record);
            openAfterOsi = true;
        }

        void close(FirmwareTapRecord touchOut, String destination, boolean capped) {
            segmentRows.add(new VisibleRow(
                    touchOut.interactionTime(),
                    origin + " to " + destination,
                    "",
                    PomMoneyFormatter.balance(touchOut.resultingBalance())
            ));
            capReducedCharge |= capped;
            openAfterOsi = false;
        }

        List<VisibleRow> finish() {
            return finish(false);
        }

        List<VisibleRow> finish(boolean active) {
            List<VisibleRow> displayRows = new ArrayList<>(segmentRows);
            if (openAfterOsi) {
                displayRows.add(new VisibleRow(
                        latestInteractionTime,
                        active ? origin : origin + " to [No touch-out]",
                        "",
                        PomMoneyFormatter.balance(latestBalance)
                ).withIncomplete(!active));
            }
            if (displayRows.isEmpty()) {
                return List.of(new VisibleRow(
                        touchInTime,
                        active ? origin : origin + " to [No touch-out]",
                        PomMoneyFormatter.tableCharge(journeyMovement),
                        PomMoneyFormatter.balance(latestBalance)
                ).withIncomplete(!active).inJourney(touchInTime, latestInteractionTime));
            }
            List<VisibleRow> result = new ArrayList<>(displayRows.size());
            for (int index = 0; index < displayRows.size(); index++) {
                VisibleRow row = displayRows.get(index);
                boolean latest = index == displayRows.size() - 1;
                result.add(new VisibleRow(
                        row.occurredAt(),
                        row.action(),
                        PomMoneyFormatter.tableCharge(latest ? journeyMovement : Money.ZERO),
                        latest ? PomMoneyFormatter.balance(latestBalance) : PomMoneyFormatter.balance(preJourneyBalance),
                        latest && capReducedCharge
                ).withIncomplete(row.incomplete()).inJourney(touchInTime, latestInteractionTime));
            }
            return result;
        }
    }
}
