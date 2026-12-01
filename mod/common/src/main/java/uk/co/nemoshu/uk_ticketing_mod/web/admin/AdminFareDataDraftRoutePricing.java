package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;

import java.util.Optional;
import java.util.stream.Collectors;

public record AdminFareDataDraftRoutePricing(
        String rowKey,
        String candidateId,
        String discount,
        PeakStatus peakStatus,
        String pricingType,
        String fareScaleId,
        ZoneSet zones,
        Optional<Money> amount,
        String fareSource
) {
    public AdminFareDataDraftRoutePricing {
        if (rowKey == null || rowKey.isBlank()
                || candidateId == null || candidateId.isBlank()
                || discount == null || discount.isBlank()
                || peakStatus == null
                || !java.util.List.of("FARE_TABLE_REFERENCE", "FIXED_AMOUNT_OVERRIDE").contains(pricingType)) {
            throw new IllegalArgumentException("draft route pricing fields must be valid");
        }
        rowKey = rowKey.trim();
        candidateId = candidateId.trim();
        discount = discount.trim();
        fareScaleId = fareScaleId == null ? "" : fareScaleId.trim();
        zones = zones == null ? ZoneSet.empty() : zones;
        amount = amount == null ? Optional.empty() : amount;
        fareSource = fareSource == null ? "" : fareSource.trim();
        if ("FARE_TABLE_REFERENCE".equals(pricingType) && (fareScaleId.isBlank() || zones.isEmpty())) {
            throw new IllegalArgumentException("fare-table route pricing requires a fare scale and zones");
        }
        if ("FIXED_AMOUNT_OVERRIDE".equals(pricingType)
                && (amount.isEmpty() || amount.orElseThrow().isNegative())) {
            throw new IllegalArgumentException("fixed route pricing requires a non-negative amount");
        }
    }

    public String zonesText() {
        return zones.numbers().stream().map(String::valueOf).collect(Collectors.joining(", "));
    }

    public String amountPenceText() {
        return amount.map(value -> String.valueOf(value.pence())).orElse("");
    }
}
