package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;

import java.util.function.Consumer;

public final class ValidationDeviceBindingResolver {
    private final JsonValidationDeviceConfigurationRepository repository;

    public ValidationDeviceBindingResolver(JsonValidationDeviceConfigurationRepository repository) {
        if (repository == null) {
            throw new IllegalArgumentException("validation device configuration repository must not be null");
        }
        this.repository = repository;
    }

    public ValidationDeviceConfiguration bind(
            ValidationDeviceForm form,
            String configurationNumber,
            Consumer<ValidationDeviceConfiguration> bindingTarget
    ) {
        if (form == null || bindingTarget == null) {
            throw new IllegalArgumentException("device form and binding target must not be null");
        }
        String number = configurationNumber == null ? "" : configurationNumber.trim();
        if (number.isEmpty()) {
            throw new IllegalArgumentException("Configuration number must not be blank.");
        }
        ValidationDeviceConfiguration configuration = repository.find(number)
                .orElseThrow(() -> new IllegalArgumentException("Configuration number is not recognised."));
        if (configuration.form() != form) {
            throw new IllegalArgumentException("Configuration number is not valid for this device form.");
        }
        bindingTarget.accept(configuration);
        return configuration;
    }
}
