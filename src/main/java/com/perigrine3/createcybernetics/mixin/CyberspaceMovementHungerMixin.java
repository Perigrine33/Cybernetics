package com.perigrine3.createcybernetics.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.perigrine3.createcybernetics.cyberspace.CyberspaceHealingHandler;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerPlayer.class)
public abstract class CyberspaceMovementHungerMixin {
    @WrapOperation(method = "checkMovementStatistics", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;causeFoodExhaustion(F)V"))
    private void createcybernetics$skipMovementExhaustion(ServerPlayer player, float exhaustion, Operation<Void> original) {
        if (!CyberspaceHealingHandler.isInCyberspace(player)) original.call(player, exhaustion);
    }
}
