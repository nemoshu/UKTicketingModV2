package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.OysterResultCodeMapper;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentationFailure;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.PresentedTicketingMedium;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TicketMediumClass;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.TicketValidationFirmware;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationInteraction;
import uk.co.nemoshu.uk_ticketing_mod.core.firmware.ValidationResult;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter.MinecraftCardItemAdapter;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceBlockEntity;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModItems;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.registry.ModSounds;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class MinecraftValidationDeviceService {
    private final TicketValidationFirmware firmware;
    private final MinecraftCardItemAdapter cardItemAdapter;
    private final JsonValidationDeviceConfigurationRepository configurationRepository;

    public MinecraftValidationDeviceService(
            TicketValidationFirmware firmware,
            MinecraftCardItemAdapter cardItemAdapter,
            JsonValidationDeviceConfigurationRepository configurationRepository
    ) {
        this.firmware = firmware;
        this.cardItemAdapter = cardItemAdapter;
        this.configurationRepository = configurationRepository;
    }

    public ValidationResult process(
            ServerLevel world,
            BlockPos pos,
            Player player,
            ItemStack stack,
            ValidationDeviceBlockEntity device
    ) {
        Instant interactionTime = Instant.now();
        ValidationResult result;
        if (!applyBoundConfiguration(device) || !device.configuredForValidation()) {
            result = new ValidationResult(OysterResultCodeMapper.OYSTER_UNSUPPORTED,
                    Optional.of(device.deviceClass() == uk.co.nemoshu.uk_ticketing_mod.core.common.DeviceClass.BUS_READER
                            ? "DEVICE CFG" : "Seek assistance 75"));
        } else {
            result = firmware.processInteraction(new ValidationInteraction(
                    presentedMedia(stack),
                    device.toDeviceConfiguration(),
                    interactionTime
            ));
        }
        device.recordResult(result, interactionTime);
        world.playSound(
                null,
                pos,
                ModSounds.forResult(device.form(), result),
                SoundSource.BLOCKS,
                1.0F,
                1.0F
        );
        world.sendBlockUpdated(pos, device.getBlockState(), device.getBlockState(), Block.UPDATE_CLIENTS);
        return result;
    }

    public boolean applyBoundConfiguration(ValidationDeviceBlockEntity device) {
        Optional<String> configurationNumber = device.configurationNumber();
        if (configurationNumber.isEmpty()) {
            return true;
        }
        Optional<ValidationDeviceConfiguration> configuration = configurationRepository.find(configurationNumber.get());
        if (configuration.isEmpty() || configuration.get().form() != device.form()) {
            return false;
        }
        device.applyConfiguration(configuration.get());
        return device.validMode();
    }

    private List<PresentedTicketingMedium> presentedMedia(ItemStack stack) {
        if (stack == null || !stack.is(ModItems.OYSTER_CARD)) {
            return List.of();
        }
        Optional<CardNumber> cardNumber = cardItemAdapter.readCardNumber(stack);
        if (cardNumber.isPresent()) {
            return List.of(PresentedTicketingMedium.oyster(cardNumber.get()));
        }
        return List.of(PresentedTicketingMedium.failed(
                TicketMediumClass.OYSTER,
                Optional.empty(),
                PresentationFailure.UNREADABLE
        ));
    }
}
