package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminBundleSectionChange(
        String sectionName,
        int additions,
        int replacements,
        int removals,
        int finalCount,
        java.util.List<String> removalIds
) {
    public AdminBundleSectionChange {
        if (sectionName == null || sectionName.isBlank()) {
            throw new IllegalArgumentException("section name must not be blank");
        }
        if (additions < 0 || replacements < 0 || removals < 0 || finalCount < 0) {
            throw new IllegalArgumentException("section change counts must not be negative");
        }
        removalIds = java.util.List.copyOf(removalIds == null ? java.util.List.of() : removalIds);
    }
}
