package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.DeviceConfigurationPayloads;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.DeviceConfigurationScreenHandler;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.List;
import java.util.Optional;

public final class DeviceConfigurationScreen extends AbstractContainerScreen<DeviceConfigurationScreenHandler> {
    private EditBox configurationNumberField;
    private EditBox stationField;
    private EditBox labelField;
    private EditBox busIdField;
    private EditBox routeIdField;
    private EditBox driverSessionField;
    private EditBox farewiseJourneyField;
    private String configurationNumber;
    private String stationId;
    private String displayLabel;
    private String busId;
    private String routeId;
    private String driverSessionId;
    private String farewiseJourneyId;
    private boolean managedBinding;
    private boolean acceptsOyster;
    private String selectedMode;
    private final List<String> allowedModes;
    private DeviceConfigurationPayloads.EffectiveConfiguration effectiveConfiguration;
    private String status = "";
    private boolean statusSuccess = true;

    public DeviceConfigurationScreen(DeviceConfigurationScreenHandler handler, Inventory inventory, Component title) {
        super(handler, inventory, title);
        imageWidth = DeviceConfigurationPresentation.PANEL_WIDTH;
        imageHeight = DeviceConfigurationPresentation.PANEL_HEIGHT;
        configurationNumber = text(handler.configurationNumber());
        stationId = text(handler.stationId());
        displayLabel = text(handler.label());
        busId = text(handler.busId());
        routeId = text(handler.busRouteId());
        driverSessionId = text(handler.driverSessionId());
        farewiseJourneyId = text(handler.farewiseJourneyId());
        managedBinding = !configurationNumber.isBlank();
        acceptsOyster = handler.acceptsOyster();
        selectedMode = handler.currentMode();
        allowedModes = handler.allowedModes();
        effectiveConfiguration = new DeviceConfigurationPayloads.EffectiveConfiguration(
                handler.currentMode(), text(handler.stationId()), text(handler.busId()), text(handler.busRouteId()));
        if (!handler.modeValid()) {
            statusSuccess = false;
            status = "Stored mode is invalid; save a valid mode.";
        }
    }

    public void setStatus(boolean success, String message) {
        statusSuccess = success;
        status = message;
    }

