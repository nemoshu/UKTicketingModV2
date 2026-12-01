package uk.co.nemoshu.uk_ticketing_mod.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.List;

final class CapApplicabilityDisplay {
    private CapApplicabilityDisplay() {
    }

    static List<String> summaries(String detailsJson) {
        if (detailsJson == null || detailsJson.isBlank()) {
            return List.of();
        }
        JsonArray details = JsonParser.parseString(detailsJson).getAsJsonArray();
        List<String> summaries = new ArrayList<>();
        for (JsonElement element : details) {
            JsonObject detail = element.getAsJsonObject();
            List<String> journeys = strings(detail.getAsJsonArray("journeys"));
            List<String> peakStatuses = strings(detail.getAsJsonArray("farePeakStatuses"));
            List<String> origins = strings(detail.getAsJsonArray("origins"));
            List<String> modes = new ArrayList<>();
            if (journeys.contains("RAIL")) {
                String rail = peakStatuses.equals(List.of("OFF_PEAK")) ? "off-peak rail journeys"
                        : peakStatuses.equals(List.of("PEAK")) ? "peak rail journeys" : "rail journeys";
                modes.add(rail);
            }
            if (journeys.contains("BUS")) {
                modes.add("bus journeys");
            }
            if (journeys.contains("TRAM")) {
                modes.add("eligible tram journeys");
            }
            String time = detail.get("start").getAsString().equals("04:30")
                    && detail.get("end").getAsString().equals("04:30")
                    && detail.get("endNextDay").getAsBoolean()
                    ? "throughout the railway day"
                    : detail.get("start").getAsString() + " to " + detail.get("end").getAsString()
                    + (detail.get("endNextDay").getAsBoolean() ? " next day" : "");
            String summary = String.join(", ", modes) + "; " + time;
            if (!origins.isEmpty()) {
                summary += "; starting at " + String.join(", ", origins);
            }
            summaries.add(summary);
        }
        return List.copyOf(summaries);
    }

    private static List<String> strings(JsonArray values) {
        if (values == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (JsonElement value : values) {
            result.add(value.getAsString());
        }
        return result;
    }
}
