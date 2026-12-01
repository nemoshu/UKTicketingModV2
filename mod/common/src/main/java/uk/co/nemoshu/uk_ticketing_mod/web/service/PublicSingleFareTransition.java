package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;

import java.time.LocalDate;

public record PublicSingleFareTransition(
        PublicSingleFareTransitionKind kind,
        LocalDate transitionDate,
        SingleFareValue value
) {
    public PublicSingleFareTransition {
        if (kind == null || transitionDate == null || value == null) {
            throw new IllegalArgumentException("single fare transition fields must not be null");
        }
    }
}
