package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;

public record AdminFareDataDraftStationPairFare(
        String rowKey,
        String fareId,
        String originStationId,
        String destinationStationId,
        String discount,
        PeakStatus peakStatus,
        Money amount
) {
    public AdminFareDataDraftStationPairFare {
        if (rowKey == null || rowKey.isBlank()
                || fareId == null || fareId.isBlank()
                || originStationId == null || originStationId.isBlank()
                || destinationStationId == null || destinationStationId.isBlank()
                || discount == null || discount.isBlank()
                || peakStatus == null
                || amount == null || amount.isNegative()) {
            throw new IllegalArgumentException("draft station-pair fare fields must be valid");
        }
        rowKey = rowKey.trim();
        fareId = fareId.trim();
        originStationId = originStationId.trim();
        destinationStationId = destinationStationId.trim();
        discount = discount.trim();
    }

    public String amountPenceText() {
        return String.valueOf(amount.pence());
    }
}
