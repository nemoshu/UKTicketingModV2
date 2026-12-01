package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

public record PomHistoryRow(
        String date,
        String time,
        String action,
        String chargeDisplay,
        String balanceDisplay,
        boolean capReducedCharge,
        boolean incomplete
) {
    public PomHistoryRow(String date, String time, String action, String chargeDisplay, String balanceDisplay, boolean capReducedCharge) {
        this(date, time, action, chargeDisplay, balanceDisplay, capReducedCharge, false);
    }

    public PomHistoryRow(String date, String time, String action, String chargeDisplay, String balanceDisplay) {
        this(date, time, action, chargeDisplay, balanceDisplay, false);
    }

    public PomHistoryRow {
        date = date == null ? "" : date;
        time = time == null ? "" : time;
        action = action == null ? "" : action;
        chargeDisplay = chargeDisplay == null ? "" : chargeDisplay;
        balanceDisplay = balanceDisplay == null ? "" : balanceDisplay;
    }
}
