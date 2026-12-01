package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordHasher;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

public final class AdminAccountManagementService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_.-]{3,32}");

    private final JsonWebAdminAccountRepository adminRepository;
    private final PasswordHasher passwordHasher;

    public AdminAccountManagementService(
            JsonWebAdminAccountRepository adminRepository,
            PasswordHasher passwordHasher
    ) {
        if (adminRepository == null || passwordHasher == null) {
            throw new IllegalArgumentException("admin account service dependencies must not be null");
        }
        this.adminRepository = adminRepository;
        this.passwordHasher = passwordHasher;
    }

    public List<AdminAccountSummary> adminAccounts(UUID currentAdminId) {
        return adminRepository.all().stream()
                .map(account -> AdminAccountSummary.from(account, currentAdminId))
                .toList();
    }

    public AdminAccountSummary account(String adminIdText, UUID currentAdminId) {
        return AdminAccountSummary.from(requireAccount(adminIdText), currentAdminId);
    }

    public WebAdminAccount createAdminAccount(String username, String password, Instant now) {
        String normalised = normaliseUsername(username);
        if (adminRepository.findByUsername(normalised).isPresent()) {
            throw new IllegalArgumentException("admin username is already registered");
        }
        WebAdminAccount account = new WebAdminAccount(
                UUID.randomUUID(),
                normalised,
                passwordHasher.hash(password),
                false,
                now
        );
        adminRepository.upsert(account);
        return account;
    }

    public WebAdminAccount resetCredentials(String adminIdText, String password) {
        WebAdminAccount account = requireAccount(adminIdText);
        WebAdminAccount updated = new WebAdminAccount(
                account.adminId(),
                account.username(),
                passwordHasher.hash(password),
                account.disabled(),
                account.createdAt()
        );
        adminRepository.upsert(updated);
        return updated;
    }

    public WebAdminAccount disableAdminAccount(String adminIdText, UUID currentAdminId) {
        WebAdminAccount account = requireAccount(adminIdText);
        if (account.adminId().equals(currentAdminId)) {
            throw new IllegalArgumentException("the currently authenticated administrator account cannot be disabled");
        }
        WebAdminAccount updated = withDisabled(account, true);
        adminRepository.upsert(updated);
        return updated;
    }

    public WebAdminAccount enableAdminAccount(String adminIdText) {
        WebAdminAccount updated = withDisabled(requireAccount(adminIdText), false);
        adminRepository.upsert(updated);
        return updated;
    }

    private WebAdminAccount requireAccount(String adminIdText) {
        UUID adminId = parseAdminId(adminIdText);
        return adminRepository.findById(adminId)
                .orElseThrow(() -> new IllegalArgumentException("administrator account is not recognised"));
    }

    private static WebAdminAccount withDisabled(WebAdminAccount account, boolean disabled) {
        return new WebAdminAccount(
                account.adminId(),
                account.username(),
                account.credential(),
                disabled,
                account.createdAt()
        );
    }

    private static UUID parseAdminId(String adminIdText) {
        if (adminIdText == null || adminIdText.isBlank()) {
            throw new IllegalArgumentException("administrator account id must not be blank");
        }
        try {
            return UUID.fromString(adminIdText);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("administrator account id is not valid", exception);
        }
    }

    private static String normaliseUsername(String username) {
        if (username == null || !USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("username must be 3-32 characters using letters, numbers, dot, underscore, or hyphen");
        }
        return username;
    }
}
