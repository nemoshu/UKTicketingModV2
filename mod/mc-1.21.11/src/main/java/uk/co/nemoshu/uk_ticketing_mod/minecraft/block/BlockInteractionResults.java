package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.world.InteractionResult;

final class BlockInteractionResults {
    private BlockInteractionResults() {
    }

    static InteractionResult forItem(InteractionResult result) {
        return result == InteractionResult.PASS ? InteractionResult.TRY_WITH_EMPTY_HAND : result;
    }
}
