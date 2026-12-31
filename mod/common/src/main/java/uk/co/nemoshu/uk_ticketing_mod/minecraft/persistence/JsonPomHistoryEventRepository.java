package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEventRepository;
import com.google.gson.Gson;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public final class JsonPomHistoryEventRepository implements PomHistoryEventRepository {
    private final Path eventsDirectory;
    private final Gson gson;
    private final RailwayClock clock;

    public JsonPomHistoryEventRepository(Path eventsDirectory) {
        this(eventsDirectory, TicketingGson.createCompact(), new RailwayClock());
    }

    JsonPomHistoryEventRepository(Path eventsDirectory, Gson gson, RailwayClock clock) {
        this.eventsDirectory = eventsDirectory;
        this.gson = gson;
        this.clock = clock;
    }

    @Override
    public void append(PomHistoryEvent event) {
        Path file = eventsDirectory.resolve(clock.railwayDate(event.occurredAt()) + ".jsonl");
        try {
            Files.createDirectories(eventsDirectory);
            Files.writeString(
                    file,
                    gson.toJson(event) + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException exception) {
            throw new IllegalStateException("failed to append POM history event", exception);
        }
    }

    @Override
    public List<PomHistoryEvent> recentFor(CardNumber cardNumber, int limit) {
        if (cardNumber == null || limit <= 0 || !Files.exists(eventsDirectory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(eventsDirectory)) {
            return files
                    .filter(path -> path.getFileName().toString().endsWith(".jsonl"))
                    // Give the stable time sort an ordered stream, newest append first within each file.
                    .sorted()
                    .flatMap(file -> readEvents(file, true))
                    .filter(event -> event.cardNumber().equals(cardNumber))
                    .sorted(Comparator.comparing(PomHistoryEvent::occurredAt).reversed())
                    .limit(limit)
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read POM history events", exception);
        }
    }

    public List<PomHistoryEvent> between(CardNumber cardNumber, java.time.Instant startInclusive, java.time.Instant endExclusive) {
        if (cardNumber == null || startInclusive == null || endExclusive == null || !startInclusive.isBefore(endExclusive)
                || !Files.exists(eventsDirectory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(eventsDirectory)) {
            return files
                    .filter(path -> path.getFileName().toString().endsWith(".jsonl"))
                    .flatMap(this::readEvents)
                    .filter(event -> event.cardNumber().equals(cardNumber))
                    .filter(event -> !event.occurredAt().isBefore(startInclusive))
                    .filter(event -> event.occurredAt().isBefore(endExclusive))
                    .sorted(Comparator.comparing(PomHistoryEvent::occurredAt))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read POM history events", exception);
        }
    }

    private Stream<PomHistoryEvent> readEvents(Path file) {
        return readEvents(file, false);
    }

    private Stream<PomHistoryEvent> readEvents(Path file, boolean reverseAppendOrder) {
        try {
            List<String> lines = Files.readAllLines(file);
            if (reverseAppendOrder) {
                lines = new ArrayList<>(lines);
                Collections.reverse(lines);
            }
            return lines.stream()
                    .filter(line -> !line.isBlank())
                    .map(line -> gson.fromJson(line, PomHistoryEvent.class));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read POM history event file", exception);
        }
    }
}
