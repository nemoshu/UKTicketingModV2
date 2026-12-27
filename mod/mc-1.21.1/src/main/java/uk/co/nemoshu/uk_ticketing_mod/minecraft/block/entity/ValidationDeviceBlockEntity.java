package uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity;

import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass;
import uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.RouteId;
import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.BusJourneyContext;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.DeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TicketMediumClass;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.presentation.ValidationIndicatorPresentation;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.network.ValidationIndicatorSnapshot;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.AbstractValidationDeviceBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.BarrierPassageWindow;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.StandaloneValidatorBlock;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModBlockEntities;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class ValidationDeviceBlockEntity extends BlockEntity {
    private DeviceId deviceId;
    private ValidationDeviceForm form;
    private ValidationDeviceMode mode;
    private boolean validMode = true;
    private Optional<StationId> stationId = Optional.empty();
    private boolean acceptsOyster = true;
    private Optional<BusJourneyContext> busJourneyContext = Optional.empty();
    private Optional<String> configurationNumber = Optional.empty();
    private String displayLabel = "";
    private int lastResultCode = -1;
    private Optional<String> lastDisplayText = Optional.empty();
    private Optional<Instant> lastInteractionTime = Optional.empty();
    private long indicatorReceiptTick = -1;
    private boolean indicatorEmergencyFare;
    private int indicatorResultCode = -1;
    private final BarrierPassageWindow barrierPassage = new BarrierPassageWindow();

    public ValidationDeviceBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VALIDATION_DEVICE, pos, state);
        this.form = formFromState(state);
        this.mode = modeFromState(state);
        this.deviceId = defaultDeviceId(effectiveDeviceClass(), pos);
        this.displayLabel = effectiveDeviceClass().name();
    }

    public DeviceClass deviceClass() {
        return effectiveDeviceClass();
    }

    public DeviceClass effectiveDeviceClass() {
        return mode.effectiveDeviceClass();
    }

    public ValidationDeviceForm form() {
        return form;
    }

    public ValidationDeviceMode mode() {
        return mode;
    }

    public boolean validMode() {
        return validMode && mode.isAllowedFor(form);
    }

    public List<ValidationDeviceMode> allowedModes() {
        return ValidationDeviceMode.allowedFor(form);
    }

    public static ValidationDeviceForm formFromState(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof AbstractValidationDeviceBlock deviceBlock) {
            return deviceBlock.deviceForm();
        }
        return ValidationDeviceForm.STANDALONE_VALIDATOR;
    }

    public static ValidationDeviceMode modeFromState(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof AbstractValidationDeviceBlock deviceBlock) {
            return deviceBlock.defaultMode();
        }
        return ValidationDeviceMode.STANDARD_BIDIRECTIONAL;
    }

    public DeviceConfiguration toDeviceConfiguration() {
        return new DeviceConfiguration(
                deviceId,
                deviceClass(),
                stationId,
                acceptsOyster ? Set.of(TicketMediumClass.OYSTER) : Set.of(),
                busJourneyContext,
                displayLabel
        );
    }

    public Optional<String> configurationNumber() {
        return configurationNumber;
    }

    public DeviceId deviceId() {
        return deviceId;
    }

    public boolean configuredForValidation() {
        if (!validMode()) {
            return false;
        }
        return switch (form) {
            case BUS_READER -> busJourneyContext.isPresent();
            case ENTRY_BARRIER, EXIT_BARRIER, STANDALONE_VALIDATOR -> stationId.isPresent();
        };
    }

    public String displayLabel() {
        return displayLabel;
    }

    public Optional<StationId> stationId() {
        return stationId;
    }

    public Optional<BusJourneyContext> busJourneyContext() {
        return busJourneyContext;
    }

    public boolean acceptsOyster() {
        return acceptsOyster;
    }

    public int lastResultCode() {
        return lastResultCode;
    }

    public Optional<String> lastDisplayText() {
        return lastDisplayText;
    }

    public Optional<Instant> lastInteractionTime() {
        return lastInteractionTime;
    }

    public void openBarrierFor(UUID playerId, long currentTick, int timeoutTicks) {
        barrierPassage.open(playerId, currentTick, timeoutTicks);
    }

    public boolean shouldCloseBarrier(ServerLevel world) {
        AABB passage = new AABB(worldPosition);
        UUID openerId = barrierPassage.opener();
        var opener = openerId == null ? null : world.getServer().getPlayerList().getPlayer(openerId);
        boolean openerInPassage = opener != null && opener.level() == world
                && opener.getBoundingBox().intersects(passage)
                && opener.getX() >= passage.minX && opener.getX() < passage.maxX
                && opener.getZ() >= passage.minZ && opener.getZ() < passage.maxZ;
        boolean occupied = world.players().stream()
                .anyMatch(player -> player.getBoundingBox().intersects(passage));
        return barrierPassage.shouldClose(world.getGameTime(), openerInPassage, occupied);
    }

    public void clearBarrierPassage() {
        barrierPassage.clear();
    }

    public void recordResult(ValidationResult result, Instant interactionTime) {
        lastResultCode = result.resultCode();
        lastDisplayText = result.displayText();
        lastInteractionTime = Optional.of(interactionTime);
        indicatorReceiptTick = level == null ? -1 : level.getGameTime();
        indicatorResultCode = result.resultCode();
        indicatorEmergencyFare = result.emergencyFare();
        setChanged();
    }

    public ValidationIndicatorPresentation.State indicatorState() {
        return ValidationIndicatorPresentation.state(indicatorResultCode,
                indicatorEmergencyFare, indicatorReceiptTick, level == null ? 0 : level.getGameTime());
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        // Feedback is replicated to clients, but is not persisted to disk or
        // revived as a new green light by a server restart.
        return new ValidationIndicatorSnapshot(indicatorResultCode, indicatorEmergencyFare, indicatorReceiptTick).toNbt();
    }

    public void configure(
            ValidationDeviceMode requestedMode,
            Optional<StationId> stationId,
            boolean acceptsOyster,
            Optional<BusJourneyContext> busJourneyContext,
            String displayLabel,
            Optional<String> configurationNumber
    ) {
        if (requestedMode == null || !requestedMode.isAllowedFor(form)) {
            throw new IllegalArgumentException("Mode " + requestedMode + " is not valid for " + form.label());
        }
        this.mode = requestedMode;
        this.validMode = true;
        this.stationId = stationId == null ? Optional.empty() : stationId;
        this.acceptsOyster = acceptsOyster;
        this.busJourneyContext = busJourneyContext == null ? Optional.empty() : busJourneyContext;
        this.configurationNumber = configurationNumber == null
                ? Optional.empty()
                : configurationNumber.map(String::trim).filter(value -> !value.isBlank());
        this.displayLabel = displayLabel == null || displayLabel.isBlank() ? effectiveDeviceClass().name() : displayLabel.trim();
        setChanged();
        if (level != null) {
            synchronizeAppearance();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_ALL);
        }
    }

    public void synchronizeAppearance() {
        if (level == null || level.isClientSide) {
            return;
        }
        BlockState state = level.getBlockState(worldPosition);
        if (!state.hasProperty(StandaloneValidatorBlock.TRAM_MODE)
                || !state.hasProperty(StandaloneValidatorBlock.PINK_MODE)) {
            return;
        }
        boolean tram = validMode() && mode == ValidationDeviceMode.TRAM;
        boolean pink = validMode() && mode == ValidationDeviceMode.PINK_ROUTE_ONLY;
        if (state.getValue(StandaloneValidatorBlock.TRAM_MODE) != tram
                || state.getValue(StandaloneValidatorBlock.PINK_MODE) != pink) {
            level.setBlock(worldPosition, state.setValue(StandaloneValidatorBlock.TRAM_MODE, tram)
                    .setValue(StandaloneValidatorBlock.PINK_MODE, pink), Block.UPDATE_ALL);
        }
    }

    public void applyConfiguration(ValidationDeviceConfiguration configuration) {
        if (configuration == null || configuration.form() != form) {
            validMode = false;
            setChanged();
            return;
        }
        configure(
                configuration.mode(),
                configuration.stationId(),
                configuration.acceptsOyster(),
                configuration.busJourneyContext(),
                configuration.displayLabel(),
                Optional.of(configuration.configurationNumber())
        );
    }

    @Override
    protected void saveAdditional(CompoundTag nbt, net.minecraft.core.HolderLookup.Provider registries) {
        super.saveAdditional(nbt, registries);
        nbt.putString("deviceId", deviceId.value());
        nbt.putString("form", form.name());
        nbt.putString("mode", mode.name());
        nbt.putBoolean("validMode", validMode());
        stationId.ifPresent(value -> nbt.putString("stationId", value.value()));
        nbt.putBoolean("acceptsOyster", acceptsOyster);
        configurationNumber.ifPresent(value -> nbt.putString("configurationNumber", value));
        busJourneyContext.ifPresent(value -> {
            CompoundTag bus = new CompoundTag();
            bus.putString("busId", value.busId());
            bus.putString("routeId", value.routeId().value());
            bus.putString("driverSessionId", value.driverSessionId());
            bus.putString("farewiseJourneyId", value.farewiseJourneyId());
            nbt.put("busJourneyContext", bus);
        });
        nbt.putString("displayLabel", displayLabel);
        nbt.putInt("lastResultCode", lastResultCode);
        lastDisplayText.ifPresent(value -> nbt.putString("lastDisplayText", value));
        lastInteractionTime.ifPresent(value -> nbt.putString("lastInteractionTime", value.toString()));
    }

    @Override
    protected void loadAdditional(CompoundTag nbt, net.minecraft.core.HolderLookup.Provider registries) {
        super.loadAdditional(nbt, registries);
        if (nbt.getBoolean("indicatorPacket")) {
            ValidationIndicatorSnapshot feedback = ValidationIndicatorSnapshot.fromNbt(nbt);
            indicatorResultCode = feedback.resultCode();
            indicatorReceiptTick = feedback.receiptTick();
            indicatorEmergencyFare = feedback.emergencyFare();
            return;
        }
        form = formFromState(getBlockState());
        Optional<ValidationDeviceMode> parsedMode = nbt.contains("mode")
                ? ValidationDeviceMode.parse(nbt.getString("mode"))
                : Optional.of(modeFromState(getBlockState()));
        mode = parsedMode.orElse(modeFromState(getBlockState()));
        boolean persistedValidFlag = !nbt.contains("validMode") || nbt.getBoolean("validMode");
        validMode = persistedValidFlag && parsedMode.isPresent() && mode.isAllowedFor(form);
        if (!validMode) {
            UKTicketingMod.LOGGER.warn(
                    "Validation device at {} has invalid stored mode {} for form {}; it will fail closed until reconfigured",
                    worldPosition,
                    nbt.contains("mode") ? nbt.getString("mode") : "<missing>",
                    form
            );
        }
        if (nbt.contains("deviceId")) {
            deviceId = new DeviceId(nbt.getString("deviceId"));
        }
        stationId = nbt.contains("stationId") ? Optional.of(new StationId(nbt.getString("stationId"))) : Optional.empty();
        acceptsOyster = !nbt.contains("acceptsOyster") || nbt.getBoolean("acceptsOyster");
        configurationNumber = nbt.contains("configurationNumber")
                ? Optional.of(nbt.getString("configurationNumber"))
                : Optional.empty();
        if (nbt.contains("busJourneyContext")) {
            CompoundTag bus = nbt.getCompound("busJourneyContext");
            busJourneyContext = Optional.of(new BusJourneyContext(
                    bus.getString("busId"),
                    new RouteId(bus.getString("routeId")),
                    bus.getString("driverSessionId"),
                    bus.getString("farewiseJourneyId")
            ));
        } else {
            busJourneyContext = Optional.empty();
        }
        if (nbt.contains("displayLabel")) {
            displayLabel = nbt.getString("displayLabel");
        }
        lastResultCode = nbt.contains("lastResultCode") ? nbt.getInt("lastResultCode") : -1;
        lastDisplayText = nbt.contains("lastDisplayText") ? Optional.of(nbt.getString("lastDisplayText")) : Optional.empty();
        lastInteractionTime = nbt.contains("lastInteractionTime")
                ? Optional.of(Instant.parse(nbt.getString("lastInteractionTime")))
                : Optional.empty();
        indicatorReceiptTick = -1;
        indicatorResultCode = -1;
        indicatorEmergencyFare = false;
    }

    private static DeviceId defaultDeviceId(DeviceClass deviceClass, BlockPos pos) {
        return new DeviceId(deviceClass.name().toLowerCase() + "-" + pos.getX() + "-" + pos.getY() + "-" + pos.getZ());
    }
}
