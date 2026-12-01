package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataJsonCodec;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.WebTicketingServer;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Disposable Task 5 history, generated through the production firmware and repositories. */
public final class AudienceHistoryFixture {
    static final CardNumber CARD = new CardNumber("8817702026");

    private AudienceHistoryFixture() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !("seed".equals(args[0]) || "serve".equals(args[0])) || args[1].isBlank()) {
            throw new IllegalArgumentException("usage: seed|serve WORLD_DATA_DIRECTORY");
        }
        WorldTicketingDirectory world = new WorldTicketingDirectory(Path.of(args[1]));
        if ("seed".equals(args[0])) {
            if (Files.exists(world.root())) {
                throw new IllegalStateException("fixture world already exists; use a fresh disposable directory");
            }
            seed(world, new RailwayClock().railwayDate(Instant.now()));
            return;
        }
        WebTicketingServer server = new WebTicketingServer(new WebTicketingServices(world));
        System.out.println(server.start().url());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                server.stop();
            } catch (Exception exception) {
                exception.printStackTrace();
            }
        }));
        Thread.currentThread().join();
    }

    static LocalDate seed(WorldTicketingDirectory world, LocalDate currentRailwayDate) throws Exception {
        world.ensure();
        Path snapshots = world.fareDataDirectory().resolve("snapshots");
        Files.createDirectories(snapshots);
        Files.writeString(snapshots.resolve("2026-01-01.json"),
                new FareDataJsonCodec().encode(FareDataFixtures.snapshot()).toString());

        LocalDate firstDay = currentRailwayDate.minusDays(3)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.WEDNESDAY));
        LocalDate secondDay = firstDay.plusDays(1);
        LocalDate thirdDay = firstDay.plusDays(2);
        TravelcardEntitlement travelcard = new TravelcardEntitlement(
                ZoneSet.fromNumbers(1, 2), secondDay, secondDay);
        FirmwareFixtures.InMemoryFirmwareStore memory = new FirmwareFixtures.InMemoryFirmwareStore();
        memory.putCard(FirmwareFixtures.card(CARD, 10000, List.of(travelcard)));
        DefaultTicketValidationFirmware firmware = new DefaultTicketValidationFirmware(
                memory, memory, memory, memory, memory,
                new DefaultOysterCore(), FirmwareFixtures.fareFinder());

        tap(firmware, FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-first", "A"), at(firstDay, 10, 0));
        tap(firmware, FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-first", "P"), at(firstDay, 10, 20));
        tap(firmware, FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-second", "A"), at(secondDay, 10, 0));
        tap(firmware, FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-second", "B"), at(secondDay, 10, 20));
        tap(firmware, FirmwareFixtures.device(DeviceClass.ENTRY_BARRIER, "entry-third", "A"), at(thirdDay, 9, 35));
        tap(firmware, FirmwareFixtures.device(DeviceClass.EXIT_BARRIER, "exit-third", "P"), at(thirdDay, 9, 55));
        tap(firmware, FirmwareFixtures.bus("one", "one"), at(thirdDay, 11, 0));
        tap(firmware, FirmwareFixtures.bus("two", "two"), at(thirdDay, 12, 10));
        tap(firmware, FirmwareFixtures.bus("three", "three"), at(thirdDay, 13, 20));
        tap(firmware, FirmwareFixtures.bus("four", "four"), at(thirdDay, 14, 30));

        new JsonOysterCardRepository(world.cardsDirectory()).save(memory.find(CARD).orElseThrow());
        JsonTapRecordRepository records = new JsonTapRecordRepository(world.tapRecordsDirectory());
        memory.tapRecords().forEach(records::append);
        if (records.historyFor(CARD).size() != 10) {
            throw new IllegalStateException("Task 5 requires ten persisted firmware taps");
        }

        WebTicketingServices services = new WebTicketingServices(world);
        String username = "history-passenger-" + UUID.randomUUID().toString().substring(0, 8);
        String password = "Demo" + UUID.randomUUID().toString().replace("-", "");
        var customer = services.authService().registerCustomer(username, password, Instant.now());
        services.customerBackOfficeService().associateCard(customer.customerId(), CARD.value());
        Path guide = world.root().resolve("task5-operator.txt");
        Files.writeString(guide, "customer=" + username + "\npassword=" + password
                + "\ncard=" + CARD.value() + "\nfirstDay=" + firstDay + "\nlastDay=" + thirdDay + "\n");
        Files.setPosixFilePermissions(guide,
                Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        System.out.println("Seeded Task 5 in " + world.root() + "; operator details in " + guide);
        return firstDay;
    }

    private static Instant at(LocalDate date, int hour, int minute) {
        return ZonedDateTime.of(date.atTime(hour, minute), RailwayClock.LONDON).toInstant();
    }

    private static void tap(DefaultTicketValidationFirmware firmware, DeviceConfiguration device, Instant time) {
        var result = firmware.processInteraction(new ValidationInteraction(
                List.of(PresentedTicketingMedium.oyster(CARD)), device, time));
        if (!result.accepted()) {
            throw new IllegalStateException("Task 5 tap rejected at " + time + ": " + result);
        }
    }
}
