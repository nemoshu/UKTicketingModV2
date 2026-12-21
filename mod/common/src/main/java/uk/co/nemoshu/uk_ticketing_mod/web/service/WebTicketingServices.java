package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.PublicFarePrices;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.FareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonSurfaceTransportCatalogueRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.WebConfigRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebAdminAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebCustomerAccountRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.JsonWebSessionRepository;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.PasswordHasher;
import uk.co.nemoshu.uk_ticketing_mod.web.auth.WebSessionService;
import uk.co.nemoshu.uk_ticketing_mod.web.customer.CustomerBackOfficeService;
import uk.co.nemoshu.uk_ticketing_mod.web.display.FareDataLocationDisplayNameResolver;

public final class WebTicketingServices {
    private final WebConfigRepository configRepository;
    private final JsonWebAdminAccountRepository adminAccountRepository;
    private final JsonWebCustomerAccountRepository customerAccountRepository;
    private final JsonOysterCardRepository oysterCardRepository;
    private final JsonFulInstructionRepository fulInstructionRepository;
    private final JsonTravelcardProductRepository travelcardProductRepository;
    private final JsonConcessionClassRepository concessionClassRepository;
    private final JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository;
    private final JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository;
    private final JsonTapRecordRepository tapRecordRepository;
    private final JsonPomHistoryEventRepository pomHistoryEventRepository;
    private final JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository;
    private final WebSessionService sessionService;
    private final WebAuthService authService;
    private final AdminAccountManagementService adminAccountManagementService;
    private final AdminConfigurationBundleService adminConfigurationBundleService;
    private final AdminFareDataDraftService adminFareDataDraftService;
    private final AdminFareDataDraftPreviewService adminFareDataDraftPreviewService;
    private final CustomerBackOfficeService customerBackOfficeService;
    private final AdminBackOfficeService adminBackOfficeService;
    private final GatelineAdminService gatelineAdminService;
    private final SurfaceTransportAdminService surfaceTransportAdminService;
    private final PublicFareFinderInputService publicFareFinderInputService;
    private final AdminPublishedFareDataReferences adminPublishedFareDataReferences;
    private final PublicSingleFareFinderService publicSingleFareFinderService;
    private final PublicFarePrices publicFarePrices;
    private final FareFinderCore fareFinderCore;

    public WebTicketingServices(WorldTicketingDirectory directory) {
        configRepository = new WebConfigRepository(directory.webConfigFile());
        adminAccountRepository = new JsonWebAdminAccountRepository(directory.webAdminsFile());
        customerAccountRepository = new JsonWebCustomerAccountRepository(directory.webCustomersFile());
        oysterCardRepository = new JsonOysterCardRepository(directory.cardsDirectory());
        fulInstructionRepository = new JsonFulInstructionRepository(directory.fulDirectory());
        travelcardProductRepository = new JsonTravelcardProductRepository(directory.travelcardProductsFile());
        concessionClassRepository = new JsonConcessionClassRepository(directory.concessionClassesFile());
        surfaceTransportCatalogueRepository = new JsonSurfaceTransportCatalogueRepository(directory.surfaceTransportCatalogueFile());
        validationDeviceConfigurationRepository = new JsonValidationDeviceConfigurationRepository(directory.deviceConfigurationsFile());
        tapRecordRepository = new JsonTapRecordRepository(directory.tapRecordsDirectory());
        pomHistoryEventRepository = new JsonPomHistoryEventRepository(directory.pomHistoryEventsDirectory());
        gatelineProcessingSettingsRepository = new JsonGatelineProcessingSettingsRepository(directory.gatelineLinkagesFile());
        RailwayClock railwayClock = new RailwayClock();
        sessionService = new WebSessionService(new JsonWebSessionRepository(directory.webSessionsDirectory()));
        PasswordHasher passwordHasher = new PasswordHasher();
        authService = new WebAuthService(adminAccountRepository, customerAccountRepository, passwordHasher);
        adminAccountManagementService = new AdminAccountManagementService(adminAccountRepository, passwordHasher);
        adminConfigurationBundleService = new AdminConfigurationBundleService(
                adminAccountRepository,
                directory.fareDataDirectory(),
                travelcardProductRepository,
                concessionClassRepository,
                surfaceTransportCatalogueRepository,
                validationDeviceConfigurationRepository,
                gatelineProcessingSettingsRepository
        );
        adminFareDataDraftService = new AdminFareDataDraftService(directory.fareDataDirectory(), railwayClock);
        adminFareDataDraftPreviewService = new AdminFareDataDraftPreviewService(adminFareDataDraftService);
        adminPublishedFareDataReferences = new AdminPublishedFareDataReferences(directory.fareDataDirectory(), railwayClock);
        surfaceTransportAdminService = new SurfaceTransportAdminService(
                surfaceTransportCatalogueRepository,
                validationDeviceConfigurationRepository,
                gatelineProcessingSettingsRepository
        );
        gatelineAdminService = new GatelineAdminService(
                gatelineProcessingSettingsRepository, surfaceTransportAdminService, adminPublishedFareDataReferences
        );
        publicFareFinderInputService = new PublicFareFinderInputService(
                directory.fareDataDirectory(), concessionClassRepository,
                gatelineProcessingSettingsRepository, surfaceTransportCatalogueRepository
        );
        publicSingleFareFinderService = new PublicSingleFareFinderService(directory.fareDataDirectory(),
                gatelineProcessingSettingsRepository, surfaceTransportCatalogueRepository);
        publicFarePrices = new PublicFarePrices(directory.fareDataDirectory());
        fareFinderCore = new DefaultFareFinderCore(directory.fareDataDirectory());
        adminBackOfficeService = new AdminBackOfficeService(
                customerAccountRepository,
                directory.fareDataDirectory(),
                oysterCardRepository,
                fulInstructionRepository,
                travelcardProductRepository,
                concessionClassRepository,
                validationDeviceConfigurationRepository,
                tapRecordRepository,
                pomHistoryEventRepository,
                railwayClock,
                new FareDataLocationDisplayNameResolver(directory.fareDataDirectory(), railwayClock,
                        stopId -> surfaceTransportCatalogueRepository.findTramStop(stopId.value())
                                .map(TramStopConfiguration::displayName)),
                surfaceTransportAdminService,
                adminPublishedFareDataReferences
        );
        customerBackOfficeService = new CustomerBackOfficeService(
                customerAccountRepository,
                oysterCardRepository,
                fulInstructionRepository,
                travelcardProductRepository,
                tapRecordRepository,
                pomHistoryEventRepository,
                railwayClock,
                new FareDataLocationDisplayNameResolver(directory.fareDataDirectory(), railwayClock,
                        stopId -> surfaceTransportCatalogueRepository.findTramStop(stopId.value())
                                .map(TramStopConfiguration::displayName))
        );
    }

