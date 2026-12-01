package uk.co.nemoshu.uk_ticketing_mod.web.customer;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.TravelcardLoadPreflight;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebCustomerAccount;
import uk.co.nemoshu.uk_ticketing_mod.web.display.DisplaySurface;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class CustomerBackOfficeService {
    private static final List<Money> TOP_UP_OPTIONS = List.of(
            Money.ofPence(500),
            Money.ofPence(1000),
            Money.ofPence(2000),
            Money.ofPence(4000),
            Money.ofPence(5000)
    );

    private final JsonWebCustomerAccountRepository customerRepository;
    private final JsonOysterCardRepository cardRepository;
    private final JsonFulInstructionRepository fulInstructionRepository;
    private final JsonTravelcardProductRepository travelcardProductRepository;
    private final JsonTapRecordRepository tapRecordRepository;
    private final JsonPomHistoryEventRepository pomHistoryEventRepository;
    private final BackOfficeJourneyHistoryProjector historyProjector;
    private final BackOfficeHistoryPeriods historyPeriods;
    private final TravelcardLoadPreflight travelcardLoadPreflight = new TravelcardLoadPreflight();

    public CustomerBackOfficeService(
            JsonWebCustomerAccountRepository customerRepository,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonTapRecordRepository tapRecordRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository,
            RailwayClock clock
    ) {
        this(
                customerRepository,
                cardRepository,
                fulInstructionRepository,
                travelcardProductRepository,
                tapRecordRepository,
                pomHistoryEventRepository,
                clock,
                LocationDisplayNameResolver.raw()
        );
    }

    public CustomerBackOfficeService(
            JsonWebCustomerAccountRepository customerRepository,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonTapRecordRepository tapRecordRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository,
            RailwayClock clock,
            LocationDisplayNameResolver locationDisplayNameResolver
    ) {
        this.customerRepository = customerRepository;
        this.cardRepository = cardRepository;
        this.fulInstructionRepository = fulInstructionRepository;
        this.travelcardProductRepository = travelcardProductRepository;
        this.tapRecordRepository = tapRecordRepository;
        this.pomHistoryEventRepository = pomHistoryEventRepository;
        this.historyProjector = new BackOfficeJourneyHistoryProjector(
                clock,
                locationDisplayNameResolver,
                DisplaySurface.CUSTOMER_WEBVIEW
        );
        this.historyPeriods = new BackOfficeHistoryPeriods(clock);
    }

    public List<Money> topUpOptions() {
        return TOP_UP_OPTIONS;
    }

    public List<CardNumber> associatedCards(UUID customerId) {
        return customer(customerId).associatedCards().stream()
                .sorted(Comparator.comparing(CardNumber::value))
                .toList();
    }

    public WebCustomerAccount associateCard(UUID customerId, String cardNumberText) {
        WebCustomerAccount customer = customer(customerId);
        CardNumber cardNumber = new CardNumber(cardNumberText);
        if (cardRepository.find(cardNumber).isEmpty()) {
            throw new IllegalArgumentException("Card number is not recognised.");
        }
        Set<CardNumber> associatedCards = new LinkedHashSet<>(customer.associatedCards());
        associatedCards.add(cardNumber);
        WebCustomerAccount updated = new WebCustomerAccount(
                customer.customerId(),
                customer.username(),
                customer.credential(),
                associatedCards,
                customer.disabled(),
                customer.createdAt()
        );
        customerRepository.upsert(updated);
        return updated;
    }

    public CustomerCardSummary summary(UUID customerId, CardNumber cardNumber, Instant now) {
        OysterCardState cardState = requireAssociatedCard(customerId, cardNumber);
        return new CustomerCardSummary(
                cardState,
                fulInstructionRepository.pendingFor(cardNumber, now),
                fulInstructionRepository.failuresFor(cardNumber)
        );
    }

    public FulInstruction enqueueTopUp(UUID customerId, CardNumber cardNumber, Money amount, Instant now) {
        requireAssociatedCard(customerId, cardNumber);
        if (!TOP_UP_OPTIONS.contains(amount)) {
            throw new IllegalArgumentException("Top-up amount is not available.");
        }
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("web-top-up-" + UUID.randomUUID()),
                cardNumber,
                FulInstructionType.TOP_UP,
                Optional.of(amount),
                Optional.empty(),
                now
        );
        fulInstructionRepository.enqueue(instruction);
        return instruction;
    }

    public FulInstruction enqueueTravelcard(
            UUID customerId,
            CardNumber cardNumber,
            String productId,
            LocalDate validFrom,
            Instant now
    ) {
        OysterCardState cardState = requireAssociatedCard(customerId, cardNumber);
        TravelcardProductConfiguration product = travelcardProductRepository.findAvailable(productId)
                .orElseThrow(() -> new IllegalArgumentException("Travelcard product is not available."));
        TravelcardEntitlement entitlement = product.entitlementStarting(validFrom);
        travelcardLoadPreflight.requireContiguousCoverage(
                cardState.travelcards(),
                fulInstructionRepository.pendingFor(cardNumber, now),
                entitlement
        );
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("web-travelcard-" + UUID.randomUUID()),
                cardNumber,
                FulInstructionType.TRAVELCARD_LOAD,
                Optional.empty(),
                Optional.of(entitlement),
                now
        );
        fulInstructionRepository.enqueue(instruction);
        return instruction;
    }

    public List<TravelcardProductConfiguration> availableTravelcardProducts() {
        return travelcardProductRepository.availableProducts();
    }

    public BackOfficeHistoryView history(
            UUID customerId,
            CardNumber cardNumber,
            Optional<String> selectedPeriodId,
            Instant now
    ) {
        return history(customerId, cardNumber, selectedPeriodId, Optional.empty(), Optional.empty(), now);
    }

    public BackOfficeHistoryView history(
            UUID customerId,
            CardNumber cardNumber,
            Optional<String> selectedPeriodId,
            Optional<LocalDate> from,
            Optional<LocalDate> until,
            Instant now
    ) {
        requireAssociatedCard(customerId, cardNumber);
        BackOfficeHistoryView emptyView = selectedPeriodId.filter("custom"::equals).isPresent()
                && (from.isPresent() || until.isPresent())
                ? historyPeriods.customView(from.orElse(null), until.orElse(null), now)
                : historyPeriods.emptyView(selectedPeriodId, now);
        BackOfficeHistoryPeriod selectedPeriod = emptyView.selectedPeriod();
        return BackOfficeHistoryView.fromCompleteHistory(
                emptyView.periods(),
                selectedPeriod,
                historyProjector.project(
                        pomHistoryEventRepository.recentFor(cardNumber, Integer.MAX_VALUE),
                        tapRecordRepository.historyFor(cardNumber)
                )
        );
    }

    private OysterCardState requireAssociatedCard(UUID customerId, CardNumber cardNumber) {
        WebCustomerAccount customer = customer(customerId);
        if (!customer.associatedCards().contains(cardNumber)) {
            throw new IllegalArgumentException("Card is not associated with this customer.");
        }
        return cardRepository.find(cardNumber)
                .orElseThrow(() -> new IllegalArgumentException("Card number is not recognised."));
    }

    private WebCustomerAccount customer(UUID customerId) {
        WebCustomerAccount customer = customerRepository.findById(customerId)
                .orElseThrow(() -> new IllegalArgumentException("Customer session is no longer valid."));
        if (customer.disabled()) {
            throw new IllegalArgumentException("Customer account is disabled.");
        }
        return customer;
    }
}
