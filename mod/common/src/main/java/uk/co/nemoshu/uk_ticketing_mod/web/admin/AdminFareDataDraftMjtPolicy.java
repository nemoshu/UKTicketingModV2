package uk.co.nemoshu.uk_ticketing_mod.web.admin;

public record AdminFareDataDraftMjtPolicy(
        String profile,
        long baseChunkSeconds,
        long weekdayDaytimeBaseExtraSeconds,
        double weekdayEveningSaturdayMultiplier,
        double sundayPublicHolidayMultiplier,
        long roundUpToSeconds,
        int dualZonedStationExtraChunks,
        boolean useHighestReasonableRouteChunkCount,
        boolean zonesOneToNineUseZonalChunks,
        String beyondZoneNineStrategy,
        long minimumAllowanceSeconds
) {
    public String baseChunkSecondsText() { return String.valueOf(baseChunkSeconds); }
    public String weekdayDaytimeBaseExtraSecondsText() { return String.valueOf(weekdayDaytimeBaseExtraSeconds); }
    public String weekdayEveningSaturdayMultiplierText() { return String.valueOf(weekdayEveningSaturdayMultiplier); }
    public String sundayPublicHolidayMultiplierText() { return String.valueOf(sundayPublicHolidayMultiplier); }
    public String roundUpToSecondsText() { return String.valueOf(roundUpToSeconds); }
    public String dualZonedStationExtraChunksText() { return String.valueOf(dualZonedStationExtraChunks); }
    public String minimumAllowanceSecondsText() { return String.valueOf(minimumAllowanceSeconds); }
}
