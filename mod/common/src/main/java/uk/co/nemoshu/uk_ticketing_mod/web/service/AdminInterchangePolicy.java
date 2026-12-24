package uk.co.nemoshu.uk_ticketing_mod.web.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

final class AdminInterchangePolicy {
    private AdminInterchangePolicy() {
    }

    // The adapters use the JVM's default locale when the block is placed. A saved
    // id may therefore contain dotless i even after the world moves to another host.
    private static final Set<String> DEVICE_PREFIXES = java.util.Arrays.stream(ValidationDeviceMode.values())
            .map(mode -> mode.effectiveDeviceClass().name())
            .flatMap(name -> java.util.stream.Stream.of(name.toLowerCase(Locale.ROOT), name.toLowerCase(Locale.forLanguageTag("tr"))))
            .collect(java.util.stream.Collectors.toUnmodifiableSet());
    private static final Pattern DEVICE_POSITION = Pattern.compile("-(-?[0-9]{1,10})-(-?[0-9]{1,10})-(-?[0-9]{1,10})");

    private static boolean isPlacedDeviceId(String id) {
        int separator = id.indexOf('-');
        if (separator < 0 || !DEVICE_PREFIXES.contains(id.substring(0, separator))) {
            return false;
        }
        var coordinates = DEVICE_POSITION.matcher(id.substring(separator));
        if (!coordinates.matches()) {
            return false;
        }
        for (int i = 1; i <= 3; i++) {
            String part = coordinates.group(i);
            try {
                if (!Integer.toString(Integer.parseInt(part)).equals(part)) {
                    return false;
                }
            } catch (NumberFormatException outOfRange) {
                return false;
            }
        }
        return true;
    }

    static String deviceIssue(String id, Set<String> configurations) {
        if (configurations.contains(id)) {
            return "This is a managed configuration number.";
        }
        return isPlacedDeviceId(id) ? null : "This does not have the form of a placed device id.";
    }

    static JsonArray links(JsonObject snapshot) {
        var network = snapshot.get("transportNetwork");
        if (network == null || network.isJsonNull()) {
            return new JsonArray();
        }
        var links = network.getAsJsonObject().getAsJsonArray("osiLinks");
        return links == null ? new JsonArray() : links;
    }

    static boolean sameStation(JsonObject link) {
        return link.get("fromStation").getAsString().equals(link.get("toStation").getAsString());
    }

    static boolean emptyGroup(JsonObject link, String field) {
        return !link.has(field) || link.getAsJsonArray(field).size() == 0;
    }

    // The strict snapshot decoder has already checked station references, group pairing and overlap.
    static void checkImport(
            JsonObject snapshot, int i, Set<String> configurations, List<AdminValidationMessage> errors
    ) {
        JsonArray links = links(snapshot);
        for (int j = 0; j < links.size(); j++) {
            JsonObject link = links.get(j).getAsJsonObject();
            if (!sameStation(link)) {
                continue;
            }
            String path = "fareDataSnapshots[" + i + "].transportNetwork.osiLinks[" + j + "]";
            if (emptyGroup(link, "fromDeviceIds") || emptyGroup(link, "toDeviceIds")) {
                errors.add(AdminValidationMessage.error(path,
                        "For a link within one station, supply device ids for both gatelines or remove the link."));
                continue;
            }
            for (String field : List.of("fromDeviceIds", "toDeviceIds")) {
                JsonArray devices = link.getAsJsonArray(field);
                for (int k = 0; k < devices.size(); k++) {
                    var value = devices.get(k);
                    String issue = value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                            ? deviceIssue(value.getAsString(), configurations) : "Expected a device id string.";
                    if (issue != null) {
                        errors.add(AdminValidationMessage.error(path + "." + field + "[" + k + "]",
                                issue + " Ask an operator to check /data get block <x> <y> <z> deviceId."));
                    }
                }
            }
        }
    }
}
