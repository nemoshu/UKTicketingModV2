package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftRouteGenerationPolicy(
        String defaultPathStrategy,
        String alternativePathStrategy,
        String reasonablenessStrategy,
        int maxAlternatives,
        double maxWeightRatioToDefault,
        int maxAdditionalTransfers,
        int maxOsiLinks,
        boolean requireObservableEvidenceForAlternativeFare,
        boolean collapseEquivalentFareCandidates
) {
    public AdminFareDataDraftRouteGenerationPolicy {
        if (defaultPathStrategy == null || defaultPathStrategy.isBlank()
                || alternativePathStrategy == null || alternativePathStrategy.isBlank()
                || reasonablenessStrategy == null || reasonablenessStrategy.isBlank()
                || maxAlternatives < 0 || !Double.isFinite(maxWeightRatioToDefault)
                || maxWeightRatioToDefault < 1.0 || maxAdditionalTransfers < 0 || maxOsiLinks < 0) {
            throw new IllegalArgumentException("draft route-generation policy fields must be valid");
        }
    }

    public String maxAlternativesText() {
        return Integer.toString(maxAlternatives);
    }

    public String maxWeightRatioText() {
        return Double.toString(maxWeightRatioToDefault);
    }

    public String maxAdditionalTransfersText() {
        return Integer.toString(maxAdditionalTransfers);
    }

    public String maxOsiLinksText() {
        return Integer.toString(maxOsiLinks);
    }
}
