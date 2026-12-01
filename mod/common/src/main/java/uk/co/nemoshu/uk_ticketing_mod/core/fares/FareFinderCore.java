package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;

public interface FareFinderCore {
    default Optional<ZoneSet> stationZones(StationId stationId, LocalDate date) {
        return Optional.empty();
    }

    QueryResult<SingleFareValue> querySingleFare(SingleFareQuery query);

    QueryResult<Money> queryMinimumSingleFare(MinimumSingleFareQuery query);

    QueryResult<MaximumJourneyTimeValue> queryMaximumJourneyTime(MaximumJourneyTimeQuery query);

    QueryResult<Duration> queryOsiLink(OsiLinkQuery query);

    QueryResult<StationChargeValue> queryEntryValues(EntryChargeQuery query);

    QueryResult<StationChargeValue> queryNoEntryExitValues(NoEntryExitChargeQuery query);

    QueryResult<Money> queryCapLevel(CapLevelQuery query);

    QueryResult<BusTramFare> queryBusTramFlatFare(BusTramFareQuery query);
}
