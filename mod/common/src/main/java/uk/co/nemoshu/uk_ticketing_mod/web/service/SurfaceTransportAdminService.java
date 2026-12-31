package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.GatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;

import java.util.ArrayList;
import java.util.List;

public final class SurfaceTransportAdminService implements SurfaceTransportReferenceValidator {
    private final JsonSurfaceTransportCatalogueRepository repository;
    private final JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository;
    private final GatelineProcessingSettingsRepository gatelineProcessingSettingsRepository;
    public SurfaceTransportAdminService(
            JsonSurfaceTransportCatalogueRepository repository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            GatelineProcessingSettingsRepository gatelineProcessingSettingsRepository
    ) {
        if (repository == null || validationDeviceConfigurationRepository == null || gatelineProcessingSettingsRepository == null) {
            throw new IllegalArgumentException("surface transport admin repositories must not be null");
        }
        this.repository = repository;
        this.validationDeviceConfigurationRepository = validationDeviceConfigurationRepository;
        this.gatelineProcessingSettingsRepository = gatelineProcessingSettingsRepository;
    }

    public List<BusRouteConfiguration> busRoutes() {
        return repository.busRoutes();
    }

    public List<TramStopConfiguration> tramStops() {
        return repository.tramStops();
    }

    public AdminSubmissionResult<AdminFormValues> checkBusRoute(AdminFormValues form) {
        var checks = new AdminInputChecks(form, "routeId");
        checks.required("routeId", "Route id", id -> BusRouteConfiguration.normaliseIdentifier(id, "bus route id"));
        return checks.result();
    }

    public AdminSubmissionResult<AdminFormValues> checkTramStop(AdminFormValues form) {
        var checks = new AdminInputChecks(form, "stopId");
        checks.required("stopId", "Stop id", id -> BusRouteConfiguration.normaliseIdentifier(id, "tram stop id"));
        return checks.result();
    }

    public BusRouteConfiguration upsertBusRoute(String routeId, String displayName, boolean available) {
        BusRouteConfiguration route = new BusRouteConfiguration(
                AdminRouteIdentifiers.checked("routeId", "Route id", routeId), displayName, available);
        repository.upsertBusRoute(route);
        return route;
    }

    public TramStopConfiguration upsertTramStop(String stopId, String displayName, boolean available) {
        TramStopConfiguration stop = new TramStopConfiguration(
                AdminRouteIdentifiers.checked("stopId", "Stop id", stopId),
                displayName,
                available
        );
        repository.upsertTramStop(stop);
        return stop;
    }

    public void deleteBusRoute(String routeId) {
        String key = BusRouteConfiguration.normaliseIdentifier(routeId, "bus route id");
        List<String> references = new ArrayList<>();
        for (ValidationDeviceConfiguration device : validationDeviceConfigurationRepository.all()) {
            if (device.busJourneyContext().map(BusJourneyContext::routeId).map(RouteId::value).filter(key::equals).isPresent()) {
                references.add("validation device " + device.configurationNumber());
            }
        }
        if (!references.isEmpty()) {
            throw new IllegalArgumentException("Bus route is referenced by " + String.join(", ", references) + ".");
        }
        repository.deleteBusRoute(key);
    }

    public void deleteTramStop(String stopId) {
        String key = BusRouteConfiguration.normaliseIdentifier(stopId, "tram stop id");
        List<String> references = new ArrayList<>();
        for (ValidationDeviceConfiguration device : validationDeviceConfigurationRepository.all()) {
            if (device.mode() == ValidationDeviceMode.TRAM
                    && device.stationId().map(StationId::value).filter(key::equals).isPresent()) {
                references.add("validation device " + device.configurationNumber());
            }
        }
        for (GatelineLinkage linkage : gatelineProcessingSettingsRepository.load().linkages().linkages()) {
            if (linkage.tramStopId().value().equals(key)) {
                references.add("gateline linkage " + linkage.linkageId());
            }
        }
        if (!references.isEmpty()) {
            throw new IllegalArgumentException("Tram stop is referenced by " + String.join(", ", references) + ".");
        }
        repository.deleteTramStop(key);
    }

    @Override
    public void requireKnownBusRoute(String routeId) {
        String key = BusRouteConfiguration.normaliseIdentifier(routeId, "bus route id");
        if (repository.findBusRoute(key).isEmpty()) {
            throw new IllegalArgumentException("Bus route id is not recognised: " + key);
        }
    }

    @Override
    public void requireKnownTramStop(String stopId) {
        String key = BusRouteConfiguration.normaliseIdentifier(stopId, "tram stop id");
        if (repository.findTramStop(key).isEmpty()) {
            throw new IllegalArgumentException("Tram stop id is not recognised: " + key);
        }
    }

}
