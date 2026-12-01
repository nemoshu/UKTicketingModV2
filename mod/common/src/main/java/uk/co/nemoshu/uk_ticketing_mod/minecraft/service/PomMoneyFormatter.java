package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;

import java.util.Optional;

public final class PomMoneyFormatter {
    private PomMoneyFormatter() {
    }

    public static String pounds(Money money) {
        if (money == null) {
            return "";
        }
        return (money.isNegative() ? "-" : "") + "£" + poundsAndPence(Math.abs(money.pence()));
    }

    public static String balance(Optional<Money> money) {
        return money.map(PomMoneyFormatter::pounds).orElse("");
    }

    public static String tableCharge(Money movement) {
        if (movement == null) {
            return "";
        }
        if (movement.pence() > 0) {
            return "+" + pounds(movement);
        }
        return "£" + poundsAndPence(Math.abs(movement.pence()));
    }

    public static Money parseDecimalPounds(String text) {
        if (text == null) {
            throw new IllegalArgumentException("Amount is required.");
        }
        String normalised = text.trim();
        if (normalised.startsWith("£")) {
            normalised = normalised.substring(1).trim();
        }
        if (!normalised.matches("\\d+(\\.\\d{1,2})?")) {
            throw new IllegalArgumentException("Amount must use pounds, for example £2.50.");
        }
        String[] parts = normalised.split("\\.", -1);
        long pounds = Long.parseLong(parts[0]);
        long pence = parts.length == 2 ? Long.parseLong((parts[1] + "00").substring(0, 2)) : 0;
        long total = Math.addExact(Math.multiplyExact(pounds, 100), pence);
        if (total <= 0) {
            throw new IllegalArgumentException("Amount must be positive.");
        }
        return Money.ofPence(total);
    }

    private static String poundsAndPence(long absolutePence) {
        return absolutePence / 100 + "." + String.format("%02d", absolutePence % 100);
    }
}
