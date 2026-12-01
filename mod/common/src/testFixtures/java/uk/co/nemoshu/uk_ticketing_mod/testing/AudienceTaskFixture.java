package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.WebTicketingServer;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareTableEntry;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareFinderService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Disposable, strictly published Task 1/10 world for the independent audience review. */
public final class AudienceTaskFixture {
    private static final String TASK_7_DRAFT_NAME = "Audience Task 7 fare draft";

    private AudienceTaskFixture() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !("seed".equals(args[0]) || "seed-task2".equals(args[0])
                || "seed-task7".equals(args[0]) || "seed-task9".equals(args[0])
                || "serve".equals(args[0])) || args[1].isBlank()) {
            throw new IllegalArgumentException("usage: seed|seed-task2|seed-task7|seed-task9|serve WORLD_DATA_DIRECTORY");
        }
        WorldTicketingDirectory world = new WorldTicketingDirectory(Path.of(args[1]));
        if ("seed".equals(args[0])) {
            if (Files.exists(world.root())) {
                throw new IllegalStateException("fixture world already exists; use a fresh disposable directory");
            }
            seed(world, new RailwayClock().railwayDate(Instant.now()));
            return;
        }
        if ("seed-task7".equals(args[0])) {
            if (Files.exists(world.root())) {
                throw new IllegalStateException("fixture world already exists; use a fresh disposable directory");
            }
            seedTask7(world, new RailwayClock().railwayDate(Instant.now()));
            return;
        }
        if ("seed-task2".equals(args[0]) || "seed-task9".equals(args[0])) {
            if (Files.exists(world.root())) {
                throw new IllegalStateException("fixture world already exists; use a fresh disposable directory");
            }
            if ("seed-task2".equals(args[0])) {
                seedTask2(world, new RailwayClock().railwayDate(Instant.now()));
            } else {
                seedTask9(world, new RailwayClock().railwayDate(Instant.now()));
            }
            return;
        }
        WebTicketingServer server = new WebTicketingServer(new WebTicketingServices(world));
        System.out.println(server.start().url());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.stop();
            } catch (Exception exception) {
                exception.printStackTrace();
            }
        }));
        Thread.currentThread().join();
    }

    static void seed(WorldTicketingDirectory world, LocalDate date) throws Exception {
        world.ensure();
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(world.fareDataDirectory());
        store.publishStrictAdminSubmission(snapshotJson(date));
        verifyPublishedFares(world, date);

        WebTicketingServices services = new WebTicketingServices(world);
        String username = "audience-admin-" + UUID.randomUUID().toString().substring(0, 8);
        String password = "Demo" + UUID.randomUUID().toString().replace("-", "");
        services.adminAccountManagementService().createAdminAccount(username, password, Instant.now());
        Path credentials = world.root().resolve("disposable-credentials.txt");
        Files.writeString(credentials, "admin=" + username + "\nadminPassword=" + password + "\n");
        Files.setPosixFilePermissions(credentials, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        System.out.println("Seeded " + world.root() + " for " + date + "; administrator credentials in " + credentials);
    }

    static AdminFareDataDraft seedTask7(WorldTicketingDirectory world, LocalDate date) throws Exception {
        seed(world, date);
        WebTicketingServices services = new WebTicketingServices(world);
        AdminFareDataDraft draft = services.adminFareDataDraftService().createDraftFromSnapshot(
                "audience-demo-fares-" + date, TASK_7_DRAFT_NAME, Instant.now());
        AdminFareDataDraftFareTableEntry startingRow = services.adminFareDataDraftService()
                .draftFareTableEntries(draft.draftId()).stream()
                .filter(row -> row.zones().equals(ZoneSet.fromNumbers(1, 2, 3, 4))
                        && row.fareScaleId().equals("tfl_lu_nr")
                        && row.discount().equals("adult")
                        && row.peakStatus() == PeakStatus.OFF_PEAK)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Task 7 starting fare row is absent"));
        if (!startingRow.amount().equals(Money.ofPence(340))) {
            throw new IllegalStateException("Task 7 starting fare must be 340p");
        }
        var preview = services.adminFareDataDraftPreviewService().preview(
                draft.draftId(), "MTP", "LIG", "adult", date, true);
        if (preview.result() == null || preview.result().resolvedResult().candidates().stream()
                .noneMatch(candidate -> "DEFAULT".equals(candidate.qualificationMetadata().get("routingType"))
                        && candidate.value().fare(PeakStatus.OFF_PEAK).orElse(Money.ZERO).equals(Money.ofPence(340)))) {
            throw new IllegalStateException("Task 7 passenger preview does not show the starting fare");
        }

        Path operatorGuide = world.root().resolve("task7-operator.txt");
        Files.writeString(operatorGuide, "draftId=" + draft.draftId()
                + "\ndraftName=" + draft.displayName()
                + "\nrailwayDate=" + date
                + "\nstartingFare=Adult off-peak zones 1-4, tfl_lu_nr, 340p"
                + "\nfareScaleName=TfL-LU(NR)"
                + "\ncolleagueNote=3.999"
                + "\ncorrectFare=3.45"
                + "\npreviewOrigin=MTP"
                + "\npreviewOriginName=Moorthorpe Rail Station"
                + "\npreviewDestination=LIG"
                + "\npreviewDestinationName=Lion Island Geopark\n");
        Files.setPosixFilePermissions(operatorGuide,
                Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        System.out.println("Task 7 draft seeded; operator details in " + operatorGuide);
        return draft;
    }

    static String seedTask2(WorldTicketingDirectory world, LocalDate date) throws Exception {
        seed(world, date);
        String username = "taken-passenger-" + UUID.randomUUID().toString().substring(0, 8);
        String password = "Demo" + UUID.randomUUID().toString().replace("-", "");
        new WebTicketingServices(world).authService().registerCustomer(username, password, Instant.now());
        writeOperatorGuide(world, "task2-operator.txt", "takenUsername=" + username + "\n");
        return username;
    }

    static CardNumber seedTask9(WorldTicketingDirectory world, LocalDate date) throws Exception {
        seed(world, date);
        CardNumber number = new CardNumber("9800000000000009");
        new JsonOysterCardRepository(world.cardsDirectory()).save(FirmwareFixtures.card(number, 2500));
        writeOperatorGuide(world, "task9-operator.txt", "cardNumber=" + number.value()
                + "\nadminCardPath=/admin/cards/" + number.value() + "\n");
        return number;
    }

    private static void writeOperatorGuide(WorldTicketingDirectory world, String name, String content) throws Exception {
        Path guide = world.root().resolve(name);
        Files.writeString(guide, content);
        Files.setPosixFilePermissions(guide,
                Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
    }

    static String snapshotJson(LocalDate date) {
        JsonObject snapshot = JsonParser.parseString(ExampleFareDataFixtures.bundleJson()).getAsJsonObject()
                .getAsJsonArray("fareDataSnapshots").get(0).getAsJsonObject().deepCopy();
        snapshot.addProperty("snapshotId", "audience-demo-fares-" + date);
        snapshot.addProperty("validFrom", date.toString());

        JsonArray routes = new JsonArray();
        routes.add(route("audience-demo-default", "0", "Default route avoiding Iceland Central", true, 0));
        routes.add(route("audience-demo-via-icc", "ICC", "Via Iceland Central pink reader", false, 10));
        snapshot.add("routeDescriptions", routes);

        JsonArray candidates = new JsonArray();
        candidates.add(candidate("audience-demo-MTP-LIG-default", "audience-demo-default", "DEFAULT",
                "Default route avoiding Iceland Central", new int[]{1, 2, 3, 4}, new int[]{3, 2, 1, 2, 3}));
        JsonObject alternative = candidate("audience-demo-MTP-LIG-via-ICC", "audience-demo-via-icc", "ALTERNATIVE",
                "Via Iceland Central pink reader", new int[]{2, 3, 4}, new int[]{3, 2, 3});
        alternative.add("enRouteStations", strings("MTP", "ICC", "LIG"));
        JsonObject evidence = new JsonObject();
        evidence.addProperty("station", "ICC");
        evidence.add("methods", strings("PINK_READER"));
        evidence.addProperty("required", true);
        evidence.addProperty("pinkCountsForHigherFare", false);
        JsonObject group = new JsonObject();
        group.addProperty("id", "via-icc-pink");
        JsonArray requirements = new JsonArray();
        requirements.add(evidence);
        group.add("requirements", requirements);
        JsonArray groups = new JsonArray();
        groups.add(group);
        alternative.add("evidenceRequirementGroups", groups);
        candidates.add(alternative);
        snapshot.add("fareRouteCandidates", candidates);
        return snapshot.toString();
    }

    static String historicalSnapshotJson(LocalDate date) {
        // Keep the accepted A/B witnesses on their exact pre-#314 tariff bytes.
        JsonObject snapshot = JsonParser.parseString(snapshotJson(date)).getAsJsonObject();
        snapshot.getAsJsonArray("stations").forEach(station -> station.getAsJsonObject().remove("pomShortName"));
        return snapshot.toString();
    }

    static void verifyPublishedFares(WorldTicketingDirectory world, LocalDate date) {
        var result = new PublicSingleFareFinderService(world.fareDataDirectory()).querySingleFare(
                new StationId("MTP"), new StationId("LIG"), date, DiscountEntitlement.ADULT);
        Map<String, Candidate<SingleFareValue>> candidates = result.resolvedResult().candidates().stream()
                .collect(Collectors.toMap(candidate -> candidate.qualificationMetadata().get("candidateId"), Function.identity()));
        if (candidates.size() != 2) {
            throw new IllegalStateException("Task 1 fixture must expose exactly two fare candidates: " + candidates.keySet());
        }
        requireFare(candidates, "audience-demo-MTP-LIG-default", 460, 340);
        requireFare(candidates, "audience-demo-MTP-LIG-via-ICC", 300, 220);
    }

    private static void requireFare(Map<String, Candidate<SingleFareValue>> candidates, String id, long peak, long offPeak) {
        Candidate<SingleFareValue> candidate = candidates.get(id);
        if (candidate == null || candidate.value().fare(PeakStatus.PEAK).orElseThrow().pence() != peak
                || candidate.value().fare(PeakStatus.OFF_PEAK).orElseThrow().pence() != offPeak) {
            throw new IllegalStateException("unexpected Task 1 fare for " + id + ": " + candidate);
        }
    }

    private static JsonObject route(String id, String operator, String description, boolean isDefault, int priority) {
        JsonObject route = new JsonObject();
        route.addProperty("routeId", id);
        route.addProperty("operatorCode", operator);
        route.addProperty("description", description);
        route.addProperty("defaultRoute", isDefault);
        route.addProperty("displayPriority", priority);
        return route;
    }

    private static JsonObject candidate(String id, String routeId, String type, String description,
                                        int[] zones, int[] sequence) {
        JsonObject candidate = new JsonObject();
        candidate.addProperty("id", id);
        candidate.addProperty("origin", "MTP");
        candidate.addProperty("destination", "LIG");
        candidate.addProperty("routeId", routeId);
        candidate.addProperty("routingType", type);
        candidate.addProperty("description", description);
        candidate.add("zones", numbers(zones));
        candidate.add("zoneSequence", numbers(sequence));
        candidate.addProperty("fareScale", "tfl_lu_nr");
        candidate.add("tariffAttributes", strings("v1_fare_scale_1"));
        candidate.addProperty("pathSignature", "catalogue:" + id);
        candidate.addProperty("source", "OPERATOR_TABLE");
        return candidate;
    }

    private static JsonArray numbers(int[] values) {
        JsonArray array = new JsonArray();
        for (int value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonArray strings(String... values) {
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }
}
