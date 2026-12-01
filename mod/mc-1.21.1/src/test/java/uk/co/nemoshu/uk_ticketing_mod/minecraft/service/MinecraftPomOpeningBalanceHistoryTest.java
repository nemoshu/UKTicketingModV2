package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumberGenerator;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter.MinecraftCardItemAdapter;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class MinecraftPomOpeningBalanceHistoryTest {
    @TempDir
    Path directory;

    @Test
    void issuingCardWithOpeningValueRecordsItsPaygAddition() {
        JsonPomHistoryEventRepository history = new JsonPomHistoryEventRepository(directory.resolve("history"));
        MinecraftCardItemAdapter adapter = new MinecraftCardItemAdapter();
        MinecraftPomService pom = pom(history, adapter);

        var cardNumber = pom.issueCardState(Money.ofPence(5000), new StationId("A"));
        var events = history.recentFor(cardNumber, 8);

        assertEquals(1, events.size());
        assertEquals(PomHistoryEventType.POM_TOP_UP, events.get(0).eventType());
        assertEquals(new StationId("A"), events.get(0).originStationId().orElseThrow());
        assertEquals(Money.ofPence(5000), events.get(0).charge().orElseThrow());
        assertEquals(Money.ofPence(5000), events.get(0).resultingBalance().orElseThrow());
        assertEquals("+£50.00", new PomJourneyHistoryProjector(
                LocationDisplayNameResolver.raw())
                .project(events, java.util.List.of()).get(0).chargeDisplay());
    }

    @Test
    void zeroOpeningValueDoesNotCreateAValueAddition() {
        JsonPomHistoryEventRepository history = new JsonPomHistoryEventRepository(directory.resolve("history"));
        MinecraftCardItemAdapter adapter = new MinecraftCardItemAdapter();
        MinecraftPomService pom = pom(history, adapter);

        var cardNumber = pom.issueCardState(Money.ZERO, new StationId("A"));

        assertTrue(history.recentFor(cardNumber, 8).isEmpty());
    }

    @Test
    void missingStationCannotCreateATopUpEventOrIssueACard() {
        JsonPomHistoryEventRepository history = new JsonPomHistoryEventRepository(directory.resolve("history"));
        MinecraftPomService pom = pom(history, new MinecraftCardItemAdapter());
        assertThrows(IllegalArgumentException.class, () -> pom.issueCardState(Money.ofPence(5000), null));
        assertTrue(!java.nio.file.Files.exists(directory.resolve("cards")));
        assertThrows(IllegalArgumentException.class, () -> PomHistoryEvent.topUp(
                new uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber("test-card"),
                java.time.Instant.parse("2026-11-01T12:00:00Z"), Money.ofPence(500), null));
        assertTrue(!pom.topUp(null, "top_up_500", null).success());
    }

    private MinecraftPomService pom(JsonPomHistoryEventRepository history, MinecraftCardItemAdapter adapter) {
        return new MinecraftPomService(
                new JsonOysterCardRepository(directory.resolve("cards")),
                new JsonTapRecordRepository(directory.resolve("taps")),
                history,
                new JsonTravelcardProductRepository(directory.resolve("travelcards.json")),
                new JsonConcessionClassRepository(directory.resolve("concessions.json")),
                adapter,
                new CardNumberGenerator(new Random(41), 10),
                LocationDisplayNameResolver.raw()
        );
    }
}
