package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;

import java.time.Instant;
import java.util.UUID;

public record AdminAccountSummary(
        UUID adminId,
        String username,
        boolean disabled,
        Instant createdAt,
        boolean current
) {
    public AdminAccountSummary {
        if (adminId == null || username == null || username.isBlank() || createdAt == null) {
            throw new IllegalArgumentException("admin account summary fields must not be null or blank");
        }
    }

    public static AdminAccountSummary from(WebAdminAccount account, UUID currentAdminId) {
        return new AdminAccountSummary(
                account.adminId(),
                account.username(),
                account.disabled(),
                account.createdAt(),
                account.adminId().equals(currentAdminId)
        );
    }
}
