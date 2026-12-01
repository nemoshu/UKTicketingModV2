package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PublicFareFinderInputServiceTest {
    @TempDir
    Path directory;

    @Test
    void exposesPassengerReadableStationAndDiscountChoices() {
        JsonConcessionClassRepository concessions = concessions();
        concessions.upsert(new ConcessionClassConfiguration(
                "young-person",
                "Young Person <18>",
                new DiscountEntitlement("child"),
                Optional.empty(),
                true
        ));
        PublicFareFinderInputService.Inputs inputs = service(concessions).inputs(LocalDate.parse("2026-07-15"));

        assertEquals(List.of(
                new PublicFareFinderInputService.Option("Z10", "Beyond Zone 9 (Zone 10)"),
                new PublicFareFinderInputService.Option("X", "Dual Zone X (Zones 1, 2)"),
                new PublicFareFinderInputService.Option("A", "Station A (Zone 1)"),
                new PublicFareFinderInputService.Option("B", "Station B (Zone 3)"),
                new PublicFareFinderInputService.Option("E", "Station E (Zone 5)"),
                new PublicFareFinderInputService.Option("P", "Station P (Zone 2)"),
                new PublicFareFinderInputService.Option("Q", "Station Q (Zone 2)")
        ), inputs.stationOptions());
        assertEquals(List.of(
                new PublicFareFinderInputService.Option("adult", "Adult"),
                new PublicFareFinderInputService.Option("child", "Young Person <18>")
        ), inputs.discountOptions());
    }

    @Test
    void exposesEachDiscountEntitlementOnlyOnce() {
        JsonConcessionClassRepository concessions = concessions();
        concessions.upsert(new ConcessionClassConfiguration(
                "youth",
                "Youth",
                new DiscountEntitlement("child"),
                Optional.empty(),
                true
        ));
        concessions.upsert(new ConcessionClassConfiguration(
                "child",
                "Child",
                new DiscountEntitlement("child"),
                Optional.empty(),
                true
        ));

        assertEquals(List.of(
                new PublicFareFinderInputService.Option("adult", "Adult"),
                new PublicFareFinderInputService.Option("child", "Child")
        ), service(concessions).inputs(LocalDate.parse("2026-07-15")).discountOptions());
    }

    @Test
    void validatesSubmittedValuesAgainstCurrentChoices() {
        PublicFareFinderInputService.Inputs inputs = service(concessions())
                .inputs(LocalDate.parse("2026-07-15"));

        assertEquals("A", inputs.requireStation("A", "origin").value());
        assertEquals(DiscountEntitlement.ADULT, inputs.requireDiscount(""));
        assertEquals(
                "Select an origin station.",
                assertThrows(IllegalArgumentException.class, () -> inputs.requireStation("", "origin")).getMessage()
        );
        assertEquals(
                "The selected destination station is not recognised.",
                assertThrows(IllegalArgumentException.class, () -> inputs.requireStation("unknown", "destination")).getMessage()
        );
        assertEquals(
                "The selected passenger type is not recognised.",
                assertThrows(IllegalArgumentException.class, () -> inputs.requireDiscount("unknown")).getMessage()
        );
    }

    @Test
    void offersLinkedTramStopAsGeneratedStationWithRailZones() {
        JsonGatelineProcessingSettingsRepository settings = new JsonGatelineProcessingSettingsRepository(
                directory.resolve("gatelines.json"));
        settings.save(new GatelineProcessingSettings(new GatelineLinkageSet(List.of(
                new GatelineLinkage("link", new StationId("P"), new StationId("TRAM-P"), true))), Duration.ZERO));
        JsonSurfaceTransportCatalogueRepository catalogue = new JsonSurfaceTransportCatalogueRepository(
                directory.resolve("surface.json"));
        catalogue.upsertTramStop(new TramStopConfiguration("TRAM-P", "Platform Tram Stop", true));
        var legacySnapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        legacySnapshot.getAsJsonArray("stations").add(JsonParser.parseString(
                "{\"id\":\"TRAM-P\",\"name\":\"Old tram station\",\"zones\":[4]}"));

        PublicFareFinderInputService.Inputs inputs = new PublicFareFinderInputService(
                date -> Optional.of(FareDataFixtures.snapshot(legacySnapshot.toString())), concessions(),
                new VirtualTramStations(settings, catalogue)).inputs(LocalDate.parse("2026-07-15"));

        assertEquals(new PublicFareFinderInputService.Option("TRAM-P", "Platform Tram Stop (Zone 2)"),
                inputs.stationOptions().stream().filter(option -> option.value().equals("TRAM-P"))
                        .findFirst().orElseThrow());
        assertEquals(1, inputs.stationOptions().stream().filter(option -> option.value().equals("TRAM-P")).count());
    }

    private JsonConcessionClassRepository concessions() {
        return new JsonConcessionClassRepository(directory.resolve("concessions.json"));
    }

    private static PublicFareFinderInputService service(JsonConcessionClassRepository concessions) {
        return new PublicFareFinderInputService(date -> Optional.of(FareDataFixtures.snapshot()), concessions);
    }
}
