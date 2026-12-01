package uk.co.nemoshu.uktm_round_c_clock;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;

/** Operator CLI for the separate agent; no server command or network endpoint is added. */
public final class RoundCClockControl {
    public static void main(String[] args) throws Exception {
        if (args.length < 2 || args.length > 3) {
            throw new IllegalArgumentException("usage: init|set|show MARKED_WORLD [OFFSET_BEARING_INSTANT]");
        }
        Path root = Path.of(args[1]).toAbsolutePath().normalize();
        String command = args[0];
        if (command.equals("init")) {
            if (args.length != 3 || !Files.isDirectory(root)
                    || Files.exists(root.resolve(RoundCTestClock.MARKER_FILE))
                    || Files.exists(root.resolve(RoundCTestClock.CLOCK_FILE))) {
                throw new IllegalArgumentException("init requires an existing disposable directory without clock files and an instant");
            }
            Instant value = Instant.parse(args[2]);
            // No directory is selected or created implicitly: the operator must name their test copy.
            Files.writeString(root.resolve(RoundCTestClock.MARKER_FILE), RoundCTestClock.MARKER,
                    StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.CREATE_NEW);
            replace(root.resolve(RoundCTestClock.CLOCK_FILE), value);
        } else {
            root = RoundCTestClock.markedRoot(root);
            if (command.equals("set") && args.length == 3) {
                replace(root.resolve(RoundCTestClock.CLOCK_FILE), Instant.parse(args[2]));
            } else if (!command.equals("show") || args.length != 2) {
                throw new IllegalArgumentException("use set with an instant or show without one");
            }
        }
        RoundCTestClock.install(root);
        System.out.println("TEST ONLY Round C instant: " + RoundCTestClock.now());
    }

    private static void replace(Path path, Instant value) throws Exception {
        Path temp = Files.createTempFile(path.getParent(), "round-c-clock-", ".tmp");
        try {
            Files.writeString(temp, value + "\n", StandardCharsets.UTF_8);
            Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
