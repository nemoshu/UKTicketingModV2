package uk.co.nemoshu.uk_ticketing_mod.web.service;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineLinkage;
import uk.co.nemoshu.uk_ticketing_mod.core.oyster.GatelineProcessingSettings;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.persistence.GatelineProcessingSettingsRepository;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class GatelineAdminServiceTest {
    @Test
    void createsUpdatesDisablesAndDeletesLinkages() {
        InMemoryRepository repository = new InMemoryRepository();
        GatelineAdminService service = new GatelineAdminService(repository);

        service.create("wimbledon", " WIMBLEDON_RAIL ", "WIMBLEDON_TRAM", true);
        service.update("wimbledon", "WIMBLEDON_NR", "WIMBLEDON_TRAM", false);

        GatelineLinkage disabled = service.find("wimbledon").orElseThrow();
        assertEquals(new StationId("WIMBLEDON_NR"), disabled.railStationId());
        assertTrue(service.settings().linkages().linkedRailStation(new StationId("WIMBLEDON_TRAM")).isEmpty());

        service.delete("wimbledon");

        assertTrue(service.linkages().isEmpty());
    }

    @Test
    void rejectsDuplicateEnabledRailOrTramMembershipWithoutMutatingSettings() {
        InMemoryRepository repository = new InMemoryRepository();
        GatelineAdminService service = new GatelineAdminService(repository);
        service.create("one", "A", "P", true);

        assertThrows(IllegalArgumentException.class, () -> service.create("two", "A", "Q", true));
        assertThrows(IllegalArgumentException.class, () -> service.create("three", "B", "P", true));

        assertEquals(List.of("one"), service.linkages().stream().map(GatelineLinkage::linkageId).toList());
    }

    @Test
    void duplicateMembershipIsAllowedWhenOneLinkageIsDisabled() {
        InMemoryRepository repository = new InMemoryRepository();
        GatelineAdminService service = new GatelineAdminService(repository);

        service.create("one", "A", "P", true);
        service.create("two", "A", "Q", false);

        assertEquals(2, service.linkages().size());
        assertThrows(IllegalArgumentException.class, () -> service.update("two", "A", "Q", true));
    }

    @Test
    void absorptionWindowPersistsAndRejectsInvalidValues() {
        InMemoryRepository repository = new InMemoryRepository();
        GatelineAdminService service = new GatelineAdminService(repository);

        service.updateAbsorptionWindow("90");

        assertEquals(Duration.ofSeconds(90), service.settings().inGatelineExitAbsorptionWindow());
        assertThrows(IllegalArgumentException.class, () -> service.updateAbsorptionWindow("-1"));
        assertThrows(IllegalArgumentException.class, () -> service.updateAbsorptionWindow("one minute"));
        assertEquals(Duration.ofSeconds(90), service.settings().inGatelineExitAbsorptionWindow());
    }

    @Test
    void rejectsBlankFieldsAndDuplicateIds() {
        InMemoryRepository repository = new InMemoryRepository();
        GatelineAdminService service = new GatelineAdminService(repository);
        service.create("one", "A", "P", true);

        assertThrows(IllegalArgumentException.class, () -> service.create(" ", "B", "Q", true));
        assertThrows(IllegalArgumentException.class, () -> service.create("two", "", "Q", true));
        assertThrows(IllegalArgumentException.class, () -> service.create("two", "B", "", true));
        assertThrows(IllegalArgumentException.class, () -> service.create("one", "B", "Q", true));
        assertEquals(1, service.linkages().size());
    }

    private static final class InMemoryRepository implements GatelineProcessingSettingsRepository {
        private GatelineProcessingSettings settings = GatelineProcessingSettings.EMPTY;

        @Override
        public GatelineProcessingSettings load() {
            return settings;
        }

        @Override
        public void save(GatelineProcessingSettings settings) {
            this.settings = settings;
        }
    }
}
