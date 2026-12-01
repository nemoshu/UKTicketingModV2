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
        if (!nbt.getBooleanOr("indicatorPacket", false)
                || !(nbt.get("indicatorResultCode") instanceof net.minecraft.nbt.IntTag)
                || !(nbt.get("indicatorEmergencyFare") instanceof net.minecraft.nbt.ByteTag)
                || !(nbt.get("indicatorReceiptTick") instanceof net.minecraft.nbt.LongTag)) {
            throw new IllegalArgumentException("Incomplete indicator feedback");
        }
        return new ValidationIndicatorSnapshot(nbt.getInt("indicatorResultCode").orElseThrow(),
                nbt.getBoolean("indicatorEmergencyFare").orElseThrow(),
                nbt.getLong("indicatorReceiptTick").orElseThrow());
    }
}
