package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumberGenerator;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RailwayClock;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.fares.DefaultFareFinderCore;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DefaultTicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.DefaultOysterCore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter.MinecraftCardItemAdapter;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFirmwareStateRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFirmwareTransaction;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JournaledFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonFulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonGatelineProcessingSettingsRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonConcessionClassRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonOysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonPomHistoryEventRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTapRecordRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonTravelcardProductRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TramStopConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.WorldTicketingDirectory;
import uk.co.nemoshu.uk_ticketing_mod.web.display.FareDataLocationDisplayNameResolver;
import uk.co.nemoshu.uk_ticketing_mod.web.service.WebTicketingServices;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import java.util.WeakHashMap;

public final class ServerTicketingServices {
    private static final WeakHashMap<MinecraftServer, ServerTicketingServices> SERVICES = new WeakHashMap<>();

    private final JsonOysterCardRepository oysterCardRepository;
    private final JsonTravelcardProductRepository travelcardProductRepository;
    private final JsonConcessionClassRepository concessionClassRepository;
    private final JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository;
    private final JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository;
    private final JsonPomHistoryEventRepository pomHistoryEventRepository;
    private final WebTicketingServices webServices;
    private final MinecraftValidationDeviceService validationDeviceService;
    private final MinecraftPomService pomService;
    private final MinecraftCardItemAdapter cardItemAdapter = new MinecraftCardItemAdapter();
    private final CardNumberGenerator cardNumberGenerator = new CardNumberGenerator();

    private ServerTicketingServices(MinecraftServer server) {
        WorldTicketingDirectory directory = new WorldTicketingDirectory(
                server.getWorldPath(LevelResource.ROOT).resolve("uk_ticketing_mod"));
        directory.ensure();

        oysterCardRepository = new JsonOysterCardRepository(directory.cardsDirectory());
        JsonFulInstructionRepository fulInstructionRepository = new JsonFulInstructionRepository(directory.fulDirectory());
        JsonFirmwareStateRepository firmwareStateRepository = new JsonFirmwareStateRepository(directory.firmwareDirectory());
        JsonTapRecordRepository tapRecordRepository = new JsonTapRecordRepository(directory.tapRecordsDirectory());
        pomHistoryEventRepository = new JsonPomHistoryEventRepository(directory.pomHistoryEventsDirectory());
        travelcardProductRepository = new JsonTravelcardProductRepository(directory.travelcardProductsFile());
        concessionClassRepository = new JsonConcessionClassRepository(directory.concessionClassesFile());
        validationDeviceConfigurationRepository = new JsonValidationDeviceConfigurationRepository(directory.deviceConfigurationsFile());
        gatelineProcessingSettingsRepository = new JsonGatelineProcessingSettingsRepository(directory.gatelineLinkagesFile());
        webServices = new WebTicketingServices(directory);
        JsonFirmwareTransaction transaction = new JsonFirmwareTransaction(
                JournaledFileStore.forRoot(directory.cardsDirectory().toAbsolutePath().getParent()),
                oysterCardRepository,
                fulInstructionRepository,
                firmwareStateRepository,
                tapRecordRepository
        );
        DefaultFareFinderCore fareFinder = new DefaultFareFinderCore(directory.fareDataDirectory());
        DefaultTicketValidationFirmware firmware = new DefaultTicketValidationFirmware(
                oysterCardRepository,
                fulInstructionRepository,
                firmwareStateRepository,
                tapRecordRepository,
                transaction,
                new DefaultOysterCore(),
                fareFinder,
                gatelineProcessingSettingsRepository::loadForValidation
        );
        validationDeviceService = new MinecraftValidationDeviceService(
                firmware,
                cardItemAdapter,
                validationDeviceConfigurationRepository
        );
        pomService = new MinecraftPomService(
                oysterCardRepository,
                tapRecordRepository,
                pomHistoryEventRepository,
                travelcardProductRepository,
                concessionClassRepository,
                cardItemAdapter,
                cardNumberGenerator,
                new FareDataLocationDisplayNameResolver(directory.fareDataDirectory(), new RailwayClock(),
                        stopId -> webServices.surfaceTransportCatalogueRepository()
                                .findTramStop(stopId.value()).map(TramStopConfiguration::displayName))
        );
    }

    public static ServerTicketingServices forWorld(ServerLevel world) {
        return forServer(world.getServer());
    }

    public static synchronized ServerTicketingServices forServer(MinecraftServer server) {
        return SERVICES.computeIfAbsent(server, ServerTicketingServices::new);
    }

    public MinecraftValidationDeviceService validationDeviceService() {
        return validationDeviceService;
    }

    public MinecraftPomService pomService() {
        return pomService;
    }

    public JsonTravelcardProductRepository travelcardProductRepository() {
        return travelcardProductRepository;
    }

    public JsonConcessionClassRepository concessionClassRepository() {
        return concessionClassRepository;
    }

    public JsonValidationDeviceConfigurationRepository validationDeviceConfigurationRepository() {
        return validationDeviceConfigurationRepository;
    }

    public JsonGatelineProcessingSettingsRepository gatelineProcessingSettingsRepository() {
        return gatelineProcessingSettingsRepository;
    }

    public WebTicketingServices webServices() {
        return webServices;
    }

    public ItemStack issueTestOysterCard(Money openingBalance, StationId station) {
        return pomService.issueCardStack(openingBalance, station);
    }
}
