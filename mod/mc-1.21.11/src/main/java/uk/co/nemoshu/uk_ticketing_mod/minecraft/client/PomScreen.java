package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.PomPayloads;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomScreenHandler;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomHistoryRow;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomMoneyFormatter;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.service.PomZoneRangeFormatter;
import uk.co.nemoshu.uk_ticketing_mod.core.common.Money;
import uk.co.nemoshu.uk_ticketing_mod.presentation.UkDateDisplay;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.List;
import java.util.Optional;

public final class PomScreen extends AbstractContainerScreen<PomScreenHandler> {
    private static final List<PresetAmount> PRESET_AMOUNTS = List.of(
            new PresetAmount("top_up_500", "£5.00"),
            new PresetAmount("top_up_1000", "£10.00"),
            new PresetAmount("top_up_1500", "£15.00"),
            new PresetAmount("top_up_2000", "£20.00"),
            new PresetAmount("top_up_3000", "£30.00"),
            new PresetAmount("top_up_5000", "£50.00"),
            new PresetAmount("top_up_6000", "£60.00"),
            new PresetAmount("top_up_8500", "£85.00")
    );
    private static final int OPTIONS_PER_PAGE = 4;

    private final PomViewState presentation;
    private EditBox refundField;
    private int travelcardPage = 0;
    private int currentTravelcardIndex = 0;
    private int concessionPage = 0;
    private String pendingSelection = "";
    private boolean paymentSubmissionPending;

    public PomScreen(PomScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        imageWidth = PomScreenLayout.PANEL_WIDTH;
        imageHeight = PomScreenLayout.PANEL_HEIGHT;
        presentation = new PomViewState(handler.snapshot().view());
    }

    public void applyResult(boolean success, String message, Optional<PomSnapshot> snapshot) {
        pendingSelection = "";
        paymentSubmissionPending = false;
        snapshot.ifPresent(menu::applySnapshot);
        presentation.applyResult(success, message, snapshot.map(PomSnapshot::view));
        rebuildWidgets();
    }

    public void setStatus(boolean success, String message) {
        applyResult(success, message, Optional.empty());
    }

    @Override
    protected void init() {
        super.init();
        refundField = null;
        int x = PomScreenLayout.centeredPanelX(width);
        int y = PomScreenLayout.centeredPanelY(height);
        switch (presentation.view()) {
            case NO_CARD_MAIN -> initNoCardMain(x, y);
            case PURCHASE_OYSTER -> initPurchaseOyster(x, y);
            case CARD_HOME -> initCardHome(x, y);
            case JOURNEY_HISTORY -> initJourneyHistory(x, y);
            case TRAVELCARD_PRODUCTS -> initTravelcards(x, y);
            case TRAVELCARD_PAYMENT -> initTravelcardPayment(x, y);
            case ADMIN_AUTHENTICATE -> initAdminAuthenticate(x, y);
            case ADMIN_DASHBOARD -> initAdminDashboard(x, y);
            case REFUND -> initRefund(x, y);
            case CONCESSION -> initConcession(x, y);
        }
    }

    private void initNoCardMain(int x, int y) {
        int buttonX = x + PomScreenLayout.centeredOffset(148);
        button(buttonX, y + 52, 148, 20, "Purchase Nautilus", () -> open(PomView.PURCHASE_OYSTER));
        button(buttonX, y + 80, 148, 20, "Advanced Options", () -> open(PomView.ADMIN_AUTHENTICATE));
    }

    private void initPurchaseOyster(int x, int y) {
        addPresetGrid(x + PomScreenLayout.centeredOffset(168), y + 42, "issue");
        backButton(x, y, PomView.NO_CARD_MAIN);
    }

    private void initCardHome(int x, int y) {
        List<String> currentTravelcards = menu.snapshot().currentTravelcards();
        if (currentTravelcards.size() > 1) {
            button(x + 238, y + 62, 18, 16, "<", () -> {
                currentTravelcardIndex = (currentTravelcardIndex - 1 + currentTravelcards.size()) % currentTravelcards.size();
            });
            button(x + 260, y + 62, 18, 16, ">", () -> {
                currentTravelcardIndex = (currentTravelcardIndex + 1) % currentTravelcards.size();
            });
        }
        addCompactPresetGrid(x + 31, y + 94, "top_up");
        button(x + 44, y + 148, 92, 20, "History", () -> send("history", ""));
        button(x + 156, y + 148, 92, 20, "Travelcards", () -> open(PomView.TRAVELCARD_PRODUCTS));
        button(
                x + PomScreenLayout.centeredOffset(148),
                y + PomScreenLayout.FOOTER_Y,
                148,
                20,
                "Advanced Options",
                () -> open(PomView.ADMIN_AUTHENTICATE)
        );
    }

