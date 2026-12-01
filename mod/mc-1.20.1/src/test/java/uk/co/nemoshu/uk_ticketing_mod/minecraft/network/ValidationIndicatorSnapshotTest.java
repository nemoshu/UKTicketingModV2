package uk.co.nemoshu.uk_ticketing_mod.minecraft.network;

import org.junit.jupiter.api.Test;

import java.util.Set;
import net.minecraft.nbt.CompoundTag;

import static org.junit.jupiter.api.Assertions.*;

final class ValidationIndicatorSnapshotTest {
    @Test
    void feedbackRoundTripsWithoutCardOrOperatorData() {
        var value = new ValidationIndicatorSnapshot(0, true, 120);
        CompoundTag nbt = value.toNbt();
        assertEquals(Set.of("indicatorPacket", "indicatorResultCode",
                "indicatorEmergencyFare", "indicatorReceiptTick"), nbt.getAllKeys());
        assertEquals(value, ValidationIndicatorSnapshot.fromNbt(nbt));
    }

    @Test
    void notYetPresentedAndRejectedStatesRoundTrip() {
        for (var value : new ValidationIndicatorSnapshot[] {
                new ValidationIndicatorSnapshot(-1, false, -1),
                new ValidationIndicatorSnapshot(75, false, 120)}) {
            assertEquals(value, ValidationIndicatorSnapshot.fromNbt(value.toNbt()));
        }
    }

    @Test
    void invalidFeedbackIsNotAcceptedAsAnEmergencySuccess() {
        assertThrows(IllegalArgumentException.class, () -> new ValidationIndicatorSnapshot(21, true, 120));
        assertThrows(IllegalArgumentException.class, () -> new ValidationIndicatorSnapshot(-2, false, 120));
        assertThrows(IllegalArgumentException.class, () -> ValidationIndicatorSnapshot.fromNbt(new CompoundTag()));
        var incomplete = new CompoundTag();
        incomplete.putBoolean("indicatorPacket", true);
        assertThrows(IllegalArgumentException.class, () -> ValidationIndicatorSnapshot.fromNbt(incomplete));
    }
}
