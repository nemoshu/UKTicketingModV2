package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import uk.co.nemoshu.uk_ticketing_mod.UKTicketingMod;

public final class ModGameRules {
    public static final GameRule<Integer> BARRIER_OPEN_TIMEOUT_TICKS = GameRuleBuilder.forInteger(400)
            .range(100, 1200).category(GameRuleCategory.PLAYER)
            .buildAndRegister(UKTicketingMod.id("gate_open_timeout_ticks"));

    private ModGameRules() {
    }

    public static void register() {
    }
}
