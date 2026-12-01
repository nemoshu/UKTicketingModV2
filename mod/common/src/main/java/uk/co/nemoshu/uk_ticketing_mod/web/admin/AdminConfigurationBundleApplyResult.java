package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;

public record AdminConfigurationBundleApplyResult(
        List<AdminBundleSectionChange> changes
) {
    public AdminConfigurationBundleApplyResult {
        changes = List.copyOf(changes == null ? List.of() : changes);
    }
}
