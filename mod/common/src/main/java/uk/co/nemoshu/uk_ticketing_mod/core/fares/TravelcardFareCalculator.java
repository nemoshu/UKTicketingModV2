package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

public final class TravelcardFareCalculator {
    TravelcardApplication applySingleFare(
            FareDataIndex index,
            GeneratedRouteCandidate route,
            FareScaleResolution fareScaleResolution,
            Money throughFare,
            SingleFareQuery query,
            PeakStatus peakStatus
    ) {
        return applySingleFare(index, route.zonesTraversed(), fareScaleResolution, throughFare, query, peakStatus);
    }

    TravelcardApplication applySingleFare(
            FareDataIndex index,
            FareRouteCandidate route,
            FareScaleResolution fareScaleResolution,
            Money throughFare,
            SingleFareQuery query,
            PeakStatus peakStatus
    ) {
        return applySingleFare(index, route.zones(), fareScaleResolution, throughFare, query, peakStatus);
    }

    private TravelcardApplication applySingleFare(
            FareDataIndex index,
            ZoneSet routeZones,
            FareScaleResolution fareScaleResolution,
            Money throughFare,
            SingleFareQuery query,
            PeakStatus peakStatus
    ) {
        ZoneSet coverage = activeCoverage(query.travelcardContext(), query.date());
        if (coverage.isEmpty()) {
            return TravelcardApplication.present(throughFare, "NONE");
        }
        if (coverage.containsAll(routeZones)) {
            return TravelcardApplication.present(Money.ZERO, "WHOLLY_COVERED");
        }

        ZoneSet outsideZones = routeZones.minus(coverage);
        List<ZoneSet> extensionPortions = contiguousRuns(outsideZones);
        if (extensionPortions.isEmpty()) {
            return TravelcardApplication.present(Money.ZERO, "WHOLLY_COVERED");
        }
        if (extensionPortions.size() == 1) {
            Money extensionFare = index.fareTableByKey().get(new FareTableKey(
                    extensionPortions.get(0),
                    fareScaleResolution.fareScale(),
                    query.discountEntitlement(),
                    peakStatus
            ));
            return extensionFare == null ? TravelcardApplication.absent() : TravelcardApplication.present(extensionFare, "ONE_EXTENSION");
        }

        Money sum = Money.ZERO;
        for (ZoneSet extensionPortion : extensionPortions) {
            Money extensionFare = index.fareTableByKey().get(new FareTableKey(
                    extensionPortion,
                    fareScaleResolution.fareScale(),
                    query.discountEntitlement(),
                    peakStatus
            ));
            if (extensionFare == null) {
                return TravelcardApplication.absent();
            }
            sum = sum.plus(extensionFare);
        }
        return TravelcardApplication.present(throughFare.min(sum), "MULTI_EXTENSION_MINIMUM");
    }

    ZoneSet activeCoverage(TravelcardContext context, LocalDate date) {
        ZoneSet result = ZoneSet.empty();
        for (TravelcardEntitlement travelcard : context.travelcards()) {
            if ((date.isEqual(travelcard.validFrom()) || date.isAfter(travelcard.validFrom()))
                    && (date.isEqual(travelcard.validUntil()) || date.isBefore(travelcard.validUntil()))) {
                result = result.union(travelcard.zoneCoverage());
            }
        }
        return result;
    }

    private static List<ZoneSet> contiguousRuns(ZoneSet zones) {
        List<ZoneSet> result = new ArrayList<>();
        TreeSet<Zone> current = new TreeSet<>();
        Zone previous = null;
        for (Zone zone : zones.zones()) {
            if (previous != null && zone.number() != previous.number() + 1) {
                result.add(ZoneSet.fromZones(current));
                current.clear();
            }
            current.add(zone);
            previous = zone;
        }
        if (!current.isEmpty()) {
            result.add(ZoneSet.fromZones(current));
        }
        return result;
    }

    record TravelcardApplication(Optional<Money> fare, String treatment) {
        static TravelcardApplication present(Money fare, String treatment) {
            return new TravelcardApplication(Optional.of(fare), treatment);
        }

        static TravelcardApplication absent() {
            return new TravelcardApplication(Optional.empty(), "MISSING_EXTENSION_FARE");
        }
    }
}
