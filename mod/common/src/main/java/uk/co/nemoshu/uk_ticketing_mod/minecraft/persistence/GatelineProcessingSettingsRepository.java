package uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence;

import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;

public interface GatelineProcessingSettingsRepository {
    GatelineProcessingSettings load();

    void save(GatelineProcessingSettings settings);

    default GatelineProcessingSettings loadForValidation() {
        try {
            return load();
        } catch (RuntimeException exception) {
            return GatelineProcessingSettings.EMPTY;
        }
    }
}
