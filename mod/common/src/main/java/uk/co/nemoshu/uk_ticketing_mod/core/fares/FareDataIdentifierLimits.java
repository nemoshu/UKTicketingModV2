package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;
import java.util.function.BiConsumer;

/** Checks newly supplied data without restricting reads of earlier snapshots. */
public final class FareDataIdentifierLimits {
    private static final int SNAPSHOT_LIMIT = 250;
    private static final int ITEM_LIMIT = 256;

    private FareDataIdentifierLimits() {}

    public static String problem(String field, String label, String value) {
        if ("snapshotId".equals(field) || "targetSnapshotId".equals(field)) {
            return value.length() > SNAPSHOT_LIMIT ? label + " must be at most 250 characters." : null;
        }
        return value.length() > ITEM_LIMIT ? label + " must be at most 256 UTF-16 units." : null;
    }

    private static void checkRow(JsonObject row, String path, BiConsumer<String, String> messages, String... fields) {
        for (String field : fields) {
            JsonElement value = row.get(field);
            if (value != null && value.isJsonPrimitive()) {
                String error = problem(field, path + "." + field, value.getAsString());
                if (error != null) {
                    messages.accept(path + "." + field, error);
                }
            }
        }
    }

    // Apply the limit to each component before URL or Base64 encoding, never to the encoded row key.
    public static void check(JsonObject snapshot, String path, BiConsumer<String, String> messages) {
        checkRow(snapshot, path, messages, "snapshotId");
        for (String section : List.of("stations", "stationGroups", "fareScales", "fareScaleRules",
                "fareRouteCandidates", "capIdentities")) {
            rows(snapshot, path, messages, section, "id");
        }
        rows(snapshot, path, messages, "routeDescriptions", "routeId");
        rows(snapshot, path, messages, "fareTable", "fareScale", "discount");
        rows(snapshot, path, messages, "stationPairFares", "origin", "destination", "discount");
        rows(snapshot, path, messages, "routePricing", "candidateId", "discount");
        rows(snapshot, path, messages, "capLevels", "capIdentity", "discount");
        rows(snapshot, path, messages, "busTramFares", "discount");
        for (String section : List.of("entryCharges", "noEntryExitCharges")) {
            rows(snapshot, path, messages, section, "station", "discount");
        }
        rows(snapshot, path, messages, "maximumJourneyTimeOverrides", "origin", "destination");
        if (snapshot.has("maximumJourneyTimePolicy") && snapshot.get("maximumJourneyTimePolicy").isJsonObject()) {
            rows(snapshot.getAsJsonObject("maximumJourneyTimePolicy"), path + ".maximumJourneyTimePolicy",
                    messages, "extraChunks", "origin", "destination");
        }
        if (snapshot.has("transportNetwork") && snapshot.get("transportNetwork").isJsonObject()) {
            for (String section : List.of("nodes", "osiLinks")) {
                rows(snapshot.getAsJsonObject("transportNetwork"), path + ".transportNetwork", messages, section, "id");
            }
        }
    }

    private static void rows(JsonObject parent, String path, BiConsumer<String, String> messages,
                             String section, String... fields) {
        if (parent.has(section) && parent.get(section).isJsonArray()) {
            int index = 0;
            for (JsonElement row : parent.getAsJsonArray(section)) {
                if (row.isJsonObject()) {
                    checkRow(row.getAsJsonObject(), path + "." + section + "[" + index + "]", messages, fields);
                }
                index++;
            }
        }
    }
}
