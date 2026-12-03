package uk.co.nemoshu.uk_ticketing_mod.minecraft.client;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import uk.co.nemoshu.uk_ticketing_mod.minecraft.screen.PomView;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class PomViewStateTest {
    @Test
    void clearsOutgoingStatusOnLocalNavigationAndKeepsServerFeedback() {
        var state = new PomViewState(PomView.CARD_HOME);

        state.applyResult(true, "Added £5.00.", Optional.of(PomView.CARD_HOME));
        assertEquals("Added £5.00.", state.status());

        state.applyResult(true, "", Optional.of(PomView.JOURNEY_HISTORY));
        assertEquals(PomView.JOURNEY_HISTORY, state.view());
        assertEquals("", state.status());

        state.navigate(PomView.CARD_HOME);
        assertEquals(PomView.CARD_HOME, state.view());

        state.applyResult(false, "Card read failed.", Optional.empty());
        assertEquals(PomView.CARD_HOME, state.view());
        assertEquals("Card read failed.", state.status());
        assertFalse(state.statusSuccess());

        state.navigate(PomView.TRAVELCARD_PRODUCTS);
        assertEquals(PomView.TRAVELCARD_PRODUCTS, state.view());
        assertEquals("", state.status());
        assertTrue(state.statusSuccess());

        state.applyResult(true, "Travelcard added.", Optional.of(PomView.CARD_HOME));
        assertEquals(PomView.CARD_HOME, state.view());
        assertEquals("Travelcard added.", state.status());
        assertTrue(state.statusSuccess());
    }
}
