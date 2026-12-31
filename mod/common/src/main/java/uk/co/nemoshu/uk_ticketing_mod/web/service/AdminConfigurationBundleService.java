package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshotCatalogueEntry;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminBundleSectionChange;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundle;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundleApplyResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminConfigurationBundleImportPreview;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminValidationMessage;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebAdminAccount;
import com.google.gson.JsonObject;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;
import java.util.function.Predicate;

public final class AdminConfigurationBundleService {
    private static final Duration PENDING_IMPORT_TTL = Duration.ofMinutes(15);

    private final JsonWebAdminAccountRepository adminAccountRepository;
    private final JsonFareDataSnapshotStore fareDataSnapshotStore;
    private final JsonTravelcardProductRepository travelcardProductRepository;
    private final JsonConcessionClassRepository concessionClassRepository;
    private final JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository;
    private final JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository;
    private final JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository;
    private final AdminConfigurationBundleCodec codec;
    private final ConcurrentMap<String, PendingImport> pendingImports = new ConcurrentHashMap<>();

    public AdminConfigurationBundleService(
            JsonWebAdminAccountRepository adminAccountRepository,
            Path fareDataDirectory,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository
    ) {
        if (adminAccountRepository == null || fareDataDirectory == null || travelcardProductRepository == null
                || concessionClassRepository == null || surfaceTransportCatalogueRepository == null
                || validationDeviceConfigurationRepository == null
                || gatelineProcessingSettingsRepository == null) {
            throw new IllegalArgumentException("configuration bundle repositories must not be null");
        }
        this.adminAccountRepository = adminAccountRepository;
        this.fareDataSnapshotStore = new JsonFareDataSnapshotStore(fareDataDirectory);
        this.travelcardProductRepository = travelcardProductRepository;
        this.concessionClassRepository = concessionClassRepository;
        this.surfaceTransportCatalogueRepository = surfaceTransportCatalogueRepository;
        this.validationDeviceConfigurationRepository = validationDeviceConfigurationRepository;
        this.gatelineProcessingSettingsRepository = gatelineProcessingSettingsRepository;
        this.codec = new AdminConfigurationBundleCodec();
    }

    public record OmittedInterchange(String snapshot, String id, String station) {}

    // Only the detached copies returned by exportSnapshots are filtered. Historical world files stay intact.
    private static List<OmittedInterchange> filterExport(List<JsonObject> snapshots) {
        List<OmittedInterchange> omitted = new ArrayList<>();
        for (JsonObject snapshot : snapshots) {
            var links = AdminInterchangePolicy.links(snapshot).iterator();
            while (links.hasNext()) {
                JsonObject link = links.next().getAsJsonObject();
                if (AdminInterchangePolicy.sameStation(link)
                        && AdminInterchangePolicy.emptyGroup(link, "fromDeviceIds")
                        && AdminInterchangePolicy.emptyGroup(link, "toDeviceIds")) {
                    omitted.add(new OmittedInterchange(snapshot.get("snapshotId").getAsString(),
                            link.get("id").getAsString(), link.get("fromStation").getAsString()));
                    links.remove();
                }
            }
        }
        return List.copyOf(omitted);
    }

    public List<OmittedInterchange> exportOmissions() {
        return filterExport(fareDataSnapshotStore.exportSnapshots());
    }

    public String exportBundle(Instant now) {
        return exportBundle(now, ignored -> true).orElseThrow();
    }

    public Optional<String> exportBundle(Instant now, Predicate<List<OmittedInterchange>> confirmed) {
        List<JsonObject> snapshots = fareDataSnapshotStore.exportSnapshots();
        if (!confirmed.test(filterExport(snapshots))) {
            return Optional.empty();
        }
        AdminConfigurationBundle bundle = new AdminConfigurationBundle(
                Optional.of(now == null ? Instant.now() : now),
                Optional.of(adminAccountRepository.all()),
                Optional.of(snapshots),
                Optional.of(travelcardProductRepository.allProducts()),
                Optional.of(concessionClassRepository.allConfiguredClasses()),
                Optional.of(surfaceTransportCatalogueRepository.busRoutes()),
                Optional.of(surfaceTransportCatalogueRepository.tramStops()),
                Optional.of(validationDeviceConfigurationRepository.all()),
                Optional.of(gatelineProcessingSettingsRepository.load())
        );
        return Optional.of(codec.encode(bundle));
    }

