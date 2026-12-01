package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class JournaledFileStoreTest {
    @TempDir
    Path root;

    @Test
    void worldRepositoriesShareOneAccessBoundary() {
        assertSame(JournaledFileStore.forRoot(root), JournaledFileStore.forRoot(root.resolve("cards/..")));
        var cards = new JsonOysterCardRepository(root.resolve("cards"));
        var ful = new JsonFulInstructionRepository(root.resolve("ful"));
        var state = new JsonFirmwareStateRepository(root.resolve("firmware"));
        var taps = new JsonTapRecordRepository(root.resolve("tap-records"));
        assertSame(cards.storage(), ful.storage());
        assertSame(cards.storage(), state.storage());
        assertSame(cards.storage(), taps.storage());
    }

    @Test
    void coldRecoveryRemovesNewFilesAndTruncatesAnIncompleteAppendToItsOriginalBytes() throws Exception {
        Path original = root.resolve("taps.jsonl");
        Files.writeString(original, "old\n");
        var store = new JournaledFileStore(root, count -> {
            if (count == 2) {
                throw new InterruptedProcess();
            }
        });
        Path created = root.resolve("new.json");
        assertThrows(InterruptedProcess.class, () -> store.batch(() -> {
            write(store, created, "new");
            store.appendString(original, "new record\n");
        }));
        try (FileChannel channel = FileChannel.open(original, StandardOpenOption.WRITE)) {
            channel.truncate(7); // Retain only a prefix of the interrupted append.
        }
        var cold = new JournaledFileStore(root, ignored -> { });
        assertEquals("old\n", cold.readString(original));
        assertFalse(cold.exists(created));
        assertFalse(Files.exists(root.resolve("firmware-transaction.undo.json")));
    }

    @Test
    void blockedRollbackRetainsJournalAndBlocksReadsUntilRecoveryCanComplete() throws Exception {
        Path target = root.resolve("card.json");
        Files.writeString(target, "before");
        var store = new JournaledFileStore(root, count -> {
            try {
                Files.delete(target);
                Files.createDirectory(target);
                Files.writeString(target.resolve("blocker"), "injected obstruction");
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
            throw new IllegalStateException("injected write and rollback failure");
        });
        assertThrows(IllegalStateException.class, () -> store.batch(() -> write(store, target, "after")));
        Path journal = root.resolve("firmware-transaction.undo.json");
        assertTrue(Files.exists(journal));
        var cold = new JournaledFileStore(root, ignored -> { });
        assertThrows(IOException.class, () -> cold.readString(target));
        assertThrows(IllegalStateException.class, () -> cold.exists(target));
        assertThrows(IOException.class, () -> cold.writeString(root.resolve("another.json"), "new"));
        assertTrue(Files.exists(journal));
        Files.delete(target.resolve("blocker"));
        Files.delete(target);
        assertEquals("before", cold.readString(target));
        assertFalse(Files.exists(journal));
    }

    @Test
    void readerCannotObserveAnIntermediatePublication() throws Exception {
        Path first = root.resolve("first.json");
        Path second = root.resolve("second.json");
        Files.writeString(first, "old");
        Files.writeString(second, "old");
        CountDownLatch published = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        CountDownLatch reading = new CountDownLatch(1);
        var store = new JournaledFileStore(root, count -> {
            if (count == 1) {
                published.countDown();
                await(release);
            }
        });
        var workers = Executors.newFixedThreadPool(2);
        try {
            var writer = workers.submit(() -> store.batch(() -> {
                write(store, first, "new");
                write(store, second, "new");
            }));
            try {
                assertTrue(published.await(5, TimeUnit.SECONDS));
                var reader = workers.submit(() -> {
                    reading.countDown();
                    return store.locked(() -> {
                        try {
                            return store.readString(first) + ":" + store.readString(second);
                        } catch (IOException exception) {
                            throw new UncheckedIOException(exception);
                        }
                    });
                });
                assertTrue(reading.await(5, TimeUnit.SECONDS));
                assertFalse(reader.isDone());
                release.countDown();
                writer.get(5, TimeUnit.SECONDS);
                assertEquals("new:new", reader.get(5, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
        } finally {
            release.countDown();
            workers.shutdownNow();
            assertTrue(workers.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private static void write(JournaledFileStore store, Path path, String contents) {
        try {
            store.writeString(path, contents);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("test coordination timed out");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(exception);
        }
    }

    private static final class InterruptedProcess extends Error { }
}
