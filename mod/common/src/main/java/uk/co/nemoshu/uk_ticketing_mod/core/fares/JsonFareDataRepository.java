package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class JsonFareDataRepository implements FareDataRepository {
    private final List<FareDataSnapshot> snapshots;

    public JsonFareDataRepository(Path baseDirectory) {
        this(baseDirectory, new FareDataJsonCodec());
    }

    public JsonFareDataRepository(Path baseDirectory, FareDataJsonCodec codec) {
        try {
            this.snapshots = loadSnapshots(baseDirectory, codec);
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to load fare data", exception);
        }
    }

    public JsonFareDataRepository(List<FareDataSnapshot> snapshots) {
        List<FareDataSnapshot> sorted = new ArrayList<>(snapshots);
        sorted.sort(Comparator.comparing(FareDataSnapshot::validFrom));
        this.snapshots = List.copyOf(sorted);
    }

    public List<FareDataSnapshot> snapshots() {
        return snapshots;
    }

    @Override
    public Optional<FareDataSnapshot> snapshotFor(LocalDate date) {
        FareDataSnapshot selected = null;
        for (FareDataSnapshot snapshot : snapshots) {
            if (!snapshot.validFrom().isAfter(date)) {
                selected = snapshot;
            }
        }
        return Optional.ofNullable(selected);
    }

    private static List<FareDataSnapshot> loadSnapshots(Path baseDirectory, FareDataJsonCodec codec) throws IOException {
        List<Path> snapshotFiles = new ArrayList<>();
        Path indexFile = baseDirectory.resolve("index.json");
        if (Files.exists(indexFile)) {
            try (Reader reader = Files.newBufferedReader(indexFile, StandardCharsets.UTF_8)) {
                JsonObject index = JsonParser.parseReader(reader).getAsJsonObject();
                if (!index.has("schemaVersion") || index.get("schemaVersion").getAsInt() != 1) {
                    throw new SnapshotValidationException("unsupported fare data index schema version");
                }
                JsonArray snapshots = index.getAsJsonArray("snapshots");
                if (snapshots == null) {
                    throw new SnapshotValidationException("fare data index missing snapshots");
                }
                for (int i = 0; i < snapshots.size(); i++) {
                    JsonObject row = snapshots.get(i).getAsJsonObject();
                    snapshotFiles.add(baseDirectory.resolve(requiredString(row, "file")));
                }
            } catch (JsonParseException | IllegalStateException | ClassCastException
                     | UnsupportedOperationException | IllegalArgumentException exception) {
                throw new SnapshotValidationException("malformed fare data index " + indexFile, exception);
            }
        } else {
            Path snapshotsDirectory = baseDirectory.resolve("snapshots");
            if (Files.exists(snapshotsDirectory)) {
                try (var stream = Files.list(snapshotsDirectory)) {
                    stream.filter(path -> path.getFileName().toString().endsWith(".json"))
                            .sorted()
                            .forEach(snapshotFiles::add);
                }
            }
        }

        List<FareDataSnapshot> result = new ArrayList<>();
        for (Path snapshotFile : snapshotFiles) {
            result.add(codec.load(snapshotFile));
        }
        result.sort(Comparator.comparing(FareDataSnapshot::validFrom));
        return List.copyOf(result);
    }

    private static String requiredString(JsonObject object, String name) {
        if (!object.has(name) || object.get(name).isJsonNull() || object.get(name).getAsString().isBlank()) {
            throw new SnapshotValidationException("missing required field: " + name);
        }
        return object.get(name).getAsString();
    }
}
