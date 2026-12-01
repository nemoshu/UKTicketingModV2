package uk.co.nemoshu.uktm_round_c_clock;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Test artifact only: never included in the production mod or used without the opt-in agent. */
public final class RoundCTestClock {
    static final String MARKER = "UKTM ROUND C DISPOSABLE WORLD ONLY\n";
    static final String MARKER_FILE = "ROUND-C-TEST-ONLY";
    static final String CLOCK_FILE = "round-c-clock.instant";
    private static volatile Path clockFile;

    private RoundCTestClock() { }

    static void install(Path root) throws IOException {
        Path markedRoot = markedRoot(root);
        Path clock = markedRoot.resolve(CLOCK_FILE);
        read(clock);
        clockFile = clock;
    }

    static Path markedRoot(Path root) throws IOException {
        Path markedRoot = root.toRealPath();
        if (!Files.readString(markedRoot.resolve(MARKER_FILE), StandardCharsets.UTF_8).equals(MARKER)) {
            throw new IllegalArgumentException("Round C requires a marked disposable world");
        }
        return markedRoot;
    }

    public static Instant now() {
        Path clock = clockFile;
        if (clock == null) {
            throw new IllegalStateException("Round C test clock is not installed");
        }
        try {
            return read(clock);
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Round C clock unreadable or invalid; refusing host-time fallback", exception);
        }
    }

    public static LocalDate today(ZoneId zone) {
        return now().atZone(zone).toLocalDate();
    }

    private static Instant read(Path file) throws IOException {
        if (!file.toRealPath().startsWith(file.getParent())) {
            throw new IOException("Round C clock must remain inside the marked world");
        }
        return Instant.parse(Files.readString(file, StandardCharsets.UTF_8).strip());
    }
}
