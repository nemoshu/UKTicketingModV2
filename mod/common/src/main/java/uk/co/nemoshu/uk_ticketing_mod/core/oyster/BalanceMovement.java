package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;

public record BalanceMovement(Money amount, String reason) {
    public BalanceMovement {
        if (amount == null || reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("balance movement fields must not be null or blank");
        }
    }
}