    public WebConfigRepository configRepository() {
        return configRepository;
    }

    public JsonWebAdminAccountRepository adminAccountRepository() {
        return adminAccountRepository;
    }

    public JsonWebCustomerAccountRepository customerAccountRepository() {
        return customerAccountRepository;
    }

    public JsonOysterCardRepository oysterCardRepository() {
        return oysterCardRepository;
    }

    public JsonFulInstructionRepository fulInstructionRepository() {
        return fulInstructionRepository;
    }

    public JsonTravelcardProductRepository travelcardProductRepository() {
        return travelcardProductRepository;
    }

    public JsonConcessionClassRepository concessionClassRepository() {
        return concessionClassRepository;
    }

    public JsonSurfaceTransportCatalogueRepository surfaceTransportCatalogueRepository() {
        return surfaceTransportCatalogueRepository;
    }

    public JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository() {
        return validationDeviceConfigurationRepository;
    }

    public WebSessionService sessionService() {
        return sessionService;
    }

    public WebAuthService authService() {
        return authService;
    }

    public AdminAccountManagementService adminAccountManagementService() {
        return adminAccountManagementService;
    }

    public AdminConfigurationBundleService adminConfigurationBundleService() {
        return adminConfigurationBundleService;
    }

    public AdminFareDataDraftService adminFareDataDraftService() {
        return adminFareDataDraftService;
    }

    public AdminFareDataDraftPreviewService adminFareDataDraftPreviewService() {
        return adminFareDataDraftPreviewService;
    }

    public CustomerBackOfficeService customerBackOfficeService() {
        return customerBackOfficeService;
    }

    public AdminBackOfficeService adminBackOfficeService() {
        return adminBackOfficeService;
    }

    public GatelineAdminService gatelineAdminService() {
        return gatelineAdminService;
    }

    public SurfaceTransportAdminService surfaceTransportAdminService() {
        return surfaceTransportAdminService;
    }

    public PublicFarePrices publicFarePrices() {
        return publicFarePrices;
    }

    public PublicSingleFareFinderService publicSingleFareFinderService() {
        return publicSingleFareFinderService;
    }

    public PublicFareFinderInputService publicFareFinderInputService() {
        return publicFareFinderInputService;
    }

    public AdminPublishedFareDataReferences adminPublishedFareDataReferences() {
        return adminPublishedFareDataReferences;
    }

    public FareFinderCore fareFinderCore() {
        return fareFinderCore;
    }
}
