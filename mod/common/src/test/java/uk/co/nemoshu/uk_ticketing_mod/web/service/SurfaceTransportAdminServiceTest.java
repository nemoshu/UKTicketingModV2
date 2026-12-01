package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.BusRouteConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class SurfaceTransportAdminServiceTest {
    @TempDir
    private Path directory;

    @Test
    void managesSurfaceTransportCatalogue() {
        Fixture fixture = fixture();

        fixture.service().upsertBusRoute("route-1", "Route 1", true);
        fixture.service().upsertTramStop("tram-a", "Tram A", true);

        assertEquals(List.of("route-1"), fixture.repository().busRoutes().stream().map(BusRouteConfiguration::routeId).toList());
        assertEquals(List.of("tram-a"), fixture.repository().tramStops().stream().map(TramStopConfiguration::stopId).toList());
        assertThrows(IllegalArgumentException.class,
                () -> fixture.service().upsertTramStop("bad tram", "Bad Tram", true));
    }

    @Test
    void rejectsRemovalOfEntriesReferencedByDevicesAndGatelineLinkages() {
        Fixture fixture = fixture();
        fixture.service().upsertBusRoute("route-1", "Route 1", true);
        fixture.service().upsertTramStop("tram-a", "Tram A", true);
        fixture.devices().upsert(new ValidationDeviceConfiguration(
                "bus-reader",
                ValidationDeviceForm.BUS_READER,
                ValidationDeviceMode.BUS,
                Optional.empty(),
                "Bus reader",
                true,
                Optional.of(new BusJourneyContext("bus-1", new RouteId("route-1"), "driver", "journey"))
        ));
        fixture.gateline().save(new GatelineProcessingSettings(
                new GatelineLinkageSet(List.of(new GatelineLinkage(
                        "tram-link",
                        new StationId("TRAM_A_RAIL"),
                        new StationId("tram-a"),
                        true
                ))),
                Duration.ofSeconds(60)
        ));

        assertThrows(IllegalArgumentException.class, () -> fixture.service().deleteBusRoute("route-1"));
        assertThrows(IllegalArgumentException.class, () -> fixture.service().deleteTramStop("tram-a"));
        assertTrue(fixture.repository().findBusRoute("route-1").isPresent());
        assertTrue(fixture.repository().findTramStop("tram-a").isPresent());
    }

    private Fixture fixture() {
        JsonSurfaceTransportCatalogueRepository repository =
                new JsonSurfaceTransportCatalogueRepository(directory.resolve("admin/surface-transport.json"));
        JsonValidationDeviceConfigurationRepository devices =
                new JsonValidationDeviceConfigurationRepository(directory.resolve("devices/configurations.json"));
        JsonGatelineProcessingSettingsRepository gateline =
                new JsonGatelineProcessingSettingsRepository(directory.resolve("gateline-linkages/config.json"));
        SurfaceTransportAdminService service = new SurfaceTransportAdminService(repository, devices, gateline);
        return new Fixture(repository, devices, gateline, service);
    }

    private record Fixture(
            JsonSurfaceTransportCatalogueRepository repository,
            JsonValidationDeviceConfigurationRepository devices,
            JsonGatelineProcessingSettingsRepository gateline,
            SurfaceTransportAdminService service
    ) {
    }
}
