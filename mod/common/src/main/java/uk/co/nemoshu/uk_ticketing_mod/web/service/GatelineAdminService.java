package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.GatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class GatelineAdminService {
    private final GatelineProcessingSettingsRepository repository;
    private final SurfaceTransportReferenceValidator surfaceTransportReferences;
    private final AdminPublishedFareDataReferences publishedFareDataReferences;

    public GatelineAdminService(GatelineProcessingSettingsRepository repository) {
        this(repository, SurfaceTransportReferenceValidator.allowAny(), null);
    }

    public GatelineAdminService(
            GatelineProcessingSettingsRepository repository,
            SurfaceTransportReferenceValidator surfaceTransportReferences
    ) {
        this(repository, surfaceTransportReferences, null);
    }

    public GatelineAdminService(
            GatelineProcessingSettingsRepository repository,
            SurfaceTransportReferenceValidator surfaceTransportReferences,
            AdminPublishedFareDataReferences publishedFareDataReferences
    ) {
        if (repository == null) {
            throw new IllegalArgumentException("gateline settings repository must not be null");
        }
        if (surfaceTransportReferences == null) {
            throw new IllegalArgumentException("surface transport references must not be null");
        }
        this.repository = repository;
        this.surfaceTransportReferences = surfaceTransportReferences;
        this.publishedFareDataReferences = publishedFareDataReferences;
    }

    public GatelineProcessingSettings settings() {
        return repository.load();
    }

    public List<GatelineLinkage> linkages() {
        return settings().linkages().linkages();
    }

    public AdminSubmissionResult<AdminFormValues> checkLinkage(AdminFormValues form, Optional<String> editing) {
        var checks = new AdminInputChecks(form);
        if (editing.isPresent()) {
            if (find(editing.get()).isEmpty()) {
                checks.error("linkageId", "Gateline linkage is not recognised.");
            }
        } else {
            checks.check("linkageId", id -> AdminRouteIdentifiers.checked("linkageId", "Identifier", id));
            checks.required("linkageId", "Linkage id", value -> value).ifPresent(id -> {
                if (find(id).isPresent()) {
                    checks.error("linkageId", "Gateline linkage id is already configured.");
                }
            });
        }
        checks.required("railStationId", "Rail station id", this::railStation);
        checks.required("tramStopId", "Tram stop id", this::tramStop);
        return checks.result();
    }

    public GatelineLinkage create(String linkageId, String railStationId, String tramStopId, boolean enabled) {
        GatelineProcessingSettings settings = settings();
        String id = AdminRouteIdentifiers.checked("linkageId", "Linkage id", required(linkageId, "linkage id"));
        if (find(settings, id).isPresent()) {
            throw new IllegalArgumentException("Gateline linkage id is already configured.");
        }
        GatelineLinkage linkage = linkage(id, railStationId, tramStopId, enabled);
        List<GatelineLinkage> linkages = new ArrayList<>(settings.linkages().linkages());
        linkages.add(linkage);
        save(linkages, settings.inGatelineExitAbsorptionWindow());
        return linkage;
    }

    public GatelineLinkage update(String linkageId, String railStationId, String tramStopId, boolean enabled) {
        GatelineProcessingSettings settings = settings();
        String id = required(linkageId, "linkage id");
        GatelineLinkage updated = linkage(id, railStationId, tramStopId, enabled);
        List<GatelineLinkage> linkages = new ArrayList<>();
        boolean replaced = false;
        for (GatelineLinkage linkage : settings.linkages().linkages()) {
            if (linkage.linkageId().equals(id)) {
                linkages.add(updated);
                replaced = true;
            } else {
                linkages.add(linkage);
            }
        }
        if (!replaced) {
            throw new IllegalArgumentException("Gateline linkage is not recognised.");
        }
        save(linkages, settings.inGatelineExitAbsorptionWindow());
        return updated;
    }

    public void delete(String linkageId) {
        GatelineProcessingSettings settings = settings();
        String id = required(linkageId, "linkage id");
        List<GatelineLinkage> linkages = new ArrayList<>();
        boolean removed = false;
        for (GatelineLinkage linkage : settings.linkages().linkages()) {
            if (linkage.linkageId().equals(id)) {
                removed = true;
            } else {
                linkages.add(linkage);
            }
        }
        if (!removed) {
            throw new IllegalArgumentException("Gateline linkage is not recognised.");
        }
        save(linkages, settings.inGatelineExitAbsorptionWindow());
    }

    public void updateAbsorptionWindow(String secondsText) {
        GatelineProcessingSettings settings = settings();
        long seconds = parseSeconds(secondsText);
        save(settings.linkages().linkages(), Duration.ofSeconds(seconds));
    }

    public Optional<GatelineLinkage> find(String linkageId) {
        String id = required(linkageId, "linkage id");
        return find(settings(), id);
    }

    private static Optional<GatelineLinkage> find(GatelineProcessingSettings settings, String linkageId) {
        return settings.linkages().linkages().stream()
                .filter(linkage -> linkage.linkageId().equals(linkageId))
                .findFirst();
    }

    private GatelineLinkage linkage(String linkageId, String railStationId, String tramStopId, boolean enabled) {
        return new GatelineLinkage(linkageId, railStation(railStationId), tramStop(tramStopId), enabled);
    }

    private StationId tramStop(String value) {
        String stop = required(value, "tram stop id").trim();
        surfaceTransportReferences.requireKnownTramStop(stop);
        return new StationId(stop);
    }

    private StationId railStation(String value) {
        String station = required(value, "rail station id");
        if (publishedFareDataReferences != null) {
            publishedFareDataReferences.references(java.time.Instant.now()).requireStation(station);
        }
        return new StationId(station);
    }

    private void save(List<GatelineLinkage> linkages, Duration absorptionWindow) {
        repository.save(new GatelineProcessingSettings(new GatelineLinkageSet(linkages), absorptionWindow));
    }

    private static long parseSeconds(String secondsText) {
        String text = required(secondsText, "absorption window").trim();
        try {
            long seconds = Long.parseLong(text);
            if (seconds < 0) {
                throw new IllegalArgumentException("Absorption window must not be negative.");
            }
            return seconds;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Absorption window must be a whole number of seconds.", exception);
        }
    }

    private static String required(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
