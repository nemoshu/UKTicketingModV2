package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.CapApplicabilityResolver;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRouteCatalogueSummary;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshotCatalogueEntry;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SnapshotValidationException;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.TimeCategory;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FareScaleId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftBusTramFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapIdentityOption;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapLevel;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftCapRule;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraft;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScale;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareScaleRule;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftFareTableEntry;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftMjtExtraChunks;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftMjtOverride;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftMjtPolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftNetworkNode;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftServiceEdge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftTransferEdge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftPinkReader;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftOsiLink;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftPublicHoliday;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteCandidate;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteDescription;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteEvidenceRequirement;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRouteGenerationPolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftRoutePricing;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStation;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Station;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationCharge;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationGroup;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminIdentifierList;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftStationPairFare;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataDraftSurfaceFarePolicy;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

public final class AdminFareDataDraftService {
    private enum StationChargeKind {
        ENTRY("entryCharges", "Entry charge"),
        NO_ENTRY_EXIT("noEntryExitCharges", "No-entry/exit charge");

        private final String arrayName;
        private final String displayName;

        StationChargeKind(String arrayName, String displayName) {
            this.arrayName = arrayName;
            this.displayName = displayName;
        }
    }

    private final JsonFareDataSnapshotStore snapshotStore;
    private final JsonAdminFareDataDraftRepository draftRepository;
    private final FareDataJsonCodec codec = new FareDataJsonCodec();
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();
    private final RailwayClock railwayClock;

    public AdminFareDataDraftService(Path fareDataDirectory, RailwayClock railwayClock) {
        if (fareDataDirectory == null) {
            throw new IllegalArgumentException("fare data directory must not be null");
        }
        this.snapshotStore = new JsonFareDataSnapshotStore(fareDataDirectory);
        this.draftRepository = new JsonAdminFareDataDraftRepository(fareDataDirectory.resolve("drafts"));
        this.railwayClock = railwayClock == null ? new RailwayClock() : railwayClock;
    }

    public List<AdminFareDataDraftSummary> draftSummaries() {
        return draftRepository.all().stream()
                .map(this::summary)
                .toList();
    }

    public Optional<AdminFareDataDraft> draft(String draftId) {
        return draftRepository.find(draftId);
    }

    public AdminFareDataDraftSummary draftSummary(AdminFareDataDraft draft) {
        return summary(draft);
    }

    public String suggestedTargetSnapshotId(AdminFareDataDraft draft) {
        String baseId = stringField(draft.snapshotCopy(), "snapshotId", "invalid");
        Set<String> publishedIds = snapshotStore.catalogue().stream()
                .map(FareDataSnapshotCatalogueEntry::snapshotId)
                .collect(java.util.stream.Collectors.toSet());
        if (!publishedIds.contains(baseId)) {
            return baseId;
        }
        int version = 2;
        while (publishedIds.contains(baseId + "-v" + version)) {
            version++;
        }
        return baseId + "-v" + version;
    }

    public AdminFareDataDraft createDraftFromSnapshot(String snapshotId, String displayName, Instant now) {
        String baseSnapshotId = required(snapshotId, "base snapshot id");
        JsonObject snapshot = snapshotStore.exportSnapshotForAdmin(baseSnapshotId);
        Instant timestamp = now == null ? Instant.now() : now;
        String name = displayName == null || displayName.isBlank()
                ? "Draft from " + baseSnapshotId
                : displayName.trim();
        AdminFareDataDraft draft = new AdminFareDataDraft(
                "draft-" + UUID.randomUUID(),
                name,
                Optional.of(baseSnapshotId),
                snapshot,
                timestamp,
                timestamp
        );
        draftRepository.save(draft);
        return draft;
    }

    public AdminFareDataDraft createBlankDraft(String displayName, Instant now) {
        Instant timestamp = now == null ? Instant.now() : now;
        LocalDate validFrom = railwayClock.railwayDate(timestamp);
        String name = displayName == null || displayName.isBlank()
                ? "Blank fare data draft"
                : displayName.trim();
        AdminFareDataDraft draft = new AdminFareDataDraft(
                "draft-" + UUID.randomUUID(),
                name,
                Optional.empty(),
                blankSnapshot(validFrom),
                timestamp,
                timestamp
        );
        draftRepository.save(draft);
        return draft;
    }

    public List<AdminValidationMessage> validateDraft(String draftId) {
        AdminFareDataDraft draft = draftRepository.find(required(draftId, "draft id"))
                .orElseThrow(() -> new IllegalArgumentException("fare data draft is not recognised"));
        return validateSnapshotObject(draft.snapshotCopy());
    }

    public FareDataRouteCatalogueSummary previewRouteCatalogue(String draftId) {
        AdminFareDataDraft draft = draftRepository.find(required(draftId, "draft id"))
                .orElseThrow(() -> new IllegalArgumentException("fare data draft is not recognised"));
        return snapshotStore.previewRouteCatalogueStrictAdminSubmission(gson.toJson(draft.snapshotCopy()));
    }

    public List<AdminFareDataDraftStation> draftStations(String draftId) {
        AdminFareDataDraft draft = draftRepository.find(required(draftId, "draft id"))
                .orElseThrow(() -> new IllegalArgumentException("fare data draft is not recognised"));
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray stations = snapshot.has("stations") && !snapshot.get("stations").isJsonNull()
                ? snapshot.getAsJsonArray("stations")
                : new JsonArray();
        List<AdminFareDataDraftStation> result = new ArrayList<>();
        for (JsonElement element : stations) {
            JsonObject station = element.getAsJsonObject();
            result.add(new AdminFareDataDraftStation(
                    stringField(station, "id", ""),
                    stringField(station, "name", ""),
                    parseJsonZoneSet(station.getAsJsonArray("zones")),
                    stringField(station, "pomShortName", "")
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftStation::stationId))
                .toList();
    }

    public Optional<AdminFareDataDraftStation> draftStation(String draftId, String stationId) {
        String requiredStationId = required(stationId, "station id");
        return draftStations(draftId).stream()
                .filter(station -> station.stationId().equals(requiredStationId))
                .findFirst();
    }

    public List<AdminFareDataDraftStationGroup> draftStationGroups(String draftId) {
        AdminFareDataDraft draft = draftRepository.find(required(draftId, "draft id"))
                .orElseThrow(() -> new IllegalArgumentException("fare data draft is not recognised"));
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray groups = snapshot.has("stationGroups") && !snapshot.get("stationGroups").isJsonNull()
                ? snapshot.getAsJsonArray("stationGroups")
                : new JsonArray();
        List<AdminFareDataDraftStationGroup> result = new ArrayList<>();
        for (JsonElement element : groups) {
            JsonObject group = element.getAsJsonObject();
            result.add(new AdminFareDataDraftStationGroup(
                    stringField(group, "id", ""),
                    stringField(group, "purpose", ""),
                    parseJsonStringList(group.getAsJsonArray("stations"))
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftStationGroup::groupId))
                .toList();
    }

    public Optional<AdminFareDataDraftStationGroup> draftStationGroup(String draftId, String groupId) {
        String requiredGroupId = required(groupId, "station group id");
        return draftStationGroups(draftId).stream()
                .filter(group -> group.groupId().equals(requiredGroupId))
                .findFirst();
    }

    public List<AdminFareDataDraftNetworkNode> draftNetworkNodes(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject network = mutableObject(draft.snapshotCopy(), "transportNetwork");
        JsonArray nodes = mutableArray(network, "nodes");
        List<AdminFareDataDraftNetworkNode> result = new ArrayList<>();
        for (JsonElement element : nodes) {
            result.add(networkNodeValue(element.getAsJsonObject()));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftNetworkNode::nodeId))
                .toList();
    }

    public Optional<AdminFareDataDraftNetworkNode> draftNetworkNode(String draftId, String nodeId) {
        String requiredNodeId = required(nodeId, "network node id");
        return draftNetworkNodes(draftId).stream()
                .filter(node -> node.nodeId().equals(requiredNodeId))
                .findFirst();
    }

    public List<AdminFareDataDraftOsiLink> draftOsiLinks(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject network = mutableObject(draft.snapshotCopy(), "transportNetwork");
        JsonArray links = mutableArray(network, "osiLinks");
        List<AdminFareDataDraftOsiLink> result = new ArrayList<>();
        for (JsonElement element : links) {
            result.add(osiLinkValue(element.getAsJsonObject()));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftOsiLink::osiId))
                .toList();
    }

    public Optional<AdminFareDataDraftOsiLink> draftOsiLink(String draftId, String osiId) {
        String requiredOsiId = required(osiId, "OSI id");
        return draftOsiLinks(draftId).stream()
                .filter(link -> link.osiId().equals(requiredOsiId))
                .findFirst();
    }

    public List<AdminFareDataDraftServiceEdge> draftServiceEdges(String draftId) {
        JsonArray rows = mutableArray(mutableObject(requireDraft(draftId).snapshotCopy(), "transportNetwork"), "serviceEdges");
        List<AdminFareDataDraftServiceEdge> values = new ArrayList<>();
        for (JsonElement row : rows) values.add(serviceEdgeValue(row.getAsJsonObject()));
        return values.stream().sorted(Comparator.comparing(AdminFareDataDraftServiceEdge::edgeId)).toList();
    }

    public List<AdminFareDataDraftTransferEdge> draftTransferEdges(String draftId) {
        JsonArray rows = mutableArray(mutableObject(requireDraft(draftId).snapshotCopy(), "transportNetwork"), "transferEdges");
        List<AdminFareDataDraftTransferEdge> values = new ArrayList<>();
        for (JsonElement row : rows) values.add(transferEdgeValue(row.getAsJsonObject()));
        return values.stream().sorted(Comparator.comparing(AdminFareDataDraftTransferEdge::edgeId)).toList();
    }

    public List<AdminFareDataDraftPinkReader> draftPinkReaders(String draftId) {
        JsonArray rows = mutableArray(mutableObject(requireDraft(draftId).snapshotCopy(), "transportNetwork"), "pinkReaders");
        List<AdminFareDataDraftPinkReader> values = new ArrayList<>();
        for (JsonElement row : rows) values.add(pinkReaderValue(row.getAsJsonObject()));
        return values.stream().sorted(Comparator.comparing(AdminFareDataDraftPinkReader::readerId)).toList();
    }

    public List<AdminFareDataDraftFareScale> draftFareScales(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray fareScales = mutableArray(draft.snapshotCopy(), "fareScales");
        List<AdminFareDataDraftFareScale> result = new ArrayList<>();
        for (JsonElement element : fareScales) {
            JsonObject fareScale = element.getAsJsonObject();
            result.add(new AdminFareDataDraftFareScale(
                    stringField(fareScale, "id", ""),
                    stringField(fareScale, "name", ""),
                    stringField(fareScale, "family", "")
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftFareScale::fareScaleId))
                .toList();
    }

    public Optional<AdminFareDataDraftFareScale> draftFareScale(String draftId, String fareScaleId) {
        String requiredFareScaleId = required(fareScaleId, "fare scale id");
        return draftFareScales(draftId).stream()
                .filter(fareScale -> fareScale.fareScaleId().equals(requiredFareScaleId))
                .findFirst();
    }

    public List<AdminFareDataDraftFareScaleRule> draftFareScaleRules(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray rules = mutableArray(draft.snapshotCopy(), "fareScaleRules");
        List<AdminFareDataDraftFareScaleRule> result = new ArrayList<>();
        for (JsonElement element : rules) {
            JsonObject rule = element.getAsJsonObject();
            result.add(new AdminFareDataDraftFareScaleRule(
                    stringField(rule, "id", ""),
                    stringField(rule, "fareScale", ""),
                    rule.get("priority").getAsInt(),
                    parseJsonStringList(rule.getAsJsonArray("requiredAnyAttributes")),
                    parseJsonStringList(rule.getAsJsonArray("requiredAllAttributes")),
                    parseJsonStringList(rule.getAsJsonArray("permittedAttributes"))
            ));
        }
        return result.stream()
                .sorted(Comparator.comparingInt(AdminFareDataDraftFareScaleRule::priority)
                        .thenComparing(AdminFareDataDraftFareScaleRule::ruleId))
                .toList();
    }

    public Optional<AdminFareDataDraftFareScaleRule> draftFareScaleRule(String draftId, String ruleId) {
        String requiredRuleId = required(ruleId, "fare scale rule id");
        return draftFareScaleRules(draftId).stream()
                .filter(rule -> rule.ruleId().equals(requiredRuleId))
                .findFirst();
    }

    public List<AdminFareDataDraftFareTableEntry> draftFareTableEntries(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray entries = mutableArray(draft.snapshotCopy(), "fareTable");
        List<AdminFareDataDraftFareTableEntry> result = new ArrayList<>();
        for (JsonElement element : entries) {
            JsonObject entry = element.getAsJsonObject();
            ZoneSet zones = parseJsonZoneSet(entry.getAsJsonArray("zones"));
            String fareScaleId = stringField(entry, "fareScale", "");
            String discount = stringField(entry, "discount", "");
            PeakStatus peakStatus = parsePeakStatus(stringField(entry, "peakStatus", ""));
            Money amount = Money.ofPence(entry.get("amountPence").getAsLong());
            result.add(new AdminFareDataDraftFareTableEntry(
                    fareTableRowKey(zones, new FareScaleId(fareScaleId), new DiscountEntitlement(discount), peakStatus),
                    zones,
                    fareScaleId,
                    discount,
                    peakStatus,
                    amount
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftFareTableEntry::fareScaleId)
                        .thenComparing(AdminFareDataDraftFareTableEntry::zonesText)
                        .thenComparing(AdminFareDataDraftFareTableEntry::discount)
                        .thenComparing(entry -> entry.peakStatus().name()))
                .toList();
    }

    public Optional<AdminFareDataDraftFareTableEntry> draftFareTableEntry(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "fare table row key");
        return draftFareTableEntries(draftId).stream()
                .filter(entry -> entry.rowKey().equals(requiredRowKey))
                .findFirst();
    }

    public List<AdminFareDataDraftStationPairFare> draftStationPairFares(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray rows = mutableArray(draft.snapshotCopy(), "stationPairFares");
        List<AdminFareDataDraftStationPairFare> result = new ArrayList<>();
        for (JsonElement element : rows) {
            JsonObject row = element.getAsJsonObject();
            String origin = stringField(row, "origin", "");
            String destination = stringField(row, "destination", "");
            String discount = stringField(row, "discount", "");
            PeakStatus peakStatus = parsePeakStatus(stringField(row, "peakStatus", ""));
            result.add(new AdminFareDataDraftStationPairFare(
                    stationPairFareRowKey(origin, destination, discount, peakStatus),
                    stringField(row, "id", origin + "-" + destination),
                    origin,
                    destination,
                    discount,
                    peakStatus,
                    Money.ofPence(row.get("amountPence").getAsLong())
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftStationPairFare::originStationId)
                        .thenComparing(AdminFareDataDraftStationPairFare::destinationStationId)
                        .thenComparing(AdminFareDataDraftStationPairFare::discount)
                        .thenComparing(row -> row.peakStatus().name()))
                .toList();
    }

    public Optional<AdminFareDataDraftStationPairFare> draftStationPairFare(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "station-pair fare row key");
        return draftStationPairFares(draftId).stream()
                .filter(row -> row.rowKey().equals(requiredRowKey))
                .findFirst();
    }

    public List<AdminFareDataDraftCapIdentityOption> draftCapIdentityOptions(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray identities = mutableArray(draft.snapshotCopy(), "capIdentities");
        List<AdminFareDataDraftCapIdentityOption> result = new ArrayList<>();
        for (JsonElement element : identities) {
            JsonObject identity = element.getAsJsonObject();
            result.add(new AdminFareDataDraftCapIdentityOption(
                    stringField(identity, "id", ""), booleanField(identity, "zonal", false)
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftCapIdentityOption::capIdentityId))
                .toList();
    }

    public List<AdminFareDataDraftCapLevel> draftCapLevels(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray levels = mutableArray(draft.snapshotCopy(), "capLevels");
        List<AdminFareDataDraftCapLevel> result = new ArrayList<>();
        for (JsonElement element : levels) {
            result.add(capLevelValue(element.getAsJsonObject()));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftCapLevel::capIdentityId)
                        .thenComparing(AdminFareDataDraftCapLevel::zonesText)
                        .thenComparing(AdminFareDataDraftCapLevel::discount))
                .toList();
    }

    public Optional<AdminFareDataDraftCapLevel> draftCapLevel(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "cap-level row key");
        return draftCapLevels(draftId).stream()
                .filter(level -> level.rowKey().equals(requiredRowKey))
                .findFirst();
    }

    public List<AdminFareDataDraftCapRule> draftCapRules(String draftId) {
        List<AdminFareDataDraftCapRule> result = new ArrayList<>();
        for (JsonElement identityElement : mutableArray(requireDraft(draftId).snapshotCopy(), "capIdentities")) {
            JsonObject identity = identityElement.getAsJsonObject();
            String identityId = stringField(identity, "id", "");
            String window = stringField(identity, "accountingWindow", "");
            boolean zonal = booleanField(identity, "zonal", false);
            for (JsonElement rule : mutableArray(identity, "applicabilityRules")) {
                result.add(capRuleValue(identityId, window, zonal, Optional.empty(), "", rule.getAsJsonObject()));
            }
            for (JsonElement overrideElement : mutableArray(identity, "dateOverrides")) {
                JsonObject override = overrideElement.getAsJsonObject();
                Optional<String> date = Optional.of(stringField(override, "date", ""));
                String reason = stringField(override, "reason", "");
                for (JsonElement rule : mutableArray(override, "applicabilityRules")) {
                    result.add(capRuleValue(identityId, window, zonal, date, reason, rule.getAsJsonObject()));
                }
            }
        }
        return result.stream().sorted(Comparator.comparing(AdminFareDataDraftCapRule::identityId)
                .thenComparing(row -> row.overrideDate().orElse(""))
                .thenComparing(AdminFareDataDraftCapRule::ruleId)).toList();
    }

    public AdminFareDataDraftSurfaceFarePolicy draftSurfaceFarePolicy(String draftId) {
        return surfaceFarePolicyValue(requireDraft(draftId).snapshotCopy());
    }

    public AdminFareDataDraftMjtPolicy draftMjtPolicy(String draftId) {
        JsonObject snapshot = requireDraft(draftId).snapshotCopy();
        JsonObject policy = snapshot.has("maximumJourneyTimePolicy")
                ? snapshot.getAsJsonObject("maximumJourneyTimePolicy")
                : new JsonObject();
        return new AdminFareDataDraftMjtPolicy(
                stringField(policy, "profile", "REAL_WORLD_LIKE"),
                longField(policy, "baseChunkSeconds", 600),
                longField(policy, "weekdayDaytimeBaseExtraSeconds", 3600),
                doubleField(policy, "weekdayEveningSaturdayMultiplier", 1.1),
                doubleField(policy, "sundayPublicHolidayMultiplier", 1.2),
                longField(policy, "roundUpToSeconds", 300),
                integerField(policy, "dualZonedStationExtraChunks", 1),
                booleanField(policy, "useHighestReasonableRouteChunkCount", true),
                booleanField(policy, "zonesOneToNineUseZonalChunks", true),
                stringField(policy, "beyondZoneNineStrategy", "EXPLICIT_OVERRIDE_REQUIRED"),
                longField(policy, "minimumAllowanceSeconds", 4200)
        );
    }

    public AdminFareDataDraftRouteGenerationPolicy draftRouteGenerationPolicy(String draftId) {
        JsonObject snapshot = requireDraft(draftId).snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonObject policy = mutableObject(network, "routeGenerationPolicy");
        return new AdminFareDataDraftRouteGenerationPolicy(
                stringField(policy, "defaultPathStrategy", "LOWEST_WEIGHT"),
                stringField(policy, "alternativePathStrategy", "BOUNDED_K_SHORTEST"),
                stringField(policy, "reasonablenessStrategy", "CONFIGURED_BOUNDS"),
                integerField(policy, "maxAlternatives", 8),
                doubleField(policy, "maxWeightRatioToDefault", 1.75),
                integerField(policy, "maxAdditionalTransfers", 3),
                integerField(policy, "maxOsiLinks", 2),
                booleanField(policy, "requireObservableEvidenceForAlternativeFare", true),
                booleanField(policy, "collapseEquivalentFareCandidates", true)
        );
    }

    public List<AdminFareDataDraftBusTramFare> draftBusTramFares(String draftId) {
        return draftSurfaceFarePolicy(draftId).fares();
    }

