package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SnapshotValidationException;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundle;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

public final class AdminConfigurationBundleCodec {
    private static final int SCHEMA_VERSION = 1;
    private static final Set<String> ROOT_FIELDS = Set.of(
            "schemaVersion",
            "exportedAt",
            "administratorAccounts",
            "fareDataSnapshots",
            "travelcardProducts",
            "concessionClasses",
            "busRoutes",
            "tramStops",
            "validationDevices",
            "gatelineSettings"
    );
    private static final Set<String> ADMIN_ACCOUNT_FIELDS = Set.of(
            "adminId",
            "username",
            "passwordHash",
            "passwordSalt",
            "passwordAlgorithm",
            "passwordIterations",
            "disabled",
            "createdAt"
    );
    private static final Set<String> TRAVELCARD_PRODUCT_FIELDS = Set.of(
            "id",
            "displayName",
            "zoneCoverage",
            "fare",
            "validityDays",
            "available"
    );
    private static final Set<String> BUS_ROUTE_FIELDS = Set.of(
            "routeId",
            "displayName",
            "available"
    );
    private static final Set<String> TRAM_STOP_FIELDS = Set.of(
            "stopId",
            "displayName",
            "available"
    );
    private static final Set<String> CONCESSION_CLASS_FIELDS = Set.of(
            "id",
            "displayName",
            "discountEntitlement",
            "validityDays",
            "available"
    );
    private static final Set<String> VALIDATION_DEVICE_FIELDS = Set.of(
            "configurationNumber",
            "form",
            "mode",
            "stationId",
            "displayLabel",
            "acceptsOyster",
            "busJourneyContext"
    );
    private static final Set<String> BUS_JOURNEY_CONTEXT_FIELDS = Set.of(
            "busId",
            "routeId",
            "driverSessionId",
            "farewiseJourneyId"
    );
    private static final Set<String> GATELINE_SETTINGS_FIELDS = Set.of(
            "inGatelineExitAbsorptionWindowSeconds",
            "linkages"
    );
    private static final Set<String> GATELINE_LINKAGE_FIELDS = Set.of(
            "linkageId",
            "railStationId",
            "tramStopId",
            "enabled"
    );
    private static final Set<String> CREDENTIAL_FIELDS = Set.of(
            "password",
            "currentPassword",
            "newPassword",
            "confirmPassword",
            "passwordHash",
            "passwordSalt",
            "passwordAlgorithm",
            "passwordIterations"
    );
    private static final Set<String> ADMIN_ACCOUNT_CREDENTIAL_FIELDS = Set.of(
            "passwordHash",
            "passwordSalt",
            "passwordAlgorithm",
            "passwordIterations"
    );
    private static final String REDACTED_CREDENTIAL_VALUE = "[redacted]";

    private final Gson gson = TicketingGson.create();
    private final FareDataJsonCodec fareDataJsonCodec = new FareDataJsonCodec();

