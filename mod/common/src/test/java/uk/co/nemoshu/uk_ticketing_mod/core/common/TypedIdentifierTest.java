package uk.co.nemoshu.uk_ticketing_mod.core.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TypedIdentifierTest {
    @Test
    void identifiersRejectBlankValues() {
        assertThrows(IllegalArgumentException.class, () -> new CardNumber(""));
        assertThrows(IllegalArgumentException.class, () -> new StationId(" "));
        assertThrows(IllegalArgumentException.class, () -> new DeviceId(null));
    }

    @Test
    void identifiersRetainValues() {
        assertEquals("1234567890", new CardNumber("1234567890").value());
        assertEquals("A", new StationId("A").value());
        assertEquals("bus", new CapIdentity("bus").value());
    }
}
