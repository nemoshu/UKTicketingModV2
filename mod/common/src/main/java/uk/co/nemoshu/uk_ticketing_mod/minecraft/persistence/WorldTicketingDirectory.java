package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WorldTicketingDirectory {
    private final Path root;

    public WorldTicketingDirectory(Path root) {
        if (root == null) {
            throw new IllegalArgumentException("root must not be null");
        }
        this.root = root;
    }

    public Path root() {
        return root;
    }

    public Path cardsDirectory() {
        return root.resolve("cards");
    }

    public Path fulDirectory() {
        return root.resolve("ful");
    }

    public Path firmwareDirectory() {
        return root.resolve("firmware");
    }

    public Path tapRecordsDirectory() {
        return root.resolve("tap-records");
    }

    public Path pomHistoryEventsDirectory() {
        return root.resolve("pom-history-events");
    }

    public Path fareDataDirectory() {
        return root.resolve("fare-data");
    }

    public Path devicesDirectory() {
        return root.resolve("devices");
    }

    public Path deviceConfigurationsFile() {
        return devicesDirectory().resolve("configurations.json");
    }

    public Path adminDirectory() {
        return root.resolve("admin");
    }

    public Path gatelineLinkagesDirectory() {
        return root.resolve("gateline-linkages");
    }

    public Path gatelineLinkagesFile() {
        return gatelineLinkagesDirectory().resolve("config.json");
    }

    public Path travelcardProductsFile() {
        return adminDirectory().resolve("travelcard-products.json");
    }

    public Path concessionClassesFile() {
        return adminDirectory().resolve("concession-classes.json");
    }

    public Path surfaceTransportCatalogueFile() {
        return adminDirectory().resolve("surface-transport.json");
    }

    public Path webDirectory() {
        return root.resolve("web");
    }

    public Path webConfigFile() {
        return webDirectory().resolve("config.json");
    }

    public Path webCustomersFile() {
        return webDirectory().resolve("customers.json");
    }

    public Path webAdminsFile() {
        return webDirectory().resolve("admins.json");
    }

    public Path webSessionsDirectory() {
        return webDirectory().resolve("sessions");
    }

    public void ensure() {
        try {
            Files.createDirectories(cardsDirectory());
            Files.createDirectories(fulDirectory());
            Files.createDirectories(firmwareDirectory());
            Files.createDirectories(tapRecordsDirectory());
            Files.createDirectories(pomHistoryEventsDirectory());
            Files.createDirectories(fareDataDirectory());
            Files.createDirectories(devicesDirectory());
            Files.createDirectories(gatelineLinkagesDirectory());
            Files.createDirectories(adminDirectory());
            Files.createDirectories(webDirectory());
            Files.createDirectories(webSessionsDirectory());
        } catch (IOException exception) {
            throw new IllegalStateException("failed to initialise ticketing world directory", exception);
        }
    }
}
