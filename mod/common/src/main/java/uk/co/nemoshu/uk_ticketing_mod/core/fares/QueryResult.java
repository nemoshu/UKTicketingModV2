package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.util.List;

public record QueryResult<T>(List<Candidate<T>> candidates) {
    public QueryResult {
        candidates = candidates == null ? List.of() : List.copyOf(candidates);
    }
}
