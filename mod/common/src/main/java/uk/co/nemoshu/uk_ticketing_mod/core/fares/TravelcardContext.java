package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public record TravelcardContext(List<TravelcardEntitlement> travelcards, Optional<Instant> journeyStartTime) {
    public static final TravelcardContext NONE = new TravelcardContext(List.of());

    public TravelcardContext(List<TravelcardEntitlement> travelcards) {
        this(travelcards, Optional.empty());
    }

    public TravelcardContext {
        travelcards = travelcards == null ? List.of() : List.copyOf(travelcards);
        journeyStartTime = journeyStartTime == null ? Optional.empty() : journeyStartTime;
    }

    public List<TravelcardEntitlement> activeOn(LocalDate date) {
        // Date-only fare estimates represent a journey on the selected calendar date.
        Instant at = journeyStartTime.orElseGet(() -> date.atTime(LocalTime.NOON).atZone(RailwayClock.LONDON).toInstant());
        return travelcards.stream().filter(travelcard -> travelcard.isValidAt(at)).toList();
    }
}
