package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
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

public final class JsonConcessionClassRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonConcessionClassRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonConcessionClassRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<ConcessionClassConfiguration> availableClasses() {
        List<ConcessionClassConfiguration> values = new ArrayList<>();
        values.add(ConcessionClassConfiguration.ADULT);
        values.addAll(allConfiguredClasses().stream()
                .filter(ConcessionClassConfiguration::available)
                .filter(concessionClass -> !concessionClass.id().equals(DiscountEntitlement.ADULT.value()))
                .sorted(Comparator.comparing(ConcessionClassConfiguration::id))
                .toList());
        return List.copyOf(values);
    }

    public Optional<ConcessionClassConfiguration> findAvailable(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return availableClasses().stream()
                .filter(concessionClass -> concessionClass.id().equals(id))
                .findFirst();
    }

    public List<ConcessionClassConfiguration> allConfiguredClasses() {
        ensureFile();
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported concession class schema version");
            }
            JsonArray classes = root.getAsJsonArray("classes");
            List<ConcessionClassConfiguration> values = new ArrayList<>();
            for (int i = 0; i < classes.size(); i++) {
                values.add(gson.fromJson(classes.get(i), ConcessionClassConfiguration.class));
            }
            return List.copyOf(values);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read concession classes", exception);
        }
    }

    public void upsert(ConcessionClassConfiguration concessionClass) {
        List<ConcessionClassConfiguration> values = new ArrayList<>(allConfiguredClasses().stream()
                .filter(existing -> !existing.id().equals(concessionClass.id()))
                .toList());
        values.add(concessionClass);
        saveAll(values);
    }

    public void delete(String concessionClassId) {
        if (concessionClassId == null || concessionClassId.isBlank()) {
            throw new IllegalArgumentException("concession class id must not be blank");
        }
        if (concessionClassId.equals(DiscountEntitlement.ADULT.value())) {
            throw new IllegalArgumentException("the standard adult concession class cannot be deleted");
        }
        List<ConcessionClassConfiguration> values = new ArrayList<>(allConfiguredClasses().stream()
                .filter(existing -> !existing.id().equals(concessionClassId))
                .toList());
        saveAll(values);
    }

    public void replaceAll(List<ConcessionClassConfiguration> concessionClasses) {
        if (concessionClasses == null) {
            throw new IllegalArgumentException("concession classes must not be null");
        }
        Set<String> ids = new HashSet<>();
        for (ConcessionClassConfiguration concessionClass : concessionClasses) {
            if (concessionClass.id().equals(DiscountEntitlement.ADULT.value())) {
                throw new IllegalArgumentException("the standard adult concession class is implicit and must not be stored");
            }
            if (!ids.add(concessionClass.id())) {
                throw new IllegalArgumentException("duplicate concession class id: " + concessionClass.id());
            }
        }
        saveAll(concessionClasses);
    }

    private void saveAll(List<ConcessionClassConfiguration> concessionClasses) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonArray array = new JsonArray();
        for (ConcessionClassConfiguration concessionClass : concessionClasses) {
            array.add(gson.toJsonTree(concessionClass));
        }
        root.add("classes", array);
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save concession classes", exception);
        }
    }

    private void ensureFile() {
        if (Files.exists(file)) {
            return;
        }
        saveAll(List.of());
    }
}
