package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftFareScale(
        String fareScaleId,
        String displayName,
        String family
) {
    public AdminFareDataDraftFareScale {
        if (fareScaleId == null || fareScaleId.isBlank()
                || displayName == null || displayName.isBlank()
                || family == null || family.isBlank()) {
            throw new IllegalArgumentException("draft fare scale fields must not be null or blank");
        }
        fareScaleId = fareScaleId.trim();
        displayName = displayName.trim();
        family = family.trim();
    }
}
