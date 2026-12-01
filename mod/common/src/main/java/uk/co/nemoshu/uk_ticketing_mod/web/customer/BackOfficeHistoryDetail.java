package uk.co.nemoshu.uk_ticketing_mod.web.customer;

public record BackOfficeHistoryDetail(
        String timeDisplay,
        String action,
        String chargeDisplay,
        String balanceDisplay
) {
    public BackOfficeHistoryDetail {
        timeDisplay = timeDisplay == null ? "" : timeDisplay;
        action = action == null ? "" : action;
        chargeDisplay = chargeDisplay == null ? "" : chargeDisplay;
        balanceDisplay = balanceDisplay == null ? "" : balanceDisplay;
    }
}
