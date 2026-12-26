package uk.co.nemoshu.uk_ticketing_mod.minecraft.screen;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.PassengerOperatedMachineBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlocks;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModScreenHandlers;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomTravelcardQuote;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.ServerTicketingServices;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class PomScreenHandler extends AbstractContainerMenu {
    private final BlockPos pos;
    private PomSnapshot snapshot;
    private PomTravelcardQuote pendingTravelcardQuote;

    public record OpeningData(BlockPos pos, PomSnapshot snapshot) {
        public static final StreamCodec<RegistryFriendlyByteBuf, OpeningData> CODEC = StreamCodec.ofMember(
                (value, buf) -> {
                    buf.writeBlockPos(value.pos());
                    writeSnapshot(buf, value.snapshot());
                }, buf -> new OpeningData(buf.readBlockPos(), readSnapshot(buf)));
    }

    public PomScreenHandler(int syncId, Inventory inventory, OpeningData data) {
        this(syncId, inventory, data.pos(), data.snapshot());
    }

    public PomScreenHandler(
            int syncId,
            Inventory inventory,
            BlockPos pos,
            PomSnapshot snapshot
    ) {
        super(ModScreenHandlers.POM, syncId);
        this.pos = pos;
        this.snapshot = snapshot;
    }

    public BlockPos pos() {
        return pos;
    }

    public boolean administrator() {
        return snapshot.administrator();
    }

    public PomSnapshot snapshot() {
        return snapshot;
    }

    public void applySnapshot(PomSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    public Optional<PomTravelcardQuote> pendingTravelcardQuote() {
        return Optional.ofNullable(pendingTravelcardQuote);
    }

    public void setPendingTravelcardQuote(PomTravelcardQuote quote) {
        pendingTravelcardQuote = quote;
    }

    public void clearPendingTravelcardQuote() {
        pendingTravelcardQuote = null;
    }

    @Override
    public void removed(Player player) {
        clearPendingTravelcardQuote();
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).is(ModBlocks.PASSENGER_OPERATED_MACHINE)
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    public static ExtendedScreenHandlerFactory<OpeningData> factory(PassengerOperatedMachineBlockEntity entity) {
        return new ExtendedScreenHandlerFactory<>() {
            @Override
            public OpeningData getScreenOpeningData(ServerPlayer player) {
                return new OpeningData(entity.getBlockPos(),
                        ServerTicketingServices.forServer(player.level().getServer()).pomService().openSnapshot(player));
            }

            @Override
            public Component getDisplayName() {
                return Component.literal("Passenger Operated Machine");
            }

            @Override
            public AbstractContainerMenu createMenu(int syncId, Inventory playerInventory, Player player) {
                return new PomScreenHandler(
                        syncId,
                        playerInventory,
                        entity.getBlockPos(),
                        ServerTicketingServices.forServer(player.level().getServer()).pomService().openSnapshot(player)
                );
            }
        };
    }

    public static void writeSnapshot(FriendlyByteBuf buf, PomSnapshot snapshot) {
        buf.writeEnum(snapshot.view());
        buf.writeBoolean(snapshot.message().isPresent());
        snapshot.message().ifPresent(buf::writeUtf);
        buf.writeBoolean(snapshot.cardPresent());
        buf.writeBoolean(snapshot.cardNumber().isPresent());
        snapshot.cardNumber().ifPresent(cardNumber -> buf.writeUtf(cardNumber.value()));
        buf.writeUtf(snapshot.balanceDisplay());
        buf.writeVarInt(snapshot.currentTravelcards().size());
        snapshot.currentTravelcards().forEach(buf::writeUtf);
        buf.writeUtf(snapshot.currentConcessionLabel());
        writeProducts(buf, snapshot.travelcardProductOptions());
        buf.writeBoolean(snapshot.paymentPreview().isPresent());
        snapshot.paymentPreview().ifPresent(preview -> {
            buf.writeUtf(preview.productId());
            buf.writeUtf(preview.label());
            buf.writeLong(preview.pricePence());
            buf.writeVarInt(preview.zones().size());
            preview.zones().forEach(buf::writeVarInt);
            buf.writeUtf(preview.validFrom().toString());
            buf.writeUtf(preview.validUntil().toString());
        });
        writeConcessionClasses(buf, snapshot.concessionClassOptions());
        buf.writeBoolean(snapshot.administrator());
        writeRows(buf, snapshot.journeyHistoryRows());
    }

    public static PomSnapshot readSnapshot(FriendlyByteBuf buf) {
        PomView view = buf.readEnum(PomView.class);
        Optional<String> message = buf.readBoolean() ? Optional.of(buf.readUtf(256)) : Optional.empty();
        boolean cardPresent = buf.readBoolean();
        Optional<uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber> cardNumber = buf.readBoolean()
                ? Optional.of(new uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber(buf.readUtf(128)))
                : Optional.empty();
        String balanceDisplay = buf.readUtf(64);
        int travelcardCount = readCount(buf, 1);
        List<String> currentTravelcards = new ArrayList<>();
        for (int i = 0; i < travelcardCount; i++) {
            currentTravelcards.add(buf.readUtf(128));
        }
        String currentConcessionLabel = buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT);
        List<PomSnapshot.TravelcardProductOption> products = readProducts(buf);
        Optional<PomSnapshot.PaymentPreview> paymentPreview = Optional.empty();
        if (buf.readBoolean()) {
            String productId = buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT);
            String label = buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT);
            long pricePence = buf.readLong();
            int zoneCount = buf.readVarInt();
            if (zoneCount < 1 || zoneCount > 32) {
                throw new IllegalArgumentException("invalid payment preview zone count");
            }
            List<Integer> zones = new ArrayList<>();
            for (int i = 0; i < zoneCount; i++) {
                zones.add(buf.readVarInt());
            }
            paymentPreview = Optional.of(new PomSnapshot.PaymentPreview(productId, label, pricePence,
                    zones, java.time.LocalDate.parse(buf.readUtf(16)),
                    java.time.LocalDate.parse(buf.readUtf(16))));
        }
        List<PomSnapshot.ConcessionClassOption> concessionClasses = readConcessionClasses(buf);
        boolean administrator = buf.readBoolean();
        List<PomHistoryRow> rows = readRows(buf);
        return new PomSnapshot(
                view,
                message,
                cardPresent,
                cardNumber,
                balanceDisplay,
                currentTravelcards,
                currentConcessionLabel,
                products,
                paymentPreview,
                concessionClasses,
                administrator,
                rows
        );
    }

    private static List<PomSnapshot.TravelcardProductOption> readProducts(FriendlyByteBuf buf) {
        int size = readCount(buf, 3);
        List<PomSnapshot.TravelcardProductOption> products = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            products.add(new PomSnapshot.TravelcardProductOption(
                    buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT),
                    buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT),
                    buf.readUtf(64)
            ));
        }
        return products;
    }

    private static List<PomSnapshot.ConcessionClassOption> readConcessionClasses(FriendlyByteBuf buf) {
        int size = readCount(buf, 3);
        List<PomSnapshot.ConcessionClassOption> concessionClasses = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            concessionClasses.add(new PomSnapshot.ConcessionClassOption(
                    buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT),
                    buf.readUtf(PomSnapshot.CATALOGUE_TEXT_LIMIT),
                    buf.readUtf(64)
            ));
        }
        return concessionClasses;
    }

    private static void writeProducts(FriendlyByteBuf buf, List<PomSnapshot.TravelcardProductOption> products) {
        buf.writeVarInt(products.size());
        for (PomSnapshot.TravelcardProductOption option : products) {
            buf.writeUtf(option.id());
            buf.writeUtf(option.label());
            buf.writeUtf(option.details());
        }
    }

    private static void writeConcessionClasses(FriendlyByteBuf buf, List<PomSnapshot.ConcessionClassOption> concessionClasses) {
        buf.writeVarInt(concessionClasses.size());
        for (PomSnapshot.ConcessionClassOption option : concessionClasses) {
            buf.writeUtf(option.id());
            buf.writeUtf(option.label());
            buf.writeUtf(option.details());
        }
    }

    private static void writeRows(FriendlyByteBuf buf, List<PomHistoryRow> rows) {
        buf.writeVarInt(rows.size());
        for (PomHistoryRow row : rows) {
            buf.writeUtf(row.date());
            buf.writeUtf(row.time());
            buf.writeUtf(row.action());
            buf.writeUtf(row.chargeDisplay());
            buf.writeUtf(row.balanceDisplay());
            buf.writeBoolean(row.capReducedCharge());
            buf.writeBoolean(row.incomplete());
        }
    }

    private static List<PomHistoryRow> readRows(FriendlyByteBuf buf) {
        int size = readCount(buf, 7);
        List<PomHistoryRow> rows = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            rows.add(new PomHistoryRow(
                    buf.readUtf(64),
                    buf.readUtf(64),
                    buf.readUtf(256),
                    buf.readUtf(64),
                    buf.readUtf(64),
                    buf.readBoolean(),
                    buf.readBoolean()
            ));
        }
        return rows;
    }

    private static int readCount(FriendlyByteBuf buf, int minimumBytesPerEntry) {
        int count = buf.readVarInt();
        if (count < 0 || count > buf.readableBytes() / minimumBytesPerEntry) {
            throw new IllegalArgumentException("invalid snapshot collection size");
        }
        return count;
    }
}
