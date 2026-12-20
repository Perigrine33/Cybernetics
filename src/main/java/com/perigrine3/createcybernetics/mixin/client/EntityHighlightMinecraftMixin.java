package com.perigrine3.createcybernetics.mixin.client;

import com.perigrine3.createcybernetics.client.EntityHighlightColors;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class EntityHighlightMinecraftMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void createcybernetics$showEntityHighlight(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (EntityHighlightColors.color(entity) != 0) cir.setReturnValue(true);
    }
}
