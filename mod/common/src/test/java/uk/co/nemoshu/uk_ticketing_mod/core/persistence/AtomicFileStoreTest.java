package uk.co.nemoshu.uk_ticketing_mod.core.persistence;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AtomicFileStoreTest {
    @TempDir
    Path tempDir;

    @Test
    void writesAndReplacesUtf8Text() throws Exception {
        AtomicFileStore store = new AtomicFileStore();
        Path target = tempDir.resolve("nested").resolve("state.json");

        store.writeString(target, "{\"version\":1}");
        assertEquals("{\"version\":1}", store.readString(target));

        store.writeString(target, "{\"version\":2}");
        assertEquals("{\"version\":2}", store.readString(target));
    }
}
