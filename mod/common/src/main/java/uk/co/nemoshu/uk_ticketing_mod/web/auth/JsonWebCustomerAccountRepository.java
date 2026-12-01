package uk.co.nemoshu.uk_ticketing_mod.web.auth;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.TicketingGson;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class JsonWebCustomerAccountRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonWebCustomerAccountRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonWebCustomerAccountRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<WebCustomerAccount> all() {
        ensureFile();
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported web customer schema version");
            }
            JsonArray array = root.getAsJsonArray("customers");
            List<WebCustomerAccount> accounts = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                accounts.add(readAccount(array.get(i).getAsJsonObject()));
            }
            return accounts.stream()
                    .sorted(Comparator.comparing(WebCustomerAccount::username))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read web customer accounts", exception);
        }
    }

    public Optional<WebCustomerAccount> findById(UUID customerId) {
        if (customerId == null) {
            return Optional.empty();
        }
        return all().stream()
                .filter(account -> account.customerId().equals(customerId))
                .findFirst();
    }

    public Optional<WebCustomerAccount> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return all().stream()
                .filter(account -> account.username().equalsIgnoreCase(username))
                .findFirst();
    }

    public void upsert(WebCustomerAccount account) {
        List<WebCustomerAccount> accounts = new ArrayList<>(all().stream()
                .filter(existing -> !existing.customerId().equals(account.customerId()))
                .filter(existing -> !existing.username().equalsIgnoreCase(account.username()))
                .toList());
        accounts.add(account);
        saveAll(accounts);
    }

    private void saveAll(List<WebCustomerAccount> accounts) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonArray array = new JsonArray();
        for (WebCustomerAccount account : accounts) {
            array.add(writeAccount(account));
        }
        root.add("customers", array);
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save web customer accounts", exception);
        }
    }

    private void ensureFile() {
        if (!Files.exists(file)) {
            saveAll(List.of());
        }
    }

    private static WebCustomerAccount readAccount(JsonObject object) {
        Set<CardNumber> associatedCards = new LinkedHashSet<>();
        JsonArray cards = object.getAsJsonArray("associatedCards");
        for (int i = 0; i < cards.size(); i++) {
            associatedCards.add(new CardNumber(cards.get(i).getAsString()));
        }
        return new WebCustomerAccount(
                UUID.fromString(object.get("customerId").getAsString()),
                object.get("username").getAsString(),
                JsonWebAdminAccountRepository.readCredential(object),
                associatedCards,
                object.get("disabled").getAsBoolean(),
                Instant.parse(object.get("createdAt").getAsString())
        );
    }

    private static JsonObject writeAccount(WebCustomerAccount account) {
        JsonObject object = new JsonObject();
        object.addProperty("customerId", account.customerId().toString());
        object.addProperty("username", account.username());
        JsonWebAdminAccountRepository.writeCredential(object, account.credential());
        JsonArray cards = new JsonArray();
        for (CardNumber cardNumber : account.associatedCards()) {
            cards.add(cardNumber.value());
        }
        object.add("associatedCards", cards);
        object.addProperty("disabled", account.disabled());
        object.addProperty("createdAt", account.createdAt().toString());
        return object;
    }
}
