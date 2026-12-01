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
