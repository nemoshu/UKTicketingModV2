package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.FulInstructionRepository;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstruction;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.FulInstructionFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.persistence.AtomicFileStore;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class JsonFulInstructionRepository implements FulInstructionRepository {
    private static final int SCHEMA_VERSION = 2;

    private final Path file;
    private final Gson gson;
    private final AtomicFileStore fileStore;

    public JsonFulInstructionRepository(Path fulDirectory) {
        this(fulDirectory.resolve("pending.json"), TicketingGson.create(),
                JournaledFileStore.forRoot(fulDirectory.toAbsolutePath().getParent()));
    }

    JsonFulInstructionRepository(Path file, Gson gson, AtomicFileStore fileStore) {
        this.file = file;
        this.gson = gson;
        this.fileStore = fileStore;
    }

    AtomicFileStore storage() {
        return fileStore;
    }

    @Override
    public List<FulInstruction> pendingFor(CardNumber cardNumber, Instant interactionTime) {
        JsonObject root = root();
        Set<FulInstructionId> applied = appliedFor(root, cardNumber);
        Set<FulInstructionId> failed = failureRecordsFor(root, cardNumber).stream()
                .map(failure -> failure.instruction().instructionId())
                .collect(java.util.stream.Collectors.toSet());
        List<FulInstruction> result = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray("instructions")) {
            FulInstruction instruction = gson.fromJson(element, FulInstruction.class);
            if (instruction.cardNumber().equals(cardNumber)
                    && !instruction.issuedAt().isAfter(interactionTime)
                    && !applied.contains(instruction.instructionId())
                    && !failed.contains(instruction.instructionId())) {
                result.add(instruction);
            }
        }
        return List.copyOf(result);
    }

    public void enqueue(FulInstruction instruction) {
        fileStore.locked(() -> {
            if (instruction == null) {
                throw new IllegalArgumentException("FUL instruction must not be null");
            }
            JsonObject root = root();
            JsonArray instructions = root.getAsJsonArray("instructions");
            instructions.add(gson.toJsonTree(instruction));
            write(root);
            return null;
        });
    }

    public List<FulInstruction> allFor(CardNumber cardNumber) {
        if (cardNumber == null) {
            return List.of();
        }
        JsonObject root = root();
        List<FulInstruction> result = new ArrayList<>();
        for (JsonElement element : root.getAsJsonArray("instructions")) {
            FulInstruction instruction = gson.fromJson(element, FulInstruction.class);
            if (instruction.cardNumber().equals(cardNumber)) {
                result.add(instruction);
            }
        }
        return List.copyOf(result);
    }

    @Override
    public void markApplied(CardNumber cardNumber, Set<FulInstructionId> instructionIds) {
        fileStore.locked(() -> {
            if (instructionIds.isEmpty()) {
                return null;
            }
            JsonObject root = root();
            JsonObject applied = root.getAsJsonObject("applied");
            JsonArray ids = applied.has(cardNumber.value()) ? applied.getAsJsonArray(cardNumber.value()) : new JsonArray();
            Set<String> existing = new HashSet<>();
            for (JsonElement element : ids) {
                existing.add(element.getAsString());
            }
            for (FulInstructionId id : instructionIds) {
                if (existing.add(id.value())) {
                    ids.add(id.value());
                }
            }
            applied.add(cardNumber.value(), ids);
            write(root);
            return null;
        });
    }

    @Override
    public void markFailed(CardNumber cardNumber, List<FulInstructionFailure> failures) {
        fileStore.locked(() -> {
            if (failures == null || failures.isEmpty()) {
                return null;
            }
            JsonObject root = root();
            JsonObject failed = root.getAsJsonObject("failed");
            JsonArray records = failed.has(cardNumber.value())
                    ? failed.getAsJsonArray(cardNumber.value())
                    : new JsonArray();
            Set<FulInstructionId> existing = new HashSet<>();
            for (JsonElement element : records) {
                existing.add(gson.fromJson(element, FulInstructionFailure.class).instruction().instructionId());
            }
            for (FulInstructionFailure failure : failures) {
                if (!failure.instruction().cardNumber().equals(cardNumber)) {
                    throw new IllegalArgumentException("FUL failure card number does not match repository key");
                }
                if (existing.add(failure.instruction().instructionId())) {
                    records.add(gson.toJsonTree(failure));
                }
            }
            failed.add(cardNumber.value(), records);
            write(root);
            return null;
        });
    }

    @Override
    public List<FulInstructionFailure> failuresFor(CardNumber cardNumber) {
        return failureRecordsFor(root(), cardNumber);
    }

    @Override
    public void expireBefore(Instant cutoff) {
        fileStore.locked(() -> {
            JsonObject root = root();
            JsonArray retained = new JsonArray();
            for (JsonElement element : root.getAsJsonArray("instructions")) {
                FulInstruction instruction = gson.fromJson(element, FulInstruction.class);
                if (!instruction.issuedAt().isBefore(cutoff)) {
                    retained.add(element);
                }
            }
            root.add("instructions", retained);
            write(root);
            return null;
        });
    }

    private Set<FulInstructionId> appliedFor(JsonObject root, CardNumber cardNumber) {
        JsonObject applied = root.getAsJsonObject("applied");
        if (!applied.has(cardNumber.value())) {
            return Set.of();
        }
        Set<FulInstructionId> result = new HashSet<>();
        for (JsonElement element : applied.getAsJsonArray(cardNumber.value())) {
            result.add(new FulInstructionId(element.getAsString()));
        }
        return Set.copyOf(result);
    }

    private List<FulInstructionFailure> failureRecordsFor(JsonObject root, CardNumber cardNumber) {
        JsonObject failed = root.getAsJsonObject("failed");
        if (!failed.has(cardNumber.value())) {
            return List.of();
        }
        List<FulInstructionFailure> result = new ArrayList<>();
        for (JsonElement element : failed.getAsJsonArray(cardNumber.value())) {
            result.add(gson.fromJson(element, FulInstructionFailure.class));
        }
        return List.copyOf(result);
    }

    private JsonObject root() {
        if (!fileStore.exists(file)) {
            JsonObject root = new JsonObject();
            root.addProperty("schemaVersion", SCHEMA_VERSION);
            root.add("instructions", new JsonArray());
            root.add("applied", new JsonObject());
            root.add("failed", new JsonObject());
            return root;
        }
        try {
            JsonObject root = JsonParser.parseString(fileStore.readString(file)).getAsJsonObject();
            int schemaVersion = root.get("schemaVersion").getAsInt();
            if (schemaVersion != 1 && schemaVersion != SCHEMA_VERSION) {
                throw new IllegalStateException("unsupported FUL schema version");
            }
            if (!root.has("failed")) {
                root.add("failed", new JsonObject());
            }
            root.addProperty("schemaVersion", SCHEMA_VERSION);
            return root;
        } catch (IOException exception) {
            throw new IllegalStateException("failed to read FUL instructions", exception);
        }
    }

    private void write(JsonObject root) {
        try {
            fileStore.writeString(file, gson.toJson(root));
        } catch (IOException exception) {
            throw new IllegalStateException("failed to write FUL instructions", exception);
        }
    }
}
