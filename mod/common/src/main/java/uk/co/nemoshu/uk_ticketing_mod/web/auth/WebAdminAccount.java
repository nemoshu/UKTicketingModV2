package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import java.time.Instant;
import java.util.UUID;

public record WebAdminAccount(
        UUID adminId,
        String username,
        PasswordCredential credential,
        boolean disabled,
        Instant createdAt
) {
    public WebAdminAccount {
        if (adminId == null || username == null || username.isBlank() || credential == null || createdAt == null) {
            throw new IllegalArgumentException("admin account required fields must not be null or blank");
        }
    }
}
