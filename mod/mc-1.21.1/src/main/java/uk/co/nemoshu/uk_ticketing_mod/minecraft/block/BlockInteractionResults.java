package uk.co.nemoshu.uk_ticketing_mod.minecraft.block;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;

final class BlockInteractionResults {
    private BlockInteractionResults() {
    }

    static ItemInteractionResult forItem(InteractionResult result) {
        return switch (result) {
            case SUCCESS, SUCCESS_NO_ITEM_USED -> ItemInteractionResult.SUCCESS;
            case CONSUME -> ItemInteractionResult.CONSUME;
            case CONSUME_PARTIAL -> ItemInteractionResult.CONSUME_PARTIAL;
            case PASS -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            case FAIL -> ItemInteractionResult.FAIL;
        };
    }
}
