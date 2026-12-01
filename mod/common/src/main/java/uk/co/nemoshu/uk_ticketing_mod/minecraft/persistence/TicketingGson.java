package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CapIdentity;
import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FareScaleId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.FulInstructionId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Zone;
import uk.co.nemoshu.uk_ticketing_mod.core.common.ZoneSet;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;

import java.io.IOException;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public final class TicketingGson {
    private TicketingGson() {
    }

    public static Gson create() {
        return builder()
                .setPrettyPrinting()
                .create();
    }

    public static Gson createCompact() {
        return builder().create();
    }

    private static GsonBuilder builder() {
        return new GsonBuilder()
                .registerTypeAdapterFactory(new OptionalTypeAdapterFactory())
                .registerTypeAdapter(Money.class, new MoneyAdapter())
                .registerTypeAdapter(CardNumber.class, new CardNumberAdapter())
                .registerTypeAdapter(DeviceId.class, new DeviceIdAdapter())
                .registerTypeAdapter(StationId.class, new StationIdAdapter())
                .registerTypeAdapter(RouteId.class, new RouteIdAdapter())
                .registerTypeAdapter(FareScaleId.class, new FareScaleIdAdapter())
                .registerTypeAdapter(CapIdentity.class, new CapIdentityAdapter())
                .registerTypeAdapter(FulInstructionId.class, new FulInstructionIdAdapter())
                .registerTypeAdapter(Zone.class, new ZoneAdapter())
                .registerTypeAdapter(ZoneSet.class, new ZoneSetAdapter())
                .registerTypeAdapter(Instant.class, new InstantAdapter())
                .registerTypeAdapter(LocalDate.class, new LocalDateAdapter())
                .registerTypeAdapter(UUID.class, new UuidAdapter());
    }

    private static final class MoneyAdapter implements JsonSerializer<Money>, JsonDeserializer<Money> {
        @Override
        public JsonElement serialize(Money value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.pence());
        }

        @Override
        public Money deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return Money.ofPence(value.getAsLong());
        }
    }

    private static final class CardNumberAdapter implements JsonSerializer<CardNumber>, JsonDeserializer<CardNumber> {
        @Override
        public JsonElement serialize(CardNumber value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public CardNumber deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new CardNumber(value.getAsString());
        }
    }

    private static final class DeviceIdAdapter implements JsonSerializer<DeviceId>, JsonDeserializer<DeviceId> {
        @Override
        public JsonElement serialize(DeviceId value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public DeviceId deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new DeviceId(value.getAsString());
        }
    }

    private static final class StationIdAdapter implements JsonSerializer<StationId>, JsonDeserializer<StationId> {
        @Override
        public JsonElement serialize(StationId value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public StationId deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new StationId(value.getAsString());
        }
    }

    private static final class RouteIdAdapter implements JsonSerializer<RouteId>, JsonDeserializer<RouteId> {
        @Override
        public JsonElement serialize(RouteId value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public RouteId deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new RouteId(value.getAsString());
        }
    }

    private static final class FareScaleIdAdapter implements JsonSerializer<FareScaleId>, JsonDeserializer<FareScaleId> {
        @Override
        public JsonElement serialize(FareScaleId value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public FareScaleId deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new FareScaleId(value.getAsString());
        }
    }

    private static final class CapIdentityAdapter implements JsonSerializer<CapIdentity>, JsonDeserializer<CapIdentity> {
        @Override
        public JsonElement serialize(CapIdentity value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public CapIdentity deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new CapIdentity(value.getAsString());
        }
    }

    private static final class FulInstructionIdAdapter implements JsonSerializer<FulInstructionId>, JsonDeserializer<FulInstructionId> {
        @Override
        public JsonElement serialize(FulInstructionId value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.value());
        }

        @Override
        public FulInstructionId deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new FulInstructionId(value.getAsString());
        }
    }

    private static final class ZoneAdapter implements JsonSerializer<Zone>, JsonDeserializer<Zone> {
        @Override
        public JsonElement serialize(Zone value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.number());
        }

        @Override
        public Zone deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return new Zone(value.getAsInt());
        }
    }

    private static final class ZoneSetAdapter implements JsonSerializer<ZoneSet>, JsonDeserializer<ZoneSet> {
        @Override
        public JsonElement serialize(ZoneSet value, Type type, com.google.gson.JsonSerializationContext context) {
            JsonArray array = new JsonArray();
            for (Integer number : value.numbers()) {
                array.add(number);
            }
            return array;
        }

        @Override
        public ZoneSet deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            JsonArray array = value.getAsJsonArray();
            int[] numbers = new int[array.size()];
            for (int i = 0; i < array.size(); i++) {
                numbers[i] = array.get(i).getAsInt();
            }
            return ZoneSet.fromNumbers(numbers);
        }
    }

    private static final class InstantAdapter implements JsonSerializer<Instant>, JsonDeserializer<Instant> {
        @Override
        public JsonElement serialize(Instant value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.toString());
        }

        @Override
        public Instant deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return Instant.parse(value.getAsString());
        }
    }

    private static final class LocalDateAdapter implements JsonSerializer<LocalDate>, JsonDeserializer<LocalDate> {
        @Override
        public JsonElement serialize(LocalDate value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.toString());
        }

        @Override
        public LocalDate deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return LocalDate.parse(value.getAsString());
        }
    }

    private static final class UuidAdapter implements JsonSerializer<UUID>, JsonDeserializer<UUID> {
        @Override
        public JsonElement serialize(UUID value, Type type, com.google.gson.JsonSerializationContext context) {
            return new JsonPrimitive(value.toString());
        }

        @Override
        public UUID deserialize(JsonElement value, Type type, com.google.gson.JsonDeserializationContext context) {
            return UUID.fromString(value.getAsString());
        }
    }

    private static final class OptionalTypeAdapterFactory implements TypeAdapterFactory {
        @Override
        public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
            if (type.getRawType() != Optional.class || !(type.getType() instanceof ParameterizedType parameterizedType)) {
                return null;
            }
            Type valueType = parameterizedType.getActualTypeArguments()[0];
            TypeAdapter<?> valueAdapter = gson.getAdapter(TypeToken.get(valueType));
            @SuppressWarnings("unchecked")
            TypeAdapter<T> adapter = (TypeAdapter<T>) new OptionalAdapter<>(valueAdapter);
            return adapter;
        }
    }

    private static final class OptionalAdapter<E> extends TypeAdapter<Optional<E>> {
        private final TypeAdapter<E> valueAdapter;

        @SuppressWarnings("unchecked")
        private OptionalAdapter(TypeAdapter<?> valueAdapter) {
            this.valueAdapter = (TypeAdapter<E>) valueAdapter;
        }

        @Override
        public void write(JsonWriter out, Optional<E> value) throws IOException {
            if (value == null || value.isEmpty()) {
                out.nullValue();
                return;
            }
            valueAdapter.write(out, value.get());
        }

        @Override
        public Optional<E> read(JsonReader in) throws IOException {
            if (in.peek() == JsonToken.NULL) {
                in.nextNull();
                return Optional.empty();
            }
            return Optional.ofNullable(valueAdapter.read(in));
        }
    }
}
