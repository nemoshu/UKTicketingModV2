package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.LocalDate;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class AudienceHistoryFixtureTest {
    @TempDir
    Path directory;

    @Test
    void seedsRecentOrdinaryExtensionAndCapReducedHistoryWithLinkedCustomer() throws Exception {
        WorldTicketingDirectory world = new WorldTicketingDirectory(directory.resolve("history-world"));
        LocalDate firstDay = AudienceHistoryFixture.seed(world, LocalDate.of(2026, 10, 19));
        assertEquals(LocalDate.of(2026, 10, 14), firstDay);

        var records = new JsonTapRecordRepository(world.tapRecordsDirectory())
                .historyFor(AudienceHistoryFixture.CARD);
        assertEquals(10, records.size());
        assertTrue(records.stream().flatMap(record -> record.fareAssessments().stream())
                .anyMatch(assessment -> assessment.outsideTravelcardCharge().pence() > 0));
        assertTrue(records.stream().flatMap(record -> record.fareAssessments().stream())
                .anyMatch(assessment -> assessment.capReducedCharge()));

        Path guide = world.root().resolve("task5-operator.txt");
        String[] values = Files.readString(guide).split("\n");
        String username = values[0].substring("customer=".length());
        String password = values[1].substring("password=".length());
        var customer = new WebTicketingServices(world).authService()
                .loginCustomer(username, password).orElseThrow();
        assertTrue(customer.associatedCards().contains(AudienceHistoryFixture.CARD));
        assertEquals(Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE),
                Files.getPosixFilePermissions(guide));
    }
}
