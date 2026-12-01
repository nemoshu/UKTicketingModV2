package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

public final class JsonWebSessionRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path sessionsDirectory;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonWebSessionRepository(Path sessionsDirectory) {
        this(sessionsDirectory, TicketingGson.create(), new AtomicFileStore());
    }

    JsonWebSessionRepository(Path sessionsDirectory, Gson gson, AtomicFileStore fileStore) {
        this.sessionsDirectory = sessionsDirectory;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public Optional<WebSession> find(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return Optional.empty();
        }
        Path path = path(sessionId);
        if (!Files.exists(path)) {
            return Optional.empty();
        }
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(path)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported web session schema version");
            }
            JsonObject session = root.getAsJsonObject("session");
            return Optional.of(new WebSession(
                    session.get("sessionId").getAsString(),
                    PrincipalType.valueOf(session.get("principalType").getAsString()),
                    UUID.fromString(session.get("principalId").getAsString()),
                    Instant.parse(session.get("createdAt").getAsString()),
                    Instant.parse(session.get("lastSeenAt").getAsString()),
                    session.get("csrfToken").getAsString()
            ));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read web session", exception);
        }
    }

    public void save(WebSession session) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonObject object = new JsonObject();
        object.addProperty("sessionId", session.sessionId());
        object.addProperty("principalType", session.principalType().name());
        object.addProperty("principalId", session.principalId().toString());
        object.addProperty("createdAt", session.createdAt().toString());
        object.addProperty("lastSeenAt", session.lastSeenAt().toString());
        object.addProperty("csrfToken", session.csrfToken());
        root.add("session", object);
        try {
            Files.createDirectories(sessionsDirectory);
            fileStore.writeString(path(session.sessionId()), gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save web session", exception);
        }
    }

    public void delete(String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(path(sessionId));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to delete web session", exception);
        }
    }

    private Path path(String sessionId) {
        String filename = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(sessionId.getBytes(StandardCharsets.UTF_8));
        return sessionsDirectory.resolve(filename + ".json");
    }
}
