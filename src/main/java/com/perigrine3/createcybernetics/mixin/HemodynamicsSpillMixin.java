package com.perigrine3.createcybernetics.mixin;

import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "breenihilation.hemodynamics.blood.BloodSpillManager", remap = false)
public abstract class HemodynamicsSpillMixin {
    @Inject(method = "hosts", at = @At("HEAD"), cancellable = true, require = 0)
    private static void createcybernetics$disableSimulation(Level level, CallbackInfoReturnable<Boolean> cir) {
        if (level != null && level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "hasBlood", at = @At("HEAD"), cancellable = true, require = 0)
    private static void createcybernetics$disableBleeding(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity != null && entity.level().dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            cir.setReturnValue(false);
        }
    }
}
