package uk.co.nemoshu.uk_ticketing_mod.testing;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class RoundCClockKnotTarget {
    public static String read() {
        return Instant.now() + "|" + LocalDate.now(ZoneId.of("Europe/London")) + "|" + System.currentTimeMillis();
    }
}
