package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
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
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

public final class JsonFareDataSnapshotStore {
    private static final int INDEX_SCHEMA_VERSION = 1;
    private static final Pattern SNAPSHOT_ID_PATTERN = Pattern.compile("[A-Za-z0-9_.-]+");

    private final Path baseDirectory;
    private final FareDataJsonCodec codec;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonFareDataSnapshotStore(Path baseDirectory) {
        this(baseDirectory, new FareDataJsonCodec(), new GsonBuilder().setPrettyPrinting().create(), new AtomicFileStore());
    }

    JsonFareDataSnapshotStore(Path baseDirectory, FareDataJsonCodec codec, Gson gson, AtomicFileStore fileStore) {
        if (baseDirectory == null) {
            throw new IllegalArgumentException("base directory must not be null");
        }
        this.baseDirectory = baseDirectory;
        this.codec = codec;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<FareDataSnapshotCatalogueEntry> catalogue() {
        try {
            Path indexFile = baseDirectory.resolve("index.json");
            if (Files.exists(indexFile)) {
                return readIndex(indexFile);
            }
            return scanSnapshotDirectory();
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to read fare data snapshot catalogue", exception);
        }
    }

    public Optional<FareDataSnapshot> snapshotFor(LocalDate date) {
        return new JsonFareDataRepository(baseDirectory, codec).snapshotFor(date);
    }

    public FareDataSnapshotCatalogueEntry publish(String rawJson) {
        JsonObject object = parseSnapshotObject(rawJson);
        FareDataSnapshot snapshot = codec.decode(object);
        return publishObject(object, snapshot);
    }

    public FareDataSnapshotCatalogueEntry publishStrictAdminSubmission(String rawJson) {
        JsonObject object = parseSnapshotObject(rawJson);
        FareDataSnapshot snapshot = codec.decodeStrictAdminSubmission(object);
        FareDataMjtCoverageValidator.validateAlternativeEnRouteCoverage(snapshot);
        return publishObject(object, snapshot);
    }

    private FareDataSnapshotCatalogueEntry publishObject(JsonObject object, FareDataSnapshot snapshot) {
        FareDataIdentifierLimits.check(object, "snapshot", (field, error) -> {
            throw new SnapshotValidationException(error);
        });
        validateSnapshotId(snapshot.snapshotId());
        List<FareDataSnapshotCatalogueEntry> existingEntries = catalogue();
        if (existingEntries.stream().anyMatch(entry -> entry.snapshotId().equals(snapshot.snapshotId()))) {
            throw new SnapshotValidationException(
                    "fare data snapshot id is already published: " + snapshot.snapshotId()
            );
        }

        String file = "snapshots/" + snapshot.snapshotId() + ".json";
        FareDataSnapshotCatalogueEntry entry = new FareDataSnapshotCatalogueEntry(
                snapshot.snapshotId(),
                snapshot.validFrom(),
                file
        );

        List<FareDataSnapshotCatalogueEntry> entries = new ArrayList<>(existingEntries);
        entries.add(entry);
        entries.sort(Comparator.comparing(FareDataSnapshotCatalogueEntry::validFrom)
                .thenComparing(FareDataSnapshotCatalogueEntry::snapshotId));

        try {
            Files.createDirectories(baseDirectory.resolve("snapshots"));
            fileStore.writeString(baseDirectory.resolve(file), gson.toJson(object));
            writeIndex(entries);
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to publish fare data snapshot", exception);
        }
        return entry;
    }

    public FareDataRouteCatalogueSummary previewRouteCatalogue(String rawJson) {
        JsonObject object = parseSnapshotObject(rawJson);
        return routeCatalogueSummary(codec.decode(object));
    }

    public FareDataRouteCatalogueSummary previewRouteCatalogueStrictAdminSubmission(String rawJson) {
        JsonObject object = parseSnapshotObject(rawJson);
        return routeCatalogueSummary(codec.decodeStrictAdminSubmission(object));
    }

    public String exportRouteCatalogue(String snapshotId) {
        FareDataSnapshotCatalogueEntry entry = catalogue().stream()
                .filter(candidate -> candidate.snapshotId().equals(snapshotId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("fare data snapshot is not recognised"));
        JsonObject snapshotObject = readSnapshotObject(snapshotPath(entry.file()));
        FareDataSnapshot snapshot = codec.decode(snapshotObject);
        FareDataRouteCatalogueSummary summary = routeCatalogueSummary(snapshot);

        JsonObject export = new JsonObject();
        export.addProperty("schemaVersion", 1);
        export.addProperty("snapshotId", summary.snapshotId());
        export.addProperty("validFrom", summary.validFrom().toString());
        export.add("summary", summaryObject(summary));
        export.add("routeDescriptions", arrayCopy(snapshotObject, "routeDescriptions"));
        export.add("fareRouteCandidates", arrayCopy(snapshotObject, "fareRouteCandidates"));
        export.add("routePricing", arrayCopy(snapshotObject, "routePricing"));
        return gson.toJson(export);
    }

    public JsonObject exportSnapshotForAdmin(String snapshotId) {
        FareDataSnapshotCatalogueEntry entry = catalogue().stream()
                .filter(candidate -> candidate.snapshotId().equals(snapshotId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("fare data snapshot is not recognised"));
        return exportableSnapshotObject(readSnapshotObject(snapshotPath(entry.file())));
    }

    public List<JsonObject> exportSnapshots() {
        return catalogue().stream()
                .map(entry -> exportableSnapshotObject(readSnapshotObject(snapshotPath(entry.file()))))
                .toList();
    }

    public void replaceSnapshots(List<JsonObject> snapshots) {
        if (snapshots == null) {
            throw new IllegalArgumentException("fare data snapshots must not be null");
        }
        List<ImportedSnapshot> imported = new ArrayList<>();
        Set<String> snapshotIds = new HashSet<>();
        for (JsonObject object : snapshots) {
            JsonObject copy = object.deepCopy().getAsJsonObject();
            FareDataSnapshot snapshot = codec.decodeStrictAdminSubmission(copy);
            validateSnapshotId(snapshot.snapshotId());
            if (!snapshotIds.add(snapshot.snapshotId())) {
                throw new SnapshotValidationException("duplicate fare data snapshot id: " + snapshot.snapshotId());
            }
            imported.add(new ImportedSnapshot(
                    copy,
                    new FareDataSnapshotCatalogueEntry(
                            snapshot.snapshotId(),
                            snapshot.validFrom(),
                            "snapshots/" + snapshot.snapshotId() + ".json"
                    )
            ));
        }
        imported.sort(Comparator.comparing((ImportedSnapshot value) -> value.entry().validFrom())
                .thenComparing(value -> value.entry().snapshotId()));
        List<FareDataSnapshotCatalogueEntry> entries = imported.stream()
                .map(ImportedSnapshot::entry)
                .toList();

        try {
            Files.createDirectories(baseDirectory.resolve("snapshots"));
            Set<String> importedFiles = new HashSet<>();
            for (ImportedSnapshot snapshot : imported) {
                importedFiles.add(snapshot.entry().file());
                fileStore.writeString(baseDirectory.resolve(snapshot.entry().file()), gson.toJson(snapshot.object()));
            }
            writeIndex(entries);
            deleteUnreferencedSnapshotFiles(importedFiles);
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to replace fare data snapshots", exception);
        }
    }

    public FareDataSnapshotCatalogueEntry withdrawFutureSnapshot(String snapshotId, LocalDate activeDate) {
        if (snapshotId == null || snapshotId.isBlank()) {
            throw new IllegalArgumentException("fare data snapshot id must not be blank");
        }
        if (activeDate == null) {
            throw new IllegalArgumentException("active date must not be null");
        }
        FareDataSnapshotCatalogueEntry removed = catalogue().stream()
                .filter(entry -> entry.snapshotId().equals(snapshotId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("fare data snapshot is not recognised"));
        if (!removed.validFrom().isAfter(activeDate)) {
            throw new IllegalArgumentException("only future-dated fare data snapshots can be withdrawn");
        }
        List<FareDataSnapshotCatalogueEntry> entries = catalogue().stream()
                .filter(entry -> !entry.snapshotId().equals(snapshotId))
                .toList();
        try {
            writeIndex(entries);
            Files.deleteIfExists(snapshotPath(removed.file()));
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to withdraw fare data snapshot", exception);
        }
        return removed;
    }

    private List<FareDataSnapshotCatalogueEntry> readIndex(Path indexFile) throws IOException {
        try (Reader reader = Files.newBufferedReader(indexFile, StandardCharsets.UTF_8)) {
            JsonObject index = JsonParser.parseReader(reader).getAsJsonObject();
            if (index.get("schemaVersion").getAsInt() != INDEX_SCHEMA_VERSION) {
                throw new SnapshotValidationException("unsupported fare data index schema version");
            }
            JsonArray snapshots = index.getAsJsonArray("snapshots");
            if (snapshots == null) {
                throw new SnapshotValidationException("fare data index missing snapshots");
            }
            List<FareDataSnapshotCatalogueEntry> entries = new ArrayList<>();
            for (int i = 0; i < snapshots.size(); i++) {
                JsonObject row = snapshots.get(i).getAsJsonObject();
                entries.add(new FareDataSnapshotCatalogueEntry(
                        requiredString(row, "snapshotId"),
                        LocalDate.parse(requiredString(row, "validFrom")),
                        requiredString(row, "file")
                ));
            }
            entries.sort(Comparator.comparing(FareDataSnapshotCatalogueEntry::validFrom)
                    .thenComparing(FareDataSnapshotCatalogueEntry::snapshotId));
            return List.copyOf(entries);
        }
    }

    private List<FareDataSnapshotCatalogueEntry> scanSnapshotDirectory() throws IOException {
        Path snapshotsDirectory = baseDirectory.resolve("snapshots");
        if (!Files.exists(snapshotsDirectory)) {
            return List.of();
        }
        List<FareDataSnapshotCatalogueEntry> entries = new ArrayList<>();
        try (var stream = Files.list(snapshotsDirectory)) {
            for (Path path : stream
                    .filter(file -> file.getFileName().toString().endsWith(".json"))
                    .sorted()
                    .toList()) {
                FareDataSnapshot snapshot = codec.load(path);
                entries.add(new FareDataSnapshotCatalogueEntry(
                        snapshot.snapshotId(),
                        snapshot.validFrom(),
                        relativeFile(path)
                ));
            }
        }
        entries.sort(Comparator.comparing(FareDataSnapshotCatalogueEntry::validFrom)
                .thenComparing(FareDataSnapshotCatalogueEntry::snapshotId));
        return List.copyOf(entries);
    }

    private void writeIndex(List<FareDataSnapshotCatalogueEntry> entries) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", INDEX_SCHEMA_VERSION);
        JsonArray snapshots = new JsonArray();
        for (FareDataSnapshotCatalogueEntry entry : entries) {
            JsonObject row = new JsonObject();
            row.addProperty("snapshotId", entry.snapshotId());
            row.addProperty("validFrom", entry.validFrom().toString());
            row.addProperty("file", entry.file());
            snapshots.add(row);
        }
        root.add("snapshots", snapshots);
        fileStore.writeString(baseDirectory.resolve("index.json"), gson.toJson(root));
    }

    private JsonObject parseSnapshotObject(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new SnapshotValidationException("fare data snapshot JSON must not be blank");
        }
        try {
            var element = JsonParser.parseString(rawJson);
            if (!element.isJsonObject()) {
                throw new SnapshotValidationException("fare data snapshot must be a JSON object");
            }
            return element.getAsJsonObject();
        } catch (JsonParseException | IllegalStateException exception) {
            throw new SnapshotValidationException("malformed fare data snapshot JSON", exception);
        }
    }

    private JsonObject readSnapshotObject(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) {
                throw new SnapshotValidationException("fare data snapshot must be a JSON object");
            }
            return element.getAsJsonObject();
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to read fare data snapshot", exception);
        } catch (JsonParseException | IllegalStateException exception) {
            throw new SnapshotValidationException("malformed fare data snapshot JSON", exception);
        }
    }

