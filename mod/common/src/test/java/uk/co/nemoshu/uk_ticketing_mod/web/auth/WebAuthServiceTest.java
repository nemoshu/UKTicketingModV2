package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import uk.co.nemoshu.uk_ticketing_mod.web.service.WebAuthService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class WebAuthServiceTest {
    @TempDir
    private Path directory;

    @Test
    void registersAndLogsInCustomer() {
        WebAuthService service = service();
        WebCustomerAccount account = service.registerCustomer("alice", "password123", Instant.parse("2026-06-28T10:00:00Z"));

        assertEquals("alice", account.username());
        assertTrue(service.loginCustomer("alice", "password123").isPresent());
        assertTrue(service.loginCustomer("alice", "wrong-password").isEmpty());
    }

    @Test
    void createsAndLogsInAdmin() {
        WebAuthService service = service();
        WebAdminAccount account = service.createAdmin("admin", "password123", Instant.parse("2026-06-28T10:00:00Z"));

        assertEquals("admin", account.username());
        assertTrue(service.hasAnyAdmin());
        assertTrue(service.loginAdmin("admin", "password123").isPresent());
    }

    @Test
    void rejectsDuplicateUsernames() {
        WebAuthService service = service();

        service.registerCustomer("alice", "password123", Instant.parse("2026-06-28T10:00:00Z"));

        assertThrows(IllegalArgumentException.class,
                () -> service.registerCustomer("alice", "password123", Instant.parse("2026-06-28T10:01:00Z")));
    }

    private WebAuthService service() {
        return new WebAuthService(
                new JsonWebAdminAccountRepository(directory.resolve("admins.json")),
                new JsonWebCustomerAccountRepository(directory.resolve("customers.json")),
                new PasswordHasher()
        );
    }
}
