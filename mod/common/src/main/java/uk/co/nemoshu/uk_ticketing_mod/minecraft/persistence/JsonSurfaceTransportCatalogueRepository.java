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

public final class JsonSurfaceTransportCatalogueRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonSurfaceTransportCatalogueRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonSurfaceTransportCatalogueRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        if (file == null) {
            throw new IllegalArgumentException("surface transport catalogue file must not be null");
        }
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<BusRouteConfiguration> busRoutes() {
        return snapshot().busRoutes();
    }

    public List<TramStopConfiguration> tramStops() {
        return snapshot().tramStops();
    }

    public Optional<BusRouteConfiguration> findBusRoute(String routeId) {
        if (routeId == null || routeId.isBlank()) {
            return Optional.empty();
        }
        String key = routeId.trim();
        return busRoutes().stream()
                .filter(route -> route.routeId().equals(key))
                .findFirst();
    }

    public Optional<TramStopConfiguration> findTramStop(String stopId) {
        if (stopId == null || stopId.isBlank()) {
            return Optional.empty();
        }
        String key = stopId.trim();
        return tramStops().stream()
                .filter(stop -> stop.stopId().equals(key))
                .findFirst();
    }

    public void upsertBusRoute(BusRouteConfiguration route) {
        Snapshot current = snapshot();
        List<BusRouteConfiguration> routes = new ArrayList<>(current.busRoutes().stream()
                .filter(existing -> !existing.routeId().equals(route.routeId()))
                .toList());
        routes.add(route);
        saveAll(routes, current.tramStops());
    }

    public void upsertTramStop(TramStopConfiguration stop) {
        Snapshot current = snapshot();
        List<TramStopConfiguration> stops = new ArrayList<>(current.tramStops().stream()
                .filter(existing -> !existing.stopId().equals(stop.stopId()))
                .toList());
        stops.add(stop);
        saveAll(current.busRoutes(), stops);
    }

    public void deleteBusRoute(String routeId) {
        String key = BusRouteConfiguration.normaliseIdentifier(routeId, "bus route id");
        Snapshot current = snapshot();
        saveAll(
                current.busRoutes().stream()
                        .filter(existing -> !existing.routeId().equals(key))
                        .toList(),
                current.tramStops()
        );
    }

    public void deleteTramStop(String stopId) {
        String key = BusRouteConfiguration.normaliseIdentifier(stopId, "tram stop id");
        Snapshot current = snapshot();
        saveAll(
                current.busRoutes(),
                current.tramStops().stream()
                        .filter(existing -> !existing.stopId().equals(key))
                        .toList()
        );
    }

    public void replaceSections(
            Optional<List<BusRouteConfiguration>> busRoutes,
            Optional<List<TramStopConfiguration>> tramStops
    ) {
        Snapshot current = snapshot();
        saveAll(
                busRoutes == null || busRoutes.isEmpty() ? current.busRoutes() : busRoutes.get(),
                tramStops == null || tramStops.isEmpty() ? current.tramStops() : tramStops.get()
        );
    }

    public void replaceAll(
            List<BusRouteConfiguration> busRoutes,
            List<TramStopConfiguration> tramStops
    ) {
        saveAll(busRoutes, tramStops);
    }

    private Snapshot snapshot() {
        ensureFile();
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported surface transport catalogue schema version");
            }
            return new Snapshot(
                    busRoutes(root.getAsJsonArray("busRoutes")),
                    tramStops(root.getAsJsonArray("tramStops"))
            );
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read surface transport catalogue", exception);
        }
    }

    private List<BusRouteConfiguration> busRoutes(JsonArray array) {
        List<BusRouteConfiguration> values = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            values.add(gson.fromJson(array.get(i), BusRouteConfiguration.class));
        }
        values.sort(Comparator.comparing(BusRouteConfiguration::routeId));
        return List.copyOf(values);
    }

    private List<TramStopConfiguration> tramStops(JsonArray array) {
        List<TramStopConfiguration> values = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            values.add(gson.fromJson(array.get(i), TramStopConfiguration.class));
        }
        values.sort(Comparator.comparing(TramStopConfiguration::stopId));
        return List.copyOf(values);
    }

    private void saveAll(
            List<BusRouteConfiguration> busRoutes,
            List<TramStopConfiguration> tramStops
    ) {
        if (busRoutes == null || tramStops == null) {
            throw new IllegalArgumentException("surface transport catalogue sections must not be null");
        }
        validate(busRoutes, tramStops);
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.add("busRoutes", array(busRoutes, Comparator.comparing(BusRouteConfiguration::routeId)));
        root.add("tramStops", array(tramStops, Comparator.comparing(TramStopConfiguration::stopId)));
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save surface transport catalogue", exception);
        }
    }

    private <T> JsonArray array(List<T> values, Comparator<T> comparator) {
        JsonArray array = new JsonArray();
        values.stream().sorted(comparator).map(gson::toJsonTree).forEach(array::add);
        return array;
    }

    private void validate(
            List<BusRouteConfiguration> busRoutes,
            List<TramStopConfiguration> tramStops
    ) {
        unique(busRoutes, BusRouteConfiguration::routeId, "bus route id");
        unique(tramStops, TramStopConfiguration::stopId, "tram stop id");
    }

    private <T> Set<String> unique(List<T> values, java.util.function.Function<T, String> keyExtractor, String label) {
        Set<String> keys = new HashSet<>();
        for (T value : values) {
            String key = keyExtractor.apply(value);
            if (!keys.add(key)) {
                throw new IllegalArgumentException("duplicate " + label + ": " + key);
            }
        }
        return keys;
    }

    private void ensureFile() {
        if (Files.exists(file)) {
            return;
        }
        saveAll(List.of(), List.of());
    }

    private record Snapshot(
            List<BusRouteConfiguration> busRoutes,
            List<TramStopConfiguration> tramStops
    ) {
        private Snapshot {
            busRoutes = List.copyOf(busRoutes);
            tramStops = List.copyOf(tramStops);
        }
    }
}
