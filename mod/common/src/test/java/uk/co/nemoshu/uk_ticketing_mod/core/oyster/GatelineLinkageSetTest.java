package uk.co.nemoshu.uk_ticketing_mod.core.oyster;

import uk.co.nemoshu.uk_ticketing_mod.core.common.StationId;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GatelineLinkageSetTest {
    @Test
    void enabledLinkagesMustBeOneToOne() {
        StationId rail = new StationId("A");
        StationId tram = new StationId("P");

        assertThrows(IllegalArgumentException.class, () -> new GatelineLinkageSet(List.of(
                new GatelineLinkage("link-1", rail, tram, true),
                new GatelineLinkage("link-2", rail, new StationId("Q"), true)
        )));
        assertThrows(IllegalArgumentException.class, () -> new GatelineLinkageSet(List.of(
                new GatelineLinkage("link-1", rail, tram, true),
                new GatelineLinkage("link-2", new StationId("B"), tram, true)
        )));
    }

    @Test
    void disabledLinkagesDoNotContributeToMembership() {
        GatelineLinkageSet linkages = new GatelineLinkageSet(List.of(
                new GatelineLinkage("disabled", new StationId("A"), new StationId("P"), false),
                new GatelineLinkage("enabled", new StationId("A"), new StationId("Q"), true)
        ));

        assertEquals(new StationId("Q"), linkages.linkedTramStop(new StationId("A")).orElseThrow());
        assertTrue(linkages.linkedRailStation(new StationId("P")).isEmpty());
    }

    @Test
    void processingSettingsDefaultNullsToEmptyAndRejectsNegativeAbsorptionWindow() {
        GatelineProcessingSettings settings = new GatelineProcessingSettings(null, null);

        assertTrue(settings.linkages().linkages().isEmpty());
        assertEquals(Duration.ZERO, settings.inGatelineExitAbsorptionWindow());
        assertThrows(
                IllegalArgumentException.class,
                () -> new GatelineProcessingSettings(GatelineLinkageSet.EMPTY, Duration.ofSeconds(-1))
        );
    }
}
