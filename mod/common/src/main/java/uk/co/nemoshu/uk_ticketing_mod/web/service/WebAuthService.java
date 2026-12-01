package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordHasher;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

public final class WebAuthService {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("[A-Za-z0-9_.-]{3,32}");

    private final JsonWebAdminAccountRepository adminRepository;
    private final JsonWebCustomerAccountRepository customerRepository;
    private final PasswordHasher passwordHasher;

    public WebAuthService(
            JsonWebAdminAccountRepository adminRepository,
            JsonWebCustomerAccountRepository customerRepository,
            PasswordHasher passwordHasher
    ) {
        this.adminRepository = adminRepository;
        this.customerRepository = customerRepository;
        this.passwordHasher = passwordHasher;
    }

    public WebCustomerAccount registerCustomer(String username, String password, Instant now) {
        String normalised = normaliseUsername(username);
        if (customerRepository.findByUsername(normalised).isPresent()) {
            throw new IllegalArgumentException("username is already registered");
        }
        WebCustomerAccount account = new WebCustomerAccount(
                UUID.randomUUID(),
                normalised,
                passwordHasher.hash(password),
                Set.of(),
                false,
                now
        );
        customerRepository.upsert(account);
        return account;
    }

    public WebAdminAccount createAdmin(String username, String password, Instant now) {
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

    public Optional<WebCustomerAccount> loginCustomer(String username, String password) {
        return customerRepository.findByUsername(username)
                .filter(account -> !account.disabled())
                .filter(account -> passwordHasher.verify(password, account.credential()));
    }

    public Optional<WebAdminAccount> loginAdmin(String username, String password) {
        return adminRepository.findByUsername(username)
                .filter(account -> !account.disabled())
                .filter(account -> passwordHasher.verify(password, account.credential()));
    }

    public boolean hasAnyAdmin() {
        return adminRepository.hasAnyAccount();
    }

    public Optional<WebAdminAccount> findAdmin(UUID adminId) {
        return adminRepository.findById(adminId);
    }

    public Optional<WebCustomerAccount> findCustomer(UUID customerId) {
        return customerRepository.findById(customerId);
    }

    private static String normaliseUsername(String username) {
        if (username == null || !USERNAME_PATTERN.matcher(username).matches()) {
            throw new IllegalArgumentException("username must be 3-32 characters using letters, numbers, dot, underscore, or hyphen");
        }
        return username;
    }
}
