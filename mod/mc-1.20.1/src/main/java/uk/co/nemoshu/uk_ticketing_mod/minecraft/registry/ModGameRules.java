package uk.co.nemoshu.uk_ticketing_mod.minecraft.registry;

import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.world.level.GameRules;

public final class ModGameRules {
    public static final GameRules.Key<GameRules.IntegerValue> BARRIER_OPEN_TIMEOUT_TICKS = GameRuleRegistry.register(
            "ukTicketingGateOpenTimeoutTicks", GameRules.Category.PLAYER,
            GameRuleFactory.createIntRule(400, 100, 1200));

    private ModGameRules() {
    }

    public static void register() {
    }
}
