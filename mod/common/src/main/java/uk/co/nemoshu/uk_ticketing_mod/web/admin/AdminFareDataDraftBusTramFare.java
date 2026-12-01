package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;

public record AdminFareDataDraftBusTramFare(
        String rowKey,
        TransportMode mode,
        String discount,
        Money amount
) {
    public AdminFareDataDraftBusTramFare {
        if (rowKey == null || rowKey.isBlank()
                || (mode != TransportMode.BUS && mode != TransportMode.TRAM)
                || discount == null || discount.isBlank()
                || amount == null || amount.isNegative()) {
            throw new IllegalArgumentException("draft bus/tram fare fields must be valid");
        }
        rowKey = rowKey.trim();
        discount = discount.trim();
    }

    public String amountPenceText() {
        return String.valueOf(amount.pence());
    }
}