    public AdminSubmissionResult<AdminConfigurationBundleImportPreview> previewImport(
            String rawJson,
            UUID currentAdminId,
            Instant now
    ) {
        cleanupExpired(now);
        AdminSubmissionResult<AdminConfigurationBundle> decoded =
                codec.decode(rawJson, validationDeviceConfigurationRepository::all,
                        (candidate, incomplete) -> policyMessages(candidate, currentAdminId, incomplete));
        if (!decoded.accepted()) {
            return AdminSubmissionResult.rejected(decoded.messages(), decoded.preservedFormValues());
        }
        AdminConfigurationBundle bundle = decoded.value().orElseThrow();
        List<AdminBundleSectionChange> changes = sectionChanges(bundle);
        String token = UUID.randomUUID().toString();
        pendingImports.put(token, new PendingImport(
                bundle,
                currentAdminId,
                (now == null ? Instant.now() : now).plus(PENDING_IMPORT_TTL),
                changes
        ));
        return AdminSubmissionResult.accepted(new AdminConfigurationBundleImportPreview(token, changes));
    }

    public AdminFormValues preservedImportFormValues(String rawJson) {
        return codec.preservedFormValues(rawJson);
    }

    public AdminSubmissionResult<AdminConfigurationBundleApplyResult> applyImport(
            String token,
            UUID currentAdminId,
            Instant now
    ) {
        Instant current = now == null ? Instant.now() : now;
        cleanupExpired(current);
        if (token == null || token.isBlank()) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("token", "Configuration import confirmation token is missing.")),
                    null
            );
        }
        PendingImport pending = pendingImports.remove(token.trim());
        if (pending == null || pending.hasExpiredAt(current)) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("token", "Configuration import confirmation has expired. Preview the bundle again.")),
                    null
            );
        }
        if (!pending.adminId().equals(currentAdminId)) {
            return AdminSubmissionResult.rejected(
                    List.of(AdminValidationMessage.error("token", "Configuration import confirmation belongs to a different administrator session.")),
                    null
            );
        }
        AdminConfigurationBundle bundle = pending.bundle();
        List<AdminValidationMessage> policyMessages = new ArrayList<>(policyMessages(bundle, currentAdminId, Set.of()));
        // The retained catalogue may have changed since the preview, even though the document is fixed.
        bundle.fareDataSnapshots().ifPresent(snapshots -> {
            Set<String> numbers = ids(bundle.validationDevices().orElseGet(validationDeviceConfigurationRepository::all),
                    ValidationDeviceConfiguration::configurationNumber);
            for (int i = 0; i < snapshots.size(); i++) {
                AdminInterchangePolicy.checkImport(snapshots.get(i), i, numbers, policyMessages);
            }
        });
        if (!policyMessages.isEmpty()) {
            return AdminSubmissionResult.rejected(
                    policyMessages, codec.preservedFormValues(codec.encode(pending.bundle()))
            );
        }

        bundle.fareDataSnapshots().ifPresent(fareDataSnapshotStore::replaceSnapshots);
        bundle.travelcardProducts().ifPresent(travelcardProductRepository::replaceAll);
        bundle.concessionClasses().ifPresent(concessionClassRepository::replaceAll);
        if (bundle.busRoutes().isPresent() || bundle.tramStops().isPresent()) {
            surfaceTransportCatalogueRepository.replaceSections(
                    bundle.busRoutes(),
                    bundle.tramStops()
            );
        }
        bundle.validationDevices().ifPresent(validationDeviceConfigurationRepository::replaceAll);
        bundle.gatelineSettings().ifPresent(gatelineProcessingSettingsRepository::save);
        bundle.administratorAccounts().ifPresent(adminAccountRepository::replaceAll);

        return AdminSubmissionResult.accepted(new AdminConfigurationBundleApplyResult(pending.changes()));
    }

    private List<AdminValidationMessage> policyMessages(
            AdminConfigurationBundle bundle, UUID currentAdminId, Set<String> incomplete
    ) {
        List<AdminValidationMessage> messages = new ArrayList<>();
        if (currentAdminId == null || bundle.administratorAccounts().isEmpty()) {
            messages.addAll(surfaceTransportPolicyMessages(bundle, incomplete));
            return List.copyOf(messages);
        }
        List<WebAdminAccount> accounts = bundle.administratorAccounts().get();
        Optional<WebAdminAccount> currentAdmin = accounts.stream()
                .filter(account -> account.adminId().equals(currentAdminId))
                .findFirst();
        if (currentAdmin.isEmpty() && !incomplete.contains("administratorAccounts")) {
            messages.add(AdminValidationMessage.error(
                    "administratorAccounts",
                    "The imported administrator account section would remove the current administrator."
            ));
        } else if (currentAdmin.isPresent() && currentAdmin.get().disabled()) {
            messages.add(AdminValidationMessage.error(
                    "administratorAccounts",
                    "The imported administrator account section would disable the current administrator."
            ));
        }
        messages.addAll(surfaceTransportPolicyMessages(bundle, incomplete));
        return List.copyOf(messages);
    }

    private List<AdminBundleSectionChange> sectionChanges(AdminConfigurationBundle bundle) {
        List<AdminBundleSectionChange> changes = new ArrayList<>();
        bundle.administratorAccounts().ifPresent(accounts -> changes.add(sectionChange(
                "Administrator accounts",
                ids(accounts, account -> account.adminId().toString()),
                ids(adminAccountRepository.all(), account -> account.adminId().toString())
        )));
        bundle.fareDataSnapshots().ifPresent(snapshots -> changes.add(sectionChange(
                "Fare data snapshots",
                ids(snapshots, snapshot -> snapshot.get("snapshotId").getAsString()),
                ids(fareDataSnapshotStore.catalogue(), FareDataSnapshotCatalogueEntry::snapshotId)
        )));
        bundle.travelcardProducts().ifPresent(products -> changes.add(sectionChange(
                "Travelcard products",
                ids(products, TravelcardProductConfiguration::id),
                ids(travelcardProductRepository.allProducts(), TravelcardProductConfiguration::id)
        )));
        bundle.concessionClasses().ifPresent(classes -> changes.add(sectionChange(
                "Concession classes",
                ids(classes, ConcessionClassConfiguration::id),
                ids(concessionClassRepository.allConfiguredClasses(), ConcessionClassConfiguration::id)
        )));
        bundle.busRoutes().ifPresent(routes -> changes.add(sectionChange(
                "Bus routes",
                ids(routes, BusRouteConfiguration::routeId),
                ids(surfaceTransportCatalogueRepository.busRoutes(), BusRouteConfiguration::routeId)
        )));
        bundle.tramStops().ifPresent(stops -> changes.add(sectionChange(
                "Tram stops",
                ids(stops, TramStopConfiguration::stopId),
                ids(surfaceTransportCatalogueRepository.tramStops(), TramStopConfiguration::stopId)
        )));
        bundle.validationDevices().ifPresent(devices -> changes.add(sectionChange(
                "Validation devices",
                ids(devices, ValidationDeviceConfiguration::configurationNumber),
                ids(validationDeviceConfigurationRepository.all(), ValidationDeviceConfiguration::configurationNumber)
        )));
        bundle.gatelineSettings().ifPresent(settings -> changes.add(sectionChange(
                "Gateline settings",
                ids(settings.linkages().linkages(), GatelineLinkage::linkageId),
                ids(gatelineProcessingSettingsRepository.load().linkages().linkages(), GatelineLinkage::linkageId)
        )));
        return List.copyOf(changes);
    }

    private List<AdminValidationMessage> surfaceTransportPolicyMessages(
            AdminConfigurationBundle bundle, Set<String> incomplete
    ) {
        if (bundle.busRoutes().isEmpty()
                && bundle.tramStops().isEmpty()
                && bundle.validationDevices().isEmpty()
                && bundle.gatelineSettings().isEmpty()) {
            return List.of();
        }
        List<AdminValidationMessage> messages = new ArrayList<>();
        List<BusRouteConfiguration> busRoutes = bundle.busRoutes()
                .orElseGet(surfaceTransportCatalogueRepository::busRoutes);
        List<TramStopConfiguration> tramStops = bundle.tramStops()
                .orElseGet(surfaceTransportCatalogueRepository::tramStops);
        Set<String> busRouteIds = ids(busRoutes, BusRouteConfiguration::routeId);
        Set<String> tramStopIds = ids(tramStops, TramStopConfiguration::stopId);

        List<ValidationDeviceConfiguration> devices = bundle.validationDevices()
                .orElseGet(validationDeviceConfigurationRepository::all);
        for (ValidationDeviceConfiguration device : devices) {
            if (device.mode() == ValidationDeviceMode.BUS) {
                Optional<BusJourneyContext> context = device.busJourneyContext();
                if (context.isEmpty()) {
                    messages.add(AdminValidationMessage.error(
                            "validationDevices",
                            "Bus validation device " + device.configurationNumber() + " does not include bus journey context."
                    ));
                    continue;
                }
                if (!incomplete.contains("busRoutes") && !busRouteIds.contains(context.get().routeId().value())) {
                    messages.add(AdminValidationMessage.error(
                            "validationDevices",
                            "Bus validation device " + device.configurationNumber() + " references unknown bus route id: "
                                    + context.get().routeId().value()
                    ));
                }
            }
            if (device.mode() == ValidationDeviceMode.TRAM) {
                Optional<String> tramStopId = device.stationId().map(stationId -> stationId.value());
                if (tramStopId.isEmpty()
                        || (!incomplete.contains("tramStops") && !tramStopIds.contains(tramStopId.get()))) {
                    messages.add(AdminValidationMessage.error(
                            "validationDevices",
                            "Tram validation device " + device.configurationNumber() + " references unknown tram stop id: "
                                    + tramStopId.orElse("")
                    ));
                }
            }
        }

        for (GatelineLinkage linkage : bundle.gatelineSettings()
                .orElseGet(gatelineProcessingSettingsRepository::load)
                .linkages()
                .linkages()) {
            if (!incomplete.contains("tramStops") && !tramStopIds.contains(linkage.tramStopId().value())) {
                messages.add(AdminValidationMessage.error(
                        "gatelineSettings",
                        "Gateline linkage " + linkage.linkageId() + " references unknown tram stop id: " + linkage.tramStopId().value()
                ));
            }
        }
        return List.copyOf(messages);
    }

    private AdminBundleSectionChange sectionChange(String sectionName, Set<String> importedIds, Set<String> currentIds) {
        Set<String> additions = new HashSet<>(importedIds);
        additions.removeAll(currentIds);
        Set<String> removals = new HashSet<>(currentIds);
        removals.removeAll(importedIds);
        Set<String> replacements = new HashSet<>(importedIds);
        replacements.retainAll(currentIds);
        return new AdminBundleSectionChange(
                sectionName,
                additions.size(),
                replacements.size(),
                removals.size(),
                importedIds.size(),
                removals.stream().sorted().toList()
        );
    }

    private <T> Set<String> ids(List<T> values, Function<T, String> extractor) {
        Set<String> result = new HashSet<>();
        for (T value : values) {
            result.add(extractor.apply(value));
        }
        return result;
    }

    private void cleanupExpired(Instant now) {
        Instant current = now == null ? Instant.now() : now;
        pendingImports.entrySet().removeIf(entry -> entry.getValue().hasExpiredAt(current));
    }

    private record PendingImport(
            AdminConfigurationBundle bundle,
            UUID adminId,
            Instant expiresAt,
            List<AdminBundleSectionChange> changes
    ) {
        private PendingImport {
            changes = List.copyOf(changes);
        }

        private boolean hasExpiredAt(Instant current) {
            return !current.isBefore(expiresAt);
        }
    }
}
