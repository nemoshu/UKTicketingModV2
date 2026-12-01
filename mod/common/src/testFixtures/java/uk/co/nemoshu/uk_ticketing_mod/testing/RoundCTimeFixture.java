package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TimeCategory;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/** Synthetic prices and topology for #289 only, not an operator-fare or route claim. */
public final class RoundCTimeFixture {
    public static final String SNAPSHOT_ID = "TEST-ONLY-round-c-2026-11-01";
    public static final String BUS_ROUTE = "round-c-test-bus";
    public static final String TRAM_STOP = "ROUND_C_TEST_TRAM";

    private RoundCTimeFixture() { }

    public static String snapshotJson() {
        JsonObject source = JsonParser.parseString(ExampleFareDataFixtures.bundleJson()).getAsJsonObject()
                .getAsJsonArray("fareDataSnapshots").get(0).getAsJsonObject().deepCopy();
        source.addProperty("snapshotId", SNAPSHOT_ID);
        source.addProperty("validFrom", "2026-11-01");
        JsonArray stations = new JsonArray();
        for (String id : List.of("MYE", "HAT", "MYI", "MDN")) {
            JsonObject station = source.getAsJsonArray("stations").asList().stream()
                    .map(value -> value.getAsJsonObject()).filter(value -> value.get("id").getAsString().equals(id))
                    .findFirst().orElseThrow().deepCopy();
            station.addProperty("name", "TEST ONLY " + station.get("name").getAsString());
            // This frozen clock witness retains its accepted pre-#314 tariff hash.
            station.remove("pomShortName");
            stations.add(station);
        }
        source.add("stations", stations);
        source.add("stationGroups", new JsonArray());
        source.add("transportNetwork", json("""
                {"nodes":[
                  {"id":"MYE-test","station":"MYE","kind":"PLATFORM_GROUP"},
                  {"id":"HAT-test","station":"HAT","kind":"PLATFORM_GROUP"},
                  {"id":"MYI-test","station":"MYI","kind":"PLATFORM_GROUP"},
                  {"id":"MDN-test","station":"MDN","kind":"PLATFORM_GROUP"}],
                 "serviceEdges":[],"transferEdges":[],"osiLinks":[],"pinkReaders":[],
                 "routeGenerationPolicy":{"defaultPathStrategy":"LOWEST_WEIGHT",
                   "alternativePathStrategy":"BOUNDED_K_SHORTEST","reasonablenessStrategy":"CONFIGURED_BOUNDS",
                   "maxAlternatives":0,"maxWeightRatioToDefault":1.0,"maxAdditionalTransfers":0,
                   "maxOsiLinks":0,"requireObservableEvidenceForAlternativeFare":true,"collapseEquivalentFareCandidates":true}}
                """));
        for (String destination : List.of("HAT", "MYI", "MDN")) {
            int high = destination.equals("HAT") ? 1 : destination.equals("MYI") ? 2 : 4;
            JsonObject edge = json("""
                    {"directional":false,"serviceGroup":"TEST-ONLY","weight":1,
                     "tariffAttributes":["v1_fare_scale_0"],"inService":true}
                    """);
            edge.addProperty("id", "TEST-ONLY-MYE-" + destination);
            edge.addProperty("fromNode", "MYE-test");
            edge.addProperty("toNode", destination + "-test");
            edge.add("zonesTraversed", zones(high));
            edge.add("zoneSequence", zones(high));
            source.getAsJsonObject("transportNetwork").getAsJsonArray("serviceEdges").add(edge);
        }
        source.add("fareScaleRules", JsonParser.parseString("""
                [{"id":"round-c-only","fareScale":"tfl_lu","priority":1,
                  "requiredAnyAttributes":[],"requiredAllAttributes":["v1_fare_scale_0"],
                  "permittedAttributes":["v1_fare_scale_0"]}]
                """));
        source.add("fareTable", new JsonArray());
        for (int high : new int[]{1, 2, 4}) {
            for (String peak : List.of("OFF_PEAK", "PEAK")) {
                JsonObject fare = json("{\"fareScale\":\"tfl_lu\",\"discount\":\"adult\"}");
                fare.add("zones", zones(high));
                fare.addProperty("peakStatus", peak);
                fare.addProperty("amountPence", (high == 1 ? 200 : high == 2 ? 300 : 500) + (peak.equals("PEAK") ? 100 : 0));
                source.getAsJsonArray("fareTable").add(fare);
            }
        }
        for (String field : List.of("stationPairFares", "alternativeFares", "routePricing", "publicHolidays")) {
            source.add(field, new JsonArray());
        }
        source.add("routeDescriptions", JsonParser.parseString("""
                [{"routeId":"round-c-self","operatorCode":"TEST ONLY","description":"TEST ONLY same-station fallback",
                  "defaultRoute":true,"displayPriority":0}]
                """));
        source.add("fareRouteCandidates", JsonParser.parseString("""
                [{"id":"round-c-MYE-self","origin":"MYE","destination":"MYE","routeId":"round-c-self",
                  "routingType":"DEFAULT","description":"TEST ONLY same-station fallback","zones":[1],"zoneSequence":[1],
                  "fareScale":"tfl_lu","tariffAttributes":["v1_fare_scale_0"],"enRouteStations":["MYE"],
                  "pathSignature":"TEST-ONLY-self","source":"OPERATOR_TABLE"}]
                """));
        source.add("entryCharges", new JsonArray());
        source.add("noEntryExitCharges", new JsonArray());
        for (String station : List.of("MYE", "HAT", "MYI", "MDN")) {
            for (String peak : List.of("OFF_PEAK", "PEAK")) {
                JsonObject entry = json("{\"discount\":\"adult\"}");
                entry.addProperty("station", station);
                entry.addProperty("peakStatus", peak);
                entry.addProperty("thresholdPence", 200);
                entry.addProperty("chargePence", peak.equals("PEAK") ? 700 : 500);
                source.getAsJsonArray("entryCharges").add(entry);
                JsonObject incomplete = entry.deepCopy();
                incomplete.addProperty("thresholdPence", -200);
                incomplete.addProperty("chargePence", peak.equals("PEAK") ? 600 : 400);
                source.getAsJsonArray("noEntryExitCharges").add(incomplete);
            }
        }
        source.add("maximumJourneyTimeOverrides", new JsonArray());
        source.getAsJsonObject("maximumJourneyTimePolicy").add("extraChunks", new JsonArray());
        for (String destination : List.of("MYE", "HAT", "MYI", "MDN")) {
            for (TimeCategory category : TimeCategory.values()) {
                JsonObject override = json("{\"origin\":\"MYE\",\"reason\":\"TEST ONLY boundary fixture\"}");
                override.addProperty("destination", destination);
                override.addProperty("timeCategory", category.name());
                override.addProperty("durationSeconds", destination.equals("MYE") ? 2400 : destination.equals("HAT") ? 600 : 3600);
                source.getAsJsonArray("maximumJourneyTimeOverrides").add(override);
            }
        }
        JsonObject weekly = source.getAsJsonArray("capIdentities").asList().stream().map(value -> value.getAsJsonObject())
                .filter(value -> value.get("id").getAsString().equals("all_day")).findFirst().orElseThrow().deepCopy();
        weekly.addProperty("id", "weekly");
        weekly.addProperty("accountingWindow", "RAILWAY_WEEK");
        source.getAsJsonArray("capIdentities").add(weekly);
        source.add("capLevels", new JsonArray());
        for (int high = 1; high <= 4; high++) {
            for (String identity : List.of("all_day", "off_peak", "weekly")) {
                int amount = identity.equals("all_day") ? 200 + 400 * high
                        : identity.equals("off_peak") ? 400 + 200 * high : 400 + 600 * high;
                JsonObject level = json("{\"discount\":\"adult\"}");
                level.addProperty("capIdentity", identity);
                level.add("zones", zones(high));
                level.addProperty("amountPence", amount);
                source.getAsJsonArray("capLevels").add(level);
            }
        }
        source.getAsJsonArray("capLevels").add(json("{\"capIdentity\":\"bus_tram_daily\",\"zones\":[],\"discount\":\"adult\",\"amountPence\":500}"));
        return source.toString();
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || args[1].isBlank() || !(args[0].equals("export") || args[0].equals("publish"))) {
            throw new IllegalArgumentException("usage: export NEW_DIRECTORY | publish MARKED_DISPOSABLE_TICKETING_DIRECTORY");
        }
        Path root = Path.of(args[1]).toAbsolutePath().normalize();
        if (args[0].equals("export")) {
            if (Files.exists(root)) {
                throw new IllegalArgumentException("export requires a new directory");
            }
        } else {
            if (!Files.readString(root.resolve("ROUND-C-TEST-ONLY")).equals("UKTM ROUND C DISPOSABLE WORLD ONLY\n")) {
                throw new IllegalArgumentException("publish requires a marked disposable world");
            }
            Path cards = root.resolve("cards");
            if (Files.isDirectory(cards)) {
                try (var files = Files.list(cards)) {
                    if (files.findAny().isPresent()) {
                        throw new IllegalArgumentException("use a fresh clone without issued cards");
                    }
                }
            }
        }
        var world = new WorldTicketingDirectory(root);
        var store = new JsonFareDataSnapshotStore(world.fareDataDirectory());
        if (store.catalogue().stream().anyMatch(item -> !item.validFrom().isBefore(java.time.LocalDate.of(2026, 11, 1)))) {
            throw new IllegalArgumentException("a conflicting future fixture is already present");
        }
        var catalogue = new JsonSurfaceTransportCatalogueRepository(world.surfaceTransportCatalogueFile());
        if (catalogue.findBusRoute(BUS_ROUTE).isPresent() || catalogue.findTramStop(TRAM_STOP).isPresent()) {
            throw new IllegalArgumentException("fixture route/stop identifiers already present");
        }
        var entry = store.publishStrictAdminSubmission(snapshotJson());
        catalogue.upsertBusRoute(new BusRouteConfiguration(BUS_ROUTE, "TEST ONLY Round C bus", true));
        catalogue.upsertTramStop(new TramStopConfiguration(TRAM_STOP, "TEST ONLY Round C tram (unlinked)", true));
        Path file = world.fareDataDirectory().resolve(entry.file());
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
        System.out.println("TEST ONLY synthetic Round C snapshot: " + file + "\nSHA-256 " + hash);
    }

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static JsonArray zones(int high) {
        JsonArray result = new JsonArray();
        for (int zone = 1; zone <= high; zone++) {
            result.add(zone);
        }
        return result;
    }
}
