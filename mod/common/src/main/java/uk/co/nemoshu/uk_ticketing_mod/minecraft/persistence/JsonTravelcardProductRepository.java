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

public final class JsonTravelcardProductRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonTravelcardProductRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonTravelcardProductRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<TravelcardProductConfiguration> availableProducts() {
        return allProducts().stream()
                .filter(TravelcardProductConfiguration::available)
                .sorted(Comparator.comparing(TravelcardProductConfiguration::id))
                .toList();
    }

    public Optional<TravelcardProductConfiguration> findAvailable(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return availableProducts().stream()
                .filter(product -> product.id().equals(id))
                .findFirst();
    }

    public List<TravelcardProductConfiguration> allProducts() {
        ensureFile();
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported Travelcard product schema version");
            }
            JsonArray products = root.getAsJsonArray("products");
            List<TravelcardProductConfiguration> values = new ArrayList<>();
            for (int i = 0; i < products.size(); i++) {
                values.add(gson.fromJson(products.get(i), TravelcardProductConfiguration.class));
            }
            return List.copyOf(values);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read Travelcard products", exception);
        }
    }

    public void upsert(TravelcardProductConfiguration product) {
        List<TravelcardProductConfiguration> values = new ArrayList<>(allProducts().stream()
                .filter(existing -> !existing.id().equals(product.id()))
                .toList());
        values.add(product);
        saveAll(values);
    }

    public void delete(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException("Travelcard product id must not be blank");
        }
        List<TravelcardProductConfiguration> values = new ArrayList<>(allProducts().stream()
                .filter(existing -> !existing.id().equals(productId))
                .toList());
        saveAll(values);
    }

    public void replaceAll(List<TravelcardProductConfiguration> products) {
        if (products == null) {
            throw new IllegalArgumentException("Travelcard products must not be null");
        }
        Set<String> ids = new HashSet<>();
        for (TravelcardProductConfiguration product : products) {
            if (!ids.add(product.id())) {
                throw new IllegalArgumentException("duplicate Travelcard product id: " + product.id());
            }
        }
        saveAll(products);
    }

    private void saveAll(List<TravelcardProductConfiguration> products) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonArray array = new JsonArray();
        for (TravelcardProductConfiguration product : products) {
            array.add(gson.toJsonTree(product));
        }
        root.add("products", array);
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save Travelcard products", exception);
        }
    }

    private void ensureFile() {
        if (Files.exists(file)) {
            return;
        }
        saveAll(List.of());
    }
}