    public void setStatus(boolean success, String message,
                          Optional<DeviceConfigurationPayloads.EffectiveConfiguration> effective) {
        setStatus(success, message);
        effective.ifPresent(value -> effectiveConfiguration = value);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        boolean inventoryKey = minecraft != null && minecraft.options.keyInventory.matches(keyCode, scanCode);
        if (DeviceConfigurationPresentation.suppressInventoryShortcut(
                getFocused() instanceof EditBox,
                inventoryKey
        )) {
            getFocused().keyPressed(keyCode, scanCode, modifiers);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void init() {
        super.init();
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        resetFields();
        ValidationDeviceForm form = form();
        DeviceConfigurationPresentation.Fields fields = DeviceConfigurationPresentation.fields(managedBinding, form);
        DeviceConfigurationPresentation.Layout layout = DeviceConfigurationPresentation.layout(fields);
        addRenderableWidget(Button.builder(Component.literal(sourceLabel()), button -> {
                    captureValues();
                    managedBinding = !managedBinding;
                    status = "";
                    statusSuccess = true;
                    rebuildWidgets();
                })
                .bounds(
                        x + DeviceConfigurationPresentation.LEFT_X,
                        y + DeviceConfigurationPresentation.SOURCE_BUTTON_Y,
                        DeviceConfigurationPresentation.FULL_WIDTH,
                        20
                )
                .build());
        if (fields.configurationNumber()) {
            configurationNumberField = field(
                    x + DeviceConfigurationPresentation.LEFT_X,
                    y + DeviceConfigurationPresentation.ROW_ONE_FIELD_Y,
                    DeviceConfigurationPresentation.FULL_WIDTH,
                    configurationNumber,
                    "Configuration number",
                    DeviceConfigurationPayloads.MAX_IDENTIFIER_LENGTH
            );
        }
        if (fields.label()) {
            labelField = field(
                    x + DeviceConfigurationPresentation.LEFT_X,
                    y + DeviceConfigurationPresentation.ROW_ONE_FIELD_Y,
                    DeviceConfigurationPresentation.COLUMN_WIDTH,
                    displayLabel,
                    "Label"
            );
        }
        if (fields.station()) {
            stationField = field(
                    x + DeviceConfigurationPresentation.RIGHT_X,
                    y + DeviceConfigurationPresentation.ROW_ONE_FIELD_Y,
                    DeviceConfigurationPresentation.COLUMN_WIDTH,
                    stationId,
                    "Station"
            );
        }
        if (fields.busContext()) {
            busIdField = field(
                    x + DeviceConfigurationPresentation.RIGHT_X,
                    y + DeviceConfigurationPresentation.ROW_ONE_FIELD_Y,
                    DeviceConfigurationPresentation.COLUMN_WIDTH,
                    busId,
                    "Bus"
            );
            routeIdField = field(
                    x + DeviceConfigurationPresentation.LEFT_X,
                    y + DeviceConfigurationPresentation.ROW_TWO_FIELD_Y,
                    DeviceConfigurationPresentation.COLUMN_WIDTH,
                    routeId,
                    "Route"
            );
            driverSessionField = field(
                    x + DeviceConfigurationPresentation.RIGHT_X,
                    y + DeviceConfigurationPresentation.ROW_TWO_FIELD_Y,
                    DeviceConfigurationPresentation.COLUMN_WIDTH,
                    driverSessionId,
                    "Driver session"
            );
            farewiseJourneyField = field(
                    x + DeviceConfigurationPresentation.LEFT_X,
                    y + DeviceConfigurationPresentation.ROW_THREE_FIELD_Y,
                    DeviceConfigurationPresentation.FULL_WIDTH,
                    farewiseJourneyId,
                    "Journey"
            );
        }
        if (managedBinding) {
            addRenderableWidget(Button.builder(Component.literal("Bind configuration"), button -> save())
                    .bounds(x + 74, y + layout.actionY(), 144, 20)
                    .build());
        } else {
            Button modeButton = Button.builder(Component.literal(modeLabel()), button -> {
                        cycleMode();
                        button.setMessage(Component.literal(modeLabel()));
                    })
                    .bounds(
                            x + DeviceConfigurationPresentation.LEFT_X,
                            y + layout.modeButtonY(),
                            DeviceConfigurationPresentation.FULL_WIDTH,
                            20
                    )
                    .build();
            modeButton.active = allowedModes.size() > 1;
            addRenderableWidget(modeButton);
            addRenderableWidget(Button.builder(Component.literal(oysterLabel()), button -> {
                        acceptsOyster = !acceptsOyster;
                        button.setMessage(Component.literal(oysterLabel()));
                    })
                    .bounds(
                            x + DeviceConfigurationPresentation.LEFT_X,
                            y + layout.actionY(),
                            DeviceConfigurationPresentation.COLUMN_WIDTH,
                            20
                    )
                    .build());
            addRenderableWidget(Button.builder(Component.literal("Save local setup"), button -> save())
                    .bounds(
                            x + DeviceConfigurationPresentation.RIGHT_X,
                            y + layout.actionY(),
                            DeviceConfigurationPresentation.COLUMN_WIDTH,
                            20
                    )
                    .build());
        }
    }

    private EditBox field(int x, int y, int width, String text, String label) {
        return field(x, y, width, text, label, DeviceConfigurationPayloads.MAX_TEXT_LENGTH);
    }

    private EditBox field(int x, int y, int width, String text, String label, int maxLength) {
        EditBox field = new EditBox(font, x, y, width, 20, Component.literal(label));
        field.setMaxLength(maxLength);
        field.setValue(text == null ? "" : text);
        addRenderableWidget(field);
        return field;
    }

    private void resetFields() {
        configurationNumberField = null;
        stationField = null;
        labelField = null;
        busIdField = null;
        routeIdField = null;
        driverSessionField = null;
        farewiseJourneyField = null;
    }

    private void captureValues() {
        if (configurationNumberField != null) configurationNumber = configurationNumberField.getValue();
        if (stationField != null) stationId = stationField.getValue();
        if (labelField != null) displayLabel = labelField.getValue();
        if (busIdField != null) busId = busIdField.getValue();
        if (routeIdField != null) routeId = routeIdField.getValue();
        if (driverSessionField != null) driverSessionId = driverSessionField.getValue();
        if (farewiseJourneyField != null) farewiseJourneyId = farewiseJourneyField.getValue();
    }

    private String sourceLabel() {
        return managedBinding ? "Source: managed configuration" : "Source: local setup";
    }

    private String oysterLabel() {
        return acceptsOyster ? "Nautilus accepted" : "Nautilus blocked";
    }

    private String modeLabel() {
        String label = ValidationDeviceMode.parse(selectedMode)
                .map(ValidationDeviceMode::label)
                .orElse(selectedMode);
        return "Mode: " + label;
    }

    private String formLabel() {
        return form().label();
    }

    private ValidationDeviceForm form() {
        try {
            return ValidationDeviceForm.valueOf(menu.form());
        } catch (IllegalArgumentException exception) {
            return ValidationDeviceForm.STANDALONE_VALIDATOR;
        }
    }

    private void cycleMode() {
        if (allowedModes.isEmpty()) {
            return;
        }
        int index = allowedModes.indexOf(selectedMode);
        selectedMode = allowedModes.get((index + 1) % allowedModes.size());
    }

    private void save() {
        captureValues();
        DeviceConfigurationPresentation.Fields fields = DeviceConfigurationPresentation.fields(managedBinding, form());
        Optional<String> validationMessage = DeviceConfigurationPresentation.validationMessage(
                fields,
                configurationNumber,
                stationId,
                busId,
                routeId,
                driverSessionId,
                farewiseJourneyId
        );
        if (validationMessage.isPresent()) {
            setStatus(false, validationMessage.get());
            return;
        }
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(menu.pos());
        buf.writeUtf(selectedMode);
        buf.writeUtf(managedBinding ? "" : stationId);
        buf.writeUtf(managedBinding ? "" : displayLabel);
        buf.writeBoolean(acceptsOyster);
        buf.writeUtf(managedBinding ? "" : busId);
        buf.writeUtf(managedBinding ? "" : routeId);
        buf.writeUtf(managedBinding ? "" : driverSessionId);
        buf.writeUtf(managedBinding ? "" : farewiseJourneyId);
        DeviceConfigurationPayloads.writeConfigurationNumber(buf, managedBinding ? configurationNumber : "");
        if (!DeviceConfigurationPayloads.fitsSavePacket(buf)) {
            buf.release();
            setStatus(false, "Configuration number too long to send.");
            return;
        }
        setStatus(true, "Applying setup...");
        ClientPlayNetworking.send(DeviceConfigurationPayloads.SAVE, buf);
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    @Override
    public void render(GuiGraphics context, int mouseX, int mouseY, float delta) {
        renderBackground(context);
        super.render(context, mouseX, mouseY, delta);
        renderTooltip(context, mouseX, mouseY);
        if (managedBinding) {
            int x = (width - imageWidth) / 2 + DeviceConfigurationPresentation.LEFT_X;
            int y = (height - imageHeight) / 2 + DeviceConfigurationPresentation.MANAGED_SUMMARY_Y;
            List<String> summary = effectiveSummary();
            for (int i = 0; i < summary.size(); i++) {
                String line = summary.get(i);
                int lineY = y + i * DeviceConfigurationPresentation.MANAGED_SUMMARY_LINE_HEIGHT;
                if (font.width(line) > DeviceConfigurationPresentation.FULL_WIDTH
                        && mouseX >= x && mouseX < x + DeviceConfigurationPresentation.FULL_WIDTH
                        && mouseY >= lineY && mouseY < lineY + font.lineHeight) {
                    context.renderTooltip(font, Component.literal(line), mouseX, mouseY);
                }
            }
        }
    }

    @Override
    protected void renderBg(GuiGraphics context, float delta, int mouseX, int mouseY) {
        int x = (width - imageWidth) / 2;
        int y = (height - imageHeight) / 2;
        context.fill(x, y, x + imageWidth, y + imageHeight, 0xCC20242A);
        context.drawString(font, title, x + 10, y + 6, 0xFFFFFF, false);
        drawRightAligned(context, formLabel(), x + imageWidth - 10, y + 6, 0xC8C8C8);
        context.drawString(
                font,
                "Configuration source",
                x + DeviceConfigurationPresentation.LEFT_X,
                y + DeviceConfigurationPresentation.SOURCE_LABEL_Y,
                0xC8C8C8,
                false
        );
        DeviceConfigurationPresentation.Fields fields = DeviceConfigurationPresentation.fields(managedBinding, form());
        DeviceConfigurationPresentation.Layout layout = DeviceConfigurationPresentation.layout(fields);
        if (fields.configurationNumber()) {
            context.drawString(
                    font,
                    "Configuration number",
                    x + DeviceConfigurationPresentation.LEFT_X,
                    y + DeviceConfigurationPresentation.ROW_ONE_LABEL_Y,
                    0xC8C8C8,
                    false
            );
            context.drawWordWrap(
                    font,
                    Component.literal("Loads the matching web-managed configuration."),
                    x + DeviceConfigurationPresentation.LEFT_X,
                    y + layout.helpY(),
                    DeviceConfigurationPresentation.FULL_WIDTH,
                    0xD8DDE8
            );
            List<String> summary = effectiveSummary();
            for (int i = 0; i < summary.size(); i++) {
                String line = summary.get(i);
                if (font.width(line) > DeviceConfigurationPresentation.FULL_WIDTH) {
                    line = font.plainSubstrByWidth(line,
                            DeviceConfigurationPresentation.FULL_WIDTH - font.width("...")) + "...";
                }
                context.drawString(font, line,
                        x + DeviceConfigurationPresentation.LEFT_X,
                        y + DeviceConfigurationPresentation.MANAGED_SUMMARY_Y
                                + i * DeviceConfigurationPresentation.MANAGED_SUMMARY_LINE_HEIGHT,
                        0xD8DDE8, false);
            }
        } else {
            context.drawString(font, "Label", x + DeviceConfigurationPresentation.LEFT_X,
                    y + DeviceConfigurationPresentation.ROW_ONE_LABEL_Y, 0xC8C8C8, false);
            if (fields.station()) {
                context.drawString(font, "Station", x + DeviceConfigurationPresentation.RIGHT_X,
                        y + DeviceConfigurationPresentation.ROW_ONE_LABEL_Y, 0xC8C8C8, false);
                DeviceConfigurationPresentation.stationGuidance(currentStationId()).ifPresent(message ->
                        context.drawWordWrap(
                                font,
                                Component.literal(message),
                                x + DeviceConfigurationPresentation.LEFT_X,
                                y + layout.helpY(),
                                DeviceConfigurationPresentation.FULL_WIDTH,
                                0xD8DDE8
                        )
                );
            }
            if (fields.busContext()) {
                context.drawString(font, "Bus", x + DeviceConfigurationPresentation.RIGHT_X,
                        y + DeviceConfigurationPresentation.ROW_ONE_LABEL_Y, 0xC8C8C8, false);
                context.drawString(font, "Route", x + DeviceConfigurationPresentation.LEFT_X,
                        y + DeviceConfigurationPresentation.ROW_TWO_LABEL_Y, 0xC8C8C8, false);
                context.drawString(font, "Driver", x + DeviceConfigurationPresentation.RIGHT_X,
                        y + DeviceConfigurationPresentation.ROW_TWO_LABEL_Y, 0xC8C8C8, false);
                context.drawString(font, "Journey", x + DeviceConfigurationPresentation.LEFT_X,
                        y + DeviceConfigurationPresentation.ROW_THREE_LABEL_Y, 0xC8C8C8, false);
            }
            context.drawString(font, "Operational mode", x + DeviceConfigurationPresentation.LEFT_X,
                    y + layout.modeLabelY(), 0xC8C8C8, false);
        }
        int statusColor = statusSuccess ? 0x80FF80 : 0xFF8080;
        context.drawWordWrap(
                font,
                Component.literal(status),
                x + DeviceConfigurationPresentation.LEFT_X,
                y + DeviceConfigurationPresentation.STATUS_Y,
                DeviceConfigurationPresentation.FULL_WIDTH,
                statusColor
        );
    }

    @Override
    protected void renderLabels(GuiGraphics context, int mouseX, int mouseY) {
        // The panel draws its own bounded title row.
    }

    private void drawRightAligned(GuiGraphics context, String value, int rightEdge, int y, int color) {
        context.drawString(font, Component.literal(value), rightEdge - font.width(value), y, color, false);
    }

    private String currentStationId() {
        return stationField == null ? stationId : stationField.getValue();
    }

    private List<String> effectiveSummary() {
        return DeviceConfigurationPresentation.effectiveSummary(
                form(), effectiveConfiguration.mode(), effectiveConfiguration.stationId(),
                effectiveConfiguration.busId(), effectiveConfiguration.routeId());
    }
}