    public Optional<AdminFareDataDraftBusTramFare> draftBusTramFare(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "bus/tram fare row key");
        return draftBusTramFares(draftId).stream()
                .filter(row -> row.rowKey().equals(requiredRowKey))
                .findFirst();
    }

    public List<AdminFareDataDraftPublicHoliday> draftPublicHolidays(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray dates = mutableArray(draft.snapshotCopy(), "publicHolidays");
        List<AdminFareDataDraftPublicHoliday> result = new ArrayList<>();
        for (JsonElement element : dates) {
            result.add(new AdminFareDataDraftPublicHoliday(LocalDate.parse(element.getAsString())));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftPublicHoliday::date))
                .toList();
    }

    public Optional<AdminFareDataDraftPublicHoliday> draftPublicHoliday(String draftId, String dateText) {
        String requiredDate = required(dateText, "public holiday date");
        return draftPublicHolidays(draftId).stream()
                .filter(holiday -> holiday.dateText().equals(requiredDate))
                .findFirst();
    }

    public List<AdminFareDataDraftMjtOverride> draftMjtOverrides(String draftId) {
        JsonArray rows = mutableArray(requireDraft(draftId).snapshotCopy(), "maximumJourneyTimeOverrides");
        List<AdminFareDataDraftMjtOverride> result = new ArrayList<>();
        for (JsonElement element : rows) {
            JsonObject row = element.getAsJsonObject();
            String origin = stringField(row, "origin", "");
            String destination = stringField(row, "destination", "");
            TimeCategory category = TimeCategory.valueOf(stringField(row, "timeCategory", ""));
            result.add(new AdminFareDataDraftMjtOverride(
                    mjtOverrideRowKey(origin, destination, category), origin, destination, category,
                    longField(row, "durationSeconds", 0), stringField(row, "reason", "")
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftMjtOverride::originStationId)
                        .thenComparing(AdminFareDataDraftMjtOverride::destinationStationId)
                        .thenComparing(row -> row.timeCategory().name()))
                .toList();
    }

    public Optional<AdminFareDataDraftMjtOverride> draftMjtOverride(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "MJT override row key");
        return draftMjtOverrides(draftId).stream().filter(row -> row.rowKey().equals(requiredRowKey)).findFirst();
    }

    public List<AdminFareDataDraftMjtExtraChunks> draftMjtExtraChunks(String draftId) {
        JsonObject snapshot = requireDraft(draftId).snapshotCopy();
        JsonObject policy = snapshot.has("maximumJourneyTimePolicy")
                ? snapshot.getAsJsonObject("maximumJourneyTimePolicy") : new JsonObject();
        JsonArray rows = mutableArray(policy, "extraChunks");
        List<AdminFareDataDraftMjtExtraChunks> result = new ArrayList<>();
        for (JsonElement element : rows) {
            JsonObject row = element.getAsJsonObject();
            String origin = stringField(row, "origin", "");
            String destination = stringField(row, "destination", "");
            result.add(new AdminFareDataDraftMjtExtraChunks(
                    mjtExtraChunksRowKey(origin, destination), origin, destination,
                    integerField(row, "chunks", 0), stringField(row, "reason", "")
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftMjtExtraChunks::originStationId)
                        .thenComparing(AdminFareDataDraftMjtExtraChunks::destinationStationId))
                .toList();
    }

    public Optional<AdminFareDataDraftMjtExtraChunks> draftMjtExtraChunks(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "MJT extra-chunk row key");
        return draftMjtExtraChunks(draftId).stream()
                .filter(row -> row.rowKey().equals(requiredRowKey)).findFirst();
    }

    public List<AdminFareDataDraftStationCharge> draftEntryCharges(String draftId) {
        return draftStationCharges(draftId, StationChargeKind.ENTRY);
    }

    public Optional<AdminFareDataDraftStationCharge> draftEntryCharge(String draftId, String rowKey) {
        return draftStationCharge(draftId, rowKey, StationChargeKind.ENTRY);
    }

    public List<AdminFareDataDraftStationCharge> draftNoEntryExitCharges(String draftId) {
        return draftStationCharges(draftId, StationChargeKind.NO_ENTRY_EXIT);
    }

    public Optional<AdminFareDataDraftStationCharge> draftNoEntryExitCharge(String draftId, String rowKey) {
        return draftStationCharge(draftId, rowKey, StationChargeKind.NO_ENTRY_EXIT);
    }

    private List<AdminFareDataDraftStationCharge> draftStationCharges(
            String draftId,
            StationChargeKind kind
    ) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray rows = mutableArray(draft.snapshotCopy(), kind.arrayName);
        List<AdminFareDataDraftStationCharge> result = new ArrayList<>();
        for (JsonElement element : rows) {
            result.add(stationChargeValue(element.getAsJsonObject()));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftStationCharge::stationId)
                        .thenComparing(AdminFareDataDraftStationCharge::discount)
                        .thenComparing(row -> row.peakStatus().name()))
                .toList();
    }

    private Optional<AdminFareDataDraftStationCharge> draftStationCharge(
            String draftId,
            String rowKey,
            StationChargeKind kind
    ) {
        String requiredRowKey = required(rowKey, "station charge row key");
        return draftStationCharges(draftId, kind).stream()
                .filter(row -> row.rowKey().equals(requiredRowKey))
                .findFirst();
    }

    public List<AdminFareDataDraftRouteDescription> draftRouteDescriptions(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray routes = mutableArray(draft.snapshotCopy(), "routeDescriptions");
        List<AdminFareDataDraftRouteDescription> result = new ArrayList<>();
        for (JsonElement element : routes) {
            JsonObject route = element.getAsJsonObject();
            result.add(new AdminFareDataDraftRouteDescription(
                    stringField(route, "routeId", ""),
                    stringField(route, "operatorCode", ""),
                    stringField(route, "description", ""),
                    booleanField(route, "defaultRoute", false),
                    optionalIntegerField(route, "displayPriority")
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing((AdminFareDataDraftRouteDescription route) ->
                                route.displayPriority().orElse(Integer.MAX_VALUE))
                        .thenComparing(AdminFareDataDraftRouteDescription::routeId))
                .toList();
    }

    public Optional<AdminFareDataDraftRouteDescription> draftRouteDescription(String draftId, String routeId) {
        String requiredRouteId = required(routeId, "route id");
        return draftRouteDescriptions(draftId).stream()
                .filter(route -> route.routeId().equals(requiredRouteId))
                .findFirst();
    }

    public List<AdminFareDataDraftRouteCandidate> draftRouteCandidates(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray candidates = mutableArray(draft.snapshotCopy(), "fareRouteCandidates");
        List<AdminFareDataDraftRouteCandidate> result = new ArrayList<>();
        for (JsonElement element : candidates) {
            result.add(routeCandidateValue(element.getAsJsonObject()));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftRouteCandidate::originStationId)
                        .thenComparing(AdminFareDataDraftRouteCandidate::destinationStationId)
                        .thenComparing(AdminFareDataDraftRouteCandidate::routingType)
                        .thenComparing(AdminFareDataDraftRouteCandidate::candidateId))
                .toList();
    }

    public Optional<AdminFareDataDraftRouteCandidate> draftRouteCandidate(String draftId, String candidateId) {
        String requiredCandidateId = required(candidateId, "route candidate id");
        return draftRouteCandidates(draftId).stream()
                .filter(candidate -> candidate.candidateId().equals(requiredCandidateId))
                .findFirst();
    }

    public List<AdminFareDataDraftRoutePricing> draftRoutePricing(String draftId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonArray rows = mutableArray(draft.snapshotCopy(), "routePricing");
        List<AdminFareDataDraftRoutePricing> result = new ArrayList<>();
        for (JsonElement element : rows) {
            JsonObject row = element.getAsJsonObject();
            String candidateId = stringField(row, "candidateId", "");
            String discount = stringField(row, "discount", "");
            PeakStatus peakStatus = parsePeakStatus(stringField(row, "peakStatus", ""));
            String pricingType = stringField(row, "pricingType", "");
            ZoneSet zones = parseJsonOptionalZoneSet(row.getAsJsonArray("zones"));
            Optional<Money> amount = row.has("amountPence") && !row.get("amountPence").isJsonNull()
                    ? Optional.of(Money.ofPence(row.get("amountPence").getAsLong()))
                    : Optional.empty();
            result.add(new AdminFareDataDraftRoutePricing(
                    routePricingRowKey(candidateId, discount, peakStatus),
                    candidateId,
                    discount,
                    peakStatus,
                    pricingType,
                    stringField(row, "fareScale", ""),
                    zones,
                    amount,
                    stringField(row, "fareSource", "")
            ));
        }
        return result.stream()
                .sorted(Comparator.comparing(AdminFareDataDraftRoutePricing::candidateId)
                        .thenComparing(AdminFareDataDraftRoutePricing::discount)
                        .thenComparing(row -> row.peakStatus().name()))
                .toList();
    }

    public Optional<AdminFareDataDraftRoutePricing> draftRoutePricing(String draftId, String rowKey) {
        String requiredRowKey = required(rowKey, "route pricing row key");
        return draftRoutePricing(draftId).stream()
                .filter(row -> row.rowKey().equals(requiredRowKey))
                .findFirst();
    }

    public List<AdminFareDataDraftRouteEvidenceGroup> draftRouteEvidenceGroups(String draftId, String candidateId) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject candidate = routeCandidateObject(draft.snapshotCopy(), required(candidateId, "route candidate id"));
        JsonArray groups = effectiveEvidenceGroups(candidate);
        List<AdminFareDataDraftRouteEvidenceGroup> result = new ArrayList<>();
        for (int groupIndex = 0; groupIndex < groups.size(); groupIndex++) {
            result.add(routeEvidenceGroupValue(groupIndex, groups.get(groupIndex).getAsJsonObject()));
        }
        return List.copyOf(result);
    }

    public Optional<AdminFareDataDraftRouteEvidenceGroup> draftRouteEvidenceGroup(
            String draftId,
            String candidateId,
            int groupIndex
    ) {
        return draftRouteEvidenceGroups(draftId, candidateId).stream()
                .filter(group -> group.groupIndex() == groupIndex)
                .findFirst();
    }

    public Optional<AdminFareDataDraftRouteEvidenceRequirement> draftRouteEvidenceRequirement(
            String draftId,
            String candidateId,
            int groupIndex,
            int requirementIndex
    ) {
        return draftRouteEvidenceGroup(draftId, candidateId, groupIndex).stream()
                .flatMap(group -> group.requirements().stream())
                .filter(requirement -> requirement.requirementIndex() == requirementIndex)
                .findFirst();
    }

    public AdminSubmissionResult<AdminFareDataDraftStation> upsertStation(
            String draftId,
            String stationId,
            String displayName,
            String zonesText,
            Instant now
    ) {
        return upsertStation(draftId, stationId, displayName,
                identifier(stationId).isBlank() ? "" : draftStation(draftId, stationId)
                        .map(AdminFareDataDraftStation::pomShortName).orElse(""), zonesText, now);
    }

    public AdminSubmissionResult<AdminFareDataDraftStation> upsertStation(
            String draftId, String stationId, String displayName, String pomShortName, String zonesText, Instant now
    ) {
        AdminFormValues formValues = stationFormValues(stationId, displayName, zonesText, pomShortName);
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "stationId");
        String normalisedStationId = identifier(stationId);
        String normalisedName = normalised(displayName);
        if (normalisedStationId.isBlank()) {
            messages.add(AdminValidationMessage.error("stationId", "Station id is required.", stationId));
        }
        if (normalisedName.isBlank()) {
            messages.add(AdminValidationMessage.error("displayName", "Station name is required.", displayName));
        }
        String checkedShortName = "";
        try {
            checkedShortName = Station.checkedPomShortName(pomShortName);
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error("pomShortName", exception.getMessage(), pomShortName));
        }
        ZoneSet zones = null;
        try {
            zones = parseZoneSet(zonesText);
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error("zones", exception.getMessage(), zonesText));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "stations");
        JsonArray updatedStations = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject station = element.getAsJsonObject();
            if (!normalisedStationId.equals(stringField(station, "id", ""))) {
                updatedStations.add(station.deepCopy());
            }
        }
        JsonObject station = stationObject(normalisedStationId, normalisedName, zones, checkedShortName);
        updatedStations.add(station);
        snapshot.add("stations", updatedStations);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(new AdminFareDataDraftStation(normalisedStationId, normalisedName, zones, checkedShortName));
    }

    public AdminSubmissionResult<AdminFareDataDraftStation> deleteStation(String draftId, String stationId, Instant now) {
        String requiredStationId = required(stationId, "station id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "stations");
        JsonArray updatedStations = new JsonArray();
        AdminFareDataDraftStation removed = null;
        for (JsonElement element : existing) {
            JsonObject station = element.getAsJsonObject();
            if (requiredStationId.equals(stringField(station, "id", ""))) {
                removed = new AdminFareDataDraftStation(
                        requiredStationId,
                        stringField(station, "name", ""),
                        parseJsonZoneSet(station.getAsJsonArray("zones")),
                        stringField(station, "pomShortName", "")
                );
            } else {
                updatedStations.add(station.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("stationId", "Station is not recognised.", requiredStationId)),
                    stationFormValues(requiredStationId, "", "")
            );
        }
        snapshot.add("stations", updatedStations);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, stationFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftStationGroup> upsertStationGroup(
            String draftId,
            String groupId,
            String purpose,
            String stationIdsText,
            Instant now
    ) {
        AdminFormValues formValues = stationGroupFormValues(groupId, purpose, stationIdsText);
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "groupId");
        String normalisedGroupId = identifier(groupId);
        String normalisedPurpose = normalised(purpose);
        if (normalisedGroupId.isBlank()) {
            messages.add(AdminValidationMessage.error("groupId", "Station group id is required.", groupId));
        }
        if (normalisedPurpose.isBlank()) {
            messages.add(AdminValidationMessage.error("purpose", "Purpose is required.", purpose));
        }
        List<String> stationIds = AdminIdentifierList.parse(stationIdsText, "stationIds", messages);
        if (stationIds.isEmpty() && messages.stream().noneMatch(error -> error.path().equals("stationIds"))) {
            messages.add(AdminValidationMessage.error("stationIds", "At least one station id is required.", stationIdsText));
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        if (!stationIds.isEmpty()) {
            Set<String> knownStationIds = draftStations(draftId).stream()
                    .map(AdminFareDataDraftStation::stationId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            List<String> unknown = stationIds.stream()
                    .filter(stationId -> !knownStationIds.contains(stationId))
                    .toList();
            if (!unknown.isEmpty()) {
                messages.add(AdminValidationMessage.error("stationIds", "Unknown station ids: " + AdminIdentifierList.format(unknown), stationIdsText));
            }
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "stationGroups");
        JsonArray updatedGroups = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject group = element.getAsJsonObject();
            if (!normalisedGroupId.equals(stringField(group, "id", ""))) {
                updatedGroups.add(group.deepCopy());
            }
        }
        JsonObject group = stationGroupObject(normalisedGroupId, normalisedPurpose, stationIds);
        updatedGroups.add(group);
        snapshot.add("stationGroups", updatedGroups);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(new AdminFareDataDraftStationGroup(normalisedGroupId, normalisedPurpose, stationIds));
    }

    public AdminSubmissionResult<AdminFareDataDraftStationGroup> deleteStationGroup(String draftId, String groupId, Instant now) {
        String requiredGroupId = required(groupId, "station group id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "stationGroups");
        JsonArray updatedGroups = new JsonArray();
        AdminFareDataDraftStationGroup removed = null;
        for (JsonElement element : existing) {
            JsonObject group = element.getAsJsonObject();
            if (requiredGroupId.equals(stringField(group, "id", ""))) {
                removed = new AdminFareDataDraftStationGroup(
                        requiredGroupId,
                        stringField(group, "purpose", ""),
                        parseJsonStringList(group.getAsJsonArray("stations"))
                );
            } else {
                updatedGroups.add(group.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("groupId", "Station group is not recognised.", requiredGroupId)),
                    stationGroupFormValues(requiredGroupId, "", "")
            );
        }
        snapshot.add("stationGroups", updatedGroups);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, stationGroupFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftNetworkNode> upsertNetworkNode(
            String draftId,
            String originalNodeId,
            String nodeId,
            String stationId,
            String kind,
            boolean inService,
            Instant now
    ) {
        AdminFormValues formValues = networkNodeFormValues(
                originalNodeId, nodeId, stationId, kind, inService
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "nodeId");
        String originalId = identifier(originalNodeId);
        String targetId = identifier(nodeId);
        String station = identifier(stationId);
        String nodeKind = normalised(kind);
        requireFormValue(targetId, "nodeId", "Node id is required.", nodeId, messages);
        requireFormValue(station, "stationId", "Farewise station is required.", stationId, messages);
        requireFormValue(nodeKind, "kind", "Operational kind is required.", kind, messages);

        AdminFareDataDraft draft = requireDraft(draftId);
        List<AdminFareDataDraftNetworkNode> existingNodes = draftNetworkNodes(draftId);
        if (!originalId.isBlank() && existingNodes.stream().noneMatch(node -> node.nodeId().equals(originalId))) {
            messages.add(AdminValidationMessage.error(
                    "originalNodeId", "Network node being edited is not recognised.", originalNodeId
            ));
        }
        if (existingNodes.stream().anyMatch(node -> node.nodeId().equals(targetId) && !node.nodeId().equals(originalId))) {
            messages.add(AdminValidationMessage.error("nodeId", "Network node id is already configured.", nodeId));
        }
        Set<String> knownStations = draftStations(draftId).stream()
                .map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!station.isBlank() && !knownStations.contains(station)) {
            messages.add(AdminValidationMessage.error("stationId", "Farewise station is not recognised.", stationId));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraftNetworkNode value = new AdminFareDataDraftNetworkNode(
                targetId, station, nodeKind, inService
        );
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonArray existing = mutableArray(network, "nodes");
        JsonArray updatedNodes = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject node = element.getAsJsonObject();
            String existingId = stringField(node, "id", "");
            if (!(existingId.equals(targetId) || (!originalId.isBlank() && existingId.equals(originalId)))) {
                updatedNodes.add(node.deepCopy());
            }
        }
        updatedNodes.add(networkNodeObject(value));
        network.add("nodes", updatedNodes);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftNetworkNode> deleteNetworkNode(
            String draftId,
            String nodeId,
            Instant now
    ) {
        String requiredNodeId = required(nodeId, "network node id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonArray existing = mutableArray(network, "nodes");
        JsonArray updatedNodes = new JsonArray();
        AdminFareDataDraftNetworkNode removed = null;
        for (JsonElement element : existing) {
            JsonObject node = element.getAsJsonObject();
            if (requiredNodeId.equals(stringField(node, "id", ""))) {
                removed = networkNodeValue(node);
            } else {
                updatedNodes.add(node.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("nodeId", "Network node is not recognised.", requiredNodeId)),
                    networkNodeFormValues(requiredNodeId, requiredNodeId, "", "", true)
            );
        }
        network.add("nodes", updatedNodes);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, networkNodeFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftOsiLink> upsertOsiLink(
            String draftId,
            String originalOsiId,
            String osiId,
            String fromStationId,
            String toStationId,
            String fromDeviceIds,
            String toDeviceIds,
            boolean directional,
            String windowSecondsText,
            String weightText,
            boolean routeDemonstrationEligible,
            String demonstratesStationIdsText,
            boolean inService,
            JsonValidationDeviceConfigurationRepository devices,
            Instant now
    ) {
        AdminFormValues formValues = osiLinkFormValues(
                originalOsiId, osiId, fromStationId, toStationId, fromDeviceIds, toDeviceIds, directional,
                windowSecondsText, weightText, routeDemonstrationEligible,
                demonstratesStationIdsText, inService
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "osiId");
        String originalId = identifier(originalOsiId);
        String targetId = identifier(osiId);
        String from = identifier(fromStationId);
        String to = identifier(toStationId);
        List<String> fromDevices = parseDeviceIds(fromDeviceIds);
        List<String> toDevices = parseDeviceIds(toDeviceIds);
        if (!from.isBlank() && from.equals(to)) {
            requireFormValue(normalised(fromDeviceIds), "fromDeviceIds",
                    "Enter the device ids for the first gateline.", fromDeviceIds, messages);
            requireFormValue(normalised(toDeviceIds), "toDeviceIds",
                    "Enter the device ids for the second gateline.", toDeviceIds, messages);
            Set<String> configurations = devices.all().stream()
                    .map(ValidationDeviceConfiguration::configurationNumber)
                    .collect(java.util.stream.Collectors.toSet());
            validateGatelineDevices("fromDeviceIds", fromDeviceIds, configurations, messages);
            validateGatelineDevices("toDeviceIds", toDeviceIds, configurations, messages);
            if (!Collections.disjoint(fromDevices, toDevices)) {
                messages.add(AdminValidationMessage.error(
                        "toDeviceIds", "A device id can belong to only one side of this link.", toDeviceIds));
            }
        } else {
            if (!fromDevices.isEmpty()) {
                messages.add(AdminValidationMessage.error(
                        "fromDeviceIds", "Gateline device ids are only used for links within one station.", fromDeviceIds));
            }
            if (!toDevices.isEmpty()) {
                messages.add(AdminValidationMessage.error(
                        "toDeviceIds", "Gateline device ids are only used for links within one station.", toDeviceIds));
            }
        }
        requireFormValue(targetId, "osiId", "OSI id is required.", osiId, messages);
        requireFormValue(from, "fromStationId", "From station is required.", fromStationId, messages);
        requireFormValue(to, "toStationId", "To station is required.", toStationId, messages);
        Long windowSeconds = parseNonNegativeLong(
                windowSecondsText, "windowSeconds", "Window must be a non-negative whole number.", messages
        );
        Integer weight = parseNonNegativeInteger(weightText, "weight", messages);
        List<String> demonstratesStations = AdminIdentifierList.parse(demonstratesStationIdsText, "demonstratesStationIds", messages);

        AdminFareDataDraft draft = requireDraft(draftId);
        List<AdminFareDataDraftOsiLink> existingLinks = draftOsiLinks(draftId);
        if (!originalId.isBlank() && existingLinks.stream().noneMatch(link -> link.osiId().equals(originalId))) {
            messages.add(AdminValidationMessage.error(
                    "originalOsiId", "OSI link being edited is not recognised.", originalOsiId
            ));
        }
        if (existingLinks.stream().anyMatch(link -> link.osiId().equals(targetId) && !link.osiId().equals(originalId))) {
            messages.add(AdminValidationMessage.error("osiId", "OSI id is already configured.", osiId));
        }
        Set<String> knownStations = draftStations(draftId).stream()
                .map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!from.isBlank() && !knownStations.contains(from)) {
            messages.add(AdminValidationMessage.error("fromStationId", "From station is not recognised.", fromStationId));
        }
        if (!to.isBlank() && !knownStations.contains(to)) {
            messages.add(AdminValidationMessage.error("toStationId", "To station is not recognised.", toStationId));
        }
        List<String> unknownDemonstratedStations = demonstratesStations.stream()
                .filter(station -> !knownStations.contains(station))
                .toList();
        if (!unknownDemonstratedStations.isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "demonstratesStationIds",
                    "Unknown demonstrated station ids: " + AdminIdentifierList.format(unknownDemonstratedStations),
                    demonstratesStationIdsText
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraftOsiLink value = new AdminFareDataDraftOsiLink(
                targetId, from, to, directional, windowSeconds, weight,
                routeDemonstrationEligible, demonstratesStations, inService, fromDevices, toDevices
        );
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonArray existing = mutableArray(network, "osiLinks");
        JsonArray updatedLinks = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject link = element.getAsJsonObject();
            String existingId = stringField(link, "id", "");
            if (!(existingId.equals(targetId) || (!originalId.isBlank() && existingId.equals(originalId)))) {
                updatedLinks.add(link.deepCopy());
            }
        }
        updatedLinks.add(osiLinkObject(value));
        network.add("osiLinks", updatedLinks);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftOsiLink> deleteOsiLink(
            String draftId,
            String osiId,
            Instant now
    ) {
        String requiredOsiId = required(osiId, "OSI id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonArray existing = mutableArray(network, "osiLinks");
        JsonArray updatedLinks = new JsonArray();
        AdminFareDataDraftOsiLink removed = null;
        for (JsonElement element : existing) {
            JsonObject link = element.getAsJsonObject();
            if (requiredOsiId.equals(stringField(link, "id", ""))) {
                removed = osiLinkValue(link);
            } else {
                updatedLinks.add(link.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("osiId", "OSI link is not recognised.", requiredOsiId)),
                    osiLinkFormValues(requiredOsiId, requiredOsiId, "", "", "", "", false, "", "", false, "", true)
            );
        }
        network.add("osiLinks", updatedLinks);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, osiLinkFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftServiceEdge> upsertServiceEdge(
            String draftId, String edgeId, String fromNodeId, String toNodeId, boolean directional,
            String serviceGroup, String zonesText, String zoneSequenceText, String weightText,
            String tariffAttributesText, boolean inService, Instant now
    ) {
        AdminFormValues values = AdminFormValues.submittedBuilder()
                .value("edgeId", edgeId).value("fromNodeId", fromNodeId).value("toNodeId", toNodeId)
                .value("serviceGroup", serviceGroup).value("zones", zonesText)
                .value("zoneSequence", zoneSequenceText).value("weight", weightText)
                .value("tariffAttributes", tariffAttributesText).checked("directional", directional)
                .checked("inService", inService).build();
        List<AdminValidationMessage> messages = new ArrayList<>();
        String id = identifier(edgeId), from = identifier(fromNodeId), to = identifier(toNodeId);
        requireFormValue(id, "edgeId", "Service edge id is required.", edgeId, messages);
        requireKnownNodes(draftId, from, to, messages);
        ZoneSet zones = null;
        try { zones = parseZoneSet(zonesText); }
        catch (IllegalArgumentException exception) { messages.add(AdminValidationMessage.error("zones", exception.getMessage(), zonesText)); }
        List<Integer> sequence = parsePositiveIntegerList(zoneSequenceText, "zoneSequence", messages);
        Integer weight = parseNonNegativeInteger(weightText, "weight", messages);
        List<String> attributes = AdminIdentifierList.parse(tariffAttributesText, "tariffAttributes", messages);
        if (!messages.isEmpty()) return AdminSubmissionResult.rejected(messages, values);
        AdminFareDataDraftServiceEdge value = new AdminFareDataDraftServiceEdge(
                id, from, to, directional, identifier(serviceGroup), zones, sequence, weight, attributes, inService
        );
        return saveNetworkRow(draftId, "serviceEdges", id, serviceEdgeObject(value), value, values, now);
    }

    public AdminSubmissionResult<AdminFareDataDraftTransferEdge> upsertTransferEdge(
            String draftId, String edgeId, String interchangeName, String fromNodeId, String toNodeId,
            boolean directional, boolean requiresTap, String weightText, boolean inService, Instant now
    ) {
        AdminFormValues values = AdminFormValues.submittedBuilder()
                .value("edgeId", edgeId).value("interchangeName", interchangeName)
                .value("fromNodeId", fromNodeId).value("toNodeId", toNodeId).value("weight", weightText)
                .checked("directional", directional).checked("requiresTap", requiresTap)
                .checked("inService", inService).build();
        List<AdminValidationMessage> messages = new ArrayList<>();
        String id = identifier(edgeId), from = identifier(fromNodeId), to = identifier(toNodeId);
        requireFormValue(id, "edgeId", "Transfer edge id is required.", edgeId, messages);
        requireKnownNodes(draftId, from, to, messages);
        Integer weight = parseNonNegativeInteger(weightText, "weight", messages);
        if (!messages.isEmpty()) return AdminSubmissionResult.rejected(messages, values);
        AdminFareDataDraftTransferEdge value = new AdminFareDataDraftTransferEdge(
                id, normalised(interchangeName), from, to, directional, requiresTap, weight, inService
        );
        return saveNetworkRow(draftId, "transferEdges", id, transferEdgeObject(value), value, values, now);
    }

    public AdminSubmissionResult<AdminFareDataDraftPinkReader> upsertPinkReader(
            String draftId, String readerId, String stationId, String demonstratesStationId,
            String transferEdgeIdsText, boolean inService, Instant now
    ) {
        AdminFormValues values = AdminFormValues.submittedBuilder()
                .value("readerId", readerId).value("stationId", stationId)
                .value("demonstratesStationId", demonstratesStationId)
                .value("transferEdgeIds", transferEdgeIdsText).checked("inService", inService).build();
        List<AdminValidationMessage> messages = new ArrayList<>();
        String id = identifier(readerId), station = identifier(stationId), demonstrates = identifier(demonstratesStationId);
        requireFormValue(id, "readerId", "Pink reader id is required.", readerId, messages);
        Set<String> knownStations = draftStations(draftId).stream().map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toSet());
        if (!knownStations.contains(station)) messages.add(AdminValidationMessage.error("stationId", "Pink-reader station is not recognised.", stationId));
        if (!knownStations.contains(demonstrates)) messages.add(AdminValidationMessage.error("demonstratesStationId", "Demonstrated station is not recognised.", demonstratesStationId));
        List<String> edgeIds = AdminIdentifierList.parse(transferEdgeIdsText, "transferEdgeIds", messages);
        Set<String> knownEdges = draftTransferEdges(draftId).stream().map(AdminFareDataDraftTransferEdge::edgeId)
                .collect(java.util.stream.Collectors.toSet());
        List<String> unknown = edgeIds.stream().filter(edge -> !knownEdges.contains(edge)).toList();
        if (!unknown.isEmpty()) messages.add(AdminValidationMessage.error("transferEdgeIds", "Unknown transfer edge ids: " + AdminIdentifierList.format(unknown), transferEdgeIdsText));
        if (!messages.isEmpty()) return AdminSubmissionResult.rejected(messages, values);
        AdminFareDataDraftPinkReader value = new AdminFareDataDraftPinkReader(id, station, demonstrates, edgeIds, inService);
        return saveNetworkRow(draftId, "pinkReaders", id, pinkReaderObject(value), value, values, now);
    }

    public AdminSubmissionResult<String> deleteNetworkLink(String draftId, String collection, String id, Instant now) {
        return deleteNetworkLink(draftId, AdminFormValues.submittedBuilder()
                .value("networkKind", collection).value("id", id).checked("confirmed", true).build(), now);
    }

    public AdminSubmissionResult<String> deleteNetworkLink(String draftId, AdminFormValues form, Instant now) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        String collection = form.value("networkKind");
        String requiredId = identifier(form.value("id"));
        if (!form.checkedFields().contains("confirmed")) {
            messages.add(AdminValidationMessage.error(
                    "delete", "Confirm deletion before removing the network item.", form.value("id")
            ));
        }
        boolean recognised = Set.of("serviceEdges", "transferEdges", "pinkReaders").contains(collection);
        if (!recognised) {
            messages.add(AdminValidationMessage.error("networkKind", "Network-link collection is invalid.", collection));
        }
        requireFormValue(requiredId, "id", "Network item id is required.", form.value("id"), messages);
        if (!recognised || requiredId.isBlank()) {
            return AdminSubmissionResult.rejected(messages, form);
        }
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonArray updated = new JsonArray();
        boolean removed = false;
        for (JsonElement element : mutableArray(network, collection)) {
            if (requiredId.equals(stringField(element.getAsJsonObject(), "id", ""))) removed = true;
            else updated.add(element.deepCopy());
        }
        if (removed) {
            network.add(collection, updated);
            messages.addAll(validateSnapshotObject(snapshot));
        } else {
            messages.add(AdminValidationMessage.error("id", "Network item is not recognised.", form.value("id")));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, form);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(requiredId);
    }

    private void requireKnownNodes(String draftId, String from, String to, List<AdminValidationMessage> messages) {
        Set<String> nodes = draftNetworkNodes(draftId).stream().map(AdminFareDataDraftNetworkNode::nodeId)
                .collect(java.util.stream.Collectors.toSet());
        if (!nodes.contains(from)) messages.add(AdminValidationMessage.error("fromNodeId", "From node is not recognised.", from));
        if (!nodes.contains(to)) messages.add(AdminValidationMessage.error("toNodeId", "To node is not recognised.", to));
    }

    private <T> AdminSubmissionResult<T> saveNetworkRow(
            String draftId, String collection, String id, JsonObject row, T value,
            AdminFormValues formValues, Instant now
    ) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonArray updated = new JsonArray();
        for (JsonElement existing : mutableArray(network, collection)) {
            if (!id.equals(stringField(existing.getAsJsonObject(), "id", ""))) updated.add(existing.deepCopy());
        }
        updated.add(row);
        network.add(collection, updated);
        List<AdminValidationMessage> defects = validateSnapshotObject(snapshot);
        if (!defects.isEmpty()) return AdminSubmissionResult.rejected(defects, formValues);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    private static void checkRailwayTime(
            String value, String field, String missing, List<AdminValidationMessage> messages
    ) {
        String text = normalised(value);
        if (text.isBlank()) {
            messages.add(AdminValidationMessage.error(field, missing, value));
            return;
        }
        try {
            CapApplicabilityResolver.parseRailwayTime(text);
        } catch (SnapshotValidationException exception) {
            messages.add(AdminValidationMessage.error(field, exception.getMessage(), value));
        }
    }

    public AdminSubmissionResult<AdminFareDataDraftCapRule> upsertCapRule(
            String draftId, String identityId, String accountingWindow, boolean zonal,
            String ruleId, String overrideDate, String overrideReason, String eligibleJourneysText,
            String calendarSelectorsText, String startRailwayTime, String endRailwayTime,
            String farePeakStatusesText, String originStationIdsText, String originStationGroupIdsText,
            String reason, Instant now
    ) {
        AdminFormValues form = AdminFormValues.submittedBuilder()
                .value("identityId", identityId).value("accountingWindow", accountingWindow)
                .value("ruleId", ruleId).value("overrideDate", overrideDate).value("overrideReason", overrideReason)
                .value("eligibleJourneys", eligibleJourneysText).value("calendarSelectors", calendarSelectorsText)
                .value("startRailwayTime", startRailwayTime).value("endRailwayTime", endRailwayTime)
                .value("farePeakStatuses", farePeakStatusesText).value("originStationIds", originStationIdsText)
                .value("originStationGroupIds", originStationGroupIdsText).value("reason", reason)
                .checked("zonal", zonal).build();
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(form, messages, "identityId");
        String identity = identifier(identityId), rule = identifier(ruleId), window = normalised(accountingWindow);
        requireFormValue(identity, "identityId", "Cap identity id is required.", identityId, messages);
        requireFormValue(rule, "ruleId", "Applicability rule id is required.", ruleId, messages);
        if (!Set.of("RAILWAY_DAY", "RAILWAY_WEEK").contains(window))
            messages.add(AdminValidationMessage.error("accountingWindow", "Accounting window is not recognised.", accountingWindow));
        List<String> journeys = parseJourneyApplicabilities(eligibleJourneysText, messages);
        List<String> calendars = parseEnumTokens(calendarSelectorsText);
        List<String> peaks = parseEnumTokens(farePeakStatusesText);
        if (calendars.isEmpty() || calendars.stream().anyMatch(value -> !Set.of("ANY", "PUBLIC_HOLIDAY", "SATURDAY", "SUNDAY", "WEEKDAY_NON_PUBLIC_HOLIDAY").contains(value)))
            messages.add(AdminValidationMessage.error("calendarSelectors", "Calendar selectors contain an unknown value.", calendarSelectorsText));
        if (peaks.isEmpty() || peaks.stream().anyMatch(value -> !Set.of("ANY", "PEAK", "OFF_PEAK").contains(value)))
            messages.add(AdminValidationMessage.error("farePeakStatuses", "Fare peak statuses contain an unknown value.", farePeakStatusesText));
        checkRailwayTime(startRailwayTime, "startRailwayTime", "Start railway time is required.", messages);
        checkRailwayTime(endRailwayTime, "endRailwayTime", "End railway time is required.", messages);
        if (!normalised(overrideDate).isBlank()) {
            try { LocalDate.parse(normalised(overrideDate)); }
            catch (DateTimeParseException exception) { messages.add(AdminValidationMessage.error("overrideDate", "Choose a valid override date.", overrideDate)); }
        }
        List<String> originStations = AdminIdentifierList.parse(originStationIdsText, "originStationIds", messages);
        Set<String> knownStations = draftStations(draftId).stream().map(AdminFareDataDraftStation::stationId).collect(java.util.stream.Collectors.toSet());
        List<String> unknownStations = originStations.stream().filter(id -> !knownStations.contains(id)).toList();
        if (!unknownStations.isEmpty()) messages.add(AdminValidationMessage.error("originStationIds", "Unknown origin station ids: " + AdminIdentifierList.format(unknownStations), originStationIdsText));
        List<String> originGroups = AdminIdentifierList.parse(originStationGroupIdsText, "originStationGroupIds", messages);
        Set<String> knownGroups = draftStationGroups(draftId).stream().map(AdminFareDataDraftStationGroup::groupId).collect(java.util.stream.Collectors.toSet());
        List<String> unknownGroups = originGroups.stream().filter(id -> !knownGroups.contains(id)).toList();
        if (!unknownGroups.isEmpty()) messages.add(AdminValidationMessage.error("originStationGroupIds", "Unknown origin station-group ids: " + AdminIdentifierList.format(unknownGroups), originStationGroupIdsText));
        if (!messages.isEmpty()) return AdminSubmissionResult.rejected(messages, form);

        AdminFareDataDraft draft = requireDraft(draftId); JsonObject snapshot = draft.snapshotCopy();
        JsonArray identities = mutableArray(snapshot, "capIdentities"); JsonObject identityObject = null;
        for (JsonElement element : identities) if (identity.equals(stringField(element.getAsJsonObject(), "id", ""))) identityObject = element.getAsJsonObject();
        if (identityObject == null) { identityObject = new JsonObject(); identityObject.addProperty("id", identity); identityObject.add("applicabilityRules", new JsonArray()); identityObject.add("dateOverrides", new JsonArray()); identities.add(identityObject); }
        identityObject.addProperty("accountingWindow", window); identityObject.addProperty("zonal", zonal);
        JsonArray targetRules;
        Optional<String> date = normalised(overrideDate).isBlank() ? Optional.empty() : Optional.of(normalised(overrideDate));
        if (date.isEmpty()) targetRules = mutableArray(identityObject, "applicabilityRules");
        else {
            JsonObject override = null;
            for (JsonElement element : mutableArray(identityObject, "dateOverrides")) if (date.get().equals(stringField(element.getAsJsonObject(), "date", ""))) override = element.getAsJsonObject();
            if (override == null) { override = new JsonObject(); override.addProperty("date", date.get()); override.add("applicabilityRules", new JsonArray()); mutableArray(identityObject, "dateOverrides").add(override); }
            override.addProperty("reason", normalised(overrideReason)); targetRules = mutableArray(override, "applicabilityRules");
        }
        JsonArray updatedRules = new JsonArray();
        for (JsonElement element : targetRules) if (!rule.equals(stringField(element.getAsJsonObject(), "id", ""))) updatedRules.add(element.deepCopy());
        JsonObject ruleObject = capRuleObject(rule, journeys, calendars, startRailwayTime, endRailwayTime, peaks, originStations, originGroups, reason);
        updatedRules.add(ruleObject);
        if (date.isEmpty()) identityObject.add("applicabilityRules", updatedRules);
        else {
            for (JsonElement element : mutableArray(identityObject, "dateOverrides")) if (date.get().equals(stringField(element.getAsJsonObject(), "date", ""))) element.getAsJsonObject().add("applicabilityRules", updatedRules);
        }
        List<AdminValidationMessage> defects = validateSnapshotObject(snapshot);
        if (!defects.isEmpty()) return AdminSubmissionResult.rejected(defects, form);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(capRuleValue(identity, window, zonal, date, normalised(overrideReason), ruleObject));
    }

    public AdminSubmissionResult<String> deleteCapConfiguration(
            String draftId, String identityId, String overrideDate, String ruleId, boolean wholeIdentity, Instant now
    ) {
        return deleteCapConfiguration(draftId, AdminFormValues.submittedBuilder()
                .value("identityId", identityId).value("overrideDate", overrideDate).value("ruleId", ruleId)
                .checked("deleteIdentity", wholeIdentity).checked("deleteRule", !wholeIdentity)
                .checked("confirmed", true).build(), now);
    }

    public AdminSubmissionResult<String> deleteCapConfiguration(String draftId, AdminFormValues form, Instant now) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        boolean wholeIdentity = form.checkedFields().contains("deleteIdentity");
        boolean singleRule = form.checkedFields().contains("deleteRule");
        String identity = identifier(form.value("identityId"));
        String date = normalised(form.value("overrideDate"));
        String rule = identifier(form.value("ruleId"));
        if (!form.checkedFields().contains("confirmed")) {
            messages.add(AdminValidationMessage.error("delete", wholeIdentity
                    ? "Confirm deletion before removing the cap identity."
                    : "Confirm deletion before removing the cap rule."));
        }
        if (wholeIdentity == singleRule) {
            messages.add(AdminValidationMessage.error("delete", "Choose one cap deletion action."));
        }
        requireFormValue(identity, "identityId", "Cap identity id is required.", form.value("identityId"), messages);
        boolean validDate = true;
        if (singleRule) {
            requireFormValue(rule, "ruleId", "Cap rule id is required.", form.value("ruleId"), messages);
            if (!date.isEmpty()) {
                try {
                    LocalDate.parse(date);
                } catch (DateTimeParseException invalid) {
                    validDate = false;
                    messages.add(AdminValidationMessage.error(
                            "overrideDate", "Choose a valid override date.", form.value("overrideDate")
                    ));
                }
            }
        }
        if (identity.isBlank()) {
            return AdminSubmissionResult.rejected(messages, form);
        }
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray identities = mutableArray(snapshot, "capIdentities");
        JsonArray updatedIdentities = new JsonArray();
        boolean foundIdentity = false;
        boolean removed = false;
        for (JsonElement element : identities) {
            JsonObject candidate = element.getAsJsonObject();
            if (!identity.equals(stringField(candidate, "id", ""))) { updatedIdentities.add(candidate.deepCopy()); continue; }
            foundIdentity = true;
            if (wholeIdentity) { removed = true; continue; }
            JsonObject copy = candidate.deepCopy();
            if (date.isBlank()) {
                JsonArray rules = mutableArray(copy, "applicabilityRules"), updated = new JsonArray();
                for (JsonElement row : rules) { if (rule.equals(stringField(row.getAsJsonObject(), "id", ""))) removed = true; else updated.add(row.deepCopy()); }
                copy.add("applicabilityRules", updated);
            } else {
                JsonArray overrides = mutableArray(copy, "dateOverrides"), updatedOverrides = new JsonArray();
                for (JsonElement overrideElement : overrides) {
                    JsonObject override = overrideElement.getAsJsonObject().deepCopy();
                    if (date.equals(stringField(override, "date", ""))) {
                        JsonArray updatedRules = new JsonArray();
                        for (JsonElement row : mutableArray(override, "applicabilityRules")) { if (rule.equals(stringField(row.getAsJsonObject(), "id", ""))) removed = true; else updatedRules.add(row.deepCopy()); }
                        if (!updatedRules.isEmpty()) { override.add("applicabilityRules", updatedRules); updatedOverrides.add(override); }
                    } else updatedOverrides.add(override);
                }
                copy.add("dateOverrides", updatedOverrides);
            }
            updatedIdentities.add(copy);
        }
        if (!foundIdentity || (!removed && !rule.isBlank() && validDate)) {
            messages.add(AdminValidationMessage.error("cap", "Cap configuration is not recognised.", identity));
        }
        if (removed && wholeIdentity != singleRule) {
            snapshot.add("capIdentities", updatedIdentities);
            messages.addAll(validateSnapshotObject(snapshot));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, form);
        }
        saveDraftSnapshot(draft, snapshot, now); return AdminSubmissionResult.accepted(identity);
    }

    public AdminSubmissionResult<AdminFareDataDraftFareScale> upsertFareScale(
            String draftId,
            String fareScaleId,
            String displayName,
            String family,
            Instant now
    ) {
        AdminFormValues formValues = fareScaleFormValues(fareScaleId, displayName, family);
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "fareScaleId");
        String normalisedFareScaleId = identifier(fareScaleId);
        String normalisedDisplayName = normalised(displayName);
        String normalisedFamily = normalised(family);
        if (normalisedFareScaleId.isBlank()) {
            messages.add(AdminValidationMessage.error("fareScaleId", "Fare scale id is required.", fareScaleId));
        }
        if (normalisedDisplayName.isBlank()) {
            messages.add(AdminValidationMessage.error("displayName", "Fare scale name is required.", displayName));
        }
        if (normalisedFamily.isBlank()) {
            messages.add(AdminValidationMessage.error("family", "Fare scale family is required.", family));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareScales");
        JsonArray updatedFareScales = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject fareScale = element.getAsJsonObject();
            if (!normalisedFareScaleId.equals(stringField(fareScale, "id", ""))) {
                updatedFareScales.add(fareScale.deepCopy());
            }
        }
        AdminFareDataDraftFareScale value = new AdminFareDataDraftFareScale(
                normalisedFareScaleId,
                normalisedDisplayName,
                normalisedFamily
        );
        updatedFareScales.add(fareScaleObject(value));
        snapshot.add("fareScales", updatedFareScales);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftFareScale> deleteFareScale(
            String draftId,
            String fareScaleId,
            Instant now
    ) {
        String requiredFareScaleId = required(fareScaleId, "fare scale id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareScales");
        JsonArray updatedFareScales = new JsonArray();
        AdminFareDataDraftFareScale removed = null;
        for (JsonElement element : existing) {
            JsonObject fareScale = element.getAsJsonObject();
            if (requiredFareScaleId.equals(stringField(fareScale, "id", ""))) {
                removed = new AdminFareDataDraftFareScale(
                        requiredFareScaleId,
                        stringField(fareScale, "name", ""),
                        stringField(fareScale, "family", "")
                );
            } else {
                updatedFareScales.add(fareScale.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("fareScaleId", "Fare scale is not recognised.", requiredFareScaleId)),
                    fareScaleFormValues(requiredFareScaleId, "", "")
            );
        }
        snapshot.add("fareScales", updatedFareScales);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, fareScaleFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftFareScaleRule> upsertFareScaleRule(
            String draftId,
            String ruleId,
            String fareScaleId,
            String priorityText,
            String requiredAnyAttributesText,
            String requiredAllAttributesText,
            String permittedAttributesText,
            Instant now
    ) {
        AdminFormValues formValues = fareScaleRuleFormValues(
                ruleId,
                fareScaleId,
                priorityText,
                requiredAnyAttributesText,
                requiredAllAttributesText,
                permittedAttributesText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "ruleId");
        String normalisedRuleId = identifier(ruleId);
        String normalisedFareScaleId = identifier(fareScaleId);
        if (normalisedRuleId.isBlank()) {
            messages.add(AdminValidationMessage.error("ruleId", "Fare scale rule id is required.", ruleId));
        }
        if (normalisedFareScaleId.isBlank()) {
            messages.add(AdminValidationMessage.error("fareScaleId", "Fare scale is required.", fareScaleId));
        }
        Integer priority = parseInteger(priorityText, "priority", messages);
        List<String> requiredAny = AdminIdentifierList.parse(requiredAnyAttributesText, "requiredAnyAttributes", messages);
        List<String> requiredAll = AdminIdentifierList.parse(requiredAllAttributesText, "requiredAllAttributes", messages);
        List<String> permitted = AdminIdentifierList.parse(permittedAttributesText, "permittedAttributes", messages);
        boolean parsedPermitted = messages.stream().noneMatch(error -> error.path().equals("permittedAttributes"));
        List<String> requiredAllButNotPermitted = requiredAll.stream()
                .filter(attribute -> !permitted.contains(attribute))
                .sorted()
                .toList();
        if (parsedPermitted && !requiredAllButNotPermitted.isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "permittedAttributes",
                    "Permitted attributes must include every required-all attribute: "
                            + AdminIdentifierList.format(requiredAllButNotPermitted),
                    permittedAttributesText
            ));
        }
        if (parsedPermitted && !requiredAny.isEmpty() && requiredAny.stream().noneMatch(permitted::contains)) {
            messages.add(AdminValidationMessage.error(
                    "permittedAttributes",
                    "Permitted attributes must include at least one required-any attribute.",
                    permittedAttributesText
            ));
        }
        if (!normalisedFareScaleId.isBlank()) {
            Set<String> knownFareScales = draftFareScales(draftId).stream()
                    .map(AdminFareDataDraftFareScale::fareScaleId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            if (!knownFareScales.contains(normalisedFareScaleId)) {
                messages.add(AdminValidationMessage.error("fareScaleId", "Fare scale is not recognised.", fareScaleId));
            }
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareScaleRules");
        JsonArray updatedRules = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject rule = element.getAsJsonObject();
            if (!normalisedRuleId.equals(stringField(rule, "id", ""))) {
                updatedRules.add(rule.deepCopy());
            }
        }
        AdminFareDataDraftFareScaleRule value = new AdminFareDataDraftFareScaleRule(
                normalisedRuleId,
                normalisedFareScaleId,
                priority,
                requiredAny,
                requiredAll,
                permitted
        );
        updatedRules.add(fareScaleRuleObject(value));
        snapshot.add("fareScaleRules", updatedRules);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftFareScaleRule> deleteFareScaleRule(
            String draftId,
            String ruleId,
            Instant now
    ) {
        String requiredRuleId = required(ruleId, "fare scale rule id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareScaleRules");
        JsonArray updatedRules = new JsonArray();
        AdminFareDataDraftFareScaleRule removed = null;
        for (JsonElement element : existing) {
            JsonObject rule = element.getAsJsonObject();
            if (requiredRuleId.equals(stringField(rule, "id", ""))) {
                removed = new AdminFareDataDraftFareScaleRule(
                        requiredRuleId,
                        stringField(rule, "fareScale", ""),
                        rule.get("priority").getAsInt(),
                        parseJsonStringList(rule.getAsJsonArray("requiredAnyAttributes")),
                        parseJsonStringList(rule.getAsJsonArray("requiredAllAttributes")),
                        parseJsonStringList(rule.getAsJsonArray("permittedAttributes"))
                );
            } else {
                updatedRules.add(rule.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("ruleId", "Fare scale rule is not recognised.", requiredRuleId)),
                    fareScaleRuleFormValues(requiredRuleId, "", "", "", "", "")
            );
        }
        snapshot.add("fareScaleRules", updatedRules);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftFareTableEntry> upsertFareTableEntry(
            String draftId,
            String originalRowKey,
            String zonesText,
            String fareScaleId,
            String discount,
            String peakStatusText,
            String amountPenceText,
            Instant now
    ) {
        return upsertFareTableEntry(draftId, originalRowKey, zonesText, fareScaleId, discount, peakStatusText,
                amountPenceText, now, List.of());
    }

    // A parsing error rules out saving, but other fields still need their independent checks.
    public AdminSubmissionResult<AdminFareDataDraftFareTableEntry> upsertFareTableEntry(
            String draftId,
            String originalRowKey,
            String zonesText,
            String fareScaleId,
            String discount,
            String peakStatusText,
            String amountPenceText,
            Instant now,
            List<AdminValidationMessage> inputErrors
    ) {
        AdminFormValues formValues = fareTableEntryFormValues(
                originalRowKey,
                zonesText,
                fareScaleId,
                discount,
                peakStatusText,
                amountPenceText
        );
        List<AdminValidationMessage> messages = new ArrayList<>(inputErrors);
        AdminRouteIdentifiers.checkForm(formValues, messages, "fareScaleId", "discount");
        ZoneSet zones = null;
        if (inputErrors.stream().noneMatch(error -> error.path().equals("zones"))) {
            try {
                zones = parseZoneSet(zonesText);
            } catch (IllegalArgumentException exception) {
                messages.add(AdminValidationMessage.error("zones", exception.getMessage(), zonesText));
            }
        }
        String normalisedFareScaleId = identifier(fareScaleId);
        String normalisedDiscount = identifier(discount);
        if (normalisedFareScaleId.isBlank()) {
            messages.add(AdminValidationMessage.error("fareScaleId", "Fare scale is required.", fareScaleId));
        }
        if (normalisedDiscount.isBlank() && inputErrors.stream().noneMatch(error -> error.path().equals("discount"))) {
            messages.add(AdminValidationMessage.error("discount", "Discount entitlement is required.", discount));
        }
        PeakStatus peakStatus = parsePeakStatus(peakStatusText, messages);
        Money amount = inputErrors.stream().anyMatch(error -> error.path().equals("amountPounds"))
                ? null : parseMoneyPence(amountPenceText, "amountPence", messages);
        if (!normalisedFareScaleId.isBlank()) {
            Set<String> knownFareScales = draftFareScales(draftId).stream()
                    .map(AdminFareDataDraftFareScale::fareScaleId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            if (!knownFareScales.contains(normalisedFareScaleId)) {
                messages.add(AdminValidationMessage.error("fareScaleId", "Fare scale is not recognised.", fareScaleId));
            }
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String targetRowKey = fareTableRowKey(
                zones,
                new FareScaleId(normalisedFareScaleId),
                new DiscountEntitlement(normalisedDiscount),
                peakStatus
        );
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareTable");
        JsonArray updatedEntries = new JsonArray();
        String rowToReplace = identifier(originalRowKey);
        for (JsonElement element : existing) {
            JsonObject entry = element.getAsJsonObject();
            String existingRowKey = fareTableRowKey(entry);
            boolean replacesOriginal = !rowToReplace.isBlank() && rowToReplace.equals(existingRowKey);
            boolean replacesSameKey = rowToReplace.isBlank() && targetRowKey.equals(existingRowKey);
            if (!replacesOriginal && !replacesSameKey) {
                updatedEntries.add(entry.deepCopy());
            }
        }
        AdminFareDataDraftFareTableEntry value = new AdminFareDataDraftFareTableEntry(
                targetRowKey,
                zones,
                normalisedFareScaleId,
                normalisedDiscount,
                peakStatus,
                amount
        );
        updatedEntries.add(fareTableEntryObject(value));
        snapshot.add("fareTable", updatedEntries);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftFareTableEntry> deleteFareTableEntry(
            String draftId,
            String rowKey,
            Instant now
    ) {
        String requiredRowKey = required(rowKey, "fare table row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareTable");
        JsonArray updatedEntries = new JsonArray();
        AdminFareDataDraftFareTableEntry removed = null;
        for (JsonElement element : existing) {
            JsonObject entry = element.getAsJsonObject();
            if (requiredRowKey.equals(fareTableRowKey(entry))) {
                ZoneSet zones = parseJsonZoneSet(entry.getAsJsonArray("zones"));
                String fareScaleId = stringField(entry, "fareScale", "");
                String discount = stringField(entry, "discount", "");
                PeakStatus peakStatus = parsePeakStatus(stringField(entry, "peakStatus", ""));
                removed = new AdminFareDataDraftFareTableEntry(
                        requiredRowKey,
                        zones,
                        fareScaleId,
                        discount,
                        peakStatus,
                        Money.ofPence(entry.get("amountPence").getAsLong())
                );
            } else {
                updatedEntries.add(entry.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("rowKey", "Fare table entry is not recognised.", requiredRowKey)),
                    fareTableEntryFormValues(requiredRowKey, "", "", "", "", "")
            );
        }
        snapshot.add("fareTable", updatedEntries);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, fareTableEntryFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftStationPairFare> upsertStationPairFare(
            String draftId,
            String originalRowKey,
            String fareId,
            String originStationId,
            String destinationStationId,
            String discount,
            String peakStatusText,
            String amountPenceText,
            Instant now
    ) {
        AdminFormValues formValues = stationPairFareFormValues(
                originalRowKey,
                fareId,
                originStationId,
                destinationStationId,
                discount,
                peakStatusText,
                amountPenceText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "originStationId", "destinationStationId", "discount");
        String normalisedOrigin = identifier(originStationId);
        String normalisedDestination = identifier(destinationStationId);
        String normalisedDiscount = identifier(discount);
        requireFormValue(normalisedOrigin, "originStationId", "Origin station is required.", originStationId, messages);
        requireFormValue(
                normalisedDestination,
                "destinationStationId",
                "Destination station is required.",
                destinationStationId,
                messages
        );
        requireFormValue(normalisedDiscount, "discount", "Discount entitlement is required.", discount, messages);
        PeakStatus peakStatus = parsePeakStatus(peakStatusText, messages);
        Money amount = parseMoneyPence(amountPenceText, "amountPence", messages);
        Set<String> knownStationIds = draftStations(draftId).stream()
                .map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!normalisedOrigin.isBlank() && !knownStationIds.contains(normalisedOrigin)) {
            messages.add(AdminValidationMessage.error(
                    "originStationId", "Origin station is not recognised.", originStationId
            ));
        }
        if (!normalisedDestination.isBlank() && !knownStationIds.contains(normalisedDestination)) {
            messages.add(AdminValidationMessage.error(
                    "destinationStationId", "Destination station is not recognised.", destinationStationId
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String normalisedFareId = identifier(fareId);
        if (normalisedFareId.isBlank()) {
            normalisedFareId = normalisedOrigin + "-" + normalisedDestination;
        }
        String targetRowKey = stationPairFareRowKey(
                normalisedOrigin, normalisedDestination, normalisedDiscount, peakStatus
        );
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "stationPairFares");
        JsonArray updatedRows = new JsonArray();
        String rowToReplace = identifier(originalRowKey);
        for (JsonElement element : existing) {
            JsonObject existingRow = element.getAsJsonObject();
            String existingRowKey = stationPairFareRowKey(existingRow);
            boolean replacesOriginal = !rowToReplace.isBlank() && rowToReplace.equals(existingRowKey);
            boolean replacesSameKey = rowToReplace.isBlank() && targetRowKey.equals(existingRowKey);
            if (!replacesOriginal && !replacesSameKey) {
                updatedRows.add(existingRow.deepCopy());
            }
        }
        AdminFareDataDraftStationPairFare value = new AdminFareDataDraftStationPairFare(
                targetRowKey,
                normalisedFareId,
                normalisedOrigin,
                normalisedDestination,
                normalisedDiscount,
                peakStatus,
                amount
        );
        updatedRows.add(stationPairFareObject(value));
        snapshot.add("stationPairFares", updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftStationPairFare> deleteStationPairFare(
            String draftId,
            String rowKey,
            Instant now
    ) {
        String requiredRowKey = required(rowKey, "station-pair fare row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "stationPairFares");
        JsonArray updatedRows = new JsonArray();
        AdminFareDataDraftStationPairFare removed = null;
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (requiredRowKey.equals(stationPairFareRowKey(row))) {
                removed = stationPairFareValue(row);
            } else {
                updatedRows.add(row.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "rowKey", "Station-pair fare is not recognised.", requiredRowKey
                    )),
                    stationPairFareFormValues(requiredRowKey, "", "", "", "", "", "")
            );
        }
        snapshot.add("stationPairFares", updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, stationPairFareFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftBusTramFare> upsertBusTramFare(
            String draftId,
            String originalRowKey,
            String modeText,
            String discount,
            String amountPenceText,
            Instant now
    ) {
        AdminFormValues formValues = busTramFareFormValues(
                originalRowKey, modeText, discount, amountPenceText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "discount");
        TransportMode mode = parseBusTramMode(modeText, messages);
        String normalisedDiscount = identifier(discount);
        requireFormValue(
                normalisedDiscount, "discount", "Discount entitlement is required.", discount, messages
        );
        Money amount = parseMoneyPence(amountPenceText, "amountPence", messages);
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String targetRowKey = busTramFareRowKey(mode, normalisedDiscount);
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "busTramFares");
        JsonArray updatedRows = new JsonArray();
        String rowToReplace = identifier(originalRowKey);
        for (JsonElement element : existing) {
            JsonObject existingRow = element.getAsJsonObject();
            String existingRowKey = busTramFareRowKey(existingRow);
            boolean replacesOriginal = !rowToReplace.isBlank() && rowToReplace.equals(existingRowKey);
            boolean replacesSameKey = rowToReplace.isBlank() && targetRowKey.equals(existingRowKey);
            if (!replacesOriginal && !replacesSameKey) {
                updatedRows.add(existingRow.deepCopy());
            }
        }
        AdminFareDataDraftBusTramFare value = new AdminFareDataDraftBusTramFare(
                targetRowKey, mode, normalisedDiscount, amount
        );
        updatedRows.add(busTramFareObject(value));
        snapshot.add("busTramFares", updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftCapLevel> upsertCapLevel(
            String draftId,
            String originalRowKey,
            String capIdentityId,
            String zonesText,
            String discountText,
            String amountPenceText,
            Instant now
    ) {
        AdminFormValues formValues = capLevelFormValues(
                originalRowKey, capIdentityId, zonesText, discountText, amountPenceText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "capIdentityId", "discount");
        String identityId = identifier(capIdentityId);
        String discountId = identifier(discountText);
        requireFormValue(identityId, "capIdentityId", "Cap identity is required.", capIdentityId, messages);
        requireFormValue(discountId, "discount", "Discount entitlement is required.", discountText, messages);
        ZoneSet zones = null;
        try {
            zones = zonesText == null || zonesText.isBlank() ? ZoneSet.empty() : parseZoneSet(zonesText);
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error("zones", exception.getMessage(), zonesText));
        }
        Money amount = parseMoneyPence(amountPenceText, "amountPence", messages);

        AdminFareDataDraft draft = requireDraft(draftId);
        Optional<AdminFareDataDraftCapIdentityOption> identity = draftCapIdentityOptions(draftId).stream()
                .filter(option -> option.capIdentityId().equals(identityId))
                .findFirst();
        if (!identityId.isBlank() && identity.isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "capIdentityId", "Cap identity is not recognised.", capIdentityId
            ));
        }
        if (zones != null && identity.isPresent() && identity.get().zonal() && zones.isEmpty()) {
            messages.add(AdminValidationMessage.error("zones", "Zonal cap levels require at least one zone.", zonesText));
        }
        if (zones != null && identity.isPresent() && !identity.get().zonal() && !zones.isEmpty()) {
            messages.add(AdminValidationMessage.error("zones", "Non-zonal cap levels must not specify zones.", zonesText));
        }
        String originalKey = identifier(originalRowKey);
        List<AdminFareDataDraftCapLevel> existingLevels = draftCapLevels(draftId);
        if (!originalKey.isBlank() && existingLevels.stream().noneMatch(level -> level.rowKey().equals(originalKey))) {
            messages.add(AdminValidationMessage.error(
                    "originalRowKey", "Cap level being edited is not recognised.", originalRowKey
            ));
        }
        String targetRowKey = zones == null ? null : capLevelRowKey(identityId, zones, discountId);
        if (targetRowKey != null && existingLevels.stream().anyMatch(level -> level.rowKey().equals(targetRowKey)
                && !level.rowKey().equals(originalKey))) {
            messages.add(AdminValidationMessage.error(
                    "capIdentityId", "A cap level with this identity, zones, and discount already exists.", capIdentityId
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraftCapLevel value = new AdminFareDataDraftCapLevel(
                targetRowKey, identityId, zones, discountId, amount
        );
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "capLevels");
        JsonArray updatedLevels = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject level = element.getAsJsonObject();
            String rowKey = capLevelRowKey(level);
            if (!(rowKey.equals(targetRowKey) || (!originalKey.isBlank() && rowKey.equals(originalKey)))) {
                updatedLevels.add(level.deepCopy());
            }
        }
        updatedLevels.add(capLevelObject(value));
        snapshot.add("capLevels", updatedLevels);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftCapLevel> deleteCapLevel(
            String draftId,
            String rowKey,
            Instant now
    ) {
        String requiredRowKey = required(rowKey, "cap-level row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "capLevels");
        JsonArray updatedLevels = new JsonArray();
        AdminFareDataDraftCapLevel removed = null;
        for (JsonElement element : existing) {
            JsonObject level = element.getAsJsonObject();
            if (requiredRowKey.equals(capLevelRowKey(level))) {
                removed = capLevelValue(level);
            } else {
                updatedLevels.add(level.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("rowKey", "Cap level is not recognised.", requiredRowKey)),
                    capLevelFormValues(requiredRowKey, "", "", "", "")
            );
        }
        snapshot.add("capLevels", updatedLevels);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, capLevelFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftPublicHoliday> addPublicHoliday(
            String draftId,
            String dateText,
            Instant now
    ) {
        AdminFormValues formValues = publicHolidayFormValues(dateText);
        LocalDate date;
        try {
            date = LocalDate.parse(requiredText(dateText, "public holiday date"));
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "date", "Choose a valid public holiday date.", dateText
                    )),
                    formValues
            );
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray dates = mutableArray(snapshot, "publicHolidays");
        for (JsonElement element : dates) {
            if (date.toString().equals(element.getAsString())) {
                return AdminSubmissionResult.rejected(
                        List.of(AdminValidationMessage.error(
                                "date", "Public holiday date is already configured.", dateText
                        )),
                        formValues
                );
            }
        }
        dates.add(date.toString());
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        AdminFareDataDraftPublicHoliday value = new AdminFareDataDraftPublicHoliday(date);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftBusTramFare> deleteBusTramFare(
            String draftId,
            String rowKey,
            Instant now
    ) {
        String requiredRowKey = required(rowKey, "bus/tram fare row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "busTramFares");
        JsonArray updatedRows = new JsonArray();
        AdminFareDataDraftBusTramFare removed = null;
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (requiredRowKey.equals(busTramFareRowKey(row))) {
                removed = busTramFareValue(row);
            } else {
                updatedRows.add(row.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "rowKey", "Bus/tram fare is not recognised.", requiredRowKey
                    )),
                    busTramFareFormValues(requiredRowKey, "", "", "")
            );
        }
        snapshot.add("busTramFares", updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, busTramFareFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftPublicHoliday> deletePublicHoliday(
            String draftId,
            String dateText,
            Instant now
    ) {
        String requiredDate = required(dateText, "public holiday date");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray dates = mutableArray(snapshot, "publicHolidays");
        JsonArray updatedDates = new JsonArray();
        AdminFareDataDraftPublicHoliday removed = null;
        for (JsonElement element : dates) {
            String existingDate = element.getAsString();
            if (requiredDate.equals(existingDate)) {
                removed = new AdminFareDataDraftPublicHoliday(LocalDate.parse(existingDate));
            } else {
                updatedDates.add(existingDate);
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "date", "Public holiday date is not recognised.", requiredDate
                    )),
                    publicHolidayFormValues(requiredDate)
            );
        }
        snapshot.add("publicHolidays", updatedDates);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, publicHolidayFormValues(removed.dateText()));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftMjtOverride> upsertMjtOverride(
            String draftId, String originStationId, String destinationStationId,
            String timeCategoryText, String durationSecondsText, String reason, Instant now
    ) {
        AdminFormValues formValues = mjtOverrideFormValues(
                originStationId, destinationStationId, timeCategoryText, durationSecondsText, reason
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "originStationId", "destinationStationId");
        String origin = identifier(originStationId);
        String destination = identifier(destinationStationId);
        requireFormValue(origin, "originStationId", "Origin station is required.", originStationId, messages);
        requireFormValue(destination, "destinationStationId", "Destination station is required.",
                destinationStationId, messages);
        Set<String> stations = draftStations(draftId).stream().map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!origin.isBlank() && !stations.contains(origin)) {
            messages.add(AdminValidationMessage.error("originStationId", "Origin station is not recognised.", origin));
        }
        if (!destination.isBlank() && !stations.contains(destination)) {
            messages.add(AdminValidationMessage.error(
                    "destinationStationId", "Destination station is not recognised.", destination));
        }
        TimeCategory category = null;
        try {
            category = TimeCategory.valueOf(requiredText(timeCategoryText, "timeCategory"));
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(
                    "timeCategory", "Time category is not recognised.", timeCategoryText));
        }
        Long durationSeconds = parseNonNegativeLong(
                durationSecondsText, "durationSeconds",
                "Duration must be a non-negative whole number of seconds.", messages
        );
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String rowKey = mjtOverrideRowKey(origin, destination, category);
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "maximumJourneyTimeOverrides");
        JsonArray updated = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (!rowKey.equals(mjtOverrideRowKey(row))) {
                updated.add(row.deepCopy());
            }
        }
        JsonObject row = new JsonObject();
        row.addProperty("origin", origin);
        row.addProperty("destination", destination);
        row.addProperty("timeCategory", category.name());
        row.addProperty("durationSeconds", durationSeconds);
        row.addProperty("reason", normalised(reason));
        updated.add(row);
        snapshot.add("maximumJourneyTimeOverrides", updated);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        AdminFareDataDraftMjtOverride value = new AdminFareDataDraftMjtOverride(
                rowKey, origin, destination, category, durationSeconds, normalised(reason));
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftMjtOverride> deleteMjtOverride(
            String draftId, String rowKey, Instant now
    ) {
        String requiredRowKey = required(rowKey, "MJT override row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "maximumJourneyTimeOverrides");
        JsonArray updated = new JsonArray();
        AdminFareDataDraftMjtOverride removed = null;
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (requiredRowKey.equals(mjtOverrideRowKey(row))) {
                String origin = stringField(row, "origin", "");
                String destination = stringField(row, "destination", "");
                TimeCategory category = TimeCategory.valueOf(stringField(row, "timeCategory", ""));
                removed = new AdminFareDataDraftMjtOverride(
                        requiredRowKey, origin, destination, category,
                        longField(row, "durationSeconds", 0), stringField(row, "reason", ""));
            } else {
                updated.add(row.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("rowKey", "MJT override is not recognised.", requiredRowKey)),
                    AdminFormValues.empty());
        }
        snapshot.add("maximumJourneyTimeOverrides", updated);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, mjtOverrideFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftMjtExtraChunks> upsertMjtExtraChunks(
            String draftId, String originStationId, String destinationStationId,
            String chunksText, String reason, Instant now
    ) {
        AdminFormValues formValues = mjtExtraChunksFormValues(
                originStationId, destinationStationId, chunksText, reason);
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "originStationId", "destinationStationId");
        String origin = identifier(originStationId);
        String destination = identifier(destinationStationId);
        requireFormValue(origin, "originStationId", "Origin station is required.", originStationId, messages);
        requireFormValue(destination, "destinationStationId", "Destination station is required.",
                destinationStationId, messages);
        Set<String> stations = draftStations(draftId).stream().map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!origin.isBlank() && !stations.contains(origin)) {
            messages.add(AdminValidationMessage.error("originStationId", "Origin station is not recognised.", origin));
        }
        if (!destination.isBlank() && !stations.contains(destination)) {
            messages.add(AdminValidationMessage.error(
                    "destinationStationId", "Destination station is not recognised.", destination));
        }
        Integer chunks = parseNonNegativeInteger(chunksText, "chunks", messages);
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String rowKey = mjtExtraChunksRowKey(origin, destination);
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject policy = snapshot.has("maximumJourneyTimePolicy")
                ? snapshot.getAsJsonObject("maximumJourneyTimePolicy").deepCopy() : new JsonObject();
        JsonArray existing = mutableArray(policy, "extraChunks");
        JsonArray updated = new JsonArray();
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (!rowKey.equals(mjtExtraChunksRowKey(row))) {
                updated.add(row.deepCopy());
            }
        }
        JsonObject row = new JsonObject();
        row.addProperty("origin", origin);
        row.addProperty("destination", destination);
        row.addProperty("chunks", chunks);
        row.addProperty("reason", normalised(reason));
        updated.add(row);
        policy.add("extraChunks", updated);
        snapshot.add("maximumJourneyTimePolicy", policy);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        AdminFareDataDraftMjtExtraChunks value = new AdminFareDataDraftMjtExtraChunks(
                rowKey, origin, destination, chunks, normalised(reason));
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftMjtExtraChunks> deleteMjtExtraChunks(
            String draftId, String rowKey, Instant now
    ) {
        String requiredRowKey = required(rowKey, "MJT extra-chunk row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject policy = snapshot.has("maximumJourneyTimePolicy")
                ? snapshot.getAsJsonObject("maximumJourneyTimePolicy").deepCopy() : new JsonObject();
        JsonArray existing = mutableArray(policy, "extraChunks");
        JsonArray updated = new JsonArray();
        AdminFareDataDraftMjtExtraChunks removed = null;
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (requiredRowKey.equals(mjtExtraChunksRowKey(row))) {
                String origin = stringField(row, "origin", "");
                String destination = stringField(row, "destination", "");
                removed = new AdminFareDataDraftMjtExtraChunks(
                        requiredRowKey, origin, destination, integerField(row, "chunks", 0),
                        stringField(row, "reason", ""));
            } else {
                updated.add(row.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "rowKey", "MJT extra-chunk rule is not recognised.", requiredRowKey)),
                    AdminFormValues.empty());
        }
        policy.add("extraChunks", updated);
        snapshot.add("maximumJourneyTimePolicy", policy);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, mjtExtraChunksFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftSurfaceFarePolicy> updateSurfaceFarePolicy(
            String draftId,
            String hopperWindowSecondsText,
            String tramEligibleTravelcardZonesText,
            Instant now
    ) {
        AdminFormValues formValues = surfaceFarePolicyFormValues(
                hopperWindowSecondsText, tramEligibleTravelcardZonesText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        Long hopperWindowSeconds = parseNonNegativeLong(
                hopperWindowSecondsText,
                "hopperWindowSeconds",
                "Hopper window must be a non-negative whole number of seconds.",
                messages
        );
        ZoneSet tramEligibleZones = ZoneSet.empty();
        try {
            if (tramEligibleTravelcardZonesText != null && !tramEligibleTravelcardZonesText.isBlank()) {
                tramEligibleZones = parseZoneSet(tramEligibleTravelcardZonesText);
            }
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(
                    "tramEligibleTravelcardZones",
                    "Tram-eligible Travelcard zones must be positive whole zones, ranges, or an empty set.",
                    tramEligibleTravelcardZonesText
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        snapshot.addProperty("hopperWindowSeconds", hopperWindowSeconds);
        snapshot.add("tramEligibleTravelcardZones", zoneArray(tramEligibleZones));
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        AdminFareDataDraftSurfaceFarePolicy value = surfaceFarePolicyValue(snapshot);
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftMjtPolicy> updateMjtPolicy(
            String draftId, String profile, String baseChunkSecondsText,
            String weekdayDaytimeBaseExtraSecondsText, String weekdayEveningSaturdayMultiplierText,
            String sundayPublicHolidayMultiplierText, String roundUpToSecondsText,
            String dualZonedStationExtraChunksText, boolean useHighestReasonableRouteChunkCount,
            boolean zonesOneToNineUseZonalChunks, String beyondZoneNineStrategy,
            String minimumAllowanceSecondsText, Instant now
    ) {
        AdminFormValues formValues = mjtPolicyFormValues(
                profile, baseChunkSecondsText, weekdayDaytimeBaseExtraSecondsText,
                weekdayEveningSaturdayMultiplierText, sundayPublicHolidayMultiplierText,
                roundUpToSecondsText, dualZonedStationExtraChunksText,
                useHighestReasonableRouteChunkCount, zonesOneToNineUseZonalChunks,
                beyondZoneNineStrategy, minimumAllowanceSecondsText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        String normalisedProfile = normalised(profile);
        String normalisedStrategy = normalised(beyondZoneNineStrategy);
        requireFormValue(normalisedProfile, "profile", "Profile is required.", profile, messages);
        requireFormValue(normalisedStrategy, "beyondZoneNineStrategy",
                "Beyond-zone-9 strategy is required.", beyondZoneNineStrategy, messages);
        Long baseChunkSeconds = parsePositiveLong(baseChunkSecondsText, "baseChunkSeconds", messages);
        Long weekdayExtra = parseNonNegativeLong(weekdayDaytimeBaseExtraSecondsText,
                "weekdayDaytimeBaseExtraSeconds",
                "Weekday daytime base extra must be a non-negative whole number of seconds.", messages);
        Double eveningMultiplier = parseMinimumOneDouble(weekdayEveningSaturdayMultiplierText,
                "weekdayEveningSaturdayMultiplier", messages);
        Double sundayMultiplier = parseMinimumOneDouble(sundayPublicHolidayMultiplierText,
                "sundayPublicHolidayMultiplier", messages);
        Long roundUpToSeconds = parsePositiveLong(roundUpToSecondsText, "roundUpToSeconds", messages);
        Integer dualZoneChunks = parseNonNegativeInteger(dualZonedStationExtraChunksText,
                "dualZonedStationExtraChunks", messages);
        Long minimumAllowance = parseNonNegativeLong(minimumAllowanceSecondsText,
                "minimumAllowanceSeconds", "Minimum allowance must be a non-negative whole number of seconds.",
                messages);
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject policy = snapshot.has("maximumJourneyTimePolicy")
                ? snapshot.getAsJsonObject("maximumJourneyTimePolicy").deepCopy()
                : new JsonObject();
        policy.addProperty("profile", normalisedProfile);
        policy.addProperty("baseChunkSeconds", baseChunkSeconds);
        policy.addProperty("weekdayDaytimeBaseExtraSeconds", weekdayExtra);
        policy.addProperty("weekdayEveningSaturdayMultiplier", eveningMultiplier);
        policy.addProperty("sundayPublicHolidayMultiplier", sundayMultiplier);
        policy.addProperty("roundUpToSeconds", roundUpToSeconds);
        policy.addProperty("dualZonedStationExtraChunks", dualZoneChunks);
        policy.addProperty("useHighestReasonableRouteChunkCount", useHighestReasonableRouteChunkCount);
        policy.addProperty("zonesOneToNineUseZonalChunks", zonesOneToNineUseZonalChunks);
        policy.addProperty("beyondZoneNineStrategy", normalisedStrategy);
        policy.addProperty("minimumAllowanceSeconds", minimumAllowance);
        if (!policy.has("extraChunks")) {
            policy.add("extraChunks", new JsonArray());
        }
        snapshot.add("maximumJourneyTimePolicy", policy);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(draftMjtPolicy(draftId));
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteGenerationPolicy> updateRouteGenerationPolicy(
            String draftId,
            String defaultPathStrategy,
            String alternativePathStrategy,
            String reasonablenessStrategy,
            String maxAlternativesText,
            String maxWeightRatioToDefaultText,
            String maxAdditionalTransfersText,
            String maxOsiLinksText,
            boolean requireObservableEvidenceForAlternativeFare,
            boolean collapseEquivalentFareCandidates,
            Instant now
    ) {
        AdminFormValues formValues = routeGenerationPolicyFormValues(
                defaultPathStrategy, alternativePathStrategy, reasonablenessStrategy,
                maxAlternativesText, maxWeightRatioToDefaultText, maxAdditionalTransfersText,
                maxOsiLinksText, requireObservableEvidenceForAlternativeFare,
                collapseEquivalentFareCandidates
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        String defaultStrategy = normalised(defaultPathStrategy);
        String alternativeStrategy = normalised(alternativePathStrategy);
        String reasonableness = normalised(reasonablenessStrategy);
        if (!"LOWEST_WEIGHT".equals(defaultStrategy)) {
            messages.add(AdminValidationMessage.error(
                    "defaultPathStrategy", "Default path strategy is not supported.", defaultPathStrategy
            ));
        }
        if (!"BOUNDED_K_SHORTEST".equals(alternativeStrategy)) {
            messages.add(AdminValidationMessage.error(
                    "alternativePathStrategy", "Alternative path strategy is not supported.", alternativePathStrategy
            ));
        }
        if (!"CONFIGURED_BOUNDS".equals(reasonableness)) {
            messages.add(AdminValidationMessage.error(
                    "reasonablenessStrategy", "Reasonableness strategy is not supported.", reasonablenessStrategy
            ));
        }
        Integer maxAlternatives = parseNonNegativeInteger(maxAlternativesText, "maxAlternatives", messages);
        Integer maxAdditionalTransfers = parseNonNegativeInteger(
                maxAdditionalTransfersText, "maxAdditionalTransfers", messages
        );
        Integer maxOsiLinks = parseNonNegativeInteger(maxOsiLinksText, "maxOsiLinks", messages);
        Double maxWeightRatio = null;
        try {
            double parsedRatio = Double.parseDouble(requiredText(maxWeightRatioToDefaultText, "max weight ratio"));
            if (!Double.isFinite(parsedRatio) || parsedRatio < 1.0) {
                throw new IllegalArgumentException("max weight ratio must be finite and at least one");
            }
            maxWeightRatio = parsedRatio;
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(
                    "maxWeightRatioToDefault",
                    "Maximum weight ratio must be a finite number of at least 1.",
                    maxWeightRatioToDefaultText
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject network = mutableObject(snapshot, "transportNetwork");
        JsonObject policy = mutableObject(network, "routeGenerationPolicy").deepCopy();
        policy.addProperty("defaultPathStrategy", defaultStrategy);
        policy.addProperty("alternativePathStrategy", alternativeStrategy);
        policy.addProperty("reasonablenessStrategy", reasonableness);
        policy.addProperty("maxAlternatives", maxAlternatives);
        policy.addProperty("maxWeightRatioToDefault", maxWeightRatio);
        policy.addProperty("maxAdditionalTransfers", maxAdditionalTransfers);
        policy.addProperty("maxOsiLinks", maxOsiLinks);
        policy.addProperty(
                "requireObservableEvidenceForAlternativeFare", requireObservableEvidenceForAlternativeFare
        );
        policy.addProperty("collapseEquivalentFareCandidates", collapseEquivalentFareCandidates);
        network.add("routeGenerationPolicy", policy);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(draftRouteGenerationPolicy(draftId));
    }

    public AdminSubmissionResult<AdminFareDataDraftStationCharge> upsertEntryCharge(
            String draftId,
            String originalRowKey,
            String stationId,
            String discount,
            String peakStatusText,
            String chargePenceText,
            String thresholdPenceText,
            Instant now
    ) {
        return upsertStationCharge(
                draftId, originalRowKey, stationId, discount, peakStatusText,
                chargePenceText, thresholdPenceText, now, StationChargeKind.ENTRY
        );
    }

    public AdminSubmissionResult<AdminFareDataDraftStationCharge> upsertNoEntryExitCharge(
            String draftId,
            String originalRowKey,
            String stationId,
            String discount,
            String peakStatusText,
            String chargePenceText,
            String thresholdPenceText,
            Instant now
    ) {
        return upsertStationCharge(
                draftId, originalRowKey, stationId, discount, peakStatusText,
                chargePenceText, thresholdPenceText, now, StationChargeKind.NO_ENTRY_EXIT
        );
    }

    public AdminSubmissionResult<AdminFareDataDraftStationCharge> deleteEntryCharge(
            String draftId,
            String rowKey,
            Instant now
    ) {
        return deleteStationCharge(draftId, rowKey, now, StationChargeKind.ENTRY);
    }

    public AdminSubmissionResult<AdminFareDataDraftStationCharge> deleteNoEntryExitCharge(
            String draftId,
            String rowKey,
            Instant now
    ) {
        return deleteStationCharge(draftId, rowKey, now, StationChargeKind.NO_ENTRY_EXIT);
    }

    private AdminSubmissionResult<AdminFareDataDraftStationCharge> upsertStationCharge(
            String draftId,
            String originalRowKey,
            String stationId,
            String discount,
            String peakStatusText,
            String chargePenceText,
            String thresholdPenceText,
            Instant now,
            StationChargeKind kind
    ) {
        AdminFormValues formValues = stationChargeFormValues(
                originalRowKey, stationId, discount, peakStatusText, chargePenceText, thresholdPenceText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "stationId", "discount");
        String normalisedStation = identifier(stationId);
        String normalisedDiscount = identifier(discount);
        requireFormValue(normalisedStation, "stationId", "Station is required.", stationId, messages);
        requireFormValue(normalisedDiscount, "discount", "Discount entitlement is required.", discount, messages);
        PeakStatus peakStatus = parsePeakStatus(peakStatusText, messages);
        Money charge = parseMoneyPence(chargePenceText, "chargePence", messages);
        Money threshold = parseSignedMoneyPence(thresholdPenceText, "thresholdPence", messages);
        Set<String> knownStationIds = draftStations(draftId).stream()
                .map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!normalisedStation.isBlank() && !knownStationIds.contains(normalisedStation)) {
            messages.add(AdminValidationMessage.error(
                    "stationId", "Station is not recognised.", stationId
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String targetRowKey = stationChargeRowKey(normalisedStation, normalisedDiscount, peakStatus);
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, kind.arrayName);
        JsonArray updatedRows = new JsonArray();
        String rowToReplace = identifier(originalRowKey);
        for (JsonElement element : existing) {
            JsonObject existingRow = element.getAsJsonObject();
            String existingRowKey = stationChargeRowKey(existingRow);
            boolean replacesOriginal = !rowToReplace.isBlank() && rowToReplace.equals(existingRowKey);
            boolean replacesSameKey = rowToReplace.isBlank() && targetRowKey.equals(existingRowKey);
            if (!replacesOriginal && !replacesSameKey) {
                updatedRows.add(existingRow.deepCopy());
            }
        }
        AdminFareDataDraftStationCharge value = new AdminFareDataDraftStationCharge(
                targetRowKey,
                normalisedStation,
                normalisedDiscount,
                peakStatus,
                charge,
                threshold
        );
        updatedRows.add(stationChargeObject(value));
        snapshot.add(kind.arrayName, updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    private AdminSubmissionResult<AdminFareDataDraftStationCharge> deleteStationCharge(
            String draftId,
            String rowKey,
            Instant now,
            StationChargeKind kind
    ) {
        String requiredRowKey = required(rowKey, "station charge row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, kind.arrayName);
        JsonArray updatedRows = new JsonArray();
        AdminFareDataDraftStationCharge removed = null;
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            if (requiredRowKey.equals(stationChargeRowKey(row))) {
                removed = stationChargeValue(row);
            } else {
                updatedRows.add(row.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "rowKey", kind.displayName + " is not recognised.", requiredRowKey
                    )),
                    stationChargeFormValues(requiredRowKey, "", "", "", "", "")
            );
        }
        snapshot.add(kind.arrayName, updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, stationChargeFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteDescription> upsertRouteDescription(
            String draftId,
            String originalRouteId,
            String routeId,
            String operatorCode,
            String description,
            boolean defaultRoute,
            String displayPriorityText,
            Instant now
    ) {
        AdminFormValues formValues = routeDescriptionFormValues(
                originalRouteId,
                routeId,
                operatorCode,
                description,
                defaultRoute,
                displayPriorityText
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "routeId");
        String normalisedRouteId = identifier(routeId);
        String normalisedOperatorCode = normalised(operatorCode);
        String normalisedDescription = normalised(description);
        if (normalisedRouteId.isBlank()) {
            messages.add(AdminValidationMessage.error("routeId", "Route id is required.", routeId));
        }
        Optional<Integer> displayPriority = parseOptionalNonNegativeInteger(
                displayPriorityText,
                "displayPriority",
                "Display priority must be a non-negative whole number.",
                messages
        );
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "routeDescriptions");
        JsonArray updatedRoutes = new JsonArray();
        String routeToReplace = identifier(originalRouteId);
        for (JsonElement element : existing) {
            JsonObject route = element.getAsJsonObject();
            String existingRouteId = stringField(route, "routeId", "");
            boolean replacesOriginal = !routeToReplace.isBlank() && routeToReplace.equals(existingRouteId);
            boolean replacesSameRoute = routeToReplace.isBlank() && normalisedRouteId.equals(existingRouteId);
            if (!replacesOriginal && !replacesSameRoute) {
                updatedRoutes.add(route.deepCopy());
            }
        }
        AdminFareDataDraftRouteDescription value = new AdminFareDataDraftRouteDescription(
                normalisedRouteId,
                normalisedOperatorCode,
                normalisedDescription,
                defaultRoute,
                displayPriority
        );
        updatedRoutes.add(routeDescriptionObject(value));
        snapshot.add("routeDescriptions", updatedRoutes);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteDescription> deleteRouteDescription(
            String draftId,
            String routeId,
            Instant now
    ) {
        String requiredRouteId = required(routeId, "route id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "routeDescriptions");
        JsonArray updatedRoutes = new JsonArray();
        AdminFareDataDraftRouteDescription removed = null;
        for (JsonElement element : existing) {
            JsonObject route = element.getAsJsonObject();
            if (requiredRouteId.equals(stringField(route, "routeId", ""))) {
                removed = new AdminFareDataDraftRouteDescription(
                        requiredRouteId,
                        stringField(route, "operatorCode", ""),
                        stringField(route, "description", ""),
                        booleanField(route, "defaultRoute", false),
                        optionalIntegerField(route, "displayPriority")
                );
            } else {
                updatedRoutes.add(route.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("routeId", "Route description is not recognised.", requiredRouteId)),
                    routeDescriptionFormValues(requiredRouteId, requiredRouteId, "", "", false, "")
            );
        }
        snapshot.add("routeDescriptions", updatedRoutes);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, routeDescriptionFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteCandidate> upsertRouteCandidate(
            String draftId,
            String originalCandidateId,
            String candidateId,
            String originStationId,
            String destinationStationId,
            String routeId,
            String routingType,
            String description,
            String zonesText,
            String zoneSequenceText,
            String lowZoneText,
            String highZoneText,
            String fareScaleId,
            String tariffAttributesText,
            String pathSignature,
            String enRouteStationIdsText,
            String source,
            String initialEvidenceStationId,
            String initialEvidenceMethod,
            Instant now
    ) {
        AdminFormValues formValues = routeCandidateFormValues(
                originalCandidateId,
                candidateId,
                originStationId,
                destinationStationId,
                routeId,
                routingType,
                description,
                zonesText,
                zoneSequenceText,
                lowZoneText,
                highZoneText,
                fareScaleId,
                tariffAttributesText,
                pathSignature,
                enRouteStationIdsText,
                source,
                initialEvidenceStationId,
                initialEvidenceMethod
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "candidateId");
        String normalisedCandidateId = identifier(candidateId);
        String normalisedOrigin = identifier(originStationId);
        String normalisedDestination = identifier(destinationStationId);
        String normalisedRouteId = identifier(routeId);
        String normalisedRoutingType = normalised(routingType);
        String normalisedDescription = normalised(description);
        String normalisedFareScaleId = identifier(fareScaleId);
        String normalisedPathSignature = identifier(pathSignature);
        String normalisedSource = normalised(source);
        String normalisedInitialEvidenceStationId = identifier(initialEvidenceStationId);
        String normalisedInitialEvidenceMethod = normalised(initialEvidenceMethod);
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareRouteCandidates");
        String candidateToReplace = identifier(originalCandidateId);
        boolean createsNewCandidate = true;
        for (JsonElement element : existing) {
            String existingCandidateId = stringField(element.getAsJsonObject(), "id", "");
            if ((!candidateToReplace.isBlank() && candidateToReplace.equals(existingCandidateId))
                    || (candidateToReplace.isBlank() && normalisedCandidateId.equals(existingCandidateId))) {
                createsNewCandidate = false;
                break;
            }
        }
        requireFormValue(normalisedCandidateId, "candidateId", "Candidate id is required.", candidateId, messages);
        requireFormValue(normalisedOrigin, "originStationId", "Origin station is required.", originStationId, messages);
        requireFormValue(normalisedDestination, "destinationStationId", "Destination station is required.", destinationStationId, messages);
        requireFormValue(normalisedRouteId, "routeId", "Route description is required.", routeId, messages);
        if (!List.of("DEFAULT", "ALTERNATIVE").contains(normalisedRoutingType)) {
            messages.add(AdminValidationMessage.error(
                    "routingType", "Routing type must be DEFAULT or ALTERNATIVE.", routingType
            ));
        }
        if (!List.of("OPERATOR_TABLE", "GENERATED", "MANUAL").contains(normalisedSource)) {
            messages.add(AdminValidationMessage.error(
                    "source", "Catalogue source must be OPERATOR_TABLE, GENERATED, or MANUAL.", source
            ));
        }
        if (createsNewCandidate && "ALTERNATIVE".equals(normalisedRoutingType)) {
            requireFormValue(
                    normalisedInitialEvidenceStationId,
                    "initialEvidenceStationId",
                    "Initial evidence station is required for an alternative candidate.",
                    initialEvidenceStationId,
                    messages
            );
            if (!List.of("OSI", "CONTINUATION_ENTRY_AS_OSI", "PINK_READER")
                    .contains(normalisedInitialEvidenceMethod)) {
                messages.add(AdminValidationMessage.error(
                        "initialEvidenceMethod",
                        "Initial evidence method must be OSI, CONTINUATION_ENTRY_AS_OSI, or PINK_READER.",
                        initialEvidenceMethod
                ));
            }
        }
        List<String> enRouteStationIds = AdminIdentifierList.parse(enRouteStationIdsText, "enRouteStationIds", messages);
        if ("ALTERNATIVE".equals(normalisedRoutingType)
                && messages.stream().noneMatch(error -> error.path().equals("enRouteStationIds"))) {
            if (enRouteStationIds.isEmpty()) {
                messages.add(AdminValidationMessage.error(
                        "enRouteStationIds",
                        "En-route stations are required for an alternative candidate.",
                        enRouteStationIdsText
                ));
            } else if (!enRouteStationIds.contains(normalisedOrigin)
                    || !enRouteStationIds.contains(normalisedDestination)) {
                messages.add(AdminValidationMessage.error(
                        "enRouteStationIds",
                        "En-route stations must include the origin and destination.",
                        enRouteStationIdsText
                ));
            }
            if (createsNewCandidate && !normalisedInitialEvidenceStationId.isBlank()
                    && !enRouteStationIds.contains(normalisedInitialEvidenceStationId)) {
                messages.add(AdminValidationMessage.error(
                        "enRouteStationIds",
                        "En-route stations must include the initial evidence station.",
                        enRouteStationIdsText
                ));
            }
        }
        Set<String> knownStationIds = draftStations(draftId).stream()
                .map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toSet());
        checkStationReference(knownStationIds, "originStationId", originStationId, messages);
        checkStationReference(knownStationIds, "destinationStationId", destinationStationId, messages);
        if (createsNewCandidate && "ALTERNATIVE".equals(normalisedRoutingType)) {
            checkStationReference(knownStationIds, "initialEvidenceStationId", initialEvidenceStationId, messages);
        }
        List<AdminFareDataDraftRouteDescription> routes = draftRouteDescriptions(draftId);
        if (!normalisedRouteId.isBlank() && !routes.isEmpty()
                && routes.stream().noneMatch(route -> route.routeId().equals(normalisedRouteId))) {
            messages.add(AdminValidationMessage.error(
                    "routeId", "fare route candidate references unknown route id: " + normalisedRouteId, routeId
            ));
        }
        if (!normalisedFareScaleId.isBlank() && draftFareScale(draftId, normalisedFareScaleId).isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "fareScaleId", "unknown fare scale: " + normalisedFareScaleId, fareScaleId
            ));
        }
        List<String> unknownEnRouteStations = enRouteStationIds.stream()
                .filter(stationId -> !knownStationIds.contains(stationId))
                .toList();
        if (!unknownEnRouteStations.isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "enRouteStationIds",
                    "Unknown en-route station ids: " + AdminIdentifierList.format(unknownEnRouteStations),
                    enRouteStationIdsText
            ));
        }
        ZoneSet zones = null;
        try {
            zones = parseZoneSet(zonesText);
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error("zones", exception.getMessage(), zonesText));
        }
        List<Integer> zoneSequence = parseZoneSequence(zoneSequenceText, messages);
        Optional<Integer> lowZone = parseOptionalPositiveInteger(
                lowZoneText, "lowZone", "Low zone must be a positive whole number.", messages
        );
        Optional<Integer> highZone = parseOptionalPositiveInteger(
                highZoneText, "highZone", "High zone must be a positive whole number.", messages
        );
        if (lowZone.isPresent() && highZone.isPresent() && lowZone.get() > highZone.get()) {
            messages.add(AdminValidationMessage.error(
                    "highZone", "High zone must not be lower than low zone.", highZoneText
            ));
        }
        List<String> tariffAttributes = AdminIdentifierList.parse(tariffAttributesText, "tariffAttributes", messages);
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        JsonArray updatedCandidates = new JsonArray();
        JsonObject preservedCandidate = null;
        for (JsonElement element : existing) {
            JsonObject existingCandidate = element.getAsJsonObject();
            String existingCandidateId = stringField(existingCandidate, "id", "");
            boolean replacesOriginal = !candidateToReplace.isBlank() && candidateToReplace.equals(existingCandidateId);
            boolean replacesSameCandidate = candidateToReplace.isBlank() && normalisedCandidateId.equals(existingCandidateId);
            if (replacesOriginal || replacesSameCandidate) {
                preservedCandidate = existingCandidate.deepCopy();
            } else {
                updatedCandidates.add(existingCandidate.deepCopy());
            }
        }
        AdminFareDataDraftRouteCandidate value = new AdminFareDataDraftRouteCandidate(
                normalisedCandidateId,
                normalisedOrigin,
                normalisedDestination,
                normalisedRouteId,
                normalisedRoutingType,
                normalisedDescription,
                zones,
                zoneSequence,
                lowZone,
                highZone,
                normalisedFareScaleId,
                tariffAttributes,
                normalisedPathSignature,
                enRouteStationIds,
                normalisedSource,
                createsNewCandidate && "ALTERNATIVE".equals(normalisedRoutingType)
                        ? 1
                        : preservedCandidate == null ? 0 : evidenceRequirementGroupCount(preservedCandidate),
                preservedCandidate == null ? 0 : objectFieldSize(preservedCandidate, "mjtOverrideSecondsByTimeCategory")
        );
        JsonObject updatedCandidate = routeCandidateObject(value, preservedCandidate);
        if (createsNewCandidate && "ALTERNATIVE".equals(normalisedRoutingType)) {
            JsonObject group = new JsonObject();
            group.addProperty("id", "initial-evidence");
            JsonArray requirements = new JsonArray();
            requirements.add(routeEvidenceRequirementObject(
                    null,
                    normalisedInitialEvidenceStationId,
                    List.of(normalisedInitialEvidenceMethod),
                    true,
                    false
            ));
            group.add("requirements", requirements);
            updatedCandidate.getAsJsonArray("evidenceRequirementGroups").add(group);
        }
        updatedCandidates.add(updatedCandidate);
        snapshot.add("fareRouteCandidates", updatedCandidates);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteCandidate> deleteRouteCandidate(
            String draftId,
            String candidateId,
            Instant now
    ) {
        String requiredCandidateId = required(candidateId, "route candidate id");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "fareRouteCandidates");
        JsonArray updatedCandidates = new JsonArray();
        AdminFareDataDraftRouteCandidate removed = null;
        for (JsonElement element : existing) {
            JsonObject candidate = element.getAsJsonObject();
            if (requiredCandidateId.equals(stringField(candidate, "id", ""))) {
                removed = routeCandidateValue(candidate);
            } else {
                updatedCandidates.add(candidate.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "candidateId", "Route candidate is not recognised.", requiredCandidateId
                    )),
                    routeCandidateFormValues(
                            requiredCandidateId, requiredCandidateId, "", "", "", "DEFAULT", "", "", "",
                            "", "", "", "", "", "", "OPERATOR_TABLE", "", ""
                    )
            );
        }
        snapshot.add("fareRouteCandidates", updatedCandidates);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, routeCandidateFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftRoutePricing> upsertRoutePricing(
            String draftId,
            String originalRowKey,
            String candidateId,
            String discount,
            String peakStatusText,
            String pricingType,
            String fareScaleId,
            String zonesText,
            String amountPenceText,
            String fareSource,
            Instant now
    ) {
        AdminFormValues formValues = routePricingFormValues(
                originalRowKey,
                candidateId,
                discount,
                peakStatusText,
                pricingType,
                fareScaleId,
                zonesText,
                amountPenceText,
                fareSource
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "candidateId", "discount");
        String normalisedCandidateId = identifier(candidateId);
        String normalisedDiscount = identifier(discount);
        String normalisedPricingType = normalised(pricingType);
        String normalisedFareScaleId = identifier(fareScaleId);
        String normalisedFareSource = normalised(fareSource);
        requireFormValue(normalisedCandidateId, "candidateId", "Route candidate is required.", candidateId, messages);
        requireFormValue(normalisedDiscount, "discount", "Discount entitlement is required.", discount, messages);
        PeakStatus peakStatus = parsePeakStatus(peakStatusText, messages);
        if (!List.of("FARE_TABLE_REFERENCE", "FIXED_AMOUNT_OVERRIDE").contains(normalisedPricingType)) {
            messages.add(AdminValidationMessage.error(
                    "pricingType",
                    "Pricing type must be FARE_TABLE_REFERENCE or FIXED_AMOUNT_OVERRIDE.",
                    pricingType
            ));
        }
        Set<String> knownCandidateIds = draftRouteCandidates(draftId).stream()
                .map(AdminFareDataDraftRouteCandidate::candidateId)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        if (!normalisedCandidateId.isBlank() && !knownCandidateIds.contains(normalisedCandidateId)) {
            messages.add(AdminValidationMessage.error(
                    "candidateId", "Route candidate is not recognised.", candidateId
            ));
        }

        ZoneSet zones = ZoneSet.empty();
        Money amount = null;
        if ("FARE_TABLE_REFERENCE".equals(normalisedPricingType)) {
            try {
                zones = parseZoneSet(zonesText);
            } catch (IllegalArgumentException exception) {
                messages.add(AdminValidationMessage.error("zones", exception.getMessage(), zonesText));
            }
            requireFormValue(normalisedFareScaleId, "fareScaleId", "Fare scale is required.", fareScaleId, messages);
            Set<String> knownFareScaleIds = draftFareScales(draftId).stream()
                    .map(AdminFareDataDraftFareScale::fareScaleId)
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());
            if (!normalisedFareScaleId.isBlank() && !knownFareScaleIds.contains(normalisedFareScaleId)) {
                messages.add(AdminValidationMessage.error(
                        "fareScaleId", "Fare scale is not recognised.", fareScaleId
                ));
            }
        } else if ("FIXED_AMOUNT_OVERRIDE".equals(normalisedPricingType)) {
            amount = parseMoneyPence(amountPenceText, "amountPence", messages);
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        String targetRowKey = routePricingRowKey(normalisedCandidateId, normalisedDiscount, peakStatus);
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "routePricing");
        JsonArray updatedRows = new JsonArray();
        String rowToReplace = identifier(originalRowKey);
        for (JsonElement element : existing) {
            JsonObject existingRow = element.getAsJsonObject();
            String existingRowKey = routePricingRowKey(existingRow);
            boolean replacesOriginal = !rowToReplace.isBlank() && rowToReplace.equals(existingRowKey);
            boolean replacesSameKey = rowToReplace.isBlank() && targetRowKey.equals(existingRowKey);
            if (!replacesOriginal && !replacesSameKey) {
                updatedRows.add(existingRow.deepCopy());
            }
        }
        AdminFareDataDraftRoutePricing value = new AdminFareDataDraftRoutePricing(
                targetRowKey,
                normalisedCandidateId,
                normalisedDiscount,
                peakStatus,
                normalisedPricingType,
                "FARE_TABLE_REFERENCE".equals(normalisedPricingType) ? normalisedFareScaleId : "",
                zones,
                Optional.ofNullable(amount),
                normalisedFareSource
        );
        updatedRows.add(routePricingObject(value));
        snapshot.add("routePricing", updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftRoutePricing> deleteRoutePricing(
            String draftId,
            String rowKey,
            Instant now
    ) {
        String requiredRowKey = required(rowKey, "route pricing row key");
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray existing = mutableArray(snapshot, "routePricing");
        JsonArray updatedRows = new JsonArray();
        AdminFareDataDraftRoutePricing removed = null;
        for (JsonElement element : existing) {
            JsonObject row = element.getAsJsonObject();
            String existingRowKey = routePricingRowKey(row);
            if (requiredRowKey.equals(existingRowKey)) {
                removed = routePricingValue(row);
            } else {
                updatedRows.add(row.deepCopy());
            }
        }
        if (removed == null) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error(
                            "rowKey", "Route pricing row is not recognised.", requiredRowKey
                    )),
                    routePricingFormValues(requiredRowKey, "", "", "", "", "", "", "", "")
            );
        }
        snapshot.add("routePricing", updatedRows);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, routePricingFormValues(removed));
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    private static void checkStationReference(
            Set<String> knownStations, String field, String stationId, List<AdminValidationMessage> messages
    ) {
        String station = identifier(stationId);
        if (!station.isBlank() && !knownStations.contains(station)) {
            messages.add(AdminValidationMessage.error(field, "unknown station: " + station, stationId));
        }
    }

    private void checkEvidenceStation(
            String draftId, String candidateId, String stationId, String field, List<AdminValidationMessage> messages
    ) {
        String station = identifier(stationId);
        if (station.isEmpty()) {
            return;
        }
        Set<String> knownStations = draftStations(draftId).stream()
                .map(AdminFareDataDraftStation::stationId)
                .collect(java.util.stream.Collectors.toSet());
        checkStationReference(knownStations, field, stationId, messages);
        draftRouteCandidate(draftId, candidateId)
                .filter(candidate -> "ALTERNATIVE".equals(candidate.routingType()))
                .filter(candidate -> !candidate.enRouteStationIds().contains(station))
                .ifPresent(candidate -> messages.add(AdminValidationMessage.error(
                        field, "fare route candidate evidence station must be en route: " + station, stationId
                )));
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> createRouteEvidenceGroup(
            String draftId,
            String candidateId,
            String groupId,
            String stationId,
            boolean osi,
            boolean continuationEntryAsOsi,
            boolean pinkReader,
            boolean pinkCountsForHigherFare,
            Instant now
    ) {
        AdminFormValues formValues = routeEvidenceGroupFormValues(
                "", groupId, stationId, osi, continuationEntryAsOsi, pinkReader, pinkCountsForHigherFare
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        String normalisedStationId = identifier(stationId);
        requireFormValue(
                normalisedStationId, "evidenceStationId", "Initial evidence station is required.", stationId, messages
        );
        checkEvidenceStation(draftId, candidateId, stationId, "evidenceStationId", messages);
        List<String> methods = evidenceMethods(osi, continuationEntryAsOsi, pinkReader);
        if (methods.isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "evidenceMethods", "At least one evidence method is required."
            ));
        }
        if (pinkCountsForHigherFare) {
            messages.add(AdminValidationMessage.error(
                    "groupPinkCountsForHigherFare", "Pink reader evidence cannot qualify a higher alternative fare."
            ));
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonObject candidate = routeCandidateObject(snapshot, required(candidateId, "route candidate id"));
        JsonArray groups = mutableEvidenceGroups(candidate);
        JsonObject group = new JsonObject();
        group.addProperty("id", identifier(groupId));
        JsonArray requirements = new JsonArray();
        requirements.add(routeEvidenceRequirementObject(
                null, normalisedStationId, methods, true, pinkCountsForHigherFare
        ));
        group.add("requirements", requirements);
        groups.add(group);
        AdminFareDataDraftRouteEvidenceGroup value = routeEvidenceGroupValue(groups.size() - 1, group);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> renameRouteEvidenceGroup(
            String draftId,
            String candidateId,
            int groupIndex,
            String groupId,
            Instant now
    ) {
        AdminFormValues formValues = routeEvidenceGroupFormValues(
                String.valueOf(groupIndex), groupId, "", false, false, false, false
        );
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray groups = mutableEvidenceGroups(routeCandidateObject(
                snapshot, required(candidateId, "route candidate id")
        ));
        JsonObject group;
        try {
            group = jsonObjectAt(groups, groupIndex, "route evidence group");
        } catch (IllegalArgumentException exception) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("groupIndex", exception.getMessage(), String.valueOf(groupIndex))),
                    formValues
            );
        }
        group.addProperty("id", identifier(groupId));
        AdminFareDataDraftRouteEvidenceGroup value = routeEvidenceGroupValue(groupIndex, group);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteEvidenceGroup> deleteRouteEvidenceGroup(
            String draftId,
            String candidateId,
            int groupIndex,
            Instant now
    ) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray groups = mutableEvidenceGroups(routeCandidateObject(
                snapshot, required(candidateId, "route candidate id")
        ));
        AdminFareDataDraftRouteEvidenceGroup removed;
        try {
            removed = routeEvidenceGroupValue(groupIndex, jsonObjectAt(groups, groupIndex, "route evidence group"));
        } catch (IllegalArgumentException exception) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("groupIndex", exception.getMessage(), String.valueOf(groupIndex))),
                    AdminFormValues.empty()
            );
        }
        groups.remove(groupIndex);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(
                    validationMessages,
                    routeEvidenceGroupFormValues(
                            String.valueOf(groupIndex), removed.groupId(), "", false, false, false, false
                    )
            );
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> upsertRouteEvidenceRequirement(
            String draftId,
            String candidateId,
            int groupIndex,
            String originalGroupIndexText,
            String originalRequirementIndexText,
            String stationId,
            boolean osi,
            boolean continuationEntryAsOsi,
            boolean pinkReader,
            boolean requiredEvidence,
            boolean pinkCountsForHigherFare,
            Instant now
    ) {
        return upsertRouteEvidenceRequirement(
                draftId, candidateId, String.valueOf(groupIndex), originalGroupIndexText, originalRequirementIndexText,
                stationId, osi, continuationEntryAsOsi, pinkReader, requiredEvidence, pinkCountsForHigherFare, now
        );
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> upsertRouteEvidenceRequirement(
            String draftId,
            String candidateId,
            String groupIndexText,
            String originalGroupIndexText,
            String originalRequirementIndexText,
            String stationId,
            boolean osi,
            boolean continuationEntryAsOsi,
            boolean pinkReader,
            boolean requiredEvidence,
            boolean pinkCountsForHigherFare,
            Instant now
    ) {
        AdminFormValues formValues = routeEvidenceRequirementFormValues(
                groupIndexText,
                originalGroupIndexText,
                originalRequirementIndexText,
                stationId,
                osi,
                continuationEntryAsOsi,
                pinkReader,
                requiredEvidence,
                pinkCountsForHigherFare
        );
        List<AdminValidationMessage> messages = new ArrayList<>();
        String normalisedStationId = identifier(stationId);
        requireFormValue(normalisedStationId, "stationId", "Evidence station is required.", stationId, messages);
        checkEvidenceStation(draftId, candidateId, stationId, "stationId", messages);
        List<String> methods = evidenceMethods(osi, continuationEntryAsOsi, pinkReader);
        if (methods.isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "methods", "At least one evidence method is required."
            ));
        }
        if (pinkCountsForHigherFare) {
            messages.add(AdminValidationMessage.error(
                    "pinkCountsForHigherFare", "Pink reader evidence cannot qualify a higher alternative fare."
            ));
        }
        int groupIndex = -1;
        try {
            groupIndex = Integer.parseInt(groupIndexText);
        } catch (NumberFormatException ignored) {
            // Report an invalid selection together with the other fields below.
        }
        if (groupIndex < 0) {
            messages.add(AdminValidationMessage.error("requirementGroupIndex", "Evidence group is required.", groupIndexText));
        }
        Optional<Integer> originalRequirementIndex = parseOptionalIndex(
                originalRequirementIndexText,
                "originalRequirementIndex",
                messages
        );
        Optional<Integer> originalGroupIndex = parseOptionalIndex(
                originalGroupIndexText,
                "originalRequirementGroupIndex",
                messages
        );
        if (normalised(originalRequirementIndexText).isEmpty() != normalised(originalGroupIndexText).isEmpty()) {
            messages.add(AdminValidationMessage.error(
                    "originalRequirementGroupIndex", "Original evidence group and requirement must be supplied together."
            ));
        }

        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray groups = mutableEvidenceGroups(routeCandidateObject(
                snapshot, required(candidateId, "route candidate id")
        ));
        JsonObject group = null;
        if (groupIndex >= 0) {
            try {
                group = jsonObjectAt(groups, groupIndex, "route evidence group");
            } catch (IllegalArgumentException exception) {
                messages.add(AdminValidationMessage.error("requirementGroupIndex", exception.getMessage(), groupIndexText));
            }
        }
        JsonArray originalRequirements = null;
        JsonObject preservedRequirement = null;
        if (originalGroupIndex.isPresent()) {
            try {
                JsonObject originalGroup = jsonObjectAt(
                        groups, originalGroupIndex.get(), "original route evidence group"
                );
                originalRequirements = mutableArray(originalGroup, "requirements");
            } catch (IllegalArgumentException exception) {
                messages.add(AdminValidationMessage.error(
                        "originalRequirementGroupIndex", exception.getMessage(), originalGroupIndexText
                ));
            }
        }
        if (originalRequirements != null && originalRequirementIndex.isPresent()) {
            try {
                preservedRequirement = jsonObjectAt(
                        originalRequirements, originalRequirementIndex.get(), "route evidence requirement"
                ).deepCopy();
            } catch (IllegalArgumentException exception) {
                messages.add(AdminValidationMessage.error(
                        "originalRequirementIndex", exception.getMessage(), originalRequirementIndexText
                ));
            }
        }
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        JsonArray requirements = mutableArray(group, "requirements");
        if (originalRequirementIndex.isPresent() && originalGroupIndex.orElseThrow() != groupIndex) {
            originalRequirements.remove(originalRequirementIndex.get().intValue());
        }
        JsonObject requirement = routeEvidenceRequirementObject(
                preservedRequirement,
                normalisedStationId,
                methods,
                requiredEvidence,
                pinkCountsForHigherFare
        );
        int targetIndex = requirements.size();
        if (originalRequirementIndex.isPresent() && originalGroupIndex.orElseThrow() == groupIndex) {
            targetIndex = originalRequirementIndex.get();
            requirements.set(targetIndex, requirement);
        } else {
            requirements.add(requirement);
        }
        AdminFareDataDraftRouteEvidenceRequirement value = routeEvidenceRequirementValue(targetIndex, requirement);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(validationMessages, formValues);
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(value);
    }

    public AdminSubmissionResult<AdminFareDataDraftRouteEvidenceRequirement> deleteRouteEvidenceRequirement(
            String draftId,
            String candidateId,
            int groupIndex,
            int requirementIndex,
            Instant now
    ) {
        AdminFareDataDraft draft = requireDraft(draftId);
        JsonObject snapshot = draft.snapshotCopy();
        JsonArray groups = mutableEvidenceGroups(routeCandidateObject(
                snapshot, required(candidateId, "route candidate id")
        ));
        JsonObject group;
        JsonObject requirement;
        try {
            group = jsonObjectAt(groups, groupIndex, "route evidence group");
            requirement = jsonObjectAt(
                    mutableArray(group, "requirements"), requirementIndex, "route evidence requirement"
            );
        } catch (IllegalArgumentException exception) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("requirementIndex", exception.getMessage())),
                    AdminFormValues.empty()
            );
        }
        AdminFareDataDraftRouteEvidenceRequirement removed = routeEvidenceRequirementValue(
                requirementIndex, requirement
        );
        mutableArray(group, "requirements").remove(requirementIndex);
        List<AdminValidationMessage> validationMessages = validateSnapshotObject(snapshot);
        if (!validationMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(
                    validationMessages,
                    routeEvidenceRequirementFormValues(groupIndex, removed)
            );
        }
        saveDraftSnapshot(draft, snapshot, now);
        return AdminSubmissionResult.accepted(removed);
    }

    public AdminSubmissionResult<FareDataSnapshotCatalogueEntry> publishDraft(
            String draftId,
            String targetSnapshotId,
            String validFromText,
            Instant now
    ) {
        AdminFormValues formValues = AdminFormValues.submittedBuilder()
                .value("targetSnapshotId", targetSnapshotId)
                .value("validFrom", validFromText)
                .build();
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminRouteIdentifiers.checkForm(formValues, messages, "targetSnapshotId");
        AdminFareDataDraft draft = draftRepository.find(required(draftId, "draft id"))
                .orElseThrow(() -> new IllegalArgumentException("fare data draft is not recognised"));
        String snapshotId = identifier(targetSnapshotId);
        if (snapshotId.isBlank()) {
            messages.add(AdminValidationMessage.error("targetSnapshotId", "Target snapshot id is required."));
        } else if (snapshotStore.catalogue().stream()
                .anyMatch(entry -> entry.snapshotId().equals(snapshotId))) {
            messages.add(AdminValidationMessage.error(
                    "targetSnapshotId",
                    "Target snapshot id is already published. Choose a new version id.",
                    targetSnapshotId
            ));
        }
        LocalDate validFrom = null;
        try {
            validFrom = LocalDate.parse(requiredText(validFromText, "valid from"));
        } catch (IllegalArgumentException | DateTimeParseException exception) {
            messages.add(AdminValidationMessage.error("validFrom", "Choose a valid start date."));
        }

        // Validate the rest of the draft even when one of the proposed overrides is unusable.
        JsonObject snapshot = draft.snapshotCopy();
        if (messages.stream().noneMatch(message -> message.path().equals("targetSnapshotId"))) {
            snapshot.addProperty("snapshotId", snapshotId);
        }
        if (validFrom != null) {
            snapshot.addProperty("validFrom", validFrom.toString());
        }
        AdminRouteIdentifiers.checkSnapshot(snapshot, "snapshot", messages);
        messages.addAll(validateSnapshotObject(snapshot));
        if (!messages.isEmpty()) {
            return AdminSubmissionResult.rejected(messages, formValues);
        }

        try {
            FareDataSnapshotCatalogueEntry entry = snapshotStore.publishStrictAdminSubmission(gson.toJson(snapshot));
            AdminFareDataDraft updated = new AdminFareDataDraft(
                    draft.draftId(),
                    draft.displayName(),
                    draft.baseSnapshotId(),
                    snapshot,
                    draft.createdAt(),
                    now == null ? Instant.now() : now
            );
            draftRepository.save(updated);
            return AdminSubmissionResult.accepted(entry);
        } catch (IllegalArgumentException | SnapshotValidationException exception) {
            messages.add(AdminValidationMessage.error("draft", exception.getMessage()));
            return AdminSubmissionResult.rejected(messages, formValues);
        }
    }

    public FareDataSnapshotCatalogueEntry withdrawFutureSnapshot(String snapshotId, Instant now) {
        LocalDate activeDate = railwayClock.railwayDate(now == null ? Instant.now() : now);
        return snapshotStore.withdrawFutureSnapshot(required(snapshotId, "fare data snapshot id"), activeDate);
    }

    private AdminFareDataDraft requireDraft(String draftId) {
        return draftRepository.find(required(draftId, "draft id"))
                .orElseThrow(() -> new IllegalArgumentException("fare data draft is not recognised"));
    }

    private AdminFareDataDraftSummary summary(AdminFareDataDraft draft) {
        JsonObject snapshot = draft.snapshotCopy();
        return new AdminFareDataDraftSummary(
                draft.draftId(),
                draft.displayName(),
                draft.baseSnapshotId(),
                stringField(snapshot, "snapshotId", "invalid"),
                stringField(snapshot, "validFrom", "invalid"),
                draft.updatedAt(),
                validateSnapshotObject(snapshot)
        );
    }

    private List<AdminValidationMessage> validateSnapshotObject(JsonObject snapshot) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        for (String defect : codec.strictAdminSubmissionDefects(snapshot)) {
            messages.add(AdminValidationMessage.error("snapshot", defect));
        }
        if (!messages.isEmpty()) {
            return List.copyOf(messages);
        }
        try {
            codec.decodeStrictAdminSubmission(snapshot);
        } catch (SnapshotValidationException exception) {
            messages.add(AdminValidationMessage.error("snapshot", exception.getMessage()));
        } catch (RuntimeException exception) {
            messages.add(AdminValidationMessage.error("snapshot", "Fare data snapshot is malformed."));
        }
        return List.copyOf(messages);
    }

    private void saveDraftSnapshot(AdminFareDataDraft draft, JsonObject snapshot, Instant now) {
        draftRepository.save(new AdminFareDataDraft(
                draft.draftId(),
                draft.displayName(),
                draft.baseSnapshotId(),
                snapshot,
                draft.createdAt(),
                now == null ? Instant.now() : now
        ));
    }

    private static JsonObject blankSnapshot(LocalDate validFrom) {
        JsonObject snapshot = new JsonObject();
        snapshot.addProperty("schemaVersion", 1);
        snapshot.addProperty("snapshotId", "new-snapshot-" + validFrom);
        snapshot.addProperty("validFrom", validFrom.toString());
        for (String name : List.of(
                "fareScales",
                "stations",
                "stationGroups",
                "fareScaleRules",
                "fareTable",
                "stationPairFares",
                "routeDescriptions",
                "fareRouteCandidates",
                "routePricing",
                "alternativeFares",
                "entryCharges",
                "noEntryExitCharges",
                "maximumJourneyTimeOverrides",
                "capIdentities",
                "capLevels",
                "busTramFares",
                "tramEligibleTravelcardZones",
                "publicHolidays"
        )) {
            snapshot.add(name, new JsonArray());
        }

        JsonObject routePolicy = new JsonObject();
        routePolicy.addProperty("defaultPathStrategy", "LOWEST_WEIGHT");
        routePolicy.addProperty("alternativePathStrategy", "BOUNDED_K_SHORTEST");
        routePolicy.addProperty("reasonablenessStrategy", "CONFIGURED_BOUNDS");
        routePolicy.addProperty("maxAlternatives", 8);
        routePolicy.addProperty("maxWeightRatioToDefault", 1.75);
        routePolicy.addProperty("maxAdditionalTransfers", 3);
        routePolicy.addProperty("maxOsiLinks", 2);
        routePolicy.addProperty("requireObservableEvidenceForAlternativeFare", true);
        routePolicy.addProperty("collapseEquivalentFareCandidates", true);
        JsonObject network = new JsonObject();
        for (String name : List.of("nodes", "serviceEdges", "transferEdges", "osiLinks", "pinkReaders")) {
            network.add(name, new JsonArray());
        }
        network.add("routeGenerationPolicy", routePolicy);
        snapshot.add("transportNetwork", network);

        JsonObject mjtPolicy = new JsonObject();
        mjtPolicy.addProperty("profile", "REAL_WORLD_LIKE");
        mjtPolicy.addProperty("baseChunkSeconds", 600);
        mjtPolicy.addProperty("weekdayDaytimeBaseExtraSeconds", 3600);
        mjtPolicy.addProperty("weekdayEveningSaturdayMultiplier", 1.1);
        mjtPolicy.addProperty("sundayPublicHolidayMultiplier", 1.2);
        mjtPolicy.addProperty("roundUpToSeconds", 300);
        mjtPolicy.addProperty("dualZonedStationExtraChunks", 1);
        mjtPolicy.addProperty("useHighestReasonableRouteChunkCount", true);
        mjtPolicy.addProperty("zonesOneToNineUseZonalChunks", true);
        mjtPolicy.addProperty("beyondZoneNineStrategy", "EXPLICIT_OVERRIDE_REQUIRED");
        mjtPolicy.addProperty("minimumAllowanceSeconds", 4200);
        mjtPolicy.add("extraChunks", new JsonArray());
        snapshot.add("maximumJourneyTimePolicy", mjtPolicy);
        snapshot.addProperty("hopperWindowSeconds", 3600);
        return snapshot;
    }

    private static JsonArray mutableArray(JsonObject object, String name) {
        if (!object.has(name) || object.get(name).isJsonNull()) {
            JsonArray array = new JsonArray();
            object.add(name, array);
            return array;
        }
        if (!object.get(name).isJsonArray()) {
            throw new IllegalArgumentException(name + " must be an array");
        }
        return object.getAsJsonArray(name);
    }

    private static JsonObject mutableObject(JsonObject object, String name) {
        if (!object.has(name) || object.get(name).isJsonNull()) {
            JsonObject value = new JsonObject();
            object.add(name, value);
            return value;
        }
        if (!object.get(name).isJsonObject()) {
            throw new IllegalArgumentException(name + " must be an object");
        }
        return object.getAsJsonObject(name);
    }

    private static JsonObject stationObject(String stationId, String name, ZoneSet zones, String pomShortName) {
        JsonObject station = new JsonObject();
        station.addProperty("id", stationId);
        station.addProperty("name", name);
        station.addProperty("pomShortName", pomShortName);
        JsonArray zoneArray = new JsonArray();
        for (int zone : zones.numbers()) {
            zoneArray.add(zone);
        }
        station.add("zones", zoneArray);
        return station;
    }

    private static JsonObject stationGroupObject(String groupId, String purpose, List<String> stationIds) {
        JsonObject group = new JsonObject();
        group.addProperty("id", groupId);
        group.addProperty("purpose", purpose);
        JsonArray stations = new JsonArray();
        for (String stationId : stationIds) {
            stations.add(stationId);
        }
        group.add("stations", stations);
        return group;
    }

    private static AdminFareDataDraftNetworkNode networkNodeValue(JsonObject node) {
        return new AdminFareDataDraftNetworkNode(
                stringField(node, "id", ""),
                stringField(node, "station", ""),
                stringField(node, "kind", ""),
                booleanField(node, "inService", true)
        );
    }

    private static JsonObject networkNodeObject(AdminFareDataDraftNetworkNode node) {
        JsonObject object = new JsonObject();
        object.addProperty("id", node.nodeId());
        object.addProperty("station", node.stationId());
        object.addProperty("kind", node.kind());
        object.addProperty("inService", node.inService());
        return object;
    }

    private static AdminFareDataDraftServiceEdge serviceEdgeValue(JsonObject row) {
        return new AdminFareDataDraftServiceEdge(
                stringField(row, "id", ""), stringField(row, "fromNode", ""), stringField(row, "toNode", ""),
                booleanField(row, "directional", false), stringField(row, "serviceGroup", ""),
                parseJsonZoneSet(row.getAsJsonArray("zonesTraversed")),
                parseJsonPositiveIntegerList(row.getAsJsonArray("zoneSequence")),
                integerField(row, "weight", 0), parseJsonStringList(row.getAsJsonArray("tariffAttributes")),
                booleanField(row, "inService", true)
        );
    }

    private static JsonObject serviceEdgeObject(AdminFareDataDraftServiceEdge row) {
        JsonObject object = new JsonObject();
        object.addProperty("id", row.edgeId()); object.addProperty("fromNode", row.fromNodeId());
        object.addProperty("toNode", row.toNodeId()); object.addProperty("directional", row.directional());
        object.addProperty("serviceGroup", row.serviceGroup());
        object.add("zonesTraversed", integerArray(row.zonesTraversed().numbers()));
        object.add("zoneSequence", integerArray(row.zoneSequence()));
        object.addProperty("weight", row.weight()); object.add("tariffAttributes", stringArray(row.tariffAttributes()));
        object.addProperty("inService", row.inService()); return object;
    }

    private static AdminFareDataDraftTransferEdge transferEdgeValue(JsonObject row) {
        return new AdminFareDataDraftTransferEdge(
                stringField(row, "id", ""), stringField(row, "interchangeName", ""),
                stringField(row, "fromNode", ""), stringField(row, "toNode", ""),
                booleanField(row, "directional", false), booleanField(row, "requiresTap", false),
                integerField(row, "weight", 0), booleanField(row, "inService", true)
        );
    }

    private static JsonObject transferEdgeObject(AdminFareDataDraftTransferEdge row) {
        JsonObject object = new JsonObject();
        object.addProperty("id", row.edgeId()); object.addProperty("interchangeName", row.interchangeName());
        object.addProperty("fromNode", row.fromNodeId()); object.addProperty("toNode", row.toNodeId());
        object.addProperty("directional", row.directional()); object.addProperty("requiresTap", row.requiresTap());
        object.addProperty("weight", row.weight()); object.addProperty("inService", row.inService()); return object;
    }

    private static AdminFareDataDraftPinkReader pinkReaderValue(JsonObject row) {
        return new AdminFareDataDraftPinkReader(
                stringField(row, "id", ""), stringField(row, "station", ""),
                stringField(row, "demonstratesStation", ""),
                parseJsonStringList(row.getAsJsonArray("onTransferEdges")), booleanField(row, "inService", true)
        );
    }

    private static JsonObject pinkReaderObject(AdminFareDataDraftPinkReader row) {
        JsonObject object = new JsonObject(); object.addProperty("id", row.readerId());
        object.addProperty("station", row.stationId()); object.addProperty("demonstratesStation", row.demonstratesStationId());
        object.add("onTransferEdges", stringArray(row.transferEdgeIds())); object.addProperty("inService", row.inService());
        return object;
    }

    private static AdminFareDataDraftCapRule capRuleValue(
            String identityId, String accountingWindow, boolean zonal, Optional<String> overrideDate,
            String overrideReason, JsonObject rule
    ) {
        List<String> journeys = new ArrayList<>();
        for (JsonElement element : mutableArray(rule, "eligibleJourneys")) {
            JsonObject journey = element.getAsJsonObject();
            journeys.add(stringField(journey, "kind", "") + ":" + stringField(journey, "capZoneCondition", ""));
        }
        return new AdminFareDataDraftCapRule(
                identityId, accountingWindow, zonal, stringField(rule, "id", ""), overrideDate, overrideReason,
                journeys, parseJsonStringList(rule.getAsJsonArray("calendarSelectors")),
                stringField(rule, "startRailwayTime", ""), stringField(rule, "endRailwayTime", ""),
                parseJsonStringList(rule.getAsJsonArray("farePeakStatuses")),
                parseJsonStringList(rule.getAsJsonArray("originStations")),
                parseJsonStringList(rule.getAsJsonArray("originStationGroups")), stringField(rule, "reason", "")
        );
    }

    private static JsonObject capRuleObject(
            String id, List<String> journeys, List<String> calendars, String start, String end,
            List<String> peaks, List<String> stations, List<String> groups, String reason
    ) {
        JsonObject rule = new JsonObject(); rule.addProperty("id", id); JsonArray journeyArray = new JsonArray();
        for (String journey : journeys) {
            String[] parts = journey.split(":", 2); JsonObject row = new JsonObject();
            row.addProperty("kind", parts[0]); row.addProperty("capZoneCondition", parts[1]); journeyArray.add(row);
        }
        rule.add("eligibleJourneys", journeyArray); rule.add("calendarSelectors", stringArray(calendars));
        rule.addProperty("startRailwayTime", normalised(start)); rule.addProperty("endRailwayTime", normalised(end));
        rule.add("farePeakStatuses", stringArray(peaks)); rule.add("originStations", stringArray(stations));
        rule.add("originStationGroups", stringArray(groups)); rule.addProperty("reason", normalised(reason)); return rule;
    }

    private static JsonArray integerArray(List<Integer> values) {
        JsonArray array = new JsonArray();
        for (Integer value : values) array.add(value);
        return array;
    }

    private static AdminFareDataDraftOsiLink osiLinkValue(JsonObject link) {
        return new AdminFareDataDraftOsiLink(
                stringField(link, "id", ""),
                stringField(link, "fromStation", ""),
                stringField(link, "toStation", ""),
                booleanField(link, "directional", false),
                longField(link, "windowSeconds", 0),
                integerField(link, "weight", 0),
                booleanField(link, "routeDemonstrationEligible", false),
                parseJsonStringList(link.getAsJsonArray("demonstratesStations")),
                booleanField(link, "inService", true),
                parseJsonStringList(link.getAsJsonArray("fromDeviceIds")),
                parseJsonStringList(link.getAsJsonArray("toDeviceIds"))
        );
    }

    private static JsonObject osiLinkObject(AdminFareDataDraftOsiLink link) {
        JsonObject object = new JsonObject();
        object.addProperty("id", link.osiId());
        object.addProperty("fromStation", link.fromStationId());
        object.addProperty("toStation", link.toStationId());
        if (!link.fromDeviceIds().isEmpty()) {
            object.add("fromDeviceIds", stringArray(link.fromDeviceIds()));
            object.add("toDeviceIds", stringArray(link.toDeviceIds()));
        }
        object.addProperty("directional", link.directional());
        object.addProperty("windowSeconds", link.windowSeconds());
        object.addProperty("weight", link.weight());
        object.addProperty("routeDemonstrationEligible", link.routeDemonstrationEligible());
        object.add("demonstratesStations", stringArray(link.demonstratesStationIds()));
        object.addProperty("inService", link.inService());
        return object;
    }

    private static JsonObject fareScaleObject(AdminFareDataDraftFareScale fareScale) {
        JsonObject object = new JsonObject();
        object.addProperty("id", fareScale.fareScaleId());
        object.addProperty("name", fareScale.displayName());
        object.addProperty("family", fareScale.family());
        return object;
    }

    private static JsonObject fareScaleRuleObject(AdminFareDataDraftFareScaleRule rule) {
        JsonObject object = new JsonObject();
        object.addProperty("id", rule.ruleId());
        object.addProperty("fareScale", rule.fareScaleId());
        object.addProperty("priority", rule.priority());
        object.add("requiredAnyAttributes", stringArray(rule.requiredAnyAttributes()));
        object.add("requiredAllAttributes", stringArray(rule.requiredAllAttributes()));
        object.add("permittedAttributes", stringArray(rule.permittedAttributes()));
        return object;
    }

    private static JsonObject fareTableEntryObject(AdminFareDataDraftFareTableEntry entry) {
        JsonObject object = new JsonObject();
        JsonArray zones = new JsonArray();
        for (int zone : entry.zones().numbers()) {
            zones.add(zone);
        }
        object.add("zones", zones);
        object.addProperty("fareScale", entry.fareScaleId());
        object.addProperty("discount", entry.discount());
        object.addProperty("peakStatus", entry.peakStatus().name());
        object.addProperty("amountPence", entry.amount().pence());
        return object;
    }

    private static AdminFareDataDraftCapLevel capLevelValue(JsonObject level) {
        ZoneSet zones = parseJsonOptionalZoneSet(level.getAsJsonArray("zones"));
        String identityId = stringField(level, "capIdentity", "");
        String discount = stringField(level, "discount", "");
        return new AdminFareDataDraftCapLevel(
                capLevelRowKey(identityId, zones, discount),
                identityId,
                zones,
                discount,
                Money.ofPence(level.get("amountPence").getAsLong())
        );
    }

    private static JsonObject capLevelObject(AdminFareDataDraftCapLevel level) {
        JsonObject object = new JsonObject();
        object.addProperty("capIdentity", level.capIdentityId());
        object.add("zones", zoneArray(level.zones()));
        object.addProperty("discount", level.discount());
        object.addProperty("amountPence", level.amount().pence());
        return object;
    }

    private static AdminFareDataDraftStationPairFare stationPairFareValue(JsonObject row) {
        String origin = stringField(row, "origin", "");
        String destination = stringField(row, "destination", "");
        String discount = stringField(row, "discount", "");
        PeakStatus peakStatus = parsePeakStatus(stringField(row, "peakStatus", ""));
        return new AdminFareDataDraftStationPairFare(
                stationPairFareRowKey(origin, destination, discount, peakStatus),
                stringField(row, "id", origin + "-" + destination),
                origin,
                destination,
                discount,
                peakStatus,
                Money.ofPence(row.get("amountPence").getAsLong())
        );
    }

    private static JsonObject stationPairFareObject(AdminFareDataDraftStationPairFare fare) {
        JsonObject object = new JsonObject();
        object.addProperty("id", fare.fareId());
        object.addProperty("origin", fare.originStationId());
        object.addProperty("destination", fare.destinationStationId());
        object.addProperty("discount", fare.discount());
        object.addProperty("peakStatus", fare.peakStatus().name());
        object.addProperty("amountPence", fare.amount().pence());
        return object;
    }

    private static AdminFareDataDraftSurfaceFarePolicy surfaceFarePolicyValue(JsonObject snapshot) {
        JsonArray rows = mutableArray(snapshot.deepCopy(), "busTramFares");
        List<AdminFareDataDraftBusTramFare> fares = new ArrayList<>();
        for (JsonElement element : rows) {
            fares.add(busTramFareValue(element.getAsJsonObject()));
        }
        fares.sort(Comparator.comparing((AdminFareDataDraftBusTramFare fare) -> fare.mode().name())
                .thenComparing(AdminFareDataDraftBusTramFare::discount));
        long hopperWindowSeconds = snapshot.has("hopperWindowSeconds")
                ? snapshot.get("hopperWindowSeconds").getAsLong()
                : 0;
        ZoneSet tramEligibleZones = parseJsonOptionalZoneSet(
                snapshot.getAsJsonArray("tramEligibleTravelcardZones")
        );
        return new AdminFareDataDraftSurfaceFarePolicy(fares, hopperWindowSeconds, tramEligibleZones);
    }

    private static AdminFareDataDraftBusTramFare busTramFareValue(JsonObject row) {
        TransportMode mode = TransportMode.valueOf(stringField(row, "mode", ""));
        String discount = stringField(row, "discount", "");
        return new AdminFareDataDraftBusTramFare(
                busTramFareRowKey(mode, discount),
                mode,
                discount,
                Money.ofPence(row.get("amountPence").getAsLong())
        );
    }

    private static JsonObject busTramFareObject(AdminFareDataDraftBusTramFare fare) {
        JsonObject object = new JsonObject();
        object.addProperty("mode", fare.mode().name());
        object.addProperty("discount", fare.discount());
        object.addProperty("amountPence", fare.amount().pence());
        return object;
    }

    private static AdminFareDataDraftStationCharge stationChargeValue(JsonObject row) {
        String station = stringField(row, "station", "");
        String discount = stringField(row, "discount", "");
        PeakStatus peakStatus = parsePeakStatus(stringField(row, "peakStatus", ""));
        return new AdminFareDataDraftStationCharge(
                stationChargeRowKey(station, discount, peakStatus),
                station,
                discount,
                peakStatus,
                Money.ofPence(stationChargePence(row, "chargePence")),
                Money.ofPence(stationChargePence(row, "thresholdPence"))
        );
    }

    private static long stationChargePence(JsonObject row, String field) {
        if (row.has(field) && !row.get(field).isJsonNull()) {
            return row.get(field).getAsLong();
        }
        return row.get("amountPence").getAsLong();
    }

    private static JsonObject stationChargeObject(AdminFareDataDraftStationCharge charge) {
        JsonObject object = new JsonObject();
        object.addProperty("station", charge.stationId());
        object.addProperty("discount", charge.discount());
        object.addProperty("peakStatus", charge.peakStatus().name());
        object.addProperty("chargePence", charge.charge().pence());
        object.addProperty("thresholdPence", charge.threshold().pence());
        return object;
    }

    private static AdminFareDataDraftRoutePricing routePricingValue(JsonObject row) {
        String candidateId = stringField(row, "candidateId", "");
        String discount = stringField(row, "discount", "");
        PeakStatus peakStatus = parsePeakStatus(stringField(row, "peakStatus", ""));
        ZoneSet zones = parseJsonOptionalZoneSet(row.getAsJsonArray("zones"));
        Optional<Money> amount = row.has("amountPence") && !row.get("amountPence").isJsonNull()
                ? Optional.of(Money.ofPence(row.get("amountPence").getAsLong()))
                : Optional.empty();
        return new AdminFareDataDraftRoutePricing(
                routePricingRowKey(candidateId, discount, peakStatus),
                candidateId,
                discount,
                peakStatus,
                stringField(row, "pricingType", ""),
                stringField(row, "fareScale", ""),
                zones,
                amount,
                stringField(row, "fareSource", "")
        );
    }

    private static JsonObject routePricingObject(AdminFareDataDraftRoutePricing row) {
        JsonObject object = new JsonObject();
        object.addProperty("candidateId", row.candidateId());
        object.addProperty("discount", row.discount());
        object.addProperty("peakStatus", row.peakStatus().name());
        object.addProperty("pricingType", row.pricingType());
        if ("FARE_TABLE_REFERENCE".equals(row.pricingType())) {
            object.addProperty("fareScale", row.fareScaleId());
            JsonArray zones = new JsonArray();
            for (int zone : row.zones().numbers()) {
                zones.add(zone);
            }
            object.add("zones", zones);
        } else {
            object.addProperty("amountPence", row.amount().orElseThrow().pence());
        }
        object.addProperty("fareSource", row.fareSource());
        return object;
    }

    private static JsonObject routeDescriptionObject(AdminFareDataDraftRouteDescription route) {
        JsonObject object = new JsonObject();
        object.addProperty("routeId", route.routeId());
        object.addProperty("operatorCode", route.operatorCode());
        object.addProperty("description", route.description());
        object.addProperty("defaultRoute", route.defaultRoute());
        route.displayPriority().ifPresent(priority -> object.addProperty("displayPriority", priority));
        return object;
    }

    private static AdminFareDataDraftRouteCandidate routeCandidateValue(JsonObject candidate) {
        return new AdminFareDataDraftRouteCandidate(
                stringField(candidate, "id", ""),
                stringField(candidate, "origin", ""),
                stringField(candidate, "destination", ""),
                stringField(candidate, "routeId", ""),
                stringField(candidate, "routingType", ""),
                stringField(candidate, "description", ""),
                parseJsonZoneSet(candidate.getAsJsonArray("zones")),
                parseJsonPositiveIntegerList(candidate.getAsJsonArray("zoneSequence")),
                optionalIntegerField(candidate, "lowZone"),
                optionalIntegerField(candidate, "highZone"),
                stringField(candidate, "fareScale", ""),
                parseJsonStringList(candidate.getAsJsonArray("tariffAttributes")),
                stringField(candidate, "pathSignature", ""),
                parseJsonStringList(candidate.getAsJsonArray("enRouteStations")),
                stringField(candidate, "source", "OPERATOR_TABLE"),
                evidenceRequirementGroupCount(candidate),
                objectFieldSize(candidate, "mjtOverrideSecondsByTimeCategory")
        );
    }

    private static JsonObject routeCandidateObject(
            AdminFareDataDraftRouteCandidate candidate,
            JsonObject preservedCandidate
    ) {
        JsonObject object = preservedCandidate == null ? new JsonObject() : preservedCandidate.deepCopy();
        object.addProperty("id", candidate.candidateId());
        object.addProperty("origin", candidate.originStationId());
        object.addProperty("destination", candidate.destinationStationId());
        object.addProperty("routeId", candidate.routeId());
        object.addProperty("routingType", candidate.routingType());
        object.addProperty("description", candidate.description());
        JsonArray zones = new JsonArray();
        for (int zone : candidate.zones().numbers()) {
            zones.add(zone);
        }
        object.add("zones", zones);
        JsonArray zoneSequence = new JsonArray();
        for (int zone : candidate.zoneSequence()) {
            zoneSequence.add(zone);
        }
        object.add("zoneSequence", zoneSequence);
        object.remove("lowZone");
        candidate.lowZone().ifPresent(zone -> object.addProperty("lowZone", zone));
        object.remove("highZone");
        candidate.highZone().ifPresent(zone -> object.addProperty("highZone", zone));
        object.remove("fareScale");
        if (!candidate.fareScaleId().isBlank()) {
            object.addProperty("fareScale", candidate.fareScaleId());
        }
        object.add("tariffAttributes", stringArray(candidate.tariffAttributes()));
        object.addProperty("pathSignature", candidate.pathSignature());
        object.add("enRouteStations", stringArray(candidate.enRouteStationIds()));
        object.addProperty("source", candidate.source());
        if (preservedCandidate == null) {
            object.add("evidenceRequirementGroups", new JsonArray());
            object.add("mjtOverrideSecondsByTimeCategory", new JsonObject());
        }
        return object;
    }

    private static JsonObject routeCandidateObject(JsonObject snapshot, String candidateId) {
        JsonArray candidates = mutableArray(snapshot, "fareRouteCandidates");
        for (JsonElement element : candidates) {
            JsonObject candidate = element.getAsJsonObject();
            if (candidateId.equals(stringField(candidate, "id", ""))) {
                return candidate;
            }
        }
        throw new IllegalArgumentException("route candidate is not recognised");
    }

    private static JsonArray effectiveEvidenceGroups(JsonObject candidate) {
        if (candidate.has("evidenceRequirementGroups")
                && !candidate.get("evidenceRequirementGroups").isJsonNull()) {
            if (!candidate.get("evidenceRequirementGroups").isJsonArray()) {
                throw new IllegalArgumentException("evidenceRequirementGroups must be an array");
            }
            return candidate.getAsJsonArray("evidenceRequirementGroups");
        }
        JsonArray result = new JsonArray();
        JsonArray legacy = mutableArray(candidate.deepCopy(), "evidenceRequirements");
        int legacyIndex = 1;
        for (JsonElement element : legacy) {
            JsonObject requirement = element.getAsJsonObject();
            if (!booleanField(requirement, "required", true)) {
                continue;
            }
            JsonObject group = new JsonObject();
            group.addProperty("id", "legacy-" + legacyIndex++);
            JsonArray requirements = new JsonArray();
            requirements.add(requirement.deepCopy());
            group.add("requirements", requirements);
            result.add(group);
        }
        return result;
    }

    private static JsonArray mutableEvidenceGroups(JsonObject candidate) {
        if (candidate.has("evidenceRequirementGroups")
                && !candidate.get("evidenceRequirementGroups").isJsonNull()) {
            return mutableArray(candidate, "evidenceRequirementGroups");
        }
        JsonArray groups = effectiveEvidenceGroups(candidate);
        candidate.add("evidenceRequirementGroups", groups);
        candidate.remove("evidenceRequirements");
        return groups;
    }

    private static AdminFareDataDraftRouteEvidenceGroup routeEvidenceGroupValue(
            int groupIndex,
            JsonObject group
    ) {
        JsonArray requirements = mutableArray(group.deepCopy(), "requirements");
        List<AdminFareDataDraftRouteEvidenceRequirement> values = new ArrayList<>();
        for (int requirementIndex = 0; requirementIndex < requirements.size(); requirementIndex++) {
            values.add(routeEvidenceRequirementValue(
                    requirementIndex, requirements.get(requirementIndex).getAsJsonObject()
            ));
        }
        return new AdminFareDataDraftRouteEvidenceGroup(
                groupIndex,
                stringField(group, "id", ""),
                values
        );
    }

    private static AdminFareDataDraftRouteEvidenceRequirement routeEvidenceRequirementValue(
            int requirementIndex,
            JsonObject requirement
    ) {
        return new AdminFareDataDraftRouteEvidenceRequirement(
                requirementIndex,
                stringField(requirement, "station", ""),
                parseJsonStringList(requirement.getAsJsonArray("methods")),
                booleanField(requirement, "required", true),
                booleanField(requirement, "pinkCountsForHigherFare", false)
        );
    }

    private static JsonObject routeEvidenceRequirementObject(
            JsonObject preservedRequirement,
            String stationId,
            List<String> methods,
            boolean requiredEvidence,
            boolean pinkCountsForHigherFare
    ) {
        JsonObject object = preservedRequirement == null ? new JsonObject() : preservedRequirement.deepCopy();
        object.addProperty("station", stationId);
        object.add("methods", stringArray(methods));
        object.addProperty("required", requiredEvidence);
        object.addProperty("pinkCountsForHigherFare", pinkCountsForHigherFare);
        return object;
    }

    private static JsonObject jsonObjectAt(JsonArray array, int index, String name) {
        if (index < 0 || index >= array.size() || !array.get(index).isJsonObject()) {
            throw new IllegalArgumentException(name + " is not recognised");
        }
        return array.get(index).getAsJsonObject();
    }

    private static JsonArray stringArray(List<String> values) {
        JsonArray array = new JsonArray();
        for (String value : values) {
            array.add(value);
        }
        return array;
    }

    private static JsonArray zoneArray(ZoneSet zones) {
        JsonArray array = new JsonArray();
        for (int zone : zones.numbers()) {
            array.add(zone);
        }
        return array;
    }

    public static ZoneSet parseZoneSet(String zonesText) {
        String text = requiredText(zonesText, "zones");
        TreeSet<Integer> numbers = new TreeSet<>();
        for (String token : text.split("[,\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            if (token.contains("-")) {
                String[] bounds = token.split("-", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("zones must be a comma-separated list or range");
                }
                int start = parsePositiveInt(bounds[0], "zone");
                int end = parsePositiveInt(bounds[1], "zone");
                if (end < start) {
                    throw new IllegalArgumentException("zone range must increase");
                }
                // Apply the same bound as a single zone before expanding the range.
                ZoneSet.fromNumbers(end);
                for (int zone = start; zone <= end; zone++) {
                    numbers.add(zone);
                }
            } else {
                numbers.add(parsePositiveInt(token, "zone"));
            }
        }
        if (numbers.isEmpty()) {
            throw new IllegalArgumentException("zones must contain at least one zone");
        }
        int[] values = numbers.stream().mapToInt(Integer::intValue).toArray();
        return ZoneSet.fromNumbers(values);
    }

    private static int parsePositiveInt(String text, String name) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value <= 0) {
                throw new IllegalArgumentException(name + " must be positive");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be a whole number", exception);
        }
    }

    private static ZoneSet parseJsonZoneSet(JsonArray zones) {
        if (zones == null || zones.size() == 0) {
            throw new IllegalArgumentException("station zones must not be empty");
        }
        int[] values = new int[zones.size()];
        for (int i = 0; i < zones.size(); i++) {
            values[i] = zones.get(i).getAsInt();
        }
        return ZoneSet.fromNumbers(values);
    }

    private static ZoneSet parseJsonOptionalZoneSet(JsonArray zones) {
        return zones == null || zones.isEmpty() ? ZoneSet.empty() : parseJsonZoneSet(zones);
    }

    private static List<String> parseJsonStringList(JsonArray array) {
        if (array == null || array.size() == 0) {
            return List.of();
        }
        TreeSet<String> result = new TreeSet<>();
        for (int i = 0; i < array.size(); i++) {
            String value = array.get(i).getAsString();
            if (!value.isBlank()) {
                result.add(value);
            }
        }
        return List.copyOf(result);
    }

    private static List<Integer> parseJsonPositiveIntegerList(JsonArray array) {
        if (array == null || array.size() == 0) {
            return List.of();
        }
        List<Integer> result = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            int value = array.get(i).getAsInt();
            if (value <= 0) {
                throw new IllegalArgumentException("zone sequence must contain positive zones");
            }
            result.add(value);
        }
        return List.copyOf(result);
    }

    private static void validateGatelineDevices(
            String field, String text, Set<String> configurations, List<AdminValidationMessage> messages
    ) {
        if (text == null) {
            return;
        }
        int line = 0;
        for (String raw : text.lines().toList()) {
            line++;
            String id = raw.strip();
            if (id.isEmpty()) {
                continue;
            }
            String issue = AdminInterchangePolicy.deviceIssue(id, configurations);
            if (issue == null) {
                continue;
            }
            messages.add(AdminValidationMessage.error(field, "Line " + line + ". " + issue
                    + " Ask a Minecraft operator to check /data get block <x> <y> <z> deviceId.", id));
        }
    }

    private static List<String> parseDeviceIds(String text) {
        return normalised(text).lines()
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .distinct()
                .sorted()
                .toList();
    }

    private static List<String> parseEnumTokens(String stationIdsText) {
        if (stationIdsText == null || stationIdsText.isBlank()) {
            return List.of();
        }
        TreeSet<String> result = new TreeSet<>();
        for (String token : stationIdsText.split("[,\\s]+")) {
            String value = token.trim();
            if (!value.isBlank()) {
                result.add(value);
            }
        }
        return List.copyOf(result);
    }

    private static List<Integer> parsePositiveIntegerList(
            String text, String path, List<AdminValidationMessage> messages
    ) {
        if (text == null || text.isBlank()) return List.of();
        List<Integer> values = new ArrayList<>();
        for (String token : text.split("[,\\s]+")) {
            try {
                int value = Integer.parseInt(token);
                if (value <= 0) throw new NumberFormatException();
                values.add(value);
            } catch (NumberFormatException exception) {
                messages.add(AdminValidationMessage.error(path, "Zone sequence must contain positive whole-number zones.", text));
                return List.of();
            }
        }
        return List.copyOf(values);
    }

    private static List<String> parseJourneyApplicabilities(
            String text, List<AdminValidationMessage> messages
    ) {
        List<String> values = parseEnumTokens(text);
        if (values.isEmpty()) {
            messages.add(AdminValidationMessage.error("eligibleJourneys", "At least one eligible journey is required.", text));
            return List.of();
        }
        for (String value : values) {
            String[] parts = value.split(":", -1);
            if (parts.length != 2 || !Set.of("RAIL", "BUS", "TRAM").contains(parts[0])
                    || !Set.of("ANY", "CAP_HAS_ZONES").contains(parts[1])) {
                messages.add(AdminValidationMessage.error(
                        "eligibleJourneys", "Eligible journeys must use KIND:ZONE_CONDITION values.", text
                ));
                return List.of();
            }
        }
        return values;
    }

    private static List<String> evidenceMethods(
            boolean osi,
            boolean continuationEntryAsOsi,
            boolean pinkReader
    ) {
        List<String> methods = new ArrayList<>();
        if (osi) {
            methods.add("OSI");
        }
        if (continuationEntryAsOsi) {
            methods.add("CONTINUATION_ENTRY_AS_OSI");
        }
        if (pinkReader) {
            methods.add("PINK_READER");
        }
        return List.copyOf(methods);
    }

    private static List<Integer> parseZoneSequence(
            String text,
            List<AdminValidationMessage> messages
    ) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<Integer> result = new ArrayList<>();
        for (String token : text.split("[,\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            try {
                result.add(parsePositiveInt(token, "zone sequence value"));
            } catch (IllegalArgumentException exception) {
                messages.add(AdminValidationMessage.error(
                        "zoneSequence", "Zone sequence must contain positive whole numbers.", text
                ));
                return List.of();
            }
        }
        return List.copyOf(result);
    }

    private static Integer parseInteger(String text, String field, List<AdminValidationMessage> messages) {
        try {
            return Integer.valueOf(requiredText(text, field));
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(field, "Priority must be a whole number.", text));
            return null;
        }
    }

    private static Money parseMoneyPence(String text, String field, List<AdminValidationMessage> messages) {
        try {
            long value = Long.parseLong(requiredText(text, field));
            if (value < 0) {
                messages.add(AdminValidationMessage.error(field, "Amount must not be negative.", text));
                return null;
            }
            return Money.ofPence(value);
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(field, "Amount must be whole pence.", text));
            return null;
        }
    }

    private static Long parseNonNegativeLong(
            String text,
            String field,
            String message,
            List<AdminValidationMessage> messages
    ) {
        try {
            long value = Long.parseLong(requiredText(text, field));
            if (value < 0) {
                throw new IllegalArgumentException(field + " must not be negative");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(field, message, text));
            return null;
        }
    }

    private static Long parsePositiveLong(String text, String field, List<AdminValidationMessage> messages) {
        Long value = parseNonNegativeLong(text, field, "Value must be a positive whole number.", messages);
        if (value != null && value == 0) {
            messages.add(AdminValidationMessage.error(field, "Value must be a positive whole number.", text));
            return null;
        }
        return value;
    }

    private static Integer parseNonNegativeInteger(
            String text, String field, List<AdminValidationMessage> messages
    ) {
        try {
            int value = Integer.parseInt(requiredText(text, field));
            if (value < 0) {
                throw new IllegalArgumentException(field + " must not be negative");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(field, "Value must be a non-negative whole number.", text));
            return null;
        }
    }

    private static Double parseMinimumOneDouble(
            String text, String field, List<AdminValidationMessage> messages
    ) {
        try {
            double value = Double.parseDouble(requiredText(text, field));
            if (!Double.isFinite(value) || value < 1.0) {
                throw new IllegalArgumentException(field + " must be at least one");
            }
            return value;
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(field, "Multiplier must be a number of at least 1.", text));
            return null;
        }
    }

    private static TransportMode parseBusTramMode(
            String text,
            List<AdminValidationMessage> messages
    ) {
        try {
            TransportMode mode = TransportMode.valueOf(requiredText(text, "mode"));
            if (mode != TransportMode.BUS && mode != TransportMode.TRAM) {
                throw new IllegalArgumentException("mode must be BUS or TRAM");
            }
            return mode;
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error("mode", "Mode must be BUS or TRAM.", text));
            return null;
        }
    }

    private static Money parseSignedMoneyPence(String text, String field, List<AdminValidationMessage> messages) {
        try {
            return Money.ofPence(Long.parseLong(requiredText(text, field)));
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error(field, "Threshold must be whole pence.", text));
            return null;
        }
    }

    private static PeakStatus parsePeakStatus(String text, List<AdminValidationMessage> messages) {
        try {
            return parsePeakStatus(requiredText(text, "peak status"));
        } catch (IllegalArgumentException exception) {
            messages.add(AdminValidationMessage.error("peakStatus", "Peak status must be PEAK or OFF_PEAK.", text));
            return null;
        }
    }

    private static PeakStatus parsePeakStatus(String text) {
        return PeakStatus.valueOf(requiredText(text, "peak status"));
    }

    private static Optional<Integer> parseOptionalNonNegativeInteger(
            String text,
            String field,
            String message,
            List<AdminValidationMessage> messages
    ) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        try {
            int value = Integer.parseInt(text.trim());
            if (value < 0) {
                messages.add(AdminValidationMessage.error(field, message, text));
                return Optional.empty();
            }
            return Optional.of(value);
        } catch (NumberFormatException exception) {
            messages.add(AdminValidationMessage.error(field, message, text));
            return Optional.empty();
        }
    }

    private static Optional<Integer> parseOptionalPositiveInteger(
            String text,
            String field,
            String message,
            List<AdminValidationMessage> messages
    ) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        try {
            int value = Integer.parseInt(text.trim());
            if (value <= 0) {
                messages.add(AdminValidationMessage.error(field, message, text));
                return Optional.empty();
            }
            return Optional.of(value);
        } catch (NumberFormatException exception) {
            messages.add(AdminValidationMessage.error(field, message, text));
            return Optional.empty();
        }
    }

    private static Optional<Integer> parseOptionalIndex(
            String text,
            String field,
            List<AdminValidationMessage> messages
    ) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        try {
            int value = Integer.parseInt(text.trim());
            if (value < 0) {
                throw new NumberFormatException();
            }
            return Optional.of(value);
        } catch (NumberFormatException exception) {
            messages.add(AdminValidationMessage.error(field, "Evidence index is invalid.", text));
            return Optional.empty();
        }
    }

    private static AdminFormValues stationFormValues(String stationId, String displayName, String zonesText) {
        return stationFormValues(stationId, displayName, zonesText, "");
    }

    private static AdminFormValues stationFormValues(String stationId, String displayName, String zonesText, String pomShortName) {
        return AdminFormValues.submittedBuilder()
                .value("stationId", stationId)
                .value("displayName", displayName)
                .value("pomShortName", pomShortName)
                .value("zones", zonesText)
                .build();
    }

    private static AdminFormValues stationFormValues(AdminFareDataDraftStation station) {
        return stationFormValues(station.stationId(), station.displayName(), station.zonesText(), station.pomShortName());
    }

    private static AdminFormValues stationGroupFormValues(String groupId, String purpose, String stationIdsText) {
        return AdminFormValues.submittedBuilder()
                .value("groupId", groupId)
                .value("purpose", purpose)
                .value("stationIds", stationIdsText)
                .build();
    }

    private static AdminFormValues stationGroupFormValues(AdminFareDataDraftStationGroup group) {
        return stationGroupFormValues(group.groupId(), group.purpose(), group.stationIdsText());
    }

    private static AdminFormValues fareScaleFormValues(String fareScaleId, String displayName, String family) {
        return AdminFormValues.submittedBuilder()
                .value("fareScaleId", fareScaleId)
                .value("displayName", displayName)
                .value("family", family)
                .build();
    }

    private static AdminFormValues fareScaleFormValues(AdminFareDataDraftFareScale fareScale) {
        return fareScaleFormValues(fareScale.fareScaleId(), fareScale.displayName(), fareScale.family());
    }

    private static AdminFormValues fareScaleRuleFormValues(
            String ruleId,
            String fareScaleId,
            String priority,
            String requiredAnyAttributes,
            String requiredAllAttributes,
            String permittedAttributes
    ) {
        return AdminFormValues.submittedBuilder()
                .value("ruleId", ruleId)
                .value("ruleFareScaleId", fareScaleId)
                .value("priority", priority)
                .value("requiredAnyAttributes", requiredAnyAttributes)
                .value("requiredAllAttributes", requiredAllAttributes)
                .value("permittedAttributes", permittedAttributes)
                .build();
    }

    private static AdminFormValues fareScaleRuleFormValues(AdminFareDataDraftFareScaleRule rule) {
        return fareScaleRuleFormValues(
                rule.ruleId(),
                rule.fareScaleId(),
                String.valueOf(rule.priority()),
                rule.requiredAnyAttributesText(),
                rule.requiredAllAttributesText(),
                rule.permittedAttributesText()
        );
    }

    private static AdminFormValues fareTableEntryFormValues(
            String rowKey,
            String zones,
            String fareScaleId,
            String discount,
            String peakStatus,
            String amountPence
    ) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", rowKey)
                .value("zones", zones)
                .value("fareScaleId", fareScaleId)
                .value("discount", discount)
                .value("peakStatus", peakStatus)
                .value("amountPence", amountPence)
                .build();
    }

    private static AdminFormValues fareTableEntryFormValues(AdminFareDataDraftFareTableEntry entry) {
        return fareTableEntryFormValues(
                entry.rowKey(),
                entry.zonesText(),
                entry.fareScaleId(),
                entry.discount(),
                entry.peakStatus().name(),
                entry.amountPenceText()
        );
    }

    private static AdminFormValues routeDescriptionFormValues(
            String originalRouteId,
            String routeId,
            String operatorCode,
            String description,
            boolean defaultRoute,
            String displayPriority
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originalRouteId", originalRouteId)
                .value("routeId", routeId)
                .value("operatorCode", operatorCode)
                .value("description", description)
                .value("displayPriority", displayPriority)
                .checked("defaultRoute", defaultRoute)
                .build();
    }

    private static AdminFormValues routeDescriptionFormValues(AdminFareDataDraftRouteDescription route) {
        return routeDescriptionFormValues(
                route.routeId(),
                route.routeId(),
                route.operatorCode(),
                route.description(),
                route.defaultRoute(),
                route.displayPriorityText()
        );
    }

    private static AdminFormValues stationPairFareFormValues(
            String rowKey,
            String fareId,
            String originStationId,
            String destinationStationId,
            String discount,
            String peakStatus,
            String amountPence
    ) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", rowKey)
                .value("fareId", fareId)
                .value("originStationId", originStationId)
                .value("destinationStationId", destinationStationId)
                .value("discount", discount)
                .value("peakStatus", peakStatus)
                .value("amountPence", amountPence)
                .build();
    }

    private static AdminFormValues stationPairFareFormValues(AdminFareDataDraftStationPairFare fare) {
        return stationPairFareFormValues(
                fare.rowKey(),
                fare.fareId(),
                fare.originStationId(),
                fare.destinationStationId(),
                fare.discount(),
                fare.peakStatus().name(),
                fare.amountPenceText()
        );
    }

    private static AdminFormValues busTramFareFormValues(
            String rowKey,
            String mode,
            String discount,
            String amountPence
    ) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", rowKey)
                .value("mode", mode)
                .value("discount", discount)
                .value("amountPence", amountPence)
                .build();
    }

    private static AdminFormValues busTramFareFormValues(AdminFareDataDraftBusTramFare fare) {
        return busTramFareFormValues(
                fare.rowKey(), fare.mode().name(), fare.discount(), fare.amountPenceText()
        );
    }

    private static AdminFormValues surfaceFarePolicyFormValues(
            String hopperWindowSeconds,
            String tramEligibleTravelcardZones
    ) {
        return AdminFormValues.submittedBuilder()
                .value("hopperWindowSeconds", hopperWindowSeconds)
                .value("tramEligibleTravelcardZones", tramEligibleTravelcardZones)
                .build();
    }

    private static AdminFormValues mjtPolicyFormValues(
            String profile, String baseChunkSeconds, String weekdayDaytimeBaseExtraSeconds,
            String weekdayEveningSaturdayMultiplier, String sundayPublicHolidayMultiplier,
            String roundUpToSeconds, String dualZonedStationExtraChunks,
            boolean useHighestReasonableRouteChunkCount, boolean zonesOneToNineUseZonalChunks,
            String beyondZoneNineStrategy, String minimumAllowanceSeconds
    ) {
        return AdminFormValues.submittedBuilder()
                .value("profile", profile)
                .value("baseChunkSeconds", baseChunkSeconds)
                .value("weekdayDaytimeBaseExtraSeconds", weekdayDaytimeBaseExtraSeconds)
                .value("weekdayEveningSaturdayMultiplier", weekdayEveningSaturdayMultiplier)
                .value("sundayPublicHolidayMultiplier", sundayPublicHolidayMultiplier)
                .value("roundUpToSeconds", roundUpToSeconds)
                .value("dualZonedStationExtraChunks", dualZonedStationExtraChunks)
                .checked("useHighestReasonableRouteChunkCount", useHighestReasonableRouteChunkCount)
                .checked("zonesOneToNineUseZonalChunks", zonesOneToNineUseZonalChunks)
                .value("beyondZoneNineStrategy", beyondZoneNineStrategy)
                .value("minimumAllowanceSeconds", minimumAllowanceSeconds)
                .build();
    }

    private static AdminFormValues mjtPolicyFormValues(AdminFareDataDraftMjtPolicy policy) {
        return mjtPolicyFormValues(
                policy.profile(), policy.baseChunkSecondsText(), policy.weekdayDaytimeBaseExtraSecondsText(),
                policy.weekdayEveningSaturdayMultiplierText(), policy.sundayPublicHolidayMultiplierText(),
                policy.roundUpToSecondsText(), policy.dualZonedStationExtraChunksText(),
                policy.useHighestReasonableRouteChunkCount(), policy.zonesOneToNineUseZonalChunks(),
                policy.beyondZoneNineStrategy(), policy.minimumAllowanceSecondsText()
        );
    }

    private static AdminFormValues routeGenerationPolicyFormValues(
            String defaultPathStrategy,
            String alternativePathStrategy,
            String reasonablenessStrategy,
            String maxAlternatives,
            String maxWeightRatioToDefault,
            String maxAdditionalTransfers,
            String maxOsiLinks,
            boolean requireObservableEvidenceForAlternativeFare,
            boolean collapseEquivalentFareCandidates
    ) {
        return AdminFormValues.submittedBuilder()
                .value("defaultPathStrategy", defaultPathStrategy)
                .value("alternativePathStrategy", alternativePathStrategy)
                .value("reasonablenessStrategy", reasonablenessStrategy)
                .value("maxAlternatives", maxAlternatives)
                .value("maxWeightRatioToDefault", maxWeightRatioToDefault)
                .value("maxAdditionalTransfers", maxAdditionalTransfers)
                .value("maxOsiLinks", maxOsiLinks)
                .checked("requireObservableEvidenceForAlternativeFare", requireObservableEvidenceForAlternativeFare)
                .checked("collapseEquivalentFareCandidates", collapseEquivalentFareCandidates)
                .build();
    }

    private static AdminFormValues publicHolidayFormValues(String date) {
        return AdminFormValues.submittedBuilder()
                .value("date", date)
                .build();
    }

    private static AdminFormValues capLevelFormValues(
            String originalRowKey,
            String capIdentityId,
            String zones,
            String discount,
            String amountPence
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originalRowKey", originalRowKey)
                .value("capIdentityId", capIdentityId)
                .value("zones", zones)
                .value("discount", discount)
                .value("amountPence", amountPence)
                .build();
    }

    private static AdminFormValues capLevelFormValues(AdminFareDataDraftCapLevel level) {
        return capLevelFormValues(
                level.rowKey(), level.capIdentityId(), level.zonesText(), level.discount(), level.amountPenceText()
        );
    }

    private static AdminFormValues networkNodeFormValues(
            String originalNodeId,
            String nodeId,
            String stationId,
            String kind,
            boolean inService
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originalNodeId", originalNodeId)
                .value("nodeId", nodeId)
                .value("stationId", stationId)
                .value("kind", kind)
                .checked("inService", inService)
                .build();
    }

    private static AdminFormValues networkNodeFormValues(AdminFareDataDraftNetworkNode node) {
        return networkNodeFormValues(
                node.nodeId(), node.nodeId(), node.stationId(), node.kind(), node.inService()
        );
    }

    private static AdminFormValues osiLinkFormValues(
            String originalOsiId,
            String osiId,
            String fromStationId,
            String toStationId,
            String fromDeviceIds,
            String toDeviceIds,
            boolean directional,
            String windowSeconds,
            String weight,
            boolean routeDemonstrationEligible,
            String demonstratesStationIds,
            boolean inService
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originalOsiId", originalOsiId)
                .value("osiId", osiId)
                .value("fromStationId", fromStationId)
                .value("toStationId", toStationId)
                .value("fromDeviceIds", fromDeviceIds)
                .value("toDeviceIds", toDeviceIds)
                .checked("directional", directional)
                .value("windowSeconds", windowSeconds)
                .value("weight", weight)
                .checked("routeDemonstrationEligible", routeDemonstrationEligible)
                .value("demonstratesStationIds", demonstratesStationIds)
                .checked("inService", inService)
                .build();
    }

    private static AdminFormValues osiLinkFormValues(AdminFareDataDraftOsiLink link) {
        return osiLinkFormValues(
                link.osiId(), link.osiId(), link.fromStationId(), link.toStationId(),
                String.join("\n", link.fromDeviceIds()), String.join("\n", link.toDeviceIds()), link.directional(),
                link.windowSecondsText(), link.weightText(), link.routeDemonstrationEligible(),
                link.demonstratesStationsText(), link.inService()
        );
    }

    private static AdminFormValues mjtOverrideFormValues(
            String originStationId, String destinationStationId, String timeCategory,
            String durationSeconds, String reason
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originStationId", originStationId)
                .value("destinationStationId", destinationStationId)
                .value("timeCategory", timeCategory)
                .value("durationSeconds", durationSeconds)
                .value("reason", reason)
                .build();
    }

    private static AdminFormValues mjtOverrideFormValues(AdminFareDataDraftMjtOverride override) {
        return mjtOverrideFormValues(
                override.originStationId(), override.destinationStationId(), override.timeCategory().name(),
                override.durationSecondsText(), override.reason());
    }

    private static AdminFormValues mjtExtraChunksFormValues(
            String originStationId, String destinationStationId, String chunks, String reason
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originStationId", originStationId)
                .value("destinationStationId", destinationStationId)
                .value("chunks", chunks)
                .value("reason", reason)
                .build();
    }

    private static AdminFormValues mjtExtraChunksFormValues(AdminFareDataDraftMjtExtraChunks rule) {
        return mjtExtraChunksFormValues(
                rule.originStationId(), rule.destinationStationId(), rule.chunksText(), rule.reason());
    }

    private static AdminFormValues stationChargeFormValues(
            String rowKey,
            String stationId,
            String discount,
            String peakStatus,
            String chargePence,
            String thresholdPence
    ) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", rowKey)
                .value("stationId", stationId)
                .value("discount", discount)
                .value("peakStatus", peakStatus)
                .value("chargePence", chargePence)
                .value("thresholdPence", thresholdPence)
                .build();
    }

    private static AdminFormValues stationChargeFormValues(AdminFareDataDraftStationCharge charge) {
        return stationChargeFormValues(
                charge.rowKey(),
                charge.stationId(),
                charge.discount(),
                charge.peakStatus().name(),
                charge.chargePenceText(),
                charge.thresholdPenceText()
        );
    }

    private static AdminFormValues routePricingFormValues(
            String rowKey,
            String candidateId,
            String discount,
            String peakStatus,
            String pricingType,
            String fareScaleId,
            String zones,
            String amountPence,
            String fareSource
    ) {
        return AdminFormValues.submittedBuilder()
                .value("rowKey", rowKey)
                .value("candidateId", candidateId)
                .value("discount", discount)
                .value("peakStatus", peakStatus)
                .value("pricingType", pricingType)
                .value("fareScaleId", fareScaleId)
                .value("zones", zones)
                .value("amountPence", amountPence)
                .value("fareSource", fareSource)
                .build();
    }

    private static AdminFormValues routePricingFormValues(AdminFareDataDraftRoutePricing row) {
        return routePricingFormValues(
                row.rowKey(),
                row.candidateId(),
                row.discount(),
                row.peakStatus().name(),
                row.pricingType(),
                row.fareScaleId(),
                row.zonesText(),
                row.amountPenceText(),
                row.fareSource()
        );
    }

    private static AdminFormValues routeCandidateFormValues(
            String originalCandidateId,
            String candidateId,
            String originStationId,
            String destinationStationId,
            String routeId,
            String routingType,
            String description,
            String zones,
            String zoneSequence,
            String lowZone,
            String highZone,
            String fareScaleId,
            String tariffAttributes,
            String pathSignature,
            String enRouteStationIds,
            String source,
            String initialEvidenceStationId,
            String initialEvidenceMethod
    ) {
        return AdminFormValues.submittedBuilder()
                .value("originalCandidateId", originalCandidateId)
                .value("candidateId", candidateId)
                .value("originStationId", originStationId)
                .value("destinationStationId", destinationStationId)
                .value("routeId", routeId)
                .value("routingType", routingType)
                .value("description", description)
                .value("zones", zones)
                .value("zoneSequence", zoneSequence)
                .value("lowZone", lowZone)
                .value("highZone", highZone)
                .value("fareScaleId", fareScaleId)
                .value("tariffAttributes", tariffAttributes)
                .value("pathSignature", pathSignature)
                .value("enRouteStationIds", enRouteStationIds)
                .value("source", source)
                .value("initialEvidenceStationId", initialEvidenceStationId)
                .value("initialEvidenceMethod", initialEvidenceMethod)
                .build();
    }

    private static AdminFormValues routeCandidateFormValues(AdminFareDataDraftRouteCandidate candidate) {
        return routeCandidateFormValues(
                candidate.candidateId(),
                candidate.candidateId(),
                candidate.originStationId(),
                candidate.destinationStationId(),
                candidate.routeId(),
                candidate.routingType(),
                candidate.description(),
                candidate.zonesText(),
                candidate.zoneSequenceText(),
                candidate.lowZoneText(),
                candidate.highZoneText(),
                candidate.fareScaleId(),
                candidate.tariffAttributesText(),
                candidate.pathSignature(),
                candidate.enRouteStationIdsText(),
                candidate.source(),
                "",
                ""
        );
    }

    private static AdminFormValues routeEvidenceGroupFormValues(
            String groupIndex,
            String groupId,
            String stationId,
            boolean osi,
            boolean continuationEntryAsOsi,
            boolean pinkReader,
            boolean pinkCountsForHigherFare
    ) {
        return AdminFormValues.submittedBuilder()
                .value("groupIndex", groupIndex)
                .value("groupId", groupId)
                .value("evidenceStationId", stationId)
                .checked("groupOsi", osi)
                .checked("groupContinuationEntryAsOsi", continuationEntryAsOsi)
                .checked("groupPinkReader", pinkReader)
                .checked("groupPinkCountsForHigherFare", pinkCountsForHigherFare)
                .build();
    }

    private static AdminFormValues routeEvidenceRequirementFormValues(
            String groupIndex,
            String originalGroupIndex,
            String originalRequirementIndex,
            String stationId,
            boolean osi,
            boolean continuationEntryAsOsi,
            boolean pinkReader,
            boolean requiredEvidence,
            boolean pinkCountsForHigherFare
    ) {
        return AdminFormValues.submittedBuilder()
                .value("requirementGroupIndex", groupIndex)
                .value("originalRequirementGroupIndex", originalGroupIndex)
                .value("originalRequirementIndex", originalRequirementIndex)
                .value("stationId", stationId)
                .checked("osi", osi)
                .checked("continuationEntryAsOsi", continuationEntryAsOsi)
                .checked("pinkReader", pinkReader)
                .checked("requiredEvidence", requiredEvidence)
                .checked("pinkCountsForHigherFare", pinkCountsForHigherFare)
                .build();
    }

    private static AdminFormValues routeEvidenceRequirementFormValues(
            int groupIndex,
            AdminFareDataDraftRouteEvidenceRequirement requirement
    ) {
        return routeEvidenceRequirementFormValues(
                String.valueOf(groupIndex),
                String.valueOf(groupIndex),
                String.valueOf(requirement.requirementIndex()),
                requirement.stationId(),
                requirement.methods().contains("OSI"),
                requirement.methods().contains("CONTINUATION_ENTRY_AS_OSI"),
                requirement.methods().contains("PINK_READER"),
                requirement.required(),
                requirement.pinkCountsForHigherFare()
        );
    }

    private static String fareTableRowKey(JsonObject entry) {
        return fareTableRowKey(
                parseJsonZoneSet(entry.getAsJsonArray("zones")),
                new FareScaleId(stringField(entry, "fareScale", "")),
                new DiscountEntitlement(stringField(entry, "discount", "")),
                parsePeakStatus(stringField(entry, "peakStatus", ""))
        );
    }

    private static String fareTableRowKey(
            ZoneSet zones,
            FareScaleId fareScale,
            DiscountEntitlement discount,
            PeakStatus peakStatus
    ) {
        // Preserve existing unambiguous edit links. Never let a stale ambiguous key select either row.
        String canonical = fareScale.value().contains("|") || discount.value().contains("|")
                ? ":" + zoneKey(zones) + ":" + fareScale.value().length() + ":" + fareScale.value()
                        + discount.value().length() + ":" + discount.value() + peakStatus.name()
                : zoneKey(zones) + "|" + fareScale.value() + "|" + discount.value() + "|" + peakStatus.name();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String capLevelRowKey(JsonObject level) {
        return capLevelRowKey(
                stringField(level, "capIdentity", ""),
                parseJsonOptionalZoneSet(level.getAsJsonArray("zones")),
                stringField(level, "discount", "")
        );
    }

    private static String capLevelRowKey(String capIdentityId, ZoneSet zones, String discount) {
        String canonical = capIdentityId.length() + ":" + capIdentityId
                + zoneKey(zones).length() + ":" + zoneKey(zones)
                + discount.length() + ":" + discount;
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String stationPairFareRowKey(JsonObject row) {
        return stationPairFareRowKey(
                stringField(row, "origin", ""),
                stringField(row, "destination", ""),
                stringField(row, "discount", ""),
                parsePeakStatus(stringField(row, "peakStatus", ""))
        );
    }

    private static String stationPairFareRowKey(
            String origin,
            String destination,
            String discount,
            PeakStatus peakStatus
    ) {
        String canonical = origin.length() + ":" + origin
                + destination.length() + ":" + destination
                + discount.length() + ":" + discount
                + peakStatus.name();
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String busTramFareRowKey(JsonObject row) {
        return busTramFareRowKey(
                TransportMode.valueOf(stringField(row, "mode", "")),
                stringField(row, "discount", "")
        );
    }

    private static String busTramFareRowKey(TransportMode mode, String discount) {
        String canonical = mode.name() + "|" + discount.length() + ":" + discount;
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String stationChargeRowKey(JsonObject row) {
        return stationChargeRowKey(
                stringField(row, "station", ""),
                stringField(row, "discount", ""),
                parsePeakStatus(stringField(row, "peakStatus", ""))
        );
    }

    private static String stationChargeRowKey(String station, String discount, PeakStatus peakStatus) {
        String canonical = station.length() + ":" + station
                + discount.length() + ":" + discount
                + peakStatus.name();
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String routePricingRowKey(JsonObject row) {
        return routePricingRowKey(
                stringField(row, "candidateId", ""),
                stringField(row, "discount", ""),
                parsePeakStatus(stringField(row, "peakStatus", ""))
        );
    }

    private static String routePricingRowKey(String candidateId, String discount, PeakStatus peakStatus) {
        String canonical = candidateId.length() + ":" + candidateId
                + discount.length() + ":" + discount
                + peakStatus.name();
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String mjtOverrideRowKey(JsonObject row) {
        return mjtOverrideRowKey(
                stringField(row, "origin", ""), stringField(row, "destination", ""),
                TimeCategory.valueOf(stringField(row, "timeCategory", "")));
    }

    private static String mjtOverrideRowKey(String origin, String destination, TimeCategory category) {
        String canonical = origin.length() + ":" + origin + destination.length() + ":" + destination + category.name();
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String mjtExtraChunksRowKey(JsonObject row) {
        return mjtExtraChunksRowKey(stringField(row, "origin", ""), stringField(row, "destination", ""));
    }

    private static String mjtExtraChunksRowKey(String origin, String destination) {
        String canonical = origin.length() + ":" + origin + destination.length() + ":" + destination;
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(canonical.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String zoneKey(ZoneSet zones) {
        return zones.numbers().stream()
                .map(String::valueOf)
                .reduce((left, right) -> left + "-" + right)
                .orElse("");
    }

    private static String stringField(JsonObject object, String field, String fallback) {
        if (object.has(field) && !object.get(field).isJsonNull() && !object.get(field).getAsString().isBlank()) {
            return object.get(field).getAsString();
        }
        return fallback;
    }

    private static boolean booleanField(JsonObject object, String field, boolean fallback) {
        if (object.has(field) && !object.get(field).isJsonNull()) {
            return object.get(field).getAsBoolean();
        }
        return fallback;
    }

    private static long longField(JsonObject object, String field, long fallback) {
        return object.has(field) && !object.get(field).isJsonNull() ? object.get(field).getAsLong() : fallback;
    }

    private static int integerField(JsonObject object, String field, int fallback) {
        return object.has(field) && !object.get(field).isJsonNull() ? object.get(field).getAsInt() : fallback;
    }

    private static double doubleField(JsonObject object, String field, double fallback) {
        return object.has(field) && !object.get(field).isJsonNull() ? object.get(field).getAsDouble() : fallback;
    }
    private static Optional<Integer> optionalIntegerField(JsonObject object, String field) {
        if (object.has(field) && !object.get(field).isJsonNull()) {
            return Optional.of(object.get(field).getAsInt());
        }
        return Optional.empty();
    }

    private static int arrayFieldSize(JsonObject object, String field) {
        if (object.has(field) && object.get(field).isJsonArray()) {
            return object.getAsJsonArray(field).size();
        }
        return 0;
    }

    private static int evidenceRequirementGroupCount(JsonObject candidate) {
        if (candidate.has("evidenceRequirementGroups") && candidate.get("evidenceRequirementGroups").isJsonArray()) {
            return candidate.getAsJsonArray("evidenceRequirementGroups").size();
        }
        return arrayFieldSize(candidate, "evidenceRequirements");
    }

    private static int objectFieldSize(JsonObject object, String field) {
        if (object.has(field) && object.get(field).isJsonObject()) {
            return object.getAsJsonObject(field).size();
        }
        return 0;
    }

    private static void requireFormValue(
            String normalisedValue,
            String field,
            String message,
            String submittedValue,
            List<AdminValidationMessage> messages
    ) {
        if (normalisedValue.isBlank()) {
            messages.add(AdminValidationMessage.error(field, message, submittedValue));
        }
    }

    private static String identifier(String value) {
        return value == null ? "" : value;
    }

    private static String requiredText(String value, String name) {
        return required(value, name).trim();
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }

    private static String normalised(String value) {
        return value == null ? "" : value.trim();
    }
}
