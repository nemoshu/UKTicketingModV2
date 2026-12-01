package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/** One JVM-wide access boundary per world for the firmware's multi-file commit. */
public final class JournaledFileStore extends AtomicFileStore {
    private static final Map<Path, JournaledFileStore> STORES = new ConcurrentHashMap<>();
    private final Path root;
    private final Path journal;
    private final AtomicFileStore raw = new AtomicFileStore();
    private final IntConsumer afterPublish;
    private Map<Path, Change> staged;

    public static JournaledFileStore forRoot(Path root) {
        Path key = root.toAbsolutePath().normalize();
        return STORES.computeIfAbsent(key, path -> new JournaledFileStore(path, ignored -> { }));
    }

    JournaledFileStore(Path root, IntConsumer afterPublish) {
        this.root = root.toAbsolutePath().normalize();
        this.journal = this.root.resolve("firmware-transaction.undo.json");
        this.afterPublish = afterPublish;
    }

    @Override
    public synchronized <T> T locked(Supplier<T> action) {
        recoverUnchecked();
        return action.get();
    }

    @Override
    public synchronized boolean exists(Path path) {
        recoverUnchecked();
        Path target = checked(path);
        return (staged != null && staged.containsKey(target)) || Files.exists(target);
    }

    @Override
    public synchronized String readString(Path path) throws IOException {
        recover();
        Path target = checked(path);
        Change change = staged == null ? null : staged.get(target);
        if (change != null && !change.append) {
            return new String(change.after, StandardCharsets.UTF_8);
        }
        return raw.readString(target);
    }

