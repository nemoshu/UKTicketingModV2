package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;

public record AdminFareDataDraftStationCharge(
        String rowKey,
        String stationId,
        String discount,
        PeakStatus peakStatus,
        Money charge,
        Money threshold
) {
    public AdminFareDataDraftStationCharge {
        if (rowKey == null || rowKey.isBlank()
                || stationId == null || stationId.isBlank()
                || discount == null || discount.isBlank()
                || peakStatus == null
                || charge == null || charge.isNegative()
                || threshold == null) {
            throw new IllegalArgumentException("draft station charge fields must be valid");
        }
        rowKey = rowKey.trim();
        stationId = stationId.trim();
        discount = discount.trim();
    }

    public String chargePenceText() {
        return String.valueOf(charge.pence());
    }

    public String thresholdPenceText() {
        return String.valueOf(threshold.pence());
    }
}
