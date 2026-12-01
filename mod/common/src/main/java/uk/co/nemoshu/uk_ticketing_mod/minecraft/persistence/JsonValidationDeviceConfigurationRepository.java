package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class JsonValidationDeviceConfigurationRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonValidationDeviceConfigurationRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonValidationDeviceConfigurationRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<ValidationDeviceConfiguration> all() {
        ensureFile();
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported validation device configuration schema version");
            }
            JsonArray devices = root.getAsJsonArray("devices");
            List<ValidationDeviceConfiguration> values = new ArrayList<>();
            for (int i = 0; i < devices.size(); i++) {
                values.add(gson.fromJson(devices.get(i), ValidationDeviceConfiguration.class));
            }
            values.sort(Comparator.comparing(ValidationDeviceConfiguration::configurationNumber));
            return List.copyOf(values);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read validation device configurations", exception);
        }
    }

    public Optional<ValidationDeviceConfiguration> find(String configurationNumber) {
        if (configurationNumber == null || configurationNumber.isBlank()) {
            return Optional.empty();
        }
        String key = configurationNumber.trim();
        return all().stream()
                .filter(configuration -> configuration.configurationNumber().equals(key))
                .findFirst();
    }

    public void upsert(ValidationDeviceConfiguration configuration) {
        List<ValidationDeviceConfiguration> values = new ArrayList<>(all().stream()
                .filter(existing -> !existing.configurationNumber().equals(configuration.configurationNumber()))
                .toList());
        values.add(configuration);
        saveAll(values);
    }

    public void delete(String configurationNumber) {
        if (configurationNumber == null || configurationNumber.isBlank()) {
            throw new IllegalArgumentException("configuration number must not be blank");
        }
        List<ValidationDeviceConfiguration> values = new ArrayList<>(all().stream()
                .filter(existing -> !existing.configurationNumber().equals(configurationNumber.trim()))
                .toList());
        saveAll(values);
    }

    public void replaceAll(List<ValidationDeviceConfiguration> configurations) {
        if (configurations == null) {
            throw new IllegalArgumentException("validation device configurations must not be null");
        }
        Set<String> configurationNumbers = new HashSet<>();
        for (ValidationDeviceConfiguration configuration : configurations) {
            if (!configurationNumbers.add(configuration.configurationNumber())) {
                throw new IllegalArgumentException("duplicate validation device configuration number: " + configuration.configurationNumber());
            }
        }
        saveAll(configurations);
    }

    private void saveAll(List<ValidationDeviceConfiguration> configurations) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonArray array = new JsonArray();
        configurations.stream()
                .sorted(Comparator.comparing(ValidationDeviceConfiguration::configurationNumber))
                .map(gson::toJsonTree)
                .forEach(array::add);
        root.add("devices", array);
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save validation device configurations", exception);
        }
    }

    private void ensureFile() {
        if (Files.exists(file)) {
            return;
        }
        saveAll(List.of());
    }
}
