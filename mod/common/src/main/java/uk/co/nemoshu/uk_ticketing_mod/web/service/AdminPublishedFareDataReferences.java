package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class AdminPublishedFareDataReferences {
    private final JsonFareDataSnapshotStore snapshotStore;
    private final RailwayClock railwayClock;

    public AdminPublishedFareDataReferences(Path fareDataDirectory, RailwayClock railwayClock) {
        this(new JsonFareDataSnapshotStore(fareDataDirectory), railwayClock);
    }

    AdminPublishedFareDataReferences(JsonFareDataSnapshotStore snapshotStore, RailwayClock railwayClock) {
        if (snapshotStore == null || railwayClock == null) {
            throw new IllegalArgumentException("published fare-data reference dependencies must not be null");
        }
        this.snapshotStore = snapshotStore;
        this.railwayClock = railwayClock;
    }

    public References references(Instant now) {
        if (now == null) {
            throw new IllegalArgumentException("reference time must not be null");
        }
        LocalDate railwayDate = railwayClock.railwayDate(now);
        List<JsonObject> published = snapshotStore.exportSnapshots();
        LocalDate activeValidFrom = published.stream()
                .map(snapshot -> LocalDate.parse(snapshot.get("validFrom").getAsString()))
                .filter(validFrom -> !validFrom.isAfter(railwayDate))
                .max(LocalDate::compareTo)
                .orElse(null);

        Map<String, Option> stations = new LinkedHashMap<>();
        Set<String> discounts = new LinkedHashSet<>();
        discounts.add(DiscountEntitlement.ADULT.value());
        for (JsonObject snapshot : published) {
            LocalDate validFrom = LocalDate.parse(snapshot.get("validFrom").getAsString());
            if (activeValidFrom != null && validFrom.isBefore(activeValidFrom)) {
                continue;
            }
            for (JsonElement element : array(snapshot, "stations")) {
                JsonObject station = element.getAsJsonObject();
                String id = station.get("id").getAsString();
                stations.putIfAbsent(id, new Option(id, stationLabel(station)));
            }
            collectDiscounts(snapshot, discounts);
        }

        List<Option> stationOptions = stations.values().stream()
                .sorted(Comparator.comparing(Option::label, String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(Option::value))
                .toList();
        List<Option> discountOptions = discounts.stream()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .map(value -> new Option(value, value.equals(DiscountEntitlement.ADULT.value()) ? "Adult" : value))
                .toList();
        return new References(stationOptions, discountOptions);
    }

    private static String stationLabel(JsonObject station) {
        String name = station.has("name") ? station.get("name").getAsString() : station.get("id").getAsString();
        List<String> zones = new ArrayList<>();
        for (JsonElement zone : array(station, "zones")) {
            zones.add(zone.getAsString());
        }
        return zones.isEmpty() ? name : name + " (zone" + (zones.size() == 1 ? " " : "s ") + String.join(", ", zones) + ")";
    }

    private static void collectDiscounts(JsonElement element, Set<String> discounts) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectDiscounts(child, discounts);
            }
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
            if (entry.getKey().equals("discount") && entry.getValue().isJsonPrimitive()) {
                String value = entry.getValue().getAsString().trim();
                if (!value.isEmpty()) {
                    discounts.add(value);
                }
            } else {
                collectDiscounts(entry.getValue(), discounts);
            }
        }
    }

    private static JsonArray array(JsonObject object, String name) {
        JsonArray array = object.getAsJsonArray(name);
        return array == null ? new JsonArray() : array;
    }

    public record Option(String value, String label) {
        public Option {
            if (value == null || value.isBlank() || label == null || label.isBlank()) {
                throw new IllegalArgumentException("admin reference option fields must not be blank");
            }
        }
    }

    public record References(List<Option> stations, List<Option> discounts) {
        public References {
            stations = stations == null ? List.of() : List.copyOf(stations);
            discounts = discounts == null ? List.of() : List.copyOf(discounts);
        }

        public void requireStation(String stationId) {
            requireKnown(stations, stationId, "rail station");
        }

        public void requireDiscount(String discount) {
            requireKnown(discounts, discount, "discount entitlement");
        }

        private static void requireKnown(List<Option> options, String value, String label) {
            String normalised = value == null ? "" : value.trim();
            if (normalised.isEmpty() || options.stream().noneMatch(option -> option.value().equals(normalised))) {
                throw new IllegalArgumentException(label + " is not recognised: " + normalised);
            }
        }
    }
}
