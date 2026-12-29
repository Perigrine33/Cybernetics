package com.perigrine3.createcybernetics.common.gamerules;

import net.minecraft.world.level.GameRules;

public final class ModGameRules {
    private ModGameRules() {}

    public static GameRules.Key<GameRules.BooleanValue> RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH;

    public static void register() {
        if (RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH != null) return;

        RULE_KEEP_IMPLANTS_ON_EXTERNAL_DEATH = GameRules.register(
                "keepImplantsOnExternalDeath",
                GameRules.Category.PLAYER,
                GameRules.BooleanValue.create(true)
        );
    }
}
