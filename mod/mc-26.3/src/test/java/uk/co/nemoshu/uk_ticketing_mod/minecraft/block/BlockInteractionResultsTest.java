package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.world.InteractionResult;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockInteractionResultsTest {
    @Test
    void acceptedInteractionsConsumeAndOnlyPassUsesTheDefaultFallback() {
        assertEquals(InteractionResult.SUCCESS, BlockInteractionResults.forItem(InteractionResult.SUCCESS));
        assertEquals(InteractionResult.CONSUME, BlockInteractionResults.forItem(InteractionResult.CONSUME));
        assertEquals(InteractionResult.TRY_WITH_EMPTY_HAND, BlockInteractionResults.forItem(InteractionResult.PASS));
        assertEquals(InteractionResult.FAIL, BlockInteractionResults.forItem(InteractionResult.FAIL));
        assertSame(InteractionResult.SUCCESS_SERVER, BlockInteractionResults.forItem(InteractionResult.SUCCESS_SERVER));
        assertSame(InteractionResult.TRY_WITH_EMPTY_HAND, BlockInteractionResults.forItem(InteractionResult.TRY_WITH_EMPTY_HAND));
    }
}
