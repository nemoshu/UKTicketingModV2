package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.PeakStatus;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.service.AdminConfigurationBundleCodec;
import uk.co.nemoshu.uk_ticketing_mod.web.service.PublicSingleFareFinderService;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.file.attribute.PosixFilePermission;
import java.time.LocalDate;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AudienceTaskFixtureTest {
    @TempDir
    Path directory;

    @Test
    void strictlyPublishedExampleExposesBothTaskOneFaresThroughPublicService() {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory);
        LocalDate date = LocalDate.of(2026, 10, 18);

        new JsonFareDataSnapshotStore(world.fareDataDirectory())
                .publishStrictAdminSubmission(AudienceTaskFixture.snapshotJson(date));
        AudienceTaskFixture.verifyPublishedFares(world, date);

        assertEquals(1, new JsonFareDataSnapshotStore(world.fareDataDirectory()).catalogue().size());
    }

    @Test
    void plainNorthernLineControlHasAdultZoneOneFare() {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory);
        LocalDate date = LocalDate.of(2026, 10, 20);
        new JsonFareDataSnapshotStore(world.fareDataDirectory())
                .publishStrictAdminSubmission(AudienceTaskFixture.snapshotJson(date));

        var result = new PublicSingleFareFinderService(world.fareDataDirectory()).querySingleFare(
                new StationId("MYE"), new StationId("HAT"), date, DiscountEntitlement.ADULT);
        var defaultFare = result.resolvedResult().candidates().stream()
                .filter(candidate -> "DEFAULT".equals(candidate.qualificationMetadata().get("routingType")))
                .findFirst().orElseThrow();

        assertEquals(290, defaultFare.value().fare(PeakStatus.PEAK).orElseThrow().pence());
        assertEquals(280, defaultFare.value().fare(PeakStatus.OFF_PEAK).orElseThrow().pence());
    }

    @Test
    void seededWorldExportsACompleteTaskTenConfigurationBundle() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory.resolve("new-world"));
        AudienceTaskFixture.seed(world, LocalDate.of(2026, 10, 18));

        String export = new WebTicketingServices(world).adminConfigurationBundleService().exportBundle(Instant.now());
        var decoded = new AdminConfigurationBundleCodec().decode(export);

        assertTrue(decoded.accepted(), () -> decoded.messages().toString());
        var bundle = decoded.value().orElseThrow();
        assertEquals(1, bundle.administratorAccounts().orElseThrow().size());
        assertEquals(1, bundle.fareDataSnapshots().orElseThrow().size());
        assertTrue(bundle.travelcardProducts().isPresent());
        assertTrue(bundle.concessionClasses().isPresent());
        assertTrue(bundle.busRoutes().isPresent());
        assertTrue(bundle.tramStops().isPresent());
        assertTrue(bundle.validationDevices().isPresent());
        assertTrue(bundle.gatelineSettings().isPresent());
    }

    @Test
    void taskSevenModeSeedsAnOpenDraftWithTheCheckedStartingFare() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory.resolve("task-seven-world"));
        var draft = AudienceTaskFixture.seedTask7(world, LocalDate.of(2026, 10, 19));

        assertEquals("Audience Task 7 fare draft", draft.displayName());
        assertTrue(new WebTicketingServices(world).adminFareDataDraftService().draft(draft.draftId()).isPresent());
        Path operatorGuide = world.root().resolve("task7-operator.txt");
        assertTrue(Files.readString(operatorGuide).contains("draftId=" + draft.draftId()));
        assertTrue(Files.readString(operatorGuide).contains("previewOriginName=Moorthorpe Rail Station"));
        assertEquals(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
                Files.getPosixFilePermissions(operatorGuide));
    }

    @Test
    void taskTwoModeReservesThePersonaUsernameWithoutPublishingItsPassword() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory.resolve("task-two-world"));
        String taken = AudienceTaskFixture.seedTask2(world, LocalDate.of(2026, 10, 19));

        assertTrue(new JsonWebCustomerAccountRepository(world.webCustomersFile())
                .findByUsername(taken).isPresent());
        Path guide = world.root().resolve("task2-operator.txt");
        assertEquals("takenUsername=" + taken + "\n", Files.readString(guide));
        assertEquals(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
                Files.getPosixFilePermissions(guide));
    }

    @Test
    void taskNineModeSeedsAnActiveCardForTheAdministrator() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory.resolve("task-nine-world"));
        var cardNumber = AudienceTaskFixture.seedTask9(world, LocalDate.of(2026, 10, 19));

        var card = new JsonOysterCardRepository(world.cardsDirectory()).find(cardNumber).orElseThrow();
        assertTrue(!card.terminated());
        Path guide = world.root().resolve("task9-operator.txt");
        assertTrue(Files.readString(guide).contains("adminCardPath=/admin/cards/" + cardNumber.value()));
        assertEquals(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
                Files.getPosixFilePermissions(guide));
    }
}
