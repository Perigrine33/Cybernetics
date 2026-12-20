package com.perigrine3.createcybernetics.mixin.client;

import com.perigrine3.createcybernetics.world.dimension.ModDimensions;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "breenihilation.hemodynamics.client.body.BloodBodyStainClient", remap = false)
public abstract class HemodynamicsStainMixin {
    @Inject(method = {"render", "renderArm"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void createcybernetics$hideStains(CallbackInfo ci) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.dimension().equals(ModDimensions.CYBERSPACE_LEVEL)) {
            ci.cancel();
        }
    }
}
