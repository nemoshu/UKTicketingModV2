package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import java.time.Instant;
import java.util.UUID;

public record WebSession(
        String sessionId,
        PrincipalType principalType,
        UUID principalId,
        Instant createdAt,
        Instant lastSeenAt,
        String csrfToken
) {
    public WebSession {
        if (isBlank(sessionId) || principalType == null || principalId == null
                || createdAt == null || lastSeenAt == null || isBlank(csrfToken)) {
            throw new IllegalArgumentException("session required fields must not be null or blank");
        }
    }

    public WebSession seenAt(Instant instant) {
        return new WebSession(sessionId, principalType, principalId, createdAt, instant, csrfToken);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