    public String encode(AdminConfigurationBundle bundle) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        bundle.exportedAt().ifPresent(value -> root.addProperty("exportedAt", value.toString()));
        bundle.administratorAccounts().ifPresent(accounts -> root.add("administratorAccounts", adminAccounts(accounts)));
        bundle.fareDataSnapshots().ifPresent(snapshots -> root.add("fareDataSnapshots", rawObjects(snapshots)));
        bundle.travelcardProducts().ifPresent(products -> root.add("travelcardProducts", gson.toJsonTree(products)));
        bundle.concessionClasses().ifPresent(classes -> root.add("concessionClasses", gson.toJsonTree(classes)));
        bundle.busRoutes().ifPresent(routes -> root.add("busRoutes", gson.toJsonTree(routes)));
        bundle.tramStops().ifPresent(stops -> root.add("tramStops", gson.toJsonTree(stops)));
        bundle.validationDevices().ifPresent(devices -> root.add("validationDevices", gson.toJsonTree(devices)));
        bundle.gatelineSettings().ifPresent(settings -> root.add("gatelineSettings", gatelineSettings(settings)));
        return gson.toJson(root);
    }

    public AdminSubmissionResult<AdminConfigurationBundle> decode(String rawJson) {
        return decode(rawJson, List::of, (bundle, incomplete) -> List.of());
    }

    AdminSubmissionResult<AdminConfigurationBundle> decode(
            String rawJson,
            Supplier<List<ValidationDeviceConfiguration>> retainedDevices,
            BiFunction<AdminConfigurationBundle, Set<String>, List<AdminValidationMessage>> policy
    ) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        AdminFormValues preservedValues = preservedFormValues(rawJson);
        if (rawJson == null || rawJson.isBlank()) {
            messages.add(AdminValidationMessage.error("bundleJson", "Configuration bundle JSON must not be blank."));
            return AdminSubmissionResult.rejected(messages, preservedValues);
        }

        JsonElement element;
        try {
            element = JsonParser.parseString(rawJson);
        } catch (JsonParseException | IllegalStateException exception) {
            messages.add(AdminValidationMessage.error("bundleJson", "Configuration bundle JSON is malformed."));
            return AdminSubmissionResult.rejected(messages, AdminFormValues.submittedBuilder()
                    .value("bundleJson", "")
                    .build());
        }
        if (!element.isJsonObject()) {
            messages.add(AdminValidationMessage.error("bundleJson", "Configuration bundle must be a JSON object."));
            return AdminSubmissionResult.rejected(messages, preservedValues);
        }

        JsonObject root = element.getAsJsonObject();
        addUnknownFieldDefects(root, ROOT_FIELDS, "bundle", messages);
        Integer schemaVersion = schemaVersion(root, "bundle.schemaVersion", messages);
        if (schemaVersion != null && schemaVersion != SCHEMA_VERSION) {
            messages.add(AdminValidationMessage.error("bundle.schemaVersion", "Unsupported configuration bundle schema version."));
        }
        Optional<Instant> exportedAt = decodeExportedAt(root, messages);
        Optional<List<WebAdminAccount>> administratorAccounts = decodeAdminAccounts(root, messages);
        Optional<List<ValidationDeviceConfiguration>> validationDevices = decodeValidationDevices(root, messages);
        Optional<List<JsonObject>> fareDataSnapshots = decodeFareDataSnapshots(
                root, () -> validationDevices.orElseGet(retainedDevices), messages);
        Optional<List<TravelcardProductConfiguration>> travelcardProducts = decodeTravelcardProducts(root, messages);
        Optional<List<ConcessionClassConfiguration>> concessionClasses = decodeConcessionClasses(root, messages);
        Optional<List<BusRouteConfiguration>> busRoutes = decodeBusRoutes(root, messages);
        Optional<List<TramStopConfiguration>> tramStops = decodeTramStops(root, messages);
        Optional<GatelineProcessingSettings> gatelineSettings = decodeGatelineSettings(root, messages);

        AdminConfigurationBundle bundle = new AdminConfigurationBundle(
                exportedAt,
                administratorAccounts,
                fareDataSnapshots,
                travelcardProducts,
                concessionClasses,
                busRoutes,
                tramStops,
                validationDevices,
                gatelineSettings
        );
        // A malformed row may still stand for a referenced item. Only complete lists
        // can establish absence. Independent checks on other sections still apply.
        Set<String> incomplete = new HashSet<>();
        checkCompleteness(root, "administratorAccounts", administratorAccounts, incomplete);
        checkCompleteness(root, "busRoutes", busRoutes, incomplete);
        checkCompleteness(root, "tramStops", tramStops, incomplete);
        messages.addAll(policy.apply(bundle, Set.copyOf(incomplete)));
        return messages.isEmpty() ? AdminSubmissionResult.accepted(bundle)
                : AdminSubmissionResult.rejected(messages, preservedValues);
    }

    private static void checkCompleteness(
            JsonObject root, String section, Optional<? extends List<?>> decoded, Set<String> incomplete
    ) {
        JsonElement source = root.get(section);
        if (source != null && (!source.isJsonArray() || decoded.isEmpty()
                || source.getAsJsonArray().size() != decoded.get().size())) {
            incomplete.add(section);
        }
    }

    public AdminFormValues preservedFormValues(String rawJson) {
        return AdminFormValues.submittedBuilder()
                .value("bundleJson", redactedDocument(rawJson))
                .build();
    }

    private Optional<Instant> decodeExportedAt(JsonObject root, List<AdminValidationMessage> messages) {
        if (!root.has("exportedAt") || root.get("exportedAt").isJsonNull()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Instant.parse(root.get("exportedAt").getAsString()));
        } catch (RuntimeException exception) {
            messages.add(AdminValidationMessage.error("bundle.exportedAt", "Export timestamp must be an ISO-8601 instant."));
            return Optional.empty();
        }
    }

    private Optional<List<WebAdminAccount>> decodeAdminAccounts(JsonObject root, List<AdminValidationMessage> messages) {
        if (!root.has("administratorAccounts")) {
            return Optional.empty();
        }
        JsonElement element = root.get("administratorAccounts");
        if (!element.isJsonArray()) {
            messages.add(AdminValidationMessage.error("administratorAccounts", "administratorAccounts must be an array."));
            return Optional.of(List.of());
        }
        JsonArray array = element.getAsJsonArray();
        List<WebAdminAccount> accounts = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            String path = "administratorAccounts[" + i + "]";
            JsonElement row = array.get(i);
            if (!row.isJsonObject()) {
                messages.add(AdminValidationMessage.error(path, "Section entry must be a JSON object."));
                continue;
            }
            JsonObject object = row.getAsJsonObject();
            addUnknownFieldDefects(object, ADMIN_ACCOUNT_FIELDS, path, messages);
            if (hasRedactedAdminCredentialField(object)) {
                messages.add(AdminValidationMessage.error(
                        path + ".credential",
                        "Credential values in this document were redacted for display; restore them from a fresh export before importing."
                ));
                continue;
            }
            try {
                accounts.add(JsonWebAdminAccountRepository.readAccountJson(object));
            } catch (RuntimeException exception) {
                messages.add(AdminValidationMessage.error(path, "Section entry is malformed: " + concise(exception)));
            }
        }
        validateUnique(accounts, "administratorAccounts", "admin id", account -> account.adminId().toString(), messages);
        validateUnique(accounts, "administratorAccounts", "username", account -> account.username().toLowerCase(Locale.ROOT), messages);
        return Optional.of(List.copyOf(accounts));
    }

    private Optional<List<JsonObject>> decodeFareDataSnapshots(
            JsonObject root, Supplier<List<ValidationDeviceConfiguration>> devices, List<AdminValidationMessage> messages
    ) {
        if (!root.has("fareDataSnapshots")) {
            return Optional.empty();
        }
        JsonElement element = root.get("fareDataSnapshots");
        if (!element.isJsonArray()) {
            messages.add(AdminValidationMessage.error("fareDataSnapshots", "Fare data snapshots must be an array."));
            return Optional.of(List.of());
        }
        JsonArray array = element.getAsJsonArray();
        List<JsonObject> values = new ArrayList<>();
        Set<String> snapshotIds = new HashSet<>();
        Set<String> configurations = new HashSet<>();
        for (var device : devices.get()) {
            configurations.add(device.configurationNumber());
        }
        for (int i = 0; i < array.size(); i++) {
            String path = "fareDataSnapshots[" + i + "]";
            JsonElement row = array.get(i);
            if (!row.isJsonObject()) {
                messages.add(AdminValidationMessage.error(path, "Fare data snapshot must be a JSON object."));
                continue;
            }
            JsonObject object = row.getAsJsonObject();
            AdminRouteIdentifiers.checkSnapshot(object, path, messages);
            Integer version = schemaVersion(object, path + ".schemaVersion", messages);
            for (String defect : fareDataJsonCodec.strictAdminSubmissionDefects(object)) {
                messages.add(AdminValidationMessage.error(path, defect));
            }
            if (version == null) {
                continue;
            }
            try {
                FareDataSnapshot snapshot = fareDataJsonCodec.decodeStrictAdminSubmission(object);
                AdminInterchangePolicy.checkImport(object, i, configurations, messages);
                if (!snapshotIds.add(snapshot.snapshotId())) {
                    messages.add(AdminValidationMessage.error(path + ".snapshotId", "Duplicate fare data snapshot id: " + snapshot.snapshotId()));
                }
                values.add(object.deepCopy().getAsJsonObject());
            } catch (SnapshotValidationException exception) {
                if (fareDataJsonCodec.strictAdminSubmissionDefects(object).isEmpty()) {
                    messages.add(AdminValidationMessage.error(path, exception.getMessage()));
                }
            } catch (RuntimeException exception) {
                messages.add(AdminValidationMessage.error(path, "Fare data snapshot is malformed."));
            }
        }
        return Optional.of(List.copyOf(values));
    }

    private Optional<List<TravelcardProductConfiguration>> decodeTravelcardProducts(
            JsonObject root,
            List<AdminValidationMessage> messages
    ) {
        Optional<List<TravelcardProductConfiguration>> result = decodeArray(
                root,
                "travelcardProducts",
                TRAVELCARD_PRODUCT_FIELDS,
                (object, path, ignored) -> gson.fromJson(object, TravelcardProductConfiguration.class),
                messages
        );
        result.ifPresent(products -> validateUnique(products, "travelcardProducts", "id", TravelcardProductConfiguration::id, messages));
        return result;
    }

    private Optional<List<ConcessionClassConfiguration>> decodeConcessionClasses(
            JsonObject root,
            List<AdminValidationMessage> messages
    ) {
        Optional<List<ConcessionClassConfiguration>> result = decodeArray(
                root,
                "concessionClasses",
                CONCESSION_CLASS_FIELDS,
                (object, path, ignored) -> gson.fromJson(object, ConcessionClassConfiguration.class),
                messages
        );
        result.ifPresent(classes -> {
            validateUnique(classes, "concessionClasses", "id", ConcessionClassConfiguration::id, messages);
            for (int i = 0; i < classes.size(); i++) {
                if (classes.get(i).id().equals(DiscountEntitlement.ADULT.value())) {
                    messages.add(AdminValidationMessage.error(
                            "concessionClasses[" + i + "].id",
                            "The standard adult concession class is implicit and must not be included."
                    ));
                }
            }
        });
        return result;
    }

    private Optional<List<BusRouteConfiguration>> decodeBusRoutes(
            JsonObject root,
            List<AdminValidationMessage> messages
    ) {
        Optional<List<BusRouteConfiguration>> result = decodeArray(
                root,
                "busRoutes",
                BUS_ROUTE_FIELDS,
                (object, path, ignored) -> gson.fromJson(object, BusRouteConfiguration.class),
                messages
        );
        result.ifPresent(routes -> validateUnique(routes, "busRoutes", "route id", BusRouteConfiguration::routeId, messages));
        return result;
    }

    private Optional<List<TramStopConfiguration>> decodeTramStops(
            JsonObject root,
            List<AdminValidationMessage> messages
    ) {
        Optional<List<TramStopConfiguration>> result = decodeArray(
                root,
                "tramStops",
                TRAM_STOP_FIELDS,
                (object, path, ignored) -> gson.fromJson(object, TramStopConfiguration.class),
                messages
        );
        result.ifPresent(stops -> validateUnique(stops, "tramStops", "stop id", TramStopConfiguration::stopId, messages));
        return result;
    }

    private Optional<List<ValidationDeviceConfiguration>> decodeValidationDevices(
            JsonObject root,
            List<AdminValidationMessage> messages
    ) {
        Optional<List<ValidationDeviceConfiguration>> result = decodeArray(
                root,
                "validationDevices",
                VALIDATION_DEVICE_FIELDS,
                (object, path, nestedMessages) -> {
                    if (object.has("busJourneyContext") && object.get("busJourneyContext").isJsonObject()) {
                        addUnknownFieldDefects(object.getAsJsonObject("busJourneyContext"), BUS_JOURNEY_CONTEXT_FIELDS, path + ".busJourneyContext", nestedMessages);
                    }
                    return gson.fromJson(object, ValidationDeviceConfiguration.class);
                },
                messages
        );
        result.ifPresent(devices -> validateUnique(devices, "validationDevices", "configuration number", ValidationDeviceConfiguration::configurationNumber, messages));
        return result;
    }

    private Optional<GatelineProcessingSettings> decodeGatelineSettings(JsonObject root, List<AdminValidationMessage> messages) {
        if (!root.has("gatelineSettings")) {
            return Optional.empty();
        }
        JsonElement element = root.get("gatelineSettings");
        if (!element.isJsonObject()) {
            messages.add(AdminValidationMessage.error("gatelineSettings", "Gateline settings must be a JSON object."));
            return Optional.of(GatelineProcessingSettings.EMPTY);
        }
        JsonObject object = element.getAsJsonObject();
        addUnknownFieldDefects(object, GATELINE_SETTINGS_FIELDS, "gatelineSettings", messages);
        Long seconds = longField(object, "inGatelineExitAbsorptionWindowSeconds", "gatelineSettings.inGatelineExitAbsorptionWindowSeconds", messages);
        List<GatelineLinkage> linkages = new ArrayList<>();
        JsonElement linkagesElement = object.get("linkages");
        if (linkagesElement == null || linkagesElement.isJsonNull()) {
            messages.add(AdminValidationMessage.error("gatelineSettings.linkages", "Gateline settings must include linkages."));
        } else if (!linkagesElement.isJsonArray()) {
            messages.add(AdminValidationMessage.error("gatelineSettings.linkages", "Gateline linkages must be an array."));
        } else {
            JsonArray array = linkagesElement.getAsJsonArray();
            for (int i = 0; i < array.size(); i++) {
                String path = "gatelineSettings.linkages[" + i + "]";
                JsonElement row = array.get(i);
                if (!row.isJsonObject()) {
                    messages.add(AdminValidationMessage.error(path, "Gateline linkage must be a JSON object."));
                    continue;
                }
                JsonObject linkageObject = row.getAsJsonObject();
                AdminRouteIdentifiers.checkRow(linkageObject, path, messages, "linkageId");
                addUnknownFieldDefects(linkageObject, GATELINE_LINKAGE_FIELDS, path, messages);
                try {
                    linkages.add(gson.fromJson(linkageObject, GatelineLinkage.class));
                } catch (RuntimeException exception) {
                    messages.add(AdminValidationMessage.error(path, "Gateline linkage is malformed: " + concise(exception)));
                }
            }
        }
        validateUnique(linkages, "gatelineSettings.linkages", "linkage id", GatelineLinkage::linkageId, messages);
        try {
            return Optional.of(new GatelineProcessingSettings(
                    new GatelineLinkageSet(linkages),
                    Duration.ofSeconds(seconds == null ? 0 : seconds)
            ));
        } catch (RuntimeException exception) {
            messages.add(AdminValidationMessage.error("gatelineSettings", "Gateline settings are invalid: " + concise(exception)));
            return Optional.of(GatelineProcessingSettings.EMPTY);
        }
    }

    private <T> Optional<List<T>> decodeArray(
            JsonObject root,
            String section,
            Set<String> allowedFields,
            SectionDecoder<T> decoder,
            List<AdminValidationMessage> messages
    ) {
        if (!root.has(section)) {
            return Optional.empty();
        }
        JsonElement element = root.get(section);
        if (!element.isJsonArray()) {
            messages.add(AdminValidationMessage.error(section, section + " must be an array."));
            return Optional.of(List.of());
        }
        JsonArray array = element.getAsJsonArray();
        List<T> values = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            String path = section + "[" + i + "]";
            JsonElement row = array.get(i);
            if (!row.isJsonObject()) {
                messages.add(AdminValidationMessage.error(path, "Section entry must be a JSON object."));
                continue;
            }
            JsonObject object = row.getAsJsonObject();
            addUnknownFieldDefects(object, allowedFields, path, messages);
            String key = switch (section) {
                case "validationDevices" -> "configurationNumber";
                case "busRoutes" -> "routeId";
                case "tramStops" -> "stopId";
                case "travelcardProducts", "concessionClasses" -> "id";
                default -> throw new IllegalArgumentException("Unknown catalogue: " + section);
            };
            AdminRouteIdentifiers.checkRow(object, path, messages, key);
            try {
                values.add(decoder.decode(object, path, messages));
            } catch (RuntimeException exception) {
                messages.add(AdminValidationMessage.error(path, "Section entry is malformed: " + concise(exception)));
            }
        }
        return Optional.of(List.copyOf(values));
    }

    private void addUnknownFieldDefects(
            JsonObject object,
            Set<String> allowedFields,
            String path,
            List<AdminValidationMessage> messages
    ) {
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            if (!allowedFields.contains(entry.getKey())) {
                messages.add(AdminValidationMessage.error(path + "." + entry.getKey(), "Unknown field is not accepted."));
            }
        }
    }

    private Integer schemaVersion(JsonObject object, String path, List<AdminValidationMessage> messages) {
        JsonElement value = object.get("schemaVersion");
        if (value == null || value.isJsonNull()) {
            messages.add(AdminValidationMessage.error(path, "Required field is missing."));
            return null;
        }
        // Gson's getAsInt can truncate fractions, wrap large numbers and unwrap a single-element array.
        if (value.isJsonPrimitive()) {
            JsonPrimitive primitive = value.getAsJsonPrimitive();
            try {
                if (primitive.isNumber()) {
                    return primitive.getAsBigDecimal().intValueExact();
                }
                if (primitive.isString()) {
                    return Integer.valueOf(primitive.getAsString());
                }
            } catch (ArithmeticException | NumberFormatException invalid) {
                // Report the field alongside other independent submission defects.
            }
        }
        messages.add(AdminValidationMessage.error(path, "Schema version must be a whole number in the supported range."));
        return null;
    }

    private Long longField(JsonObject object, String name, String path, List<AdminValidationMessage> messages) {
        if (!object.has(name) || object.get(name).isJsonNull()) {
            messages.add(AdminValidationMessage.error(path, "Required field is missing."));
            return null;
        }
        try {
            return object.get(name).getAsLong();
        } catch (RuntimeException exception) {
            messages.add(AdminValidationMessage.error(path, "Field must be an integer."));
            return null;
        }
    }

    private <T> void validateUnique(
            List<T> values,
            String path,
            String label,
            Function<T, String> keyExtractor,
            List<AdminValidationMessage> messages
    ) {
        Set<String> keys = new HashSet<>();
        for (T value : values) {
            String key = keyExtractor.apply(value);
            if (!keys.add(key)) {
                messages.add(AdminValidationMessage.error(path, "Duplicate " + label + ": " + key));
            }
        }
    }

    private JsonArray adminAccounts(List<WebAdminAccount> accounts) {
        JsonArray array = new JsonArray();
        for (WebAdminAccount account : accounts) {
            array.add(JsonWebAdminAccountRepository.writeAccountJson(account));
        }
        return array;
    }

    private JsonArray rawObjects(List<JsonObject> objects) {
        JsonArray array = new JsonArray();
        for (JsonObject object : objects) {
            array.add(object.deepCopy());
        }
        return array;
    }

    private JsonObject gatelineSettings(GatelineProcessingSettings settings) {
        JsonObject object = new JsonObject();
        object.addProperty("inGatelineExitAbsorptionWindowSeconds", settings.inGatelineExitAbsorptionWindow().toSeconds());
        JsonArray linkages = new JsonArray();
        for (GatelineLinkage linkage : settings.linkages().linkages()) {
            linkages.add(gson.toJsonTree(linkage));
        }
        object.add("linkages", linkages);
        return object;
    }

    private String redactedDocument(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return "";
        }
        try {
            JsonElement element = JsonParser.parseString(rawJson);
            redactCredentialValues(element);
            return gson.toJson(element);
        } catch (JsonParseException | IllegalStateException exception) {
            return "";
        }
    }

    private void redactCredentialValues(JsonElement element) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(this::redactCredentialValues);
            return;
        }
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject object = element.getAsJsonObject();
        for (String key : List.copyOf(object.keySet())) {
            if (CREDENTIAL_FIELDS.contains(key)) {
                object.add(key, new JsonPrimitive(REDACTED_CREDENTIAL_VALUE));
            } else {
                redactCredentialValues(object.get(key));
            }
        }
    }

    private boolean hasRedactedAdminCredentialField(JsonObject object) {
        for (String field : ADMIN_ACCOUNT_CREDENTIAL_FIELDS) {
            if (object.has(field)
                    && !object.get(field).isJsonNull()
                    && object.get(field).isJsonPrimitive()
                    && REDACTED_CREDENTIAL_VALUE.equals(object.get(field).getAsString())) {
                return true;
            }
        }
        return false;
    }

    private static String concise(RuntimeException exception) {
        String message = exception.getMessage();
        if (message == null || message.isBlank()) {
            return exception.getClass().getSimpleName();
        }
        return message;
    }

    @FunctionalInterface
    private interface SectionDecoder<T> {
        T decode(JsonObject object, String path, List<AdminValidationMessage> messages);
    }
}
