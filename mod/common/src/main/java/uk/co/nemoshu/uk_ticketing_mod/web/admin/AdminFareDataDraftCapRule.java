package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.util.List;
import java.util.Optional;

public record AdminFareDataDraftCapRule(
        String identityId, String accountingWindow, boolean zonal, String ruleId,
        Optional<String> overrideDate, String overrideReason,
        List<String> eligibleJourneys, List<String> calendarSelectors,
        String startRailwayTime, String endRailwayTime, List<String> farePeakStatuses,
        List<String> originStationIds, List<String> originStationGroupIds, String reason
) {
    public AdminFareDataDraftCapRule {
        overrideDate = overrideDate == null ? Optional.empty() : overrideDate;
        eligibleJourneys = eligibleJourneys == null ? List.of() : List.copyOf(eligibleJourneys);
        calendarSelectors = calendarSelectors == null ? List.of() : List.copyOf(calendarSelectors);
        farePeakStatuses = farePeakStatuses == null ? List.of() : List.copyOf(farePeakStatuses);
        originStationIds = originStationIds == null ? List.of() : List.copyOf(originStationIds);
        originStationGroupIds = originStationGroupIds == null ? List.of() : List.copyOf(originStationGroupIds);
    }

    public String rowKey() {
        return identityId.length() + ":" + identityId + overrideDate.orElse("") + "|" + ruleId;
    }
}