    private void initJourneyHistory(int x, int y) {
        backButton(x, y, PomView.CARD_HOME);
    }

    private void initTravelcards(int x, int y) {
        List<PomSnapshot.TravelcardProductOption> products = menu.snapshot().travelcardProductOptions();
        if (products.isEmpty()) {
            disabledButton(x + PomScreenLayout.centeredOffset(168), y + 82, 168, 20, "No Travelcards");
        } else {
            travelcardPage = clampPage(travelcardPage, products.size());
            addPageButtons(x, y + 42, travelcardPage, products.size(), page -> {
                travelcardPage = page;
                pendingSelection = "";
                rebuildWidgets();
            });
            addOptionButtons(products, travelcardPage, x + PomScreenLayout.centeredOffset(176), y + 58, "preview_travelcard");
        }
        backButton(x, y, PomView.CARD_HOME);
    }

    private void initTravelcardPayment(int x, int y) {
        button(x + PomScreenLayout.centeredOffset(120), y + 140, 120, 20,
                "Confirm", () -> {
                    paymentSubmissionPending = true;
                    send("confirm_travelcard", "");
                    rebuildWidgets();
                }).active = menu.snapshot().paymentPreview().isPresent() && !paymentSubmissionPending;
        button(x + 12, y + PomScreenLayout.FOOTER_Y, 58, 20,
                "Back", () -> send("cancel_travelcard", "")).active = !paymentSubmissionPending;
    }

    private void initAdminAuthenticate(int x, int y) {
        button(x + PomScreenLayout.centeredOffset(148), y + 74, 148, 20, "Continue", () -> send("authenticate", ""));
        backButton(x, y, menu.snapshot().cardPresent() ? PomView.CARD_HOME : PomView.NO_CARD_MAIN);
    }

    private void initAdminDashboard(int x, int y) {
        boolean cardPresent = menu.snapshot().cardPresent();
        int buttonX = x + PomScreenLayout.centeredOffset(148);
        button(buttonX, y + 58, 148, 20, "Issue Refund", () -> open(PomView.REFUND)).active = cardPresent;
        button(buttonX, y + 86, 148, 20, "Set Concession", () -> open(PomView.CONCESSION)).active = cardPresent;
        backButton(x, y, cardPresent ? PomView.CARD_HOME : PomView.NO_CARD_MAIN);
    }

    private void initRefund(int x, int y) {
        int fieldX = x + PomScreenLayout.centeredOffset(80);
        refundField = new EditBox(font, fieldX, y + 68, 80, 20, Component.literal("Refund"));
        refundField.setValue("£2.50");
        addRenderableWidget(refundField);
        button(x + PomScreenLayout.centeredOffset(88), y + 98, 88, 20, "Refund", () -> send("refund", refundField.getValue()));
        backButton(x, y, PomView.ADMIN_DASHBOARD);
    }

    private void initConcession(int x, int y) {
        List<PomSnapshot.ConcessionClassOption> concessionClasses = menu.snapshot().concessionClassOptions();
        if (concessionClasses.isEmpty()) {
            disabledButton(x + PomScreenLayout.centeredOffset(168), y + 82, 168, 20, "No Concessions");
        } else {
            concessionPage = clampPage(concessionPage, concessionClasses.size());
            addPageButtons(x, y + 42, concessionPage, concessionClasses.size(), page -> {
                concessionPage = page;
                pendingSelection = "";
                rebuildWidgets();
            });
            addConcessionButtons(concessionClasses, concessionPage, x + PomScreenLayout.centeredOffset(176), y + 58);
        }
        backButton(x, y, PomView.ADMIN_DASHBOARD);
    }

    private void addPresetGrid(int x, int y, String action) {
        for (int i = 0; i < PRESET_AMOUNTS.size(); i++) {
            PresetAmount amount = PRESET_AMOUNTS.get(i);
            int column = i % 2;
            int row = i / 2;
            button(x + column * 90, y + row * 24, 78, 20, amount.label(), () -> send(action, amount.id()));
        }
    }

