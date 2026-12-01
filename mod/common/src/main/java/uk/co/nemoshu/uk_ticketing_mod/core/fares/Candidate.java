package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import java.util.Map;

public record Candidate<T>(T value, Map<String, String> qualificationMetadata) {
    public Candidate {
        if (value == null) {
            throw new IllegalArgumentException("candidate value must not be null");
        }
        qualificationMetadata = qualificationMetadata == null ? Map.of() : Map.copyOf(qualificationMetadata);
    }
}
