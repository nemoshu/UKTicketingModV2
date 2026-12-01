package uk.co.nemoshu.uk_ticketing_mod.core.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoneyTest {
    @Test
    void addsAndSubtractsInPence() {
        Money fivePounds = Money.ofPence(500);
        Money onePound = Money.ofPence(100);

        assertEquals(Money.ofPence(600), fivePounds.plus(onePound));
        assertEquals(Money.ofPence(400), fivePounds.minus(onePound));
    }

    @Test
    void comparesAndDetectsNegativeValues() {
        Money debit = Money.ofPence(-20);
        Money credit = Money.ofPence(10);

        assertTrue(debit.isNegative());
        assertEquals(debit, debit.min(credit));
        assertEquals(credit, debit.max(credit));
    }
}