    private void addCompactPresetGrid(int x, int y, String action) {
        for (int i = 0; i < PRESET_AMOUNTS.size(); i++) {
            PresetAmount amount = PRESET_AMOUNTS.get(i);
            button(x + (i % 4) * 60, y + (i / 4) * 24, 56, 20,
                    amount.label(), () -> send(action, amount.id()));
        }
    }

    private void addOptionButtons(List<PomSnapshot.TravelcardProductOption> options, int page, int x, int y, String action) {
        int start = page * OPTIONS_PER_PAGE;
        for (int offset = 0; offset < OPTIONS_PER_PAGE && start + offset < options.size(); offset++) {
            PomSnapshot.TravelcardProductOption option = options.get(start + offset);
            optionButton(
                    x,
                    y + offset * 26,
                    action,
                    option.id(),
                    option.label(),
                    option.details()
            );
        }
    }

    private void addConcessionButtons(List<PomSnapshot.ConcessionClassOption> options, int page, int x, int y) {
        int start = page * OPTIONS_PER_PAGE;
        for (int offset = 0; offset < OPTIONS_PER_PAGE && start + offset < options.size(); offset++) {
            PomSnapshot.ConcessionClassOption option = options.get(start + offset);
            optionButton(
                    x,
                    y + offset * 26,
                    "concession",
                    option.id(),
                    option.label(),
                    option.details()
            );
        }
    }

    private void addPageButtons(int x, int y, int page, int optionCount, PageChange pageChange) {
        int pageCount = pageCount(optionCount);
        if (pageCount <= 1) {
            return;
        }
        button(x + 20, y, 24, 20, "<", () -> pageChange.change(Math.max(0, page - 1)));
        button(x + imageWidth - 44, y, 24, 20, ">", () -> pageChange.change(Math.min(pageCount - 1, page + 1)));
    }

    private void backButton(int x, int y, PomView destination) {
        button(x + 12, y + PomScreenLayout.FOOTER_Y, 58, 20, "Back", () -> open(destination));
    }

    private Button button(int x, int y, int width, int height, String label, Runnable action) {
        Button button = Button.builder(Component.literal(label), ignored -> action.run())
                .bounds(x, y, width, height)
                .build();
        addRenderableWidget(button);
        return button;
    }

    private void optionButton(int x, int y, String action, String id, String label, String details) {
        String key = PomOptionPresentation.selectionKey(action, id);
        boolean awaitingConfirmation = key.equals(pendingSelection);
        Button button = Button.builder(
                        Component.literal(PomOptionPresentation.buttonLabel(label, awaitingConfirmation)),
                        ignored -> selectOption(action, id)
                )
                .bounds(x, y, 176, 20)
                .tooltip(Tooltip.create(Component.literal(PomOptionPresentation.tooltip(label, details))))
                .build();
        addRenderableWidget(button);
    }

    private void selectOption(String action, String id) {
        if (action.equals("preview_travelcard")) {
            presentation.showStatus(presentation.statusSuccess(), "");
            send(action, id);
            return;
        }
        String key = PomOptionPresentation.selectionKey(action, id);
        if (!key.equals(pendingSelection)) {
            pendingSelection = key;
            presentation.showStatus(true, PomOptionPresentation.confirmationMessage(action));
            rebuildWidgets();
            return;
        }
        pendingSelection = "";
        presentation.showStatus(true, "Applying selection...");
        rebuildWidgets();
        send(action, id);
    }

    private void disabledButton(int x, int y, int width, int height, String label) {
        Button button = button(x, y, width, height, label, () -> {
        });
        button.active = false;
    }

    private void open(PomView nextView) {
        pendingSelection = "";
        presentation.navigate(nextView);
        rebuildWidgets();
    }

    private void send(String action, String value) {
        ClientPlayNetworking.send(new PomPayloads.Command(menu.pos(), action, value == null ? "" : value));
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        super.render(context, mouseX, mouseY, delta);
        renderTooltip(context, mouseX, mouseY);
        drawHistoryTooltip(context, mouseX, mouseY);
    }

