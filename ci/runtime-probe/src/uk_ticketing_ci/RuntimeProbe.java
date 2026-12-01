package uk_ticketing_ci;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwarePresentationRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.zip.ZipFile;

/**
 * CI-only probe (Plan 018 section 3.1), loaded beside the built distributable on an installed Fabric server and never
 * packaged with it. It records which com.google.gson.Gson class the production TicketingGson actually resolves inside
 * Knot, and replays the fixed #317 storage corpus through the production codecs under that runtime resolution.
 *
 * The replay transform, jsonEqual and byte comparison are the retained 05-replay StorageCorpusProbe replay path,
 * unchanged. Differences: generate mode and the testing-fixture imports are removed, and the unknown-schema check
 * edits a copy of the golden rich card instead of saving a fixture card first.
 */
public final class RuntimeProbe implements net.fabricmc.api.ModInitializer {
    private static final String GSON_CLASS = "com/google/gson/Gson.class";
    private static final CardNumber CARD = new CardNumber("9903160001");
    private static final Gson PRETTY = TicketingGson.create();
    private static final Gson COMPACT = TicketingGson.createCompact();

    @Override
    public void onInitialize() {
        String input = System.getProperty("uktm.ci.probe.input");
        String output = System.getProperty("uktm.ci.probe.output");
        if (input == null || output == null) {
            return;
        }
        JsonObject report = new JsonObject();
        try {
            report.addProperty("java", System.getProperty("java.runtime.version"));
            report.add("gson", gsonOrigin());
            report.add("replay", replay(Path.of(input), Path.of(output, "replay")));
        } catch (Throwable failure) {
            report.addProperty("probe_error", failure.toString());
        }
        try {
            Files.createDirectories(Path.of(output));
            Files.writeString(Path.of(output, "probe-report.json"), PRETTY.toJson(report) + "\n");
        } catch (Exception failure) {
            System.out.println("UKTM CI runtime probe: report write failed " + failure);
        }
        System.out.println("UKTM CI runtime probe: complete");
    }

    private static JsonObject gsonOrigin() throws Exception {
        Class<?> viaTicketing = Class.forName("com.google.gson.Gson", false, TicketingGson.class.getClassLoader());
        Class<?> instance = TicketingGson.create().getClass();
        JsonObject gson = new JsonObject();
        gson.add("resolved_by_ticketing_gson_loader", describe(viaTicketing));
        gson.add("ticketing_gson_create_instance_class", describe(instance));
        gson.add("probe_linked", describe(Gson.class));
        gson.addProperty("same_class_all_views", viaTicketing == instance && instance == Gson.class);
        gson.addProperty("ticketing_gson_loader", String.valueOf(TicketingGson.class.getClassLoader()));
        CodeSource common = TicketingGson.class.getProtectionDomain().getCodeSource();
        gson.addProperty("ticketing_gson_code_source", common == null ? null : String.valueOf(common.getLocation()));
        return gson;
    }

    private static JsonObject describe(Class<?> type) {
        JsonObject result = new JsonObject();
        result.addProperty("class", type.getName());
        result.addProperty("loader", String.valueOf(type.getClassLoader()));
        result.addProperty("identity", System.identityHashCode(type));
        result.addProperty("implementation_version", type.getPackage() == null ? null : type.getPackage().getImplementationVersion());
        CodeSource source = type.getProtectionDomain().getCodeSource();
        URL location = source == null ? null : source.getLocation();
        result.addProperty("code_source", String.valueOf(location));
        try {
            result.addProperty("code_source_class_sha256", sha(readFromCodeSource(location)));
        } catch (Exception failure) {
            result.addProperty("code_source_class_error", failure.toString());
        }
        try (InputStream stream = type.getClassLoader().getResourceAsStream(GSON_CLASS)) {
            result.addProperty("loader_resource_class_sha256", stream == null ? null : sha(stream.readAllBytes()));
        } catch (Exception failure) {
            result.addProperty("loader_resource_class_error", failure.toString());
        }
        return result;
    }

    private static byte[] readFromCodeSource(URL location) throws Exception {
        if (location == null) {
            throw new IllegalStateException("no code source");
        }
        if ("file".equals(location.getProtocol())) {
            Path path = Path.of(location.toURI());
            if (Files.isDirectory(path)) {
                return Files.readAllBytes(path.resolve(GSON_CLASS));
            }
            try (ZipFile zip = new ZipFile(path.toFile())) {
                var entry = zip.getEntry(GSON_CLASS);
                if (entry == null) {
                    throw new IllegalStateException("Gson.class not in " + path);
                }
                try (InputStream stream = zip.getInputStream(entry)) {
                    return stream.readAllBytes();
                }
            }
        }
        String text = location.toString();
        URL inner = new URL(text.endsWith("/") ? text + GSON_CLASS : "jar:" + text + "!/" + GSON_CLASS);
        try (InputStream stream = inner.openStream()) {
            return stream.readAllBytes();
        }
    }

