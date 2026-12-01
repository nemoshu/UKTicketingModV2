package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumberGenerator;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.TravelcardEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareTapRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.HopperState;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.OysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter.MinecraftCardItemAdapter;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModItems;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.presentation.UkDateDisplay;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class MinecraftPomService {
    private static final int POM_HISTORY_SCAN_LIMIT = 64;
    private static final Map<String, Money> TOP_UP_PRESETS = Map.of(
            "top_up_500", Money.ofPence(500),
            "top_up_1000", Money.ofPence(1000),
            "top_up_1500", Money.ofPence(1500),
            "top_up_2000", Money.ofPence(2000),
            "top_up_3000", Money.ofPence(3000),
            "top_up_5000", Money.ofPence(5000),
            "top_up_6000", Money.ofPence(6000),
            "top_up_8500", Money.ofPence(8500)
    );

    private final OysterCardRepository oysterCardRepository;
    private final JsonTapRecordRepository tapRecordRepository;
    private final PomHistoryEventRepository pomHistoryEventRepository;
    private final JsonTravelcardProductRepository travelcardProductRepository;
    private final JsonConcessionClassRepository concessionClassRepository;
    private final MinecraftCardItemAdapter cardItemAdapter;
    private final CardNumberGenerator cardNumberGenerator;
    private final PomJourneyHistoryProjector historyProjector;

    public MinecraftPomService(
            OysterCardRepository oysterCardRepository,
            JsonTapRecordRepository tapRecordRepository,
            PomHistoryEventRepository pomHistoryEventRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            MinecraftCardItemAdapter cardItemAdapter,
            CardNumberGenerator cardNumberGenerator,
            LocationDisplayNameResolver locationResolver
    ) {
        this.oysterCardRepository = oysterCardRepository;
        this.tapRecordRepository = tapRecordRepository;
        this.pomHistoryEventRepository = pomHistoryEventRepository;
        this.travelcardProductRepository = travelcardProductRepository;
        this.concessionClassRepository = concessionClassRepository;
        this.cardItemAdapter = cardItemAdapter;
        this.cardNumberGenerator = cardNumberGenerator;
        this.historyProjector = new PomJourneyHistoryProjector(locationResolver);
    }

    public static List<PomSnapshot.TravelcardProductOption> travelcardProductOptions(List<TravelcardProductConfiguration> products) {
        return products.stream()
                .map(product -> new PomSnapshot.TravelcardProductOption(
                        product.id(),
                        product.displayName(),
                        PomMoneyFormatter.pounds(product.fare())
                                + ", " + PomZoneRangeFormatter.format(product.zoneCoverage().numbers())
                                + ", " + product.validityDays() + " days"
                ))
                .toList();
    }

    public static List<PomSnapshot.ConcessionClassOption> concessionClassOptions(List<ConcessionClassConfiguration> concessionClasses) {
        return concessionClasses.stream()
                .map(concessionClass -> new PomSnapshot.ConcessionClassOption(
                        concessionClass.id(),
                        concessionClass.displayName(),
                        concessionClass.validityDays()
                                .map(days -> days + " days")
                                .orElse("no expiry")
                ))
                .toList();
    }

    public PomSnapshot openSnapshot(Player player) {
        boolean administrator = player != null && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
        Optional<CardNumber> cardNumber = player == null
                ? Optional.empty()
                : cardItemAdapter.readCardNumber(player.getMainHandItem());
        Optional<OysterCardState> cardState = cardNumber.flatMap(oysterCardRepository::find);
        return new PomSnapshot(
                cardState.isPresent() ? PomView.CARD_HOME : PomView.NO_CARD_MAIN,
                Optional.empty(),
                cardState.isPresent(),
                cardNumber.filter(ignored -> cardState.isPresent()),
                cardState.map(state -> PomMoneyFormatter.pounds(state.balance())).orElse(""),
                cardState.map(state -> currentTravelcardLabels(state.travelcards(), new RailwayClock().railwayDate(Instant.now())))
                        .orElse(List.of()),
                cardState.map(state -> concessionLabel(state.concessionEntitlement())).orElse(""),
                travelcardProductOptions(travelcardProductRepository.availableProducts()),
                Optional.empty(),
                concessionClassOptions(concessionClassRepository.availableClasses()),
                administrator,
                List.of()
        );
    }

    public PomOperationResult issueCard(Player player, Money openingBalance, StationId station) {
        if (player == null) {
            return PomOperationResult.failure("Only players can issue Nautilus Cards.");
        }
        if (station == null) {
            return PomOperationResult.failure("Machine unavailable: station has not been configured.");
        }
        ItemStack stack = issueCardStack(openingBalance, station);
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false, net.minecraft.util.Prediction.SERVER_ONLY);
        }
        return PomOperationResult.success("Issued Nautilus Card with " + PomMoneyFormatter.pounds(openingBalance) + ".", openSnapshot(player));
    }

    public PomOperationResult issueCard(Player player, String topUpPresetId, StationId station) {
        Optional<Money> amount = topUpPreset(topUpPresetId);
        if (amount.isEmpty()) {
            return PomOperationResult.failure("Select a valid preset top-up amount.", openSnapshot(player));
        }
        return issueCard(player, amount.get(), station);
    }

    public ItemStack issueCardStack(Money openingBalance, StationId station) {
        CardNumber cardNumber = issueCardState(openingBalance, station);
        return cardItemAdapter.writeCardNumber(new ItemStack(ModItems.OYSTER_CARD), cardNumber);
    }

    CardNumber issueCardState(Money openingBalance, StationId station) {
        if (station == null) {
            throw new IllegalArgumentException("Card issuance requires its station");
        }
        CardNumber cardNumber = nextAvailableCardNumber();
        oysterCardRepository.save(newCardState(cardNumber, openingBalance));
        if (openingBalance.pence() > 0) {
            pomHistoryEventRepository.append(PomHistoryEvent.topUp(
                    cardNumber, Instant.now(), openingBalance, Optional.of(openingBalance), station));
        }
        return cardNumber;
    }

    public PomOperationResult showBalance(ItemStack stack) {
        Optional<OysterCardState> cardState = findCard(stack);
        return cardState
                .map(state -> PomOperationResult.success(appendCurrentTravelcards(
                        "Balance " + PomMoneyFormatter.pounds(state.balance()) + ".",
                        state.travelcards(), new RailwayClock().railwayDate(Instant.now()))))
                .orElseGet(() -> PomOperationResult.failure("Present one issued Nautilus Card in the main hand."));
    }

    static String appendCurrentTravelcards(String message, List<TravelcardEntitlement> travelcards,
                                            LocalDate railwayDate) {
        String labels = String.join("; ", currentTravelcardLabels(travelcards, railwayDate));
        return labels.isEmpty() ? message : message + " " + labels + ".";
    }

    static List<String> currentTravelcardLabels(List<TravelcardEntitlement> travelcards, LocalDate railwayDate) {
        return travelcards.stream()
                .filter(travelcard -> !travelcard.validUntil().isBefore(railwayDate))
                .map(travelcard -> {
                    return PomZoneRangeFormatter.format(travelcard.zoneCoverage().numbers())
                            + " until " + UkDateDisplay.date(travelcard.validUntil());
                })
                .toList();
    }

    public PomOperationResult showHistory(Player player) {
        ItemStack stack = player.getMainHandItem();
        Optional<CardNumber> cardNumber = cardItemAdapter.readCardNumber(stack);
        if (cardNumber.isEmpty()) {
            return PomOperationResult.failure("Present one issued Nautilus Card in the main hand.", openSnapshot(player));
        }
        Optional<OysterCardState> cardState = oysterCardRepository.find(cardNumber.get());
        if (cardState.isEmpty()) {
            return PomOperationResult.failure("Card state was not found for " + cardNumber.get().value() + ".", openSnapshot(player));
        }
        List<FirmwareTapRecord> records = tapRecordRepository.historyFor(cardNumber.get());
        List<PomHistoryEvent> events = pomHistoryEventRepository.recentFor(cardNumber.get(), POM_HISTORY_SCAN_LIMIT);
        List<PomHistoryRow> rows = historyProjector.project(events, records, cardState.get().journeyState());
        PomSnapshot snapshot = openSnapshot(player).withJourneyHistory(rows);
        return PomOperationResult.success(rows.isEmpty() ? "No journey history on this card." : "Showing recent journey history.", snapshot);
    }

    public PomOperationResult topUp(ItemStack stack, Money amount) {
        if (amount == null || amount.pence() <= 0) {
            return PomOperationResult.failure("Top-up amount must be positive.");
        }
        return mutate(stack, state -> withBalance(state, state.balance().plus(amount)),
                state -> "Added " + format(amount) + ". Balance " + format(state.balance()) + ".");
    }

    public PomOperationResult topUp(Player player, String topUpPresetId, StationId station) {
        if (station == null) {
            return PomOperationResult.failure("Machine unavailable: station has not been configured.");
        }
        Optional<Money> amount = topUpPreset(topUpPresetId);
        if (amount.isEmpty()) {
            return PomOperationResult.failure("Select a valid preset top-up amount.", openSnapshot(player));
        }
        PomOperationResult result = mutate(player.getMainHandItem(), state -> withBalance(state, state.balance().plus(amount.get())),
                state -> "Added " + PomMoneyFormatter.pounds(amount.get()) + ". Balance " + PomMoneyFormatter.pounds(state.balance()) + ".");
        if (result.success()) {
            Optional<Money> resultingBalance = findCard(player.getMainHandItem()).map(OysterCardState::balance);
            cardItemAdapter.readCardNumber(player.getMainHandItem())
                    .ifPresent(cardNumber -> pomHistoryEventRepository.append(
                            PomHistoryEvent.topUp(cardNumber, Instant.now(), amount.get(), resultingBalance, station)
                    ));
            return PomOperationResult.success(result.displayText(), openSnapshot(player));
        }
        return PomOperationResult.failure(result.displayText(), openSnapshot(player));
    }

    public PomOperationResult refund(ItemStack stack, Money amount, boolean authorised) {
        if (!authorised) {
            return PomOperationResult.failure("Refund requires operator permission.");
        }
        if (amount == null || amount.pence() <= 0) {
            return PomOperationResult.failure("Refund amount must be positive.");
        }
        return mutate(stack, state -> {
            Money balance = state.balance().minus(amount);
            if (balance.isNegative()) {
                throw new IllegalArgumentException("Refund exceeds balance.");
            }
            return withBalance(state, balance);
        }, state -> appendCurrentTravelcards(
                "Refunded " + format(amount) + ". Balance " + format(state.balance()) + ".",
                state.travelcards(), new RailwayClock().railwayDate(Instant.now())));
    }

    public PomOperationResult refund(Player player, String decimalPoundsText) {
        if (player == null || !player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            return PomOperationResult.failure("Refund requires operator permission.", openSnapshot(player));
        }
        Money amount;
        try {
            amount = PomMoneyFormatter.parseDecimalPounds(decimalPoundsText);
        } catch (IllegalArgumentException exception) {
            return PomOperationResult.failure(exception.getMessage(), openSnapshot(player).withView(PomView.REFUND));
        }
        PomOperationResult result = mutate(player.getMainHandItem(), state -> {
            Money balance = state.balance().minus(amount);
            if (balance.isNegative()) {
                throw new IllegalArgumentException("Refund exceeds balance.");
            }
            return withBalance(state, balance);
        }, state -> appendCurrentTravelcards(
                "Refunded " + PomMoneyFormatter.pounds(amount) + ". Balance " + PomMoneyFormatter.pounds(state.balance()) + ".",
                state.travelcards(), new RailwayClock().railwayDate(Instant.now())));
        if (result.success()) {
            Optional<Money> resultingBalance = findCard(player.getMainHandItem()).map(OysterCardState::balance);
            cardItemAdapter.readCardNumber(player.getMainHandItem())
                    .ifPresent(cardNumber -> pomHistoryEventRepository.append(
                            PomHistoryEvent.refund(cardNumber, Instant.now(), amount, resultingBalance)
                    ));
            return PomOperationResult.success(result.displayText(), openSnapshot(player).withView(PomView.ADMIN_DASHBOARD));
        }
        return PomOperationResult.failure(result.displayText(), openSnapshot(player).withView(PomView.REFUND));
    }

    public PomOperationResult loadTravelcard(ItemStack stack, TravelcardEntitlement travelcard) {
        if (travelcard == null) {
            return PomOperationResult.failure("Travelcard details are invalid.");
        }
        return mutate(stack, state -> withTravelcard(state, travelcard),
                state -> "Loaded Travelcard for " + PomZoneRangeFormatter.format(travelcard.zoneCoverage().numbers())
                        + " until " + UkDateDisplay.date(travelcard.validUntil()) + ".");
    }

    public PomOperationResult previewTravelcardProduct(Player player, PomScreenHandler handler, String productId) {
        handler.clearPendingTravelcardQuote();
        Optional<CardNumber> cardNumber = cardItemAdapter.readCardNumber(player.getMainHandItem());
        if (cardNumber.isEmpty() || oysterCardRepository.find(cardNumber.get()).isEmpty()) {
            return PomOperationResult.failure("Present one issued Nautilus Card in the main hand.",
                    openSnapshot(player).withView(PomView.TRAVELCARD_PRODUCTS));
        }
        Optional<TravelcardProductConfiguration> product = travelcardProductRepository.findAvailable(productId);
        if (product.isEmpty()) {
            return PomOperationResult.failure("Travelcard product is no longer available.",
                    openSnapshot(player).withView(PomView.TRAVELCARD_PRODUCTS));
        }
        PomTravelcardQuote quote = new PomTravelcardQuote(cardNumber.get(), product.get(),
                product.get().entitlementStarting(LocalDate.now(RailwayClock.LONDON)));
        handler.setPendingTravelcardQuote(quote);
        PomSnapshot snapshot = openSnapshot(player).withPaymentPreview(quote.preview());
        handler.applySnapshot(snapshot);
        return PomOperationResult.success("", snapshot);
    }

    public PomOperationResult confirmTravelcardProduct(Player player, PomScreenHandler handler) {
        Optional<PomTravelcardQuote> pending = handler.pendingTravelcardQuote();
        handler.clearPendingTravelcardQuote();
        if (pending.isEmpty() || handler.snapshot().view() != PomView.TRAVELCARD_PAYMENT) {
            return staleTravelcardSelection(player, handler);
        }
        PomTravelcardQuote quote = pending.get();
        Optional<CardNumber> presentedCard = cardItemAdapter.readCardNumber(player.getMainHandItem());
        Optional<TravelcardProductConfiguration> currentProduct = travelcardProductRepository.findAvailable(quote.product().id());
        if (presentedCard.isEmpty() || oysterCardRepository.find(presentedCard.get()).isEmpty()
                || currentProduct.isEmpty()
                || !quote.matches(presentedCard.get(), currentProduct.get(), LocalDate.now(RailwayClock.LONDON))) {
            return staleTravelcardSelection(player, handler);
        }
        PomOperationResult result = mutate(quote.cardNumber(), state -> withTravelcard(state, quote.entitlement()),
                state -> "Loaded Travelcard for " + PomZoneRangeFormatter.format(quote.entitlement().zoneCoverage().numbers())
                        + " until " + UkDateDisplay.date(quote.entitlement().validUntil()) + ".");
        PomSnapshot snapshot = openSnapshot(player).withView(result.success() ? PomView.CARD_HOME : PomView.TRAVELCARD_PRODUCTS);
        handler.applySnapshot(snapshot);
        return result.success()
                ? PomOperationResult.success(result.displayText(), snapshot)
                : PomOperationResult.failure(result.displayText(), snapshot);
    }

    public PomOperationResult cancelTravelcardProduct(Player player, PomScreenHandler handler) {
        handler.clearPendingTravelcardQuote();
        PomSnapshot snapshot = openSnapshot(player).withView(PomView.TRAVELCARD_PRODUCTS);
        handler.applySnapshot(snapshot);
        return PomOperationResult.success("", snapshot);
    }

    private PomOperationResult staleTravelcardSelection(Player player, PomScreenHandler handler) {
        PomSnapshot snapshot = openSnapshot(player).withView(PomView.TRAVELCARD_PRODUCTS);
        handler.applySnapshot(snapshot);
        return PomOperationResult.failure("Travelcard selection changed. Please select it again.", snapshot);
    }

    public PomOperationResult setConcession(ItemStack stack, ConcessionEntitlement concession, boolean authorised) {
        if (!authorised) {
            return PomOperationResult.failure("Concession changes require operator permission.");
        }
        if (concession == null) {
            return PomOperationResult.failure("Concession details are invalid.");
        }
        return mutate(stack, state -> withConcession(state, concession),
                state -> "Updated concession to " + concessionLabel(concession) + ".");
    }

    private String concessionLabel(ConcessionEntitlement entitlement) {
        if (DiscountEntitlement.ADULT.equals(entitlement.discountEntitlement())) {
            return ConcessionClassConfiguration.ADULT.displayName();
        }
        List<String> names = concessionClassRepository.availableClasses().stream()
                .filter(concessionClass -> concessionClass.discountEntitlement().equals(entitlement.discountEntitlement()))
                .map(ConcessionClassConfiguration::displayName)
                .distinct()
                .toList();
        return names.size() == 1 ? names.get(0) : "Concession";
    }

    public PomOperationResult setConcessionClass(ItemStack stack, String concessionClassId, boolean authorised) {
        if (!authorised) {
            return PomOperationResult.failure("Concession changes require operator permission.");
        }
        Optional<ConcessionClassConfiguration> concessionClass = concessionClassRepository.findAvailable(concessionClassId);
        if (concessionClass.isEmpty()) {
            return PomOperationResult.failure("No configured concession class is available for selection.");
        }
        ConcessionEntitlement entitlement = concessionClass.get()
                .entitlementStarting(java.time.LocalDate.now(RailwayClock.LONDON));
        return mutate(stack, state -> withConcession(state, entitlement),
                state -> "Updated concession to " + concessionClass.get().displayName() + ".");
    }

    public PomOperationResult setConcessionClass(Player player, String concessionClassId) {
        PomOperationResult result = setConcessionClass(player.getMainHandItem(), concessionClassId, player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
        PomSnapshot snapshot = openSnapshot(player).withView(PomView.CONCESSION);
        return result.success()
                ? PomOperationResult.success(result.displayText(), snapshot)
                : PomOperationResult.failure(result.displayText(), snapshot);
    }

    public PomOperationResult authenticateAdmin(Player player) {
        PomSnapshot snapshot = openSnapshot(player);
        if (player != null && player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            return PomOperationResult.success("Authorised.", snapshot.withView(PomView.ADMIN_DASHBOARD));
        }
        return PomOperationResult.failure("Advanced options require operator permission.", snapshot.withView(PomView.ADMIN_AUTHENTICATE));
    }

    private static Optional<Money> topUpPreset(String topUpPresetId) {
        if (topUpPresetId == null || topUpPresetId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(TOP_UP_PRESETS.get(topUpPresetId));
    }

    private PomOperationResult mutate(CardNumber cardNumber, CardMutation mutation, CardMessage message) {
        Optional<OysterCardState> current = oysterCardRepository.find(cardNumber);
        if (current.isEmpty()) {
            return PomOperationResult.failure("Card state was not found for " + cardNumber.value() + ".");
        }
        try {
            OysterCardState updated = mutation.apply(current.get());
            oysterCardRepository.save(updated);
            return PomOperationResult.success(message.display(updated));
        } catch (IllegalArgumentException exception) {
            return PomOperationResult.failure(exception.getMessage());
        }
    }

    private PomOperationResult mutate(ItemStack stack, CardMutation mutation, CardMessage message) {
        Optional<CardNumber> cardNumber = cardItemAdapter.readCardNumber(stack);
        if (cardNumber.isEmpty()) {
            return PomOperationResult.failure("Present one issued Nautilus Card in the main hand.");
        }
        return mutate(cardNumber.get(), mutation, message);
    }

    private Optional<OysterCardState> findCard(ItemStack stack) {
        return cardItemAdapter.readCardNumber(stack).flatMap(oysterCardRepository::find);
    }

    private CardNumber nextAvailableCardNumber() {
        for (int attempt = 0; attempt < 100; attempt++) {
            CardNumber cardNumber = cardNumberGenerator.generate();
            if (oysterCardRepository.find(cardNumber).isEmpty()) {
                return cardNumber;
            }
        }
        throw new IllegalStateException("failed to generate a unique Nautilus Card number");
    }

    private static OysterCardState newCardState(CardNumber cardNumber, Money openingBalance) {
        return new OysterCardState(
                cardNumber,
                UUID.randomUUID(),
                openingBalance,
                false,
                ConcessionEntitlement.ADULT,
                List.of(),
                Optional.empty(),
                List.of(),
                HopperState.EMPTY,
                Set.of(),
                Optional.empty()
        );
    }

    private static OysterCardState withBalance(OysterCardState state, Money balance) {
        return new OysterCardState(
                state.cardNumber(),
                state.internalId(),
                balance,
                state.terminated(),
                state.concessionEntitlement(),
                state.travelcards(),
                state.journeyState(),
                state.capLedgers(),
                state.hopperState(),
                state.appliedFulInstructionIds(),
                state.lastSuccessfulTap()
        );
    }

    static OysterCardState withTravelcard(OysterCardState state, TravelcardEntitlement travelcard) {
        List<TravelcardEntitlement> travelcards = new java.util.ArrayList<>(state.travelcards());
        travelcards.add(travelcard);
        requireContiguousTravelcards(travelcards);
        return new OysterCardState(
                state.cardNumber(),
                state.internalId(),
                state.balance(),
                state.terminated(),
                state.concessionEntitlement(),
                travelcards,
                state.journeyState(),
                state.capLedgers(),
                state.hopperState(),
                state.appliedFulInstructionIds(),
                state.lastSuccessfulTap()
        );
    }

    private static void requireContiguousTravelcards(List<TravelcardEntitlement> travelcards) {
        ZoneSet combined = ZoneSet.empty();
        for (TravelcardEntitlement travelcard : travelcards) {
            combined = combined.union(travelcard.zoneCoverage());
        }
        if (!combined.isEmpty() && !combined.isContiguous()) {
            throw new IllegalArgumentException("combined Travelcard zone coverage must be contiguous");
        }
    }

    private static OysterCardState withConcession(OysterCardState state, ConcessionEntitlement concession) {
        return new OysterCardState(
                state.cardNumber(),
                state.internalId(),
                state.balance(),
                state.terminated(),
                concession,
                state.travelcards(),
                state.journeyState(),
                state.capLedgers(),
                state.hopperState(),
                state.appliedFulInstructionIds(),
                state.lastSuccessfulTap()
        );
    }

    private static String format(Money money) {
        return PomMoneyFormatter.pounds(money);
    }

    @FunctionalInterface
    private interface CardMutation {
        OysterCardState apply(OysterCardState state);
    }

    @FunctionalInterface
    private interface CardMessage {
        String display(OysterCardState state);
    }
}
