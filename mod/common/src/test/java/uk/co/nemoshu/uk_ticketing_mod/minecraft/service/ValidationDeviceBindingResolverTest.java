package uk.co.nemoshu.uk_ticketing_mod.minecraft.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceForm;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.block.entity.ValidationDeviceMode;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.JsonValidationDeviceConfigurationRepository;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.ValidationDeviceConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ValidationDeviceBindingResolverTest {
    @TempDir
    private Path directory;

    @Test
    void bindsExistingCompatibleConfigurationWithoutMutatingRepository() {
        JsonValidationDeviceConfigurationRepository repository = repository();
        ValidationDeviceConfiguration stored = configuration("A-001", ValidationDeviceForm.STANDALONE_VALIDATOR);
        repository.upsert(stored);
        List<ValidationDeviceConfiguration> before = repository.all();
        AtomicReference<ValidationDeviceConfiguration> applied = new AtomicReference<>();

        ValidationDeviceConfiguration resolved = new ValidationDeviceBindingResolver(repository)
                .bind(ValidationDeviceForm.STANDALONE_VALIDATOR, " A-001 ", applied::set);

        assertEquals(stored, resolved);
        assertEquals(stored, applied.get());
        assertEquals(before, repository.all());
    }

    @Test
    void rejectsMissingConfigurationWithoutApplyingAnything() {
        AtomicReference<ValidationDeviceConfiguration> applied = new AtomicReference<>();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                new ValidationDeviceBindingResolver(repository())
                        .bind(ValidationDeviceForm.ENTRY_BARRIER, "missing", applied::set));

        assertEquals("Configuration number is not recognised.", exception.getMessage());
        assertNull(applied.get());
    }

    @Test
    void rejectsConfigurationForDifferentPhysicalFormWithoutMutation() {
        JsonValidationDeviceConfigurationRepository repository = repository();
        ValidationDeviceConfiguration stored = configuration("A-001", ValidationDeviceForm.STANDALONE_VALIDATOR);
        repository.upsert(stored);
        List<ValidationDeviceConfiguration> before = repository.all();
        AtomicReference<ValidationDeviceConfiguration> applied = new AtomicReference<>();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () ->
                new ValidationDeviceBindingResolver(repository)
                        .bind(ValidationDeviceForm.ENTRY_BARRIER, "A-001", applied::set));

        assertEquals("Configuration number is not valid for this device form.", exception.getMessage());
        assertNull(applied.get());
        assertEquals(before, repository.all());
    }

    private JsonValidationDeviceConfigurationRepository repository() {
        return new JsonValidationDeviceConfigurationRepository(directory.resolve("devices"));
    }

    private static ValidationDeviceConfiguration configuration(String number, ValidationDeviceForm form) {
        return new ValidationDeviceConfiguration(
                number,
                form,
                ValidationDeviceMode.defaultFor(form),
                Optional.of(new StationId("A")),
                "Device A",
                true,
                Optional.empty()
        );
    }
}
