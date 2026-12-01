package uk.co.nemoshu.uk_ticketing_mod.testing;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JournaledFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFirmwareStateRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFirmwareTransaction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.web.WebTicketingServlet;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryView;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Automated witnesses for #301, not live taps, command execution or visible-controls persona evidence. */
final class RoundBPassengerWebWitnessTest {
    private static final Instant START = Instant.parse("2026-11-01T12:00:00Z");
    private static final LocalDate DAY = LocalDate.of(2026, 11, 1);
    private static final String TARIFF_SHA256 = "9b7f2d1c95dda052f37b6745e58de552b4aebb86926c64c06f15bba658250572";
    private static final String PRODUCT_ID = "TEST-ONLY-round-b-z1-2-week";

    @TempDir
    Path root;

    private Harness prepare() throws Exception {
        var world = new WorldTicketingDirectory(root);
        var entry = new JsonFareDataSnapshotStore(world.fareDataDirectory())
                .publishStrictAdminSubmission(AudienceTaskFixture.historicalSnapshotJson(LocalDate.of(2026, 10, 30)));
        assertEquals(TARIFF_SHA256, HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(world.fareDataDirectory().resolve(entry.file())))));
        return open(world);
    }

    private Harness open(WorldTicketingDirectory world) {
        var web = new WebTicketingServices(world);
        var taps = new JsonTapRecordRepository(world.tapRecordsDirectory());
        var states = new JsonFirmwareStateRepository(world.firmwareDirectory());
        var transaction = new JsonFirmwareTransaction(JournaledFileStore.forRoot(root),
                web.oysterCardRepository(), web.fulInstructionRepository(), states, taps);
        var firmware = new DefaultTicketValidationFirmware(web.oysterCardRepository(), web.fulInstructionRepository(),
                states, taps, transaction, new DefaultOysterCore(), web.fareFinderCore());
        return new Harness(world, web, taps, firmware);
    }

    @Test
    void b1CompletedJourneyAppearsOnlyAfterTheRailwayDayWithNamesFareAndClosingBalance() throws Exception {
        Harness h = prepare();
        CardNumber card = h.fresh("B1");
        assertEquals("Enter \u00a350.00", h.tap(card, DeviceClass.ENTRY_BARRIER, START).displayText().orElseThrow());
        assertEquals(4305, h.state(card).balance().pence());
        assertEquals("Exit \u00a347.20 (\u00a32.80)", h.tap(card, DeviceClass.EXIT_BARRIER, START.plusSeconds(60))
                .displayText().orElseThrow());
        assertEquals(4720, h.state(card).balance().pence());
        h = open(h.world);
        UUID customer = h.registerAndAssociate(card);
        var customerService = h.web.customerBackOfficeService();
        assertTrue(customerService.history(customer, card, Optional.of("recent"),
                Instant.parse("2026-11-02T04:29:59Z")).items().isEmpty());
        var history = customerService.history(customer, card, Optional.of("recent"),
                Instant.parse("2026-11-02T04:30:00Z"));
        assertEquals(2, history.items().size()); // Opening credit and one completed journey.
        var journeys = history.items().stream().filter(item -> item.journeyCharge().isPresent()).toList();
        assertEquals(1, journeys.size());
        var journey = journeys.get(0);
        assertEquals("Mycelia Isle East Monument Rail Station to Hatfield Underground Station", journey.action());
        assertEquals("\u00a32.80", journey.chargeDisplay());
        assertEquals("\u00a347.20", journey.balanceDisplay());
        assertEquals(DAY, journey.railwayDate());
        assertEquals("Sunday, 01 November 2026", journey.dateLabel());
        var render = WebTicketingServlet.class.getDeclaredMethod("historyRowsFragment", BackOfficeHistoryView.class);
        render.setAccessible(true);
        String html = (String) render.invoke(null, history);
        assertTrue(html.contains("Sunday, 01 November 2026"));
        assertTrue(html.contains(journey.action()));
        assertTrue(html.contains("<strong>\u00a32.80</strong> daily total"));
        assertEquals(Money.ofPence(280), history.dailyTotals().get(DAY));
        assertFalse(journey.capReducedCharge());
        assertFalse(h.state(card).journeyState().orElseThrow().active());
    }

    @Test
    void b2CustomerTopUpStaysPendingUntilCollectionAndIsNotAppliedAgain() throws Exception {
        Harness h = prepare();
        CardNumber card = h.fresh("B2");
        UUID customer = h.registerAndAssociate(card);
        var instruction = h.web.customerBackOfficeService().enqueueTopUp(customer, card, Money.ofPence(1000), START);
        assertEquals(FulInstructionType.TOP_UP, instruction.type());
        assertEquals(5000, h.state(card).balance().pence());
        assertEquals(List.of(instruction), h.web.customerBackOfficeService().summary(customer, card, START).pendingFulInstructions());
        h = open(h.world);
        assertEquals("Enter \u00a360.00", h.tap(card, DeviceClass.ENTRY_BARRIER, START.plusSeconds(60))
                .displayText().orElseThrow());
        assertEquals(5305, h.state(card).balance().pence());
        assertTrue(h.web.fulInstructionRepository().pendingFor(card, START.plusSeconds(61)).isEmpty());
        assertTrue(h.state(card).appliedFulInstructionIds().contains(instruction.instructionId()));
        assertEquals("Exit \u00a357.20 (\u00a32.80)", h.tap(card, DeviceClass.EXIT_BARRIER, START.plusSeconds(120))
                .displayText().orElseThrow());
        assertEquals("Enter \u00a357.20", h.tap(card, DeviceClass.ENTRY_BARRIER, START.plusSeconds(180))
                .displayText().orElseThrow());
        assertEquals(5025, h.state(card).balance().pence());
        assertEquals(1, h.taps.historyFor(card).stream().flatMap(tap -> tap.balanceMovements().stream())
                .filter(movement -> movement.reason().equals("FUL_TOP_UP")).count());
    }

    @Test
    void b2PeakCollectionUsesTheTopUpBeforeTheConfiguredPeakEntryDeposit() throws Exception {
        Harness h = prepare();
        CardNumber card = h.fresh("B2-peak");
        UUID customer = h.registerAndAssociate(card);
        Instant queuedAt = Instant.parse("2026-11-02T08:00:00Z");
        h.web.customerBackOfficeService().enqueueTopUp(customer, card, Money.ofPence(1000), queuedAt);
        assertEquals("Enter \u00a360.00", h.tap(card, DeviceClass.ENTRY_BARRIER, queuedAt.plusSeconds(60))
                .displayText().orElseThrow());
        assertEquals(4970, h.state(card).balance().pence());
        assertEquals(List.of(1000L, -1030L), h.taps.historyFor(card).get(0).balanceMovements().stream()
                .map(movement -> movement.amount().pence()).toList());
        assertEquals("Exit \u00a357.10 (\u00a32.90)", h.tap(card, DeviceClass.EXIT_BARRIER, queuedAt.plusSeconds(120))
                .displayText().orElseThrow());
        assertEquals(5710, h.state(card).balance().pence());
        assertTrue(h.web.fulInstructionRepository().pendingFor(card, queuedAt.plusSeconds(121)).isEmpty());
    }

    @Test
    void b3CommandShapedProductIsCustomerPurchasableAndCollectsOnceWithoutPaygDebit() throws Exception {
        Harness h = prepare();
        CardNumber card = h.fresh("B3");
        // Same record and persisted repository used by the add command; this does not execute Minecraft.
        h.web.travelcardProductRepository().upsert(new TravelcardProductConfiguration(PRODUCT_ID,
                "Zones 1-2 7 days", ZoneSet.fromNumbers(1, 2), Money.ofPence(4500), 7, true));
        h = open(h.world);
        var products = h.web.customerBackOfficeService().availableTravelcardProducts();
        assertEquals(1, products.size());
        assertEquals(PRODUCT_ID, products.get(0).id());
        assertEquals("Zones 1-2 7 days", products.get(0).displayName());
        assertEquals(Money.ofPence(4500), products.get(0).fare());
        h.web.adminBackOfficeService().upsertTravelcardProduct(PRODUCT_ID,
                "TEST ONLY Zones 1-2 7 days", "1,2", "45.00", "7", true);
        products = h.web.customerBackOfficeService().availableTravelcardProducts();
        var options = WebTicketingServlet.class.getDeclaredMethod("customerTravelcardProductOptionsFragment", List.class, String.class);
        options.setAccessible(true);
        String productHtml = (String) options.invoke(null, products, PRODUCT_ID);
        assertTrue(productHtml.contains("TEST ONLY Zones 1-2 7 days - Zones 1-2, 7 days, \u00a345.00"));
        UUID customer = h.registerAndAssociate(card);
        var instruction = h.web.customerBackOfficeService().enqueueTravelcard(customer, card, PRODUCT_ID, DAY, START);
        assertEquals(FulInstructionType.TRAVELCARD_LOAD, instruction.type());
        assertTrue(instruction.amount().isEmpty());
        var entitlement = instruction.travelcard().orElseThrow();
        assertEquals(ZoneSet.fromNumbers(1, 2), entitlement.zoneCoverage());
        assertEquals(DAY, entitlement.validFrom());
        assertEquals(LocalDate.of(2026, 11, 7), entitlement.validUntil());
        assertEquals(5000, h.state(card).balance().pence());
        assertTrue(h.state(card).travelcards().isEmpty());
        assertEquals(List.of(instruction), h.web.fulInstructionRepository().pendingFor(card, START));
        var pending = WebTicketingServlet.class.getDeclaredMethod("pendingFulFragment", List.class, boolean.class);
        pending.setAccessible(true);
        assertTrue(((String) pending.invoke(null, List.of(instruction), false)).contains("01/11/2026 to 07/11/2026"));
        h = open(h.world);
        assertEquals("Enter", h.tap(card, DeviceClass.ENTRY_BARRIER, START.plusSeconds(60))
                .displayText().orElseThrow());
        assertEquals(5000, h.state(card).balance().pence());
        assertEquals(List.of(entitlement), h.state(card).travelcards());
        assertTrue(h.state(card).appliedFulInstructionIds().contains(instruction.instructionId()));
        assertTrue(h.web.fulInstructionRepository().pendingFor(card, START.plusSeconds(61)).isEmpty());
        assertEquals("Exit", h.tap(card, DeviceClass.EXIT_BARRIER, START.plusSeconds(120))
                .displayText().orElseThrow());
        h.tap(card, DeviceClass.ENTRY_BARRIER, START.plusSeconds(180));
        assertEquals(List.of(entitlement), h.state(card).travelcards());
        assertEquals(5000, h.state(card).balance().pence());
        assertEquals(1, h.state(card).appliedFulInstructionIds().size());
        assertTrue(h.web.customerBackOfficeService().summary(customer, card, START.plusSeconds(181))
                .pendingFulInstructions().isEmpty());
    }

    private record Harness(WorldTicketingDirectory world, WebTicketingServices web,
                           JsonTapRecordRepository taps, DefaultTicketValidationFirmware firmware) {
        CardNumber fresh(String id) {
            var card = new CardNumber(id);
            web.oysterCardRepository().save(FirmwareFixtures.card(card, 5000));
            new JsonPomHistoryEventRepository(world.pomHistoryEventsDirectory()).append(
                    PomHistoryEvent.topUp(card, START.minusSeconds(60), Money.ofPence(5000), Optional.of(Money.ofPence(5000)), new StationId("MYE")));
            return card;
        }

        UUID registerAndAssociate(CardNumber card) {
            var customer = web.authService().registerCustomer("roundb", "TEST-ONLY-password-123", START);
            web.customerBackOfficeService().associateCard(customer.customerId(), card.value());
            return customer.customerId();
        }

        OysterCardState state(CardNumber card) { return web.oysterCardRepository().find(card).orElseThrow(); }

        ValidationResult tap(CardNumber card, DeviceClass type, Instant when) {
            String station = type == DeviceClass.ENTRY_BARRIER ? "MYE" : "HAT";
            var result = firmware.processInteraction(new ValidationInteraction(
                    List.of(PresentedTicketingMedium.oyster(card)),
                    FirmwareFixtures.device(type, type + "-" + station, station), when));
            assertEquals(0, result.resultCode());
            return result;
        }
    }
}