    private static JsonObject replay(Path root, Path output) throws Exception {
        if (Files.exists(output)) {
            throw new IllegalArgumentException("Output directory must be new");
        }
        Files.createDirectories(output);
        JsonArray results = new JsonArray();
        boolean allEqual = true;
        try (var files = Files.walk(root)) {
            for (Path file : files.filter(Files::isRegularFile).filter(RuntimeProbe::isPayload).sorted().toList()) {
                String relative = root.relativize(file).toString();
                String original = Files.readString(file);
                String transformed = transform(relative, original);
                Path destination = output.resolve(relative);
                Files.createDirectories(destination.getParent());
                Files.writeString(destination, transformed);
                JsonObject result = new JsonObject();
                result.addProperty("path", relative);
                result.addProperty("input_sha256", sha(original.getBytes(StandardCharsets.UTF_8)));
                result.addProperty("output_sha256", sha(transformed.getBytes(StandardCharsets.UTF_8)));
                result.addProperty("byte_equal", original.equals(transformed));
                result.addProperty("json_equal", jsonEqual(original, transformed, relative.endsWith(".jsonl")));
                allEqual &= original.equals(transformed);
                results.add(result);
            }
        }
        JsonObject replay = new JsonObject();
        replay.add("files", results);
        replay.addProperty("all_byte_equal", allEqual);
        replay.addProperty("unknown_schema_rejected_without_write",
                unknownSchemaCheck(root.resolve("cards/OTkwMzE2MDAwMQ.json"), output.resolve("negative-schema/cards")));
        return replay;
    }

    private static boolean isPayload(Path path) {
        return path.toString().endsWith(".json") || path.toString().endsWith(".jsonl");
    }

    private static <T> JsonElement typed(JsonElement input, Class<T> type) {
        T value = PRETTY.fromJson(input, type);
        JsonElement output = PRETTY.toJsonTree(value, type);
        if (!value.equals(PRETTY.fromJson(output, type))) throw new AssertionError("Typed equality failed: " + type);
        return output;
    }

    private static void replaceArray(JsonObject parent, String field, Class<?> type) {
        JsonArray transformed = new JsonArray();
        for (JsonElement entry : parent.getAsJsonArray(field)) transformed.add(typed(entry, type));
        parent.add(field, transformed);
    }

    private static String transform(String relative, String value) {
        if (relative.endsWith(".jsonl")) {
            StringBuilder output = new StringBuilder();
            for (String line : value.lines().toList()) {
                Class<?> type = relative.startsWith("tap-records/") ? FirmwareTapRecord.class : PomHistoryEvent.class;
                output.append(COMPACT.toJson(typed(JsonParser.parseString(line), type))).append('\n');
            }
            return output.toString();
        }
        JsonObject root = JsonParser.parseString(value).getAsJsonObject();
        if (relative.startsWith("cards/")) root.add("cardState", typed(root.get("cardState"), OysterCardState.class));
        else if (relative.startsWith("ful/")) {
            replaceArray(root, "instructions", FulInstruction.class);
            JsonObject failed = root.getAsJsonObject("failed");
            for (String card : new ArrayList<>(failed.keySet())) replaceArray(failed, card, FulInstructionFailure.class);
        } else if (relative.startsWith("firmware/")) {
            JsonObject records = root.getAsJsonObject("presentations");
            for (String card : new ArrayList<>(records.keySet())) records.add(card, typed(records.get(card), FirmwarePresentationRecord.class));
        } else if (relative.startsWith("devices/")) replaceArray(root, "devices", ValidationDeviceConfiguration.class);
        else if (relative.startsWith("fare-data/")) root = new FareDataJsonCodec().encode(new FareDataJsonCodec().decode(root));
        else throw new IllegalArgumentException("Unexpected corpus file: " + relative);
        return PRETTY.toJson(root);
    }

    private static boolean jsonEqual(String a, String b, boolean lines) {
        if (!lines) return JsonParser.parseString(a).equals(JsonParser.parseString(b));
        var left = a.lines().map(JsonParser::parseString).toList();
        var right = b.lines().map(JsonParser::parseString).toList();
        return left.equals(right);
    }

    private static boolean unknownSchemaCheck(Path goldenCard, Path cards) throws Exception {
        Files.createDirectories(cards);
        Path file = cards.resolve(goldenCard.getFileName());
        JsonObject invalid = JsonParser.parseString(Files.readString(goldenCard)).getAsJsonObject();
        invalid.addProperty("schemaVersion", 999);
        Files.writeString(file, PRETTY.toJson(invalid));
        String before = Files.readString(file);
        try { new JsonOysterCardRepository(cards).find(CARD); return false; }
        catch (IllegalStateException expected) { return before.equals(Files.readString(file)); }
    }

    private static String sha(byte[] value) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value));
    }

    private static String sha(String value) throws Exception {
        return sha(value.getBytes(StandardCharsets.UTF_8));
    }
}
