package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkageSet;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class JsonGatelineProcessingSettingsRepository implements GatelineProcessingSettingsRepository {
    private static final int SCHEMA_VERSION = 1;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonGatelineProcessingSettingsRepository(Path file) {
        this(file, TicketingGson.create(), new AtomicFileStore());
    }

    JsonGatelineProcessingSettingsRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        if (file == null) {
            throw new IllegalArgumentException("gateline settings file must not be null");
        }
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    @Override
    public GatelineProcessingSettings load() {
        if (!Files.exists(file)) {
            return GatelineProcessingSettings.EMPTY;
        }
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            if (root.get("schemaVersion").getAsInt() != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported gateline settings schema version");
            }
            Duration absorptionWindow = Duration.ofSeconds(root.get("inGatelineExitAbsorptionWindowSeconds").getAsLong());
            JsonArray array = root.getAsJsonArray("linkages");
            List<GatelineLinkage> linkages = new ArrayList<>();
            for (int i = 0; i < array.size(); i++) {
                linkages.add(gson.fromJson(array.get(i), GatelineLinkage.class));
            }
            return new GatelineProcessingSettings(new GatelineLinkageSet(linkages), absorptionWindow);
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read gateline processing settings", exception);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("malformed gateline processing settings", exception);
        }
    }

    @Override
    public void save(GatelineProcessingSettings settings) {
        GatelineProcessingSettings value = settings == null ? GatelineProcessingSettings.EMPTY : settings;
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", SCHEMA_VERSION);
        root.addProperty("inGatelineExitAbsorptionWindowSeconds", value.inGatelineExitAbsorptionWindow().toSeconds());
        JsonArray array = new JsonArray();
        for (GatelineLinkage linkage : value.linkages().linkages()) {
            array.add(gson.toJsonTree(linkage));
        }
        root.add("linkages", array);
        try {
            Files.createDirectories(file.getParent());
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to save gateline processing settings", exception);
        }
    }
}
