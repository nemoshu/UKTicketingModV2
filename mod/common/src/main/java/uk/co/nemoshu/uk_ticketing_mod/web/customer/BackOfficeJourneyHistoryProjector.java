package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.history.HistoryTapComponents;
import uk.co.nemoshu.uk_ticketing_mod.core.history.JourneyFareAssessmentResolver;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.BalanceMovement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEventType;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomMoneyFormatter;
import uk.co.nemoshu.uk_ticketing_mod.web.display.DisplaySurface;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public final class BackOfficeJourneyHistoryProjector {
    private static final ZoneId LONDON = RailwayClock.LONDON;
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE, dd MMMM uuuu", Locale.UK);
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.UK);

    private final RailwayClock clock;
    private final LocationDisplayNameResolver locationResolver;
    private final DisplaySurface displaySurface;

    public BackOfficeJourneyHistoryProjector(RailwayClock clock) {
        this(clock, LocationDisplayNameResolver.raw(), DisplaySurface.CUSTOMER_WEBVIEW);
    }

    public BackOfficeJourneyHistoryProjector(
            RailwayClock clock,
            LocationDisplayNameResolver locationResolver,
            DisplaySurface displaySurface
    ) {
        this.clock = clock;
        this.locationResolver = locationResolver;
        this.displaySurface = displaySurface;
    }

    public List<BackOfficeHistoryItem> project(List<PomHistoryEvent> events, List<FirmwareTapRecord> tapRecords) {
        List<BackOfficeHistoryItem> items = new ArrayList<>();
        for (PomHistoryEvent event : events == null ? List.<PomHistoryEvent>of() : events) {
            items.add(eventItem(event));
        }
        items.addAll(tapItems(tapRecords == null ? List.of() : tapRecords));
        return items.stream()
                .sorted(Comparator.comparing(BackOfficeHistoryItem::occurredAt).reversed())
                .toList();
    }

    private List<BackOfficeHistoryItem> tapItems(List<FirmwareTapRecord> records) {
        JourneyFareAssessmentResolver attribution = new JourneyFareAssessmentResolver(records);
        Set<UUID> cancelledEntries = records.stream().flatMap(record -> record.reversalDetails().stream())
                .filter(reversal -> reversal.reversalAction() == OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED)
                .flatMap(reversal -> reversal.reversedTransactionId().stream()).collect(Collectors.toSet());
        List<FirmwareTapRecord> chronological = records.stream()
                .distinct()
                .sorted(Comparator.comparing(FirmwareTapRecord::interactionTime))
                .flatMap(record -> HistoryTapComponents.split(record).stream())
                .toList();
        Map<FirmwareTapRecord, Money> effectiveChanges = effectiveChanges(chronological);
        // Anchor each journey at its last component, including a rail exit split from a tram tap.
        Map<FirmwareTapRecord, BackOfficeHistoryItem> journeys = new IdentityHashMap<>();
        Map<String, FrameBuilder> frames = new LinkedHashMap<>();
        FrameBuilder frame = null;

        for (FirmwareTapRecord record : chronological) {
            OysterTapAction action = record.oysterTapAction().orElse(OysterTapAction.REJECTED);
            if (suppressed(action)) {
                continue;
            }
            if (action == OysterTapAction.TOUCH_IN) {
                String key = record.journeyChainId().orElseGet(() -> UUID.randomUUID().toString());
                frame = frames.computeIfAbsent(key, ignored -> new FrameBuilder(record, attribution,
                        record.transactionId().filter(cancelledEntries::contains).isPresent()));
                frame.add(record, effectiveChanges.get(record));
                continue;
            }
            FrameBuilder linked = record.journeyChainId().isPresent()
                    ? frames.get(record.journeyChainId().get()) : frame;
            if (linked != null && contributesToRailFrame(action)) {
                linked.add(record, effectiveChanges.get(record));
                frame = linked;
                continue;
            }
            frame = null;
            BackOfficeHistoryItem standalone = standaloneTapItems(record).get(0);
            if (action == OysterTapAction.BUS_TRAM_TOUCH || action == OysterTapAction.INCOMPLETE_EXIT_CHARGE
                    || contributesToRailFrame(action)) {
                TransportMode component = action == OysterTapAction.BUS_TRAM_TOUCH
                        ? (record.deviceClass() == DeviceClass.TRAM_READER ? TransportMode.TRAM : TransportMode.BUS)
                        : TransportMode.RAIL;
                var status = attribution.forRecord(record, component);
                Instant startedAt = status.latest().map(a -> a.journeyStartedAt()).orElse(record.interactionTime());
                Money netChange = effectiveChanges.get(record);
                // A later cancellation has its own credit row. Only the daily total uses the net tram fare.
                String chargeDisplay = component == TransportMode.TRAM
                        ? standalone.chargeDisplay() : PomMoneyFormatter.tableCharge(netChange);
                standalone = withJourney(standalone, startedAt, netChange, chargeDisplay, status,
                        List.of(record.interactionTime()));
            }
            journeys.put(record, standalone);
        }
        frames.values().forEach(value -> journeys.put(value.lastRecord, value.finish()));

        // The stable time sort preserves append order within a tie. Read both the taps and
        // their effects newest first: instructions precede cancellation, then the new fare.
        List<BackOfficeHistoryItem> items = new ArrayList<>();
        for (int i = chronological.size() - 1; i >= 0; i--) {
            FirmwareTapRecord record = chronological.get(i);
            BackOfficeHistoryItem journey = journeys.get(record);
            if (journey != null) {
                items.add(journey);
            }
            items.addAll(reversalBalanceItems(record));
            items.addAll(fulBalanceItems(record));
        }
        return items;
    }

    private static Map<FirmwareTapRecord, Money> effectiveChanges(List<FirmwareTapRecord> chronological) {
        Map<FirmwareTapRecord, Money> changes = new LinkedHashMap<>();
        Map<UUID, List<FirmwareTapRecord>> byTransaction = new LinkedHashMap<>();
        FirmwareTapRecord previousRail = null;
        for (FirmwareTapRecord record : chronological) {
            Money change = Money.ZERO;
            for (BalanceMovement movement : record.balanceMovements()) {
                if (isFulBalanceMovement(movement) || movement.reason().equals("RAIL_ENTRY_REVERSAL")
                        || movement.reason().equals("TRAM_TOUCH_REVERSAL")) {
                    continue;
                }
                if (movement.reason().equals("SAME_STATION_REFUND") && previousRail != null) {
                    changes.merge(previousRail, movement.amount(), Money::plus);
                } else {
                    change = change.plus(movement.amount());
                }
            }
            changes.put(record, change);
            record.reversalDetails().forEach(reversal -> reversal.reversedTransactionId().ifPresent(id -> {
                for (FirmwareTapRecord prior : byTransaction.getOrDefault(id, List.of())) {
                    boolean reversed = reversal.reversalAction() == OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED
                            ? prior.oysterTapAction().filter(OysterTapAction.TOUCH_IN::equals).isPresent()
                            : reversal.reversalAction() == OysterTapAction.PRIOR_TRAM_TAP_REVERSED
                            && prior.oysterTapAction().filter(OysterTapAction.BUS_TRAM_TOUCH::equals).isPresent()
                            && prior.deviceClass() == DeviceClass.TRAM_READER;
                    if (reversed) {
                        changes.put(prior, Money.ZERO);
                    }
                }
            }));
            record.transactionId().ifPresent(id -> byTransaction.computeIfAbsent(id, ignored -> new ArrayList<>()).add(record));
            OysterTapAction action = record.oysterTapAction().orElse(OysterTapAction.REJECTED);
            if (action == OysterTapAction.TOUCH_IN || contributesToRailFrame(action)) {
                previousRail = record;
            }
        }
        return changes;
    }

    private static boolean contributesToRailFrame(OysterTapAction action) {
        return action == OysterTapAction.TOUCH_OUT
                || action == OysterTapAction.SAME_STATION_EXIT
                || action == OysterTapAction.CONTINUATION_EXIT
                || action == OysterTapAction.OSI_REENTRY
                || action == OysterTapAction.ROUTE_TRACE;
    }

    private static boolean suppressed(OysterTapAction action) {
        return action == OysterTapAction.REJECTED || action == OysterTapAction.FUL_ONLY;
    }

    private List<BackOfficeHistoryItem> standaloneTapItems(FirmwareTapRecord record) {
        return List.of(item(
                "tap-" + UUID.randomUUID(),
                record.interactionTime(),
                time(record.interactionTime()),
                tapActionLabel(record),
                PomMoneyFormatter.tableCharge(balanceChange(record)),
                PomMoneyFormatter.balance(record.resultingBalance()),
                List.of()
        ));
    }

    private BackOfficeHistoryItem eventItem(PomHistoryEvent event) {
        BackOfficeHistoryItem item = item(
                "event-" + event.eventId(),
                event.occurredAt(),
                event.eventType() == PomHistoryEventType.RAIL_TOUCH_IN
                        ? time(event.occurredAt()) + " - ????" : time(event.occurredAt()),
                eventAction(event),
                event.charge().map(PomMoneyFormatter::tableCharge).orElse(""),
                PomMoneyFormatter.balance(event.resultingBalance()),
                List.of()
        );
        return switch (event.eventType()) {
            case BUS_OR_TRAM_TOUCH, RAIL_TOUCH_IN, RAIL_TOUCH_OUT, ABNORMAL_TOUCH_OUT ->
                    withJourney(item, event.occurredAt(), event.charge().orElse(Money.ZERO),
                            JourneyFareAssessmentResolver.Attribution.NONE, List.of(event.occurredAt()));
            default -> item;
        };
    }

    private BackOfficeHistoryItem withJourney(BackOfficeHistoryItem item, Instant startedAt, Money change,
            JourneyFareAssessmentResolver.Attribution attribution, List<Instant> interactionTimes) {
        return withJourney(item, startedAt, change, PomMoneyFormatter.tableCharge(change), attribution, interactionTimes);
    }

    private BackOfficeHistoryItem withJourney(BackOfficeHistoryItem item, Instant startedAt, Money netChange,
            String chargeDisplay, JourneyFareAssessmentResolver.Attribution attribution, List<Instant> interactionTimes) {
        LocalDate railwayDate = clock.railwayDate(startedAt);
        return new BackOfficeHistoryItem(item.itemId(), item.occurredAt(), railwayDate, DATE_FORMAT.format(railwayDate),
                item.timeDisplay(), item.action(), chargeDisplay, item.balanceDisplay(),
                item.details(), Optional.of(Money.ZERO.minus(netChange)), attribution.capReducedCharge(),
                attribution.travelcardExtensionCharged(), interactionTimes);
    }

    private BackOfficeHistoryItem item(
            String id,
            Instant occurredAt,
            String timeDisplay,
            String action,
            String chargeDisplay,
            String balanceDisplay,
            List<BackOfficeHistoryDetail> details
    ) {
        LocalDate railwayDate = clock.railwayDate(occurredAt);
        return new BackOfficeHistoryItem(
                id,
                occurredAt,
                railwayDate,
                DATE_FORMAT.format(railwayDate),
                timeDisplay,
                action,
                chargeDisplay,
                balanceDisplay,
                details
        );
    }

    private BackOfficeHistoryDetail detail(FirmwareTapRecord record, LocalDate headingDate) {
        return new BackOfficeHistoryDetail(
                time(record.interactionTime(), headingDate),
                tapActionLabel(record),
                PomMoneyFormatter.tableCharge(balanceChange(record)),
                PomMoneyFormatter.balance(record.resultingBalance())
        );
    }

    private String eventAction(PomHistoryEvent event) {
        return switch (event.eventType()) {
            case POM_TOP_UP -> "Topped up, " + stationName(event.originStationId().orElseThrow(), event.occurredAt());
            case POM_REFUND -> refundLabel(event);
            case BUS_OR_TRAM_TOUCH -> event.actionLabel().orElse("Bus/tram touch");
            case RAIL_TOUCH_IN -> event.originStationId()
                    .map(station -> stationName(station, event.occurredAt()) + " to [No touch-out]")
                    .orElse("[No touch-out]");
            case RAIL_TOUCH_OUT -> event.originStationId().map(station -> stationName(station, event.occurredAt()) + " to ").orElse("[No Touch In] to ")
                    + event.destinationStationId().map(station -> stationName(station, event.occurredAt())).orElse("[No Touch Out]");
            case ABNORMAL_TOUCH_OUT -> "[No Touch In] to "
                    + event.destinationStationId().map(station -> stationName(station, event.occurredAt())).orElse("[No Touch Out]");
            case ROUTE_DEMONSTRATION -> "Touched pink card reader, "
                    + event.originStationId()
                            .or(event::destinationStationId)
                            .map(station -> stationName(station, event.occurredAt()))
                            .orElse(event.routeDemonstrationKind().orElse(""));
        };
    }

    private String refundLabel(PomHistoryEvent event) {
        if (event.actionLabel().filter("Contact Centre Refund"::equals).isPresent()) {
            return event.originStationId().or(event::destinationStationId)
                    .map(station -> "Nautilus helpline refund, " + stationName(station, event.occurredAt()))
                    .orElse("Nautilus helpline refund");
        }
        return event.actionLabel()
                .filter(label -> label.equals("Automated Refund"))
                .orElse("Automated Refund");
    }

    private String tapActionLabel(FirmwareTapRecord record) {
        return switch (record.oysterTapAction().orElse(OysterTapAction.REJECTED)) {
            case TOUCH_IN, OSI_REENTRY -> "Touch in, " + location(record);
            case TOUCH_OUT, SAME_STATION_EXIT, CONTINUATION_EXIT -> "Touch out, " + location(record);
            case ROUTE_TRACE -> "Touched pink card reader, " + location(record);
            case BUS_TRAM_TOUCH -> busOrTramAction(record);
            case INCOMPLETE_EXIT_CHARGE -> "[No Touch In] to " + location(record);
            case GATELINE_RAIL_TOUCH_OUT_AND_TRAM_TOUCH -> busOrTramAction(record);
            case IN_GATELINE_EXIT_ABSORBED -> "Touch out, " + location(record);
            case PRIOR_RAIL_ENTRY_REVERSED, PRIOR_TRAM_TAP_REVERSED -> "Previous touch in cancelled, " + location(record);
            case FUL_ONLY, REJECTED -> "";
        };
    }

    private static Money balanceChange(FirmwareTapRecord record) {
        Money total = Money.ZERO;
        for (BalanceMovement movement : record.balanceMovements()) {
            if (!isFulBalanceMovement(movement) && !movement.reason().equals("RAIL_ENTRY_REVERSAL")
                    && !movement.reason().equals("TRAM_TOUCH_REVERSAL")) {
                total = total.plus(movement.amount());
            }
        }
        return total;
    }

    private List<BackOfficeHistoryItem> fulBalanceItems(FirmwareTapRecord record) {
        Money totalChange = Money.ZERO;
        for (BalanceMovement movement : record.balanceMovements()) {
            totalChange = totalChange.plus(movement.amount());
        }
        Money combinedChange = totalChange;
        Optional<Money> balance = record.resultingBalance().map(value -> value.minus(combinedChange));
        List<BackOfficeHistoryItem> items = new ArrayList<>();
        for (BalanceMovement movement : record.balanceMovements()) {
            balance = balance.map(value -> value.plus(movement.amount()));
            if (isFulBalanceMovement(movement)) {
                items.add(item(
                        "ful-" + UUID.randomUUID(),
                        record.interactionTime(),
                        time(record.interactionTime()),
                        movement.reason().equals("FUL_TOP_UP")
                                ? record.stationId().map(station -> "Topped-up on touch in, "
                                        + stationName(station, record.interactionTime()))
                                        .orElse("Topped-up on touch in")
                                : record.stationId().map(station -> "Nautilus helpline refund, "
                                        + stationName(station, record.interactionTime()))
                                        .orElse("Nautilus helpline refund"),
                        PomMoneyFormatter.tableCharge(movement.amount()),
                        PomMoneyFormatter.balance(balance),
                        List.of()
                ));
            }
        }
        // Compute balances in application order, then show the last credit at this touch first.
        Collections.reverse(items);
        return items;
    }

    private static boolean isFulBalanceMovement(BalanceMovement movement) {
        return movement.reason().equals("FUL_TOP_UP") || movement.reason().equals("FUL_REFUND");
    }

    private List<BackOfficeHistoryItem> reversalBalanceItems(FirmwareTapRecord record) {
        Money combined = record.balanceMovements().stream().map(BalanceMovement::amount).reduce(Money.ZERO, Money::plus);
        Optional<Money> balance = record.resultingBalance().map(value -> value.minus(combined));
        List<BackOfficeHistoryItem> items = new ArrayList<>();
        for (BalanceMovement movement : record.balanceMovements()) {
            balance = balance.map(value -> value.plus(movement.amount()));
            OysterTapAction reversal = switch (movement.reason()) {
                case "RAIL_ENTRY_REVERSAL" -> OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED;
                case "TRAM_TOUCH_REVERSAL" -> OysterTapAction.PRIOR_TRAM_TAP_REVERSED;
                default -> null;
            };
            if (reversal == null) {
                continue;
            }
            items.add(cancellation(record, reversal, movement.amount(), balance));
        }
        // A free touch has a reversal reference but no refund movement. Its cancellation
        // occurs after any collected credits and before the new journey, even on refusal.
        if (items.isEmpty() && !record.reversalDetails().isEmpty()) {
            Optional<Money> unchanged = record.resultingBalance().map(value -> value.minus(balanceChange(record)));
            for (var detail : record.reversalDetails()) {
                if (detail.reversalAction() == OysterTapAction.PRIOR_TRAM_TAP_REVERSED
                        || detail.reversalAction() == OysterTapAction.PRIOR_RAIL_ENTRY_REVERSED) {
                    items.add(cancellation(record, detail.reversalAction(), Money.ZERO, unchanged));
                }
            }
        }
        return items;
    }

    private BackOfficeHistoryItem cancellation(FirmwareTapRecord record, OysterTapAction reversal,
                                               Money amount, Optional<Money> balance) {
        String displayLocation = record.reversalDetails().stream()
                .filter(detail -> detail.reversalAction() == reversal)
                .flatMap(detail -> detail.displayStation().stream()).findFirst()
                .map(station -> record.deviceClass() == DeviceClass.TRAM_READER
                        ? locationResolver.tramStopName(station, record.interactionTime(), displaySurface) + " tram stop"
                        : stationName(station, record.interactionTime()))
                .orElseGet(() -> location(record));
        return item("reversal-" + UUID.randomUUID(), record.interactionTime(), time(record.interactionTime()),
                "Previous touch in cancelled, " + displayLocation,
                PomMoneyFormatter.tableCharge(amount), PomMoneyFormatter.balance(balance), List.of());
    }

    private String busOrTramAction(FirmwareTapRecord record) {
        if (record.deviceClass() == DeviceClass.TRAM_READER) {
            return "Entered " + tramStopName(record) + " tram stop";
        }
        return "Bus journey, route " + record.busJourneyContext()
                .map(BusJourneyContext::routeId)
                .map(routeId -> routeId.value())
                .orElse(record.deviceId().value());
    }

    private String location(FirmwareTapRecord record) {
        if (record.stationId().isPresent()) {
            return stationName(record.stationId().get(), record.interactionTime());
        }
        if (record.busJourneyContext().isPresent()) {
            return "bus " + record.busJourneyContext().get().busId()
                    + " route " + record.busJourneyContext().get().routeId().value();
        }
        if (record.deviceClass() == DeviceClass.TRAM_READER) {
            return "tram reader " + record.deviceId().value();
        }
        if (record.deviceClass() == DeviceClass.BUS_READER) {
            return "bus reader " + record.deviceId().value();
        }
        return record.deviceId().value();
    }

    private String tramStopName(FirmwareTapRecord record) {
        if (record.stationId().isPresent()) {
            return locationResolver.tramStopName(record.stationId().get(), record.interactionTime(), displaySurface);
        }
        return location(record);
    }

    private String stationName(StationId stationId, Instant instant) {
        return locationResolver.stationName(stationId, instant, displaySurface);
    }

    private String time(Instant instant) {
        return time(instant, clock.railwayDate(instant));
    }

    private static String time(Instant instant, LocalDate headingDate) {
        var local = instant.atZone(LONDON);
        String time = TIME_FORMAT.format(local);
        return local.toLocalDate().equals(headingDate) ? time : DATE_FORMAT.format(local) + " " + time;
    }

    private final class FrameBuilder {
        private final Instant startedAt;
        private final String origin;
        private final List<BackOfficeHistoryDetail> details = new ArrayList<>();
        private Money balanceChange = Money.ZERO;
        private Optional<String> destination = Optional.empty();
        private Optional<Money> finalBalance = Optional.empty();
        private FirmwareTapRecord lastRecord;
        private final FirmwareTapRecord firstRecord;
        private final JourneyFareAssessmentResolver attribution;
        private final boolean cancelledEntry;
        private final List<Instant> interactionTimes = new ArrayList<>();

        private FrameBuilder(FirmwareTapRecord touchIn, JourneyFareAssessmentResolver attribution, boolean cancelledEntry) {
            startedAt = touchIn.interactionTime();
            lastRecord = touchIn;
            origin = location(touchIn);
            firstRecord = touchIn;
            this.attribution = attribution;
            this.cancelledEntry = cancelledEntry;
        }

        void add(FirmwareTapRecord record, Money effectiveChange) {
            details.add(detail(record, clock.railwayDate(startedAt)));
            balanceChange = balanceChange.plus(effectiveChange);
            interactionTimes.add(record.interactionTime());
            lastRecord = record;
            finalBalance = record.resultingBalance();
            OysterTapAction action = record.oysterTapAction().orElse(OysterTapAction.REJECTED);
            if (action == OysterTapAction.TOUCH_OUT
                    || action == OysterTapAction.SAME_STATION_EXIT
                    || action == OysterTapAction.CONTINUATION_EXIT
                    || action == OysterTapAction.INCOMPLETE_EXIT_CHARGE) {
                destination = Optional.of(location(record));
            } else if (action == OysterTapAction.OSI_REENTRY) {
                destination = Optional.empty();
            }
        }

        BackOfficeHistoryItem finish() {
            if (cancelledEntry) {
                return item("cancelled-entry-" + UUID.randomUUID(), startedAt, time(startedAt),
                        "Touch in, " + origin, PomMoneyFormatter.tableCharge(balanceChange(firstRecord)),
                        PomMoneyFormatter.balance(firstRecord.resultingBalance()), List.of());
            }
            Instant latestAt = lastRecord.interactionTime();
            String action = origin + " to " + destination.orElse("[No touch-out]");
            LocalDate headingDate = clock.railwayDate(startedAt);
            String timeDisplay = time(startedAt, headingDate);
            if (!latestAt.equals(startedAt)) {
                timeDisplay = timeDisplay + " - " + time(latestAt, headingDate);
            }
            if (destination.isEmpty()) {
                timeDisplay = time(startedAt, headingDate) + " - ????";
            }
            List<BackOfficeHistoryDetail> newestFirst = new ArrayList<>(details);
            Collections.reverse(newestFirst);
            return withJourney(item(
                    "frame-" + UUID.randomUUID(),
                    latestAt,
                    timeDisplay,
                    action,
                    PomMoneyFormatter.tableCharge(balanceChange),
                    PomMoneyFormatter.balance(finalBalance),
                    newestFirst
            ), startedAt, balanceChange, attribution.forRecord(firstRecord, TransportMode.RAIL), interactionTimes);
        }
    }
}
