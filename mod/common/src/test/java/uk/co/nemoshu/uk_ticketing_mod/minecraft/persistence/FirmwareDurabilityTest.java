package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailureReason;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterTapAction;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.channels.FileChannel;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.List;
import java.util.Arrays;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.CARD_1;
import static uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures.TEN_AM;

final class FirmwareDurabilityTest {
    @TempDir
    Path directory;

    private Harness open(Path root, IntConsumer fault) {
        JournaledFileStore store = new JournaledFileStore(root, fault);
        var cards = new JsonOysterCardRepository(root.resolve("cards"), TicketingGson.create(), store);
        var ful = new JsonFulInstructionRepository(root.resolve("ful/pending.json"), TicketingGson.create(), store);
        var states = new JsonFirmwareStateRepository(root.resolve("firmware/last-presentations.json"), TicketingGson.create(), store);
        var taps = new JsonTapRecordRepository(root.resolve("tap-records"), TicketingGson.createCompact(), new RailwayClock(), store);
        var transaction = new JsonFirmwareTransaction(store, cards, ful, states, taps);
        var firmware = new DefaultTicketValidationFirmware(cards, ful, states, taps, transaction,
                new DefaultOysterCore(), FirmwareFixtures.fareFinder());
        return new Harness(store, cards, ful, states, taps, firmware);
    }

