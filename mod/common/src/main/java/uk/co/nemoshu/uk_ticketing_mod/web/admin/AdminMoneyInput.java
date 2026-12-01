package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import java.math.BigDecimal;

public final class AdminMoneyInput {
    private AdminMoneyInput() {
    }

    public static long parsePence(String pounds) {
        String value = pounds == null ? "" : pounds.trim();
        if (!value.matches("[0-9]+(?:\\.[0-9]{1,2})?")) {
            throw new IllegalArgumentException("Amount must be a non-negative value with at most two decimal places.");
        }
        try {
            return new BigDecimal(value).movePointRight(2).longValueExact();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Amount is too large.", exception);
        }
    }

    public static String formatPence(long pence) {
        if (pence < 0) {
            throw new IllegalArgumentException("Amount pence must not be negative.");
        }
        return BigDecimal.valueOf(pence, 2).setScale(2).toPlainString();
    }
}
