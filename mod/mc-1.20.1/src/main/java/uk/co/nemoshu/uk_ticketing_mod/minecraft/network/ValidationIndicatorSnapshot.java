package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/** Minimal client feedback; never carries card or operator-configuration data. */
public record ValidationIndicatorSnapshot(int resultCode, boolean emergencyFare, long receiptTick) {
    public ValidationIndicatorSnapshot {
        if (resultCode < -1 || receiptTick < -1 || emergencyFare && resultCode != 0) {
            throw new IllegalArgumentException("Invalid indicator feedback");
        }
    }

    public CompoundTag toNbt() {
        CompoundTag nbt = new CompoundTag();
        nbt.putBoolean("indicatorPacket", true);
        nbt.putInt("indicatorResultCode", resultCode);
        nbt.putBoolean("indicatorEmergencyFare", emergencyFare);
        nbt.putLong("indicatorReceiptTick", receiptTick);
        return nbt;
    }

    public static ValidationIndicatorSnapshot fromNbt(CompoundTag nbt) {
        if (!nbt.getBoolean("indicatorPacket")
                || !nbt.contains("indicatorResultCode", Tag.TAG_INT)
                || !nbt.contains("indicatorEmergencyFare", Tag.TAG_BYTE)
                || !nbt.contains("indicatorReceiptTick", Tag.TAG_LONG)) {
            throw new IllegalArgumentException("Incomplete indicator feedback");
        }
        return new ValidationIndicatorSnapshot(nbt.getInt("indicatorResultCode"), nbt.getBoolean("indicatorEmergencyFare"),
                nbt.getLong("indicatorReceiptTick"));
    }
}
