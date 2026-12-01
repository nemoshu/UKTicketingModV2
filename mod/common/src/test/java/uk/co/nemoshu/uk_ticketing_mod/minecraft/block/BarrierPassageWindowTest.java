package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BarrierPassageWindowTest {
    private final BarrierPassageWindow passage = new BarrierPassageWindow();

    @Test
    void waitsForTheTappingPassengerToClearTheGate() {
        passage.open(UUID.randomUUID(), 100, 400);

        assertFalse(passage.shouldClose(101, false, false));
        assertFalse(passage.shouldClose(102, true, true));
        assertFalse(passage.shouldClose(103, false, true));
        assertTrue(passage.shouldClose(104, false, false));
    }

    @Test
    void timesOutIfThePassengerNeverPassesButNotOntoAnOccupant() {
        passage.open(UUID.randomUUID(), 100, 400);

        assertFalse(passage.shouldClose(499, false, false));
        assertFalse(passage.shouldClose(500, false, true));
        assertTrue(passage.shouldClose(501, false, false));
    }

    @Test
    void closesAnOpenGateWithoutARecoverablePassageWindow() {
        assertFalse(passage.shouldClose(100, false, true));
        assertTrue(passage.shouldClose(100, false, false));
        passage.open(UUID.randomUUID(), 100, 400);
        passage.clear();
        assertTrue(passage.shouldClose(101, false, false));
    }

    @Test
    void aNewAcceptanceReplacesThePreviousWindow() {
        passage.open(UUID.randomUUID(), 100, 400);
        passage.shouldClose(101, true, true);
        passage.open(UUID.randomUUID(), 200, 400);

        assertFalse(passage.shouldClose(201, false, false));
    }
}
