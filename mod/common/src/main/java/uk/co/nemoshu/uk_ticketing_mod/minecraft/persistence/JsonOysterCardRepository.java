package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.OysterCardRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.OysterCardState;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.Optional;

public final class JsonOysterCardRepository implements OysterCardRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path cardsDirectory;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonOysterCardRepository(Path cardsDirectory) {
        this(cardsDirectory, TicketingGson.create(), JournaledFileStore.forRoot(cardsDirectory.toAbsolutePath().getParent()));
    }

    JsonOysterCardRepository(Path cardsDirectory, Gson gson, AtomicFileStore fileStore) {
        this.cardsDirectory = cardsDirectory;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    AtomicFileStore storage() {
        return fileStore;
    }

    @Override
    public Optional<OysterCardState> find(CardNumber cardNumber) {
        Path path = path(cardNumber);
        if (!fileStore.exists(path)) {
            return Optional.empty();
        }
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(path)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported Oyster card schema version");
            }
            return Optional.of(gson.fromJson(root.getAsJsonObject("cardState"), OysterCardState.class));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read Oyster card state", exception);
        }
    }

    @Override
    public void save(OysterCardState cardState) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.add("cardState", gson.toJsonTree(cardState));
        try {
            Files.createDirectories(cardsDirectory);
            fileStore.writeString(path(cardState.cardNumber()), gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save Oyster card state", exception);
        }
    }

    private Path path(CardNumber cardNumber) {
        String filename = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(cardNumber.value().getBytes(StandardCharsets.UTF_8));
        return cardsDirectory.resolve(filename + ".json");
    }
}
