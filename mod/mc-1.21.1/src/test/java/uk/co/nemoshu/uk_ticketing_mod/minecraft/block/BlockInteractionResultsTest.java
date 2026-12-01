package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockInteractionResultsTest {
    @Test
    void acceptedInteractionsConsumeAndOnlyPassUsesTheDefaultFallback() {
        assertEquals(ItemInteractionResult.SUCCESS, BlockInteractionResults.forItem(InteractionResult.SUCCESS));
        assertEquals(ItemInteractionResult.CONSUME, BlockInteractionResults.forItem(InteractionResult.CONSUME));
        assertEquals(ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION, BlockInteractionResults.forItem(InteractionResult.PASS));
        assertEquals(ItemInteractionResult.FAIL, BlockInteractionResults.forItem(InteractionResult.FAIL));
        for (var result : InteractionResult.values()) {
            assertNotNull(BlockInteractionResults.forItem(result));
        }
    }
}
