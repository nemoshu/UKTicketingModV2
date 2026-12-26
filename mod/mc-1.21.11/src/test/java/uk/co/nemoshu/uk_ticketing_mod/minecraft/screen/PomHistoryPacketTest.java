package uk.co.nemoshu.uk_ticketing_mod.minecraft.screen;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import net.minecraft.network.FriendlyByteBuf;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PomHistoryPacketTest {
    @Test
    void catalogueAndPaymentRetainFullConfiguredKeysAndNames() {
        String key = "k".repeat(128);
        String name = "é".repeat(128);
        LocalDate start = LocalDate.of(2026, 10, 19);
        var product = new PomSnapshot.TravelcardProductOption(key + "1", name + "1", "Weekly");
        var concession = new PomSnapshot.ConcessionClassOption(key + "2", name + "2", "Student");
        var preview = new PomSnapshot.PaymentPreview(product.id(), product.label(), 4270,
                List.of(1, 2), start, start.plusDays(6));
        var snapshot = new PomSnapshot(PomView.TRAVELCARD_PAYMENT, Optional.empty(), true,
                Optional.of(new CardNumber("1234567890")), "£10.00", List.of(), concession.label(),
                List.of(product), Optional.of(preview), List.of(concession), true, List.of());
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PomScreenHandler.writeSnapshot(buffer, snapshot);
            assertEquals(snapshot, PomScreenHandler.readSnapshot(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void screenPacketRetainsCurrentTravelcardDetailsBesideBalance() {
        PomSnapshot snapshot = new PomSnapshot(PomView.CARD_HOME, Optional.empty(), true,
                Optional.of(new CardNumber("1234567890")), "£10.00",
                List.of("Zones 1-2 until 25/10/2026", "Zones 2-3 until 01/11/2026"),
                "Adult", List.of(), Optional.empty(), List.of(), false, List.of());
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PomScreenHandler.writeSnapshot(buffer, snapshot);
            assertEquals(snapshot, PomScreenHandler.readSnapshot(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void paymentPreviewRoundTripsWithTypedPriceAndDates() {
        PomSnapshot.PaymentPreview preview = new PomSnapshot.PaymentPreview("weekly-12", "Weekly Travelcard",
                4270, List.of(1, 2), LocalDate.of(2026, 10, 19), LocalDate.of(2026, 10, 25));
        PomSnapshot snapshot = new PomSnapshot(PomView.TRAVELCARD_PAYMENT, Optional.empty(), true,
                Optional.of(new CardNumber("1234567890")), "£10.00", List.of(), "Adult", List.of(),
                Optional.of(preview), List.of(), false, List.of());
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            PomScreenHandler.writeSnapshot(buffer, snapshot);
            assertEquals(snapshot, PomScreenHandler.readSnapshot(buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }

    @Test
    void screenPacketRetainsCappedAndUncappedRows() throws Exception {
        List<PomHistoryRow> rows = List.of(new PomHistoryRow("17 June", "10:00", "A to B", "0.90", "9.10", true),
                new PomHistoryRow("", "10:30", "Bus 1", "0.00", "9.10", false),
                new PomHistoryRow("18 June", "11:00", "A to [No touch-out]", "3.00", "6.10", false, true));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var write = PomScreenHandler.class.getDeclaredMethod("writeRows", FriendlyByteBuf.class, List.class);
            var read = PomScreenHandler.class.getDeclaredMethod("readRows", FriendlyByteBuf.class);
            write.setAccessible(true);
            read.setAccessible(true);
            write.invoke(null, buffer, rows);
            assertEquals(rows, read.invoke(null, buffer));
            assertEquals(0, buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
