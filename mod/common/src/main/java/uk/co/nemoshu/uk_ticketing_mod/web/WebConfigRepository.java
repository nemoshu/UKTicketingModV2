package uk.co.nemoshu.uk_ticketing_mod.web;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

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
            requireInteger(root, "schemaVersion");
            int schemaVersion = root.get("schemaVersion").getAsInt();
            if (schemaVersion != WebConfig.SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported web config schema version");
            }
            requireBoolean(root, "enabled");
            requireString(root, "host");
            requireInteger(root, "port");
            requireString(root, "basePath");
            if (!"/".equals(root.get("basePath").getAsString())) {
                throw new IllegalStateException("web config field basePath must be /");
            }
            return gson.fromJson(root, WebConfig.class);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read web config", exception);
        }
    }

    // A field that is missing or of the wrong type must refuse the file rather than take a default:
    // Gson would otherwise read a missing or non-boolean "enabled" as false and silently disable the server.
    private static JsonPrimitive requirePrimitive(JsonObject root, String name, String expected) {
        JsonElement value = root.get(name);
        if (value == null || !value.isJsonPrimitive()) {
            throw new IllegalStateException("web config field " + name + " must be " + expected);
        }
        return value.getAsJsonPrimitive();
    }

    private static void requireBoolean(JsonObject root, String name) {
        if (!requirePrimitive(root, name, "true or false").isBoolean()) {
            throw new IllegalStateException("web config field " + name + " must be true or false");
        }
    }

    private static void requireString(JsonObject root, String name) {
        if (!requirePrimitive(root, name, "a string").isString()) {
            throw new IllegalStateException("web config field " + name + " must be a string");
        }
    }

    private static void requireInteger(JsonObject root, String name) {
        JsonPrimitive value = requirePrimitive(root, name, "a whole number");
        if (!value.isNumber() || value.getAsBigDecimal().stripTrailingZeros().scale() > 0) {
            throw new IllegalStateException("web config field " + name + " must be a whole number");
        }
        try {
            value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException exception) {
            throw new IllegalStateException("web config field " + name + " must be a whole number", exception);
        }
    }
}
