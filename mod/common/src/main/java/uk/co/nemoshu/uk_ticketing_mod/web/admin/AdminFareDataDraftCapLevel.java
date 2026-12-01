package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.stream.Collectors;

public record AdminFareDataDraftCapLevel(
        String rowKey,
        String capIdentityId,
        ZoneSet zones,
        String discount,
        Money amount
) {
    public AdminFareDataDraftCapLevel {
        if (rowKey == null || rowKey.isBlank() || capIdentityId == null || capIdentityId.isBlank()
                || zones == null || discount == null || discount.isBlank() || amount == null || amount.isNegative()) {
            throw new IllegalArgumentException("draft cap-level fields must be valid");
        }
        capIdentityId = capIdentityId.trim();
        discount = discount.trim();
    }

    public String zonesText() {
        return zones.numbers().stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public String amountPenceText() {
        return Long.toString(amount.pence());
    }
}
