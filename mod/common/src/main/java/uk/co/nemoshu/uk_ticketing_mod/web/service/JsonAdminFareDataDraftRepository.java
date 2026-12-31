package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class JsonAdminFareDataDraftRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path directory;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonAdminFareDataDraftRepository(Path directory) {
        this(directory, TicketingGson.create(), new AtomicFileStore());
    }

    JsonAdminFareDataDraftRepository(Path directory, Gson gson, AtomicFileStore fileStore) {
        if (directory == null) {
            throw new IllegalArgumentException("fare data draft directory must not be null");
        }
        this.directory = directory;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<AdminFareDataDraft> all() {
        if (!Files.exists(directory)) {
            return List.of();
        }
        try (var stream = Files.list(directory)) {
            return stream
                    .filter(path -> path.getFileName().toString().endsWith(".json"))
                    .map(this::read)
                    .sorted(Comparator.comparing(AdminFareDataDraft::updatedAt).reversed()
                            .thenComparing(AdminFareDataDraft::draftId))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to list fare data drafts", exception);
        }
    }

    public Optional<AdminFareDataDraft> find(String draftId) {
        if (draftId == null || !validDraftId(draftId)) {
            return Optional.empty();
        }
        Path file = draftFile(draftId);
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        return Optional.of(read(file)).filter(draft -> draft.draftId().equals(draftId));
    }

    public void save(AdminFareDataDraft draft) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.addProperty("draftId", draft.draftId());
        root.addProperty("displayName", draft.displayName());
        draft.baseSnapshotId().ifPresent(value -> root.addProperty("baseSnapshotId", value));
        root.addProperty("createdAt", draft.createdAt().toString());
        root.addProperty("updatedAt", draft.updatedAt().toString());
        root.add("snapshot", draft.snapshotCopy());
        try {
            Files.createDirectories(directory);
            fileStore.writeString(draftFile(draft.draftId()), gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save fare data draft", exception);
        }
    }

    private AdminFareDataDraft read(Path file) {
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported fare data draft schema version");
            }
            return new AdminFareDataDraft(
                    requiredString(root, "draftId"),
                    requiredString(root, "displayName"),
                    root.has("baseSnapshotId") && !root.get("baseSnapshotId").isJsonNull()
                            ? Optional.of(root.get("baseSnapshotId").getAsString())
                            : Optional.empty(),
                    root.getAsJsonObject("snapshot"),
                    Instant.parse(requiredString(root, "createdAt")),
                    Instant.parse(requiredString(root, "updatedAt"))
            );
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read fare data draft", exception);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("malformed fare data draft", exception);
        }
    }

    private static boolean validDraftId(String draftId) {
        return draftId.matches("[A-Za-z0-9_.-]+");
    }

    private Path draftFile(String draftId) {
        if (!validDraftId(draftId)) {
            throw new IllegalArgumentException("fare data draft id must contain only letters, numbers, dots, underscores, and hyphens");
        }
        return directory.resolve(draftId + ".json");
    }

    private static String requiredString(JsonObject object, String name) {
        if (!object.has(name) || object.get(name).isJsonNull() || object.get(name).getAsString().isBlank()) {
            throw new IllegalStateException("missing fare data draft field: " + name);
        }
        return object.get(name).getAsString();
    }
}
