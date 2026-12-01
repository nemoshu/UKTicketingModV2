package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BackOfficeHistoryViewTest {
    @Test
    void selectedIntervalKeepsFullJourneyAndWholeOriginalDayTotal() {
        Instant entry = Instant.parse("2026-06-17T03:25:00Z");
        Instant exit = Instant.parse("2026-06-17T03:40:00Z");
        LocalDate originDay = LocalDate.of(2026, 6, 16);
        BackOfficeHistoryItem crossing = journey("crossing", originDay, List.of(entry, exit), 220);
        BackOfficeHistoryItem sameDayEarlier = journey("earlier", originDay, List.of(entry.minusSeconds(3600)), 175);
        BackOfficeHistoryPeriod range = new BackOfficeHistoryPeriod("test", "Test",
                Instant.parse("2026-06-17T03:30:00Z"), Instant.parse("2026-06-18T03:30:00Z"));
        var view = BackOfficeHistoryView.fromCompleteHistory(List.of(range), range, List.of(crossing, sameDayEarlier));
        assertEquals(List.of(crossing), view.items());
        assertEquals(Money.ofPence(395), view.dailyTotals().get(originDay));
    }

    @Test
    void nonJourneyDayHasNoTotalButFreeJourneyDayHasZero() {
        Instant time = Instant.parse("2026-06-17T09:00:00Z");
        LocalDate day = LocalDate.of(2026, 6, 17);
        BackOfficeHistoryPeriod range = new BackOfficeHistoryPeriod("test", "Test", time.minusSeconds(1), time.plusSeconds(1));
        BackOfficeHistoryItem credit = new BackOfficeHistoryItem("credit", time, day, "17 June", "10:00", "Top up",
                "display is not parsed", "", List.of());
        assertTrue(new BackOfficeHistoryView(List.of(range), range, List.of(credit)).dailyTotals().isEmpty());
        var view = new BackOfficeHistoryView(List.of(range), range, List.of(credit, journey("free", day, List.of(time), 0)));
        assertEquals(Money.ZERO, view.dailyTotals().get(day));
    }

    private static BackOfficeHistoryItem journey(String id, LocalDate day, List<Instant> interactions, long charge) {
        return new BackOfficeHistoryItem(id, interactions.get(interactions.size() - 1), day, day.toString(), "", "Journey",
                "not a monetary input", "", List.of(), Optional.of(Money.ofPence(charge)), false, false, interactions);
    }
}
