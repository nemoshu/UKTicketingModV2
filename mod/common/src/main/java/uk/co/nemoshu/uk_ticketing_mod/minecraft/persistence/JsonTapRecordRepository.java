package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

public final class JsonTapRecordRepository implements TapRecordRepository {
    private static final Logger LOGGER = Logger.getLogger(JsonTapRecordRepository.class.getName());
    private final Path tapRecordsDirectory;
    private final Gson gson;
    private final RailwayClock clock;
    private final JournaledFileStore fileStore;

    public JsonTapRecordRepository(Path tapRecordsDirectory) {
        this(tapRecordsDirectory, TicketingGson.createCompact(), new RailwayClock());
    }

    JsonTapRecordRepository(Path tapRecordsDirectory, Gson gson, RailwayClock clock) {
        this(tapRecordsDirectory, gson, clock, JournaledFileStore.forRoot(tapRecordsDirectory.toAbsolutePath().getParent()));
    }

    JsonTapRecordRepository(Path tapRecordsDirectory, Gson gson, RailwayClock clock, JournaledFileStore fileStore) {
        this.tapRecordsDirectory = tapRecordsDirectory;
        this.gson = gson;
        this.clock = clock;
        this.fileStore = fileStore;
    }

    JournaledFileStore storage() {
        return fileStore;
    }

    @Override
    public void append(FirmwareTapRecord record) {
        Path file = tapRecordsDirectory.resolve(clock.railwayDate(record.interactionTime()) + ".jsonl");
        fileStore.appendString(file, gson.toJson(record) + "\n");
    }

    public List<FirmwareTapRecord> recentFor(CardNumber cardNumber, int limit) {
        if (cardNumber == null || limit <= 0 || !fileStore.exists(tapRecordsDirectory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(tapRecordsDirectory)) {
            return files
                    .filter(path -> path.getFileName().toString().endsWith(".jsonl"))
                    .flatMap(this::readRecords)
                    .filter(record -> record.cardNumber().filter(cardNumber::equals).isPresent())
                    .sorted(Comparator.comparing(FirmwareTapRecord::interactionTime).reversed())
                    .limit(limit)
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read tap records", exception);
        }
    }

    public List<FirmwareTapRecord> historyFor(CardNumber cardNumber) {
        return recentFor(cardNumber, Integer.MAX_VALUE);
    }

    public List<FirmwareTapRecord> between(CardNumber cardNumber, java.time.Instant startInclusive, java.time.Instant endExclusive) {
        if (cardNumber == null || startInclusive == null || endExclusive == null || !startInclusive.isBefore(endExclusive)
                || !fileStore.exists(tapRecordsDirectory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(tapRecordsDirectory)) {
            return files
                    .filter(path -> path.getFileName().toString().endsWith(".jsonl"))
                    .flatMap(this::readRecords)
                    .filter(record -> record.cardNumber().filter(cardNumber::equals).isPresent())
                    .filter(record -> !record.interactionTime().isBefore(startInclusive))
                    .filter(record -> record.interactionTime().isBefore(endExclusive))
                    .sorted(Comparator.comparing(FirmwareTapRecord::interactionTime))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read tap records", exception);
        }
    }

    private Stream<FirmwareTapRecord> readRecords(Path file) {
        return fileStore.locked(() -> {
            try {
                byte[] bytes = Files.readAllBytes(file);
                List<FirmwareTapRecord> result = new ArrayList<>();
                int start = 0;
                int lineNumber = 1;
                for (int end = 0; end <= bytes.length; end++) {
                    if (end < bytes.length && bytes[end] != '\n') {
                        continue;
                    }
                    byte[] line = Arrays.copyOfRange(bytes, start, end);
                    try {
                        String text = StandardCharsets.UTF_8.newDecoder()
                                .onMalformedInput(CodingErrorAction.REPORT)
                                .onUnmappableCharacter(CodingErrorAction.REPORT)
                                .decode(ByteBuffer.wrap(line)).toString();
                        if (!text.isBlank()) {
                            FirmwareTapRecord record = gson.fromJson(text, FirmwareTapRecord.class);
                            if (record == null) {
                                throw new IllegalArgumentException("tap record is null");
                            }
                            result.add(record);
                        }
                    } catch (RuntimeException | CharacterCodingException invalid) {
                        reportDamagedLine(file, lineNumber, line, invalid);
                    }
                    start = end + 1;
                    lineNumber++;
                }
                return List.copyOf(result).stream();
            } catch (IOException exception) {
                throw new IllegalStateException("failed to read tap record file", exception);
            }
        });
    }

    private void reportDamagedLine(Path file, int lineNumber, byte[] line, Exception problem) {
        try {
            String fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(line));
            Path report = tapRecordsDirectory.resolve("corrupt-records")
                    .resolve(file.getFileName() + "-line-" + lineNumber + "-" + fingerprint + ".json");
            if (Files.exists(report)) {
                return;
            }
            JsonObject data = new JsonObject();
            data.addProperty("sourceFile", file.getFileName().toString());
            data.addProperty("lineNumber", lineNumber);
            data.addProperty("sha256", fingerprint);
            data.addProperty("rawBytesBase64", Base64.getEncoder().encodeToString(line));
            data.addProperty("errorType", problem.getClass().getSimpleName());
            new AtomicFileStore().writeString(report, gson.toJson(data));
            LOGGER.warning("Damaged tap record retained in " + report + "; valid records remain available");
        } catch (IOException | NoSuchAlgorithmException exception) {
            LOGGER.log(Level.WARNING, "Cannot retain damaged tap record from " + file + " line " + lineNumber, exception);
        }
    }
}
