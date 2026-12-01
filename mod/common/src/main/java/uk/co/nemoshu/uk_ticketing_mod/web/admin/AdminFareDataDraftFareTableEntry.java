package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

public record AdminFareDataDraftFareTableEntry(
        String rowKey,
        ZoneSet zones,
        String fareScaleId,
        String discount,
        PeakStatus peakStatus,
        Money amount
) {
    public AdminFareDataDraftFareTableEntry {
        if (rowKey == null || rowKey.isBlank()
                || zones == null || zones.isEmpty()
                || fareScaleId == null || fareScaleId.isBlank()
                || discount == null || discount.isBlank()
                || peakStatus == null
                || amount == null || amount.isNegative()) {
            throw new IllegalArgumentException("draft fare table entry fields must be valid");
        }
        rowKey = rowKey.trim();
        fareScaleId = fareScaleId.trim();
        discount = discount.trim();
    }

    public String zonesText() {
        return zones.numbers().stream()
                .map(String::valueOf)
                .reduce((left, right) -> left + ", " + right)
                .orElse("");
    }

    public String amountPenceText() {
        return String.valueOf(amount.pence());
    }
}
