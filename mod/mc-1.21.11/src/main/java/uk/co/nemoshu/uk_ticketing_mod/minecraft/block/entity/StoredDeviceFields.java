package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import com.mojang.serialization.Codec;
import java.util.Optional;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;

final class StoredDeviceFields {
    private StoredDeviceFields() { }

    static Optional<ValidationDeviceMode> mode(ValueInput input, ValidationDeviceMode fallback) {
        return input.read("mode", Codec.PASSTHROUGH)
                .map(value -> value.asString().result().flatMap(ValidationDeviceMode::parse))
                .orElseGet(() -> Optional.of(fallback));
    }

    static boolean flag(ValueInput input, String key, boolean absentDefault) {
        // A present malformed flag must not become an enabled default.
        return input.read(key, Codec.PASSTHROUGH).map(value -> value.asBoolean(false)).orElse(absentDefault);
    }

    static void writeStation(ValueOutput output, Optional<StationId> station) {
        output.discard("stationId");
        station.ifPresent(value -> output.putString("stationId", value.value()));
    }

    static Optional<StationId> readStation(ValueInput input) {
        return input.getString("stationId").filter(value -> !value.isBlank()).map(StationId::new);
    }
}
