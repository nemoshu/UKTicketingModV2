package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordCredential;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordHasher;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AdminAccountManagementServiceTest {
    private static final Instant NOW = Instant.parse("2026-07-06T10:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void managesAdminAccountLifecycleAndRejectsSelfDisable() throws IOException {
        Fixture fixture = fixture();
        WebAdminAccount current = fixture.service.createAdminAccount("current-admin", "password123", NOW);
        WebAdminAccount operator = fixture.service.createAdminAccount("operator", "password456", NOW.plusSeconds(1));

        List<AdminAccountSummary> accounts = fixture.service.adminAccounts(current.adminId());

        assertEquals(List.of("current-admin", "operator"), accounts.stream().map(AdminAccountSummary::username).toList());
        assertTrue(accounts.get(0).current());
        assertFalse(accounts.get(1).current());

        assertThrows(IllegalArgumentException.class,
                () -> fixture.service.disableAdminAccount(current.adminId().toString(), current.adminId()));

        fixture.service.disableAdminAccount(operator.adminId().toString(), current.adminId());

        assertTrue(fixture.repository.findById(operator.adminId()).orElseThrow().disabled());
        assertTrue(fixture.authService.loginAdmin("operator", "password456").isEmpty());

        fixture.service.enableAdminAccount(operator.adminId().toString());

        assertFalse(fixture.repository.findById(operator.adminId()).orElseThrow().disabled());
        assertTrue(fixture.authService.loginAdmin("operator", "password456").isPresent());

        PasswordCredential oldCredential = fixture.repository.findById(operator.adminId()).orElseThrow().credential();
        fixture.service.resetCredentials(operator.adminId().toString(), "newPassword789");
        PasswordCredential newCredential = fixture.repository.findById(operator.adminId()).orElseThrow().credential();

        assertNotEquals(oldCredential.passwordHash(), newCredential.passwordHash());
        assertTrue(fixture.authService.loginAdmin("operator", "password456").isEmpty());
        assertTrue(fixture.authService.loginAdmin("operator", "newPassword789").isPresent());
        assertFalse(Files.readString(directory.resolve("admins.json")).contains("newPassword789"));
    }

    @Test
    void rejectsDuplicateAndInvalidAdminCreation() {
        Fixture fixture = fixture();
        fixture.service.createAdminAccount("operator", "password456", NOW);

        assertThrows(IllegalArgumentException.class,
                () -> fixture.service.createAdminAccount("operator", "password456", NOW.plusSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> fixture.service.createAdminAccount("bad username", "password456", NOW.plusSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> fixture.service.createAdminAccount("valid-name", "short", NOW.plusSeconds(1)));
    }

    private Fixture fixture() {
        JsonWebAdminAccountRepository repository = new JsonWebAdminAccountRepository(directory.resolve("admins.json"));
        JsonWebCustomerAccountRepository customerRepository = new JsonWebCustomerAccountRepository(directory.resolve("customers.json"));
        PasswordHasher passwordHasher = new PasswordHasher();
        AdminAccountManagementService service = new AdminAccountManagementService(repository, passwordHasher);
        WebAuthService authService = new WebAuthService(repository, customerRepository, passwordHasher);
        return new Fixture(repository, service, authService);
    }

    private record Fixture(
            JsonWebAdminAccountRepository repository,
            AdminAccountManagementService service,
            WebAuthService authService
    ) {
    }
}
