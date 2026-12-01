package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WebConfigRepository {
    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public WebConfigRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    WebConfigRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public WebConfig load() {
        if (!Files.exists(file)) {
            return WebConfig.defaults();
        }
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            int schemaVersion = root.get("schemaVersion").getAsInt();
            if (schemaVersion != WebConfig.SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported web config schema version");
            }
            return gson.fromJson(root, WebConfig.class);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read web config", exception);
        }
    }
}
