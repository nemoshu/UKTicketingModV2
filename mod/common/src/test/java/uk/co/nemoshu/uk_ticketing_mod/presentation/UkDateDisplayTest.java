package uk.co.nemoshu.uk_ticketing_mod.presentation;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class UkDateDisplayTest {
    @Test
    void formatsDatesInUkOrderWithoutChangingTypedValues() {
        LocalDate date = LocalDate.of(2026, 10, 19);

        assertEquals("19/10/2026", UkDateDisplay.date(date));
        assertEquals("2026-10-19", date.toString());
        assertEquals("19/10/2026", UkDateDisplay.isoDateOrOriginal("2026-10-19"));
        assertEquals("not-a-date", UkDateDisplay.isoDateOrOriginal("not-a-date"));
    }

    @Test
    void formatsTimestampsInLondonTimeAcrossDst() {
        assertEquals("15/07/2026 11:30",
                UkDateDisplay.customerDateTime(Instant.parse("2026-07-15T10:30:00Z")));
        assertEquals("15/01/2026 10:30",
                UkDateDisplay.customerDateTime(Instant.parse("2026-01-15T10:30:00Z")));
        assertEquals("15/07/2026 11:30:00 BST",
                UkDateDisplay.dateTime(Instant.parse("2026-07-15T10:30:00Z")));
        assertEquals("15/01/2026 10:30:00 GMT",
                UkDateDisplay.dateTime(Instant.parse("2026-01-15T10:30:00Z")));
    }
}