    @Override
    public synchronized void writeString(Path path, String contents) throws IOException {
        writeBytes(path, contents.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public synchronized void writeBytes(Path path, byte[] contents) throws IOException {
        recover();
        Path target = checked(path);
        if (staged == null) {
            raw.writeBytes(target, contents);
            force(target);
        } else {
            Change old = staged.get(target);
            if (old != null && old.append) {
                throw new IOException("cannot replace and append the same transaction file");
            }
            staged.put(target, old == null ? snapshot(target, false, contents.clone())
                    : new Change(false, old.existed, old.before, old.length, contents.clone()));
        }
    }

    public synchronized void appendString(Path path, String contents) {
        if (staged == null) {
            batch(() -> appendString(path, contents));
            return;
        }
        Path target = checked(path);
        if (staged.containsKey(target)) {
            throw new IllegalStateException("only one append per transaction file is supported");
        }
        try {
            byte[] bytes = contents.getBytes(StandardCharsets.UTF_8);
            if (Files.exists(target)) {
                // Preflight the actual append permission; atomic replacement would bypass a read-only file.
                try (FileChannel ignored = FileChannel.open(target, StandardOpenOption.WRITE, StandardOpenOption.APPEND)) { }
                if (Files.size(target) > 0) {
                    try (FileChannel channel = FileChannel.open(target, StandardOpenOption.READ)) {
                        ByteBuffer last = ByteBuffer.allocate(1);
                        channel.read(last, channel.size() - 1);
                        if (last.array()[0] != '\n') {
                            byte[] separated = new byte[bytes.length + 1];
                            separated[0] = '\n';
                            System.arraycopy(bytes, 0, separated, 1, bytes.length);
                            bytes = separated;
                        }
                    }
                }
            }
            staged.put(target, snapshot(target, true, bytes));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to prepare tap record append", exception);
        }
    }

    public synchronized void batch(Runnable action) {
        recoverUnchecked();
        if (staged != null) {
            throw new IllegalStateException("nested firmware transaction");
        }
        staged = new LinkedHashMap<>();
        try {
            action.run();
            if (staged.isEmpty()) {
                return;
            }
            JsonObject intent = new JsonObject();
            intent.addProperty("schemaVersion", 1);
            JsonArray entries = new JsonArray();
            for (var entry : staged.entrySet()) {
                Change change = entry.getValue();
                JsonObject item = new JsonObject();
                item.addProperty("path", root.relativize(entry.getKey()).toString());
                item.addProperty("append", change.append);
                item.addProperty("existed", change.existed);
                item.addProperty("length", change.length);
                item.addProperty("before", Base64.getEncoder().encodeToString(change.before));
                entries.add(item);
            }
            intent.add("entries", entries);
            raw.writeString(journal, intent.toString());
            force(journal);
            int count = 0;
            for (var entry : staged.entrySet()) {
                Path target = entry.getKey();
                Change change = entry.getValue();
                if (change.append) {
                    Files.createDirectories(target.getParent());
                    try (FileChannel channel = FileChannel.open(target, StandardOpenOption.CREATE,
                            StandardOpenOption.WRITE, StandardOpenOption.APPEND)) {
                        ByteBuffer bytes = ByteBuffer.wrap(change.after);
                        while (bytes.hasRemaining()) {
                            channel.write(bytes);
                        }
                        channel.force(true);
                    }
                } else {
                    raw.writeBytes(target, change.after);
                    force(target);
                }
                afterPublish.accept(++count);
            }
            // No success is returned while an undo record still marks this batch as uncommitted.
            Files.delete(journal);
        } catch (IOException | RuntimeException exception) {
            try {
                undo();
            } catch (IOException | RuntimeException recoveryFailure) {
                exception.addSuppressed(recoveryFailure);
            }
            throw new IllegalStateException("firmware transaction failed", exception);
        } finally {
            staged = null;
        }
    }

    private void recoverUnchecked() {
        try {
            recover();
        } catch (IOException exception) {
            throw new IllegalStateException("firmware transaction recovery failed", exception);
        }
    }

    private void recover() throws IOException {
        if (staged == null) {
            undo();
        }
    }

    private void undo() throws IOException {
        if (!Files.exists(journal)) {
            return;
        }
        JsonObject intent = JsonParser.parseString(raw.readString(journal)).getAsJsonObject();
        if (intent.get("schemaVersion").getAsInt() != 1) {
            throw new IOException("unsupported firmware undo journal");
        }
        for (var element : intent.getAsJsonArray("entries")) {
            JsonObject item = element.getAsJsonObject();
            Path relative = Path.of(item.get("path").getAsString());
            if (relative.isAbsolute()) {
                throw new IOException("absolute path in firmware undo journal");
            }
            Path target = checked(root.resolve(relative));
            if (!item.get("existed").getAsBoolean()) {
                Files.deleteIfExists(target);
            } else if (item.get("append").getAsBoolean()) {
                long length = item.get("length").getAsLong();
                if (!Files.exists(target) || Files.size(target) < length) {
                    throw new IOException("tap record store is shorter than its undo boundary");
                }
                if (Files.size(target) != length) {
                    try (FileChannel channel = FileChannel.open(target, StandardOpenOption.WRITE)) {
                        channel.truncate(length);
                        channel.force(true);
                    }
                }
            } else {
                byte[] before = Base64.getDecoder().decode(item.get("before").getAsString());
                if (!Files.exists(target) || !Arrays.equals(before, Files.readAllBytes(target))) {
                    raw.writeBytes(target, before);
                    force(target);
                }
            }
        }
        Files.delete(journal);
    }

    private Change snapshot(Path target, boolean append, byte[] after) throws IOException {
        boolean existed = Files.exists(target);
        return new Change(append, existed, existed && !append ? Files.readAllBytes(target) : new byte[0],
                existed ? Files.size(target) : 0, after);
    }

    private Path checked(Path path) {
        Path result = path.toAbsolutePath().normalize();
        if (!result.startsWith(root) || result.equals(root) || result.equals(journal)) {
            throw new IllegalArgumentException("firmware file is outside its world store");
        }
        return result;
    }

    private static void force(Path file) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
    }

    private record Change(boolean append, boolean existed, byte[] before, long length, byte[] after) { }
}
