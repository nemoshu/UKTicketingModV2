package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminConfigurationBundleImportPreview(
        String token,
        List<AdminBundleSectionChange> changes
) {
    public AdminConfigurationBundleImportPreview {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("bundle import token must not be blank");
        }
        changes = List.copyOf(changes == null ? List.of() : changes);
    }
}
