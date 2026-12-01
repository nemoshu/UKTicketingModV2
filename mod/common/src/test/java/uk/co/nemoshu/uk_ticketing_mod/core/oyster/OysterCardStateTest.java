package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class OysterCardStateTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void appliedInstructionIdsHaveCanonicalIterationAndJsonOrder() {
        List<FulInstructionId> expected = IntStream.range(0, 12)
                .mapToObj(i -> new FulInstructionId("TEST-FUL-%02d".formatted(i))).toList();
        Set<FulInstructionId> reversed = new LinkedHashSet<>();
        for (int i = expected.size() - 1; i >= 0; i--) {
            reversed.add(expected.get(i));
        }
        OysterCardState state = withIds(reversed);
        assertEquals(expected, List.copyOf(state.appliedFulInstructionIds()));
        var gson = TicketingGson.createCompact();
        assertEquals(gson.toJson(expected), gson.toJsonTree(state)
                .getAsJsonObject().get("appliedFulInstructionIds").toString());
        assertEquals(state, gson.fromJson(gson.toJson(state), OysterCardState.class));
    }

    @Test
    void appliedInstructionIdsRemainAnImmutableDefensiveSet() {
        var first = new FulInstructionId("TEST-FUL-A");
        var second = new FulInstructionId("TEST-FUL-B");
        Set<FulInstructionId> input = new HashSet<>(Set.of(first, second));
        OysterCardState state = withIds(input);
        input.clear();
        assertEquals(Set.of(first, second), state.appliedFulInstructionIds());
        assertEquals(Set.of(first, second).hashCode(), state.appliedFulInstructionIds().hashCode());
        assertTrue(state.appliedFulInstructionIds().contains(first));
        assertThrows(UnsupportedOperationException.class,
                () -> state.appliedFulInstructionIds().remove(first));
    }

    @Test
    void nullAndEmptyCollectionsStayEmptyButNullMembersAreRejected() {
        assertEquals(Set.of(), withIds(null).appliedFulInstructionIds());
        assertEquals(Set.of(), withIds(Set.of()).appliedFulInstructionIds());
        Set<FulInstructionId> invalid = new HashSet<>();
        invalid.add(null);
        assertThrows(NullPointerException.class, () -> withIds(invalid));
    }

    @Test
    void existingOutOfOrderStoreIsUnchangedOnReadAndSortedOnNextWrite() throws Exception {
        Path cards = temporaryDirectory.resolve("cards");
        var repository = new JsonOysterCardRepository(cards);
        OysterCardState base = withIds(Set.of());
        repository.save(base);
        Path file;
        try (var paths = Files.list(cards)) {
            file = paths.filter(p -> p.toString().endsWith(".json")).findFirst().orElseThrow();
        }
        var oldRoot = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        var oldIds = new JsonArray();
        var sortedIds = new JsonArray();
        for (int i = 11; i >= 0; i--) {
            oldIds.add("TEST-FUL-%02d".formatted(i));
        }
        for (int i = 0; i < 12; i++) {
            sortedIds.add("TEST-FUL-%02d".formatted(i));
        }
        oldRoot.getAsJsonObject("cardState").add("appliedFulInstructionIds", oldIds);
        String oldBytes = TicketingGson.create().toJson(oldRoot);
        Files.writeString(file, oldBytes);

        OysterCardState loaded = repository.find(base.cardNumber()).orElseThrow();
        assertEquals(oldBytes, Files.readString(file));
        repository.save(loaded);
        var newRoot = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertEquals(sortedIds, newRoot.getAsJsonObject("cardState").remove("appliedFulInstructionIds"));
        oldRoot.getAsJsonObject("cardState").remove("appliedFulInstructionIds");
        assertEquals(oldRoot, newRoot);
    }

    private static OysterCardState withIds(Set<FulInstructionId> ids) {
        OysterCardState base = FirmwareFixtures.card(FirmwareFixtures.CARD_1, 1000);
        return new OysterCardState(base.cardNumber(), base.internalId(), base.balance(),
                base.terminated(), base.concessionEntitlement(), base.travelcards(),
                base.journeyState(), base.capLedgers(), base.hopperState(), ids,
                base.lastSuccessfulTap(), base.lastTransaction());
    }
}
