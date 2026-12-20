package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceHealingHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FoodData.class)
public abstract class CyberspaceFoodDataMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean createcybernetics$skipNaturalRegeneration(GameRules rules, GameRules.Key<GameRules.BooleanValue> key,
                                                             Operation<Boolean> original, @Local(argsOnly = true) Player player) {
        return (!(player instanceof ServerPlayer serverPlayer) || !CyberspaceHealingHandler.isInCyberspace(serverPlayer))
                && original.call(rules, key);
    }
}
