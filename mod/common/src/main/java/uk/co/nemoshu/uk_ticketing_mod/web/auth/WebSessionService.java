package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

public final class WebSessionService {
    public static final String COOKIE_NAME = "uktm_session";
    private static final Duration SESSION_LIFETIME = Duration.ofHours(12);

    private final JsonWebSessionRepository repository;
    private final SecureRandom secureRandom;

    public WebSessionService(JsonWebSessionRepository repository) {
        this(repository, new SecureRandom());
    }

    WebSessionService(JsonWebSessionRepository repository, SecureRandom secureRandom) {
        this.repository = repository;
        this.secureRandom = secureRandom;
    }

    public WebSession create(PrincipalType principalType, UUID principalId, Instant now) {
        WebSession session = new WebSession(randomToken(), principalType, principalId, now, now, randomToken());
        repository.save(session);
        return session;
    }

    public Optional<WebSession> readValid(String sessionId, Instant now) {
        return repository.find(sessionId)
                .filter(session -> !expired(session, now));
    }

    private static boolean expired(WebSession session, Instant now) {
        return session.lastSeenAt().plus(SESSION_LIFETIME).isBefore(now);
    }

    public synchronized Optional<WebSession> findValid(String sessionId, Instant now) {
        Optional<WebSession> session = repository.find(sessionId);
        if (session.isEmpty()) {
            return Optional.empty();
        }
        if (expired(session.get(), now)) {
            repository.delete(sessionId);
            return Optional.empty();
        }
        WebSession touched = session.get().seenAt(now);
        repository.save(touched);
        return Optional.of(touched);
    }

    // A submission may finish after a concurrent sign-out or a newer request.
    public synchronized void renewIfCurrent(WebSession original, Instant now) {
        if (readValid(original.sessionId(), now).filter(original::equals).isPresent()) {
            repository.save(original.seenAt(now));
        }
    }

    public synchronized void delete(String sessionId) {
        repository.delete(sessionId);
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
