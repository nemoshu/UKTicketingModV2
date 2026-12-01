package uk.co.nemoshu.uk_ticketing_mod.web.admin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class AdminMoneyInputTest {
    @Test
    void parsesAndFormatsExactPenceWithoutFloatingPoint() {
        assertEquals(0, AdminMoneyInput.parsePence("0"));
        assertEquals(120, AdminMoneyInput.parsePence("1.20"));
        assertEquals(123, AdminMoneyInput.parsePence("1.23"));
        assertEquals("1.20", AdminMoneyInput.formatPence(120));
        assertEquals("0.05", AdminMoneyInput.formatPence(5));
    }

    @Test
    void rejectsNegativeFractionalExponentAndOverflowValues() {
        assertThrows(IllegalArgumentException.class, () -> AdminMoneyInput.parsePence("-1.00"));
        assertThrows(IllegalArgumentException.class, () -> AdminMoneyInput.parsePence("1.234"));
        assertThrows(IllegalArgumentException.class, () -> AdminMoneyInput.parsePence("1e2"));
        assertThrows(IllegalArgumentException.class, () -> AdminMoneyInput.parsePence("999999999999999999999.99"));
    }
}
