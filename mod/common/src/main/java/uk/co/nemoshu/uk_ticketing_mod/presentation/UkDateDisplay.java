package uk.co.nemoshu.uk_ticketing_mod.presentation;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

public final class UkDateDisplay {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu", Locale.UK);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter
            .ofPattern("dd/MM/uuuu HH:mm:ss z", Locale.UK)
            .withZone(RailwayClock.LONDON);
    private static final DateTimeFormatter CUSTOMER_DATE_TIME = DateTimeFormatter
            .ofPattern("dd/MM/uuuu HH:mm", Locale.UK)
            .withZone(RailwayClock.LONDON);

    private UkDateDisplay() {
    }

    public static String date(LocalDate value) {
        return DATE.format(value);
    }

    public static String dateTime(Instant value) {
        return DATE_TIME.format(value);
    }

    public static String customerDateTime(Instant value) {
        return CUSTOMER_DATE_TIME.format(value);
    }

    public static String isoDateOrOriginal(String value) {
        try {
            return date(LocalDate.parse(value));
        } catch (DateTimeParseException exception) {
            return value;
        }
    }
}
