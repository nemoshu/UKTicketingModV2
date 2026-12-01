package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftCapIdentityOption(String capIdentityId, boolean zonal) {
    public AdminFareDataDraftCapIdentityOption {
        if (capIdentityId == null || capIdentityId.isBlank()) {
            throw new IllegalArgumentException("cap identity id must not be blank");
        }
        capIdentityId = capIdentityId.trim();
    }
}
