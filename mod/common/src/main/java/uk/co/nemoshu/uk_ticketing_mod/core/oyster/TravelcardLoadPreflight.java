package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TravelcardLoadPreflight {
    public void requireContiguousCoverage(
            List<TravelcardEntitlement> loadedTravelcards,
            List<FulInstruction> pendingInstructions,
            TravelcardEntitlement requested
    ) {
        if (requested == null) {
            throw new IllegalArgumentException("Travelcard details are invalid.");
        }
        List<TravelcardEntitlement> projected = new ArrayList<>(
                loadedTravelcards == null ? List.of() : loadedTravelcards
        );
        (pendingInstructions == null ? List.<FulInstruction>of() : pendingInstructions).stream()
                .filter(instruction -> instruction.type() == FulInstructionType.TRAVELCARD_LOAD)
                .map(FulInstruction::travelcard)
                .flatMap(Optional::stream)
                .forEach(projected::add);
        projected.add(requested);

        Optional<ZoneSet> union = Optional.empty();
        for (TravelcardEntitlement travelcard : projected) {
            union = Optional.of(union
                    .map(existing -> existing.union(travelcard.zoneCoverage()))
                    .orElse(travelcard.zoneCoverage()));
        }
        if (union.isPresent() && !union.get().isContiguous()) {
            throw new IllegalArgumentException(
                    "Travelcard zones must remain contiguous with Travelcards already loaded or pending."
            );
        }
    }
}
