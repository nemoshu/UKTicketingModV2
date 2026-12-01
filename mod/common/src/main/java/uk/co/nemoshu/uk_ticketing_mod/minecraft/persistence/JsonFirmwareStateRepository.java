package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwarePresentationRecord;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FirmwareStateRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

public final class JsonFirmwareStateRepository implements FirmwareStateRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonFirmwareStateRepository(Path firmwareDirectory) {
        this(firmwareDirectory.resolve("last-presentations.json"), TicketingGson.create(),
                JournaledFileStore.forRoot(firmwareDirectory.toAbsolutePath().getParent()));
    }

    JsonFirmwareStateRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    AtomicFileStore storage() {
        return fileStore;
    }

    @Override
    public Optional<FirmwarePresentationRecord> lastSuccessfulPresentation(CardNumber cardNumber) {
        JsonObject presentations = root().getAsJsonObject("presentations");
        if (!presentations.has(cardNumber.value())) {
            return Optional.empty();
        }
        return Optional.of(gson.fromJson(presentations.getAsJsonObject(cardNumber.value()), FirmwarePresentationRecord.class));
    }

    @Override
    public void saveLastSuccessfulPresentation(CardNumber cardNumber, FirmwarePresentationRecord record) {
        fileStore.locked(() -> {
            JsonObject root = root();
            root.getAsJsonObject("presentations").add(cardNumber.value(), gson.toJsonTree(record));
            write(root);
            return null;
        });
    }

    private JsonObject root() {
        if (!fileStore.exists(file)) {
            JsonObject root = new JsonObject();
            root.addProperty("schemaVersion", SCHEMA_VERSION);
            root.add("presentations", new JsonObject());
            return root;
        }
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported firmware state schema version");
            }
            return root;
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read firmware state", exception);
        }
    }

    private void write(JsonObject root) {
        try {
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write firmware state", exception);
        }
    }
}
