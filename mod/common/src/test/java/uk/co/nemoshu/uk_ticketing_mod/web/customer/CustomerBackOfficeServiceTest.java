package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryEvent;
import uk.co.nemoshu.uk_ticketing_mod.testing.FirmwareFixtures;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordHasher;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CustomerBackOfficeServiceTest {
    private static final CardNumber CARD_NUMBER = new CardNumber("card-1");
    private static final Instant NOW = Instant.parse("2026-06-29T10:00:00Z");

    @TempDir
    private Path directory;

    @Test
    void cardOperationsRequireAssociation() {
        Fixture fixture = fixture();

        assertThrows(IllegalArgumentException.class,
                () -> fixture.service.summary(fixture.customer.customerId(), CARD_NUMBER, NOW));

        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());

        assertEquals(CARD_NUMBER, fixture.service.summary(fixture.customer.customerId(), CARD_NUMBER, NOW).cardNumber());
    }

    @Test
    void topUpQueuesFulWithoutMutatingCardBalance() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());

        fixture.service.enqueueTopUp(fixture.customer.customerId(), CARD_NUMBER, Money.ofPence(1000), NOW);

        assertEquals(Money.ofPence(2500), fixture.cardRepository.find(CARD_NUMBER).orElseThrow().balance());
        List<FulInstruction> pending = fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(1));
        assertEquals(1, pending.size());
        assertEquals(FulInstructionType.TOP_UP, pending.get(0).type());
        assertEquals(Money.ofPence(1000), pending.get(0).amount().orElseThrow());
    }

    @Test
    void travelcardLoadQueuesFulFromConfiguredProduct() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());
        fixture.travelcardProductRepository.upsert(new TravelcardProductConfiguration(
                "z1_2_week",
                "Zones 1-2 weekly",
                ZoneSet.fromNumbers(1, 2),
                Money.ofPence(4520),
                7,
                true
        ));

        fixture.service.enqueueTravelcard(
                fixture.customer.customerId(),
                CARD_NUMBER,
                "z1_2_week",
                LocalDate.parse("2026-07-01"),
                NOW
        );

        FulInstruction instruction = fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(1)).get(0);
        assertEquals(FulInstructionType.TRAVELCARD_LOAD, instruction.type());
        assertEquals(LocalDate.parse("2026-07-01"), instruction.travelcard().orElseThrow().validFrom());
        assertEquals(LocalDate.parse("2026-07-07"), instruction.travelcard().orElseThrow().validUntil());
    }

    @Test
    void rejectsTravelcardThatIsNotContiguousWithLoadedCoverageWithoutEnqueueing() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());
        fixture.cardRepository.save(withTravelcards(
                fixture.cardRepository.find(CARD_NUMBER).orElseThrow(),
                new TravelcardEntitlement(
                        ZoneSet.fromNumbers(1, 2),
                        LocalDate.parse("2026-07-01"),
                        LocalDate.parse("2026-07-07")
                )
        ));
        upsertProduct(fixture, "z5_6_week", ZoneSet.fromNumbers(5, 6));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                fixture.service.enqueueTravelcard(
                        fixture.customer.customerId(), CARD_NUMBER, "z5_6_week", LocalDate.parse("2026-07-01"), NOW
                ));

        assertEquals(
                "Travelcard zones must remain contiguous with Travelcards already loaded or pending.",
                exception.getMessage()
        );
        assertTrue(fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(1)).isEmpty());
    }

    @Test
    void rejectsSecondTravelcardThatIsNotContiguousWithPendingLoad() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());
        upsertProduct(fixture, "z1_2_week", ZoneSet.fromNumbers(1, 2));
        upsertProduct(fixture, "z5_6_week", ZoneSet.fromNumbers(5, 6));
        fixture.service.enqueueTravelcard(
                fixture.customer.customerId(), CARD_NUMBER, "z1_2_week", LocalDate.parse("2026-07-01"), NOW
        );

        assertThrows(IllegalArgumentException.class, () -> fixture.service.enqueueTravelcard(
                fixture.customer.customerId(), CARD_NUMBER, "z5_6_week", LocalDate.parse("2026-07-01"), NOW.plusSeconds(1)
        ));

        List<FulInstruction> pending = fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(2));
        assertEquals(1, pending.size());
        assertEquals(ZoneSet.fromNumbers(1, 2), pending.get(0).travelcard().orElseThrow().zoneCoverage());
    }

    @Test
    void acceptsTravelcardContiguousWithPendingLoad() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());
        upsertProduct(fixture, "z1_2_week", ZoneSet.fromNumbers(1, 2));
        upsertProduct(fixture, "z3_4_week", ZoneSet.fromNumbers(3, 4));
        fixture.service.enqueueTravelcard(
                fixture.customer.customerId(), CARD_NUMBER, "z1_2_week", LocalDate.parse("2026-07-01"), NOW
        );

        fixture.service.enqueueTravelcard(
                fixture.customer.customerId(), CARD_NUMBER, "z3_4_week", LocalDate.parse("2026-07-01"), NOW.plusSeconds(1)
        );

        assertEquals(2, fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(2)).size());
    }

    @Test
    void rejectsUnavailableTopUpAmounts() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());

        assertThrows(IllegalArgumentException.class,
                () -> fixture.service.enqueueTopUp(fixture.customer.customerId(), CARD_NUMBER, Money.ofPence(1234), NOW));
        assertTrue(fixture.fulRepository.pendingFor(CARD_NUMBER, NOW.plusSeconds(1)).isEmpty());
    }

    @Test
    void eightWeekHistoryEndsBeforeTheCurrentRailwayDay() {
        Fixture fixture = fixture();
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());
        Instant currentRailwayDayStart = Instant.parse("2026-06-29T03:30:00Z");
        Instant boundary = currentRailwayDayStart.minus(Duration.ofDays(56));
        Instant beforeBoundary = boundary.minusNanos(1);
        Instant immediatelyBeforeCurrentDay = currentRailwayDayStart.minusNanos(1);
        Instant currentDay = currentRailwayDayStart;
        fixture.pomHistoryEventRepository.append(PomHistoryEvent.topUp(
                CARD_NUMBER, beforeBoundary, Money.ofPence(100), new StationId("A")
        ));
        fixture.pomHistoryEventRepository.append(PomHistoryEvent.topUp(
                CARD_NUMBER, boundary, Money.ofPence(200), new StationId("A")
        ));
        fixture.pomHistoryEventRepository.append(PomHistoryEvent.topUp(
                CARD_NUMBER, immediatelyBeforeCurrentDay, Money.ofPence(300), new StationId("A")
        ));
        fixture.pomHistoryEventRepository.append(PomHistoryEvent.topUp(
                CARD_NUMBER, currentDay, Money.ofPence(400), new StationId("A")
        ));

        BackOfficeHistoryView history = fixture.service.history(
                fixture.customer.customerId(), CARD_NUMBER, Optional.of("eight-weeks"), NOW
        );

        assertEquals(List.of(immediatelyBeforeCurrentDay, boundary), history.items().stream()
                .map(BackOfficeHistoryItem::occurredAt)
                .toList());
    }

    @Test
    void customHistoryFiltersAtRailwayDayBoundariesAndStillRequiresAssociation() {
        Fixture fixture = fixture();
        java.time.LocalDate date = java.time.LocalDate.parse("2026-06-28");
        Instant start = Instant.parse("2026-06-28T03:30:00Z");
        Instant end = Instant.parse("2026-06-29T03:30:00Z");
        for (Instant at : List.of(start.minusNanos(1), start, end.minusNanos(1), end)) {
            fixture.pomHistoryEventRepository.append(PomHistoryEvent.topUp(CARD_NUMBER, at,
                    Money.ofPence(100), new StationId("A")));
        }
        assertThrows(IllegalArgumentException.class, () -> fixture.service.history(
                fixture.customer.customerId(), CARD_NUMBER, Optional.of("custom"), Optional.of(date), Optional.of(date), NOW));
        fixture.service.associateCard(fixture.customer.customerId(), CARD_NUMBER.value());
        var history = fixture.service.history(fixture.customer.customerId(), CARD_NUMBER,
                Optional.of("custom"), Optional.of(date), Optional.of(date), NOW);
        assertEquals("custom", history.selectedPeriod().periodId());
        assertEquals(List.of(end.minusNanos(1), start), history.items().stream().map(BackOfficeHistoryItem::occurredAt).toList());
    }

    private Fixture fixture() {
        JsonWebCustomerAccountRepository customerRepository = new JsonWebCustomerAccountRepository(directory.resolve("web/customers.json"));
        WebCustomerAccount customer = new WebCustomerAccount(
                UUID.randomUUID(),
                "alice",
                new PasswordHasher().hash("password123"),
                Set.of(),
                false,
                NOW
        );
        customerRepository.upsert(customer);

        JsonOysterCardRepository cardRepository = new JsonOysterCardRepository(directory.resolve("cards"));
        cardRepository.save(FirmwareFixtures.card(CARD_NUMBER, 2500));
        JsonFulInstructionRepository fulRepository = new JsonFulInstructionRepository(directory.resolve("ful"));
        JsonTravelcardProductRepository travelcardProductRepository =
                new JsonTravelcardProductRepository(directory.resolve("admin/travelcard-products.json"));
        JsonPomHistoryEventRepository pomHistoryEventRepository =
                new JsonPomHistoryEventRepository(directory.resolve("pom-history-events"));
        CustomerBackOfficeService service = new CustomerBackOfficeService(
                customerRepository,
                cardRepository,
                fulRepository,
                travelcardProductRepository,
                new JsonTapRecordRepository(directory.resolve("tap-records")),
                pomHistoryEventRepository,
                new RailwayClock()
        );
        return new Fixture(
                service, customer, cardRepository, fulRepository, travelcardProductRepository,
                pomHistoryEventRepository
        );
    }

    private static void upsertProduct(Fixture fixture, String id, ZoneSet zones) {
        fixture.travelcardProductRepository.upsert(new TravelcardProductConfiguration(
                id,
                id,
                zones,
                Money.ofPence(4520),
                7,
                true
        ));
    }

    private static OysterCardState withTravelcards(
            OysterCardState state,
            TravelcardEntitlement travelcard
    ) {
        return new OysterCardState(
                state.cardNumber(),
                state.internalId(),
                state.balance(),
                state.terminated(),
                state.concessionEntitlement(),
                List.of(travelcard),
                state.journeyState(),
                state.capLedgers(),
                state.hopperState(),
                state.appliedFulInstructionIds(),
                state.lastSuccessfulTap(),
                state.lastTransaction()
        );
    }

    private record Fixture(
            CustomerBackOfficeService service,
            WebCustomerAccount customer,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository
    ) {
    }
}