    private Path snapshotPath(String file) {
        Path path = baseDirectory.resolve(file).normalize();
        if (!path.startsWith(baseDirectory.normalize())) {
            throw new SnapshotValidationException("fare data snapshot file is outside the fare data directory");
        }
        return path;
    }

    private void deleteUnreferencedSnapshotFiles(Set<String> importedFiles) throws IOException {
        Path snapshotsDirectory = baseDirectory.resolve("snapshots");
        if (!Files.exists(snapshotsDirectory)) {
            return;
        }
        try (var stream = Files.list(snapshotsDirectory)) {
            for (Path path : stream
                    .filter(file -> file.getFileName().toString().endsWith(".json"))
                    .toList()) {
                String relativeFile = relativeFile(path);
                if (!importedFiles.contains(relativeFile)) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    private static FareDataRouteCatalogueSummary routeCatalogueSummary(FareDataSnapshot snapshot) {
        Set<FareRoutePairKey> orderedPairs = new HashSet<>();
        int defaultCandidates = 0;
        int alternativeCandidates = 0;
        int generatedCandidates = 0;
        for (FareRouteCandidate candidate : snapshot.fareRouteCandidates()) {
            orderedPairs.add(new FareRoutePairKey(candidate.origin(), candidate.destination()));
            if (candidate.routingType() == RoutingType.DEFAULT) {
                defaultCandidates++;
            } else if (candidate.routingType() == RoutingType.ALTERNATIVE) {
                alternativeCandidates++;
            }
            if (candidate.source() == RouteCatalogueSource.GENERATED) {
                generatedCandidates++;
            }
        }

        List<String> warnings = new ArrayList<>();
        if (snapshot.fareRouteCandidates().isEmpty()) {
            warnings.add("No explicit fare route candidates; Fare Finder will use generated fallback where possible.");
        } else if (snapshot.routePricing().isEmpty()) {
            warnings.add("No route pricing rows; explicit candidates must resolve through fare-table fallback.");
        }
        if (generatedCandidates > 0) {
            warnings.add("Export includes generated or materialised candidates; review labels before publishing as operator data.");
        }
        int incompleteMjtCandidates = incompleteBeyondZoneNineMjtCandidateCount(snapshot);
        if (incompleteMjtCandidates > 0) {
            warnings.add(incompleteMjtCandidates + " beyond-zone-9 route "
                    + (incompleteMjtCandidates == 1 ? "candidate lacks" : "candidates lack")
                    + " full maximum journey time coverage under EXPLICIT_OVERRIDE_REQUIRED; journeys in uncovered time categories will not be closed on maximum journey time grounds.");
        }

        return new FareDataRouteCatalogueSummary(
                snapshot.snapshotId(),
                snapshot.validFrom(),
                snapshot.routeDescriptions().size(),
                snapshot.fareRouteCandidates().size(),
                snapshot.routePricing().size(),
                orderedPairs.size(),
                defaultCandidates,
                alternativeCandidates,
                generatedCandidates,
                warnings
        );
    }

    private static int incompleteBeyondZoneNineMjtCandidateCount(FareDataSnapshot snapshot) {
        if (!"EXPLICIT_OVERRIDE_REQUIRED".equals(snapshot.maximumJourneyTimePolicy().beyondZoneNineStrategy())) {
            return 0;
        }
        int result = 0;
        for (FareRouteCandidate candidate : snapshot.fareRouteCandidates()) {
            if (candidate.zones().maxNumber() <= 9) {
                continue;
            }
            Set<TimeCategory> coveredCategories = EnumSet.noneOf(TimeCategory.class);
            coveredCategories.addAll(candidate.mjtOverrideByTimeCategory().keySet());
            for (MaximumJourneyTimeOverride override : snapshot.index().maximumJourneyTimeOverridesByPair().getOrDefault(
                    new FareRoutePairKey(candidate.origin(), candidate.destination()),
                    List.of()
            )) {
                coveredCategories.add(override.timeCategory());
            }
            if (coveredCategories.size() < TimeCategory.values().length) {
                result++;
            }
        }
        return result;
    }

    private static JsonObject summaryObject(FareDataRouteCatalogueSummary summary) {
        JsonObject object = new JsonObject();
        object.addProperty("routeDescriptionCount", summary.routeDescriptionCount());
        object.addProperty("fareRouteCandidateCount", summary.fareRouteCandidateCount());
        object.addProperty("routePricingRowCount", summary.routePricingRowCount());
        object.addProperty("orderedPairCount", summary.orderedPairCount());
        object.addProperty("defaultCandidateCount", summary.defaultCandidateCount());
        object.addProperty("alternativeCandidateCount", summary.alternativeCandidateCount());
        object.addProperty("generatedCandidateCount", summary.generatedCandidateCount());
        JsonArray warnings = new JsonArray();
        for (String warning : summary.warnings()) {
            warnings.add(warning);
        }
        object.add("warnings", warnings);
        return object;
    }

    private static JsonArray arrayCopy(JsonObject object, String name) {
        JsonArray copy = new JsonArray();
        JsonArray source = object.has(name) && !object.get(name).isJsonNull()
                ? object.getAsJsonArray(name)
                : new JsonArray();
        for (JsonElement element : source) {
            copy.add(element.deepCopy());
        }
        return copy;
    }

    private static JsonObject exportableSnapshotObject(JsonObject object) {
        JsonObject copy = object.deepCopy().getAsJsonObject();
        copy.remove("travelcardProducts");
        return copy;
    }

    private static void validateSnapshotId(String snapshotId) {
        if (!SNAPSHOT_ID_PATTERN.matcher(snapshotId).matches()) {
            throw new SnapshotValidationException("fare data snapshot id must contain only letters, numbers, dots, underscores, and hyphens");
        }
    }

    private String relativeFile(Path path) {
        return baseDirectory.relativize(path).toString().replace('\\', '/');
    }

    private static String requiredString(JsonObject object, String name) {
        if (!object.has(name) || object.get(name).isJsonNull() || object.get(name).getAsString().isBlank()) {
            throw new SnapshotValidationException("missing required field: " + name);
        }
        return object.get(name).getAsString();
    }

    private record ImportedSnapshot(
            JsonObject object,
            FareDataSnapshotCatalogueEntry entry
    ) {
    }
}
