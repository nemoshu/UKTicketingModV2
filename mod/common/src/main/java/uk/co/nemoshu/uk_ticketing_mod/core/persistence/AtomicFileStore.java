package uk.co.nemoshu.uk_ticketing_mod.core.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.function.Supplier;

public class AtomicFileStore {
    public void writeString(Path target, String contents) throws IOException {
        writeBytes(target, contents.getBytes(StandardCharsets.UTF_8));
    }

    public void writeBytes(Path target, byte[] contents) throws IOException {
        if (target == null) {
            throw new IllegalArgumentException("target must not be null");
        }
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        // A valid final filename can already occupy the entire filesystem component.
        Path temp = Files.createTempFile(parent, "uktm-", ".tmp");
        try {
            Files.write(temp, contents);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    public String readString(Path target) throws IOException {
        return Files.readString(target, StandardCharsets.UTF_8);
    }

    public boolean exists(Path target) {
        return Files.exists(target);
    }

    public <T> T locked(Supplier<T> action) {
        return action.get();
    }
}
