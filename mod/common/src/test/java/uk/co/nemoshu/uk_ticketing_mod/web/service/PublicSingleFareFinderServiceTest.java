package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.Candidate;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.SingleFareValue;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.testing.FareDataFixtures;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class PublicSingleFareFinderServiceTest {
    @TempDir
    private Path directory;

    @Test
    void includesForthcomingValuesForMatchingCandidatesBeforeTransitionDate() {
        PublicSingleFareFinderService service = serviceWithPublishedTransitionSnapshots();

        PublicSingleFareResult result = service.querySingleFare(
                new StationId("A"),
                new StationId("B"),
                LocalDate.parse("2026-07-02"),
                DiscountEntitlement.ADULT
        );

        Candidate<SingleFareValue> defaultCandidate = defaultCandidate(result);
        List<PublicSingleFareTransition> transitions =
                result.transitionsFor(defaultCandidate.qualificationMetadata().get("candidateId"));

        assertEquals(1, transitions.size());
        assertEquals(PublicSingleFareTransitionKind.FORTHCOMING, transitions.get(0).kind());
        assertEquals(LocalDate.parse("2026-09-01"), transitions.get(0).transitionDate());
        assertEquals(Money.ofPence(410), transitions.get(0).value().fare(PeakStatus.PEAK).orElseThrow());
        assertEquals(Money.ofPence(320), transitions.get(0).value().fare(PeakStatus.OFF_PEAK).orElseThrow());
        assertEquals("Station A", result.stationDisplayNames().get(new StationId("A")));
        assertEquals("Station B", result.stationDisplayNames().get(new StationId("B")));
        assertThrows(
                UnsupportedOperationException.class,
                () -> result.stationDisplayNames().put(new StationId("NEW"), "New station")
        );
    }

    @Test
    void includesPreviousValuesOnTransitionBoundaryDate() {
        PublicSingleFareFinderService service = serviceWithPublishedTransitionSnapshots();

        PublicSingleFareResult result = service.querySingleFare(
                new StationId("A"),
                new StationId("B"),
                LocalDate.parse("2026-09-01"),
                DiscountEntitlement.ADULT
        );

        Candidate<SingleFareValue> defaultCandidate = defaultCandidate(result);
        List<PublicSingleFareTransition> transitions =
                result.transitionsFor(defaultCandidate.qualificationMetadata().get("candidateId"));

        assertEquals(Money.ofPence(410), defaultCandidate.value().fare(PeakStatus.PEAK).orElseThrow());
        assertEquals(1, transitions.size());
        assertEquals(PublicSingleFareTransitionKind.PREVIOUS, transitions.get(0).kind());
        assertEquals(LocalDate.parse("2026-09-01"), transitions.get(0).transitionDate());
        assertEquals(Money.ofPence(390), transitions.get(0).value().fare(PeakStatus.PEAK).orElseThrow());
        assertEquals(Money.ofPence(300), transitions.get(0).value().fare(PeakStatus.OFF_PEAK).orElseThrow());
    }

    @Test
    void linkedTramVirtualStationInheritsRailFaresAndUsesStopName() {
        Path fareDataDirectory = directory.resolve("fare-data");
        var legacySnapshot = JsonParser.parseString(FareDataFixtures.BASE_SNAPSHOT).getAsJsonObject();
        legacySnapshot.getAsJsonArray("stations").add(JsonParser.parseString(
                "{\"id\":\"TRAM-P\",\"name\":\"Old tram station\",\"zones\":[4]}"));
        new JsonFareDataSnapshotStore(fareDataDirectory).publish(legacySnapshot.toString());
        JsonGatelineProcessingSettingsRepository settings = new JsonGatelineProcessingSettingsRepository(
                directory.resolve("gatelines.json"));
        settings.save(new GatelineProcessingSettings(new GatelineLinkageSet(List.of(
                new GatelineLinkage("link", new StationId("P"), new StationId("TRAM-P"), true))), Duration.ZERO));
        JsonSurfaceTransportCatalogueRepository catalogue = new JsonSurfaceTransportCatalogueRepository(
                directory.resolve("surface.json"));
        catalogue.upsertTramStop(new TramStopConfiguration("TRAM-P", "Platform Tram Stop", true));
        PublicSingleFareFinderService service = new PublicSingleFareFinderService(
                fareDataDirectory, settings, catalogue);
        LocalDate date = LocalDate.parse("2026-07-02");

        PublicSingleFareResult rail = service.querySingleFare(
                new StationId("A"), new StationId("P"), date, DiscountEntitlement.ADULT);
        PublicSingleFareResult tram = service.querySingleFare(
                new StationId("A"), new StationId("TRAM-P"), date, DiscountEntitlement.ADULT);

        assertEquals(defaultCandidate(rail).value(), defaultCandidate(tram).value());
        assertEquals("Platform Tram Stop", tram.stationDisplayNames().get(new StationId("TRAM-P")));
    }

    private PublicSingleFareFinderService serviceWithPublishedTransitionSnapshots() {
        Path fareDataDirectory = directory.resolve("fare-data");
        JsonFareDataSnapshotStore store = new JsonFareDataSnapshotStore(fareDataDirectory);
        store.publish(FareDataFixtures.BASE_SNAPSHOT);
        store.publish(FareDataFixtures.BASE_SNAPSHOT
                .replace("\"snapshotId\": \"2026-01-01\"", "\"snapshotId\": \"2026-09-01\"")
                .replace("\"validFrom\": \"2026-01-01\"", "\"validFrom\": \"2026-09-01\"")
                .replace("\"amountPence\": 390", "\"amountPence\": 410")
                .replace("\"amountPence\": 300", "\"amountPence\": 320"));
        return new PublicSingleFareFinderService(fareDataDirectory);
    }

    private static Candidate<SingleFareValue> defaultCandidate(PublicSingleFareResult result) {
        assertFalse(result.resolvedResult().candidates().isEmpty());
        return result.resolvedResult().candidates().stream()
                .filter(candidate -> "DEFAULT".equals(candidate.qualificationMetadata().get("routingType")))
                .findFirst()
                .orElseThrow();
    }
}
