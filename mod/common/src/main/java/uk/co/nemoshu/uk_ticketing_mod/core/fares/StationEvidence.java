package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Station sets and groups exchanged by fare queries. Legacy fields always begin with '['. */
public final class StationEvidence {
    private static final String JSON = "json:";

    private StationEvidence() {
    }

    static String encodeStations(Set<StationId> stations) {
        return encodeIds(sortedIds(stations));
    }

    static String encodeIds(List<String> ids) {
        return ids.stream().anyMatch(StationEvidence::needsQuoting) ? JSON + array(ids) : ids.toString();
    }

    static String encodeGroups(List<Set<StationId>> groups) {
        if (groups.isEmpty()) {
            return "[]";
        }
        var lists = groups.stream().map(StationEvidence::sortedIds).toList();
        if (lists.stream().flatMap(List::stream).anyMatch(StationEvidence::needsQuoting)) {
            JsonArray result = new JsonArray();
            lists.forEach(ids -> result.add(array(ids)));
            return JSON + result;
        }
        return lists.stream().map(List::toString).collect(Collectors.joining(";"));
    }

    private static List<String> sortedIds(Set<StationId> stations) {
        return stations.stream().map(StationId::value).sorted().toList();
    }

    static boolean needsQuoting(String value) {
        return !value.equals(value.trim()) || value.contains(",") || value.contains(";")
                || value.contains("[") || value.contains("]");
    }

    private static JsonArray array(List<String> ids) {
        JsonArray result = new JsonArray();
        ids.forEach(result::add);
        return result;
    }

    public static List<Set<StationId>> groups(String text) {
        if (text == null || text.isBlank() || text.equals("[]")) {
            return List.of();
        }
        if (text.startsWith(JSON)) {
            List<Set<StationId>> result = new ArrayList<>();
            for (var group : JsonParser.parseString(text.substring(JSON.length())).getAsJsonArray()) {
                result.add(readArray(group.getAsJsonArray()));
            }
            return result;
        }
        return Arrays.stream(text.split(";")).map(StationEvidence::legacyStations)
                .filter(group -> !group.isEmpty()).toList();
    }

    public static Set<StationId> stations(String text) {
        return text.startsWith(JSON)
                ? readArray(JsonParser.parseString(text.substring(JSON.length())).getAsJsonArray())
                : legacyStations(text);
    }

    private static Set<StationId> readArray(JsonArray array) {
        Set<StationId> result = new LinkedHashSet<>();
        for (var id : array) {
            result.add(new StationId(id.getAsString()));
        }
        return result;
    }

    private static Set<StationId> legacyStations(String text) {
        String body = text.trim();
        if (body.startsWith("[") && body.endsWith("]")) {
            body = body.substring(1, body.length() - 1);
        }
        Set<StationId> result = new LinkedHashSet<>();
        for (String token : body.split(",")) {
            if (!token.isBlank()) {
                result.add(new StationId(token.trim()));
            }
        }
        return result;
    }
}
