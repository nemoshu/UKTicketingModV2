package uk.co.nemoshu.uk_ticketing_mod.core.fares;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FareScaleId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TransportMode;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.JsonCodec;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FareDataJsonCodec implements JsonCodec<FareDataSnapshot> {
    private static final Set<String> ADMIN_SUBMISSION_TOP_LEVEL_FIELDS = Set.of(
            "schemaVersion",
            "snapshotId",
            "validFrom",
            "fareScales",
            "stations",
            "stationGroups",
            "transportNetwork",
            "fareScaleRules",
            "fareTable",
            "stationPairFares",
            "routeDescriptions",
            "fareRouteCandidates",
            "routePricing",
            "alternativeFares",
            "entryCharges",
            "noEntryExitCharges",
            "maximumJourneyTimePolicy",
            "maximumJourneyTimeOverrides",
            "capIdentities",
            "capLevels",
            "busTramFares",
            "hopperWindowSeconds",
            "tramEligibleTravelcardZones",
            "publicHolidays"
    );

    public FareDataSnapshot load(Path path) {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return decode(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (IOException exception) {
            throw new SnapshotValidationException("failed to read fare snapshot " + path, exception);
        } catch (RuntimeException exception) {
            if (exception instanceof SnapshotValidationException validationException) {
                throw validationException;
            }
            throw new SnapshotValidationException("malformed fare snapshot " + path, exception);
        }
    }

    public List<String> strictAdminSubmissionDefects(JsonObject value) {
        if (value == null) {
            return List.of("fare data snapshot must be a JSON object");
        }
        List<String> defects = new ArrayList<>();
        for (String field : value.keySet()) {
            if (field.equals("travelcardProducts")) {
                defects.add("fare data snapshot field travelcardProducts is no longer accepted; Travelcard products belong in the administrator configuration section");
            } else if (!ADMIN_SUBMISSION_TOP_LEVEL_FIELDS.contains(field)) {
                defects.add("unknown fare data snapshot field: " + field);
            }
        }
        return List.copyOf(defects);
    }

    public FareDataSnapshot decodeStrictAdminSubmission(JsonObject value) {
        List<String> defects = strictAdminSubmissionDefects(value);
        if (!defects.isEmpty()) {
            throw new SnapshotValidationException(String.join("; ", defects));
        }
        return decode(value);
    }

    @Override
    public JsonObject encode(FareDataSnapshot value) {
        JsonObject object = new JsonObject();
        object.addProperty("schemaVersion", value.schemaVersion());
        object.addProperty("snapshotId", value.snapshotId());
        object.addProperty("validFrom", value.validFrom().toString());
        JsonArray fareScales = new JsonArray();
        for (FareScaleDefinition fareScale : value.fareScales()) {
            JsonObject row = new JsonObject();
            row.addProperty("id", fareScale.id().value());
            row.addProperty("name", fareScale.name());
            row.addProperty("family", fareScale.family());
            fareScales.add(row);
        }
        object.add("fareScales", fareScales);
        JsonArray stations = new JsonArray();
        for (Station station : value.stations()) {
            JsonObject row = new JsonObject();
            row.addProperty("id", station.stationId().value());
            row.addProperty("name", station.name());
            row.addProperty("pomShortName", station.pomShortName());
            row.add("zones", zoneArray(station.zones()));
            stations.add(row);
        }
        object.add("stations", stations);
        return object;
    }

    @Override
    public FareDataSnapshot decode(JsonObject value) {
        int schemaVersion = requiredInt(value, "schemaVersion");
        String snapshotId = requiredString(value, "snapshotId");
        LocalDate validFrom = LocalDate.parse(requiredString(value, "validFrom"));

        List<FareScaleDefinition> fareScales = array(value, "fareScales").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeFareScale)
                .toList();
        List<Station> stations = array(value, "stations").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeStation)
                .toList();
        List<StationGroup> stationGroups = array(value, "stationGroups").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeStationGroup)
                .toList();
        TransportNetwork transportNetwork = decodeTransportNetwork(optionalObject(value, "transportNetwork"));
        List<FareScaleRule> fareScaleRules = array(value, "fareScaleRules").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeFareScaleRule)
                .toList();
        List<FareTableEntry> fareTable = array(value, "fareTable").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeFareTableEntry)
                .toList();
        List<StationPairFare> stationPairFares = array(value, "stationPairFares").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeStationPairFare)
                .toList();
        List<RouteDescription> routeDescriptions = array(value, "routeDescriptions").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeRouteDescription)
                .toList();
        List<FareRouteCandidate> fareRouteCandidates = array(value, "fareRouteCandidates").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeFareRouteCandidate)
                .toList();
        List<RoutePricing> routePricing = array(value, "routePricing").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeRoutePricing)
                .toList();
        List<AlternativeFare> alternativeFares = array(value, "alternativeFares").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeAlternativeFare)
                .toList();
        List<EntryCharge> entryCharges = array(value, "entryCharges").stream()
                .map(JsonObject.class::cast)
                .map(object -> new EntryCharge(
                        station(requiredString(object, "station")),
                        discount(requiredString(object, "discount")),
                        peak(requiredString(object, "peakStatus")),
                        money(requiredChargePence(object)),
                        money(requiredThresholdPence(object))
                ))
                .toList();
        List<NoEntryExitCharge> noEntryExitCharges = array(value, "noEntryExitCharges").stream()
                .map(JsonObject.class::cast)
                .map(object -> new NoEntryExitCharge(
                        station(requiredString(object, "station")),
                        discount(requiredString(object, "discount")),
                        peak(requiredString(object, "peakStatus")),
                        money(requiredChargePence(object)),
                        money(requiredThresholdPence(object))
                ))
                .toList();
        MaximumJourneyTimePolicy maximumJourneyTimePolicy = decodeMaximumJourneyTimePolicy(optionalObject(value, "maximumJourneyTimePolicy"));
        List<MaximumJourneyTimeOverride> maximumJourneyTimeOverrides = array(value, "maximumJourneyTimeOverrides").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeMaximumJourneyTimeOverride)
                .toList();
        List<CapIdentityDefinition> capIdentities = array(value, "capIdentities").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeCapIdentityDefinition)
                .toList();
        List<CapLevelEntry> capLevels = array(value, "capLevels").stream()
                .map(JsonObject.class::cast)
                .map(object -> new CapLevelEntry(
                        new CapIdentity(requiredString(object, "capIdentity")),
                        zoneSet(object.getAsJsonArray("zones"), true),
                        discount(requiredString(object, "discount")),
                        money(requiredLong(object, "amountPence"))
                ))
                .toList();
        List<BusTramFareEntry> busTramFares = array(value, "busTramFares").stream()
                .map(JsonObject.class::cast)
                .map(object -> new BusTramFareEntry(
                        enumValue(TransportMode.class, requiredString(object, "mode"), "mode"),
                        discount(requiredString(object, "discount")),
                        money(requiredLong(object, "amountPence"))
                ))
                .toList();
        long hopperWindowSeconds = optionalLong(value, "hopperWindowSeconds", 0);
        List<TravelcardProduct> travelcardProducts = array(value, "travelcardProducts").stream()
                .map(JsonObject.class::cast)
                .map(object -> new TravelcardProduct(
                        requiredString(object, "id"),
                        zoneSet(object.getAsJsonArray("zones"), false),
                        requiredInt(object, "validityDays"),
                        optionalBoolean(object, "available", true)
                ))
                .toList();
        ZoneSet tramEligibleTravelcardZones = value.has("tramEligibleTravelcardZones")
                ? zoneSet(value.getAsJsonArray("tramEligibleTravelcardZones"), true)
                : ZoneSet.empty();
        Set<LocalDate> publicHolidays = new HashSet<>();
        for (String date : strings(value.getAsJsonArray("publicHolidays"))) {
            publicHolidays.add(LocalDate.parse(date));
        }

        return new FareDataSnapshot(
                schemaVersion,
                snapshotId,
                validFrom,
                fareScales,
                stations,
                stationGroups,
                transportNetwork,
                fareScaleRules,
                fareTable,
                stationPairFares,
                routeDescriptions,
                fareRouteCandidates,
                routePricing,
                alternativeFares,
                entryCharges,
                noEntryExitCharges,
                maximumJourneyTimePolicy,
                maximumJourneyTimeOverrides,
                capIdentities,
                capLevels,
                busTramFares,
                hopperWindowSeconds,
                travelcardProducts,
                tramEligibleTravelcardZones,
                publicHolidays,
                null
        );
    }

    private FareScaleDefinition decodeFareScale(JsonObject object) {
        return new FareScaleDefinition(
                new FareScaleId(requiredString(object, "id")),
                requiredString(object, "name"),
                requiredString(object, "family")
        );
    }

    private Station decodeStation(JsonObject object) {
        if (object.has("pomShortName") && !object.get("pomShortName").isJsonNull()
                && (!object.get("pomShortName").isJsonPrimitive()
                || !object.getAsJsonPrimitive("pomShortName").isString())) {
            throw new SnapshotValidationException("pomShortName must be a string");
        }
        String shortName;
        try {
            shortName = Station.checkedPomShortName(optionalString(object, "pomShortName", ""));
        } catch (IllegalArgumentException exception) {
            throw new SnapshotValidationException("station " + requiredString(object, "id") + ": " + exception.getMessage(), exception);
        }
        return new Station(station(requiredString(object, "id")), requiredString(object, "name"),
                zoneSet(object.getAsJsonArray("zones"), false), shortName);
    }

    private StationGroup decodeStationGroup(JsonObject object) {
        return new StationGroup(
                new StationGroupId(requiredString(object, "id")),
                requiredString(object, "purpose"),
                stationSet(object.getAsJsonArray("stations"))
        );
    }

    private TransportNetwork decodeTransportNetwork(JsonObject object) {
        if (object == null) {
            return TransportNetwork.EMPTY;
        }
        return new TransportNetwork(
                array(object, "nodes").stream().map(JsonObject.class::cast).map(this::decodeNetworkNode).toList(),
                array(object, "serviceEdges").stream().map(JsonObject.class::cast).map(this::decodeServiceEdge).toList(),
                array(object, "transferEdges").stream().map(JsonObject.class::cast).map(this::decodeTransferEdge).toList(),
                array(object, "osiLinks").stream().map(JsonObject.class::cast).map(this::decodeOsiLink).toList(),
                array(object, "pinkReaders").stream().map(JsonObject.class::cast).map(this::decodePinkReader).toList(),
                decodeRouteGenerationPolicy(optionalObject(object, "routeGenerationPolicy"))
        );
    }

    private NetworkNode decodeNetworkNode(JsonObject object) {
        return new NetworkNode(
                new NetworkNodeId(requiredString(object, "id")),
                station(requiredString(object, "station")),
                requiredString(object, "kind"),
                optionalBoolean(object, "inService", true)
        );
    }

    private ServiceEdge decodeServiceEdge(JsonObject object) {
        return new ServiceEdge(
                requiredString(object, "id"),
                new NetworkNodeId(requiredString(object, "fromNode")),
                new NetworkNodeId(requiredString(object, "toNode")),
                optionalBoolean(object, "directional", false),
                optionalString(object, "serviceGroup", ""),
                zoneSet(object.getAsJsonArray("zonesTraversed"), false),
                zones(object.getAsJsonArray("zoneSequence")),
                requiredInt(object, "weight"),
                Set.copyOf(strings(object.getAsJsonArray("tariffAttributes"))),
                optionalBoolean(object, "inService", true)
        );
    }

    private TransferEdge decodeTransferEdge(JsonObject object) {
        return new TransferEdge(
                requiredString(object, "id"),
                optionalString(object, "interchangeName", ""),
                new NetworkNodeId(requiredString(object, "fromNode")),
                new NetworkNodeId(requiredString(object, "toNode")),
                optionalBoolean(object, "directional", false),
                optionalBoolean(object, "requiresTap", false),
                requiredInt(object, "weight"),
                optionalBoolean(object, "inService", true)
        );
    }

    private OsiLink decodeOsiLink(JsonObject object) {
        return new OsiLink(
                requiredString(object, "id"),
                station(requiredString(object, "fromStation")),
                station(requiredString(object, "toStation")),
                optionalBoolean(object, "directional", false),
                requiredLong(object, "windowSeconds"),
                requiredInt(object, "weight"),
                optionalBoolean(object, "routeDemonstrationEligible", false),
                stationSet(object.getAsJsonArray("demonstratesStations")),
                optionalBoolean(object, "inService", true),
                deviceSet(object.getAsJsonArray("fromDeviceIds")),
                deviceSet(object.getAsJsonArray("toDeviceIds"))
        );
    }

    private PinkReaderLocation decodePinkReader(JsonObject object) {
        return new PinkReaderLocation(
                requiredString(object, "id"),
                station(requiredString(object, "station")),
                station(requiredString(object, "demonstratesStation")),
                Set.copyOf(strings(object.getAsJsonArray("onTransferEdges"))),
                optionalBoolean(object, "inService", true)
        );
    }

    private RouteGenerationPolicy decodeRouteGenerationPolicy(JsonObject object) {
        if (object == null) {
            return RouteGenerationPolicy.defaultPolicy();
        }
        return new RouteGenerationPolicy(
                optionalString(object, "defaultPathStrategy", "LOWEST_WEIGHT"),
                optionalString(object, "alternativePathStrategy", "BOUNDED_K_SHORTEST"),
                optionalString(object, "reasonablenessStrategy", "CONFIGURED_BOUNDS"),
                optionalInt(object, "maxAlternatives", 8),
                optionalDouble(object, "maxWeightRatioToDefault", 1.75),
                optionalInt(object, "maxAdditionalTransfers", 3),
                optionalInt(object, "maxOsiLinks", 2),
                optionalBoolean(object, "requireObservableEvidenceForAlternativeFare", true),
                optionalBoolean(object, "collapseEquivalentFareCandidates", true)
        );
    }

    private FareScaleRule decodeFareScaleRule(JsonObject object) {
        return new FareScaleRule(
                requiredString(object, "id"),
                new FareScaleId(requiredString(object, "fareScale")),
                requiredInt(object, "priority"),
                Set.copyOf(strings(object.getAsJsonArray("requiredAnyAttributes"))),
                Set.copyOf(strings(object.getAsJsonArray("requiredAllAttributes"))),
                Set.copyOf(strings(object.getAsJsonArray("permittedAttributes")))
        );
    }

    private FareTableEntry decodeFareTableEntry(JsonObject object) {
        return new FareTableEntry(
                zoneSet(object.getAsJsonArray("zones"), false),
                new FareScaleId(requiredString(object, "fareScale")),
                discount(requiredString(object, "discount")),
                peak(requiredString(object, "peakStatus")),
                money(requiredLong(object, "amountPence"))
        );
    }

    private StationPairFare decodeStationPairFare(JsonObject object) {
        return new StationPairFare(
                optionalString(object, "id", ""),
                station(requiredString(object, "origin")),
                station(requiredString(object, "destination")),
                discount(requiredString(object, "discount")),
                peak(requiredString(object, "peakStatus")),
                money(requiredLong(object, "amountPence"))
        );
    }

    private RouteDescription decodeRouteDescription(JsonObject object) {
        return new RouteDescription(
                new RouteId(requiredString(object, "routeId")),
                optionalString(object, "operatorCode", ""),
                optionalString(object, "description", ""),
                optionalBoolean(object, "defaultRoute", false),
                optionalInteger(object, "displayPriority")
        );
    }

    private FareRouteCandidate decodeFareRouteCandidate(JsonObject object) {
        return new FareRouteCandidate(
                requiredString(object, "id"),
                station(requiredString(object, "origin")),
                station(requiredString(object, "destination")),
                new RouteId(requiredString(object, "routeId")),
                enumValue(RoutingType.class, requiredString(object, "routingType"), "routingType"),
                optionalString(object, "description", ""),
                zoneSet(object.getAsJsonArray("zones"), false),
                zones(object.getAsJsonArray("zoneSequence")),
                optionalInteger(object, "lowZone"),
                optionalInteger(object, "highZone"),
                optionalFareScale(object, "fareScale"),
                Set.copyOf(strings(object.getAsJsonArray("tariffAttributes"))),
                optionalString(object, "pathSignature", ""),
                stationSet(object.getAsJsonArray("enRouteStations")),
                decodeRouteEvidenceRequirementGroups(object),
                decodeMjtOverridesByTimeCategory(optionalObject(object, "mjtOverrideSecondsByTimeCategory")),
                object.has("source") && !object.get("source").isJsonNull()
                        ? enumValue(RouteCatalogueSource.class, requiredString(object, "source"), "source")
                        : RouteCatalogueSource.OPERATOR_TABLE
        );
    }

    private List<RouteEvidenceRequirementGroup> decodeRouteEvidenceRequirementGroups(JsonObject object) {
        if (object != null && object.has("evidenceRequirementGroups") && !object.get("evidenceRequirementGroups").isJsonNull()) {
            return array(object, "evidenceRequirementGroups").stream()
                    .map(JsonObject.class::cast)
                    .map(this::decodeRouteEvidenceRequirementGroup)
                    .toList();
        }
        List<RouteEvidenceRequirement> legacy = array(object, "evidenceRequirements").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeRouteEvidenceRequirement)
                .filter(RouteEvidenceRequirement::required)
                .toList();
        List<RouteEvidenceRequirementGroup> groups = new ArrayList<>();
        for (int i = 0; i < legacy.size(); i++) {
            groups.add(new RouteEvidenceRequirementGroup("legacy-" + (i + 1), List.of(legacy.get(i))));
        }
        return List.copyOf(groups);
    }

    private RouteEvidenceRequirementGroup decodeRouteEvidenceRequirementGroup(JsonObject object) {
        return new RouteEvidenceRequirementGroup(
                optionalString(object, "id", ""),
                array(object, "requirements").stream()
                        .map(JsonObject.class::cast)
                        .map(this::decodeRouteEvidenceRequirement)
                        .toList()
        );
    }

    private RouteEvidenceRequirement decodeRouteEvidenceRequirement(JsonObject object) {
        Set<RouteEvidenceMethod> methods = new HashSet<>();
        for (String method : strings(object.getAsJsonArray("methods"))) {
            methods.add(enumValue(RouteEvidenceMethod.class, method, "methods"));
        }
        return new RouteEvidenceRequirement(
                station(requiredString(object, "station")),
                methods,
                optionalBoolean(object, "required", true),
                optionalBoolean(object, "pinkCountsForHigherFare", false)
        );
    }

    private RoutePricing decodeRoutePricing(JsonObject object) {
        Money amount = object.has("amountPence") && !object.get("amountPence").isJsonNull()
                ? money(requiredLong(object, "amountPence"))
                : null;
        return new RoutePricing(
                requiredString(object, "candidateId"),
                discount(requiredString(object, "discount")),
                peak(requiredString(object, "peakStatus")),
                enumValue(RoutePricingType.class, requiredString(object, "pricingType"), "pricingType"),
                optionalFareScale(object, "fareScale"),
                object.has("zones") && !object.get("zones").isJsonNull()
                        ? zoneSet(object.getAsJsonArray("zones"), true)
                        : ZoneSet.empty(),
                optionalString(object, "fareTableEntryId", ""),
                amount,
                optionalString(object, "fareSource", "")
        );
    }

    private Map<TimeCategory, Duration> decodeMjtOverridesByTimeCategory(JsonObject object) {
        if (object == null) {
            return Map.of();
        }
        Map<TimeCategory, Duration> result = new LinkedHashMap<>();
        for (Map.Entry<String, com.google.gson.JsonElement> entry : object.entrySet()) {
            TimeCategory timeCategory = enumValue(TimeCategory.class, entry.getKey(), "timeCategory");
            if (result.putIfAbsent(timeCategory, Duration.ofSeconds(entry.getValue().getAsLong())) != null) {
                throw new SnapshotValidationException("duplicate MJT override time category: " + timeCategory);
            }
        }
        return Map.copyOf(result);
    }

    private AlternativeFare decodeAlternativeFare(JsonObject object) {
        return new AlternativeFare(
                requiredString(object, "id"),
                station(requiredString(object, "origin")),
                station(requiredString(object, "destination")),
                stationSet(requiredStationsArray(object)),
                discount(requiredString(object, "discount")),
                peak(requiredString(object, "peakStatus")),
                money(requiredLong(object, "amountPence"))
        );
    }

    private MaximumJourneyTimePolicy decodeMaximumJourneyTimePolicy(JsonObject object) {
        if (object == null) {
            return MaximumJourneyTimePolicy.defaultPolicy();
        }
        List<MaximumJourneyTimeExtraChunks> extraChunks = array(object, "extraChunks").stream()
                .map(JsonObject.class::cast)
                .map(row -> new MaximumJourneyTimeExtraChunks(
                        station(requiredString(row, "origin")),
                        station(requiredString(row, "destination")),
                        requiredInt(row, "chunks"),
                        optionalString(row, "reason", "")
                ))
                .toList();
        return new MaximumJourneyTimePolicy(
                optionalString(object, "profile", "REAL_WORLD_LIKE"),
                optionalLong(object, "baseChunkSeconds", 600),
                optionalLong(object, "weekdayDaytimeBaseExtraSeconds", 3600),
                optionalDouble(object, "weekdayEveningSaturdayMultiplier", 1.1),
                optionalDouble(object, "sundayPublicHolidayMultiplier", 1.2),
                optionalLong(object, "roundUpToSeconds", 300),
                optionalInt(object, "dualZonedStationExtraChunks", 1),
                optionalBoolean(object, "useHighestReasonableRouteChunkCount", true),
                optionalBoolean(object, "zonesOneToNineUseZonalChunks", true),
                optionalString(object, "beyondZoneNineStrategy", "EXPLICIT_OVERRIDE_REQUIRED"),
                optionalLong(object, "minimumAllowanceSeconds", 4200),
                extraChunks
        );
    }

    private MaximumJourneyTimeOverride decodeMaximumJourneyTimeOverride(JsonObject object) {
        return new MaximumJourneyTimeOverride(
                station(requiredString(object, "origin")),
                station(requiredString(object, "destination")),
                enumValue(TimeCategory.class, requiredString(object, "timeCategory"), "timeCategory"),
                Duration.ofSeconds(requiredLong(object, "durationSeconds")),
                optionalString(object, "reason", "")
        );
    }

    private CapIdentityDefinition decodeCapIdentityDefinition(JsonObject object) {
        List<CapApplicabilityRule> applicabilityRules = array(object, "applicabilityRules").stream()
                .map(JsonObject.class::cast)
                .map(this::decodeCapApplicabilityRule)
                .toList();
        List<CapDateOverride> dateOverrides = array(object, "dateOverrides").stream()
                .map(JsonObject.class::cast)
                .map(row -> new CapDateOverride(
                        LocalDate.parse(requiredString(row, "date")),
                        optionalString(row, "reason", ""),
                        array(row, "applicabilityRules").stream().map(JsonObject.class::cast).map(this::decodeCapApplicabilityRule).toList()
                ))
                .toList();
        return new CapIdentityDefinition(
                new CapIdentity(requiredString(object, "id")),
                enumValue(AccountingWindow.class, requiredString(object, "accountingWindow"), "accountingWindow"),
                optionalBoolean(object, "zonal", false),
                applicabilityRules,
                dateOverrides
        );
    }

    private CapApplicabilityRule decodeCapApplicabilityRule(JsonObject object) {
        List<CapJourneyApplicability> eligibleJourneys = array(object, "eligibleJourneys").stream()
                .map(JsonObject.class::cast)
                .map(row -> new CapJourneyApplicability(
                        enumValue(JourneyKind.class, requiredString(row, "kind"), "kind"),
                        enumValue(CapZoneCondition.class, requiredString(row, "capZoneCondition"), "capZoneCondition")
                ))
                .toList();
        return new CapApplicabilityRule(
                requiredString(object, "id"),
                eligibleJourneys,
                Set.copyOf(strings(object.getAsJsonArray("calendarSelectors"))),
                requiredString(object, "startRailwayTime"),
                requiredString(object, "endRailwayTime"),
                Set.copyOf(strings(object.getAsJsonArray("farePeakStatuses"))),
                stationSet(object.getAsJsonArray("originStations")),
                stationGroupSet(object.getAsJsonArray("originStationGroups")),
                optionalString(object, "reason", "")
        );
    }

    private static List<com.google.gson.JsonElement> array(JsonObject object, String name) {
        JsonArray array = object == null ? null : object.getAsJsonArray(name);
        if (array == null) {
            return List.of();
        }
        List<com.google.gson.JsonElement> result = new ArrayList<>();
        array.forEach(result::add);
        return result;
    }

    private static JsonObject optionalObject(JsonObject object, String name) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.getAsJsonObject(name) : null;
    }

    private static String requiredString(JsonObject object, String name) {
        if (object == null || !object.has(name) || object.get(name).isJsonNull() || object.get(name).getAsString().isBlank()) {
            throw new SnapshotValidationException("missing required field: " + name);
        }
        return object.get(name).getAsString();
    }

    private static String optionalString(JsonObject object, String name, String defaultValue) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsString() : defaultValue;
    }

    private static Integer optionalInteger(JsonObject object, String name) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsInt() : null;
    }

    private static JsonArray requiredStationsArray(JsonObject object) {
        if (object != null && object.has("requiredStations") && !object.get("requiredStations").isJsonNull()) {
            return object.getAsJsonArray("requiredStations");
        }
        throw new SnapshotValidationException("missing required field: requiredStations");
    }

    private static int requiredInt(JsonObject object, String name) {
        return (int) requiredLong(object, name);
    }

    private static int optionalInt(JsonObject object, String name, int defaultValue) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsInt() : defaultValue;
    }

    private static long requiredLong(JsonObject object, String name) {
        if (object == null || !object.has(name) || object.get(name).isJsonNull()) {
            throw new SnapshotValidationException("missing required field: " + name);
        }
        return object.get(name).getAsLong();
    }

    private static long requiredChargePence(JsonObject object) {
        if (object != null && object.has("chargePence") && !object.get("chargePence").isJsonNull()) {
            return object.get("chargePence").getAsLong();
        }
        return requiredLong(object, "amountPence");
    }

    private static long requiredThresholdPence(JsonObject object) {
        if (object != null && object.has("thresholdPence") && !object.get("thresholdPence").isJsonNull()) {
            return object.get("thresholdPence").getAsLong();
        }
        if (object != null && object.has("amountPence") && !object.get("amountPence").isJsonNull()) {
            return object.get("amountPence").getAsLong();
        }
        throw new SnapshotValidationException("missing required field: thresholdPence");
    }

    private static long optionalLong(JsonObject object, String name, long defaultValue) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsLong() : defaultValue;
    }

    private static double optionalDouble(JsonObject object, String name, double defaultValue) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsDouble() : defaultValue;
    }

    private static boolean optionalBoolean(JsonObject object, String name, boolean defaultValue) {
        return object != null && object.has(name) && !object.get(name).isJsonNull() ? object.get(name).getAsBoolean() : defaultValue;
    }

    private static StationId station(String value) {
        return new StationId(value);
    }

    private static FareScaleId optionalFareScale(JsonObject object, String name) {
        String value = optionalString(object, name, "");
        return value.isBlank() ? null : new FareScaleId(value);
    }

    private static DiscountEntitlement discount(String value) {
        return new DiscountEntitlement(value);
    }

    private static PeakStatus peak(String value) {
        return enumValue(PeakStatus.class, value, "peakStatus");
    }

    private static Money money(long pence) {
        return Money.ofPence(pence);
    }

    private static <T extends Enum<T>> T enumValue(Class<T> enumClass, String value, String fieldName) {
        try {
            return Enum.valueOf(enumClass, value);
        } catch (IllegalArgumentException exception) {
            throw new SnapshotValidationException(
                    "invalid " + fieldName + " value '" + value + "'; expected one of "
                            + java.util.Arrays.toString(enumClass.getEnumConstants()),
                    exception
            );
        }
    }

    private static ZoneSet zoneSet(JsonArray array, boolean allowEmpty) {
        List<Zone> zones = zones(array);
        if (!allowEmpty && zones.isEmpty()) {
            throw new SnapshotValidationException("zone set must not be empty");
        }
        return ZoneSet.fromZones(zones);
    }

    private static List<Zone> zones(JsonArray array) {
        if (array == null) {
            return List.of();
        }
        List<Zone> result = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            result.add(new Zone(array.get(i).getAsInt()));
        }
        return List.copyOf(result);
    }

    private static Set<DeviceId> deviceSet(JsonArray array) {
        Set<DeviceId> result = new HashSet<>();
        for (String value : strings(array)) {
            result.add(new DeviceId(value));
        }
        return Set.copyOf(result);
    }

    private static Set<StationId> stationSet(JsonArray array) {
        Set<StationId> result = new HashSet<>();
        for (String value : strings(array)) {
            result.add(station(value));
        }
        return Set.copyOf(result);
    }

    private static Set<StationGroupId> stationGroupSet(JsonArray array) {
        Set<StationGroupId> result = new HashSet<>();
        for (String value : strings(array)) {
            result.add(new StationGroupId(value));
        }
        return Set.copyOf(result);
    }

    private static List<String> strings(JsonArray array) {
        if (array == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            result.add(array.get(i).getAsString());
        }
        return List.copyOf(result);
    }

    private static JsonArray zoneArray(ZoneSet zoneSet) {
        JsonArray array = new JsonArray();
        for (Integer number : zoneSet.numbers()) {
            array.add(number);
        }
        return array;
    }
}
