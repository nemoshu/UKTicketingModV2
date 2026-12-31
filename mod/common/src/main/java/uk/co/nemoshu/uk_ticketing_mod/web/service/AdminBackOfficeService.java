package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ConcessionEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DiscountEntitlement;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataRouteCatalogueSummary;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareDataSnapshotCatalogueEntry;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.JsonFareDataSnapshotStore;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionType;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ConcessionClassConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TravelcardProductConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomMoneyFormatter;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCardHistory;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCardSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminCustomerAccountSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFareDataSnapshotSummary;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryPeriod;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryPeriods;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeHistoryView;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.BackOfficeJourneyHistoryProjector;
import uk.co.nemoshu.uk_ticketing_mod.web.display.DisplaySurface;
import uk.co.nemoshu.uk_ticketing_mod.web.display.LocationDisplayNameResolver;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminFormValues;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminSubmissionResult;
import uk.co.nemoshu.uk_ticketing_mod.web.admin.AdminRouteIdentifiers;

import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class AdminBackOfficeService {
    private final JsonWebCustomerAccountRepository customerAccountRepository;
    private final JsonFareDataSnapshotStore fareDataSnapshotStore;
    private final JsonOysterCardRepository cardRepository;
    private final JsonFulInstructionRepository fulInstructionRepository;
    private final JsonTravelcardProductRepository travelcardProductRepository;
    private final JsonConcessionClassRepository concessionClassRepository;
    private final JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository;
    private final JsonTapRecordRepository tapRecordRepository;
    private final JsonPomHistoryEventRepository pomHistoryEventRepository;
    private final RailwayClock railwayClock;
    private final BackOfficeJourneyHistoryProjector historyProjector;
    private final BackOfficeHistoryPeriods historyPeriods;
    private final SurfaceTransportReferenceValidator surfaceTransportReferences;
    private final AdminPublishedFareDataReferences publishedFareDataReferences;

    public AdminBackOfficeService(
            JsonWebCustomerAccountRepository customerAccountRepository,
            Path fareDataDirectory,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            JsonTapRecordRepository tapRecordRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository,
            RailwayClock railwayClock
    ) {
        this(
                customerAccountRepository,
                fareDataDirectory,
                cardRepository,
                fulInstructionRepository,
                travelcardProductRepository,
                concessionClassRepository,
                validationDeviceConfigurationRepository,
                tapRecordRepository,
                pomHistoryEventRepository,
                railwayClock,
                LocationDisplayNameResolver.raw(),
                SurfaceTransportReferenceValidator.allowAny()
        );
    }

    public AdminBackOfficeService(
            JsonWebCustomerAccountRepository customerAccountRepository,
            Path fareDataDirectory,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            JsonTapRecordRepository tapRecordRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository,
            RailwayClock railwayClock,
            LocationDisplayNameResolver locationDisplayNameResolver
    ) {
        this(
                customerAccountRepository,
                fareDataDirectory,
                cardRepository,
                fulInstructionRepository,
                travelcardProductRepository,
                concessionClassRepository,
                validationDeviceConfigurationRepository,
                tapRecordRepository,
                pomHistoryEventRepository,
                railwayClock,
                locationDisplayNameResolver,
                SurfaceTransportReferenceValidator.allowAny(),
                null
        );
    }

    public AdminBackOfficeService(
            JsonWebCustomerAccountRepository customerAccountRepository,
            Path fareDataDirectory,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            JsonTapRecordRepository tapRecordRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository,
            RailwayClock railwayClock,
            LocationDisplayNameResolver locationDisplayNameResolver,
            SurfaceTransportReferenceValidator surfaceTransportReferences
    ) {
        this(
                customerAccountRepository, fareDataDirectory, cardRepository, fulInstructionRepository,
                travelcardProductRepository, concessionClassRepository, validationDeviceConfigurationRepository,
                tapRecordRepository, pomHistoryEventRepository, railwayClock, locationDisplayNameResolver,
                surfaceTransportReferences, null
        );
    }

    public AdminBackOfficeService(
            JsonWebCustomerAccountRepository customerAccountRepository,
            Path fareDataDirectory,
            JsonOysterCardRepository cardRepository,
            JsonFulInstructionRepository fulInstructionRepository,
            JsonTravelcardProductRepository travelcardProductRepository,
            JsonConcessionClassRepository concessionClassRepository,
            JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository,
            JsonTapRecordRepository tapRecordRepository,
            JsonPomHistoryEventRepository pomHistoryEventRepository,
            RailwayClock railwayClock,
            LocationDisplayNameResolver locationDisplayNameResolver,
            SurfaceTransportReferenceValidator surfaceTransportReferences,
            AdminPublishedFareDataReferences publishedFareDataReferences
    ) {
        this.customerAccountRepository = customerAccountRepository;
        this.fareDataSnapshotStore = new JsonFareDataSnapshotStore(fareDataDirectory);
        this.cardRepository = cardRepository;
        this.fulInstructionRepository = fulInstructionRepository;
        this.travelcardProductRepository = travelcardProductRepository;
        this.concessionClassRepository = concessionClassRepository;
        this.validationDeviceConfigurationRepository = validationDeviceConfigurationRepository;
        this.tapRecordRepository = tapRecordRepository;
        this.pomHistoryEventRepository = pomHistoryEventRepository;
        this.railwayClock = railwayClock;
        this.surfaceTransportReferences = surfaceTransportReferences == null
                ? SurfaceTransportReferenceValidator.allowAny()
                : surfaceTransportReferences;
        this.publishedFareDataReferences = publishedFareDataReferences;
        this.historyProjector = new BackOfficeJourneyHistoryProjector(
                railwayClock,
                locationDisplayNameResolver,
                DisplaySurface.ADMIN_WEBVIEW
        );
        this.historyPeriods = new BackOfficeHistoryPeriods(railwayClock);
    }

    public List<AdminCustomerAccountSummary> customerAccounts() {
        return customerAccountRepository.all().stream()
                .map(AdminCustomerAccountSummary::from)
                .toList();
    }

    public List<AdminFareDataSnapshotSummary> fareDataSnapshots(Instant now) {
        LocalDate activeDate = railwayClock.railwayDate(now);
        Optional<String> activeSnapshotId = fareDataSnapshotStore.snapshotFor(activeDate)
                .map(FareDataSnapshot::snapshotId);
        return fareDataSnapshotStore.catalogue().stream()
                .map(entry -> new AdminFareDataSnapshotSummary(
                        entry.snapshotId(),
                        entry.validFrom(),
                        entry.file(),
                        activeSnapshotId.filter(id -> id.equals(entry.snapshotId())).isPresent(),
                        entry.validFrom().isAfter(activeDate)
                ))
                .toList();
    }

    public FareDataSnapshotCatalogueEntry publishFareDataSnapshot(String snapshotJson) {
        return fareDataSnapshotStore.publishStrictAdminSubmission(snapshotJson);
    }

    public FareDataRouteCatalogueSummary previewFareDataRouteCatalogue(String snapshotJson) {
        return fareDataSnapshotStore.previewRouteCatalogueStrictAdminSubmission(snapshotJson);
    }

    public String exportFareDataRouteCatalogue(String snapshotId) {
        return fareDataSnapshotStore.exportRouteCatalogue(requiredIdentifier(snapshotId, "fare data snapshot id"));
    }

    public List<TravelcardProductConfiguration> travelcardProducts() {
        return travelcardProductRepository.allProducts().stream()
                .sorted(Comparator.comparing(TravelcardProductConfiguration::id))
                .toList();
    }

    public AdminSubmissionResult<AdminFormValues> checkTravelcard(AdminFormValues form) {
        var checks = new AdminInputChecks(form, "productId");
        checks.required("productId", "Product id", id -> id);
        checks.required("zones", "Zones", AdminBackOfficeService::parseProductZones);
        checks.required("fare", "Fare", AdminBackOfficeService::parsePositiveFare);
        checks.required("validityDays", "Validity days", value -> positiveInt(value, "validity days"));
        return checks.result();
    }

    private static ZoneSet parseProductZones(String text) {
        ZoneSet zones = parseZoneSet(text);
        if (zones.zones().size() < 2 || !zones.isContiguous()) {
            throw new IllegalArgumentException("Travelcard product zones must contain at least two adjacent zones");
        }
        return zones;
    }

    private static Money parsePositiveFare(String text) {
        try {
            return PomMoneyFormatter.parseDecimalPounds(text);
        } catch (ArithmeticException | NumberFormatException overflow) {
            throw new IllegalArgumentException("Amount is too large.", overflow);
        }
    }

    public TravelcardProductConfiguration upsertTravelcardProduct(
            String id,
            String displayName,
            String zonesText,
            String fareText,
            String validityDaysText,
            boolean available
    ) {
        TravelcardProductConfiguration product = new TravelcardProductConfiguration(
                AdminRouteIdentifiers.checked("productId", "Product id", requiredIdentifier(id, "Travelcard product id")),
                displayName,
                parseProductZones(zonesText),
                parsePositiveFare(fareText),
                positiveInt(validityDaysText, "validity days"),
                available
        );
        travelcardProductRepository.upsert(product);
        return product;
    }

    public void deleteTravelcardProduct(String productId) {
        travelcardProductRepository.delete(requiredIdentifier(productId, "Travelcard product id"));
    }

    public List<ConcessionClassConfiguration> concessionClasses() {
        List<ConcessionClassConfiguration> values = new ArrayList<>();
        values.add(ConcessionClassConfiguration.ADULT);
        values.addAll(concessionClassRepository.allConfiguredClasses().stream()
                .filter(concessionClass -> !concessionClass.id().equals(DiscountEntitlement.ADULT.value()))
                .sorted(Comparator.comparing(ConcessionClassConfiguration::id))
                .toList());
        return List.copyOf(values);
    }

    public List<ConcessionClassConfiguration> availableConcessionClasses() {
        return concessionClassRepository.availableClasses();
    }

    public AdminSubmissionResult<AdminFormValues> checkConcession(AdminFormValues form) {
        var checks = new AdminInputChecks(form, "concessionClassId");
        checks.required("concessionClassId", "Class id", AdminBackOfficeService::editableClassId);
        checks.required("discountEntitlement", "Discount entitlement", this::configuredDiscount);
        checks.check("validityDays", value -> optionalPositiveInt(value, "validity days"));
        return checks.result();
    }

    private static String editableClassId(String id) {
        String classId = requiredIdentifier(id, "concession class id");
        if (classId.equals(DiscountEntitlement.ADULT.value())) {
            throw new IllegalArgumentException("the standard adult concession class cannot be edited");
        }
        return classId;
    }

    private DiscountEntitlement configuredDiscount(String value) {
        if (publishedFareDataReferences != null) {
            publishedFareDataReferences.references(Instant.now()).requireDiscount(value);
        }
        return new DiscountEntitlement(requiredIdentifier(value, "discount entitlement"));
    }

    public ConcessionClassConfiguration upsertConcessionClass(
            String id,
            String displayName,
            String discountEntitlement,
            String validityDaysText,
            boolean available
    ) {
        ConcessionClassConfiguration concessionClass = new ConcessionClassConfiguration(
                AdminRouteIdentifiers.checked("concessionClassId", "Class id", editableClassId(id)),
                displayName,
                configuredDiscount(discountEntitlement),
                optionalPositiveInt(validityDaysText, "validity days"),
                available
        );
        concessionClassRepository.upsert(concessionClass);
        return concessionClass;
    }

    public void deleteConcessionClass(String concessionClassId) {
        concessionClassRepository.delete(requiredIdentifier(concessionClassId, "concession class id"));
    }

    public List<ValidationDeviceConfiguration> validationDeviceConfigurations() {
        return validationDeviceConfigurationRepository.all();
    }

    public AdminSubmissionResult<AdminFormValues> checkDevice(AdminFormValues fields) {
        var checks = new AdminInputChecks(fields, "configurationNumber");
        checks.required("configurationNumber", "Configuration number", ValidationDeviceConfiguration::normaliseNumber);
        var form = checks.required("form", "Form", AdminBackOfficeService::parseForm);
        var mode = checks.required("mode", "Operational mode", AdminBackOfficeService::parseMode);
        if (mode.isEmpty()) {
            return checks.result();
        }
        if (form.isPresent() && !mode.get().isAllowedFor(form.get())) {
            checks.error("mode", "mode is not valid for the selected device form");
        }
        if (mode.get() == ValidationDeviceMode.BUS) {
            checks.check("busId", value -> required(value, "bus id"));
            checks.check("routeId", value -> surfaceTransportReferences.requireKnownBusRoute(required(value, "route id")));
            checks.check("driverSessionId", value -> required(value, "driver session id"));
            checks.check("farewiseJourneyId", value -> required(value, "farewise journey id"));
        } else {
            checks.check("stationId", value ->
                    validateSurfaceTransportReferences(mode.get(), optionalStation(value), Optional.empty()));
        }
        return checks.result();
    }

    public ValidationDeviceConfiguration upsertValidationDeviceConfiguration(
            String configurationNumber,
            String formText,
            String modeText,
            String stationIdText,
            String displayLabel,
            boolean acceptsOyster,
            String busId,
            String routeId,
            String driverSessionId,
            String farewiseJourneyId
    ) {
        ValidationDeviceForm form = parseForm(formText);
        ValidationDeviceMode mode = parseMode(modeText);
        Optional<StationId> stationId = optionalStation(stationIdText);
        Optional<BusJourneyContext> busContext = optionalBusContext(busId, routeId, driverSessionId, farewiseJourneyId);
        validateSurfaceTransportReferences(mode, stationId, busContext);
        ValidationDeviceConfiguration configuration = new ValidationDeviceConfiguration(
                AdminRouteIdentifiers.checked("configurationNumber", "Configuration number",
                        required(configurationNumber, "configuration number")),
                form,
                mode,
                stationId,
                displayLabel,
                acceptsOyster,
                busContext
        );
        validationDeviceConfigurationRepository.upsert(configuration);
        return configuration;
    }

    public void deleteValidationDeviceConfiguration(String configurationNumber) {
        validationDeviceConfigurationRepository.delete(required(configurationNumber, "configuration number"));
    }

    public AdminCardSummary card(String cardNumberText, Instant now) {
        CardNumber cardNumber = new CardNumber(requiredIdentifier(cardNumberText, "card number"));
        OysterCardState cardState = cardRepository.find(cardNumber)
                .orElseThrow(() -> new IllegalArgumentException("Card number is not recognised."));
        return new AdminCardSummary(
                cardState,
                fulInstructionRepository.pendingFor(cardNumber, now),
                fulInstructionRepository.failuresFor(cardNumber)
        );
    }

    public BackOfficeHistoryView history(String cardNumberText, Optional<String> selectedPeriodId, Instant now) {
        return cardHistory(cardNumberText, selectedPeriodId, now).journeys();
    }

    public AdminCardHistory cardHistory(String cardNumberText, Optional<String> selectedPeriodId, Instant now) {
        CardNumber cardNumber = new CardNumber(requiredIdentifier(cardNumberText, "card number"));
        if (cardRepository.find(cardNumber).isEmpty()) {
            throw new IllegalArgumentException("Card number is not recognised.");
        }
        BackOfficeHistoryView emptyView = historyPeriods.emptyView(selectedPeriodId, now);
        BackOfficeHistoryPeriod selectedPeriod = emptyView.selectedPeriod();
        var taps = tapRecordRepository.historyFor(cardNumber);
        var refusals = AdminCardHistory.refusalsIn(taps, selectedPeriod);
        var journeys = BackOfficeHistoryView.fromCompleteHistory(
                emptyView.periods(), selectedPeriod,
                historyProjector.project(pomHistoryEventRepository.recentFor(cardNumber, Integer.MAX_VALUE), taps));
        return new AdminCardHistory(journeys, refusals);
    }

    public FulInstruction enqueueRefund(String cardNumberText, String amountText, Instant now) {
        CardNumber cardNumber = requireExistingCard(cardNumberText);
        Money amount = parsePositiveFare(amountText);
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("admin-refund-" + UUID.randomUUID()),
                cardNumber,
                FulInstructionType.REFUND,
                Optional.of(amount),
                Optional.empty(),
                now
        );
        fulInstructionRepository.enqueue(instruction);
        return instruction;
    }

    public FulInstruction enqueueConcessionUpdate(
            String cardNumberText,
            String concessionClassId,
            String validFromText,
            Instant now
    ) {
        CardNumber cardNumber = requireExistingCard(cardNumberText);
        List<String> errors = new ArrayList<>();
        var concessionClass = concessionClassRepository.findAvailable(concessionClassId);
        if (concessionClass.isEmpty()) {
            errors.add("Concession class is not available.");
        }
        LocalDate validFrom = null;
        try {
            validFrom = parseDate(validFromText);
        } catch (IllegalArgumentException invalid) {
            // A date input cannot display malformed text, so also retain it in the explanation.
            errors.add(invalid.getMessage() + (blank(validFromText) ? "" : " (" + validFromText + ")"));
        }
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join(" ", errors));
        }
        ConcessionEntitlement concession;
        try {
            concession = concessionClass.orElseThrow().entitlementStarting(validFrom);
        } catch (java.time.DateTimeException outsideCalendar) {
            throw new IllegalArgumentException("The concession would end outside the supported calendar.", outsideCalendar);
        }
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("admin-concession-" + UUID.randomUUID()),
                cardNumber,
                FulInstructionType.CONCESSION_UPDATE,
                Optional.empty(),
                Optional.empty(),
                Optional.of(concession),
                now
        );
        fulInstructionRepository.enqueue(instruction);
        return instruction;
    }

    public FulInstruction enqueueTermination(String cardNumberText, Instant now) {
        CardNumber cardNumber = requireExistingCard(cardNumberText);
        FulInstruction instruction = new FulInstruction(
                new FulInstructionId("admin-termination-" + UUID.randomUUID()),
                cardNumber,
                FulInstructionType.TERMINATION,
                Optional.empty(),
                Optional.empty(),
                now
        );
        fulInstructionRepository.enqueue(instruction);
        return instruction;
    }

    private CardNumber requireExistingCard(String cardNumberText) {
        CardNumber cardNumber = new CardNumber(requiredIdentifier(cardNumberText, "card number"));
        if (cardRepository.find(cardNumber).isEmpty()) {
            throw new IllegalArgumentException("Card number is not recognised.");
        }
        return cardNumber;
    }

    private static ZoneSet parseZoneSet(String zonesText) {
        String text = required(zonesText, "zones");
        List<Integer> numbers = new ArrayList<>();
        for (String token : text.split("[,\\s]+")) {
            if (token.isBlank()) {
                continue;
            }
            if (token.contains("-")) {
                String[] bounds = token.split("-", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("zones must be a comma-separated list or range");
                }
                int start = parsePositiveInt(bounds[0], "zone");
                int end = new Zone(parsePositiveInt(bounds[1], "zone")).number();
                if (end < start) {
                    throw new IllegalArgumentException("zone range must increase");
                }
                for (int zone = start; zone <= end; zone++) {
                    numbers.add(zone);
                }
            } else {
                numbers.add(parsePositiveInt(token, "zone"));
            }
        }
        int[] values = numbers.stream().mapToInt(Integer::intValue).toArray();
        return ZoneSet.fromNumbers(values);
    }

    private static int positiveInt(String text, String name) {
        return parsePositiveInt(required(text, name), name);
    }

    private static Optional<Integer> optionalPositiveInt(String text, String name) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(parsePositiveInt(text, name));
    }

    private static int parsePositiveInt(String text, String name) {
        try {
            int value = Integer.parseInt(text.trim());
            if (value <= 0) {
                throw new IllegalArgumentException(name + " must be positive");
            }
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(name + " must be a whole number", exception);
        }
    }

    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(required(text, "valid from"));
        } catch (DateTimeParseException exception) {
            throw new IllegalArgumentException("valid from date is invalid", exception);
        }
    }

    private static ValidationDeviceForm parseForm(String text) {
        try {
            return ValidationDeviceForm.valueOf(required(text, "device form"));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("device form is invalid", exception);
        }
    }

    private static ValidationDeviceMode parseMode(String text) {
        return ValidationDeviceMode.parse(required(text, "device mode"))
                .orElseThrow(() -> new IllegalArgumentException("device mode is invalid"));
    }

    private static Optional<StationId> optionalStation(String text) {
        return text == null || text.isBlank() ? Optional.empty() : Optional.of(new StationId(text));
    }

    private static Optional<BusJourneyContext> optionalBusContext(
            String busId,
            String routeId,
            String driverSessionId,
            String farewiseJourneyId
    ) {
        boolean anyPresent = !blank(busId) || !blank(routeId) || !blank(driverSessionId) || !blank(farewiseJourneyId);
        if (!anyPresent) {
            return Optional.empty();
        }
        return Optional.of(new BusJourneyContext(
                required(busId, "bus id"),
                new RouteId(required(routeId, "route id")),
                required(driverSessionId, "driver session id"),
                required(farewiseJourneyId, "farewise journey id")
        ));
    }

    private void validateSurfaceTransportReferences(
            ValidationDeviceMode mode,
            Optional<StationId> stationId,
            Optional<BusJourneyContext> busContext
    ) {
        if (mode == ValidationDeviceMode.BUS) {
            BusJourneyContext context = busContext.orElseThrow(
                    () -> new IllegalArgumentException("bus reader requires bus, route, driver session, and farewise journey ids")
            );
            surfaceTransportReferences.requireKnownBusRoute(context.routeId().value());
            return;
        }
        if (busContext.isPresent()) {
            throw new IllegalArgumentException("bus journey context is only valid for bus reader configurations");
        }
        if (mode == ValidationDeviceMode.TRAM) {
            StationId tramStopId = stationId.orElseThrow(
                    () -> new IllegalArgumentException("tram reader requires a tram stop id in the station id field")
            );
            surfaceTransportReferences.requireKnownTramStop(tramStopId.value());
            return;
        }
        if (publishedFareDataReferences != null) {
            StationId railStationId = stationId.orElseThrow(
                    () -> new IllegalArgumentException("rail validation device requires a station id")
            );
            publishedFareDataReferences.references(Instant.now()).requireStation(railStationId.value());
        }
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String required(String value, String name) {
        return requiredIdentifier(value, name).trim();
    }

    private static String requiredIdentifier(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}
