package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JsonPomHistoryEventRepositoryTest {
    private static final CardNumber CARD = new CardNumber("card-1");
    private static final Instant START = Instant.parse("2026-06-22T03:30:00Z");

    @TempDir
    Path directory;

    @Test
    void tiedRefundFollowsTopUpInTheFileAndPrecedesItInRecentHistory() {
        var writer = new JsonPomHistoryEventRepository(directory);
        var topUp = PomHistoryEvent.topUp(CARD, START, Money.ofPence(500),
                Optional.of(Money.ofPence(500)), new StationId("A"));
        var refund = PomHistoryEvent.refund(CARD, START, Money.ofPence(125), Optional.of(Money.ofPence(625)));
        writer.append(topUp);
        writer.append(refund);

        var reader = new JsonPomHistoryEventRepository(directory);
        assertEquals(List.of(topUp, refund), reader.between(CARD, START, START.plusNanos(1)));
        assertEquals(List.of(refund, topUp), reader.recentFor(CARD, Integer.MAX_VALUE));
    }

    @Test
    void newestAppendsSurviveBothHistoryLimitsAfterFilteringByCard() {
        var writer = new JsonPomHistoryEventRepository(directory);
        var other = new CardNumber("card-2");
        var additions = new ArrayList<PomHistoryEvent>();
        for (int i = 1; i <= 65; i++) {
            var event = PomHistoryEvent.refund(CARD, START, Money.ofPence(100), Optional.of(Money.ofPence(100 * i)));
            additions.add(event);
            writer.append(event);
            writer.append(PomHistoryEvent.refund(other, START, Money.ofPence(50)));
        }

        var reader = new JsonPomHistoryEventRepository(directory);
        Collections.reverse(additions);
        assertEquals(additions.subList(0, 64), reader.recentFor(CARD, 64));
        assertEquals(additions.subList(0, 8), reader.recentFor(CARD, 8));
    }

    @Test
    void recordedTimeTakesPrecedenceOverAppendOrderAcrossTheRailwayDay() {
        var repository = new JsonPomHistoryEventRepository(directory);
        var before = PomHistoryEvent.refund(CARD, START.minusNanos(1), Money.ofPence(100));
        var first = PomHistoryEvent.refund(CARD, START, Money.ofPence(200));
        var second = PomHistoryEvent.refund(CARD, START, Money.ofPence(300));
        var after = PomHistoryEvent.refund(CARD, START.plusNanos(1), Money.ofPence(400));
        repository.append(after);
        repository.append(first);
        repository.append(before);
        repository.append(second);

        assertEquals(List.of(first, second, after), repository.between(CARD, START, START.plusSeconds(1)));
        assertEquals(List.of(after, second, first, before), repository.recentFor(CARD, 4));
    }
}
