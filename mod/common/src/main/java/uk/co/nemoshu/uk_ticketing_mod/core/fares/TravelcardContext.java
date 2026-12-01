package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;

import java.util.List;

public record TravelcardContext(List<TravelcardEntitlement> travelcards) {
    public static final TravelcardContext NONE = new TravelcardContext(List.of());

    public TravelcardContext {
        travelcards = travelcards == null ? List.of() : List.copyOf(travelcards);
    }
}
