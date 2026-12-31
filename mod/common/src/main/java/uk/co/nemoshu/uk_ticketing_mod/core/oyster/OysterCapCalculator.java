package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.CapLevelQuery;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.CapRuleIdentifiers;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class OysterCapCalculator {
    public static final CapIdentity BUS_TRAM_DAILY = new CapIdentity("bus_tram_daily");
    public static final CapIdentity ALL_DAY = new CapIdentity("all_day");
    public static final CapIdentity OFF_PEAK = new CapIdentity("off_peak");
    public static final CapIdentity WEEKLY = new CapIdentity("weekly");
    public static final List<CapIdentity> PUBLIC_CAP_IDENTITIES = List.of(ALL_DAY, OFF_PEAK, WEEKLY, BUS_TRAM_DAILY);

    private final RailwayClock clock;

    public OysterCapCalculator() {
        this(new RailwayClock());
    }

    OysterCapCalculator(RailwayClock clock) {
        this.clock = clock;
    }

    /** Called at settlement; the original start anchors cap keys, tariff date and applicability. */
    public CapApplication apply(
            FareFinderCore fareFinder,
            OysterCardState cardState,
            Instant journeyStartedAt,
            DiscountEntitlement discountEntitlement,
            TransportMode mode,
            PeakStatus peakStatus,
            Optional<StationId> originStation,
            Money priorCommittedFare,
            Money uncappedTotalFare,
            Optional<Zone> railMaximumZone
    ) {
        LocalDate capDate = clock.railwayDate(journeyStartedAt);
        Map<CapIdentity, CapLedger> ledgers = new LinkedHashMap<>();
        for (CapLedger ledger : cardState.capLedgers()) {
            ledgers.put(ledger.capIdentity(), resetIfNeeded(ledger, journeyStartedAt));
        }

        List<CapIdentity> relevantCaps = relevantCaps(mode);
        Money incrementalCharge = uncappedTotalFare.minus(priorCommittedFare).max(Money.ZERO);
        Map<CapIdentity, CapLedger> contributingLedgers = new LinkedHashMap<>();
        for (CapIdentity capIdentity : relevantCaps) {
            CapLedger ledger = ledgers.getOrDefault(capIdentity, emptyLedger(capIdentity, journeyStartedAt));
            if (mode == TransportMode.RAIL && railMaximumZone.isPresent() && isZonal(capIdentity)) {
                ledger = withRunningMaximumZone(ledger, railMaximumZone.get());
            }

            Optional<Candidate<Money>> capLevel = capLevel(
                    fareFinder,
                    ledger,
                    journeyStartedAt,
                    capDate,
                    discountEntitlement,
                    mode,
                    peakStatus,
                    originStation
            );
            if (capLevel.isEmpty()) {
                if ((mode == TransportMode.BUS || mode == TransportMode.TRAM)
                        && isZonal(capIdentity)
                        && ledger.runningMaximumZone().isEmpty()) {
                    contributingLedgers.put(capIdentity, ledger);
                }
                continue;
            }
            contributingLedgers.put(capIdentity, ledger);
            Money headroom = capLevel.get().value().minus(ledger.spentTotal()).max(Money.ZERO);
            if (headroom.compareTo(incrementalCharge) < 0) {
                incrementalCharge = headroom;
            }
        }

        for (Map.Entry<CapIdentity, CapLedger> entry : contributingLedgers.entrySet()) {
            CapLedger ledger = entry.getValue();
            ledgers.put(entry.getKey(), new CapLedger(
                    ledger.capIdentity(),
                    ledger.windowStart(),
                    ledger.spentTotal().plus(incrementalCharge),
                    ledger.runningMaximumZone()
            ));
        }

        return new CapApplication(priorCommittedFare.plus(incrementalCharge), incrementalCharge, List.copyOf(ledgers.values()));
    }

    private Optional<Candidate<Money>> capLevel(
            FareFinderCore fareFinder,
            CapLedger ledger,
            Instant journeyStartedAt,
            LocalDate capDate,
            DiscountEntitlement discountEntitlement,
            TransportMode mode,
            PeakStatus peakStatus,
            Optional<StationId> originStation
    ) {
        Optional<ZoneConfiguration> zoneConfiguration = Optional.empty();
        if (isZonal(ledger.capIdentity())) {
            if (ledger.runningMaximumZone().isEmpty()) {
                return Optional.empty();
            }
            zoneConfiguration = Optional.of(new ZoneConfiguration(zonesOneTo(ledger.runningMaximumZone().get())));
        }

        return fareFinder.queryCapLevel(new CapLevelQuery(
                        ledger.capIdentity(),
                        zoneConfiguration,
                        capDate,
                        discountEntitlement
                ))
                .candidates()
                .stream()
                .filter(candidate -> capCandidateApplies(candidate, journeyStartedAt, mode, peakStatus, originStation))
                .findFirst();
    }

    private boolean capCandidateApplies(
            Candidate<Money> candidate,
            Instant journeyStartedAt,
            TransportMode mode,
            PeakStatus peakStatus,
            Optional<StationId> originStation
    ) {
        // Oyster Cards Order art 14(1), (1A) and (10) reserve these qualifications for rail.
        if (mode == TransportMode.BUS || mode == TransportMode.TRAM) {
            return true;
        }
        String rules = candidate.qualificationMetadata().get("applicabilityRules");
        if (rules == null || rules.isBlank()) {
            return candidate.qualificationMetadata()
                    .getOrDefault("eligibleJourneys", "")
                    .contains(mode.name() + ":");
        }

        boolean escaped = CapRuleIdentifiers.ENCODING.equals(
                candidate.qualificationMetadata().get(CapRuleIdentifiers.ENCODING_KEY));
        LocalTime startRailwayTime = journeyStartedAt.atZone(RailwayClock.LONDON).toLocalTime();
        for (String encodedRule : rules.split(";")) {
            String[] parts = encodedRule.split("\\|", -1);
            if (parts.length != 6) {
                continue;
            }
            if (!containsToken(parts[4], mode.name())) {
                continue;
            }
            if (!containsToken(parts[3], "ANY") && !containsToken(parts[3], peakStatus.name())) {
                continue;
            }
            if (!originMatches(parts[5], originStation, escaped)) {
                continue;
            }
            if (withinRailwayWindow(startRailwayTime, LocalTime.parse(parts[1]), LocalTime.parse(parts[2]))) {
                return true;
            }
        }
        return false;
    }

    private static boolean withinRailwayWindow(LocalTime time, LocalTime start, LocalTime end) {
        if (start.equals(end)) {
            return true;
        }
        if (end.isAfter(start)) {
            return !time.isBefore(start) && time.isBefore(end);
        }
        return !time.isBefore(start) || time.isBefore(end);
    }

    private static boolean originMatches(String encodedOrigins, Optional<StationId> originStation, boolean escaped) {
        if (encodedOrigins.equals("*")) {
            return true;
        }
        if (originStation.isEmpty()) {
            return false;
        }
        String origin = originStation.get().value();
        if (escaped) {
            return List.of(encodedOrigins.split(",", -1)).contains(CapRuleIdentifiers.encode(origin));
        }
        return containsToken(encodedOrigins, origin);
    }

    private static boolean containsToken(String encodedValues, String expected) {
        for (String token : encodedValues.split(",")) {
            if (token.trim().equals(expected)) {
                return true;
            }
        }
        return false;
    }

    private CapLedger resetIfNeeded(CapLedger ledger, Instant journeyStartedAt) {
        LocalDate windowStart = windowStart(ledger.capIdentity(), journeyStartedAt);
        if (ledger.windowStart().equals(windowStart)) {
            return ledger;
        }
        return new CapLedger(ledger.capIdentity(), windowStart, Money.ZERO, Optional.empty());
    }

    private CapLedger emptyLedger(CapIdentity capIdentity, Instant journeyStartedAt) {
        return new CapLedger(capIdentity, windowStart(capIdentity, journeyStartedAt), Money.ZERO, Optional.empty());
    }

    private LocalDate windowStart(CapIdentity capIdentity, Instant journeyStartedAt) {
        if (WEEKLY.equals(capIdentity)) {
            return clock.railwayWeekStart(journeyStartedAt);
        }
        return clock.railwayDate(journeyStartedAt);
    }

    private static CapLedger withRunningMaximumZone(CapLedger ledger, Zone zone) {
        Zone maximum = ledger.runningMaximumZone()
                .map(existing -> existing.compareTo(zone) >= 0 ? existing : zone)
                .orElse(zone);
        return new CapLedger(ledger.capIdentity(), ledger.windowStart(), ledger.spentTotal(), Optional.of(maximum));
    }

    private static List<CapIdentity> relevantCaps(TransportMode mode) {
        if (mode == TransportMode.BUS || mode == TransportMode.TRAM) {
            return List.of(BUS_TRAM_DAILY, ALL_DAY, OFF_PEAK, WEEKLY);
        }
        return List.of(ALL_DAY, OFF_PEAK, WEEKLY);
    }

    private static boolean isZonal(CapIdentity capIdentity) {
        return !BUS_TRAM_DAILY.equals(capIdentity);
    }

    private static ZoneSet zonesOneTo(Zone maximumZone) {
        List<Zone> zones = new ArrayList<>();
        for (int zone = 1; zone <= maximumZone.number(); zone++) {
            zones.add(new Zone(zone));
        }
        return ZoneSet.fromZones(zones);
    }
}

record CapApplication(Money farePaidToDate, Money incrementalCharge, List<CapLedger> capLedgers) {
    CapApplication {
        if (farePaidToDate == null || incrementalCharge == null) {
            throw new IllegalArgumentException("cap application charges must not be null");
        }
        capLedgers = capLedgers == null ? List.of() : List.copyOf(capLedgers);
    }
}
