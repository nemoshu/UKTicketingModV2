package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebSessionServiceTest {
    @TempDir
    private Path directory;

    @Test
    void deferredActivityChecksExpiryAndCannotRestoreAnOlderOrDeletedSession() {
        WebSessionService service = new WebSessionService(new JsonWebSessionRepository(directory));
        Instant now = Instant.parse("2026-12-31T00:00:00Z");
        WebSession original = service.create(PrincipalType.ADMIN, UUID.randomUUID(), now);
        String id = original.sessionId();
        assertEquals(original, service.readValid(id, now.plusSeconds(43200)).orElseThrow());
        assertTrue(service.readValid(id, now.plusSeconds(43201)).isEmpty());
        service.renewIfCurrent(original, now.plusSeconds(60));
        service.renewIfCurrent(original, now.plusSeconds(30));
        WebSession current = service.readValid(id, now.plusSeconds(90)).orElseThrow();
        assertEquals(now.plusSeconds(60), current.lastSeenAt());
        service.delete(id);
        service.renewIfCurrent(current, now.plusSeconds(100));
        assertTrue(service.readValid(id, now.plusSeconds(101)).isEmpty());
    }

    @Test
    void createsFindsTouchesAndDeletesSession() {
        WebSessionService service = new WebSessionService(new JsonWebSessionRepository(directory));
        UUID principalId = UUID.randomUUID();
        Instant now = Instant.parse("2026-06-28T10:00:00Z");

        WebSession session = service.create(PrincipalType.ADMIN, principalId, now);
        Optional<WebSession> found = service.findValid(session.sessionId(), now.plusSeconds(60));

        assertTrue(found.isPresent());
        assertEquals(principalId, found.get().principalId());
        assertEquals(now.plusSeconds(60), found.get().lastSeenAt());

        service.delete(session.sessionId());

        assertTrue(service.findValid(session.sessionId(), now.plusSeconds(120)).isEmpty());
    }

    @Test
    void expiresOldSession() {
        WebSessionService service = new WebSessionService(new JsonWebSessionRepository(directory));
        WebSession session = service.create(PrincipalType.CUSTOMER, UUID.randomUUID(), Instant.parse("2026-06-28T10:00:00Z"));

        assertTrue(service.findValid(session.sessionId(), Instant.parse("2026-06-29T00:00:01Z")).isEmpty());
    }
}