    @Override
    public void renderContents(GuiGraphics context, int mouseX, int mouseY, float delta) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        context.fill(x, y, x + imageWidth, y + imageHeight, 0xEE20242A);
        // The 1.21.11 contents pass renders widgets before our labels.
        super.renderContents(context, mouseX, mouseY, delta);
        context.drawString(font, Component.literal(titleForView()), x + 10, y + 10, 0xFFFFFFFF, false);
        drawViewText(context, x, y);
        int statusColor = presentation.statusSuccess() ? 0xFF80FF80 : 0xFFFF8080;
        context.drawWordWrap(
                font,
                Component.literal(presentation.status()),
                x + 10,
                y + (presentation.view() == PomView.ADMIN_DASHBOARD
                        ? PomScreenLayout.ADMIN_STATUS_Y : PomScreenLayout.STATUS_Y),
                imageWidth - 20,
                statusColor
        );
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        // The panel is submitted in renderContents before its widgets.
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        // This screen supplies its own view title in the panel's reserved title row.
    }

    private void drawViewText(GuiGraphics context, int x, int y) {
        PomSnapshot snapshot = menu.snapshot();
        switch (presentation.view()) {
            case NO_CARD_MAIN -> context.drawWordWrap(font, Component.literal("Present a Nautilus Card for top-up, balance, and history."), x + 22, y + 118, 200, 0xFFD8DDE8);
            case PURCHASE_OYSTER -> context.drawString(font, Component.literal("Opening balance"), x + 34, y + 28, 0xFFD8DDE8, false);
            case CARD_HOME -> {
                context.drawString(font, Component.literal("Current balance: " + snapshot.balanceDisplay()), x + 24, y + 34, 0xFFFFFFFF, false);
                List<String> currentTravelcards = snapshot.currentTravelcards();
                if (!currentTravelcards.isEmpty()) {
                    int index = Math.min(currentTravelcardIndex, currentTravelcards.size() - 1);
                    context.drawString(font, Component.literal(currentTravelcards.get(index)), x + 24, y + 48, 0xFFD8DDE8, false);
                }
                context.drawString(font, Component.literal("Top up"), x + 31, y + 82, 0xFFD8DDE8, false);
            }
            case JOURNEY_HISTORY -> drawHistoryTable(context, x, y);
            case TRAVELCARD_PRODUCTS -> drawProductDetails(context, x, y, snapshot.travelcardProductOptions(), travelcardPage);
            case TRAVELCARD_PAYMENT -> drawTravelcardPayment(context, x, y, snapshot.paymentPreview());
            case ADMIN_AUTHENTICATE -> context.drawWordWrap(font, Component.literal("Operator permission is required for advanced options."), x + 36, y + 46, 172, 0xFFD8DDE8);
            case ADMIN_DASHBOARD -> context.drawString(font, Component.literal(snapshot.cardPresent() ? "Card administration" : "No card presented"), x + 56, y + 34, 0xFFD8DDE8, false);
            case REFUND -> context.drawString(font, Component.literal("Amount"), x + 82, y + 54, 0xFFD8DDE8, false);
            case CONCESSION -> drawConcessionDetails(context, x, y, snapshot.concessionClassOptions(), concessionPage);
        }
    }

    private void drawTravelcardPayment(GuiGraphics context, int x, int y,
                                       Optional<PomSnapshot.PaymentPreview> preview) {
        if (preview.isEmpty()) {
            context.drawString(font, Component.literal("Selection unavailable"), x + 34, y + 54, 0xFFFF8080, false);
            return;
        }
        PomSnapshot.PaymentPreview payment = preview.get();
        context.drawString(font, Component.literal(shortLabel(payment.label(), 38)), x + 34, y + 40, 0xFFD8DDE8, false);
        context.drawString(font, Component.literal("Price " + PomMoneyFormatter.pounds(Money.ofPence(payment.pricePence()))),
                x + 34, y + 60, 0xFFFFFFFF, false);
        context.drawString(font, Component.literal(PomZoneRangeFormatter.format(payment.zones())), x + 34, y + 80, 0xFFD8DDE8, false);
        context.drawString(font, Component.literal("Valid " + UkDateDisplay.date(payment.validFrom())
                        + " to " + UkDateDisplay.date(payment.validUntil())),
                x + 34, y + 100, 0xFFD8DDE8, false);
    }

    private void drawHistoryTable(GuiGraphics context, int x, int y) {
        context.drawString(font, Component.literal("Current balance: " + menu.snapshot().balanceDisplay()),
                x + PomScreenLayout.HISTORY_TABLE_X, y + 24, 0xFFFFFFFF, false);
        int tableY = y + PomScreenLayout.HISTORY_TABLE_Y;
        context.drawString(font, Component.literal("Date"), x + PomScreenLayout.HISTORY_DATE_X, tableY, 0xFFFFFFFF, false);
        context.drawString(font, Component.literal("Time"), x + PomScreenLayout.HISTORY_TIME_X, tableY, 0xFFFFFFFF, false);
        context.drawString(font, Component.literal("Journey / Action"), x + PomScreenLayout.HISTORY_ACTION_X, tableY, 0xFFFFFFFF, false);
        drawRightAligned(context, "Charge", x + PomScreenLayout.HISTORY_CHARGE_RIGHT, tableY, 0xFFFFFFFF);
        drawRightAligned(context, "Balance", x + PomScreenLayout.HISTORY_BALANCE_RIGHT, tableY, 0xFFFFFFFF);
        List<PomHistoryRow> rows = menu.snapshot().journeyHistoryRows();
        if (rows.isEmpty()) {
            context.drawString(font, Component.literal("No recent history"), x + 72, tableY + 28, 0xFFD8DDE8, false);
            return;
        }
        List<String> actionLabels = PomHistoryLabelFormatter.format(rows);
        for (int i = 0; i < rows.size(); i++) {
            PomHistoryRow row = rows.get(i);
            int rowY = y + PomScreenLayout.HISTORY_FIRST_ROW_Y + i * PomScreenLayout.HISTORY_ROW_HEIGHT;
            int color = row.incomplete() ? PomHistoryPresentation.INCOMPLETE_TEXT : 0xFFD8DDE8;
            if (row.incomplete()) {
                context.fill(x + PomScreenLayout.HISTORY_TABLE_X - 1, rowY,
                        x + PomScreenLayout.HISTORY_TABLE_X + PomScreenLayout.HISTORY_TABLE_WIDTH,
                        rowY + PomScreenLayout.HISTORY_ROW_HEIGHT, PomHistoryPresentation.INCOMPLETE_BACKGROUND);
            }
            context.drawString(font, Component.literal(row.date()), x + PomScreenLayout.HISTORY_DATE_X, rowY, color, false);
            context.drawString(font, Component.literal(row.time()), x + PomScreenLayout.HISTORY_TIME_X, rowY, color, false);
            if (row.capReducedCharge()) {
                drawCapIcon(context, x + PomScreenLayout.HISTORY_CAP_X, rowY);
            }
            drawHistoryAction(context, actionLabels.get(i), x + PomScreenLayout.HISTORY_ACTION_X, rowY, color, row.incomplete());
            drawHistoryMoney(context, row.chargeDisplay(), x + PomScreenLayout.HISTORY_CHARGE_RIGHT,
                    PomScreenLayout.HISTORY_CHARGE_WIDTH, rowY, color);
            drawHistoryMoney(context, row.balanceDisplay(), x + PomScreenLayout.HISTORY_BALANCE_RIGHT,
                    PomScreenLayout.HISTORY_BALANCE_WIDTH, rowY, color);
        }
    }

    private void drawCapIcon(GuiGraphics context, int x, int y) {
        for (int row = 0; row < PomHistoryPresentation.CAP_ICON.size(); row++) {
            String pixels = PomHistoryPresentation.CAP_ICON.get(row);
            for (int column = 0; column < pixels.length(); column++) {
                char pixel = pixels.charAt(column);
                if (pixel != ' ') {
                    context.fill(x + column, y + row, x + column + 1, y + row + 1,
                            pixel == 'g' ? PomHistoryPresentation.CAP_GREEN : 0xFFFFFFFF);
                }
            }
        }
    }

    private void drawHistoryAction(GuiGraphics context, String label, int x, int y, int color, boolean incomplete) {
        String[] lines = label.split("\n", -1);
        for (int line = 0; line < lines.length; line++) {
            float scale = Math.min(PomScreenLayout.HISTORY_JOURNEY_TEXT_SCALE,
                    (float) PomScreenLayout.HISTORY_ACTION_WIDTH / Math.max(1, font.width(lines[line])));
            context.pose().pushMatrix();
            context.pose().translate(x, y + line * PomScreenLayout.HISTORY_JOURNEY_LINE_HEIGHT
                    * PomScreenLayout.HISTORY_JOURNEY_TEXT_SCALE);
            context.pose().scale(scale, scale);
            context.drawString(font, PomHistoryPresentation.actionLine(lines[line], incomplete), 0, 0, color, false);
            context.pose().popMatrix();
        }
    }

    private void drawHistoryMoney(GuiGraphics context, String value, int rightEdge, int width, int y, int color) {
        int textWidth = Math.max(1, font.width(value));
        float scale = Math.min(0.8F, (float) width / textWidth);
        context.pose().pushMatrix();
        context.pose().translate(rightEdge - textWidth * scale, y);
        context.pose().scale(scale, scale);
        context.drawString(font, Component.literal(value), 0, 0, color, false);
        context.pose().popMatrix();
    }

    private void drawRightAligned(GuiGraphics context, String value, int rightEdge, int y, int color) {
        int textX = PomScreenLayout.rightAlignedOffset(rightEdge, font.width(value));
        context.drawString(font, Component.literal(value), textX, y, color, false);
    }

    private void drawHistoryTooltip(GuiGraphics context, int mouseX, int mouseY) {
        if (presentation.view() != PomView.JOURNEY_HISTORY) {
            return;
        }
        int x = PomScreenLayout.centeredPanelX(width);
        int y = PomScreenLayout.centeredPanelY(height);
        PomHistoryPresentation.hoveredAction(
                menu.snapshot().journeyHistoryRows(), mouseX, mouseY, x, y
        ).ifPresent(action -> context.setTooltipForNextFrame(
                font,
                font.split(Component.literal(action), PomHistoryPresentation.tooltipWrapWidth(width)),
                mouseX,
                mouseY
        ));
    }

    private void drawProductDetails(GuiGraphics context, int x, int y, List<PomSnapshot.TravelcardProductOption> options, int page) {
        context.drawString(font, Component.literal("Travelcard products"), x + 34, y + 28, 0xFFD8DDE8, false);
        drawOptionDetails(context, x, y, options, page);
    }

    private void drawConcessionDetails(GuiGraphics context, int x, int y, List<PomSnapshot.ConcessionClassOption> options, int page) {
        context.drawString(font, Component.literal("Current " + menu.snapshot().currentConcessionLabel()), x + 34, y + 28, 0xFFD8DDE8, false);
        int start = page * OPTIONS_PER_PAGE;
        for (int offset = 0; offset < OPTIONS_PER_PAGE && start + offset < options.size(); offset++) {
            PomSnapshot.ConcessionClassOption option = options.get(start + offset);
            context.drawString(font, Component.literal(shortLabel(option.details(), 26)), x + 34, y + 82 + offset * 26, 0xFF9BA8B8, false);
        }
    }

    private void drawOptionDetails(GuiGraphics context, int x, int y, List<PomSnapshot.TravelcardProductOption> options, int page) {
        int start = page * OPTIONS_PER_PAGE;
        for (int offset = 0; offset < OPTIONS_PER_PAGE && start + offset < options.size(); offset++) {
            PomSnapshot.TravelcardProductOption option = options.get(start + offset);
            context.drawString(font, Component.literal(shortLabel(option.details(), 26)), x + 34, y + 82 + offset * 26, 0xFF9BA8B8, false);
        }
    }

    private String titleForView() {
        return switch (presentation.view()) {
            case NO_CARD_MAIN, PURCHASE_OYSTER -> "Tickets";
            case CARD_HOME -> "Nautilus Card";
            case JOURNEY_HISTORY -> "Journey history";
            case TRAVELCARD_PRODUCTS -> "Travelcards";
            case TRAVELCARD_PAYMENT -> "Payment";
            case ADMIN_AUTHENTICATE -> "Advanced Options";
            case ADMIN_DASHBOARD -> "Admin";
            case REFUND -> "Refund";
            case CONCESSION -> "Concession";
        };
    }

    private static int clampPage(int page, int optionCount) {
        return Math.min(Math.max(0, page), pageCount(optionCount) - 1);
    }

    private static int pageCount(int optionCount) {
        return Math.max(1, (optionCount + OPTIONS_PER_PAGE - 1) / OPTIONS_PER_PAGE);
    }

    private static String shortLabel(String label) {
        return shortLabel(label, 18);
    }

    private static String shortLabel(String label, int length) {
        if (label == null) {
            return "";
        }
        return label.length() <= length ? label : label.substring(0, Math.max(0, length - 1)) + ".";
    }

    private record PresetAmount(String id, String label) {
    }

    private interface PageChange {
        void change(int page);
    }
}
