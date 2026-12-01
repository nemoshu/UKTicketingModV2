package uk.co.nemoshu.uk_ticketing_mod.core.persistence;

import com.google.gson.JsonObject;

public interface JsonCodec<T> {
    JsonObject encode(T value);

    T decode(JsonObject value);
}