    private void enter(Harness h) {
        h.cards.save(FirmwareFixtures.card(CARD_1, 5000));
        assertEquals(0, h.tap(DeviceClass.ENTRY_BARRIER, "A", TEN_AM).resultCode());
        h.ful.enqueue(new FulInstruction(new FulInstructionId("top-up"), CARD_1, FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(1000)), Optional.empty(), TEN_AM.plusSeconds(1)));
    }

    @Test
    void unwritableTapStoreRejectsExitWithoutChangingCardFulOrPresentationAndRetrySucceeds() throws Exception {
        Harness h = open(directory, ignored -> { });
        enter(h);
        var before = h.cards.find(CARD_1).orElseThrow();
        var presentation = h.states.lastSuccessfulPresentation(CARD_1);
        Path tapFile = directory.resolve("tap-records/2026-06-17.jsonl");
        Files.setPosixFilePermissions(tapFile, PosixFilePermissions.fromString("r--r--r--"));
        try {
            assumeFalse(Files.isWritable(tapFile), "requires a non-root process with POSIX permissions");
            assertEquals(94, h.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1200)).resultCode());
            assertEquals(before, h.cards.find(CARD_1).orElseThrow());
            assertEquals(presentation, h.states.lastSuccessfulPresentation(CARD_1));
            assertEquals(1, h.ful.pendingFor(CARD_1, TEN_AM.plusSeconds(1201)).size());
            assertEquals(1, h.taps.historyFor(CARD_1).size());
        } finally {
            Files.setPosixFilePermissions(tapFile, PosixFilePermissions.fromString("rw-r--r--"));
        }
        assertEquals(0, h.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1201)).resultCode());
        assertEquals(Money.ofPence(5780), h.cards.find(CARD_1).orElseThrow().balance());
        assertTrue(h.ful.pendingFor(CARD_1, TEN_AM.plusSeconds(1202)).isEmpty());
        assertEquals(2, h.taps.historyFor(CARD_1).size());
        assertEquals(OysterTapAction.TOUCH_OUT, h.states.lastSuccessfulPresentation(CARD_1).orElseThrow().oysterTapAction().orElseThrow());
    }

    @Test
    void failureAfterEachPublicationRollsBackEveryStoreAndAllowsRetry() {
        for (int boundary = 1; boundary <= 4; boundary++) {
            AtomicInteger failAt = new AtomicInteger();
            Harness h = open(directory.resolve("failure-" + boundary), count -> {
                if (count == failAt.get()) {
                    throw new IllegalStateException("injected publication failure");
                }
            });
            enter(h);
            var card = h.cards.find(CARD_1);
            var presentation = h.states.lastSuccessfulPresentation(CARD_1);
            failAt.set(boundary);
            assertEquals(94, h.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1200)).resultCode());
            assertEquals(card, h.cards.find(CARD_1));
            assertEquals(presentation, h.states.lastSuccessfulPresentation(CARD_1));
            assertEquals(1, h.ful.pendingFor(CARD_1, TEN_AM.plusSeconds(1201)).size());
            assertEquals(1, h.taps.historyFor(CARD_1).size());
            failAt.set(0);
            assertEquals(0, h.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1201)).resultCode());
            assertEquals(Money.ofPence(5780), h.cards.find(CARD_1).orElseThrow().balance());
        }
    }

    @Test
    void interruptedProcessIsUndoneByAColdStoreBeforeAnyReadAndSuccessfulCommitSurvivesReopen() {
        for (int boundary = 1; boundary <= 4; boundary++) {
            Path root = directory.resolve("crash-" + boundary);
            AtomicInteger failAt = new AtomicInteger();
            Harness original = open(root, count -> {
                if (count == failAt.get()) {
                    throw new ProcessInterrupted();
                }
            });
            enter(original);
            var before = original.cards.find(CARD_1);
            var presentation = original.states.lastSuccessfulPresentation(CARD_1);
            failAt.set(boundary);
            assertThrows(ProcessInterrupted.class,
                    () -> original.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1200)));
            assertTrue(Files.exists(root.resolve("firmware-transaction.undo.json")));
            Harness reopened = open(root, ignored -> { });
            assertEquals(before, reopened.cards.find(CARD_1));
            assertEquals(presentation, reopened.states.lastSuccessfulPresentation(CARD_1));
            assertEquals(1, reopened.ful.pendingFor(CARD_1, TEN_AM.plusSeconds(1201)).size());
            assertEquals(1, reopened.taps.historyFor(CARD_1).size());
            assertFalse(Files.exists(root.resolve("firmware-transaction.undo.json")));
            assertEquals(0, reopened.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1201)).resultCode());
            Harness again = open(root, ignored -> { });
            assertEquals(Money.ofPence(5780), again.cards.find(CARD_1).orElseThrow().balance());
            assertTrue(again.ful.pendingFor(CARD_1, TEN_AM.plusSeconds(1202)).isEmpty());
            assertEquals(2, again.taps.historyFor(CARD_1).size());
        }
    }

    @Test
    void appliedAndFailedFulMarksShareTheStagedRootAndRollbackTogether() {
        AtomicInteger fail = new AtomicInteger(1);
        Harness h = open(directory, count -> {
            if (count == fail.get()) {
                throw new IllegalStateException("FUL publication failed");
            }
        });
        FulInstruction first = new FulInstruction(new FulInstructionId("applied"), CARD_1, FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(100)), Optional.empty(), TEN_AM);
        FulInstruction second = new FulInstruction(new FulInstructionId("failed"), CARD_1, FulInstructionType.TOP_UP,
                Optional.of(Money.ofPence(100)), Optional.empty(), TEN_AM);
        var failure = new FulInstructionFailure(second, TEN_AM, FulInstructionFailureReason.TRAVELCARD_COVERAGE_NOT_CONTIGUOUS);
        Runnable marks = () -> {
            h.ful.markApplied(CARD_1, Set.of(first.instructionId()));
            h.ful.markFailed(CARD_1, List.of(failure));
        };
        assertThrows(IllegalStateException.class, () -> h.store.batch(marks));
        assertTrue(h.ful.failuresFor(CARD_1).isEmpty());
        fail.set(0);
        h.store.batch(marks);
        h.ful.enqueue(first);
        h.ful.enqueue(second);
        assertTrue(h.ful.pendingFor(CARD_1, TEN_AM).isEmpty());
        assertEquals(List.of(failure), h.ful.failuresFor(CARD_1));
    }

    @Test
    void truncatedTailDoesNotConsumeTheNextAcceptedTapOrBreakAnyCardsHistory() throws Exception {
        Harness h = open(directory, ignored -> { });
        h.cards.save(FirmwareFixtures.card(CARD_1, 5000));
        assertEquals(0, h.tap(DeviceClass.ENTRY_BARRIER, "A", TEN_AM).resultCode());
        assertEquals(0, h.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1200)).resultCode());
        Path file = directory.resolve("tap-records/2026-06-17.jsonl");
        byte[] original = Files.readAllBytes(file);
        int secondLine = 0;
        while (original[secondLine++] != '\n') { }
        int length = secondLine + (original.length - secondLine) / 2;
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.truncate(length);
        }
        byte[] damaged = Files.readAllBytes(file);
        CardNumber other = new CardNumber("card-Y");
        h.cards.save(FirmwareFixtures.card(other, 5000));
        assertEquals(0, h.firmware.processInteraction(new ValidationInteraction(
                List.of(PresentedTicketingMedium.oyster(other)),
                FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-Y", "A"),
                TEN_AM.plusSeconds(1300))).resultCode());
        assertEquals(1, h.taps.historyFor(CARD_1).size());
        assertEquals(1, h.taps.historyFor(other).size());
        assertTrue(h.taps.historyFor(new CardNumber("empty")).isEmpty());
        assertEquals(1, h.taps.between(other, TEN_AM, TEN_AM.plusSeconds(1400)).size());
        assertArrayEquals(damaged, Arrays.copyOf(Files.readAllBytes(file), damaged.length));
        try (var reports = Files.list(directory.resolve("tap-records/corrupt-records"))) {
            List<Path> retained = reports.toList();
            assertEquals(1, retained.size());
            var report = JsonParser.parseString(Files.readString(retained.get(0))).getAsJsonObject();
            assertEquals(2, report.get("lineNumber").getAsInt());
            assertArrayEquals(Arrays.copyOfRange(damaged, secondLine, damaged.length),
                    Base64.getDecoder().decode(report.get("rawBytesBase64").getAsString()));
        }
        Harness reopened = open(directory, ignored -> { });
        assertEquals(1, reopened.taps.historyFor(other).size());
    }

    @Test
    void invalidUtf8AndInvalidRecordsInTheMiddleAreIsolatedAndRetainedExactly() throws Exception {
        Harness h = open(directory, ignored -> { });
        enter(h);
        Path file = directory.resolve("tap-records/2026-06-17.jsonl");
        byte[] invalidUtf8 = {(byte) 0xc3, (byte) 0x28, '\n'};
        Files.write(file, invalidUtf8, StandardOpenOption.APPEND);
        Files.writeString(file, "{}\nnull\n", StandardOpenOption.APPEND);
        assertEquals(0, h.tap(DeviceClass.EXIT_BARRIER, "P", TEN_AM.plusSeconds(1200)).resultCode());
        assertEquals(2, h.taps.historyFor(CARD_1).size());
        assertTrue(h.taps.historyFor(new CardNumber("empty")).isEmpty());
        try (var reports = Files.list(directory.resolve("tap-records/corrupt-records"))) {
            List<Path> retained = reports.toList();
            assertEquals(3, retained.size());
            var report = retained.stream().filter(path -> path.getFileName().toString().contains("-line-2-")).findFirst().orElseThrow();
            assertArrayEquals(Arrays.copyOf(invalidUtf8, 2), Base64.getDecoder().decode(
                    JsonParser.parseString(Files.readString(report)).getAsJsonObject().get("rawBytesBase64").getAsString()));
        }
    }

    private static final class ProcessInterrupted extends Error { }

    private record Harness(JournaledFileStore store, JsonOysterCardRepository cards,
                           JsonFulInstructionRepository ful, JsonFirmwareStateRepository states,
                           JsonTapRecordRepository taps, DefaultTicketValidationFirmware firmware) {
        ValidationResult tap(DeviceClass type, String station, Instant when) {
            return firmware.processInteraction(new ValidationInteraction(List.of(PresentedTicketingMedium.oyster(CARD_1)),
                    FirmwareFixtures.device(type, type.name() + station, station), when));
        }
    }
}
