package uk.co.nemoshu.uk_ticketing_mod.web.display;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class FareDataLocationDisplayNameResolverTest {
    @TempDir
    private Path directory;

    @Test
    void resolvesStationNamesFromActiveFareDataAndFallsBackToId() throws Exception {
        writeSnapshot();
        FareDataLocationDisplayNameResolver resolver = new FareDataLocationDisplayNameResolver(directory, new RailwayClock());
        Instant at = Instant.parse("2026-06-17T09:00:00Z");

        assertEquals("Wimbledon Rail Station", resolver.stationName(new StationId("WIM"), at, DisplaySurface.CUSTOMER_WEBVIEW));
        assertEquals("WIM Rail", resolver.stationName(new StationId("WIM"), at, DisplaySurface.POM));
        assertEquals("Brookside NR", resolver.stationName(new StationId("BSD"), at, DisplaySurface.POM));
        assertEquals("Brookside LU", resolver.stationName(new StationId("BSDUND"), at, DisplaySurface.POM));
        assertEquals("Unknown station", resolver.stationName(new StationId("TRAM"), at, DisplaySurface.POM));
        assertEquals("Wimbledon", resolver.tramStopName(new StationId("TRAM"), at, DisplaySurface.CUSTOMER_WEBVIEW));
        assertEquals("UNKNOWN", resolver.stationName(new StationId("UNKNOWN"), at, DisplaySurface.CUSTOMER_WEBVIEW));
        assertEquals("Unknown station", resolver.stationName(new StationId("UNKNOWN"), at, DisplaySurface.POM));
    }

    @Test
    void resolvesVirtualStationAndTramTouchNamesFromTheCatalogue() throws Exception {
        writeSnapshot();
        FareDataLocationDisplayNameResolver resolver = new FareDataLocationDisplayNameResolver(
                directory, new RailwayClock(),
                stopId -> stopId.value().equals("TRAM-CYE")
                        ? Optional.of("Canyon East Tram Stop") : Optional.empty());

        assertEquals("Canyon East", resolver.tramStopName(
                new StationId("TRAM-CYE"), Instant.parse("2026-06-17T09:00:00Z"), DisplaySurface.CUSTOMER_WEBVIEW));
        assertEquals("Canyon East Tram Stop", resolver.stationName(
                new StationId("TRAM-CYE"), Instant.parse("2026-06-17T09:00:00Z"), DisplaySurface.CUSTOMER_WEBVIEW));
    }

    @Test
    void pomUsesTramCatalogueNamesWithoutRequiringFarewiseStationShortNames() throws Exception {
        writeSnapshot();
        var resolver = new FareDataLocationDisplayNameResolver(directory, new RailwayClock(),
                stopId -> switch (stopId.value()) {
                    case "TRAM-CYE" -> Optional.of("Canyon East Tram Stop");
                    case "TRAM-ONLY" -> Optional.of("Synthetic Waterside Tram Stop");
                    default -> Optional.empty();
                });
        Instant at = Instant.parse("2026-06-17T09:00:00Z");

        assertEquals("Canyon East Tram Stop", resolver.stationName(new StationId("TRAM-CYE"), at, DisplaySurface.POM));
        assertEquals("Synthetic Waterside Tram Stop", resolver.stationName(new StationId("TRAM-ONLY"), at, DisplaySurface.POM));
        assertEquals("Canyon East", resolver.tramStopName(new StationId("TRAM-CYE"), at, DisplaySurface.POM));
        assertEquals("Brookside LU", resolver.stationName(new StationId("BSDUND"), at, DisplaySurface.POM));
        assertEquals("Unknown station", resolver.stationName(new StationId("UNKNOWN"), at, DisplaySurface.POM));
    }

    private void writeSnapshot() throws Exception {
        Path snapshots = directory.resolve("snapshots");
        Files.createDirectories(snapshots);
        Files.writeString(snapshots.resolve("base.json"), """
                {
                  "schemaVersion": 1,
                  "snapshotId": "base",
                  "validFrom": "2026-01-01",
                  "stations": [
                    {"id": "WIM", "name": "Wimbledon Rail Station", "pomShortName": "WIM Rail", "zones": [3]},
                    {"id": "BSD", "name": "Brookside Rail Station", "pomShortName": "Brookside NR", "zones": [3]},
                    {"id": "BSDUND", "name": "Brookside Underground Station", "pomShortName": "Brookside LU", "zones": [3]},
                    {"id": "TRAM", "name": "Wimbledon Tram Stop", "zones": [3]},
                    {"id": "TRAM-CYE", "name": "Legacy station name", "zones": [4]}
                  ],
                  "publicHolidays": []
                }
                """);
    }
}
