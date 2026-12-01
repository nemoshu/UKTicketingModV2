package uk.co.nemoshu.uk_ticketing_mod.web.auth;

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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class JsonWebAdminAccountRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonWebAdminAccountRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonWebAdminAccountRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    public List<WebAdminAccount> all() {
        ensureFile();
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported web admin schema version");
            }
            List<WebAdminAccount> accounts = new ArrayList<>();
            JsonArray array = root.getAsJsonArray("admins");
            for (int i = 0; i < array.size(); i++) {
                accounts.add(readAccount(array.get(i).getAsJsonObject()));
            }
            return accounts.stream()
                    .sorted(Comparator.comparing(WebAdminAccount::username))
                    .toList();
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read web admin accounts", exception);
        }
    }

    public boolean hasAnyAccount() {
        return !all().isEmpty();
    }

    public Optional<WebAdminAccount> findById(UUID adminId) {
        if (adminId == null) {
            return Optional.empty();
        }
        return all().stream()
                .filter(account -> account.adminId().equals(adminId))
                .findFirst();
    }

    public Optional<WebAdminAccount> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return all().stream()
                .filter(account -> account.username().equalsIgnoreCase(username))
                .findFirst();
    }

    public void upsert(WebAdminAccount account) {
        List<WebAdminAccount> accounts = new ArrayList<>(all().stream()
                .filter(existing -> !existing.adminId().equals(account.adminId()))
                .filter(existing -> !existing.username().equalsIgnoreCase(account.username()))
                .toList());
        accounts.add(account);
        saveAll(accounts);
    }

    public void replaceAll(List<WebAdminAccount> accounts) {
        if (accounts == null) {
            throw new IllegalArgumentException("web admin accounts must not be null");
        }
        Set<UUID> adminIds = new HashSet<>();
        Set<String> usernames = new HashSet<>();
        for (WebAdminAccount account : accounts) {
            if (!adminIds.add(account.adminId())) {
                throw new IllegalArgumentException("duplicate web admin id: " + account.adminId());
            }
            if (!usernames.add(account.username().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("duplicate web admin username: " + account.username());
            }
        }
        saveAll(accounts);
    }

    private void saveAll(List<WebAdminAccount> accounts) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        JsonArray array = new JsonArray();
        for (WebAdminAccount account : accounts) {
            array.add(writeAccount(account));
        }
        root.add("admins", array);
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save web admin accounts", exception);
        }
    }

    private void ensureFile() {
        if (!Files.exists(file)) {
            saveAll(List.of());
        }
    }

    public static WebAdminAccount readAccountJson(JsonObject object) {
        return readAccount(object);
    }

    public static JsonObject writeAccountJson(WebAdminAccount account) {
        return writeAccount(account);
    }

    private static WebAdminAccount readAccount(JsonObject object) {
        return new WebAdminAccount(
                UUID.fromString(object.get("adminId").getAsString()),
                object.get("username").getAsString(),
                readCredential(object),
                object.get("disabled").getAsBoolean(),
                Instant.parse(object.get("createdAt").getAsString())
        );
    }

    private static JsonObject writeAccount(WebAdminAccount account) {
        JsonObject object = new JsonObject();
        object.addProperty("adminId", account.adminId().toString());
        object.addProperty("username", account.username());
        writeCredential(object, account.credential());
        object.addProperty("disabled", account.disabled());
        object.addProperty("createdAt", account.createdAt().toString());
        return object;
    }

    static PasswordCredential readCredential(JsonObject object) {
        return new PasswordCredential(
                object.get("passwordHash").getAsString(),
                object.get("passwordSalt").getAsString(),
                object.get("passwordAlgorithm").getAsString(),
                object.get("passwordIterations").getAsInt()
        );
    }

    static void writeCredential(JsonObject object, PasswordCredential credential) {
        object.addProperty("passwordHash", credential.passwordHash());
        object.addProperty("passwordSalt", credential.passwordSalt());
        object.addProperty("passwordAlgorithm", credential.passwordAlgorithm());
        object.addProperty("passwordIterations", credential.passwordIterations());
    }
}
